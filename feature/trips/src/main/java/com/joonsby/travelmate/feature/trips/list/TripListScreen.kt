package com.joonsby.travelmate.feature.trips.list

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.data.TripChange
import com.joonsby.travelmate.core.designsystem.SwipeAction
import com.joonsby.travelmate.core.designsystem.SwipeActionsRow
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMIconButton
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMNotice
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMRefreshBox
import com.joonsby.travelmate.core.designsystem.TMScreenHeader
import com.joonsby.travelmate.core.designsystem.TMSectionHeader
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextField
import com.joonsby.travelmate.core.designsystem.TMToast
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmColor
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.designsystem.tmTap
import com.joonsby.travelmate.core.model.Trip
import com.joonsby.travelmate.core.model.TripDetail
import com.joonsby.travelmate.core.model.groupedBySchedule
import com.joonsby.travelmate.feature.trips.CreateTripCard
import com.joonsby.travelmate.feature.trips.PastTripRow
import com.joonsby.travelmate.feature.trips.ReloadOnForeground
import com.joonsby.travelmate.feature.trips.ReloadOnTripChange
import com.joonsby.travelmate.feature.trips.statusCode
import com.joonsby.travelmate.feature.trips.TripCard
import com.joonsby.travelmate.feature.trips.TripListSkeleton
import com.joonsby.travelmate.feature.trips.editor.TripEditorMode
import com.joonsby.travelmate.feature.trips.editor.TripEditorSheet
import kotlinx.coroutines.launch

private const val PAST_PREVIEW_COUNT = 3

/** 길게 누르기·밀기로 고르는 일 */
enum class TripListAction { Edit, Chat, Remove }

/**
 * 내 여행: 다가오는 여행은 큰 표지 카드, 지난 여행은 최근 3개만 작은 줄로.
 * 길게 누르면 수정·삭제(멤버는 나가기) 메뉴, 지난 여행은 왼쪽으로 밀어 삭제. 삭제는 휴지통으로 옮겨 30일 동안 되살릴 수 있다.
 */
@Composable
fun TripListScreen(
    viewModel: TripListViewModel,
    onOpenTrip: (Trip) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenPastTrips: () -> Unit,
    onCreate: () -> Unit,
    onOpenChat: (Trip) -> Unit = {},
) {
    val handler = rememberTripActionHandler(viewModel, onOpenChat)
    val scope = rememberCoroutineScope()
    var entersInviteCode by remember { mutableStateOf(false) }
    var inviteNotice by remember { mutableStateOf<String?>(null) }
    var claimed by remember { mutableStateOf<com.joonsby.travelmate.core.model.TripInvitation?>(null) }
    val accept: suspend (com.joonsby.travelmate.core.model.TripInvitation) -> Unit = { invitation ->
        viewModel.accept(invitation)?.let(onOpenTrip)
    }
    val decline: suspend (com.joonsby.travelmate.core.model.TripInvitation) -> Unit = { viewModel.decline(it) }
    ReloadOnForeground { viewModel.load() }
    ReloadOnTripChange(null, setOf(TripChange.Scope.Trip, TripChange.Scope.Members, TripChange.Scope.Expenses)) { viewModel.load() }

    Box(Modifier.fillMaxSize().tmScreenBackground()) {
        Column(Modifier.fillMaxSize()) {
            TMScreenHeader("내 여행") {
                val home = com.joonsby.travelmate.feature.trips.settings.LocalHomeActions.current
                com.joonsby.travelmate.feature.trips.settings.HomeHeaderButtons(onCreate, home.onOpenNotifications, home.onOpenSettings)
            }
            TMRefreshBox(onRefresh = { viewModel.load() }, modifier = Modifier.weight(1f)) {
                when (val state = viewModel.state) {
                    TripListViewModel.State.Loading -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { TripListSkeleton() }
                    is TripListViewModel.State.Failed -> Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = TMSpacing.xxxl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        TMEmptyState(Icons.Rounded.WifiOff, "여행을 불러오지 못했어요", state.message, tint = TMTheme.colors.highlight) {
                            val scope = rememberCoroutineScope()
                            TMButton("다시 시도", onClick = { scope.launch { viewModel.load() } }, kind = TMButtonKind.Secondary, icon = Icons.Rounded.Refresh, fullWidth = false)
                        }
                    }
                    is TripListViewModel.State.Loaded -> if (state.trips.isEmpty()) {
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = TMSpacing.xxxl),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(TMSpacing.xl),
                        ) {
                            // 여행이 없어도 받은 초대는 맨 위에 보인다.
                            Column(Modifier.padding(horizontal = TMSpacing.screen)) { TripInvitationCards(viewModel.invitations, accept, decline) }
                            TMEmptyState(Icons.Rounded.Luggage, "어디로 떠나볼까요?", "첫 여행을 만들고 일정과 멤버를\n한곳에서 함께 준비해 보세요.") {
                                TMButton("새 여행 만들기", onClick = onCreate, icon = Icons.Rounded.Add, fullWidth = false)
                            }
                            InviteCodeLink(prominent = true) { entersInviteCode = true }
                            TrashFooterLink(viewModel.trashCount, onOpenTrash)
                        }
                    } else {
                        TripList(
                            state.trips, viewModel.trashCount, onCreate, onOpenTrip, onOpenTrash, onOpenPastTrips, handler::handle,
                            header = { TripInvitationCards(viewModel.invitations, accept, decline) },
                            onEnterInviteCode = { entersInviteCode = true },
                        )
                    }
                }
            }
        }
        TrashToast(viewModel.movedToTrash != null, onUndo = viewModel::undoMoveToTrash, modifier = Modifier.align(Alignment.BottomCenter))
        TMToast(viewModel.toast, onDismiss = { viewModel.toast = null }, modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp), durationMillis = 2_500)
    }
    handler.Dialogs()
    if (entersInviteCode) {
        InviteCodeEntrySheet(onDismiss = { entersInviteCode = false }) { code ->
            scope.launch {
                viewModel.claim(code).fold(
                    onSuccess = { claimed = it },
                    onFailure = {
                        inviteNotice = if (it.statusCode == 409) "이미 함께하고 있는 여행이에요. 내 여행에서 확인해 보세요."
                        else com.joonsby.travelmate.feature.trips.userFacingMessage(it, "초대를 확인하지 못했어요. 잠시 후 다시 시도해 주세요.")
                    },
                )
            }
        }
    }
    inviteNotice?.let { TMNotice("여행 초대", it) { inviteNotice = null } }
    claimed?.let { invitation ->
        TripInvitationSheet(
            invitation,
            onAccept = { viewModel.accept(invitation, showsToast = false)?.let(onOpenTrip); claimed = null; true },
            onDecline = { val ok = viewModel.decline(invitation); if (ok) claimed = null; ok },
            onLater = { claimed = null; viewModel.toast = "내 여행 탭에서 언제든 답할 수 있어요" },
        )
    }
}

/** '초대 코드가 있나요?' (링크 대신 초대 코드를 받았을 때) */
@Composable
private fun InviteCodeLink(prominent: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().tmTap(onClick = onClick).padding(vertical = TMSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.ConfirmationNumber, null, tint = TMTheme.colors.brand, modifier = Modifier.size(16.dp))
        Text("초대 코드가 있나요?", style = (if (prominent) TMTheme.type.subheadline else TMTheme.type.footnote).copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.brand)
    }
}

/** 길게 누르기·밀기로 고른 일을 처리한다 (내 여행과 지난 여행 전체 보기가 함께 쓴다) */
class TripActionHandler(private val viewModel: TripListViewModel, private val scope: kotlinx.coroutines.CoroutineScope, private val onChat: (Trip) -> Unit = {}) {
    var removing by mutableStateOf<Trip?>(null)
    var editing by mutableStateOf<TripDetail?>(null)

    fun handle(trip: Trip, action: TripListAction) {
        when (action) {
            TripListAction.Edit -> scope.launch { viewModel.loadDetail(trip)?.let { editing = it } }
            TripListAction.Chat -> onChat(trip)
            TripListAction.Remove -> removing = trip
        }
    }

    @Composable
    fun Dialogs() {
        removing?.let { trip ->
            TMAlert(
                title = if (trip.isOwner) "여행을 휴지통으로 옮길까요?" else "여행에서 나갈까요?",
                message = if (trip.isOwner) "30일 동안 휴지통에 보관되고, 그동안 멤버들의 목록에서도 사라져요. 휴지통에서 되살릴 수 있어요."
                else "‘${trip.title}’에 다시 참여하려면 방장이 초대해 줘야 해요.",
                confirmText = if (trip.isOwner) "휴지통으로" else "나가기",
                destructive = true,
                onConfirm = { viewModel.remove(trip) },
                onDismiss = { removing = null },
            )
        }
        viewModel.actionError?.let { TMNotice("할 수 없었어요", it) { viewModel.actionError = null } }
        editing?.let { detail ->
            TripEditorSheet(
                mode = TripEditorMode.Edit(detail),
                onDismiss = { editing = null },
                onSaved = {
                    viewModel.notifyChanged(it.trip.id)
                    scope.launch { viewModel.load() }
                },
            )
        }
    }
}

@Composable
fun rememberTripActionHandler(viewModel: TripListViewModel, onChat: (Trip) -> Unit = {}): TripActionHandler {
    val scope = rememberCoroutineScope()
    val chat by androidx.compose.runtime.rememberUpdatedState(onChat)
    return remember(viewModel) { TripActionHandler(viewModel, scope) { chat(it) } }
}

@Composable
private fun TripList(
    trips: List<Trip>,
    trashCount: Int,
    onCreate: () -> Unit,
    onOpen: (Trip) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenPast: () -> Unit,
    onAction: (Trip, TripListAction) -> Unit,
    header: @Composable () -> Unit = {},
    onEnterInviteCode: () -> Unit = {},
) {
    val (upcoming, past) = remember(trips) { trips.groupedBySchedule() }
    var openRowId by rememberSaveable { mutableStateOf<String?>(null) }
    // 여행 카드의 안 읽은 메시지 수. 알림을 끈 방은 세지 않는다 (채팅 탭 배지와 같게)
    val chat = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel<com.joonsby.travelmate.feature.trips.chat.ChatViewModel>().store
    val chatUnread = { id: String -> chat.summary(id)?.takeUnless { it.isMuted }?.unreadCount ?: 0 }
    LazyColumn(
        Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 640.dp).fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = TMSpacing.screen, end = TMSpacing.screen, bottom = TMSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
    ) {
        item { header() }
        if (upcoming.isNotEmpty()) {
            item { TMSectionHeader("다가오는 여행", Modifier.padding(top = TMSpacing.xs), count = upcoming.size) }
            items(upcoming, key = { it.id }) { trip ->
                TripWithMenu(trip, onAction) { menuOpen -> TripCard(trip, Modifier.longPressable(onClick = { onOpen(trip) }, onLongClick = menuOpen), unread = chatUnread(trip.id)) }
            }
        }
        item { CreateTripCard(onCreate) }
        item { InviteCodeLink(onClick = onEnterInviteCode) }
        if (past.isNotEmpty()) {
            item { TMSectionHeader("지난 여행", Modifier.padding(top = TMSpacing.md), count = past.size) }
            item {
                PastTripRows(past.take(PAST_PREVIEW_COUNT), openRowId, { openRowId = it }, onOpen, onAction)
            }
            if (past.size > PAST_PREVIEW_COUNT) {
                item {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.md)).background(TMTheme.colors.surface)
                            .tmTap(onClick = onOpenPast).padding(horizontal = TMSpacing.md, vertical = TMSpacing.sm + 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxs),
                    ) {
                        val style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold)
                        Text("지난 여행 전체 보기", style = style, color = TMTheme.colors.brand)
                        Text("${past.size}", style = style, color = TMTheme.colors.textTertiary, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.ChevronRight, null, tint = TMTheme.colors.textTertiary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        item { TrashFooterLink(trashCount, onOpenTrash, Modifier.padding(top = TMSpacing.sm)) }
    }
}

/** 길게 누르면 뜨는 메뉴: 방장은 수정·채팅·삭제, 멤버는 채팅·나가기 */
@Composable
fun TripWithMenu(trip: Trip, onAction: (Trip, TripListAction) -> Unit, content: @Composable (openMenu: () -> Unit) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    Box {
        content {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            expanded = true
        }
        TMDropdownMenu(expanded, { expanded = false }, tripMenuItems(trip, onAction))
    }
}

fun tripMenuItems(trip: Trip, onAction: (Trip, TripListAction) -> Unit): List<TMMenuItem> = if (trip.isOwner) {
    listOf(
        TMMenuItem("여행 정보 수정", Icons.Rounded.Edit) { onAction(trip, TripListAction.Edit) },
        TMMenuItem("멤버 채팅", Icons.Rounded.Forum) { onAction(trip, TripListAction.Chat) },
        TMMenuItem("여행 삭제", Icons.Rounded.Delete, destructive = true, dividerBefore = true) { onAction(trip, TripListAction.Remove) },
    )
} else {
    listOf(
        TMMenuItem("멤버 채팅", Icons.Rounded.Forum) { onAction(trip, TripListAction.Chat) },
        TMMenuItem("여행 나가기", Icons.AutoMirrored.Rounded.ExitToApp, destructive = true, dividerBefore = true) { onAction(trip, TripListAction.Remove) },
    )
}

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.longPressable(onClick: () -> Unit, onLongClick: () -> Unit): Modifier =
    this.combinedClickable(interactionSource = null, indication = null, onLongClickLabel = "메뉴", onLongClick = onLongClick, onClick = onClick)

/** 지난 여행 줄들: 왼쪽으로 밀면 삭제(방장)·나가기(멤버), 길게 누르면 메뉴 */
@Composable
fun PastTripRows(
    trips: List<Trip>,
    openRowId: String?,
    onOpenRowChange: (String?) -> Unit,
    onOpen: (Trip) -> Unit,
    onAction: (Trip, TripListAction) -> Unit,
) {
    val danger = TMTheme.colors.danger
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        trips.forEach { trip ->
            val action = if (trip.isOwner) SwipeAction("삭제", Icons.Rounded.Delete, danger) { onAction(trip, TripListAction.Remove) }
            else SwipeAction("나가기", Icons.AutoMirrored.Rounded.ExitToApp, danger) { onAction(trip, TripListAction.Remove) }
            SwipeActionsRow(trip.id, openRowId, onOpenRowChange, listOf(action)) {
                TripWithMenu(trip, onAction) { openMenu ->
                    PastTripRow(
                        trip,
                        Modifier.tmCard(padding = TMSpacing.xs).longPressable(
                            onClick = { if (openRowId != null) onOpenRowChange(null) else onOpen(trip) },
                            onLongClick = openMenu,
                        ),
                    )
                }
            }
        }
    }
}

/** 휴지통 들어가기: 지운 여행이 있을 때만 회색 글자 한 줄 */
@Composable
fun TrashFooterLink(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (count <= 0) return
    val color = TMTheme.colors.textSecondary
    Row(
        modifier.fillMaxWidth().tmTap(onClick = onClick).padding(vertical = TMSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxs, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.DeleteOutline, null, tint = color, modifier = Modifier.size(16.dp))
        Text("휴지통 ${count}개 · 30일 뒤 완전히 삭제돼요", style = TMTheme.type.footnote, color = color)
        Icon(Icons.Rounded.ChevronRight, null, tint = color, modifier = Modifier.size(14.dp))
    }
}

/** 휴지통으로 옮긴 뒤 아래쪽에 잠깐 뜨는 알림. '되돌리기'로 바로 되살린다. */
@Composable
private fun TrashToast(visible: Boolean, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible, modifier, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
        val shape = CircleShape
        Row(
            Modifier
                .padding(horizontal = TMSpacing.screen)
                .padding(bottom = TMSpacing.md)
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .tmShadow(shape)
                .clip(shape)
                .background(TMTheme.colors.ink.copy(alpha = 0.92f))
                .padding(horizontal = TMSpacing.lg, vertical = TMSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            Icon(Icons.Rounded.Delete, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
            Text("여행을 휴지통으로 옮겼어요", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
            Text("되돌리기", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.Bold), color = tmColor(0x8FD0FF), modifier = Modifier.tmTap(onClick = onUndo).padding(vertical = 6.dp))
        }
    }
}

/** 지난 여행 전체 보기: 연도별 묶음과 검색 */
@Composable
fun PastTripsScreen(viewModel: TripListViewModel, onBack: () -> Unit, onOpenTrip: (Trip) -> Unit, onOpenChat: (Trip) -> Unit = {}) {
    val handler = rememberTripActionHandler(viewModel, onOpenChat)
    var query by rememberSaveable { mutableStateOf("") }
    var openRowId by rememberSaveable { mutableStateOf<String?>(null) }
    val past = remember(viewModel.loadedTrips) { viewModel.loadedTrips.groupedBySchedule().second }
    val words = query.trim()
    val filtered = if (words.isEmpty()) past else past.filter { it.title.contains(words, ignoreCase = true) || it.destination.contains(words, ignoreCase = true) }
    val years = filtered.groupBy { it.startDate.take(4) }.toSortedMap(compareByDescending { it })

    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMTopBar("지난 여행", onBack)
        TMTextField(
            label = "",
            value = query,
            onValueChange = { query = it },
            placeholder = "여행 이름이나 여행지",
            icon = Icons.Rounded.Search,
            modifier = Modifier.padding(horizontal = TMSpacing.screen),
        )
        TMRefreshBox(onRefresh = { viewModel.load() }, modifier = Modifier.weight(1f)) {
            LazyColumn(
                Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 640.dp).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = TMSpacing.screen, end = TMSpacing.screen, top = TMSpacing.sm, bottom = TMSpacing.xxl),
                verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
            ) {
                if (filtered.isEmpty()) {
                    item {
                        Spacer(Modifier.height(TMSpacing.xl))
                        TMEmptyState(Icons.Rounded.Search, "찾는 여행이 없어요", "여행 이름이나 여행지로 찾아보세요.")
                    }
                }
                years.forEach { (year, trips) ->
                    item(key = "y$year") { TMSectionHeader("${year}년", Modifier.padding(top = TMSpacing.xs), count = trips.size) }
                    item(key = "r$year") { PastTripRows(trips, openRowId, { openRowId = it }, onOpenTrip, handler::handle) }
                }
            }
        }
    }
    handler.Dialogs()
}
