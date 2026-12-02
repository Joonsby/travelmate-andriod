package com.joonsby.travelmate.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.joonsby.travelmate.BuildConfig
import com.joonsby.travelmate.MainActivity
import com.joonsby.travelmate.R
import com.joonsby.travelmate.core.data.APP_SCOPE
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.data.SessionState
import com.joonsby.travelmate.core.network.DeviceApi
import com.joonsby.travelmate.core.network.DeviceBody
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * 푸시 알림 (iOS PushManager): Firebase 초기화, 기기 토큰을 서버에 등록·삭제, 알림 표시, 누른 알림의 화면 열기.
 * local.properties 에 travelmate.firebase.* 4개가 모두 있어야 켜진다. 하나라도 없으면 아무것도 하지 않는다.
 */
@Singleton
class PushManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val session: SessionManager,
    private val api: DeviceApi,
    @Named(APP_SCOPE) private val scope: CoroutineScope,
    private val chat: com.joonsby.travelmate.feature.trips.chat.ChatStore,
    private val config: com.joonsby.travelmate.core.network.ApiConfig,
) {
    val isEnabled: Boolean = listOf(
        BuildConfig.FIREBASE_PROJECT_ID, BuildConfig.FIREBASE_APP_ID, BuildConfig.FIREBASE_API_KEY, BuildConfig.FIREBASE_SENDER_ID,
    ).all { it.isNotBlank() }

    /** 알림을 눌러 열어야 할 곳. 로그인한 탭 화면이 받아 열고 지운다 */
    val pendingRoute = MutableStateFlow<PushRoute?>(null)

    @Volatile private var deviceToken: String? = null
    private var started = false

    /** Application.onCreate 에서 한 번 */
    fun install() {
        if (!isEnabled || started) return
        started = true
        val ready = runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                    .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                    .setApiKey(BuildConfig.FIREBASE_API_KEY)
                    .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                    .build()
                FirebaseApp.initializeApp(context, options)
            }
        }.isSuccess
        if (!ready) return
        createChannels()
        session.addSignOutListener { accessToken -> signedOut(accessToken) }
        // 읽은 채팅방의 지난 알림을 지운다
        scope.launch { chat.roomsRead.collect { removeDelivered(it) } }
        // 로그인하면 이 기기를 알림 받을 기기로 등록한다 (권한과 상관없이 토큰은 등록해 두고, 표시는 권한이 정한다)
        scope.launch {
            session.state.distinctUntilChangedBy { (it as? SessionState.SignedIn)?.user?.id }.collect { state ->
                if (state is SessionState.SignedIn) {
                    val token = deviceToken ?: fetchToken()?.also { deviceToken = it }
                    if (token != null) upload(token)
                } else {
                    pendingRoute.value = null
                }
            }
        }
    }

    /** FirebaseMessagingService.onNewToken */
    fun onNewToken(token: String) {
        if (!isEnabled) return
        deviceToken = token
        if (session.state.value is SessionState.SignedIn) scope.launch { upload(token) }
    }

    private suspend fun fetchToken(): String? = runCatching {
        suspendCancellableCoroutine { cont ->
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                cont.resume(if (task.isSuccessful) task.result else null)
            }
        }
    }.getOrNull()

    private suspend fun upload(token: String) {
        runCatching { api.registerDevice(DeviceBody(token, platform = "android")) }
    }

    /** 로그아웃했을 때: 이 기기로는 더 보내지 않게 서버에서 지운다 (로그아웃 직전 액세스 토큰으로) */
    private suspend fun signedOut(accessToken: String?) {
        pendingRoute.value = null
        // 떠 있는 알림(아이콘 숫자)도 지운다 (iOS updateIconBadge(0))
        NotificationManagerCompat.from(context).cancelAll()
        val token = deviceToken ?: return
        if (accessToken == null) return
        runCatching { api.unregisterDevice(URLEncoder.encode(token, "UTF-8").replace("+", "%20"), "Bearer $accessToken") }
    }

    // 표시

    val isAppInForeground: Boolean
        get() = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    val canPostNotifications: Boolean
        get() = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private val prefs = context.getSharedPreferences("push", Context.MODE_PRIVATE)

    /**
     * 알림 권한을 지금 물어야 하는지 (Android 13+). iOS 처럼 로그인하자마자가 아니라 처음 채팅방에 들어가거나 여행을 만들 때 한 번 묻는다.
     * 물었으면 [markPermissionAsked].
     */
    fun shouldAskPermission(): Boolean =
        isEnabled && Build.VERSION.SDK_INT >= 33 && !canPostNotifications && !prefs.getBoolean(ASKED_KEY, false)

    fun markPermissionAsked() {
        prefs.edit().putBoolean(ASKED_KEY, true).apply()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        listOf(
            NotificationChannel(PushChannels.CHAT, "채팅", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(PushChannels.CALL, "그룹콜", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(PushChannels.TRIP, "여행 초대·소식", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(PushChannels.FRIEND, "친구", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(PushChannels.SETTLEMENT, "정산", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(PushChannels.REMINDER, "다시 알림", NotificationManager.IMPORTANCE_DEFAULT),
        ).forEach(manager::createNotificationChannel)
    }

    /** 받은 알림을 띄운다. data 의 type·tripId·userId 는 누를 때 그대로 앱에 넘긴다 */
    /** number: 앱 아이콘 숫자 (서버가 «앱 아이콘에 숫자 표시» 를 켠 사람에게만 보낸다) */
    fun show(title: String?, body: String?, data: Map<String, String>, number: Int? = null, image: android.graphics.Bitmap? = null) {
        if (title.isNullOrBlank() && body.isNullOrBlank()) return
        if (!canPostNotifications) return
        val type = data["type"]
        val tripId = data["tripId"]
        val tap = Intent(context, MainActivity::class.java)
            .setAction("com.joonsby.travelmate.PUSH_${System.nanoTime()}")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtras(Bundle().apply { data.forEach { (k, v) -> putString(k, v) } })
        val id = if (type == "chat" && tripId != null) "chat-$tripId".hashCode() else System.currentTimeMillis().toInt()
        val pending = PendingIntent.getActivity(context, id, tap, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(context, PushRoute.channelFor(type))
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setColor(0xFF0B7194.toInt())
            .setContentTitle(title?.takeIf { it.isNotBlank() } ?: "여행짜자")
            .setContentText(body)
            .setStyle(
                if (image != null) NotificationCompat.BigPictureStyle().bigPicture(image).setSummaryText(body)
                else NotificationCompat.BigTextStyle().bigText(body),
            )
            .apply { if (image != null) setLargeIcon(image) }
            .setAutoCancel(true)
            .setContentIntent(pending)
            .apply { if (type == "chat" && tripId != null) addAction(ChatReplyReceiver.action(context, tripId, id)) }
            .apply { if (number != null) setNumber(number) }
            .setPriority(if (type == "chat" || type == "call") NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // 권한이 막 꺼졌으면 띄우지 않는다.
        }
    }

    /**
     * 앱 아이콘 숫자를 앱 안에서 맞춘다 (iOS updateIconBadge). Android 런처는 떠 있는 알림의 숫자로 그리므로
     * 가장 최근 알림의 숫자를 바꾸고, 0 이면 떠 있는 알림을 지운다. 다시 알림·통화 알림은 건드리지 않는다.
     */
    fun updateIconBadge(count: Int, shows: Boolean) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val ours = runCatching { manager.activeNotifications.toList() }.getOrDefault(emptyList())
            .filter { it.notification.channelId != PushChannels.REMINDER && it.notification.channelId != PushChannels.CALL }
        if (count <= 0) {
            ours.forEach { manager.cancel(it.tag, it.id) }
            return
        }
        if (!shows) return
        val newest = ours.maxByOrNull { it.postTime } ?: return
        if (newest.notification.number == count) return
        val updated = android.app.Notification.Builder.recoverBuilder(context, newest.notification)
            .setNumber(count).setOnlyAlertOnce(true).build()
        runCatching { manager.notify(newest.tag, newest.id, updated) }
    }

    /** 채팅 사진 알림에 붙일 사진 (서버가 서명된 주소 imagePath 를 보낸다). 받지 못하면 null */
    fun downloadImage(path: String?): android.graphics.Bitmap? {
        val url = config.resolve(path) ?: return null
        return runCatching {
            val connection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
            }
            try {
                if (connection.responseCode != 200) null
                else connection.inputStream.use { android.graphics.BitmapFactory.decodeStream(it) }
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    /** 이 채팅방의 지난 알림을 지운다 (앱이 띄운 것과 시스템이 띄운 thread 'trip-<id>' 모두) */
    fun removeDelivered(tripId: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val chatId = "chat-$tripId".hashCode()
        runCatching { manager.activeNotifications.toList() }.getOrDefault(emptyList())
            .filter { (it.tag == null && it.id == chatId) || (it.tag == "trip-$tripId" && it.notification.channelId == PushChannels.CHAT) }
            .forEach { manager.cancel(it.tag, it.id) }
    }

    /** 알림을 눌러 앱이 열렸을 때 (MainActivity). 처리할 알림이면 true */
    fun receiveTap(extras: Bundle?): Boolean {
        val route = PushRoute.from(extras?.getString("type"), extras?.getString("tripId")) ?: return false
        pendingRoute.value = route
        return true
    }

    private companion object {
        const val ASKED_KEY = "askedPermission"
    }
}
