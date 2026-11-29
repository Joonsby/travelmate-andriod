package com.joonsby.travelmate.deeplink

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import com.joonsby.travelmate.core.data.TripChange
import com.joonsby.travelmate.core.data.TripChangeBus
import com.joonsby.travelmate.core.data.TripRepository
import com.joonsby.travelmate.core.model.Trip
import com.joonsby.travelmate.core.model.TripInvitation
import com.joonsby.travelmate.feature.trips.TripTabBadge
import com.joonsby.travelmate.feature.trips.statusCode
import com.joonsby.travelmate.feature.trips.userFacingMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/** 여행 초대 링크로 들어왔을 때: 내 계정으로 초대를 받고 "함께할까요?" 를 묻는다 (iOS SignedInTabs.claimPendingTripInvite) */
@HiltViewModel
class LinkInviteViewModel @Inject constructor(
    val deepLinks: DeepLinkCenter,
    private val repository: TripRepository,
    private val badge: TripTabBadge,
    private val changes: TripChangeBus,
) : ViewModel() {
    /** 함께할지 물을 초대 */
    var invitation by mutableStateOf<TripInvitation?>(null)
    /** '여행 초대' 확인창 문구 */
    var message by mutableStateOf<String?>(null)
    var toast by mutableStateOf<String?>(null)

    /** 내 여행 탭으로 옮겨 달라는 신호 (화면이 처리하고 false 로 돌린다) */
    var opensTrips by mutableStateOf(false)

    /**
     * 받은 초대 코드를 처리한다. 코드를 지우면 이를 지켜보던 화면 효과가 다시 시작되므로,
     * 요청은 화면이 아니라 ViewModel 범위에서 보낸다 (중간에 취소되지 않게).
     */
    fun claimPending() {
        val code = deepLinks.pendingTripInviteCode.value ?: return
        deepLinks.setTripInviteCode(null)
        viewModelScope.launch { if (claim(code)) opensTrips = true }
    }

    private suspend fun claim(code: String): Boolean {
        return try {
            val claimed = repository.claimInviteLink(code)
            runCatching { badge.refresh() }
            changes.post(TripChange(null, TripChange.Scope.Trip))
            invitation = claimed
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.statusCode == 409) {
                message = "이미 함께하고 있는 여행이에요. 내 여행에서 확인해 보세요."
                true
            } else {
                message = userFacingMessage(e, "초대를 확인하지 못했어요. 잠시 후 다시 시도해 주세요.")
                false
            }
        }
    }

    /** 함께하면 들어간 여행, 거절했거나 실패하면 null */
    suspend fun answer(invitation: TripInvitation, accept: Boolean): Trip? {
        return try {
            val trip = if (accept) repository.acceptInvitation(invitation.id) else { repository.declineInvitation(invitation.id); null }
            this.invitation = null
            if (!accept) toast = "여행 초대를 거절했어요"
            runCatching { badge.refresh() }
            changes.post(TripChange(null, TripChange.Scope.Trip))
            trip
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            this.invitation = null
            message = userFacingMessage(e, if (accept) "초대를 수락하지 못했어요." else "초대를 거절하지 못했어요.")
            null
        }
    }

    fun later() {
        invitation = null
        toast = "내 여행 탭에서 언제든 답할 수 있어요"
    }
}
