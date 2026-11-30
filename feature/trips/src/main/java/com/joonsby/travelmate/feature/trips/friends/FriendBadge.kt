package com.joonsby.travelmate.feature.trips.friends

import com.joonsby.travelmate.core.data.SocialRepository
import com.joonsby.travelmate.core.model.FriendOverview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 아래 친구 탭의 배지: 받은 친구 요청 수 (iOS FriendRequestBadge).
 * 친구 목록·요청이 바뀌면(friendsChanged) 다시 받고, 친구 화면이 목록을 받을 때마다 그 값으로도 맞춘다.
 */
@Singleton
class FriendBadge @Inject constructor(private val repository: SocialRepository) {
    private val _count = MutableStateFlow(0)
    val count: StateFlow<Int> = _count.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** 초대 링크로 친구 요청을 받았을 때 친구 탭을 '받은 요청'으로 바꿔 달라는 표시 */
    val showsIncoming = MutableStateFlow(false)

    init {
        scope.launch { repository.friendsChanged.collect { refresh() } }
    }

    fun update(overview: FriendOverview) {
        _count.value = overview.incoming.size
    }

    /** 다시 받는다. 실패하면 그대로 둔다. */
    suspend fun refresh() {
        try {
            update(repository.overview())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun reset() {
        _count.value = 0
    }
}
