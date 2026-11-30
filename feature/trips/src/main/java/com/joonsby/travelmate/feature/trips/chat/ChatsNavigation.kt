package com.joonsby.travelmate.feature.trips.chat

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.joonsby.travelmate.core.model.Trip
import kotlinx.serialization.Serializable

@Serializable data object ChatListRoute

/** 여행 채팅방. 채팅 탭과 내 여행 탭(여행 상세의 채팅 버튼·길게 눌러 멤버 채팅) 양쪽에서 연다. */
@Serializable data class ChatRoomRoute(val tripId: String)

/** 채팅 탭: 채팅 목록 → 채팅방. onOpenTrip 은 공유 카드 등에서 그 여행을 내 여행 탭에서 열 때 */
@Composable
fun ChatsNavHost(navController: NavHostController, onOpenTrip: (Trip, com.joonsby.travelmate.feature.trips.TripOpenTarget) -> Unit) {
    val store = hiltViewModel<ChatViewModel>().store
    // 다른 곳(알림 등)에서 열어 달라고 한 방
    LaunchedEffect(store.roomRequest) {
        store.roomRequest?.let { tripId ->
            store.roomRequest = null
            navController.navigate(ChatRoomRoute(tripId)) { popUpTo(ChatListRoute) }
        }
    }
    val host = hiltViewModel<com.joonsby.travelmate.feature.trips.TripsHostViewModel>()
    androidx.compose.runtime.CompositionLocalProvider(com.joonsby.travelmate.feature.trips.LocalTripsEnvironment provides host.environment) {
    NavHost(
        navController,
        startDestination = ChatListRoute,
        enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(300)) },
        exitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(300), targetOffset = { it / 3 }) + fadeOut(tween(300)) },
        popEnterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(300), initialOffset = { it / 3 }) + fadeIn(tween(300)) },
        popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(300)) },
    ) {
        composable<ChatListRoute> {
            ChatListScreen(store, onOpenRoom = { navController.navigate(ChatRoomRoute(it)) })
        }
        composable<ChatRoomRoute> { entry ->
            val tripId = entry.toRoute<ChatRoomRoute>().tripId
            ChatRoomScreen(store, tripId, onBack = { if (navController.previousBackStackEntry != null) navController.popBackStack() }, onOpenTrip = { target ->
                store.summary(tripId)?.let { onOpenTrip(Trip(it.tripId, it.title, it.destination, it.startDate, it.endDate, memberCount = it.memberCount), target) }
            })
        }
    }
}
}
