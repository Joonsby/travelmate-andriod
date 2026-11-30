package com.joonsby.travelmate.feature.trips

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.joonsby.travelmate.core.model.Trip
import com.joonsby.travelmate.core.model.TripDetail
import com.joonsby.travelmate.feature.trips.detail.TripDetailScreen
import com.joonsby.travelmate.feature.trips.editor.TripEditorMode
import com.joonsby.travelmate.feature.trips.editor.TripEditorSheet
import com.joonsby.travelmate.feature.trips.list.PastTripsScreen
import com.joonsby.travelmate.feature.trips.list.TripListScreen
import com.joonsby.travelmate.feature.trips.list.TripListViewModel
import com.joonsby.travelmate.feature.trips.list.TripTrashScreen
import kotlinx.serialization.Serializable

@Serializable data object TripListRoute
@Serializable data object TripTrashRoute
@Serializable data object PastTripsRoute

/** 경비 추가(expenseId 없음)·수정. 여행 상세의 ViewModel 을 함께 쓴다. */
@Serializable data class ExpenseEditorRoute(val tripId: String, val expenseId: String? = null)

/** 지출 상세 */
@Serializable data class ExpenseDetailRoute(val tripId: String, val expenseId: String)

/** 정산 자세히 보기. 여행 상세의 ViewModel 을 함께 쓴다. */
@Serializable data class SettlementDetailRoute(val tripId: String)

/** 일정 한 장으로 보기. 여행 상세의 ViewModel 을 함께 쓴다. */
@Serializable data class TripSummaryRoute(val tripId: String)

/** AI로 일정 짜기. 여행 상세의 ViewModel 을 함께 쓴다. days 가 있으면 그 날만 골라 둔다. */
@Serializable data class AIPlannerRoute(val tripId: String, val days: List<String>? = null)

/** 여행 상세. 불러오기 전에도 머리(제목·여행지·날짜)를 바로 그리도록 목록에서 아는 값을 함께 넘긴다. */
@Serializable
data class TripDetailRoute(
    val tripId: String,
    val title: String,
    val destination: String,
    val startDate: String,
    val endDate: String,
    val myRole: String = "",
    val memberCount: Int = 0,
    /** 방금 만든 여행: 상세에서 "함께 갈 사람이 있나요?" 를 한 번 권한다 */
    val isNew: Boolean = false,
) {
    fun toTrip() = Trip(
        id = tripId, title = title, destination = destination, startDate = startDate, endDate = endDate,
        myRole = myRole.ifEmpty { null }, memberCount = memberCount.takeIf { it > 0 },
    )

    companion object {
        fun of(trip: Trip, isNew: Boolean = false) =
            TripDetailRoute(trip.id, trip.title, trip.destination, trip.startDate, trip.endDate, trip.myRole.orEmpty(), trip.memberCount ?: 0, isNew)
    }
}

/** 채팅 공유 카드 등에서 여행을 열 때 어디로 갈지 (iOS: 일정 카드 → 일정 탭, 경비 카드 → 경비 탭, 정산 카드 → 정산 자세히) */
enum class TripOpenTarget { Trip, Itinerary, Expenses, Settlement }

/** 여행 상세가 처음 보여 줄 탭 (상세 화면의 SavedStateHandle 에 넣는다) */
internal const val OPEN_TAB_KEY = "openTab"

internal fun TripOpenTarget.tabName(): String? = when (this) {
    TripOpenTarget.Trip -> null
    TripOpenTarget.Itinerary -> "Itinerary"
    TripOpenTarget.Expenses, TripOpenTarget.Settlement -> "Expenses"
}

/** 하단 탭의 + 로 만든 여행을 내 여행 탭에서 열어 달라는 요청 */
data class TripOpenRequest(val trip: Trip, val isNew: Boolean, val opensSettlement: Boolean = false, val target: TripOpenTarget = TripOpenTarget.Trip)

/**
 * 하단 탭의 + : 지금 보고 있는 탭 위에 새 여행 만들기 시트를 올린다. (취소하면 그 탭 그대로)
 * 만들면 onCreated 로 알린다. 내 여행 탭으로 옮겨 상세를 여는 것은 부르는 쪽이 한다.
 */
@Composable
fun TripCreateSheet(onDismiss: () -> Unit, onCreated: (Trip) -> Unit) {
    val host = hiltViewModel<TripsHostViewModel>()
    CompositionLocalProvider(LocalTripsEnvironment provides host.environment) {
        TripEditorSheet(
            mode = TripEditorMode.Create,
            onDismiss = onDismiss,
            onSaved = { saved: TripDetail ->
                host.changes.post(com.joonsby.travelmate.core.data.TripChange(saved.trip.id, com.joonsby.travelmate.core.data.TripChange.Scope.Trip))
                onCreated(saved.trip)
            },
        )
    }
}

/**
 * 내 여행 탭: 목록 → 상세 / 휴지통 / 지난 여행 전체. iOS 처럼 오른쪽에서 밀려 들어온다.
 * openRequest 가 오면(하단 탭 + 로 만든 여행) 목록 위에 그 여행 상세를 열고 onOpenHandled 를 부른다.
 */
@Composable
fun TripsNavHost(navController: NavHostController, openRequest: TripOpenRequest?, onOpenHandled: () -> Unit, onTripCreated: () -> Unit = {}) {
    val host = hiltViewModel<TripsHostViewModel>()
    var creating by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openRequest) {
        openRequest?.let {
            onOpenHandled()
            navController.navigate(TripDetailRoute.of(it.trip, it.isNew)) { popUpTo(TripListRoute) }
            it.target.tabName()?.let { tab -> navController.currentBackStackEntry?.savedStateHandle?.set(OPEN_TAB_KEY, tab) }
            if (it.opensSettlement || it.target == TripOpenTarget.Settlement) navController.navigate(SettlementDetailRoute(it.trip.id))
        }
    }
    CompositionLocalProvider(LocalTripsEnvironment provides host.environment) {
        NavHost(
            navController,
            startDestination = TripListRoute,
            enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(300)) },
            exitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(300), targetOffset = { it / 3 }) + fadeOut(tween(300)) },
            popEnterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(300), initialOffset = { it / 3 }) + fadeIn(tween(300)) },
            popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(300)) },
        ) {
            composable<TripListRoute> {
                TripListScreen(
                    viewModel = hiltViewModel(),
                    onOpenTrip = { navController.navigate(TripDetailRoute.of(it)) },
                    onOpenTrash = { navController.navigate(TripTrashRoute) },
                    onOpenPastTrips = { navController.navigate(PastTripsRoute) },
                    onCreate = { creating = true },
                    onOpenChat = { navController.navigate(com.joonsby.travelmate.feature.trips.chat.ChatRoomRoute(it.id)) },
                )
            }
            composable<PastTripsRoute> { entry ->
                val parent = androidx.compose.runtime.remember(entry) { navController.getBackStackEntry(TripListRoute) }
                PastTripsScreen(
                    viewModel = hiltViewModel<TripListViewModel>(parent),
                    onBack = { navController.popBackStack() },
                    onOpenTrip = { navController.navigate(TripDetailRoute.of(it)) },
                    onOpenChat = { navController.navigate(com.joonsby.travelmate.feature.trips.chat.ChatRoomRoute(it.id)) },
                )
            }
            composable<TripTrashRoute> {
                TripTrashScreen(hiltViewModel(), onBack = { navController.popBackStack() })
            }
            composable<TripDetailRoute> {
                TripDetailScreen(
                    hiltViewModel(), onBack = { navController.popBackStack() },
                    onOpenAIPlanner = { tripId, days -> navController.navigate(AIPlannerRoute(tripId, days)) },
                    onOpenExpenseEditor = { tripId, id -> navController.navigate(ExpenseEditorRoute(tripId, id)) },
                    onOpenExpenseDetail = { tripId, id -> navController.navigate(ExpenseDetailRoute(tripId, id)) },
                    onOpenSettlement = { navController.navigate(SettlementDetailRoute(it)) },
                    onOpenSummary = { navController.navigate(TripSummaryRoute(it)) },
                    onOpenChat = { navController.navigate(com.joonsby.travelmate.feature.trips.chat.ChatRoomRoute(it)) },
                )
            }
            composable<com.joonsby.travelmate.feature.trips.chat.ChatRoomRoute> { entry ->
                val tripId = entry.toRoute<com.joonsby.travelmate.feature.trips.chat.ChatRoomRoute>().tripId
                val store = hiltViewModel<com.joonsby.travelmate.feature.trips.chat.ChatViewModel>().store
                com.joonsby.travelmate.feature.trips.chat.ChatRoomScreen(store, tripId, onBack = { navController.popBackStack() }, showsListActions = false, onOpenTrip = { target ->
                    // 여행 상세에서 들어왔으면 돌아가고, 목록에서 들어왔으면 여행 상세를 연다
                    if (!navController.popBackStack(TripDetailRoute::class, inclusive = false)) {
                        store.summary(tripId)?.let { s ->
                            navController.navigate(TripDetailRoute.of(Trip(s.tripId, s.title, s.destination, s.startDate, s.endDate, memberCount = s.memberCount)))
                        }
                    }
                    target.tabName()?.let { tab -> navController.currentBackStackEntry?.savedStateHandle?.set(OPEN_TAB_KEY, tab) }
                    if (target == TripOpenTarget.Settlement) navController.navigate(SettlementDetailRoute(tripId))
                })
            }
            composable<TripSummaryRoute> { entry ->
                val parent = androidx.compose.runtime.remember(entry) { navController.getBackStackEntry<TripDetailRoute>() }
                val vm = hiltViewModel<com.joonsby.travelmate.feature.trips.detail.TripDetailViewModel>(parent)
                val chat = hiltViewModel<com.joonsby.travelmate.feature.trips.chat.ChatViewModel>().store
                val summary = androidx.compose.runtime.remember(vm.items, vm.members, vm.trip) {
                    com.joonsby.travelmate.core.model.TripSummary.make(vm.trip, vm.days, vm.items, vm.members.size)
                }
                com.joonsby.travelmate.feature.trips.detail.TripSummaryScreen(
                    summary, vm.trip.id, chat = chat.takeIf { vm.member(vm.currentUserId) != null }, onBack = { navController.popBackStack() },
                )
            }
            composable<SettlementDetailRoute> { entry ->
                val parent = androidx.compose.runtime.remember(entry) { navController.getBackStackEntry<TripDetailRoute>() }
                com.joonsby.travelmate.feature.trips.settlement.SettlementDetailScreen(
                    hiltViewModel(parent), onBack = { navController.popBackStack() },
                    onOpenExpense = { navController.navigate(ExpenseDetailRoute(entry.toRoute<SettlementDetailRoute>().tripId, it)) },
                )
            }
            composable<ExpenseEditorRoute> { entry ->
                val parent = androidx.compose.runtime.remember(entry) { navController.getBackStackEntry<TripDetailRoute>() }
                val route = entry.toRoute<ExpenseEditorRoute>()
                val vm = hiltViewModel<com.joonsby.travelmate.feature.trips.detail.TripDetailViewModel>(parent)
                com.joonsby.travelmate.feature.trips.detail.ExpenseEditorScreen(vm, vm.expenses.firstOrNull { it.id == route.expenseId }) { navController.popBackStack() }
            }
            composable<ExpenseDetailRoute> { entry ->
                val parent = androidx.compose.runtime.remember(entry) { navController.getBackStackEntry<TripDetailRoute>() }
                val route = entry.toRoute<ExpenseDetailRoute>()
                com.joonsby.travelmate.feature.trips.detail.ExpenseDetailScreen(
                    hiltViewModel(parent), route.expenseId, onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate(ExpenseEditorRoute(route.tripId, it)) },
                )
            }
            composable<AIPlannerRoute> { entry ->
                // 상세 화면의 ViewModel 을 그대로 쓴다 (추가한 일정이 바로 일정 탭에 보이게).
                val parent = androidx.compose.runtime.remember(entry) { navController.getBackStackEntry<TripDetailRoute>() }
                val route = entry.toRoute<AIPlannerRoute>()
                com.joonsby.travelmate.feature.trips.ai.AIPlannerScreen(
                    hiltViewModel<com.joonsby.travelmate.feature.trips.detail.TripDetailViewModel>(parent), route.days,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        if (creating) {
            TripEditorSheet(
                mode = TripEditorMode.Create,
                onDismiss = { creating = false },
                onSaved = { saved: TripDetail ->
                    host.changes.post(com.joonsby.travelmate.core.data.TripChange(saved.trip.id, com.joonsby.travelmate.core.data.TripChange.Scope.Trip))
                    // 만든 여행 상세를 바로 열어 일정·멤버를 이어서 채운다.
                    navController.navigate(TripDetailRoute.of(saved.trip, isNew = true)) { popUpTo(TripListRoute) }
                    onTripCreated()
                },
            )
        }
    }
}
