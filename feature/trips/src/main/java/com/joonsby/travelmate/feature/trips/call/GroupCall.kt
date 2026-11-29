package com.joonsby.travelmate.feature.trips.call

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.data.SessionState
import com.joonsby.travelmate.core.model.ChatSender
import com.joonsby.travelmate.feature.trips.chat.ChatStore
import com.joonsby.travelmate.feature.trips.userFacingMessage
import com.twilio.audioswitch.AudioDevice
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.livekit.android.LiveKit
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.participant.Participant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** 통화 중인 한 사람의 음성 상태 */
data class CallParticipant(val id: String, val isSpeaking: Boolean = false, val isMuted: Boolean = false)

/** 통화 화면에 보일 한 사람 (이름·사진은 채팅방 정보에서) */
data class CallPerson(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val isMe: Boolean,
    val isSpeaking: Boolean,
    val isMuted: Boolean,
)

/** 음성 통화 엔진. 실제로는 LiveKit. */
interface CallEngine {
    /** 누가 들어오거나 나가고, 말하기·음소거가 바뀌면 부른다. */
    var onChange: (() -> Unit)?
    /** 통화 서버와 연결이 완전히 끊기면 부른다. */
    var onDisconnect: (() -> Unit)?
    val participants: List<CallParticipant>
    suspend fun connect(url: String, token: String)
    suspend fun setMicrophone(enabled: Boolean)
    fun setSpeaker(enabled: Boolean)
    suspend fun disconnect()
}

/**
 * 앱 전체에서 하나뿐인 그룹콜 (iOS GroupCallManager). 통화 화면을 내리거나 채팅방을 나가도 통화는 이어지고,
 * 화면 가장자리의 통화 표시를 누르면 통화 화면으로 돌아온다. 로그아웃하면 통화에서 나간다.
 */
@Singleton
class GroupCallManager internal constructor(
    private val store: ChatStore,
    session: SessionManager,
    private val makeEngine: () -> CallEngine,
) {
    @Inject constructor(@ApplicationContext context: Context, store: ChatStore, session: SessionManager) :
        this(store, session, { LiveKitCallEngine(context) })

    enum class Phase { Idle, Connecting, Connected }

    /** 통화 중인 여행 (없으면 통화 중이 아니다) */
    var tripId by mutableStateOf<String?>(null)
        private set
    var title by mutableStateOf("")
        private set
    var phase by mutableStateOf(Phase.Idle)
        private set
    var participants by mutableStateOf<List<CallParticipant>>(emptyList())
        private set
    var isMicOn by mutableStateOf(false)
        private set
    var isSpeakerOn by mutableStateOf(true)
        private set
    var connectedAt by mutableStateOf<Instant?>(null)
        private set
    /** 마이크를 쓸 수 없을 때 통화 화면에 보이는 안내 */
    var micNotice by mutableStateOf<String?>(null)
        private set
    /** 통화에 들어가지 못했을 때 알릴 말 */
    var errorMessage by mutableStateOf<String?>(null)
    /** 통화 화면을 띄웠는지 (내리면 작은 통화 표시만 남는다) */
    var isPresented by mutableStateOf(false)

    /** 마이크 권한을 묻는 창 (화면이 달아 준다). 없으면 권한이 이미 있을 때만 마이크를 켠다. */
    internal var requestMicPermission: (suspend () -> Boolean)? = null

    private var engine: CallEngine? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    init {
        // 로그아웃(또는 다른 계정으로 바뀜)하면 통화에서 나간다
        scope.launch {
            session.state.collect { state ->
                if (state !is SessionState.SignedIn && tripId != null) leaveNow()
            }
        }
    }

    /** 그룹콜에 들어간다 (아무도 없으면 시작). 다른 여행에서 통화 중이면 그 통화를 끝내고 들어간다. */
    fun join(tripId: String, title: String) {
        scope.launch { joinNow(tripId, title) }
    }

    fun toggleMicrophone() {
        scope.launch { toggleMicrophoneNow() }
    }

    fun toggleSpeaker() {
        isSpeakerOn = !isSpeakerOn
        engine?.setSpeaker(isSpeakerOn)
    }

    /** 통화에서 나간다. 마지막 사람이면 통화가 끝난다. */
    fun leave() {
        scope.launch { leaveNow() }
    }

    private suspend fun joinNow(tripId: String, title: String) {
        if (this.tripId == tripId) {
            isPresented = true
            return
        }
        if (this.tripId != null) leaveNow()
        this.tripId = tripId
        this.title = title
        phase = Phase.Connecting
        micNotice = null
        isPresented = true
        val engine = makeEngine()
        this.engine = engine
        engine.onChange = { if (this.engine === engine) refresh() }
        engine.onDisconnect = { if (this.engine === engine) leave() }
        try {
            val info = store.joinCall(tripId)
            // 기다리는 사이에 나갔으면 그대로 둔다.
            if (this.engine !== engine) return
            engine.connect(info.url, info.token)
            if (this.engine !== engine) {
                engine.disconnect()
                return
            }
            phase = Phase.Connected
            connectedAt = Instant.now()
            engine.setSpeaker(isSpeakerOn)
            try {
                if (!hasMicPermission()) throw SecurityException("microphone permission denied")
                engine.setMicrophone(true)
                isMicOn = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                isMicOn = false
                micNotice = MIC_DENIED_NOTICE
            }
            refresh()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (this.engine !== engine) return
            errorMessage = userFacingMessage(e, "그룹콜에 들어가지 못했어요. 잠시 후 다시 시도해 주세요.")
            leaveNow()
        }
    }

    private suspend fun toggleMicrophoneNow() {
        val engine = engine ?: return
        if (phase != Phase.Connected) return
        val enabled = !isMicOn
        try {
            if (enabled && !hasMicPermission()) throw SecurityException("microphone permission denied")
            engine.setMicrophone(enabled)
            isMicOn = enabled
            micNotice = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            micNotice = MIC_DENIED_NOTICE
        }
        refresh()
    }

    private suspend fun leaveNow() {
        val tripId = tripId ?: return
        val engine = engine
        this.engine = null
        this.tripId = null
        phase = Phase.Idle
        participants = emptyList()
        connectedAt = null
        isMicOn = false
        isPresented = false
        engine?.disconnect()
        store.leaveCall(tripId)
    }

    private suspend fun hasMicPermission(): Boolean =
        (engine as? LiveKitCallEngine)?.hasMicPermission() == true || requestMicPermission?.invoke() == true

    private fun refresh() {
        participants = engine?.participants ?: emptyList()
    }

    /** 화면에 보일 참여자: 들어온 순서대로, 이름·사진은 채팅방 정보에서 찾는다. */
    val people: List<CallPerson>
        get() {
            val tripId = tripId ?: return emptyList()
            val room = store.room(tripId)
            val senders = mutableMapOf<String, ChatSender>()
            room.members.forEach { senders[it.id] = ChatSender(it.id, it.nickname, it.profileImageUrl) }
            val callers = room.call?.participants.orEmpty()
            callers.forEach { senders[it.id] = it }
            val order = callers.map { it.id }
            val me = store.currentUserId
            return participants
                .sortedBy { order.indexOf(it.id).let { index -> if (index < 0) order.size else index } }
                .map { participant ->
                    val isMe = participant.id == me
                    CallPerson(
                        id = participant.id,
                        name = if (isMe) "나" else senders[participant.id]?.nickname ?: "알 수 없음",
                        imageUrl = senders[participant.id]?.profileImageUrl,
                        isMe = isMe,
                        isSpeaking = participant.isSpeaking,
                        isMuted = participant.isMuted,
                    )
                }
        }

    companion object {
        const val MIC_DENIED_NOTICE = "마이크를 쓸 수 없어 듣기만 하고 있어요. 설정 > 앱 > 여행짜자 > 권한에서 마이크를 허용해 주세요."
    }
}

/** 화면이 GroupCallManager 를 받아 가는 통로 */
@HiltViewModel
class GroupCallViewModel @Inject constructor(val calls: GroupCallManager) : ViewModel()

/** LiveKit 으로 하는 음성 통화 */
class LiveKitCallEngine(context: Context) : CallEngine {
    override var onChange: (() -> Unit)? = null
    override var onDisconnect: (() -> Unit)? = null
    private val appContext = context.applicationContext
    private val room = LiveKit.create(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    init {
        scope.launch {
            room.events.collect { event ->
                if (event is RoomEvent.Disconnected) onDisconnect?.invoke() else onChange?.invoke()
            }
        }
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    override val participants: List<CallParticipant>
        get() {
            val all: List<Participant> = listOf(room.localParticipant) + room.remoteParticipants.values
            return all.mapNotNull { participant ->
                val id = participant.identity?.value ?: return@mapNotNull null
                CallParticipant(id, isSpeaking = participant.isSpeaking, isMuted = !participant.isMicrophoneEnabled)
            }
        }

    override suspend fun connect(url: String, token: String) {
        room.connect(url, token)
    }

    override suspend fun setMicrophone(enabled: Boolean) {
        if (enabled && !hasMicPermission()) throw SecurityException("microphone permission denied")
        check(room.localParticipant.setMicrophoneEnabled(enabled) || !enabled) { "microphone unavailable" }
    }

    override fun setSpeaker(enabled: Boolean) {
        val handler = room.audioSwitchHandler ?: return
        val devices = handler.availableAudioDevices
        val target = if (enabled) {
            devices.firstOrNull { it is AudioDevice.Speakerphone }
        } else {
            devices.firstOrNull { it is AudioDevice.BluetoothHeadset }
                ?: devices.firstOrNull { it is AudioDevice.WiredHeadset }
                ?: devices.firstOrNull { it is AudioDevice.Earpiece }
        }
        target?.let(handler::selectDevice)
    }

    override suspend fun disconnect() {
        // 내가 끊을 때는 끊김 알림을 받지 않는다
        scope.cancel()
        room.disconnect()
        room.release()
    }
}
