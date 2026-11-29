package com.joonsby.travelmate.feature.trips.notifications

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.joonsby.travelmate.core.data.ChatSocket
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.data.SessionState
import com.joonsby.travelmate.core.data.SocialRepository
import com.joonsby.travelmate.core.model.InboxNotification
import com.joonsby.travelmate.feature.trips.userFacingMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 알림함 상태 (iOS NotificationInbox): 종 아이콘의 숫자와 알림 목록. 로그인한 동안 하나.
 * 새 알림은 실시간 연결("inbox" 패킷)·앱으로 돌아올 때 숫자를 받는다.
 */
@Singleton
class NotificationInbox @Inject constructor(
    private val repository: SocialRepository,
    session: SessionManager,
    socket: ChatSocket,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** 아직 받지 않았으면 null */
    var items by mutableStateOf<List<InboxNotification>?>(null)
        private set
    var unreadCount by mutableIntStateOf(0)
        private set
    var errorMessage by mutableStateOf<String?>(null)

    init {
        // 로그인할 때 (다른 계정이면 전에 받은 알림을 비운다)
        scope.launch {
            session.state.distinctUntilChangedBy { (it as? SessionState.SignedIn)?.user?.id }.collect { state ->
                items = null
                unreadCount = 0
                errorMessage = null
                if (state is SessionState.SignedIn) refresh()
            }
        }
        scope.launch {
            socket.packets.collect { packet -> if (packet.type == "inbox") packet.unreadCount?.let(::receive) }
        }
    }

    suspend fun refresh() {
        try {
            val page = repository.inbox()
            items = page.notifications
            unreadCount = page.unreadCount
            errorMessage = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (items == null) errorMessage = userFacingMessage(e, "알림을 불러오지 못했어요.")
        }
    }

    /** 실시간 연결로 받은 안 읽은 수. 목록을 이미 받았으면 새 알림을 받으러 간다. */
    fun receive(count: Int) {
        unreadCount = count
        if (items != null) scope.launch { refresh() }
    }

    suspend fun markRead(item: InboxNotification) {
        if (item.read) return
        items = items?.map { if (it.id == item.id) it.copy(read = true) else it }
        unreadCount = maxOf(unreadCount - 1, 0)
        runCatching { repository.markInboxRead(item.id) }.onSuccess { unreadCount = it }
    }

    suspend fun markAllRead() {
        val before = items
        val previous = unreadCount
        items = items?.map { it.copy(read = true) }
        unreadCount = 0
        try {
            unreadCount = repository.markInboxAllRead()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            items = before
            unreadCount = previous
            errorMessage = userFacingMessage(e, "모두 읽음으로 바꾸지 못했어요.")
        }
    }

    /** 밀어서 삭제. 실패하면 되돌린다. */
    suspend fun delete(item: InboxNotification) {
        val list = items ?: return
        val index = list.indexOf(item).takeIf { it >= 0 } ?: return
        items = list - item
        if (!item.read) unreadCount = maxOf(unreadCount - 1, 0)
        try {
            unreadCount = repository.deleteInbox(item.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            items = items?.toMutableList()?.also { it.add(minOf(index, it.size), item) }
            if (!item.read) unreadCount += 1
            errorMessage = userFacingMessage(e, "알림을 지우지 못했어요.")
        }
    }
}

/** 화면이 알림함을 받아 가는 통로: `hiltViewModel<NotificationInboxViewModel>().inbox` */
@HiltViewModel
class NotificationInboxViewModel @Inject constructor(val inbox: NotificationInbox) : ViewModel()
