package com.joonsby.travelmate.feature.trips.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.data.TripChange
import com.joonsby.travelmate.core.data.TripChangeBus
import com.joonsby.travelmate.core.data.TripRepository
import com.joonsby.travelmate.core.model.Trip
import com.joonsby.travelmate.core.model.TripDetail
import com.joonsby.travelmate.core.model.TripInvitation
import com.joonsby.travelmate.feature.trips.TripTabBadge
import com.joonsby.travelmate.feature.trips.currentUserId
import com.joonsby.travelmate.feature.trips.userFacingMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 여행 목록 화면의 상태와 동작 (iOS TripListViewModel) */
@HiltViewModel
class TripListViewModel @Inject constructor(
    private val repository: TripRepository,
    private val session: SessionManager,
    private val changes: TripChangeBus,
    private val badge: TripTabBadge,
) : ViewModel() {
    sealed interface State {
        data object Loading : State
        data class Loaded(val trips: List<Trip>) : State
        data class Failed(val message: String) : State
    }

    var state by mutableStateOf<State>(State.Loading)
        private set

    /** 길게 눌러 고른 일(수정 정보 불러오기·삭제·나가기)이 실패했을 때 */
    var actionError by mutableStateOf<String?>(null)

    /** 휴지통에 있는 내 여행 수 (목록 아래 '휴지통' 줄) */
    var trashCount by mutableIntStateOf(0)
        private set

    /** 방금 휴지통으로 옮긴 여행 (아래쪽 알림의 '되돌리기'로 되살린다. 4초 뒤 사라진다) */
    var movedToTrash by mutableStateOf<Trip?>(null)
        private set
    private var toastJob: Job? = null

    val loadedTrips: List<Trip> get() = (state as? State.Loaded)?.trips.orEmpty()

    init {
        viewModelScope.launch { load() }
    }

    /** 목록을 불러온다. 이미 목록이 있으면 그대로 둔 채 다시 요청한다. */
    suspend fun load() {
        if (state !is State.Loaded) state = State.Loading
        try {
            // 여행 목록·휴지통 개수·받은 초대를 한꺼번에 받는다.
            coroutineScope {
                val trash = async { loadTrashCount() }
                val invites = async { loadInvitations() }
                state = State.Loaded(repository.trips())
                updateTodoBadge()
                trash.await()
                invites.await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (state !is State.Loaded) state = State.Failed(userFacingMessage(e, "여행을 불러오지 못했어요."))
        }
    }

    private suspend fun loadTrashCount() {
        runCatching { repository.trash() }.onSuccess { trashCount = it.size }
    }

    /** 여행 정보 수정 시트에 넣을 정보 (멤버 목록까지) */
    suspend fun loadDetail(trip: Trip): TripDetail? = try {
        repository.trip(trip.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        actionError = userFacingMessage(e, "여행 정보를 불러오지 못했어요.")
        null
    }

    /** 방장이면 휴지통으로 옮기고, 멤버면 여행에서 나간다. 성공하면 목록에서 바로 뺀다. */
    fun remove(trip: Trip) {
        viewModelScope.launch {
            try {
                if (trip.isOwner) repository.moveToTrash(trip.id) else repository.removeMember(trip.id, session.currentUserId())
                (state as? State.Loaded)?.let { state = State.Loaded(it.trips.filter { t -> t.id != trip.id }) }
                if (trip.isOwner) {
                    trashCount += 1
                    showTrashToast(trip)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                actionError = userFacingMessage(e, if (trip.isOwner) "여행을 삭제하지 못했어요." else "여행에서 나가지 못했어요.")
            }
        }
    }

    private fun showTrashToast(trip: Trip) {
        movedToTrash = trip
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(4_000)
            movedToTrash = null
        }
    }

    /** 방금 휴지통으로 옮긴 여행을 되돌린다. */
    fun undoMoveToTrash() {
        val trip = movedToTrash ?: return
        movedToTrash = null
        toastJob?.cancel()
        viewModelScope.launch {
            try {
                repository.restore(trip.id)
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                actionError = userFacingMessage(e, "여행을 되돌리지 못했어요.")
            }
        }
    }

    // 받은 여행 초대

    /** 내가 받은 여행 초대 (목록 맨 위에 수락·거절 카드로) */
    var invitations by mutableStateOf<List<TripInvitation>>(emptyList())
        private set

    // invitations 선언 뒤에 둔다 (Main.immediate 라 바로 실행된다).
    init {
        // 탭 배지가 앱으로 돌아왔을 때 새 초대 수를 받으면 목록 위 초대 카드도 맞춘다.
        viewModelScope.launch {
            badge.count.collect { if (it != invitations.size) loadInvitations() }
        }
        // 여행 상세에서 정산이 바뀌면 그 여행 카드의 할 일과 탭 숫자를 바로 고친다 (다시 불러오지 않고)
        viewModelScope.launch {
            changes.settlementTodos.collect { (tripId, todo) ->
                val trips = (state as? State.Loaded)?.trips ?: return@collect
                val index = trips.indexOfFirst { it.id == tripId }
                if (index < 0 || trips[index].settlementTodo == todo) return@collect
                state = State.Loaded(trips.toMutableList().also { it[index] = it[index].copy(settlementTodo = todo) })
                updateTodoBadge()
            }
        }
    }

    private fun updateTodoBadge() {
        badge.settlementTodos.value = loadedTrips.sumOf { it.settlementTodo?.total ?: 0 }
    }

    /** 초대 수락·거절 결과 알림 */
    var toast by mutableStateOf<String?>(null)

    suspend fun loadInvitations() {
        runCatching { repository.myInvitations() }.onSuccess {
            invitations = it
            badge.count.value = it.size
        }
    }

    /** 수락하면 멤버가 된다. 들어간 여행을 돌려준다. */
    suspend fun accept(invitation: TripInvitation, showsToast: Boolean = true): Trip? = try {
        val trip = repository.acceptInvitation(invitation.id)
        invitations = invitations.filterNot { it.id == invitation.id }
        badge.count.value = invitations.size
        if (showsToast) toast = "‘${trip.title}’ 여행에 함께해요"
        load()
        trip
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        actionError = userFacingMessage(e, "초대를 수락하지 못했어요.")
        loadInvitations()
        null
    }

    suspend fun decline(invitation: TripInvitation): Boolean = try {
        repository.declineInvitation(invitation.id)
        invitations = invitations.filterNot { it.id == invitation.id }
        badge.count.value = invitations.size
        toast = "여행 초대를 거절했어요"
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        actionError = userFacingMessage(e, "초대를 거절하지 못했어요.")
        false
    }

    /** 받은 초대 코드로 초대를 받는다. 실패하면 오류 문구를 돌려준다. */
    suspend fun claim(code: String): Result<TripInvitation> = runCatching { repository.claimInviteLink(code) }
        .onSuccess { loadInvitations() }

    /** 이 기기에서 여행을 만들거나 바꿨을 때 다른 화면도 다시 불러오게 알린다. */
    fun notifyChanged(tripId: String?) = changes.post(TripChange(tripId, TripChange.Scope.Trip))
}
