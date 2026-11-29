package com.joonsby.travelmate.feature.trips.profile

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.joonsby.travelmate.core.model.ChatSender
import com.joonsby.travelmate.core.model.ReportTarget
import com.joonsby.travelmate.feature.trips.friends.FriendsScreen
import kotlinx.serialization.Serializable

@Serializable data object ProfileRoute
@Serializable data class ProfileFieldRoute(val field: ProfileField)
@Serializable data object SettingsRoute

/** 내 정보 탭: 내 정보 → 항목 고치기 / 설정 */
@Composable
fun ProfileNavHost(navController: NavHostController, disconnect: suspend (List<String>) -> Unit = {}) {
    NavHost(
        navController,
        startDestination = ProfileRoute,
        enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(300)) },
        exitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(300), targetOffset = { it / 3 }) + fadeOut(tween(300)) },
        popEnterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(300), initialOffset = { it / 3 }) + fadeIn(tween(300)) },
        popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(300)) },
    ) {
        val back = { if (navController.previousBackStackEntry != null) navController.popBackStack() }
        composable<ProfileRoute> {
            ProfileScreen(onOpenSettings = { navController.navigate(SettingsRoute) }, onEditField = { navController.navigate(ProfileFieldRoute(it)) })
        }
        composable<ProfileFieldRoute> { entry -> ProfileFieldEditScreen(entry.toRoute<ProfileFieldRoute>().field, onBack = { back() }) }
        composable<SettingsRoute> { SettingsScreen(onBack = { back() }, disconnect = disconnect) }
    }
}

/** 친구 탭. 프로필 카드의 신고·차단은 여기서 띄운다. */
@Composable
fun FriendsTab(onEditProfile: () -> Unit) {
    var reporting by remember { mutableStateOf<ReportTarget?>(null) }
    var blocking by remember { mutableStateOf<ChatSender?>(null) }
    val home = com.joonsby.travelmate.feature.trips.settings.LocalHomeActions.current
    FriendsScreen(
        onEditProfile = onEditProfile, onReport = { reporting = it }, onBlock = { blocking = it },
        headerActions = { com.joonsby.travelmate.feature.trips.settings.HomeHeaderButtons(home.onCreateTrip, home.onOpenNotifications, home.onOpenSettings) },
    )
    reporting?.let { ReportSheet(it, onDismiss = { reporting = null }) }
    blocking?.let { BlockConfirmDialog(it, onDismiss = { blocking = null }) }
}
