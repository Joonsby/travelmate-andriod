package com.joonsby.travelmate.feature.trips.detail

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Forum
import com.joonsby.travelmate.feature.trips.shareText
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.data.TripChange
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMLoading
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMRefreshBox
import com.joonsby.travelmate.core.designsystem.TMSegment
import com.joonsby.travelmate.core.designsystem.TMSegmentedControl
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.model.PendingTripInvitation
import com.joonsby.travelmate.core.model.TripMember
import com.joonsby.travelmate.core.model.durationText
import com.joonsby.travelmate.core.model.schedule
import com.joonsby.travelmate.core.model.shortDateRange
import com.joonsby.travelmate.feature.trips.DestinationCover
import com.joonsby.travelmate.feature.trips.MemberAvatarStack
import com.joonsby.travelmate.feature.trips.ReloadOnForeground
import com.joonsby.travelmate.feature.trips.ReloadOnTripChange
import com.joonsby.travelmate.feature.trips.StatusBarIcons
import com.joonsby.travelmate.feature.trips.editor.FriendInviteSheet
import com.joonsby.travelmate.feature.trips.editor.LinkInviteActions
import com.joonsby.travelmate.feature.trips.editor.TripEditorMode
import com.joonsby.travelmate.feature.trips.editor.TripEditorSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 여행 상세: 표지 머리 + 일정 / 준비 / 경비 / 멤버 */
@Composable
fun TripDetailScreen(viewModel: TripDetailViewModel, onBack: () -> Unit, onOpenAIPlanner: (tripId: String, days: List<String>?) -> Unit = { _, _ -> },
    onOpenExpenseEditor: (tripId: String, expenseId: String?) -> Unit = { _, _ -> },
    onOpenExpenseDetail: (tripId: String, expenseId: String) -> Unit = { _, _ -> },
    onOpenSettlement: (tripId: String) -> Unit = {},
    onOpenSummary: (tripId: String) -> Unit = {},
    onOpenChat: ((tripId: String) -> Unit)? = null,
) {
    var registeringAccount by remember { mutableStateOf(false) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val photoContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    var showTabContent by remember { mutableStateOf(false) }
    // Navigation Compose resumes the destination after its entrance transition.
    LaunchedEffect(lifecycleState) {
        if (lifecycleState == Lifecycle.State.RESUMED) showTabContent = true
    }
    val photoItems = viewModel.items
    LaunchedEffect(showTabContent, viewModel.hasLoaded, photoItems) {
        if (showTabContent && viewModel.hasLoaded) {
            prefetchPlacePhotos(photoContext, viewModel, photoItems)
        }
    }
    var checkingAccount by remember { mutableStateOf(false) }
    val accountScope = rememberCoroutineScope()
    // 저장하다 서버가 계좌가 없다고 막으면(428) 편집을 닫고 계좌 등록을 띄운다.
    LaunchedEffect(viewModel.needsAccount) {
        if (viewModel.needsAccount) {
            viewModel.needsAccount = false
            viewModel.errorMessage = null
            registeringAccount = true
        }
    }
    /** 경비 추가: 내 계좌가 없으면 계좌 등록부터 */
    fun startNewExpense() {
        checkingAccount = true
        accountScope.launch {
            if (viewModel.hasMyAccount()) onOpenExpenseEditor(viewModel.trip.id, null) else registeringAccount = true
            checkingAccount = false
        }
    }
    var tab by rememberSaveable { mutableStateOf(TripDetailViewModel.Tab.Itinerary) }
    val requestedTab by viewModel.requestedTab.collectAsState()
    LaunchedEffect(requestedTab) {
        requestedTab?.let { name -> runCatching { TripDetailViewModel.Tab.valueOf(name) }.getOrNull()?.let { tab = it } }
        if (requestedTab != null) viewModel.consumeRequestedTab()
    }
    var isSelecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var editingTrip by remember { mutableStateOf(false) }
    var editingCover by remember { mutableStateOf(false) }
    var confirmsDelete by remember { mutableStateOf(false) }
    var confirmsLeave by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var inviting by remember { mutableStateOf(false) }
    var confirmsCalendar by remember { mutableStateOf(false) }
    val addToCalendar = rememberCalendarExport(viewModel)
    // 멤버를 초대할 수 있을 때 (불러온 뒤, 끝나지 않은 여행)
    val canInvite = viewModel.hasLoaded && !viewModel.isPastTrip
    val scroll = rememberScrollState()
    // 표지가 위로 다 밀려 올라가면 위쪽 막대를 배경색으로 채우고 제목을 띄운다 (0 = 표지 위, 1 = 다 접힘).
    var headerHeight by remember { mutableIntStateOf(0) }
    var barHeight by remember { mutableIntStateOf(0) }
    val fadeRange = with(LocalDensity.current) { 48.dp.toPx() }
    val collapse by remember {
        derivedStateOf {
            if (headerHeight == 0) 0f
            else ((scroll.value - (headerHeight - barHeight - fadeRange)) / fadeRange).coerceIn(0f, 1f)
        }
    }
    StatusBarIcons(dark = collapse > 0.5f && !TMTheme.colors.isDark)

    ReloadOnForeground { viewModel.load() }
    ReloadOnTripChange(viewModel.trip.id, TripChange.Scope.entries.toSet()) { viewModel.load() }
    val chatStore = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel<com.joonsby.travelmate.feature.trips.chat.ChatViewModel>().store
    LaunchedEffect(viewModel.isClosed) {
        if (viewModel.isClosed) {
            // 나갔거나 지운 여행의 채팅방은 채팅 목록에서도 지운다
            chatStore.forget(viewModel.trip.id)
            onBack()
        }
    }
    LaunchedEffect(tab) {
        isSelecting = false
        selectedIds = emptySet()
    }
    // 공유하기: 멤버 채팅방에 카드로 / 다른 앱으로 글로
    viewModel.shareRequest?.let { request ->
        val shareContext = androidx.compose.ui.platform.LocalContext.current
        val chat = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel<com.joonsby.travelmate.feature.trips.chat.ChatViewModel>().store
        val shareScope = rememberCoroutineScope()
        com.joonsby.travelmate.core.designsystem.TMActionSheet(
            "공유하기", "${request.label}을 어디에 공유할까요?", onDismiss = { viewModel.shareRequest = null },
            actions = listOf(
                TMMenuItem("멤버 채팅방에 공유", Icons.Rounded.Forum, subtitle = "이 여행 채팅방에 카드로 올려요") {
                    shareScope.launch { viewModel.shareToChat(request, chat) }
                },
                TMMenuItem("다른 앱으로 공유", Icons.Rounded.Share, subtitle = "카카오톡·메시지 등") {
                    shareContext.shareText(request.text)
                },
            ),
        )
    }
    LaunchedEffect(viewModel.notice) {
        if (viewModel.notice != null) {
            delay(2_500)
            viewModel.notice = null
        }
    }
    BackHandler(isSelecting) { isSelecting = false; selectedIds = emptySet() }

    Box(Modifier.fillMaxSize().tmScreenBackground()) {
        Column(Modifier.fillMaxSize()) {
            TMRefreshBox(onRefresh = { viewModel.load() }, modifier = Modifier.weight(1f)) {
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = TMSpacing.xxl + 62.dp), verticalArrangement = Arrangement.spacedBy(TMSpacing.lg)) {
                    TripDetailHeader(
                        viewModel, onInvite = if (canInvite) ({ inviting = true }) else null,
                        onChangeCover = if (viewModel.isOwner) ({ editingCover = true }) else null, modifier = Modifier.onSizeChanged { headerHeight = it.height })
                    Column(Modifier.padding(horizontal = TMSpacing.screen).widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(TMSpacing.lg)) {
                        // 방금 만든 여행: 아직 혼자이고 보낸 초대도 없으면 멤버 초대를 한 번 권한다.
                        AnimatedVisibility(
                            viewModel.suggestsInvite && canInvite && viewModel.hasLoadedInvitations &&
                                viewModel.members.size <= 1 && viewModel.invitations.isEmpty(),
                        ) {
                            InviteSuggestionCard(onInvite = { inviting = true }, onLater = { viewModel.suggestsInvite = false })
                        }
                        val tabs = TripDetailViewModel.Tab.entries
                        TMSegmentedControl(
                            options = tabs.map {
                                when (it) {
                                    TripDetailViewModel.Tab.Itinerary -> TMSegment("일정")
                                    TripDetailViewModel.Tab.Checklist -> TMSegment("준비")
                                    TripDetailViewModel.Tab.Expenses -> TMSegment("경비", alertCount = viewModel.settlementTodo?.total ?: 0)
                                    TripDetailViewModel.Tab.Members -> TMSegment("멤버", badge = "${viewModel.members.size}")
                                }
                            },
                            selected = tabs.indexOf(tab),
                            onSelect = { tab = tabs[it] },
                        )
                        viewModel.errorMessage?.let {
                            val scope = rememberCoroutineScope()
                            TMBanner(TMBannerStyle.Error, it, actionTitle = "새로고침", onAction = { scope.launch { viewModel.load() } }, onClose = { viewModel.errorMessage = null })
                        }
                        if (!showTabContent || (!viewModel.hasLoaded && viewModel.errorMessage == null)) {
                            TMLoading("불러오는 중…")
                        } else {
                            when (tab) {
                                TripDetailViewModel.Tab.Itinerary -> ItineraryTab(viewModel, isSelecting, selectedIds, { isSelecting = it; selectedIds = emptySet() }, { selectedIds = it }, onAddToCalendar = addToCalendar, onOpenAIPlanner = { onOpenAIPlanner(viewModel.trip.id, it) }, onOpenSummary = { onOpenSummary(viewModel.trip.id) })
                                TripDetailViewModel.Tab.Checklist -> ChecklistTab(viewModel)
                                TripDetailViewModel.Tab.Expenses -> ExpensesTab(
                                    viewModel, onAdd = ::startNewExpense,
                                    onEdit = { onOpenExpenseEditor(viewModel.trip.id, it.id) },
                                    onOpen = { onOpenExpenseDetail(viewModel.trip.id, it.id) }, adding = checkingAccount,
                                    onOpenSettlement = { onOpenSettlement(viewModel.trip.id) },
                                )
                                TripDetailViewModel.Tab.Members -> MembersTab(viewModel) { inviting = true }
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(isSelecting && tab == TripDetailViewModel.Tab.Itinerary) {
                SelectionDeleteBar(viewModel, selectedIds) { isSelecting = false; selectedIds = emptySet() }
            }
        }

        // 오른쪽 아래 채팅 버튼: 이 여행의 채팅방으로 (안 읽은 수 배지, 알림을 끈 방은 세지 않는다)
        if (onOpenChat != null) {
            val chat = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel<com.joonsby.travelmate.feature.trips.chat.ChatViewModel>().store
            AnimatedVisibility(
                !isSelecting, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = TMSpacing.screen + TMSpacing.md, bottom = TMSpacing.md),
                enter = androidx.compose.animation.scaleIn() + androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.scaleOut() + androidx.compose.animation.fadeOut(),
            ) {
                com.joonsby.travelmate.feature.trips.chat.TripChatButton(chat.summary(viewModel.trip.id)?.takeUnless { it.isMuted }?.unreadCount ?: 0) {
                    onOpenChat(viewModel.trip.id)
                }
            }
        }

        val borderColor = TMTheme.colors.border
        // 위쪽 막대: 뒤로 · 제목 · ⋯ (표지 위에서는 떠 있고, 표지가 지나가면 배경색으로 채워진다)
        Row(
            Modifier.fillMaxWidth().onSizeChanged { barHeight = it.height }
                .background(TMTheme.colors.background.copy(alpha = collapse))
                .drawBehind {
                    drawLine(borderColor.copy(alpha = borderColor.alpha * collapse), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                }
                .statusBarsPadding().padding(horizontal = TMSpacing.xs, vertical = TMSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            FloatingCircleButton(Icons.AutoMirrored.Rounded.ArrowBack, "뒤로", onBack, collapse = collapse)
            Text(
                viewModel.trip.title, style = TMTheme.type.headline, color = TMTheme.colors.textPrimary,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).alpha(collapse).then(if (collapse < 0.5f) Modifier.clearAndSetSemantics {} else Modifier),
            )
            Box {
                FloatingCircleButton(Icons.Rounded.MoreHoriz, "여행 관리", { menuOpen = true }, enabled = viewModel.hasLoaded && !viewModel.isBusy, collapse = collapse)
                TMDropdownMenu(
                    menuOpen, { menuOpen = false },
                    buildList {
                        if (!viewModel.isPastTrip) {
                            add(TMMenuItem("멤버 초대하기", Icons.Rounded.PersonAdd) { inviting = true })
                            add(TMMenuItem("캘린더에 일정 넣기", Icons.Rounded.EditCalendar) { confirmsCalendar = true })
                        }
                    } + if (viewModel.isOwner) listOf(
                        TMMenuItem("여행 정보 수정", Icons.Rounded.Edit, dividerBefore = !viewModel.isPastTrip) { editingTrip = true },
                        TMMenuItem("여행 삭제", Icons.Rounded.Delete, destructive = true) { confirmsDelete = true },
                    ) else listOf(
                        TMMenuItem("여행 나가기", Icons.AutoMirrored.Rounded.ExitToApp, destructive = true, dividerBefore = !viewModel.isPastTrip) { confirmsLeave = true },
                    ),
                )
            }
        }

        viewModel.deletingCount?.let { count -> DeletingOverlay(count) }
        AnimatedVisibility(
            viewModel.notice != null,
            Modifier.align(Alignment.BottomCenter).padding(bottom = if (isSelecting) 96.dp else TMSpacing.xl),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
        ) {
            com.joonsby.travelmate.core.designsystem.TMToastBubble(viewModel.notice.orEmpty())
        }
    }

    if (confirmsCalendar) {
        TMAlert(
            "캘린더에 일정을 넣을까요?",
            "여행 기간과 일정 ${viewModel.items.size}개를 기기 캘린더에 넣어요. 출발 전날과 시간이 있는 일정 30분 전에 캘린더가 알려 줘요. 이미 넣었다면 한 번 더 들어가요.",
            "넣기", onConfirm = { addToCalendar(null) }, onDismiss = { confirmsCalendar = false },
        )
    }
    if (registeringAccount) {
        // 계좌가 없으면 경비를 등록할 수 없어 계좌 등록부터 띄우고, 등록하면 바로 경비 추가로 이어 간다.
        com.joonsby.travelmate.feature.trips.payout.PayoutSettingsSheet(
            reason = "경비를 등록하려면 정산 받을 계좌를 먼저 등록해 주세요.",
            onDismiss = { registeringAccount = false },
            onSaved = { onOpenExpenseEditor(viewModel.trip.id, null) },
        )
    }
    if (inviting) {
        FriendInviteSheet(
            "멤버 초대",
            memberIds = viewModel.members.map { it.id }.toSet(),
            pendingIds = viewModel.invitations.map { it.invitee.id }.toSet(),
            isBusy = viewModel.isBusy,
            linkInvite = LinkInviteActions(viewModel.isOwner, viewModel::inviteLinkMessage, viewModel::revokeInviteLink),
            onDismiss = {
                inviting = false
                // 초대를 보냈으면 권하는 카드는 더 보이지 않는다.
                if (viewModel.invitations.isNotEmpty() || viewModel.members.size > 1) viewModel.suggestsInvite = false
            },
        ) { viewModel.addMember(it) }
    }
    if (editingTrip) {
        TripEditorSheet(TripEditorMode.Edit(viewModel.detail), onDismiss = { editingTrip = false }, onSaved = viewModel::apply)
    }
    if (editingCover) {
        CoverSheet(viewModel.trip, onDismiss = { editingCover = false }, onSaved = viewModel::apply)
    }
    if (confirmsDelete) {
        TMAlert(
            "여행을 삭제할까요?", "휴지통으로 옮겨져 멤버들의 목록에서도 사라져요. 30일 안에는 휴지통에서 되살릴 수 있어요.",
            "삭제", onConfirm = { viewModel.deleteTrip() }, onDismiss = { confirmsDelete = false }, destructive = true,
        )
    }
    if (confirmsLeave) {
        TMAlert(
            "여행에서 나갈까요?", "다시 참여하려면 방장이 초대해 줘야 해요.",
            "나가기", onConfirm = { viewModel.leave() }, onDismiss = { confirmsLeave = false }, destructive = true,
        )
    }
}

/** 위쪽 막대의 원형 버튼 (뒤로·⋯). 표지 위에서는 어두운 원 + 흰 아이콘, 접히면(collapse=1) 배경 없이 본문 색 아이콘 */
@Composable
private fun FloatingCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit,
    enabled: Boolean = true, collapse: Float = 0f,
) {
    val tint = lerp(Color.White, TMTheme.colors.textPrimary, collapse)
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.28f * (1f - collapse)))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = tint.copy(alpha = if (enabled) 1f else 0.5f), modifier = Modifier.size(22.dp))
    }
}

/** 표지 머리: 배지, 제목, 여행지, 날짜·기간, 멤버 얼굴들. onInvite 가 있으면 멤버 사진 옆에 초대 버튼, onChangeCover 가 있으면 오른쪽 아래 카메라 버튼 */
@Composable
private fun TripDetailHeader(viewModel: TripDetailViewModel, onInvite: (() -> Unit)?, onChangeCover: (() -> Unit)?, modifier: Modifier = Modifier) {
    val trip = viewModel.trip
    val schedule = trip.schedule()
    val shape = RoundedCornerShape(bottomStart = TMRadius.xl, bottomEnd = TMRadius.xl)
    Box(modifier.fillMaxWidth().heightIn(min = 280.dp).clip(shape)) {
        DestinationCover(trip.destination, Modifier.matchParentSize(), cover = trip.cover, attributionEnd = if (onChangeCover != null) 56.dp else TMSpacing.md)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent, Color.Black.copy(alpha = 0.75f)))))
        Column(
            Modifier.align(Alignment.BottomStart).statusBarsPadding()
                .padding(start = TMSpacing.screen, end = TMSpacing.screen, top = 72.dp, bottom = TMSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            schedule.badgeText?.let {
                Text(
                    it, style = TMTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = TMTheme.colors.ink,
                    modifier = Modifier.clip(CircleShape).background(Color.White).padding(horizontal = TMSpacing.sm, vertical = TMSpacing.xxs + 1.dp),
                )
            }
            Text(trip.title, style = TMTheme.type.display, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.Place, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(16.dp))
                Text(trip.destination, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = Color.White.copy(alpha = 0.9f))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.CalendarMonth, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(14.dp))
                Text(
                    trip.shortDateRange() + (trip.durationText?.let { "  · $it" }.orEmpty()),
                    style = TMTheme.type.footnote, color = Color.White.copy(alpha = 0.85f),
                )
            }
            Row(Modifier.padding(top = TMSpacing.xxs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                MemberAvatarStack(viewModel.members)
                if (onInvite != null) {
                    Row(
                        Modifier.heightIn(min = 30.dp).clip(CircleShape).background(Color.White)
                            .clickable(role = Role.Button, onClickLabel = "멤버 초대하기", onClick = onInvite)
                            .padding(horizontal = TMSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = TMTheme.colors.ink, modifier = Modifier.size(14.dp))
                        Text(
                            if (viewModel.members.size <= 1) "함께 갈 사람 초대" else "초대",
                            style = TMTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = TMTheme.colors.ink,
                        )
                    }
                }
            }
        }
        if (onChangeCover != null) {
            Box(
                Modifier.align(Alignment.BottomEnd).padding(TMSpacing.sm).size(34.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.4f))
                    .clickable(role = Role.Button, onClickLabel = "표지 사진 바꾸기", onClick = onChangeCover),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PhotoCamera, "표지 사진 바꾸기", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** 방금 만든 여행에서 한 번 권하는 멤버 초대 카드 */
@Composable
private fun InviteSuggestionCard(onInvite: () -> Unit, onLater: () -> Unit) {
    Column(Modifier.fillMaxWidth().tmCard(), verticalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(TMTheme.colors.brand.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.People, null, tint = TMTheme.colors.brand, modifier = Modifier.size(20.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("함께 갈 사람이 있나요?", style = TMTheme.type.headline, color = TMTheme.colors.textPrimary)
                Text(
                    "초대하면 일정·경비·준비물을 같이 채우고 채팅도 할 수 있어요. 앱이 없는 친구는 카카오톡으로 링크를 보내면 돼요.",
                    style = TMTheme.type.caption, color = TMTheme.colors.textSecondary,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            TMButton("나중에", onLater, Modifier.weight(1f), kind = TMButtonKind.Secondary)
            TMButton("멤버 초대하기", onInvite, Modifier.weight(1f), icon = Icons.Rounded.PersonAdd)
        }
    }
}

/** 선택 모드에서 화면 아래에 붙는 삭제 버튼 */
@Composable
private fun SelectionDeleteBar(viewModel: TripDetailViewModel, selectedIds: Set<String>, onFinished: () -> Unit) {
    var confirms by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxWidth().background(TMTheme.colors.surface).navigationBarsPadding().padding(horizontal = TMSpacing.screen, vertical = TMSpacing.sm)) {
        TMButton(
            if (selectedIds.isEmpty()) "선택한 일정 삭제" else "선택한 일정 ${selectedIds.size}개 삭제",
            { confirms = true },
            kind = com.joonsby.travelmate.core.designsystem.TMButtonKind.Destructive,
            icon = Icons.Rounded.Delete,
            enabled = selectedIds.isNotEmpty() && !viewModel.isBusy,
        )
    }
    if (confirms) {
        TMAlert(
            "일정 ${selectedIds.size}개를 삭제할까요?", "삭제한 일정은 되돌릴 수 없어요.", "삭제",
            onConfirm = { scope.launch { if (viewModel.deleteItems(selectedIds)) onFinished() } },
            onDismiss = { confirms = false }, destructive = true,
        )
    }
}

/** 일정을 지우는 동안 화면 전체를 덮는 표시 */
@Composable
private fun DeletingOverlay(count: Int) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)).clickable(enabled = true, onClick = {}), contentAlignment = Alignment.Center) {
        Column(
            Modifier.tmShadow(RoundedCornerShape(TMRadius.lg)).clip(RoundedCornerShape(TMRadius.lg)).background(TMTheme.colors.surface)
                .padding(horizontal = TMSpacing.xl, vertical = TMSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            CircularProgressIndicator(color = TMTheme.colors.brand)
            Text(
                if (count > 1) "일정 ${count}개를 삭제하는 중…" else "일정을 삭제하는 중…",
                style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textPrimary,
            )
        }
    }
}

/** 끝난 여행의 일정·준비 탭 맨 위 안내 */
@Composable
fun PastTripNotice() {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.md)).background(TMTheme.colors.surfaceMuted)
            .padding(horizontal = TMSpacing.md, vertical = TMSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        Icon(androidx.compose.material.icons.Icons.Rounded.History, null, tint = TMTheme.colors.textSecondary, modifier = Modifier.size(16.dp))
        Text("지난 여행은 일정과 준비물을 보기만 할 수 있어요. 경비와 정산은 계속 쓸 수 있어요.", style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary)
    }
}

// 멤버 탭

@Composable
private fun MembersTab(viewModel: TripDetailViewModel, onInvite: () -> Unit) {
    var toRemove by remember { mutableStateOf<TripMember?>(null) }
    var toHost by remember { mutableStateOf<TripMember?>(null) }
    var viewing by remember { mutableStateOf<TripMember?>(null) }
    var toCancel by remember { mutableStateOf<PendingTripInvitation?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
        Column(Modifier.tmCard()) {
            viewModel.members.forEach { member ->
                MemberRow(viewModel, member, onView = { viewing = member }, onHost = { toHost = member }, onRemove = { toRemove = member })
                if (member.id != viewModel.members.last().id) HorizontalDivider(Modifier.padding(start = 56.dp), color = TMTheme.colors.border)
            }
        }
        // 수락을 기다리는 초대: 받은 사람이 수락하면 위 멤버 목록으로 옮겨 간다.
        if (viewModel.invitations.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Text(
                    "수락 대기 중 ${viewModel.invitations.size}", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold),
                    color = TMTheme.colors.textSecondary, modifier = Modifier.padding(start = TMSpacing.xxs),
                )
                Column(Modifier.tmCard()) {
                    viewModel.invitations.forEach { invitation ->
                        PendingInvitationRow(viewModel, invitation) { toCancel = invitation }
                        if (invitation.id != viewModel.invitations.last().id) HorizontalDivider(Modifier.padding(start = 56.dp), color = TMTheme.colors.border)
                    }
                }
            }
        }
        // 멤버라면 누구나 친구를 초대할 수 있다. 끝난 여행에는 새 멤버를 넣지 않는다.
        if (!viewModel.isPastTrip) TMButton("멤버 초대하기", onInvite, icon = Icons.Rounded.PersonAdd, enabled = !viewModel.isBusy)
        if (!viewModel.isOwner) Text("멤버 내보내기와 여행 정보 수정은 방장만 할 수 있어요.", style = TMTheme.type.footnote, color = TMTheme.colors.textTertiary)
    }
    toCancel?.let { invitation ->
        TMAlert(
            "초대를 취소할까요?", "${invitation.invitee.nickname}님에게 보낸 초대가 사라져요. 다시 초대할 수 있어요.",
            "초대 취소", onConfirm = { viewModel.cancelInvitation(invitation) }, onDismiss = { toCancel = null },
            destructive = true, dismissText = "닫기",
        )
    }
    toHost?.let { member ->
        TMAlert(
            "${member.nickname}님에게 방장을 넘길까요?",
            "넘기면 여행 정보 수정, 여행 삭제, 멤버 내보내기는 ${member.nickname}님만 할 수 있어요. 나는 일반 멤버가 돼요.",
            "넘기기", onConfirm = { viewModel.transferOwnership(member) }, onDismiss = { toHost = null },
        )
    }
    toRemove?.let { member ->
        TMAlert(
            "${member.nickname}님을 내보낼까요?", "${member.nickname}님은 더 이상 이 여행을 볼 수 없어요.",
            "내보내기", onConfirm = { viewModel.removeMember(member) }, onDismiss = { toRemove = null }, destructive = true,
        )
    }
    viewing?.let { member -> MemberProfileSheet(member, isMe = member.id == viewModel.currentUserId) { viewing = null } }
}

/** 수락을 기다리는 초대 한 줄: 흐린 사진, 누가 초대했는지, 취소(초대한 사람·방장만) */
@Composable
private fun PendingInvitationRow(viewModel: TripDetailViewModel, invitation: PendingTripInvitation, onCancel: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = TMSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Box(Modifier.alpha(0.6f)) { TMAvatar(invitation.invitee.nickname, imageUrl = invitation.invitee.profileImageUrl, size = 40.dp) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(invitation.invitee.nickname, style = TMTheme.type.body, color = TMTheme.colors.textPrimary)
            Text(
                if (invitation.inviter.id == viewModel.currentUserId) "내가 초대했어요 · 수락을 기다리는 중"
                else "${invitation.inviter.nickname}님이 초대했어요 · 수락을 기다리는 중",
                style = TMTheme.type.caption, color = TMTheme.colors.textTertiary,
            )
        }
        if (viewModel.canCancel(invitation)) {
            TMButton("취소", onCancel, kind = TMButtonKind.Secondary, fullWidth = false, compact = true, enabled = !viewModel.isBusy)
        }
    }
}

/** 멤버 한 줄: 방장은 사진에 왕관과 '방장', 다른 멤버는 상태 메시지(없으면 '멤버'). 방장에게만 오른쪽 ⋯ 메뉴 */
@Composable
private fun MemberRow(viewModel: TripDetailViewModel, member: TripMember, onView: () -> Unit, onHost: () -> Unit, onRemove: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = TMSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clickable(onClickLabel = "프로필을 봐요", onClick = onView),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            Box {
                TMAvatar(member.nickname, imageUrl = member.profileImageUrl)
                if (member.isOwner) {
                    Box(
                        Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(20.dp).clip(CircleShape).background(TMTheme.colors.highlight)
                            .border(2.dp, TMTheme.colors.surface, CircleShape).semantics { contentDescription = "방장" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(com.joonsby.travelmate.core.designsystem.TMIcons.Crown, null, tint = Color.White, modifier = Modifier.size(11.dp)) }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxs), verticalAlignment = Alignment.CenterVertically) {
                    Text(member.nickname, style = TMTheme.type.headline, color = TMTheme.colors.textPrimary)
                    if (member.id == viewModel.currentUserId) Text("(나)", style = TMTheme.type.footnote, color = TMTheme.colors.textTertiary)
                }
                Text(
                    if (member.isOwner) "방장" else member.statusMessage ?: "멤버",
                    style = TMTheme.type.footnote, maxLines = 1,
                    color = if (member.isOwner) TMTheme.colors.highlight else TMTheme.colors.textSecondary,
                )
            }
        }
        if (viewModel.isOwner && !member.isOwner) {
            Box {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).clickable(enabled = !viewModel.isBusy, onClickLabel = "${member.nickname}님 관리") { menuOpen = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.MoreHoriz, "${member.nickname}님 관리", tint = TMTheme.colors.textTertiary) }
                TMDropdownMenu(
                    menuOpen, { menuOpen = false },
                    listOf(
                        TMMenuItem("방장 넘기기", com.joonsby.travelmate.core.designsystem.TMIcons.CrownOutline, onClick = onHost),
                        TMMenuItem("멤버에서 내보내기", Icons.Rounded.PersonRemove, destructive = true, onClick = onRemove),
                    ),
                )
            }
        }
    }
}

/** 멤버 프로필: 채팅방 서랍과 같은 프로필 카드 (사진 크게 보기·왕관·「나」·신고·차단) */
@Composable
private fun MemberProfileSheet(member: TripMember, isMe: Boolean, onDismiss: () -> Unit) {
    var reporting by remember { mutableStateOf<com.joonsby.travelmate.core.model.ReportTarget?>(null) }
    var blocking by remember { mutableStateOf<com.joonsby.travelmate.core.model.ChatSender?>(null) }
    com.joonsby.travelmate.feature.trips.friends.ProfileCardSheet(
        user = com.joonsby.travelmate.core.model.ChatSender(member.id, member.nickname, member.profileImageUrl),
        statusMessage = member.statusMessage, isMe = isMe,
        onDismiss = onDismiss,
        onReport = { reporting = it },
        onBlock = { blocking = it },
        isOwner = member.isOwner,
    )
    reporting?.let { target -> com.joonsby.travelmate.feature.trips.profile.ReportSheet(target, onDismiss = { reporting = null }, onBlocked = onDismiss) }
    blocking?.let { user -> com.joonsby.travelmate.feature.trips.profile.BlockConfirmDialog(user, onDismiss = { blocking = null }, onBlocked = onDismiss) }
}
