package com.joonsby.travelmate.feature.trips.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.joonsby.travelmate.core.data.PlaceRepository
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.data.TripChange
import com.joonsby.travelmate.core.data.TripChangeBus
import com.joonsby.travelmate.core.data.TripRepository
import com.joonsby.travelmate.core.model.ChecklistChange
import com.joonsby.travelmate.core.model.ChecklistDraft
import com.joonsby.travelmate.core.model.ChecklistItem
import com.joonsby.travelmate.core.model.ChecklistKind
import com.joonsby.travelmate.core.model.Friend
import com.joonsby.travelmate.core.model.ItineraryDraft
import com.joonsby.travelmate.core.model.ItineraryItem
import com.joonsby.travelmate.core.model.LatLng
import com.joonsby.travelmate.core.model.PendingTripInvitation
import com.joonsby.travelmate.core.model.Trip
import com.joonsby.travelmate.core.model.TripDetail
import com.joonsby.travelmate.core.model.TripMember
import com.joonsby.travelmate.core.model.days
import com.joonsby.travelmate.core.model.schedule
import com.joonsby.travelmate.feature.trips.TripDetailRoute
import com.joonsby.travelmate.feature.trips.currentUserId
import com.joonsby.travelmate.feature.trips.statusCode
import com.joonsby.travelmate.feature.trips.userFacingMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import com.joonsby.travelmate.core.model.wonText
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 일정 동선의 한 지점: 그날 장소가 있는 일정의 순번(1부터)과 일차 */
data class RouteStop(val number: Int, val dayIndex: Int, val item: ItineraryItem) {
    val id: String get() = item.id
    val latitude: Double get() = item.latitude ?: 0.0
    val longitude: Double get() = item.longitude ?: 0.0
}

/** 여행 상세: 여행 정보·멤버·일정·준비물 (iOS TripDetailViewModel. 경비는 Phase 3) */
@HiltViewModel
class TripDetailViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: TripRepository,
    private val places: PlaceRepository,
    private val session: SessionManager,
    private val changes: TripChangeBus,
    private val settings: com.joonsby.travelmate.core.data.AppSettings,
    private val payouts: com.joonsby.travelmate.core.data.PayoutRepository,
) : ViewModel() {
    enum class Tab { Itinerary, Checklist, Expenses, Members }

    private val route = savedStateHandle.toRoute<TripDetailRoute>()

    /** 채팅 공유 카드에서 열 때 보여 줄 탭 (보여 준 뒤 consumeRequestedTab) */
    val requestedTab: kotlinx.coroutines.flow.StateFlow<String?> = savedStateHandle.getStateFlow(com.joonsby.travelmate.feature.trips.OPEN_TAB_KEY, null)
    fun consumeRequestedTab() { savedStateHandle[com.joonsby.travelmate.feature.trips.OPEN_TAB_KEY] = null }

    /** AI 남은 횟수·주변 추천 (일정 탭과 AI 화면이 함께 쓴다) */
    val ai = com.joonsby.travelmate.feature.trips.ai.TripAI(repository, { trip.id }, { items })

    /** AI 기능에 정보를 보내는 데 동의했는지 (이 기기에 저장) */
    val aiConsent: kotlinx.coroutines.flow.StateFlow<Boolean?> = settings.aiConsent
        .map<Boolean, Boolean?> { it }
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, null)

    fun grantAIConsent() = viewModelScope.launch { settings.setAIConsent(true) }

    /** 화면(시트)이 닫혀도 멈추지 않는 AI 요청 */
    fun launchAI(block: suspend () -> Unit) = viewModelScope.launch { block() }

    var detail by mutableStateOf(TripDetail(route.toTrip(), emptyList()))
        private set
    var items by mutableStateOf<List<ItineraryItem>>(emptyList())
        private set
    var expenses by mutableStateOf<List<com.joonsby.travelmate.core.model.Expense>>(emptyList())
        private set
    var checklist by mutableStateOf<List<ChecklistItem>>(emptyList())
        private set
    var checklistError by mutableStateOf<String?>(null)
        private set
    var hasLoaded by mutableStateOf(false)
        private set
    var isBusy by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)

    /** 완료 알림 (토스트) */
    var notice by mutableStateOf<String?>(null)

    /** 여행이 지워졌거나 멤버에서 빠져 이 화면을 닫아야 할 때 */
    var isClosed by mutableStateOf(false)
        private set

    /** 일정을 지우는 중인 개수 (화면을 덮어 다른 조작을 막는다) */
    var deletingCount by mutableStateOf<Int?>(null)
        private set

    val currentUserId: String get() = session.currentUserId()
    val trip: Trip get() = detail.trip
    val members: List<TripMember> get() = detail.members
    val isOwner: Boolean get() = trip.isOwner
    val isPastTrip: Boolean get() = trip.schedule().isPast
    val days: List<String> get() = trip.days

    init {
        viewModelScope.launch { load() }
    }

    fun member(id: String?): TripMember? = members.firstOrNull { it.id == id }

    /** 경비·정산에서 찾을 사람: 지금 멤버, 없으면 나간 멤버(이름 뒤에 «(나감)») */
    fun person(id: String?): TripMember? = member(id)
        ?: detail.formerMembers.firstOrNull { it.id == id }?.let { TripMember(it.id, "${it.nickname}(나감)", it.profileImageUrl) }

    /** "나" / 닉네임 / "나간 멤버" */
    fun displayName(id: String?): String = when {
        id == null -> "알 수 없음"
        id == currentUserId -> "나"
        else -> person(id)?.nickname ?: "나간 멤버"
    }

    fun items(day: String): List<ItineraryItem> = items.filter { it.dayDate == day }

    /** 같은 날 같은 시간에 이미 있는 일정 */
    fun conflictingItem(day: String, startTime: String?, excluding: String?): ItineraryItem? =
        startTime?.let { time -> items.firstOrNull { it.dayDate == day && it.startTime == time && it.id != excluding } }

    /** 지도에 그릴 동선. 그날 장소가 있는 일정만, 일정 순서대로 1번부터 */
    fun routeStops(day: String? = null): List<RouteStop> = days.flatMapIndexed { dayIndex, date ->
        if (day != null && day != date) emptyList()
        else items(date).filter { it.hasCoordinate }.mapIndexed { index, item -> RouteStop(index + 1, dayIndex, item) }
    }

    suspend fun load() {
        try {
            coroutineScope {
                val detail = async { repository.trip(trip.id) }
                val items = async { repository.itinerary(trip.id) }
                val expenses = async { repository.expenses(trip.id) }
                val settlement = async { repository.settlement(trip.id) }
                this@TripDetailViewModel.detail = detail.await()
                this@TripDetailViewModel.items = items.await()
                this@TripDetailViewModel.expenses = expenses.await()
                updateSettlementState(settlement.await())
            }
            hasLoaded = true
            errorMessage = null
            coroutineScope {
                launch { loadPayouts() }
                launch { loadChecklist() }
                launch { loadInvitations() }
                launch { ai.loadSaved() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 다른 기기에서 삭제됐거나 멤버에서 빠진 여행
            if (e.statusCode == 404) isClosed = true else errorMessage = userFacingMessage(e, "여행 정보를 불러오지 못했습니다.")
        }
    }

    /** 한 번에 하나만. 실패하면 errorMessage 에 남긴다. */
    private suspend fun perform(operation: suspend () -> Unit): Boolean {
        if (isBusy) return false
        isBusy = true
        errorMessage = null
        return try {
            operation()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = userFacingMessage(e)
            false
        } finally {
            isBusy = false
        }
    }

    private fun notify(scope: TripChange.Scope) = changes.post(TripChange(trip.id, scope))

    // 경비

    /** 경비를 저장하려다 계좌가 없어 막혔으면 true. 경비 탭이 계좌 등록 화면을 띄운다. */
    var needsAccount by mutableStateOf(false)

    /** 경비를 등록하려면 내 계좌가 있어야 한다. 확인에 실패하면 막지 않고 서버가 저장할 때 다시 막는다(428). */
    suspend fun hasMyAccount(): Boolean = runCatching { payouts.myPayout().hasAccount }.getOrDefault(true)

    /** 지출 내역 날짜별 묶음. 날짜를 기록한 경비가 없으면 null (한 목록으로) */
    val expenseGroups get() = com.joonsby.travelmate.core.model.ExpenseDayGroup.group(expenses, days)

    /** 경비 저장. 다른 멤버가 먼저 고쳤으면(409) 최신 내용을 다시 불러오고, 계좌가 없으면(428) 계좌 등록으로 보낸다. */
    suspend fun saveExpense(draft: com.joonsby.travelmate.core.model.ExpenseDraft, editingId: String?): Boolean {
        if (isBusy) return false
        isBusy = true
        errorMessage = null
        return try {
            if (editingId != null) repository.updateExpense(trip.id, editingId, draft) else repository.createExpense(trip.id, draft)
            reloadExpensesAndSettlement()
            notify(TripChange.Scope.Expenses)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            when (e.statusCode) {
                428 -> needsAccount = true
                409 -> runCatching { reloadExpensesAndSettlement() }
            }
            val field = (e as? com.joonsby.travelmate.core.network.ApiError.Server)?.fieldErrors?.values?.firstOrNull()
            errorMessage = if (e.statusCode == 400 && field != null) field else userFacingMessage(e)
            false
        } finally {
            isBusy = false
        }
    }

    /** 경비 하나를 서버에서 다시 불러온다 (상세 화면). 지워졌으면 목록에서 뺀다. */
    suspend fun refreshExpense(id: String) {
        try {
            val fresh = repository.expense(trip.id, id)
            if (expenses.firstOrNull { it.id == id } != fresh) {
                expenses = expenses.map { if (it.id == id) fresh else it }
                reloadSettlement()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.statusCode == 404) {
                expenses = expenses.filterNot { it.id == id }
                reloadSettlement()
            }
        }
    }

    suspend fun reloadExpenses() {
        runCatching { reloadExpensesAndSettlement() }
    }

    private suspend fun reloadExpensesAndSettlement() = coroutineScope {
        val e = async { repository.expenses(trip.id) }
        val s = async { repository.settlement(trip.id) }
        expenses = e.await()
        updateSettlementState(s.await())
    }

    // 정산

    var settlement by mutableStateOf(com.joonsby.travelmate.core.model.Settlement.Empty)
        private set

    /** 채팅 정산 카드의 자세히 보기로 들어왔을 때 정산 자세히 화면을 바로 연다 */
    var opensSettlementDetail by mutableStateOf(false)

    /** 멤버별 받을 방법 (회원 id → 방법). 등록한 사람만 있다. */
    var payoutMethods by mutableStateOf<Map<String, com.joonsby.travelmate.core.model.PayoutMethod>>(emptyMap())
        private set

    val settlementTodo get() = settlement.todo(currentUserId)

    /** 내가 보냈어요·받았어요를 누르면 서버가 내 앱에는 알리지 않으므로, 여행 목록(배지)에 직접 알린다 */
    private fun updateSettlementState(new: com.joonsby.travelmate.core.model.Settlement) {
        if (new == settlement) return
        settlement = new
        changes.postSettlementTodo(trip.id, new.todo(currentUserId))
    }

    /** 정산 결과 다시 계산 (당겨서 새로 고침) */
    suspend fun reloadSettlement() {
        try {
            reloadExpensesAndSettlement()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = userFacingMessage(e, "정산 결과를 불러오지 못했어요.")
        }
    }

    fun payout(userId: String) = payoutMethods[userId]?.takeUnless { it.isEmpty }

    suspend fun loadPayouts() {
        runCatching { payouts.tripPayouts(trip.id) }.onSuccess { list -> payoutMethods = list.associateBy { it.userId } }
    }

    private suspend fun updateSettlement(success: String, operation: suspend () -> com.joonsby.travelmate.core.model.Settlement) {
        var updated: com.joonsby.travelmate.core.model.Settlement? = null
        if (perform { updated = operation() }) {
            updated?.let { updateSettlementState(it) }
            notice = success
        }
    }

    suspend fun markSent(t: com.joonsby.travelmate.core.model.Settlement.Transfer) =
        updateSettlement("${displayName(t.to)}님에게 보냈다고 알렸어요") { repository.markSent(trip.id, t.to, t.amount) }

    suspend fun cancelSent(t: com.joonsby.travelmate.core.model.Settlement.Transfer) =
        updateSettlement("보냈어요 표시를 취소했어요") { repository.cancelSent(trip.id, t.to) }

    suspend fun confirmReceived(t: com.joonsby.travelmate.core.model.Settlement.Transfer) =
        updateSettlement("${displayName(t.from)}님의 송금을 받았다고 표시했어요") { repository.confirmReceived(trip.id, t.from, t.amount) }

    suspend fun disputeReceived(t: com.joonsby.travelmate.core.model.Settlement.Transfer) =
        updateSettlement("${displayName(t.from)}님에게 아직 못 받았다고 알렸어요") { repository.dispute(trip.id, t.from) }

    suspend fun reaffirmSent(t: com.joonsby.travelmate.core.model.Settlement.Transfer) =
        updateSettlement("${displayName(t.to)}님에게 다시 확인해 달라고 알렸어요") { repository.reaffirm(trip.id, t.to) }

    /** 다른 앱으로 보낼 정산 글. 받는 사람이 읽으므로 "나" 대신 닉네임 */
    fun settlementShareText(): String {
        val nick = { id: String -> person(id)?.nickname ?: "멤버" }
        val lines = mutableListOf("[${trip.title}] 정산 계산", "총 지출 ${settlement.total.wonText}")
        if (settlement.transfers.isEmpty()) lines += "주고받을 돈이 없어요."
        else {
            lines += "이렇게 보내면 돼요"
            lines += settlement.transfers.map { "• ${nick(it.from)} → ${nick(it.to)} ${it.amount.wonText}" }
        }
        lines += "(여행짜자에서 기록한 경비로 계산한 금액이에요)"
        return lines.joinToString("\n")
    }

    /** 나간 멤버가 들어간 경비는 서버가 고치거나 지우지 못하게 막는다 */
    fun involvesFormer(expense: com.joonsby.travelmate.core.model.Expense): Boolean {
        val left = detail.formerMembers.map { it.id }.toSet()
        return expense.paidBy in left || expense.shares.any { it.userId in left }
    }

    fun canEdit(expense: com.joonsby.travelmate.core.model.Expense) = !involvesFormer(expense)

    /** 경비를 지울 수 있는지: 등록한 사람만. 등록한 사람이 탈퇴해 비어 있으면 방장. (서버도 같은 규칙) */
    fun canDelete(expense: com.joonsby.travelmate.core.model.Expense) =
        canEdit(expense) && (expense.createdBy?.let { it == currentUserId } ?: isOwner)

    fun deleteRestriction(expense: com.joonsby.travelmate.core.model.Expense) = when {
        involvesFormer(expense) -> "나간 멤버가 들어간 경비는 정산이 끝난 상태라 고치거나 지울 수 없어요."
        else -> expense.createdBy?.let { "경비 삭제는 등록한 ${displayName(it)}님만 할 수 있어요." } ?: "경비 삭제는 방장만 할 수 있어요."
    }

    suspend fun deleteExpense(expense: com.joonsby.travelmate.core.model.Expense): Boolean = perform {
        repository.deleteExpense(trip.id, expense.id)
        reloadExpensesAndSettlement()
        notify(TripChange.Scope.Expenses)
    }

    // 공유: 멤버 채팅방(카드) 또는 다른 앱(글)

    /** 공유할 것: 채팅 카드 종류("itinerary"·"expense"·"settlement")·대상·이름·다른 앱으로 보낼 글 */
    data class ShareRequest(val kind: String, val targetId: String?, val label: String, val text: String)

    /** 어디에 공유할지 고르는 창 */
    var shareRequest by mutableStateOf<ShareRequest?>(null)

    fun share(item: ItineraryItem) { shareRequest = ShareRequest("itinerary", item.id, "'${item.title}' 일정", shareText(item)) }
    fun share(expense: com.joonsby.travelmate.core.model.Expense) { shareRequest = ShareRequest("expense", expense.id, "'${expense.title}' 경비", shareText(expense)) }
    fun shareSettlement() { shareRequest = ShareRequest("settlement", null, "정산 결과", settlementShareText()) }

    /** 이 여행 채팅방에 카드로 올린다 */
    suspend fun shareToChat(request: ShareRequest, chat: com.joonsby.travelmate.feature.trips.chat.ChatStore) {
        if (chat.share(request.kind, request.targetId, trip.id)) notice = "${request.label}을 채팅방에 공유했어요"
        else errorMessage = "채팅방에 공유하지 못했어요. 잠시 후 다시 시도해 주세요."
    }

    /** 다른 앱으로 보낼 경비 글 */
    fun shareText(expense: com.joonsby.travelmate.core.model.Expense): String {
        val amount = expense.originalText?.let { "$it (약 ${expense.amount.wonText})" } ?: expense.amount.wonText
        val lines = mutableListOf("[${trip.title}] 경비 · ${expense.expenseCategory.title}", "${expense.title} $amount")
        var detail = "${member(expense.paidBy)?.nickname ?: "멤버"} 결제"
        if (expense.shares.size > 1) detail += " · ${expense.shares.size}명이 나눠 내요"
        lines += detail
        if (expense.shares.size > 1) lines += expense.shares.map { "• ${member(it.userId)?.nickname ?: "멤버"} ${it.amount.wonText}" }
        return lines.joinToString("\n")
    }

    // 장소 사진 (일정 카드·장소 정보 시트가 함께 쓴다)

    private val placePhotoCache = mutableMapOf<String, List<com.joonsby.travelmate.core.model.PlacePhoto>>()
    private val placePhotoRequests = mutableMapOf<String, kotlinx.coroutines.Deferred<Result<List<com.joonsby.travelmate.core.model.PlacePhoto>>>>()

    fun cachedPlacePhotos(key: String) = placePhotoCache[key]

    fun placePhotoKey(item: ItineraryItem) = "${item.id}|${item.placeName.orEmpty()}|${item.latitude}|${item.longitude}"

    suspend fun placePhotos(item: ItineraryItem): List<com.joonsby.travelmate.core.model.PlacePhoto> {
        val key = placePhotoKey(item)
        placePhotoCache[key]?.let { return it }
        val request = placePhotoRequests.getOrPut(key) {
            viewModelScope.async(start = kotlinx.coroutines.CoroutineStart.LAZY) {
                try {
                    Result.success(repository.placePhotos(trip.id, item.id).also { placePhotoCache[key] = it })
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                } finally {
                    placePhotoRequests.remove(key)
                }
            }
        }
        return request.await().getOrThrow()
    }

    // 캘린더

    /** 기기 캘린더에 넣는다. item 이 없으면 여행 기간과 모든 일정을 넣는다. (권한은 화면이 먼저 받는다) */
    suspend fun addToCalendar(resolver: android.content.ContentResolver, only: ItineraryItem? = null) {
        val entries = com.joonsby.travelmate.core.model.CalendarExport.entries(trip, only?.let { listOf(it) } ?: items, includesTrip = only == null)
        notice = try {
            val count = CalendarWriter.add(resolver, entries)
            if (only == null) "캘린더에 여행과 일정 ${count - 1}개를 넣었어요" else "캘린더에 넣었어요"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "캘린더에 넣지 못했어요. 잠시 후 다시 시도해 주세요."
        }
    }

    // 여행

    fun apply(saved: TripDetail) {
        detail = saved
        notify(TripChange.Scope.Trip)
    }

    fun deleteTrip() = viewModelScope.launch {
        if (perform { repository.moveToTrash(trip.id) }) {
            notify(TripChange.Scope.Trip)
            isClosed = true
        }
    }

    // 멤버

    /** 친구에게 초대를 보낸다. 받은 사람이 수락하면 멤버가 된다. 실패하면 오류 문구를 돌려준다. */
    suspend fun addMember(friend: Friend): String? {
        var joined = false
        val ok = perform {
            val members = repository.addMember(trip.id, friend.id)
            detail = detail.copy(members = members, trip = trip.copy(memberCount = members.size))
            joined = members.any { it.id == friend.id }
        }
        if (!ok) return errorMessage.also { errorMessage = null }
        notify(TripChange.Scope.Members)
        loadInvitations()
        notice = if (joined) "${friend.nickname}님을 멤버로 추가했어요" else "${friend.nickname}님에게 초대를 보냈어요. 수락하면 멤버가 돼요"
        return null
    }

    // 링크로 초대

    /** 카카오톡 등으로 보낼 초대 글(링크·코드). 실패하면 (null, 오류 문구) */
    suspend fun inviteLinkMessage(): Pair<String?, String?> = try {
        val link = repository.inviteLink(trip.id)
        val message = """
            |‘${trip.title}’ 여행에 함께 가요! 여행짜자에서 일정·경비·채팅을 같이 준비해요.
            |
            |초대 받기: ${link.url}
            |초대 코드: ${link.code} (7일 동안 쓸 수 있어요)
        """.trimMargin()
        message to null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null to userFacingMessage(e, "초대 링크를 만들지 못했어요.")
    }

    /** 지금까지 보낸 초대 링크를 끈다 (방장만). 실패하면 오류 문구 */
    suspend fun revokeInviteLink(): String? = try {
        repository.revokeInviteLink(trip.id)
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        userFacingMessage(e, "링크를 바꾸지 못했어요.")
    }

    // 수락을 기다리는 초대

    /** 이 여행에서 보낸, 수락을 기다리는 초대. 불러오지 못하면 비워 둔다. */
    /** 보낸 초대를 한 번이라도 받아 봤는지 (만든 직후 초대 권하기 카드가 받기 전에 잠깐 보였다 사라지지 않게) */
    var hasLoadedInvitations by mutableStateOf(false)
        private set

    /** 방금 만든 여행이면 "함께 갈 사람이 있나요?" 를 한 번 권한다. 나중에를 누르거나 초대를 보내면 끈다. */
    var suggestsInvite by mutableStateOf(route.isNew)

    var invitations by mutableStateOf<List<PendingTripInvitation>>(emptyList())
        private set

    suspend fun loadInvitations() {
        invitations = try {
            repository.tripInvitations(trip.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
        hasLoadedInvitations = true
    }

    /** 보낸 초대 취소는 초대한 사람이나 방장만 */
    fun canCancel(invitation: PendingTripInvitation): Boolean = isOwner || invitation.inviter.id == currentUserId

    fun cancelInvitation(invitation: PendingTripInvitation) = viewModelScope.launch {
        if (perform { repository.cancelInvitation(trip.id, invitation.id) }) {
            invitations = invitations.filterNot { it.id == invitation.id }
            notice = "${invitation.invitee.nickname}님에게 보낸 초대를 취소했어요"
        }
    }

    fun transferOwnership(member: TripMember) = viewModelScope.launch {
        perform {
            val members = repository.transferOwnership(trip.id, member.id)
            detail = detail.copy(members = members, trip = trip.copy(myRole = "member"))
        }
    }

    fun removeMember(member: TripMember) = viewModelScope.launch {
        val leaving = member.id == currentUserId
        val ok = perform {
            repository.removeMember(trip.id, member.id)
            if (!leaving) {
                val remaining = members.filterNot { it.id == member.id }
                detail = detail.copy(members = remaining, trip = trip.copy(memberCount = remaining.size))
            }
        }
        if (ok) notify(TripChange.Scope.Members)
        if (ok && !leaving) notice = "${member.nickname}님을 멤버에서 내보냈어요"
        if (ok && leaving) isClosed = true
    }

    fun leave() = member(currentUserId)?.let(::removeMember)

    // 일정

    suspend fun saveItem(draft: ItineraryDraft, editingId: String?): Boolean = perform {
        if (editingId != null) repository.updateItem(trip.id, editingId, draft) else repository.createItem(trip.id, draft)
        items = repository.itinerary(trip.id)
        // 장소가 바뀌었을 수 있어 그 일정의 추천은 버린다.
        editingId?.let { ai.forget(listOf(it)) }
    }

    /** 여러 일정을 한 번에 저장 (AI 초안에서 고른 일정) */
    suspend fun addItems(drafts: List<ItineraryDraft>): Boolean = perform {
        repository.createItems(trip.id, drafts)
        items = repository.itinerary(trip.id)
    }

    fun deleteItem(item: ItineraryItem) = viewModelScope.launch {
        if (isBusy) return@launch
        deletingCount = 1
        perform {
            repository.deleteItem(trip.id, item.id)
            items = items.filterNot { it.id == item.id }
        }
        deletingCount = null
    }

    suspend fun deleteItems(ids: Set<String>): Boolean {
        val targets = items.filter { it.id in ids }
        if (targets.isEmpty() || isBusy) return false
        deletingCount = targets.size
        val ok = perform {
            repository.deleteItems(trip.id, targets.map { it.id })
            items = items.filterNot { it.id in ids }
            ai.forget(ids)
        }
        deletingCount = null
        return ok
    }

    /** 장소 검색 중심: 일정 장소들의 가운데, 없으면 여행지 중심 */
    private var searchCenter: LatLng? = null

    suspend fun searchCenter(): LatLng? {
        searchCenter?.let { return it }
        val coordinates = items.filter { it.hasCoordinate }
        val center = if (coordinates.isNotEmpty()) {
            LatLng(coordinates.sumOf { it.latitude!! } / coordinates.size, coordinates.sumOf { it.longitude!! } / coordinates.size)
        } else {
            runCatching { places.area(trip.destination)?.center }.getOrNull()
        }
        searchCenter = center
        return center
    }

    /** 일정을 다른 앱으로 공유할 글 */
    fun shareText(item: ItineraryItem): String = buildList {
        add("[${trip.title}] ${com.joonsby.travelmate.core.model.TripDates.dayTitle(item.dayDate)}${item.startTime?.let { " $it" }.orEmpty()}")
        add(item.title)
        item.placeName?.let { add("📍 $it${item.address?.let { a -> " ($a)" }.orEmpty()}") }
        item.memo?.let { add("메모: $it") }
        if (item.latitude != null && item.longitude != null) {
            add("지도: ${com.joonsby.travelmate.feature.trips.googleMapsUrl(item.placeName, item.address, item.latitude!!, item.longitude!!)}")
        }
    }.joinToString("\n")

    // 준비물·할 일

    /** 종류별, 안 한 것 먼저, 같은 상태끼리는 만든 순서 */
    fun checklist(kind: ChecklistKind): List<ChecklistItem> = checklist.filter { it.kind == kind }
        .sortedWith(compareBy<ChecklistItem> { it.done }.thenBy { it.id.toLongOrNull() ?: 0L })

    val checklistDoneCount: Int get() = checklist.count { it.done }

    suspend fun loadChecklist() {
        try {
            checklist = repository.checklist(trip.id)
            checklistError = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            checklistError = userFacingMessage(e, "준비물을 불러오지 못했어요.")
        }
    }

    /** 여러 개를 한 번에 추가한다. 이미 있는 이름·빈 이름은 뺀다. 새로 만든 개수를 돌려준다. */
    suspend fun addChecklist(titles: List<String>, kind: ChecklistKind): Int {
        val existing = checklist.filter { it.kind == kind }.map { it.title }.toSet()
        val seen = mutableSetOf<String>()
        val drafts = titles.map { it.trim() }
            .filter { it.isNotEmpty() && it.length <= 100 && it !in existing && seen.add(it) }
            .map { ChecklistDraft(it, kind) }
        if (drafts.isEmpty()) return 0
        return try {
            val created = repository.addChecklist(trip.id, drafts)
            checklist = checklist + created
            created.size
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = userFacingMessage(e, "항목을 추가하지 못했어요.")
            0
        }
    }

    fun toggle(item: ChecklistItem) = change(item, ChecklistChange(done = !item.done)) { it.copy(done = !it.done) }

    fun rename(item: ChecklistItem, title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty() || trimmed == item.title) return
        change(item, ChecklistChange(title = trimmed)) { it.copy(title = trimmed) }
    }

    fun assign(item: ChecklistItem, userId: String?) =
        change(item, ChecklistChange(assigneeSet = true, assigneeId = userId)) { it.copy(assigneeId = userId) }

    fun deleteChecklistItem(item: ChecklistItem) = viewModelScope.launch {
        val backup = checklist
        checklist = checklist.filterNot { it.id == item.id }
        try {
            repository.deleteChecklist(trip.id, item.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            checklist = backup
            errorMessage = userFacingMessage(e, "항목을 삭제하지 못했어요.")
        }
    }

    /** 화면을 먼저 바꾸고 요청한다. 실패하면 되돌린다. */
    private fun change(item: ChecklistItem, change: ChecklistChange, optimistic: (ChecklistItem) -> ChecklistItem) {
        val before = checklist.firstOrNull { it.id == item.id } ?: return
        checklist = checklist.map { if (it.id == item.id) optimistic(it) else it }
        viewModelScope.launch {
            try {
                val saved = repository.updateChecklist(trip.id, item.id, change)
                checklist = checklist.map { if (it.id == saved.id) saved else it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                checklist = checklist.map { if (it.id == item.id) before else it }
                errorMessage = userFacingMessage(e, "바꾸지 못했어요. 잠시 후 다시 시도해 주세요.")
            }
        }
    }
}
