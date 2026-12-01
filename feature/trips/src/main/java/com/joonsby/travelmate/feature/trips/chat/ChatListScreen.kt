package com.joonsby.travelmate.feature.trips.chat

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.SwipeAction
import com.joonsby.travelmate.core.designsystem.SwipeActionsRow
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMNotice
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMRefreshBox
import com.joonsby.travelmate.core.designsystem.TMScreenHeader
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMToast
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.designsystem.tmTap
import com.joonsby.travelmate.core.model.ChatRoomSummary
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.feature.trips.DestinationCover
import com.joonsby.travelmate.feature.trips.ReloadOnForeground
import com.joonsby.travelmate.feature.trips.list.longPressable
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 채팅 탭 (iOS ChatListView): 여행 채팅방 목록. 고정한 방이 맨 위, 나머지는 최근 대화 순.
 * 왼쪽으로 밀거나 길게 눌러 고정·알림 끄기·숨기기, 위쪽 '선택'으로 여러 방을 한꺼번에 읽음 처리하거나 숨긴다.
 * 숨긴 방과 끝난 지 7일 지난 여행 방은 맨 아래 '지난·숨긴 채팅방'으로 접는다. 채팅방은 여행에 딸려 있어 여기서 나가지 않는다.
 */
@Composable
fun ChatListScreen(store: ChatStore, onOpenRoom: (tripId: String) -> Unit) {
    val scope = rememberCoroutineScope()
    var showsArchived by rememberSaveable { mutableStateOf(false) }
    var isSelecting by rememberSaveable { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var openRowId by remember { mutableStateOf<String?>(null) }
    var isWorking by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { store.loadRooms() }
    ReloadOnForeground { store.loadRooms() }

    fun setSelecting(selecting: Boolean) {
        isSelecting = selecting
        selectedIds = emptySet()
        openRowId = null
    }

    val actions = object : ChatListRowActions {
        override fun tap(room: ChatRoomSummary) {
            when {
                openRowId != null -> openRowId = null
                isSelecting -> selectedIds = if (room.id in selectedIds) selectedIds - room.id else selectedIds + room.id
                else -> onOpenRoom(room.tripId)
            }
        }

        override fun pin(room: ChatRoomSummary) {
            scope.launch { store.setRoomPinned(room.tripId, !room.isPinned)?.let { errorMessage = it } }
        }

        override fun toggleMute(room: ChatRoomSummary) {
            scope.launch { store.setMuted(!room.isMuted, room.tripId)?.let { errorMessage = it } }
        }

        override fun markRead(room: ChatRoomSummary) {
            scope.launch { store.markRoomsRead(setOf(room.id)) }
        }

        override fun setHidden(ids: Set<String>, hidden: Boolean) {
            isWorking = true
            scope.launch {
                val failure = store.setRoomsHidden(ids, hidden)
                isWorking = false
                setSelecting(false)
                if (failure != null) errorMessage = failure
                else toast = if (hidden) "채팅방을 숨겼어요. '지난·숨긴 채팅방'에서 다시 볼 수 있어요." else "채팅방을 다시 보이게 했어요."
            }
        }
    }

    // 고정한 방이 맨 위 (서버 순서를 지키며 고정만 앞으로)
    val ordered = store.rooms.sortedByDescending { it.isPinned }
    val visibleRooms = ordered.filter { !it.isArchived() }
    val archivedRooms = store.rooms.filter { it.isArchived() }

    BackHandler(isSelecting && !showsArchived) { setSelecting(false) }

    Box(Modifier.fillMaxSize().tmScreenBackground()) {
        if (showsArchived) {
            ChatArchivedPage(
                store = store,
                rooms = archivedRooms,
                myId = store.currentUserId,
                openRowId = openRowId,
                onOpenRowChange = { openRowId = it },
                actions = actions,
                onBack = { showsArchived = false; openRowId = null },
            )
        } else {
            Column(Modifier.fillMaxSize()) {
                TMScreenHeader("채팅") {
                    if (store.rooms.isNotEmpty()) {
                        ChatHeaderTextButton(if (isSelecting) "완료" else "선택") { setSelecting(!isSelecting) }
                    }
                    val home = com.joonsby.travelmate.feature.trips.settings.LocalHomeActions.current
                    com.joonsby.travelmate.feature.trips.settings.HomeHeaderButtons(home.onCreateTrip, home.onOpenNotifications, home.onOpenSettings)
                }
                TMRefreshBox(onRefresh = { store.loadRooms() }, modifier = Modifier.weight(1f)) {
                    when (val state = store.listState) {
                        ChatStore.ListState.Idle -> ChatListProgress()
                        ChatStore.ListState.Loading -> if (store.rooms.isEmpty()) ChatListProgress() else Unit
                        is ChatStore.ListState.Failed -> Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = TMSpacing.xxxl),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            TMEmptyState(Icons.Rounded.WifiOff, "채팅을 불러오지 못했어요", state.message, tint = TMTheme.colors.highlight) {
                                TMButton(
                                    "다시 시도", onClick = { scope.launch { store.loadRooms() } },
                                    kind = TMButtonKind.Secondary, icon = Icons.Rounded.Refresh, fullWidth = false,
                                )
                            }
                        }
                        ChatStore.ListState.Loaded -> Unit
                    }
                    val showsList = when (store.listState) {
                        ChatStore.ListState.Loaded -> true
                        ChatStore.ListState.Loading -> store.rooms.isNotEmpty()
                        else -> false
                    }
                    if (showsList) {
                        if (store.rooms.isEmpty()) {
                            Column(
                                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = TMSpacing.xxxl),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                TMEmptyState(Icons.Rounded.Forum, "아직 채팅방이 없어요", "여행을 만들면 멤버와 함께 쓰는\n채팅방이 자동으로 생겨요.")
                            }
                        } else {
                            LazyColumn(
                                Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 640.dp).fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = TMSpacing.screen, vertical = TMSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                            ) {
                                if (isSelecting) {
                                    item(key = "selection-header") {
                                        val allIds = visibleRooms.map { it.id }.toSet()
                                        ChatSelectionHeader(
                                            count = selectedIds.size,
                                            allSelected = selectedIds == allIds,
                                            onToggleAll = { selectedIds = if (selectedIds == allIds) emptySet() else allIds },
                                            onCancel = { setSelecting(false) },
                                        )
                                    }
                                }
                                items(visibleRooms, key = { it.id }) { room ->
                                    ChatRoomCard(
                                        room = room,
                                        myId = store.currentUserId,
                                        isSelected = if (isSelecting) room.id in selectedIds else null,
                                        openRowId = openRowId,
                                        onOpenRowChange = { openRowId = it },
                                        actions = actions,
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                                if (!isSelecting && archivedRooms.isNotEmpty()) {
                                    item(key = "archived-folder") {
                                        ChatArchivedFolderRow(archivedRooms, Modifier.animateItem().padding(top = TMSpacing.xs)) {
                                            openRowId = null
                                            showsArchived = true
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(isSelecting, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    ChatSelectionBar(
                        selectedCount = selectedIds.size,
                        hasUnread = store.rooms.any { it.id in selectedIds && it.unreadCount > 0 },
                        working = isWorking,
                        onMarkRead = {
                            val ids = selectedIds
                            scope.launch {
                                store.markRoomsRead(ids)
                                setSelecting(false)
                            }
                        },
                        onHide = { actions.setHidden(selectedIds, true) },
                    )
                }
            }
        }
        TMToast(toast, onDismiss = { toast = null }, modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp), durationMillis = 2_500)
    }
    errorMessage?.let { TMNotice("채팅", it) { errorMessage = null } }
}

private interface ChatListRowActions {
    fun tap(room: ChatRoomSummary)
    fun pin(room: ChatRoomSummary)
    fun toggleMute(room: ChatRoomSummary)
    fun markRead(room: ChatRoomSummary)
    fun setHidden(ids: Set<String>, hidden: Boolean)
}

@Composable
private fun ChatListProgress() {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = TMSpacing.xxxl * 2), contentAlignment = Alignment.TopCenter) {
        CircularProgressIndicator(color = TMTheme.colors.brand, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
    }
}

/** 헤더의 글자 버튼 ('선택'·'완료'): 아이콘 버튼과 같은 흰 캡슐 */
@Composable
private fun ChatHeaderTextButton(text: String, onClick: () -> Unit) {
    val colors = TMTheme.colors
    Box(
        Modifier
            .height(44.dp)
            .tmShadow(CircleShape)
            .clip(CircleShape)
            .background(colors.surface)
            .border(0.5.dp, colors.border, CircleShape)
            .tmTap(onClick = onClick)
            .padding(horizontal = TMSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.brand, maxLines = 1)
    }
}

/** 지난·숨긴 채팅방 모아 보기 (최근 대화 순). 숨긴 방은 밀어서 '다시 보이기'로 위 목록에 돌려놓는다. */
@Composable
private fun ChatArchivedPage(
    store: ChatStore,
    rooms: List<ChatRoomSummary>,
    myId: String,
    openRowId: String?,
    onOpenRowChange: (String?) -> Unit,
    actions: ChatListRowActions,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        TMTopBar("지난·숨긴 채팅방", onBack)
        TMRefreshBox(onRefresh = { store.loadRooms() }, modifier = Modifier.weight(1f)) {
            LazyColumn(
                Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 640.dp).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = TMSpacing.screen, vertical = TMSpacing.md),
                verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
            ) {
                item(key = "intro") {
                    Text(
                        "목록에서 숨긴 채팅방과 여행이 끝나고 ${ChatRoomSummary.ARCHIVE_AFTER_DAYS}일이 지난 채팅방이에요. 숨긴 방은 왼쪽으로 밀어 '다시 보이기'를 누르면 위 목록으로 돌아가요.",
                        style = TMTheme.type.footnote,
                        color = TMTheme.colors.textSecondary,
                        modifier = Modifier.fillMaxWidth().padding(bottom = TMSpacing.xs),
                    )
                }
                items(rooms, key = { it.id }) { room ->
                    ChatRoomCard(room, myId, null, openRowId, onOpenRowChange, actions, Modifier.animateItem())
                }
                if (rooms.isEmpty()) {
                    item(key = "empty") {
                        Box(Modifier.fillMaxWidth().padding(top = TMSpacing.xxl), contentAlignment = Alignment.Center) {
                            TMEmptyState(Icons.Rounded.Archive, "지난·숨긴 채팅방이 없어요", "")
                        }
                    }
                }
            }
        }
    }
}

/** 목록 맨 아래 '지난·숨긴 채팅방 N' 줄. 안에 새 메시지가 있으면 안 읽은 수를 붙인다. */
@Composable
private fun ChatArchivedFolderRow(rooms: List<ChatRoomSummary>, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = TMTheme.colors
    val unread = rooms.sumOf { if (it.isMuted) 0 else it.unreadCount }
    val label = if (unread > 0) "지난·숨긴 채팅방 ${rooms.size}개, 안 읽은 메시지 ${unread}개" else "지난·숨긴 채팅방 ${rooms.size}개"
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(TMRadius.lg))
            .background(colors.surface)
            .tmTap(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .padding(horizontal = TMSpacing.md, vertical = TMSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(colors.surfaceMuted), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Archive, null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
        }
        Text("지난·숨긴 채팅방", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
        Text("${rooms.size}", style = TMTheme.type.subheadline, color = colors.textTertiary, modifier = Modifier.weight(1f))
        if (unread > 0) ChatUnreadBadge(unread, colors.danger)
        Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
    }
}

/** 방 카드: 누르면 열기(선택 중이면 고르기), 왼쪽으로 밀면 고정·알림·숨기기, 길게 누르면 같은 메뉴 */
@Composable
private fun ChatRoomCard(
    room: ChatRoomSummary,
    myId: String,
    isSelected: Boolean?,
    openRowId: String?,
    onOpenRowChange: (String?) -> Unit,
    actions: ChatListRowActions,
    modifier: Modifier = Modifier,
) {
    val colors = TMTheme.colors
    val selecting = isSelected != null
    var menuOpen by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val swipeActions = listOf(
        SwipeAction(if (room.isPinned) "고정 해제" else "상단 고정", Icons.Rounded.PushPin, colors.brand) { onOpenRowChange(null); actions.pin(room) },
        SwipeAction(
            if (room.isMuted) "알림 켜기" else "알림 끄기",
            if (room.isMuted) Icons.Rounded.Notifications else Icons.Rounded.NotificationsOff,
            colors.textSecondary,
        ) { onOpenRowChange(null); actions.toggleMute(room) },
        SwipeAction(
            if (room.isHidden) "다시 보이기" else "숨기기",
            if (room.isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
            colors.textTertiary,
        ) { onOpenRowChange(null); actions.setHidden(setOf(room.id), !room.isHidden) },
    )
    val menuItems = buildList {
        add(TMMenuItem(if (room.isPinned) "고정 해제" else "상단 고정", if (room.isPinned) Icons.Outlined.PushPin else Icons.Rounded.PushPin) { actions.pin(room) })
        add(TMMenuItem(if (room.isMuted) "알림 켜기" else "알림 끄기", if (room.isMuted) Icons.Rounded.Notifications else Icons.Rounded.NotificationsOff) { actions.toggleMute(room) })
        if (room.unreadCount > 0) add(TMMenuItem("읽음 처리", Icons.Rounded.Drafts) { actions.markRead(room) })
        add(
            TMMenuItem(if (room.isHidden) "다시 보이기" else "목록에서 숨기기", if (room.isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff) {
                actions.setHidden(setOf(room.id), !room.isHidden)
            },
        )
    }
    SwipeActionsRow(room.id, openRowId, onOpenRowChange, swipeActions, modifier, enabled = !selecting) {
        Box {
            val shape = RoundedCornerShape(TMRadius.lg)
            ChatRoomRowContent(
                room, myId, isSelected,
                Modifier
                    .tmCard(padding = 0.dp)
                    .then(if (isSelected == true) Modifier.border(2.dp, colors.brand, shape) else Modifier)
                    .longPressable(
                        onClick = { actions.tap(room) },
                        onLongClick = {
                            if (!selecting) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuOpen = true
                            }
                        },
                    ),
            )
            TMDropdownMenu(menuOpen, { menuOpen = false }, menuItems)
        }
    }
}

/** 채팅방 카드 내용: 여행지 사진, 이름·인원, 마지막 메시지, 시간, 안 읽은 수, 고정·알림 꺼짐 표시 */
@Composable
private fun ChatRoomRowContent(room: ChatRoomSummary, myId: String, isSelected: Boolean?, modifier: Modifier = Modifier) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val last = room.lastMessage
    val preview = chatListPreview(room, myId)
    val hint = if (room.unreadCount > 0) ", 안 읽은 메시지 ${room.unreadCount}개" else ""
    Row(
        modifier
            .semantics(mergeDescendants = true) { contentDescription = room.displayTitle + hint }
            .padding(TMSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(isSelected != null, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            val selected = isSelected == true
            Icon(
                if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                if (selected) "선택됨" else "선택 안 됨",
                tint = if (selected) colors.brand else colors.textTertiary,
                modifier = Modifier.size(26.dp),
            )
        }
        // 여행지 사진 (여행 목록 카드와 같은 사진. 사진을 못 받으면 여행지 색 바탕)
        DestinationCover(room.destination, Modifier.size(56.dp).clip(RoundedCornerShape(TMRadius.md)), cover = room.cover)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
                Text(
                    room.displayTitle, style = type.headline, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text("${room.memberCount}", style = type.subheadline, color = colors.textTertiary)
                if (room.isPinned) Icon(Icons.Rounded.PushPin, "상단 고정", tint = colors.brand, modifier = Modifier.size(14.dp))
                if (room.isMuted) Icon(Icons.Rounded.NotificationsOff, "알림 꺼짐", tint = colors.textTertiary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.weight(1f).widthIn(min = TMSpacing.xs))
                if (last != null) {
                    Text(chatListTime(last.createdAt), style = type.caption, color = colors.textTertiary, maxLines = 1)
                }
            }
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Text(
                    preview, style = type.subheadline,
                    color = if (last == null) colors.textTertiary else colors.textSecondary,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                // 알림을 끈 방은 눈에 덜 띄게 회색으로
                if (room.unreadCount > 0) ChatUnreadBadge(room.unreadCount, if (room.isMuted) colors.textTertiary else colors.highlight)
            }
        }
    }
}

@Composable
private fun ChatUnreadBadge(count: Int, color: Color) {
    Box(
        Modifier.defaultMinSize(minWidth = 22.dp, minHeight = 22.dp).clip(CircleShape).background(color).padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (count > 99) "99+" else "$count",
            style = TMTheme.type.caption.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = Color.White,
        )
    }
}

/** 선택 중 위쪽: 전체 선택 / N개 선택됨 / 취소 */
@Composable
private fun ChatSelectionHeader(count: Int, allSelected: Boolean, onToggleAll: () -> Unit, onCancel: () -> Unit) {
    val colors = TMTheme.colors
    val style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold)
    val shape = RoundedCornerShape(TMRadius.md)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).tmShadow(shape).clip(shape).background(colors.surface).padding(horizontal = TMSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (allSelected) "전체 해제" else "전체 선택", style = style, color = colors.brand, modifier = Modifier.align(Alignment.CenterStart).tmTap(onClick = onToggleAll).padding(vertical = TMSpacing.xs))
        Text(if (count == 0) "채팅방을 고르세요" else "${count}개 선택됨", style = style, color = colors.textPrimary)
        Text("취소", style = style, color = colors.brand, modifier = Modifier.align(Alignment.CenterEnd).tmTap(onClick = onCancel).padding(vertical = TMSpacing.xs))
    }
}

/** 선택 중 아래쪽: 고른 방 읽음 처리 / 숨기기 */
@Composable
private fun ChatSelectionBar(selectedCount: Int, hasUnread: Boolean, working: Boolean, onMarkRead: () -> Unit, onHide: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(TMTheme.colors.surface).padding(horizontal = TMSpacing.screen, vertical = TMSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        TMButton("읽음 처리", onClick = onMarkRead, modifier = Modifier.weight(1f), kind = TMButtonKind.Secondary, icon = Icons.Rounded.Drafts, enabled = hasUnread && !working)
        TMButton(
            if (selectedCount == 0) "숨기기" else "${selectedCount}개 숨기기", onClick = onHide, modifier = Modifier.weight(1f),
            icon = Icons.Rounded.VisibilityOff, enabled = selectedCount > 0 && !working,
        )
    }
}

/** 마지막 메시지 미리보기. 대화가 없으면 안내, 안내 메시지는 그대로, 이모티콘은 '이모티콘' */
private fun chatListPreview(room: ChatRoomSummary, myId: String): String {
    val last = room.lastMessage ?: return "아직 대화가 없어요. 첫 메시지를 남겨 보세요."
    if (last.kind == "system") return last.body
    val body = if (last.kind == "sticker") "이모티콘" else last.body
    if (last.senderId == myId) return "나: $body"
    return "${last.senderNickname ?: "알 수 없음"}: $body"
}

private val chatListClock = DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN)
private val chatListDay = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN)

/** 목록 시간: 오늘이면 "오후 3:20", 어제면 "어제", 그 전이면 "10월 21일" */
private fun chatListTime(createdAt: String): String {
    val instant = TripDates.parseInstant(createdAt) ?: return ""
    val zone = ZoneId.systemDefault()
    val time = instant.atZone(zone)
    val today = LocalDate.now(zone)
    return when (time.toLocalDate()) {
        today -> time.format(chatListClock)
        today.minusDays(1) -> "어제"
        else -> time.format(chatListDay)
    }
}
