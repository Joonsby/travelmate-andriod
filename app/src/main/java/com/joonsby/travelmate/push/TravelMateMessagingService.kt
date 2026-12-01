package com.joonsby.travelmate.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.joonsby.travelmate.feature.trips.TripTabBadge
import com.joonsby.travelmate.feature.trips.chat.ChatStore
import com.joonsby.travelmate.feature.trips.friends.FriendBadge
import com.joonsby.travelmate.feature.trips.notifications.NotificationInbox
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** FCM 수신: 새 토큰을 서버에 올리고, 받은 알림을 띄운다 */
@AndroidEntryPoint
class TravelMateMessagingService : FirebaseMessagingService() {
    @Inject lateinit var push: PushManager
    @Inject lateinit var chat: ChatStore
    @Inject lateinit var inbox: NotificationInbox
    @Inject lateinit var friendBadge: FriendBadge
    @Inject lateinit var tripBadge: TripTabBadge

    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onNewToken(token: String) {
        push.onNewToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val type = data["type"]
        val route = PushRoute.from(type, data["tripId"])
        if (push.isAppInForeground) {
            main.launch {
                // 채팅·통화가 아닌 알림은 알림함에도 쌓이므로 종 숫자를, 친구·여행 초대는 탭 배지를 다시 받는다.
                if (route !is PushRoute.Chat) runCatching { inbox.refresh() }
                if (route == PushRoute.Friends || type == "invite") {
                    runCatching { friendBadge.refresh() }
                    runCatching { tripBadge.refresh() }
                }
            }
            // 지금 그 채팅방을 보고 있으면 채팅 알림은 띄우지 않는다. (통화 알림은 띄운다)
            if (type == "chat" && route is PushRoute.Chat && route.tripId == chat.activeTripId) return
        }
        val notification = message.notification
        push.show(
            title = notification?.title ?: data["title"],
            body = notification?.body ?: data["body"],
            data = data,
            number = notification?.notificationCount,
            // 사진 메시지면 사진을 붙인다 (onMessageReceived 는 작업 스레드라 바로 받는다)
            image = if (type == "chat") push.downloadImage(data["imagePath"]) else null,
        )
    }
}
