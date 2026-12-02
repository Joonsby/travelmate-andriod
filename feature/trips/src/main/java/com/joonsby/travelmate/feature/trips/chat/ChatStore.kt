package com.joonsby.travelmate.feature.trips.chat

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.joonsby.travelmate.core.data.ChatSocket
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.data.SessionState
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.core.model.ChatCardPayload
import com.joonsby.travelmate.core.model.ChatNotice
import com.joonsby.travelmate.core.model.ChatReadPosition
import com.joonsby.travelmate.core.model.ChatReply
import com.joonsby.travelmate.core.model.ChatRoomSummary
import com.joonsby.travelmate.core.model.ChatSender
import com.joonsby.travelmate.core.model.ChatSocketPacket
import com.joonsby.travelmate.core.model.TripMember
import com.joonsby.travelmate.core.network.ChatApi
import com.joonsby.travelmate.core.network.ChatEditBody
import com.joonsby.travelmate.core.network.ChatHiddenBody
import com.joonsby.travelmate.core.network.ChatMessageIdBody
import com.joonsby.travelmate.core.network.ChatMuteBody
import com.joonsby.travelmate.core.network.ChatPinnedBody
import com.joonsby.travelmate.core.network.ChatSendBody
import com.joonsby.travelmate.core.network.apiCall
import com.joonsby.travelmate.core.data.requireSuccess
import com.joonsby.travelmate.feature.trips.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 로그인한 동안 앱 전체가 함께 쓰는 채팅 상태 (iOS ChatStore): 채팅방 목록, 방별 메시지, 실시간 연결.
 * 채팅 탭·여행 상세의 채팅 버튼·여행 카드가 같은 상태를 본다.
 */
@Singleton
class ChatStore @Inject constructor(
    private val api: ChatApi,
    private val trips: com.joonsby.travelmate.core.data.TripRepository,
    private val session: SessionManager,
    private val socket: ChatSocket,
    private val config: com.joonsby.travelmate.core.network.ApiConfig,
    private val social: com.joonsby.travelmate.core.data.SocialRepository,
) {
    sealed interface ListState {
        data object Idle : ListState
        data object Loading : ListState
        data object Loaded : ListState
        data class Failed(val message: String) : ListState
    }

    /** 화면에 보여 줄 메시지. 보내는 중이거나 실패한 내 메시지도 함께 담는다. */
    data class DisplayMessage(
        val message: ChatMessage,
        val status: Status = Status.Sent,
        /** 올리는 중이거나 실패한 사진·동영상·파일 (다시 보내기와 미리보기에 쓴다) */
        val upload: ChatUpload? = null,
        /** 올리는 중인 비율 (0~1). 아직 준비 중(불러오기·줄이기)이면 null */
        val progress: Float? = null,
        /** 보내는 중인 사진 묶음의 작은 미리보기 JPEG (준비된 것만 채워진다) */
        val albumThumbnails: List<ByteArray?>? = null,
    ) {
        enum class Status { Sent, Sending, Failed }

        /** 보내는 중인 메시지는 clientId 로, 받은 메시지는 서버 id 로 구분한다 */
        val id: String get() = message.clientId?.let { "c-$it" } ?: message.id
    }

    data class Room(
        val messages: List<DisplayMessage> = emptyList(),
        val hasOlder: Boolean = true,
        val isLoadingOlder: Boolean = false,
        val hasLoaded: Boolean = false,
        val error: String? = null,
        /** 멤버별 마지막으로 읽은 메시지 id */
        val reads: Map<String, Long> = emptyMap(),
        /** 채팅방 공지 */
        val pinned: ChatMessage? = null,
        /** 대화상대 */
        val members: List<TripMember> = emptyList(),
        val muted: Boolean = false,
        /** 그룹콜 상태 */
        val call: com.joonsby.travelmate.core.model.TripCall? = null,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var rooms by mutableStateOf<List<ChatRoomSummary>>(emptyList())
        private set
    var listState by mutableStateOf<ListState>(ListState.Idle)
        private set
    var roomStates by mutableStateOf<Map<String, Room>>(emptyMap())
        private set

    /** 지금 열려 있는 채팅방. 이 방에 온 메시지는 바로 읽음 처리한다. */
    var activeTripId by mutableStateOf<String?>(null)
        private set

    /** 채팅 탭에서 열어 달라는 방 (여행 상세의 채팅 버튼 등). 받는 쪽이 처리하면 비운다. */
    var roomRequest by mutableStateOf<String?>(null)

    /** 마지막으로 실패한 일의 이유. 화면이 알림으로 보여 주고 지운다. */
    var lastError by mutableStateOf<String?>(null)

    val currentUserId: String get() = (session.state.value as? SessionState.SignedIn)?.user?.id.orEmpty()

    /** 아래 채팅 탭 배지: 알림을 끈 방과 숨긴 방은 세지 않는다 */
    val totalUnread: Int get() = rooms.filter { !it.isMuted && !it.isHidden }.sumOf { it.unreadCount }

    fun room(tripId: String): Room = roomStates[tripId] ?: Room()
    fun summary(tripId: String): ChatRoomSummary? = rooms.firstOrNull { it.tripId == tripId }

    private var typingSenders by mutableStateOf<Map<String, ChatSender>>(emptyMap())
    private val typingExpiry = mutableMapOf<String, Job>()
    private var sentTypingAt: Long? = null

    fun typingIn(tripId: String): List<ChatSender> =
        if (activeTripId == tripId) typingSenders.values.toList() else emptyList()

    fun setTyping(tripId: String, typing: Boolean) {
        if (activeTripId != tripId) return
        val lastSent = sentTypingAt
        if (!typing) {
            if (lastSent != null) socket.sendTyping(tripId, false)
            sentTypingAt = null
            return
        }
        val now = SystemClock.elapsedRealtime()
        if ((lastSent == null || now - lastSent >= 3_000L) && socket.sendTyping(tripId, true)) {
            sentTypingAt = now
        }
    }

    private fun receiveTyping(packet: ChatSocketPacket) {
        val sender = packet.user ?: return
        if (packet.tripId == null || packet.tripId != activeTripId || sender.id == currentUserId) return
        when (packet.typing) {
            true -> {
                typingExpiry.remove(sender.id)?.cancel()
                typingSenders = typingSenders + (sender.id to sender)
                typingExpiry[sender.id] = scope.launch {
                    delay(6_000L)
                    typingExpiry.remove(sender.id)
                    typingSenders = typingSenders - sender.id
                }
            }
            false -> removeTypingSender(sender.id)
            null -> Unit
        }
    }

    private fun removeTypingSender(userId: String) {
        typingExpiry.remove(userId)?.cancel()
        typingSenders = typingSenders - userId
    }

    private fun clearTyping() {
        activeTripId?.let { setTyping(it, false) }
        typingExpiry.values.forEach { it.cancel() }
        typingExpiry.clear()
        typingSenders = emptyMap()
    }

    private fun updateRoom(tripId: String, change: (Room) -> Room) {
        roomStates = roomStates + (tripId to change(room(tripId)))
    }

    private fun updateRooms(change: (MutableList<ChatRoomSummary>) -> Unit) {
        rooms = rooms.toMutableList().also(change)
    }

    // 연결

    init {
        scope.launch {
            session.state.distinctUntilChangedBy { (it as? SessionState.SignedIn)?.user?.id }.collect { state ->
                if (state !is SessionState.SignedIn) reset()
            }
        }
        scope.launch { socket.ready.collect { catchUp() } }
        scope.launch { socket.packets.collect { handle(it) } }
        // 신고·차단으로 차단 목록이 바뀌면 열어 본 방을 다시 불러온다 (차단한 사람의 메시지는 서버가 빼고 준다)
        scope.launch { social.blockListChanged.collect { reloadAfterBlockChange() } }
    }

    private fun reset() {
        clearTyping()
        rooms = emptyList()
        roomStates = emptyMap()
        listState = ListState.Idle
        activeTripId = null
        openScreens.clear()
        roomRequest = null
    }

    private fun handle(packet: ChatSocketPacket) {
        when (packet.type) {
            "typing" -> receiveTyping(packet)
            "message" -> packet.message?.let { receive(it) }
            "messageUpdated" -> packet.message?.let { applyUpdate(it) }
            "read" -> {
                val tripId = packet.tripId ?: return
                val userId = packet.userId ?: return
                val last = packet.lastReadMessageId ?: return
                applyRead(ChatReadPosition(userId, last), tripId)
            }
            "pin" -> packet.tripId?.let { tripId -> if (roomStates[tripId] != null) updateRoom(tripId) { it.copy(pinned = packet.message) } }
            "call" -> {
                val tripId = packet.tripId ?: return
                val call = packet.call?.let { runCatching { com.joonsby.travelmate.core.network.ApiJson.decodeFromJsonElement(com.joonsby.travelmate.core.model.TripCall.serializer(), it) }.getOrNull() } ?: return
                if (roomStates[tripId] != null) updateRoom(tripId) { it.copy(call = call) }
            }
            "tripChanged" -> {
                // 멤버가 바뀌면 채팅 목록의 인원과 열어 본 방의 대화상대도 맞춘다
                val tripId = packet.tripId
                if (tripId != null && (packet.scope == "members" || packet.scope == "trip")) scope.launch { refreshMembers(tripId) }
            }
        }
    }

    /** 차단·해제 뒤: 목록과 불러온 방의 최신 메시지를 새로 받아 바꾼다. 보내는 중·실패한 내 메시지는 남긴다. */
    private suspend fun reloadAfterBlockChange() {
        loadRooms()
        for ((tripId, state) in roomStates) {
            if (!state.hasLoaded) continue
            val messages = runCatching { apiCall { api.messages(tripId, null, null, PAGE_SIZE) } }.getOrNull() ?: continue
            updateRoom(tripId) { room ->
                room.copy(messages = messages.map(::DisplayMessage) + room.messages.filter { it.status != DisplayMessage.Status.Sent }, hasOlder = messages.size == PAGE_SIZE)
            }
        }
    }

    /** 한 방의 인원·대화상대를 다시 받는다 */
    suspend fun refreshMembers(tripId: String) {
        loadRooms()
        if (roomStates[tripId]?.hasLoaded == true) loadRoomInfo(tripId)
    }

    /** 연결될 때마다: 목록과 열어 본 방의 놓친 메시지를 채운다 */
    private suspend fun catchUp() {
        loadRooms()
        for ((tripId, state) in roomStates) {
            if (!state.hasLoaded) continue
            refreshRecent(tripId)
            loadMissed(tripId)
            loadReads(tripId)
            loadRoomInfo(tripId)
            loadCall(tripId)
        }
    }

    // 목록

    suspend fun loadRooms() {
        if (listState == ListState.Idle) listState = ListState.Loading
        try {
            // 1:1 채팅은 없앴다. 예전에 만든 1:1 방은 목록에 보이지 않는다.
            var list = apiCall { api.chats() }.filter { !it.isDirect }
                .map { room -> room.copy(cover = room.cover?.let { it.copy(url = config.resolve(it.url) ?: it.url) }) }
            activeTripId?.let { active -> list = list.map { if (it.tripId == active) it.copy(unreadCount = 0) else it } }
            rooms = list
            listState = ListState.Loaded
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (rooms.isEmpty()) listState = ListState.Failed(userFacingMessage(e, "채팅 목록을 불러오지 못했어요."))
        }
    }

    // 메시지

    /** 방에 처음 들어갈 때 최신 메시지를 불러온다. 이미 불러온 방이면 놓친 메시지만 채운다. */
    suspend fun openRoom(tripId: String) {
        activeTripId = tripId
        updateRooms { list -> list.indexOfFirst { it.tripId == tripId }.takeIf { it >= 0 }?.let { list[it] = list[it].copy(unreadCount = 0) } }
        loadRoom(tripId)
        markRead(tripId)
        // 목록에 없는 방(다시 들어온 여행 등)이면 목록도 새로 받는다
        if (rooms.none { it.tripId == tripId }) loadRooms()
    }

    /** 여행에서 나갔거나 여행이 지워졌을 때: 그 방을 목록과 기억에서 지운다 */
    fun forget(tripId: String) {
        rooms = rooms.filterNot { it.tripId == tripId }
        roomStates = roomStates - tripId
        openScreens.removeAll { it == tripId }
        if (activeTripId == tripId) activeTripId = openScreens.lastOrNull()
    }

    /** 읽음 처리한 방 (앱이 그 방의 지난 알림을 지운다) */
    val roomsRead = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 16)

    /** 떠 있는 채팅방 화면 (같은 방이 두 번 떠 있을 수 있다. 알림을 눌러 같은 방을 다시 열 때) */
    private val openScreens = mutableListOf<String>()

    /** 채팅방 화면이 떴다. 지금 보는 방은 마지막으로 뜬 화면의 방이다. */
    fun enterRoom(tripId: String) {
        if (activeTripId != tripId) clearTyping()
        openScreens += tripId
        activeTripId = tripId
    }

    /** 채팅방 화면이 사라졌다. 같은 방의 새 화면이 먼저 떴으면 그 방을 계속 보는 것으로 둔다. */
    fun closeRoom(tripId: String) {
        val index = openScreens.lastIndexOf(tripId)
        if (index >= 0) openScreens.removeAt(index)
        val next = openScreens.lastOrNull()
        if (activeTripId != next) clearTyping()
        activeTripId = next
    }

    private suspend fun loadRoom(tripId: String) {
        if (room(tripId).hasLoaded) {
            loadMissed(tripId)
            refreshRecent(tripId)
            loadCall(tripId)
            return
        }
        try {
            val messages = apiCall { api.messages(tripId, null, null, PAGE_SIZE) }
            updateRoom(tripId) {
                it.copy(messages = merge(it.messages, messages.map(::DisplayMessage)), hasOlder = messages.size == PAGE_SIZE, hasLoaded = true, error = null)
            }
            // 읽음은 메시지를 받자마자 알린다 (방 정보까지 기다리다 나가면 취소됐다)
            if (activeTripId == tripId) markRead(tripId)
            loadReads(tripId)
            loadRoomInfo(tripId)
            loadCall(tripId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            updateRoom(tripId) { it.copy(error = userFacingMessage(e, "메시지를 불러오지 못했어요.")) }
        }
    }

    // 그룹콜

    /** 그룹콜 상태 (통화를 모르는 예전 서버면 그대로 둔다) */
    private suspend fun loadCall(tripId: String) {
        val call = runCatching { apiCall { api.call(tripId) } }.getOrNull() ?: return
        if (roomStates[tripId] != null) updateRoom(tripId) { it.copy(call = call) }
    }

    /** 그룹콜에 들어간다. LiveKit 접속 정보를 돌려주고 통화 상태를 반영한다. */
    suspend fun joinCall(tripId: String): com.joonsby.travelmate.core.model.CallJoinInfo {
        val info = apiCall { api.joinCall(tripId) }
        if (roomStates[tripId] != null) updateRoom(tripId) { it.copy(call = info.call) }
        return info
    }

    /** 그룹콜에서 나간다 (실패해도 통화 서버에서는 이미 나왔고, 서버가 잠시 뒤 맞춘다) */
    suspend fun leaveCall(tripId: String) {
        val call = runCatching { apiCall { api.leaveCall(tripId) } }.getOrNull() ?: return
        if (roomStates[tripId] != null) updateRoom(tripId) { it.copy(call = call) }
    }

    /** 다시 시도 (방을 처음 불러오지 못했을 때) */
    suspend fun retryRoom(tripId: String) {
        updateRoom(tripId) { it.copy(error = null) }
        openRoom(tripId)
    }

    /** 위로 스크롤하면 이전 메시지를 더 불러온다 */
    suspend fun loadOlder(tripId: String) {
        val state = room(tripId)
        if (!state.hasLoaded || !state.hasOlder || state.isLoadingOlder) return
        val oldest = state.messages.firstOrNull { it.status == DisplayMessage.Status.Sent }?.message?.id ?: return
        updateRoom(tripId) { it.copy(isLoadingOlder = true) }
        try {
            val older = apiCall { api.messages(tripId, oldest, null, PAGE_SIZE) }
            updateRoom(tripId) { it.copy(messages = merge(it.messages, older.map(::DisplayMessage)), hasOlder = older.size == PAGE_SIZE) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        } finally {
            updateRoom(tripId) { it.copy(isLoadingOlder = false) }
        }
    }

    private suspend fun loadMissed(tripId: String) {
        val newest = room(tripId).messages.lastOrNull { it.status == DisplayMessage.Status.Sent }?.message?.id ?: return
        val missed = runCatching { apiCall { api.messages(tripId, null, newest, 100) } }.getOrNull()
        if (missed.isNullOrEmpty()) return
        updateRoom(tripId) { it.copy(messages = merge(it.messages, missed.map(::DisplayMessage))) }
        if (activeTripId == tripId) markRead(tripId)
    }

    /** 다시 들어오거나 다시 연결됐을 때, 그 사이 고치거나 지운 최근 메시지를 맞춘다 */
    private suspend fun refreshRecent(tripId: String) {
        val recent = runCatching { apiCall { api.messages(tripId, null, null, PAGE_SIZE) } }.getOrNull() ?: return
        val known = room(tripId).messages.associateBy { it.message.id }
        for (message in recent) {
            val old = known[message.id] ?: continue
            if (old.message != message) applyUpdate(message)
        }
    }

    /** 메시지 보내기. 바로 "보내는 중" 말풍선을 띄우고, 서버가 저장하면 진짜 메시지로 바꾼다. */
    fun send(text: String, tripId: String, replyTo: ChatMessage? = null, mentions: List<String> = emptyList()) {
        val body = text.trim()
        if (body.isEmpty()) return
        val clientId = UUID.randomUUID().toString()
        val pending = ChatMessage(
            id = "pending-$clientId", tripId = tripId, body = body, clientId = clientId, createdAt = Instant.now().toString(),
            sender = me(), replyTo = replyTo?.let(::replyPreview),
            payload = mentions.takeIf { it.isNotEmpty() }?.let { ChatCardPayload(mentions = it) },
        )
        updateRoom(tripId) { it.copy(messages = it.messages + DisplayMessage(pending, DisplayMessage.Status.Sending)) }
        scope.launch { deliver(pending) }
    }

    /** 실패한 메시지를 다시 보낸다. 같은 clientId 를 쓰므로 서버에 두 번 저장되지 않는다. */
    fun retry(message: DisplayMessage) {
        if (message.status != DisplayMessage.Status.Failed) return
        update(message.message.tripId, message.message.clientId) { it.copy(status = DisplayMessage.Status.Sending) }
        val clientId = message.message.clientId
        scope.launch {
            when {
                clientId != null && albumJobs[clientId] != null -> deliverAlbum(message.message.tripId, clientId)
                message.upload != null -> deliverAttachment(message.message, message.upload)
                else -> deliver(message.message)
            }
        }
    }

    // 사진·동영상·파일

    /**
     * 고른 것들 보내기. 고르자마자 말풍선을 모두 띄우고(준비 중 → 올리는 중) 차례로 올린다.
     * 사진·동영상이 2개 이상이면 고른 순서대로 묶음 말풍선으로(30개, 그중 동영상 10개까지씩), 하나뿐이면 그냥 보낸다.
     */
    fun sendAttachments(items: List<PendingAttachment>, tripId: String) {
        val media = items.filter { it.kind == "photo" || it.kind == "video" }
        val singles = items.filter { it.kind != "photo" && it.kind != "video" }.toMutableList()
        val chunks = ChatAlbum.chunks(media.map { it.kind }).map { range -> range.map { media[it] } }.toMutableList()
        if (chunks.size == 1 && chunks[0].size == 1) singles.add(0, chunks.removeAt(0)[0])
        val jobs = mutableListOf<suspend () -> Unit>()
        for (chunk in chunks) {
            val clientId = startAlbum(chunk, tripId)
            jobs += { deliverAlbum(tripId, clientId) }
        }
        for (item in singles) {
            val placeholder = attachmentPlaceholder(item.kind, tripId)
            jobs += { prepareAndDeliver(item, placeholder) }
        }
        scope.launch { for (job in jobs) job() }
    }

    private fun pending(tripId: String, body: String, kind: String?): ChatMessage {
        val clientId = UUID.randomUUID().toString()
        return ChatMessage(id = "pending-$clientId", tripId = tripId, body = body, clientId = clientId, createdAt = Instant.now().toString(), sender = me(), kind = kind)
    }

    private fun attachmentPlaceholder(kind: String, tripId: String): ChatMessage {
        val placeholder = pending(tripId, when (kind) { "video" -> "동영상"; "photo" -> "사진"; else -> "파일" }, kind)
        updateRoom(tripId) { it.copy(messages = it.messages + DisplayMessage(placeholder, DisplayMessage.Status.Sending)) }
        return placeholder
    }

    private fun payload(upload: ChatUpload) = com.joonsby.travelmate.core.model.ChatCardPayload(
        fileName = upload.fileName, contentType = upload.contentType, size = upload.bytes.size.toLong(),
        width = upload.width, height = upload.height, duration = upload.duration,
    )

    private suspend fun prepareAndDeliver(item: PendingAttachment, placeholder: ChatMessage) {
        val tripId = placeholder.tripId
        try {
            val upload = item.prepare()
            val ready = placeholder.copy(body = upload.fileName, kind = upload.kind, payload = payload(upload))
            update(tripId, placeholder.clientId) { it.copy(message = ready, upload = upload, progress = 0f) }
            deliverAttachment(ready, upload)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            updateRoom(tripId) { room -> room.copy(messages = room.messages.filterNot { it.message.clientId == placeholder.clientId }) }
            lastError = userFacingMessage(e, "보낼 파일을 준비하지 못했어요.")
        }
    }

    private fun fileHeaders(upload: ChatUpload, clientId: String? = null) = buildMap {
        put("Content-Type", upload.contentType)
        put("X-File-Name", java.net.URLEncoder.encode(upload.fileName, "UTF-8").replace("+", "%20"))
        upload.width?.let { put("X-Width", "$it") }
        upload.height?.let { put("X-Height", "$it") }
        upload.duration?.let { put("X-Duration", "$it") }
        clientId?.let { put("X-Client-Id", it) }
    }

    /** 보낸 비율을 말풍선에 알린다 (너무 자주 그리지 않게 5% 단위로) */
    private fun reporter(tripId: String, clientId: String, done: Float = 0f, total: Float = 1f): (Float) -> Unit = { value ->
        val rounded = kotlin.math.floor(((done + value) / total) * 20f) / 20f
        scope.launch {
            update(tripId, clientId) { if (it.status == DisplayMessage.Status.Sending && (it.progress ?: 0f) < rounded) it.copy(progress = rounded) else it }
        }
    }

    private suspend fun deliverAttachment(pending: ChatMessage, upload: ChatUpload) {
        val clientId = pending.clientId ?: return
        val tripId = pending.tripId
        update(tripId, clientId) { it.copy(progress = 0f) }
        try {
            val body = com.joonsby.travelmate.core.network.ProgressRequestBody(upload.bytes, upload.contentType, reporter(tripId, clientId))
            receive(apiCall { api.sendAttachment(tripId, upload.kind, fileHeaders(upload, clientId), body) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            update(tripId, clientId) { it.copy(status = DisplayMessage.Status.Failed, progress = null) }
            lastError = userFacingMessage(e, "보내지 못했어요. 다시 보내기를 눌러 주세요.")
        }
    }

    /** 사진 묶음 하나를 올리는 일. 실패하면 남겨 두고, 다시 보내기를 누르면 아직 못 올린 것부터 이어서 올린다. */
    private class AlbumJob(val parts: List<PendingAttachment>) {
        val uploads = arrayOfNulls<ChatUpload>(parts.size)
        val fileIds = arrayOfNulls<String>(parts.size)
        val skipped = mutableSetOf<Int>()
    }

    private val albumJobs = mutableMapOf<String, AlbumJob>()

    private fun startAlbum(parts: List<PendingAttachment>, tripId: String): String {
        val placeholder = pending(tripId, "사진 ${parts.size}장", "album").let { message ->
            message.copy(payload = com.joonsby.travelmate.core.model.ChatCardPayload(
                items = parts.mapIndexed { index, part -> com.joonsby.travelmate.core.model.ChatAlbumItem("pending-$index", kind = part.kind) },
            ))
        }
        val clientId = placeholder.clientId!!
        albumJobs[clientId] = AlbumJob(parts)
        updateRoom(tripId) {
            it.copy(messages = it.messages + DisplayMessage(placeholder, DisplayMessage.Status.Sending, albumThumbnails = List(parts.size) { null }))
        }
        return clientId
    }

    private suspend fun deliverAlbum(tripId: String, clientId: String) {
        val job = albumJobs[clientId] ?: return
        val total = job.parts.size.toFloat()
        try {
            for (index in job.parts.indices) {
                if (job.fileIds[index] != null || index in job.skipped) continue
                if (job.uploads[index] == null) {
                    try {
                        val upload = job.parts[index].prepare()
                        job.uploads[index] = upload
                        val thumbnail = ChatImages.thumbnail(upload.poster ?: upload.bytes.takeIf { upload.kind == "photo" })
                        update(tripId, clientId) { display ->
                            val items = display.message.payload?.items?.toMutableList()
                            items?.set(index, items[index].copy(duration = upload.duration, width = upload.width, height = upload.height))
                            display.copy(
                                albumThumbnails = display.albumThumbnails?.toMutableList()?.also { it[index] = thumbnail },
                                message = display.message.copy(payload = display.message.payload?.copy(items = items)),
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // 불러오지 못한 것은 빼고 나머지를 보낸다
                        job.skipped += index
                        lastError = userFacingMessage(e, "보내지 못한 사진·동영상이 있어요.")
                        continue
                    }
                }
                val upload = job.uploads[index] ?: continue
                val done = (job.fileIds.count { it != null } + job.skipped.size).toFloat()
                update(tripId, clientId) { if (it.progress == null) it.copy(progress = 0f) else it }
                val body = com.joonsby.travelmate.core.network.ProgressRequestBody(upload.bytes, upload.contentType, reporter(tripId, clientId, done, total))
                val item = apiCall { api.uploadAlbumFile(tripId, upload.kind, fileHeaders(upload), body) }
                job.fileIds[index] = item.fileId
                job.uploads[index] = null
            }
            val fileIds = job.fileIds.filterNotNull()
            if (fileIds.isEmpty()) {
                albumJobs.remove(clientId)
                updateRoom(tripId) { room -> room.copy(messages = room.messages.filterNot { it.message.clientId == clientId }) }
                return
            }
            val saved = apiCall { api.send(tripId, ChatSendBody(kind = "album", fileIds = fileIds, clientId = clientId)) }
            albumJobs.remove(clientId)
            receive(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            update(tripId, clientId) { it.copy(status = DisplayMessage.Status.Failed, progress = null) }
            lastError = userFacingMessage(e, "보내지 못했어요. 다시 보내기를 눌러 주세요.")
        }
    }

    /** 이모티콘 보내기. 글처럼 바로 "보내는 중" 말풍선을 띄운다. */
    fun sendSticker(stickerId: String, glyph: String, tripId: String, replyTo: ChatMessage? = null) {
        val message = pending(tripId, glyph, "sticker").copy(
            payload = com.joonsby.travelmate.core.model.ChatCardPayload(stickerId = stickerId), replyTo = replyTo?.let(::replyPreview),
        )
        updateRoom(tripId) { it.copy(messages = it.messages + DisplayMessage(message, DisplayMessage.Status.Sending)) }
        scope.launch { deliver(message) }
    }

    /** 송금 요청 카드 보내기 (내 계좌가 있어야 한다). 실패하면 오류 문구를 돌려준다. */
    suspend fun sendTransferRequest(amount: Int, note: String?, tripId: String): String? = try {
        receive(apiCall { api.send(tripId, ChatSendBody(kind = "transfer", amount = amount, note = note, clientId = UUID.randomUUID().toString())) })
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        userFacingMessage(e, "송금 요청을 보내지 못했어요.")
    }

    /** 서버가 준 파일 경로("/files/…")를 열 수 있는 주소로 */
    fun fileUrl(path: String?): String? = config.resolve(path)

    /** 서버 기준 주소 (이모티콘 그림 등) */
    fun absoluteUrl(path: String): String? = config.resolve(path)

    /** 서랍 모아 보기 ("media" / "file" / "link" / "post") */
    suspend fun media(type: String, tripId: String, before: String? = null): List<ChatMessage> = apiCall { api.media(tripId, type, before) }

    /** 이모티콘 목록 JSON */
    suspend fun stickerCatalog() = apiCall { api.stickerCatalog() }

    /** 대화상대로 초대할 수 있는 내 친구 목록 */
    suspend fun friends(): List<com.joonsby.travelmate.core.model.Friend> = trips.friends()

    /** 대화상대 초대 = 여행 멤버로 추가. 실패하면 오류 문구를 돌려준다. */
    suspend fun invite(friend: com.joonsby.travelmate.core.model.Friend, tripId: String): String? = try {
        val members = trips.addMember(tripId, friend.id)
        updateRoom(tripId) { it.copy(members = members) }
        rooms = rooms.map { if (it.tripId == tripId) it.copy(memberCount = members.size) else it }
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        userFacingMessage(e, "${friend.nickname}님을 초대하지 못했어요.")
    }

    /** 보내지 못한 메시지를 지운다 */
    fun discard(message: DisplayMessage) {
        message.message.clientId?.let { albumJobs.remove(it) }
        updateRoom(message.message.tripId) { room ->
            room.copy(messages = room.messages.filterNot { it.id == message.id && it.status == DisplayMessage.Status.Failed })
        }
    }

    private suspend fun deliver(pending: ChatMessage) {
        val clientId = pending.clientId ?: return
        try {
            val saved = apiCall {
                val stickerId = pending.payload?.stickerId
                if (pending.kind == "sticker" && stickerId != null) {
                    api.send(pending.tripId, ChatSendBody(kind = "sticker", stickerId = stickerId, clientId = clientId, replyToId = pending.replyTo?.id))
                } else {
                    api.send(pending.tripId, ChatSendBody(body = pending.body, clientId = clientId,
                        replyToId = pending.replyTo?.id, mentions = pending.payload?.mentions))
                }
            }
            receive(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            update(pending.tripId, clientId) { it.copy(status = DisplayMessage.Status.Failed) }
        }
    }

    private fun me(): ChatSender {
        val user = (session.state.value as? SessionState.SignedIn)?.user
        return ChatSender(user?.id.orEmpty(), user?.nickname.orEmpty(), user?.profileImageUrl)
    }

    /** 일정("itinerary")·경비("expense")·정산("settlement")을 그 여행 채팅방에 카드로 공유한다. 성공하면 true */
    suspend fun share(kind: String, targetId: String?, tripId: String): Boolean = try {
        receive(apiCall { api.send(tripId, ChatSendBody(kind = kind, targetId = targetId, clientId = UUID.randomUUID().toString())) })
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    // 읽음 (카카오톡처럼 말풍선 옆 안 읽은 사람 수)

    /** 이 메시지를 아직 안 읽은 멤버 수. 보낸 사람은 빼고 센다. */
    fun unreadCount(message: ChatMessage, tripId: String): Int {
        if (message.isSystem) return 0
        val id = message.id.toLongOrNull() ?: return 0
        val reads = roomStates[tripId]?.reads.orEmpty()
        if (reads.isEmpty()) return 0
        // 지금 이 방을 보고 있으면 나는 모두 읽은 것으로 센다
        val viewing = activeTripId == tripId
        return reads.count { (userId, last) -> !(viewing && userId == currentUserId) && userId != message.sender?.id && last < id }
    }

    private suspend fun loadReads(tripId: String) {
        val positions = runCatching { apiCall { api.reads(tripId) } }.getOrNull() ?: return
        // 이미 아는 위치보다 뒤로 가지 않게 한다
        val known = roomStates[tripId]?.reads.orEmpty()
        val reads = positions.associate { it.userId to maxOf(it.lastReadMessageId.toLongOrNull() ?: 0, known[it.userId] ?: 0) }
        updateRoom(tripId) { it.copy(reads = reads) }
    }

    /** 실시간으로 받은 읽음 정보. 뒤로 가지 않게 큰 값만 반영한다. */
    private fun applyRead(position: ChatReadPosition, tripId: String) {
        val state = roomStates[tripId] ?: return
        val id = position.lastReadMessageId.toLongOrNull() ?: return
        val current = state.reads[position.userId]
        // 처음 보는 멤버(새로 들어온 사람)이면 목록을 다시 받아 정확히 맞춘다
        if (current == null) {
            scope.launch { loadReads(tripId) }
            return
        }
        if (id > current) updateRoom(tripId) { it.copy(reads = it.reads + (position.userId to id)) }
    }

    /** 여기까지 읽었다고 알린다. 화면을 닫아도 취소되지 않게 따로 보낸다. 불러온 메시지와 목록의 마지막 메시지 중 최신 것까지. */
    private fun markRead(tripId: String) {
        updateRooms { list -> list.indexOfFirst { it.tripId == tripId }.takeIf { it >= 0 }?.let { list[it] = list[it].copy(unreadCount = 0) } }
        val loaded = room(tripId).messages.lastOrNull { it.status == DisplayMessage.Status.Sent }?.message?.id?.toLongOrNull()
        val listed = summary(tripId)?.lastMessage?.id?.toLongOrNull()
        val last = listOfNotNull(loaded, listed).maxOrNull() ?: return
        // 내 읽음 위치는 서버 응답을 기다리지 않고 바로 반영한다
        if (loaded != null && roomStates[tripId] != null && loaded > (roomStates[tripId]?.reads?.get(currentUserId) ?: 0)) {
            updateRoom(tripId) { it.copy(reads = it.reads + (currentUserId to loaded)) }
        }
        roomsRead.tryEmit(tripId)
        scope.launch { runCatching { apiCall { api.markRead(tripId, ChatMessageIdBody(last.toString())).requireSuccess() } } }
    }

    /** 고른 방들의 안 읽은 메시지를 모두 읽음으로 바꾼다 */
    suspend fun markRoomsRead(tripIds: Set<String>) {
        for (tripId in tripIds) {
            val summary = summary(tripId) ?: continue
            val last = summary.lastMessage?.id ?: continue
            if (summary.unreadCount == 0) continue
            updateRooms { list -> list.indexOfFirst { it.tripId == tripId }.takeIf { it >= 0 }?.let { list[it] = list[it].copy(unreadCount = 0) } }
            runCatching { apiCall { api.markRead(tripId, ChatMessageIdBody(last)).requireSuccess() } }
        }
    }

    // 공지·방 정보

    private suspend fun loadRoomInfo(tripId: String) {
        val info = runCatching { apiCall { api.roomInfo(tripId) } }.getOrNull() ?: return
        val members = info.members ?: runCatching { trips.trip(tripId).members }.getOrNull()
        updateRoom(tripId) { it.copy(pinned = info.pinnedMessage, members = members ?: it.members, muted = info.muted ?: it.muted) }
    }

    /** 공지 등록(message) / 내리기(null). 실패하면 오류 문구를 돌려준다. */
    suspend fun setPinned(message: ChatMessage?, tripId: String): String? = try {
        val info = apiCall { if (message != null) api.pin(tripId, ChatMessageIdBody(message.id)) else api.unpin(tripId) }
        updateRoom(tripId) { it.copy(pinned = info.pinnedMessage) }
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        userFacingMessage(e, "공지를 바꾸지 못했어요.")
    }

    /** 공지 이력 (최신 순) */
    suspend fun notices(tripId: String): List<ChatNotice> = apiCall { api.notices(tripId) }

    /** 이 방 알림 끄기·켜기. 실패하면 오류 문구를 돌려준다. */
    suspend fun setMuted(muted: Boolean, tripId: String): String? {
        val before = room(tripId).muted
        fun apply(value: Boolean) {
            updateRoom(tripId) { it.copy(muted = value) }
            updateRooms { list -> list.indexOfFirst { it.tripId == tripId }.takeIf { it >= 0 }?.let { list[it] = list[it].copy(muted = value) } }
        }
        apply(muted)
        return try {
            apiCall { api.mute(tripId, ChatMuteBody(muted)).requireSuccess() }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            apply(before)
            userFacingMessage(e, "알림 설정을 바꾸지 못했어요.")
        }
    }

    /** 채팅 목록에서 숨기기 / 다시 보이기 (여행에서는 나가지 않는다) */
    suspend fun setRoomsHidden(tripIds: Set<String>, hidden: Boolean): String? {
        val before = rooms
        rooms = rooms.map { if (it.tripId in tripIds) it.copy(hidden = hidden) else it }
        return try {
            for (tripId in tripIds) apiCall { api.hide(tripId, ChatHiddenBody(hidden)).requireSuccess() }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            rooms = before
            userFacingMessage(e, if (hidden) "채팅방을 숨기지 못했어요." else "채팅방을 다시 보이게 하지 못했어요.")
        }
    }

    /** 채팅 목록 맨 위에 고정 / 해제 */
    suspend fun setRoomPinned(tripId: String, pinned: Boolean): String? {
        val before = rooms
        updateRooms { list ->
            val index = list.indexOfFirst { it.tripId == tripId }
            if (index >= 0) {
                val room = list.removeAt(index).copy(pinned = pinned)
                // 고정하면 맨 위, 풀면 고정한 방들 바로 아래로 (정확한 순서는 목록을 다시 받아 맞춘다)
                list.add(if (pinned) 0 else list.takeWhile { it.isPinned }.size, room)
            }
        }
        return try {
            apiCall { api.pinRoom(tripId, ChatPinnedBody(pinned)).requireSuccess() }
            loadRooms()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            rooms = before
            userFacingMessage(e, if (pinned) "채팅방을 고정하지 못했어요." else "고정을 풀지 못했어요.")
        }
    }

    /** 채팅방 나가기 = 여행에서 나가기. 실패하면 오류 문구를 돌려준다. (방장은 나갈 수 없다) */
    suspend fun leave(tripId: String): String? = try {
        trips.removeMember(tripId, currentUserId)
        forget(tripId)
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        userFacingMessage(e, "채팅방을 나가지 못했어요.")
    }

    // 검색

    /** 대화 검색: 글·보낸 사람 또는 둘 다. 최신 순. */
    suspend fun search(keyword: String?, senderId: String?, tripId: String): List<ChatMessage> = apiCall { api.search(tripId, keyword, senderId) }

    /** 이 메시지가 화면에 있도록 이전 메시지를 차례로 더 불러온다. 찾으면 true (30쪽에서 멈춘다) */
    suspend fun reveal(messageId: String, tripId: String): Boolean {
        repeat(30) {
            if (room(tripId).messages.any { it.message.id == messageId }) return true
            if (!room(tripId).hasOlder) return false
            loadOlder(tripId)
        }
        return room(tripId).messages.any { it.message.id == messageId }
    }

    /** 그 날짜의 첫 메시지 id. 그날 대화가 없으면 그 뒤 첫 메시지. 필요한 만큼 이전 메시지를 불러온다. */
    suspend fun firstMessage(day: LocalDate, tripId: String): String? {
        repeat(30) {
            val sent = room(tripId).messages.filter { it.status == DisplayMessage.Status.Sent }
            val oldest = sent.firstOrNull()?.message ?: return@repeat
            if ((oldest.localDate() ?: day) < day || !room(tripId).hasOlder) return@repeat
            loadOlder(tripId)
        }
        return room(tripId).messages.firstOrNull { it.status == DisplayMessage.Status.Sent && (it.message.localDate() ?: LocalDate.MIN) >= day }?.message?.id
    }

    // 게시글·수정·삭제

    /** 게시글 쓰기. 공지로 체크했으면 바로 공지로 건다. 실패하면 오류 문구를 돌려준다. */
    suspend fun sendPost(text: String, asNotice: Boolean, tripId: String): String? {
        val body = text.trim()
        if (body.isEmpty()) return "내용을 입력해 주세요."
        return try {
            val message = apiCall { api.send(tripId, ChatSendBody(kind = "post", body = body, clientId = UUID.randomUUID().toString())) }
            receive(message)
            if (asNotice) setPinned(message, tripId)?.let { return "게시글은 올렸지만 공지로 걸지 못했어요. $it" }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            userFacingMessage(e, "게시글을 올리지 못했어요.")
        }
    }

    /** 게시글·글 고치기 + 공지 여부 바꾸기 */
    suspend fun updatePost(message: ChatMessage, text: String, asNotice: Boolean): String? {
        edit(message, text)?.let { return it }
        val isNotice = room(message.tripId).pinned?.id == message.id
        if (asNotice == isNotice) return null
        return setPinned(if (asNotice) message else null, message.tripId)
    }

    /** 내 글 메시지를 고친다. 실패하면 오류 문구를 돌려준다. */
    suspend fun edit(message: ChatMessage, text: String): String? {
        val body = text.trim()
        if (body.isEmpty() || body == message.body) return null
        return try {
            applyUpdate(apiCall { api.edit(message.tripId, message.id, ChatEditBody(body)) })
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            userFacingMessage(e, "메시지를 고치지 못했어요.")
        }
    }

    /** 내 메시지를 지운다. 실패하면 오류 문구를 돌려준다. */
    suspend fun delete(message: ChatMessage): String? = try {
        applyUpdate(apiCall { api.delete(message.tripId, message.id) })
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        userFacingMessage(e, "메시지를 지우지 못했어요.")
    }

    /** 고치거나 지운 메시지를 반영한다. 답글 미리보기, 공지, 목록의 마지막 메시지도 함께 바꾼다. */
    fun applyUpdate(message: ChatMessage) {
        val tripId = message.tripId
        roomStates[tripId]?.let { state ->
            val messages = state.messages.map {
                when {
                    it.message.id == message.id -> it.copy(message = message)
                    it.message.replyTo?.id == message.id -> it.copy(message = it.message.copy(replyTo = replyPreview(message)))
                    else -> it
                }
            }
            val pinned = if (state.pinned?.id == message.id) message.takeUnless { it.isDeleted } else state.pinned
            updateRoom(tripId) { it.copy(messages = messages, pinned = pinned) }
        }
        updateRooms { list ->
            val index = list.indexOfFirst { it.tripId == tripId }
            if (index >= 0 && list[index].lastMessage?.id == message.id) list[index] = list[index].copy(lastMessage = lastMessage(message))
        }
    }

    /** 서버에서 온 메시지(보낸 결과·실시간 알림·놓친 메시지)를 반영한다 */
    fun receive(message: ChatMessage) {
        val tripId = message.tripId
        if (activeTripId == tripId) message.sender?.id?.let(::removeTypingSender)
        if (roomStates[tripId] != null) updateRoom(tripId) { it.copy(messages = merge(it.messages, listOf(DisplayMessage(message)))) }
        val index = rooms.indexOfFirst { it.tripId == tripId }
        if (index < 0) {
            // 처음 보는 방(방금 멤버로 추가된 여행 등)이면 목록을 다시 받는다
            scope.launch { loadRooms() }
            return
        }
        var summary = rooms[index]
        val isNewer = summary.lastMessage?.let { (it.id.toLongOrNull() ?: 0) < message.order } ?: true
        if (!isNewer) return
        summary = summary.copy(lastMessage = lastMessage(message))
        val isMine = message.sender?.id == currentUserId
        if (activeTripId == tripId) {
            markRead(tripId)
        } else if (!isMine && !message.isSystem) {
            // 안내 메시지("민지님이 들어왔어요")는 안 읽은 수에 넣지 않는다
            summary = summary.copy(unreadCount = summary.unreadCount + 1)
        }
        updateRooms { list ->
            list.removeAt(index)
            list.add(0, summary)
        }
    }

    private fun lastMessage(message: ChatMessage) = ChatRoomSummary.LastMessage(
        message.id, message.body, message.kind, message.createdAt, message.sender?.id, message.sender?.nickname,
    )

    private fun update(tripId: String, clientId: String?, change: (DisplayMessage) -> DisplayMessage) {
        if (clientId == null) return
        updateRoom(tripId) { room -> room.copy(messages = room.messages.map { if (it.message.clientId == clientId) change(it) else it }) }
    }

    companion object {
        const val PAGE_SIZE = 50

        /** 답글 말풍선에 넣을 원래 메시지 미리보기 */
        fun replyPreview(message: ChatMessage) = ChatReply(
            message.id, message.kind, message.sender?.id, message.sender?.nickname, message.body.take(100), message.deleted,
        )

        /** 메시지를 합친다. 같은 서버 id 는 한 번만, 보내는 중인 말풍선은 같은 clientId 의 서버 메시지로 바꾼다. */
        fun merge(current: List<DisplayMessage>, incoming: List<DisplayMessage>): List<DisplayMessage> {
            val sent = current.filter { it.status == DisplayMessage.Status.Sent }.toMutableList()
            val unsent = current.filter { it.status != DisplayMessage.Status.Sent }.toMutableList()
            val ids = sent.mapTo(HashSet()) { it.message.id }
            for (item in incoming) {
                if (!ids.add(item.message.id)) continue
                sent += item
                item.message.clientId?.let { clientId -> unsent.removeAll { it.message.clientId == clientId } }
            }
            sent.sortBy { it.message.order }
            return sent + unsent
        }
    }
}
