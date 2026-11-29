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
) {
    fun toTrip() = Trip(
        id = tripId, title = title, destination = destination, startDate = startDate, endDate = endDate,
        myRole = myRole.ifEmpty { null }, memberCount = memberCount.takeIf { it > 0 },
    )

    companion object {
        fun of(trip: Trip) = TripDetailRoute(trip.id, trip.title, trip.destination, trip.startDate, trip.endDate, trip.myRole.orEmpty(), trip.memberCount ?: 0)
    }
}

/**
 * 내 여행 탭: 목록 → 상세 / 휴지통 / 지난 여행 전체. iOS 처럼 오른쪽에서 밀려 들어온다.
 * createRequested 가 true 가 되면(하단 탭의 +) 목록으로 돌아와 새 여행 만들기를 열고 onCreateHandled 를 부른다.
 */
@Composable
fun TripsNavHost(navController: NavHostController, createRequested: Boolean, onCreateHandled: () -> Unit) {
    val host = hiltViewModel<TripsHostViewModel>()
    var creating by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(createRequested) {
        if (createRequested) {
            onCreateHandled()
            navController.popBackStack(TripListRoute, inclusive = false)
            creating = true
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
                )
            }
            composable<PastTripsRoute> {
                val parent = navController.getBackStackEntry(TripListRoute)
                PastTripsScreen(
                    viewModel = hiltViewModel<TripListViewModel>(parent),
                    onBack = { navController.popBackStack() },
                    onOpenTrip = { navController.navigate(TripDetailRoute.of(it)) },
                )
            }
            composable<TripTrashRoute> {
                TripTrashScreen(hiltViewModel(), onBack = { navController.popBackStack() })
            }
            composable<TripDetailRoute> {
                TripDetailScreen(hiltViewModel(), onBack = { navController.popBackStack() })
            }
        }
        if (creating) {
            TripEditorSheet(
                mode = TripEditorMode.Create,
                onDismiss = { creating = false },
                onSaved = { saved: TripDetail ->
                    host.changes.post(com.joonsby.travelmate.core.data.TripChange(saved.trip.id, com.joonsby.travelmate.core.data.TripChange.Scope.Trip))
                    // 만든 여행 상세를 바로 열어 일정·멤버를 이어서 채운다.
                    navController.navigate(TripDetailRoute.of(saved.trip)) { popUpTo(TripListRoute) }
                },
            )
        }
    }
}
