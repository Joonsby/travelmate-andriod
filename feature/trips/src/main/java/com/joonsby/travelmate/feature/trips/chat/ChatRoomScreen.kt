package com.joonsby.travelmate.feature.trips.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMLoading
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMNotice
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMToast
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.model.ChatLongText
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.feature.trips.ReloadOnForeground
import com.joonsby.travelmate.feature.trips.StatusBarIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 채팅방 위로 밀어 넣는 화면 */
private sealed interface RoomPage {
    data class Full(val message: ChatMessage) : RoomPage
    data object Notices : RoomPage
}

/** 목록의 한 줄: 날짜 구분선 또는 메시지 */
private sealed interface RoomRow {
    val key: String

    data class Day(val date: LocalDate, override val key: String) : RoomRow
    data class Message(val item: ChatStore.DisplayMessage, val previous: ChatMessage?, val next: ChatMessage?) : RoomRow {
        override val key: String get() = item.id
    }
}

/** 오래된 것 → 최근 순서로 날짜 구분선을 끼워 넣은 뒤, 아래부터 그리도록 뒤집는다. */
private fun roomRows(messages: List<ChatStore.DisplayMessage>): List<RoomRow> {
    val rows = ArrayList<RoomRow>(messages.size + 8)
    messages.forEachIndexed { index, item ->
        val previous = messages.getOrNull(index - 1)?.message
        val next = messages.getOrNull(index + 1)?.message
        val date = item.message.localDate()
        if (date != null && previous?.localDate() != date) rows += RoomRow.Day(date, "day-$date-${item.id}")
        rows += RoomRow.Message(item, previous, next)
    }
    return rows.asReversed()
}

/** 공지 줄의 글 */
private fun roomNoticeText(pinned: ChatMessage): String = if (pinned.isCard) pinned.payload?.title ?: pinned.body else pinned.body

/**
 * 여행 단체 채팅방 (iOS ChatRoomView, 채팅 ①: 글 메시지).
 * 내 메시지는 오른쪽 파란 말풍선, 멤버의 메시지는 왼쪽에 이름·프로필과 함께 보여 준다.
 * 위쪽 공지, 대화 검색, 답장·수정·삭제·공지 등록, 긴 글 전체보기, 공지 모아 보기를 다룬다.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatRoomScreen(store: ChatStore, tripId: String, onBack: () -> Unit, onOpenTrip: (() -> Unit)? = null) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val inputFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()

    val room = store.room(tripId)
    val summary = store.summary(tripId)
    val me = store.currentUserId

    var draft by remember { mutableStateOf(TextFieldValue("")) }
    var replyingTo by remember { mutableStateOf<ChatMessage?>(null) }
    var editing by remember { mutableStateOf<ChatMessage?>(null) }
    var deleting by remember { mutableStateOf<ChatMessage?>(null) }
    var selectingText by remember { mutableStateOf<ChatMessage?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    var highlightedId by remember { mutableStateOf<String?>(null) }
    var jumpTarget by remember { mutableStateOf<String?>(null) }
    var noticeExpanded by remember { mutableStateOf(false) }
    var headerMenu by remember { mutableStateOf(false) }
    var pages by remember { mutableStateOf<List<RoomPage>>(emptyList()) }

    // 들어오면 최신 메시지를 불러오고 읽음 처리, 나가면 '보고 있는 방'에서 뺀다. 앱으로 돌아오면 그 사이 메시지를 읽는다.
    LaunchedEffect(tripId) { store.openRoom(tripId) }
    DisposableEffect(tripId) { onDispose { store.closeRoom(tripId) } }
    ReloadOnForeground { store.openRoom(tripId) }
    StatusBarIcons(dark = !colors.isDark)

    val rows = remember(room.messages) { roomRows(room.messages) }
    val currentRows by rememberUpdatedState(rows)

    fun push(page: RoomPage) {
        focusManager.clearFocus()
        pages = pages + page
    }

    fun pop() {
        pages = pages.dropLast(1)
    }

    /** 메시지로 이동해 잠깐 강조한다. 아직 안 불러온 오래된 메시지면 이전 대화를 불러온 뒤 이동한다. */
    fun jumpTo(messageId: String, delayMillis: Long = 0, onFail: () -> Unit) {
        scope.launch {
            if (delayMillis > 0) delay(delayMillis)
            if (!store.reveal(messageId, tripId)) {
                onFail()
                return@launch
            }
            highlightedId = messageId
            jumpTarget = messageId
            delay(2_000)
            if (highlightedId == messageId) highlightedId = null
        }
    }

    fun jumpToNotice(message: ChatMessage, delayMillis: Long = 0) =
        jumpTo(message.id, delayMillis) { pinError = "너무 오래된 대화라 공지 메시지로 이동하지 못했어요." }

    fun pin(message: ChatMessage?) {
        scope.launch { pinError = store.setPinned(message, tripId) }
    }

    fun startReply(message: ChatMessage) {
        editing = null
        replyingTo = message
        scope.launch { delay(50); runCatching { inputFocus.requestFocus() } }
    }

    // 게시글도 입력칸에서 고친다. (게시글 쓰기 화면은 채팅 ②)
    fun startEdit(message: ChatMessage) {
        searching = false
        replyingTo = null
        editing = message
        draft = TextFieldValue(message.body, TextRange(message.body.length))
        scope.launch { delay(50); runCatching { inputFocus.requestFocus() } }
    }

    fun cancelCompose() {
        if (editing != null) draft = TextFieldValue("")
        replyingTo = null
        editing = null
    }

    fun submit() {
        val text = draft.text
        if (!roomCanSend(text)) return
        draft = TextFieldValue("")
        val target = editing
        if (target != null) {
            editing = null
            scope.launch { pinError = store.edit(target, text) }
        } else {
            val reply = replyingTo
            replyingTo = null
            store.send(text, tripId, reply)
        }
    }

    fun copy(text: String) {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("메시지", text))
    }

    // 검색·공지에서 고른 메시지로 스크롤해 가운데쯤 둔다. (불러온 범위 밖이면 이동하지 않는다)
    LaunchedEffect(jumpTarget) {
        val target = jumpTarget ?: return@LaunchedEffect
        val index = currentRows.indexOfFirst { it is RoomRow.Message && it.item.message.id == target }
        if (index >= 0) {
            listState.scrollToItem(index)
            val viewport = listState.layoutInfo.viewportSize.height
            val size = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.size ?: 0
            if (viewport > size) listState.scrollBy(-(viewport - size) / 2f)
        }
        jumpTarget = null
    }

    // 내가 보낸 메시지가 붙으면 위로 올려 보던 중이어도 맨 아래로. 맨 아래를 보던 중이면 새 메시지를 따라 내려간다.
    val lastItem = room.messages.lastOrNull()
    var previousLastId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(lastItem?.id) {
        val previous = previousLastId
        previousLastId = lastItem?.id
        if (previous == null || lastItem == null) return@LaunchedEffect
        if (lastItem.message.sender?.id == me || listState.firstVisibleItemIndex <= 2) listState.scrollToItem(0)
    }

    // 위로 올려 보는 동안 오른쪽 아래에 '맨 아래로' 버튼
    val showsBottomButton by remember {
        derivedStateOf {
            val viewport = listState.layoutInfo.viewportSize.height
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > viewport / 2
        }
    }

    BackHandler(enabled = pages.isEmpty() && (searching || editing != null || replyingTo != null)) {
        if (searching) {
            searching = false
            highlightedId = null
        } else {
            cancelCompose()
        }
    }
    BackHandler(enabled = pages.isNotEmpty()) { pop() }

    Box(Modifier.fillMaxSize().tmScreenBackground()) {
        Column(Modifier.fillMaxSize().imePadding()) {
            // 위쪽 막대: 뒤로 · 방 이름과 인원 · 검색 · 서랍
            Box(Modifier.fillMaxWidth().background(colors.background).statusBarsPadding().heightIn(min = 52.dp).padding(horizontal = TMSpacing.xs)) {
                RoomBarButton(Icons.AutoMirrored.Rounded.ArrowBack, "뒤로", onBack, Modifier.align(Alignment.CenterStart))
                Column(
                    Modifier.align(Alignment.Center).padding(horizontal = 96.dp).semantics(mergeDescendants = true) {},
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(summary?.displayTitle ?: "채팅", style = type.headline, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (summary != null && !summary.isDirect) {
                        Text(
                            listOf("${summary.memberCount}명", summary.destination).filter { it.isNotBlank() }.joinToString(" · "),
                            style = type.caption, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                    RoomBarButton(Icons.Rounded.Search, "대화 검색", {
                        focusManager.clearFocus()
                        replyingTo = null
                        editing = null
                        searching = true
                    })
                    // 서랍(대화상대·사진·설정)은 다음 단계. 지금은 게시판만 연다.
                    Box {
                        RoomBarButton(Icons.Rounded.Menu, "채팅방 서랍 열기", { focusManager.clearFocus(); headerMenu = true })
                        TMDropdownMenu(headerMenu, { headerMenu = false }, listOf(
                            TMMenuItem("게시판", Icons.AutoMirrored.Rounded.List) { push(RoomPage.Notices) },
                        ))
                    }
                }
            }

            // 위쪽에 고정된 공지. 누르면 원래 메시지로 이동해 잠깐 강조한다.
            room.pinned?.let { pinned ->
                var menu by remember { mutableStateOf(false) }
                val isLong = !pinned.isCard && ChatLongText.preview(pinned.body) != null
                val noticeShape = RoundedCornerShape(TMRadius.md)
                Box(Modifier.padding(start = TMSpacing.md, end = TMSpacing.md, top = TMSpacing.xs)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .tmShadow(noticeShape)
                            .clip(noticeShape)
                            .background(colors.surface)
                            .border(1.dp, colors.border.copy(alpha = 0.7f), noticeShape)
                            .combinedClickable(
                                onClickLabel = "공지 메시지로 이동",
                                onLongClick = { menu = true },
                                onClick = { jumpToNotice(pinned) },
                            )
                            .padding(TMSpacing.sm)
                            .semantics { contentDescription = "공지: ${roomNoticeText(pinned)}" },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                    ) {
                        Icon(Icons.Rounded.Campaign, null, tint = colors.brand, modifier = Modifier.size(24.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                roomNoticeText(pinned),
                                style = type.subheadline,
                                color = colors.textPrimary,
                                maxLines = if (noticeExpanded) (if (isLong) 8 else Int.MAX_VALUE) else 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (noticeExpanded) {
                                pinned.sender?.let { sender ->
                                    Text("${sender.nickname} · ${RoomTimeFormat.listTime(pinned.createdAt)}", style = type.caption, color = colors.textTertiary)
                                }
                                if (isLong) {
                                    Text(
                                        "전체보기",
                                        style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.brand,
                                        modifier = Modifier.padding(top = 2.dp).clickable(role = Role.Button) { push(RoomPage.Full(pinned)) },
                                    )
                                }
                            }
                        }
                        Icon(
                            Icons.Rounded.MoreHoriz, "공지 메뉴", tint = colors.textSecondary,
                            modifier = Modifier.size(28.dp).clip(CircleShape).clickable(role = Role.Button) { menu = true }.padding(2.dp),
                        )
                    }
                    Box(Modifier.align(Alignment.TopEnd)) {
                        TMDropdownMenu(menu, { menu = false }, buildList {
                            add(TMMenuItem("메시지로 이동", Icons.Rounded.SubdirectoryArrowRight) { jumpToNotice(pinned) })
                            add(TMMenuItem(if (noticeExpanded) "접기" else "펼쳐 보기", if (noticeExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore) {
                                noticeExpanded = !noticeExpanded
                            })
                            add(TMMenuItem("게시판", Icons.AutoMirrored.Rounded.List) { push(RoomPage.Notices) })
                            if (pinned.sender?.id == me) {
                                if (pinned.isEditableText) add(TMMenuItem("수정", Icons.Rounded.Edit) { startEdit(pinned) })
                                add(TMMenuItem("삭제", Icons.Rounded.Delete, destructive = true) { deleting = pinned })
                            }
                            add(TMMenuItem("공지 내리기", Icons.Rounded.Close) { pin(null) })
                        })
                    }
                }
            }

            // 메시지 목록: 아래부터 쌓는다 (가장 최근 메시지가 맨 아래).
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    contentPadding = PaddingValues(start = TMSpacing.md, end = TMSpacing.md, top = TMSpacing.sm, bottom = TMSpacing.sm),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(rows, key = { it.key }, contentType = { if (it is RoomRow.Day) 0 else 1 }) { row ->
                        when (row) {
                            is RoomRow.Day -> RoomDayDivider(row.date)
                            is RoomRow.Message -> {
                                val item = row.item
                                val message = item.message
                                if (message.isSystem) {
                                    RoomSystemMessage(message.body)
                                } else {
                                    val isNotice = room.pinned?.id == message.id
                                    RoomMessageRow(
                                        item = item,
                                        isMine = message.sender?.id == me,
                                        unreadCount = store.unreadCount(message, tripId),
                                        startsGroup = !roomSameGroup(row.previous, message),
                                        endsGroup = !roomSameGroup(message, row.next),
                                        isHighlighted = highlightedId == message.id,
                                        isNotice = isNotice,
                                        actions = RoomMessageActions(
                                            onRetry = { store.retry(item) },
                                            onDiscard = { store.discard(item) },
                                            onOpenCard = { onOpenTrip?.invoke() ?: onBack() },
                                            onPin = { pin(if (isNotice) null else message) },
                                            onReply = { startReply(message) },
                                            onEdit = { startEdit(message) },
                                            onDelete = { deleting = message },
                                            onCopy = { copy(message.body) },
                                            onSelectText = { selectingText = message },
                                            onShowAll = { push(RoomPage.Full(message)) },
                                            onOpenReply = {
                                                message.replyTo?.let { reply ->
                                                    jumpTo(reply.id) { toast = "너무 오래된 대화라 이동하지 못했어요." }
                                                }
                                            },
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    if (room.hasLoaded && room.messages.isEmpty()) {
                        item(key = "empty") { RoomEmpty(summary?.isDirect == true, summary?.displayTitle.orEmpty()) }
                    }
                    val error = room.error
                    if (error != null && !room.hasLoaded) {
                        item(key = "error") {
                            TMBanner(
                                TMBannerStyle.Error, error, Modifier.padding(TMSpacing.screen - TMSpacing.md),
                                actionTitle = "다시 시도", onAction = { scope.launch { store.retryRoom(tripId) } },
                            )
                        }
                    }
                    // 맨 위에 닿으면 이전 메시지를 더 불러온다.
                    if (room.hasLoaded && room.hasOlder) {
                        item(key = "older") {
                            LaunchedEffect(room.messages.firstOrNull()?.id) { store.loadOlder(tripId) }
                            Box(Modifier.fillMaxWidth().padding(TMSpacing.md), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(22.dp), color = colors.textTertiary, strokeWidth = 2.dp)
                            }
                        }
                    }
                }
                if (!room.hasLoaded && room.error == null) TMLoading(modifier = Modifier.align(Alignment.Center))
                androidx.compose.animation.AnimatedVisibility(
                    visible = showsBottomButton,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = TMSpacing.sm, bottom = TMSpacing.xs),
                    enter = scaleIn(initialScale = 0.5f) + fadeIn(),
                    exit = scaleOut(targetScale = 0.5f) + fadeOut(),
                ) {
                    Box(
                        Modifier
                            .padding(3.dp)
                            .size(38.dp)
                            .tmShadow(CircleShape)
                            .clip(CircleShape)
                            .background(colors.surface)
                            .border(1.dp, colors.border.copy(alpha = 0.6f), CircleShape)
                            .clickable(role = Role.Button, onClickLabel = "맨 아래로 이동") { scope.launch { listState.scrollToItem(0) } },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.KeyboardArrowDown, "맨 아래로 이동", tint = colors.textPrimary, modifier = Modifier.size(24.dp)) }
                }
            }

            if (searching) {
                RoomSearchBar(
                    store, tripId,
                    onJump = { id ->
                        highlightedId = id
                        jumpTarget = id
                    },
                    onClose = {
                        searching = false
                        highlightedId = null
                    },
                )
            } else {
                RoomComposer(
                    draft = draft,
                    onDraftChange = { draft = it },
                    editing = editing,
                    replyingTo = replyingTo,
                    currentUserId = me,
                    focusRequester = inputFocus,
                    onCancel = ::cancelCompose,
                    onSubmit = ::submit,
                )
            }
        }

        TMToast(toast, { toast = null }, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 60.dp))

        // 전체보기·게시판은 오른쪽에서 밀려 들어온다.
        AnimatedContent(
            targetState = pages.lastOrNull(),
            transitionSpec = { slideInHorizontally { it } togetherWith slideOutHorizontally { it } },
            label = "roomPage",
        ) { page ->
            when (page) {
                null -> Box(Modifier)
                is RoomPage.Full -> RoomFullMessage(page.message, onBack = ::pop)
                RoomPage.Notices -> RoomNoticeHistory(
                    store, tripId,
                    onBack = ::pop,
                    onOpenMessage = { message ->
                        // 게시판을 닫고 채팅방에서 그 메시지로 이동한다.
                        pages = emptyList()
                        jumpToNotice(message, delayMillis = 400)
                    },
                    onEdit = { message ->
                        pages = emptyList()
                        startEdit(message)
                    },
                    onReadAll = { push(RoomPage.Full(it)) },
                )
            }
        }
    }

    deleting?.let { message ->
        TMAlert(
            title = "메시지를 삭제할까요?",
            message = if (message.id == room.pinned?.id) "지금 공지도 함께 내려가고, 멤버들의 채팅방에서도 ‘삭제된 메시지입니다.’로 바뀌어요."
            else "멤버들의 채팅방에서도 ‘삭제된 메시지입니다.’로 바뀌어요.",
            confirmText = "삭제",
            destructive = true,
            onConfirm = { scope.launch { pinError = store.delete(message) } },
            onDismiss = { deleting = null },
        )
    }
    selectingText?.let { message ->
        RoomSelectableTextSheet(message, onCopy = { copy(message.body) }, onDismiss = { selectingText = null })
    }
    pinError?.let { TMNotice("공지", it) { pinError = null } }
    store.lastError?.let { TMNotice("보내지 못했어요", it) { store.lastError = null } }
}

/** 위쪽 막대의 아이콘 버튼 (44dp, 브랜드색) */
@Composable
private fun RoomBarButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = TMTheme.colors.brand) }
}

/** 아직 메시지가 없는 방 */
@Composable
private fun RoomEmpty(isDirect: Boolean, title: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = TMSpacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Icon(Icons.Rounded.Forum, null, tint = TMTheme.colors.brand.copy(alpha = 0.7f), modifier = Modifier.size(40.dp))
        Text(
            if (isDirect) "${title}님과 대화를 시작해 보세요" else "멤버와 대화를 시작해 보세요",
            style = TMTheme.type.headline, color = TMTheme.colors.textPrimary,
        )
        Text(
            if (isDirect) "메시지를 보내거나 위쪽 전화 버튼으로\n통화를 걸 수 있어요." else "일정 상의, 정산, 준비물 메모를\n여기서 함께 나눌 수 있어요.",
            style = TMTheme.type.subheadline, color = TMTheme.colors.textSecondary, textAlign = TextAlign.Center,
        )
    }
}
