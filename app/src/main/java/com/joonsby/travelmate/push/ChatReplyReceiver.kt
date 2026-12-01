package com.joonsby.travelmate.push

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.joonsby.travelmate.R
import com.joonsby.travelmate.core.data.APP_SCOPE
import com.joonsby.travelmate.core.data.requireSuccess
import com.joonsby.travelmate.core.network.ChatApi
import com.joonsby.travelmate.core.network.ChatMessageIdBody
import com.joonsby.travelmate.core.network.ChatSendBody
import com.joonsby.travelmate.core.network.apiCall
import com.joonsby.travelmate.feature.trips.chat.ChatStore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named

/** 채팅 알림의 '답장': 앱을 열지 않고 그 방에 보내고 읽음 처리한 뒤 지난 알림을 지운다 */
@AndroidEntryPoint
class ChatReplyReceiver : BroadcastReceiver() {
    @Inject lateinit var api: ChatApi
    @Inject lateinit var push: PushManager
    @Inject lateinit var chat: ChatStore
    @Inject @Named(APP_SCOPE) lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val tripId = intent.getStringExtra(EXTRA_TRIP_ID) ?: return
        val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_TEXT)?.toString()?.trim()
        if (text.isNullOrEmpty()) return
        val pending = goAsync()
        scope.launch {
            try {
                val sent = runCatching {
                    withContext(Dispatchers.IO) { apiCall { api.send(tripId, ChatSendBody(body = text, clientId = UUID.randomUUID().toString())) } }
                }.getOrNull()
                if (sent != null) {
                    withContext(Dispatchers.Main) { chat.receive(sent) }
                    runCatching { withContext(Dispatchers.IO) { apiCall { api.markRead(tripId, ChatMessageIdBody(sent.id)).requireSuccess() } } }
                }
                // 보냈으면 지난 알림을 지운다. 실패하면 알림을 그대로 둬 다시 답장할 수 있게 한다
                if (sent != null) push.removeDelivered(tripId)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val KEY_TEXT = "reply"
        private const val EXTRA_TRIP_ID = "tripId"

        /** 채팅 알림에 붙일 '답장' 버튼 */
        fun action(context: Context, tripId: String, requestCode: Int): NotificationCompat.Action {
            val intent = Intent(context, ChatReplyReceiver::class.java).putExtra(EXTRA_TRIP_ID, tripId)
            // RemoteInput 이 글을 채워 넣으므로 MUTABLE 이어야 한다
            val pending = PendingIntent.getBroadcast(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            val input = RemoteInput.Builder(KEY_TEXT).setLabel("메시지 입력").build()
            return NotificationCompat.Action.Builder(R.drawable.ic_stat_notification, "답장", pending)
                .addRemoteInput(input)
                .setAllowGeneratedReplies(false)
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
                .build()
        }
    }
}
