package com.joonsby.travelmate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joonsby.travelmate.core.data.AppSettings
import com.joonsby.travelmate.core.data.Appearance
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.data.SessionState
import com.joonsby.travelmate.core.network.OfflineStatus
import com.joonsby.travelmate.feature.trips.TripTabBadge
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RootViewModel @Inject constructor(
    private val session: SessionManager,
    settings: AppSettings,
    offlineStatus: OfflineStatus,
    private val tripBadge: TripTabBadge,
    private val friendBadge: com.joonsby.travelmate.feature.trips.friends.FriendBadge,
    /** 푸시: 누른 알림의 화면 열기, 알림 권한 묻기 */
    val push: com.joonsby.travelmate.push.PushManager,
    /** 링크로 받은 친구·여행 초대 */
    val deepLinks: com.joonsby.travelmate.deeplink.DeepLinkCenter,
    /** 업데이트 안내 */
    val updates: com.joonsby.travelmate.update.AppUpdateCenter,
    /** 알림함 (앱으로 돌아올 때 다시 받는다) */
    val inbox: com.joonsby.travelmate.feature.trips.notifications.NotificationInbox,
    private val trips: com.joonsby.travelmate.core.data.TripRepository,
    private val social: com.joonsby.travelmate.core.data.SocialRepository,
) : ViewModel() {
    /** 알림 설정의 «앱 아이콘에 숫자 표시» */
    val showsIconBadge: StateFlow<Boolean> = social.showsIconBadge

    /** 로그인 뒤 한 번: 서버의 «앱 아이콘 숫자» 설정을 읽어 둔다 (iOS loadIconBadgeSetting) */
    suspend fun loadIconBadgeSetting() { runCatching { social.notificationSettings() } }

    /** 알림으로 여는 여행을 먼저 받아 본다. 못 받으면 null (내 여행 목록에 머문다 · iOS 와 같음) */
    suspend fun fetchTrip(id: String): com.joonsby.travelmate.core.model.Trip? = runCatching { trips.trip(id).trip }.getOrNull()

    val state: StateFlow<SessionState> = session.state
    val isShowingSavedData: StateFlow<Boolean> = offlineStatus.isShowingSavedData
    val appearance: StateFlow<Appearance> = settings.appearance
        .stateIn(viewModelScope, SharingStarted.Eagerly, Appearance.System)

    /** 아래 '내 여행' 탭 배지 숫자 */
    val tripBadgeCount: StateFlow<Int> = kotlinx.coroutines.flow.combine(tripBadge.count, tripBadge.settlementTodos) { a, b -> a + b }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    /** 아래 '친구' 탭 배지: 받은 친구 요청 수 */
    val friendBadgeCount: StateFlow<Int> = friendBadge.count

    init {
        // 앱을 켜면 저장된 토큰으로 자동 로그인한다.
        viewModelScope.launch { session.restore() }
        // 로그아웃하면 배지를 지운다.
        viewModelScope.launch {
            session.state.collect { if (it !is SessionState.SignedIn) { tripBadge.count.value = 0; tripBadge.settlementTodos.value = 0; friendBadge.reset() } }
        }
    }

    /** 로그인했을 때·앱으로 돌아왔을 때 받은 초대 수를 다시 받는다. */
    fun refreshBadges() = viewModelScope.launch {
        tripBadge.refresh()
        friendBadge.refresh()
    }

    fun retryRestore() = viewModelScope.launch { session.restore() }

    fun logout() = viewModelScope.launch { session.logout() }
}
