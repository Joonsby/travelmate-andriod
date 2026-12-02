package com.joonsby.travelmate

import kotlinx.coroutines.launch
import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.joonsby.travelmate.feature.trips.TripListRoute
import com.joonsby.travelmate.feature.trips.TripCreateSheet
import com.joonsby.travelmate.feature.trips.TripOpenRequest
import com.joonsby.travelmate.feature.trips.TripsNavHost
import com.joonsby.travelmate.core.data.SessionState
import com.joonsby.travelmate.core.designsystem.OfflineBadge
import com.joonsby.travelmate.core.designsystem.TMAppMark
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBottomBar
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMSkyBackground
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTabItem
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmColor
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.model.AuthUser
import com.joonsby.travelmate.feature.auth.LoginScreen

/** 로그인 상태에 따라 시작(복원) 화면, 복원 실패, 로그인, 탭 화면을 바꿔 보여 준다. */
@Composable
fun RootScreen(viewModel: RootViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        SessionState.Checking -> {
            SystemBarIcons(dark = false)
            SplashScreen()
        }
        is SessionState.RestoreFailed -> {
            SystemBarIcons(dark = !TMTheme.colors.isDark)
            Box(Modifier.fillMaxSize().tmScreenBackground(), contentAlignment = Alignment.Center) {
                TMEmptyState(
                    icon = Icons.Rounded.WifiOff,
                    title = "로그인 연결을 확인해 주세요",
                    message = current.message,
                    tint = TMTheme.colors.highlight,
                ) {
                    TMButton("다시 시도", onClick = { viewModel.retryRestore() }, icon = Icons.Rounded.Refresh)
                    TMButton("다른 계정으로 로그인", onClick = { viewModel.logout() }, kind = TMButtonKind.Secondary)
                }
            }
        }
        SessionState.SignedOut -> {
            SystemBarIcons(dark = false)
            LoginScreen()
        }
        is SessionState.SignedIn -> {
            SystemBarIcons(dark = !TMTheme.colors.isDark)
            val offline by viewModel.isShowingSavedData.collectAsStateWithLifecycle()
            val tripBadge by viewModel.tripBadgeCount.collectAsStateWithLifecycle()
            val friendBadge by viewModel.friendBadgeCount.collectAsStateWithLifecycle()
            // 로그인했을 때·앱으로 돌아왔을 때 탭 배지 숫자를 다시 받는다.
            LifecycleResumeEffect(current.user.id) {
                viewModel.refreshBadges()
                onPauseOrDispose {}
            }
            // 그룹콜: 통화 화면과 내린 동안의 작은 통화 표시를 탭·화면 이동과 상관없이 맨 위에 띄운다 (로그아웃하면 통화에서 나간다)
            com.joonsby.travelmate.feature.trips.call.GroupCallHost {
                SignedInShell(current.user, offline, tripBadge, friendBadge, viewModel, onLogout = viewModel::logout)
            }
        }
    }
}

/** 자동 로그인을 확인하는 동안의 화면: 노을 진 바다 위에 앱 아이콘과 이름 */
@Composable
private fun SplashScreen() {
    val shadow = Shadow(tmColor(0x03384A, 0.3f), Offset(0f, 4f), 12f)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        TMSkyBackground()
        Column(
            Modifier.padding(bottom = TMSpacing.xxxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
        ) {
            TMAppMark(132.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
                Text("여행짜자", style = TMTheme.type.display.copy(shadow = shadow), color = Color.White)
                Text(
                    "설레는 여행, 함께 떠나요",
                    style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold, shadow = shadow),
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
            CircularProgressIndicator(Modifier.padding(top = TMSpacing.md).size(28.dp), color = Color.White, strokeWidth = 2.5.dp)
        }
    }
}

/**
 * 로그인한 뒤의 탭: 내 여행 | 채팅 | (+) | 친구 | 내 정보.
 * 내 여행은 Phase 2 에서 채웠다. 나머지 탭은 자리만 두고, 내 정보에서 로그아웃할 수 있게 한다.
 * 하단 탭은 각 탭의 첫 화면에서만 보인다 (여행 상세 등 밀어 넣은 화면에서는 숨긴다).
 */
@Composable
private fun SignedInShell(user: AuthUser, offline: Boolean, tripBadge: Int, friendBadge: Int, root: RootViewModel, onLogout: () -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var creatingTrip by rememberSaveable { mutableStateOf(false) }
    var openRequest by remember { mutableStateOf<TripOpenRequest?>(null) }
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    // 알림으로 여는 여행: 내 여행 탭으로 옮기고, 받아 와서 열린다. 못 받으면 목록에 머문다
    val fetchScope = androidx.compose.runtime.rememberCoroutineScope()
    val openFetched: (String, Boolean) -> Unit = { tripId, opensSettlement ->
        selected = 0
        fetchScope.launch {
            root.fetchTrip(tripId)?.let { openRequest = TripOpenRequest(it, isNew = false, opensSettlement = opensSettlement) }
        }
    }
    // 홈 화면 종·톱니에서 여는 전체 화면 (탭 위에 덮는다)
    var showsNotifications by rememberSaveable { mutableStateOf(false) }
    var showsSettings by rememberSaveable { mutableStateOf(false) }
    val homeActions = remember {
        com.joonsby.travelmate.feature.trips.settings.HomeActions(
            onCreateTrip = { creatingTrip = true },
            onOpenNotifications = { showsNotifications = true },
            onOpenSettings = { showsSettings = true },
        )
    }
    val tripsNav = rememberNavController()
    val tripsEntry by tripsNav.currentBackStackEntryAsState()
    val chatsNav = rememberNavController()
    val chatsEntry by chatsNav.currentBackStackEntryAsState()
    val profileNav = rememberNavController()
    val profileEntry by profileNav.currentBackStackEntryAsState()

    val chat = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel<com.joonsby.travelmate.feature.trips.chat.ChatViewModel>().store
    val atTabRoot = when (selected) {
        0 -> tripsEntry?.destination?.hasRoute<TripListRoute>() != false
        1 -> chatsEntry?.destination?.hasRoute<com.joonsby.travelmate.feature.trips.chat.ChatListRoute>() != false
        3 -> profileEntry?.destination?.hasRoute<com.joonsby.travelmate.feature.trips.profile.ProfileRoute>() != false
        else -> true
    }
    // 앱 아이콘 숫자 = 안 읽은 채팅 + 알림함 (iOS 와 같음). 둘 다 받은 뒤에만 맞춘다
    androidx.compose.runtime.LaunchedEffect(user.id) { root.loadIconBadgeSetting() }
    val showsIconBadge by root.showsIconBadge.collectAsStateWithLifecycle()
    val iconBadge = if (chat.listState == com.joonsby.travelmate.feature.trips.chat.ChatStore.ListState.Loaded && root.inbox.items != null) {
        chat.totalUnread + root.inbox.unreadCount
    } else null
    androidx.compose.runtime.LaunchedEffect(iconBadge, showsIconBadge) { iconBadge?.let { root.push.updateIconBadge(it, showsIconBadge) } }
    // 앱으로 돌아오면 알림함을 다시 받는다 (그 사이 실시간 신호를 놓쳤을 수 있다 · iOS 와 같음)
    com.joonsby.travelmate.feature.trips.ReloadOnForeground { runCatching { root.inbox.refresh() } }
    // 다른 곳에서 채팅방을 열어 달라고 하면 채팅 탭으로 옮긴다
    androidx.compose.runtime.LaunchedEffect(chat.roomRequest) { if (chat.roomRequest != null) selected = 1 }

    // 알림 권한: 처음 채팅방에 들어갈 때·여행을 만들 때 한 번 묻는다 (iOS PushManager.requestPermissionIfNeeded)
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) {}
    val askNotificationPermission = {
        if (root.push.shouldAskPermission()) {
            root.push.markPermissionAsked()
            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    androidx.compose.runtime.LaunchedEffect(chat.activeTripId) { if (chat.activeTripId != null) askNotificationPermission() }

    // 누른 알림의 화면을 연다: 채팅·통화 → 그 채팅방, 여행 → 그 여행, 정산 → 정산 화면, 친구 → 친구 탭 (iOS openPushRoute)
    val pushRoute by root.push.pendingRoute.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(pushRoute) {
        val route = pushRoute ?: return@LaunchedEffect
        root.push.pendingRoute.value = null
        showsNotifications = false
        showsSettings = false
        when (route) {
            is com.joonsby.travelmate.push.PushRoute.Chat -> chat.roomRequest = route.tripId
            com.joonsby.travelmate.push.PushRoute.Friends -> selected = 2
            is com.joonsby.travelmate.push.PushRoute.Trip -> openFetched(route.tripId, false)
            is com.joonsby.travelmate.push.PushRoute.Settlement -> openFetched(route.tripId, true)
        }
    }

    // 친구 초대 링크로 들어오면 친구 탭으로 옮겨 링크를 보낸 사람의 친구 요청을 받을지 묻는다
    val linkInvite = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel<com.joonsby.travelmate.deeplink.LinkInviteViewModel>()
    val pendingFriendCode by root.deepLinks.pendingFriendCode.collectAsStateWithLifecycle()
    var handlingFriendCode by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(pendingFriendCode) {
        val code = pendingFriendCode ?: return@LaunchedEffect
        root.deepLinks.setFriendCode(null)
        selected = 2
        handlingFriendCode = code
    }
    // 여행 초대 링크로 들어오면 내 계정으로 초대를 받고 함께할지 묻는다
    val pendingTripCode by root.deepLinks.pendingTripInviteCode.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(pendingTripCode) { if (pendingTripCode != null) linkInvite.claimPending() }
    androidx.compose.runtime.LaunchedEffect(linkInvite.opensTrips) {
        if (linkInvite.opensTrips) {
            selected = 0
            linkInvite.opensTrips = false
        }
    }
    val tabs = listOf(
        TMTabItem("내 여행", Icons.Rounded.Luggage, badge = tripBadge),
        TMTabItem("채팅", Icons.Rounded.Forum, badge = chat.totalUnread),
        TMTabItem("친구", Icons.Rounded.People, badge = friendBadge),
        TMTabItem("내 정보", Icons.Rounded.AccountCircle),
    )
    androidx.compose.runtime.CompositionLocalProvider(com.joonsby.travelmate.feature.trips.settings.LocalHomeActions provides homeActions) {
    Scaffold(
        containerColor = TMTheme.colors.background,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            AnimatedVisibility(atTabRoot, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                TMBottomBar(tabs, selected, onSelect = { selected = it }, onCreate = { creatingTrip = true })
            }
        },
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).then(if (atTabRoot) Modifier else Modifier.navigationBarsPadding()),
            contentAlignment = Alignment.Center,
        ) {
            when (selected) {
                0 -> TripsNavHost(tripsNav, openRequest, onOpenHandled = { openRequest = null }, onTripCreated = askNotificationPermission)
                1 -> com.joonsby.travelmate.feature.trips.chat.ChatsNavHost(chatsNav) { trip, target ->
                    selected = 0
                    openRequest = TripOpenRequest(trip, isNew = false, target = target)
                }
                2 -> com.joonsby.travelmate.feature.trips.profile.FriendsTab(onEditProfile = { selected = 3 })
                3 -> com.joonsby.travelmate.feature.trips.profile.ProfileNavHost(profileNav, disconnect = { disconnectProviders(appContext, it) })
                else -> TMEmptyState(
                    icon = Icons.Rounded.Construction,
                    title = "${tabs[selected].title} 준비 중",
                    message = "이 화면은 다음 개발 단계에서 채워집니다.",
                )
            }
        }
    }
    }
    // 알림함: 누르면 그 여행·친구 탭·정산으로 간다
    if (showsNotifications) {
        androidx.activity.compose.BackHandler { showsNotifications = false }
        Box(Modifier.fillMaxSize().background(TMTheme.colors.background).navigationBarsPadding()) {
            com.joonsby.travelmate.feature.trips.settings.NotificationsScreen(onBack = { showsNotifications = false }) { route ->
                showsNotifications = false
                when (route) {
                    is com.joonsby.travelmate.feature.trips.settings.InboxRoute.Trip -> openFetched(route.tripId, false)
                    is com.joonsby.travelmate.feature.trips.settings.InboxRoute.Settlement -> openFetched(route.tripId, true)
                    com.joonsby.travelmate.feature.trips.settings.InboxRoute.Friends -> selected = 2
                }
            }
        }
    }
    if (showsSettings) {
        androidx.activity.compose.BackHandler { showsSettings = false }
        Box(Modifier.fillMaxSize().background(TMTheme.colors.background).navigationBarsPadding()) {
            com.joonsby.travelmate.feature.trips.profile.SettingsScreen(onBack = { showsSettings = false }, disconnect = { disconnectProviders(appContext, it) })
        }
    }
    // 가운데 + : 지금 탭 위에 만들기 시트. 만들었을 때만 내 여행 탭으로 옮겨 그 여행을 연다.
    if (creatingTrip) {
        TripCreateSheet(onDismiss = { creatingTrip = false }) { trip ->
            selected = 0
            openRequest = TripOpenRequest(trip, isNew = true)
            askNotificationPermission()
        }
    }
    handlingFriendCode?.let { code ->
        com.joonsby.travelmate.feature.trips.friends.FriendRequestLinkHandler(
            code, onFinished = { handlingFriendCode = null }, onMessage = { linkInvite.toast = it },
        )
    }
    linkInvite.invitation?.let { invitation ->
        com.joonsby.travelmate.feature.trips.list.TripInvitationSheet(
            invitation,
            onAccept = {
                linkInvite.answer(invitation, accept = true)?.let { trip ->
                    selected = 0
                    openRequest = TripOpenRequest(trip, isNew = false)
                }
                true
            },
            onDecline = { linkInvite.answer(invitation, accept = false); true },
            onLater = linkInvite::later,
        )
    }
    linkInvite.message?.let { com.joonsby.travelmate.core.designsystem.TMNotice("여행 초대", it) { linkInvite.message = null } }
    Box(Modifier.fillMaxSize()) {
        // 알림함·설정 전체 화면 위에도 보이게 맨 위에 그린다
        OfflineBadge(offline, Modifier.align(Alignment.TopCenter).statusBarsPadding())
        com.joonsby.travelmate.core.designsystem.TMToast(
            linkInvite.toast, onDismiss = { linkInvite.toast = null },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 88.dp),
        )
    }
}

/** 회원 탈퇴 뒤 소셜 계정 연결 끊기 (카카오는 연결 끊기, 구글은 기기의 로그인 상태 지우기) */
private suspend fun disconnectProviders(context: android.content.Context, providers: List<String>) {
    if ("kakao" in providers) runCatching { com.joonsby.travelmate.feature.auth.kakaoUnlink() }
    if ("google" in providers) com.joonsby.travelmate.feature.auth.googleClearCredential(context)
}

/** 상태 표시줄·내비게이션 바 아이콘 색. 하늘 배경 위에서는 흰 아이콘을 쓴다. */
@Composable
private fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(dark) {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = dark
                isAppearanceLightNavigationBars = dark
            }
        }
        onDispose {}
    }
}
