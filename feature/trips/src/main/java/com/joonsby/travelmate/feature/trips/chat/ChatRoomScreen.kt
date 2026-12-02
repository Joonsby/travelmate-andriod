package com.joonsby.travelmate.feature.trips.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ime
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
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.rounded.Call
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.joonsby.travelmate.core.designsystem.TMActionSheet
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
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.model.ChatLongText
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.feature.trips.ReloadOnForeground
import com.joonsby.travelmate.feature.trips.StatusBarIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 채팅방 위로 밀어 넣는 화면 */
private sealed interface RoomPage {
    data class Full(val message: ChatMessage) : RoomPage
    data class Board(val tab: RoomBoardTab = RoomBoardTab.Notices) : RoomPage
}

/** 게시글 쓰기·고치기 (editing 이 null 이면 새 글) */
private class RoomPostRequest(val editing: ChatMessage?)

/** 크게 보기: 넘겨 볼 메시지들과 처음 볼 순서 */
private class RoomViewerRequest(val messages: List<ChatMessage>, val startIndex: Int)

@Composable
private fun RoomTypingIndicator(names: List<String>) {
    val transition = rememberInfiniteTransition(label = "채팅 입력 중")
    val color = TMTheme.colors.textSecondary
    val text = if (names.size == 1) "${names.first()}님이 입력 중" else "${names.first()}님 외 ${names.size - 1}명 입력 중"
    Row(
        Modifier.fillMaxWidth().padding(horizontal = TMSpacing.screen, vertical = TMSpacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(450 + index * 110), RepeatMode.Reverse),
                label = "입력 표시 점",
            )
            Box(Modifier.size(4.dp).background(color.copy(alpha = alpha), CircleShape))
        }
        Text(text, Modifier.padding(start = TMSpacing.xxs), color = color, style = TMTheme.type.caption,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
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

/** 공지 줄의 글. 사진·동영상은 "사진 3장, 동영상 1개"·"동영상 0:12" 처럼 */
private fun roomNoticeText(pinned: ChatMessage): String =
    chatMediaNoticeLabel(pinned) ?: if (pinned.isCard) pinned.payload?.title ?: pinned.body else pinned.body

/**
 * 여행 단체 채팅방 (iOS ChatRoomView).
 * 내 메시지는 오른쪽 파란 말풍선, 멤버의 메시지는 왼쪽에 이름·프로필과 함께 보여 준다.
 * 위쪽 공지, 대화 검색, 답장·수정·삭제·공지 등록, 긴 글 전체보기, 게시판, 서랍,
 * + 메뉴(사진·카메라·파일·링크·게시글·송금 요청·정산 공유), 이모티콘, 사진·동영상 크게 보기를 다룬다.
 * showsListActions: 서랍의 '채팅 목록에서 숨기기' 카드 (여행 화면에서 연 채팅방이면 false)
 */
@Composable
fun ChatRoomScreen(
    store: ChatStore,
    tripId: String,
    onBack: () -> Unit,
    onOpenTrip: ((com.joonsby.travelmate.feature.trips.TripOpenTarget) -> Unit)? = null,
    showsListActions: Boolean = true,
) {
    ProvideChatPreferences { ChatRoomContent(store, tripId, onBack, onOpenTrip, showsListActions) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRoomContent(
    store: ChatStore,
    tripId: String,
    onBack: () -> Unit,
    onOpenTrip: ((com.joonsby.travelmate.feature.trips.TripOpenTarget) -> Unit)?,
    showsListActions: Boolean,
) {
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
    val mentionableMembers = remember(room.members, me) { room.members.filter { it.id != me } }
    val mentionNames = remember(room.members) { room.members.map { it.nickname } }
    // 그룹콜 (로그인한 화면 최상위에서 내려준다)
    val calls = com.joonsby.travelmate.feature.trips.call.LocalGroupCalls.current
    val callAvailable = room.call?.available == true && calls != null

    /** 그룹콜에 들어간다 (아무도 없으면 시작). */
    fun startCall() {
        focusManager.clearFocus()
        calls?.join(tripId, summary?.displayTitle ?: "그룹콜")
    }
    // 이 방에 따로 고른 배경 (없으면 설정의 기본 배경)
    var roomBackground by remember(tripId) { mutableStateOf(ChatBackground.saved(context, tripId)) }
    val background = roomBackground ?: ChatBackground.from(chatPreferences().background) ?: ChatBackground.Standard

    val draftState = remember(tripId) { mutableStateOf(TextFieldValue("")) }
    var draft by draftState
    var replyingTo by remember { mutableStateOf<ChatMessage?>(null) }
    var editing by remember { mutableStateOf<ChatMessage?>(null) }
    var deleting by remember { mutableStateOf<ChatMessage?>(null) }
    var selectingText by remember { mutableStateOf<ChatMessage?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    val search = if (searching) remember(tripId) { RoomSearchState(store, tripId) } else null
    var highlightedId by remember { mutableStateOf<String?>(null) }
    var jumpTarget by remember { mutableStateOf<String?>(null) }
    var noticeExpanded by remember { mutableStateOf(false) }
    var pages by remember { mutableStateOf<List<RoomPage>>(emptyList()) }
    var showsDrawer by remember { mutableStateOf(false) }
    var showsPlusMenu by remember { mutableStateOf(false) }
    var showsLinkComposer by remember { mutableStateOf(false) }
    var showsCameraChoice by remember { mutableStateOf(false) }
    var showsTransferComposer by remember { mutableStateOf(false) }
    var postComposer by remember { mutableStateOf<RoomPostRequest?>(null) }
    var boardReload by remember { mutableIntStateOf(0) }
    var viewer by remember { mutableStateOf<RoomViewerRequest?>(null) }
    // 신고할 메시지 · 프로필을 볼 대화상대 · 차단할 사람
    var reporting by remember { mutableStateOf<com.joonsby.travelmate.core.model.ReportTarget?>(null) }
    var profileOf by remember { mutableStateOf<com.joonsby.travelmate.core.model.ChatSender?>(null) }
    var blocking by remember { mutableStateOf<com.joonsby.travelmate.core.model.ChatSender?>(null) }
    // 키보드 자리에 연 이모티콘 창과, 보내려고 고른 이모티콘
    var showsStickers by remember { mutableStateOf(false) }
    var pickedSticker by remember { mutableStateOf<RoomPickedSticker?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    val ime = WindowInsets.ime
    val density = LocalDensity.current

    LaunchedEffect(listState, ime, density, searching) {
        if (searching) return@LaunchedEffect
        var wasOpen = false
        snapshotFlow { ime.getBottom(density) }.collectLatest { bottom ->
            val isOpen = bottom > 0
            val justOpened = isOpen && !wasOpen
            wasOpen = isOpen
            if (justOpened) listState.scrollToItem(0)
            if (isOpen) {
                delay(120)
                listState.scrollToItem(0)
            }
        }
    }
    LaunchedEffect(showsStickers) {
        if (showsStickers) {
            listState.scrollToItem(0)
            withFrameNanos { }
            listState.scrollToItem(0)
        }
    }

    val pickers = rememberAttachmentPickers(
        onPicked = { store.sendAttachments(it, tripId) },
        onError = { store.lastError = it },
    )

    // 들어오면 최신 메시지를 불러오고 읽음 처리, 나가면 '보고 있는 방'에서 뺀다. 앱으로 돌아오면 그 사이 메시지를 읽는다.
    LaunchedEffect(tripId) { store.openRoom(tripId) }
    DisposableEffect(tripId) {
        store.enterRoom(tripId)
        onDispose { store.closeRoom(tripId) }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { store.setTyping(tripId, false) }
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

    fun startEdit(message: ChatMessage) {
        store.setTyping(tripId, false)
        // 게시글은 게시글 쓰기 화면에서 고친다. (긴 글·공지 여부)
        if (message.isPost) {
            focusManager.clearFocus()
            postComposer = RoomPostRequest(message)
            return
        }
        searching = false
        showsStickers = false
        pickedSticker = null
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
        val sticker = pickedSticker
        if (!roomCanSend(text, sticker != null)) return
        store.setTyping(tripId, false)
        draft = TextFieldValue("")
        val target = editing
        val mentions = if (target == null) ChatMentions.ids(text, mentionableMembers) else emptyList()
        if (sticker != null) {
            // 이모티콘을 먼저 보내고, 함께 쓴 글이 있으면 이어서 보낸다.
            val reply = replyingTo
            replyingTo = null
            pickedSticker = null
            StickerLibrary.send(store, sticker.id, sticker.glyph, tripId, reply)
            if (ChatLongText.length(text) > 0) store.send(text, tripId, mentions = mentions)
            return
        }
        if (target != null) {
            editing = null
            scope.launch { pinError = store.edit(target, text) }
        } else {
            val reply = replyingTo
            replyingTo = null
            store.send(text, tripId, reply, mentions)
        }
    }

    fun copy(text: String) {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("메시지", text))
    }

    /** 이모티콘 창 열기 / 키보드로 돌아가기 (이모티콘 창은 키보드 자리에 연다) */
    fun toggleStickers() {
        if (showsStickers) {
            showsStickers = false
            runCatching { inputFocus.requestFocus() }
            keyboard?.show()
        } else {
            focusManager.clearFocus()
            keyboard?.hide()
            showsStickers = true
        }
    }

    /** 말풍선의 사진·동영상을 누르면: 이 방에서 불러온 사진·동영상을 좌우로 넘겨 본다. */
    fun openViewer(message: ChatMessage, partIndex: Int) {
        focusManager.clearFocus()
        val roomMedia = room.messages.filter { it.status == ChatStore.DisplayMessage.Status.Sent }.map { it.message }
        viewer = if (roomMedia.any { it.id == message.id }) {
            RoomViewerRequest(roomMedia, chatMediaViewerIndex(roomMedia, message, partIndex))
        } else {
            // 불러온 범위 밖(공지·게시판·서랍)이면 그 메시지 안의 것만 넘겨 본다.
            RoomViewerRequest(listOf(message), chatMediaViewerIndex(listOf(message), message, partIndex))
        }
    }

    /** 파일을 받아 그 형식을 여는 앱으로 연다. */
    fun openFile(message: ChatMessage) {
        val payload = message.payload
        val url = store.fileUrl(payload?.url) ?: return
        val name = payload?.fileName ?: "파일"
        scope.launch {
            val saved = ChatMediaFiles.downloadToCache(context, url, name)
            if (saved == null) {
                Toast.makeText(context, "파일을 받지 못했어요.", Toast.LENGTH_SHORT).show()
            } else {
                val type = payload?.contentType ?: saved.second ?: AttachmentFileProvider.mimeType(name) ?: "application/octet-stream"
                runCatching { ChatMediaFiles.open(context, saved.first, type) }
            }
        }
    }

    /** 서랍의 사진·동영상·파일을 누르면 (묶음 안 한 장은 그 한 장만 담은 메시지로 온다) */
    fun openDrawerMedia(part: ChatMessage) {
        if (part.kind == "photo" || part.kind == "video") viewer = RoomViewerRequest(listOf(part), 0) else openFile(part)
    }

    /** 공지 미리보기를 누르면 그 공지의 사진·동영상을 바로 크게 본다. */
    fun openNoticeMedia(pinned: ChatMessage) {
        focusManager.clearFocus()
        viewer = RoomViewerRequest(listOf(pinned), 0)
    }

    fun shareSettlement() {
        scope.launch { if (!store.share("settlement", null, tripId)) store.lastError = "정산 결과를 공유하지 못했어요." }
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

    fun closeSearch() {
        focusManager.clearFocus()
        searching = false
        highlightedId = null
    }

    fun jumpToSearchResult(id: String) {
        highlightedId = id
        jumpTarget = id
    }

    BackHandler(enabled = pages.isEmpty() && (showsStickers || searching || editing != null || replyingTo != null)) {
        if (showsStickers) {
            showsStickers = false
        } else if (searching) {
            closeSearch()
        } else {
            cancelCompose()
        }
    }
    BackHandler(enabled = pages.isNotEmpty()) { pop() }

    Box(Modifier.fillMaxSize().background(background.color)) {
        Column(Modifier.fillMaxSize().imePadding()) {
            // 위쪽 막대: 뒤로 · 방 이름과 인원 · 그룹콜 · 검색 · 서랍
            if (search != null) RoomSearchField(search, ::closeSearch, ::jumpToSearchResult)
            else Box(Modifier.fillMaxWidth().background(colors.background).statusBarsPadding().heightIn(min = 52.dp).padding(horizontal = TMSpacing.xs)) {
                RoomBarButton(Icons.AutoMirrored.Rounded.ArrowBack, "뒤로", onBack, Modifier.align(Alignment.CenterStart))
                Column(
                    Modifier.align(Alignment.Center).padding(horizontal = if (callAvailable) 140.dp else 96.dp).semantics(mergeDescendants = true) {},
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
                    // 그룹콜 (통화 서비스가 준비된 서버에서만)
                    if (callAvailable) RoomBarButton(Icons.Outlined.Call, "그룹콜", ::startCall)
                    RoomBarButton(Icons.Rounded.Search, "대화 검색", {
                        focusManager.clearFocus()
                        replyingTo = null
                        editing = null
                        showsStickers = false
                        searching = true
                    })
                    RoomBarButton(Icons.Rounded.Menu, "채팅방 서랍 열기", {
                        focusManager.clearFocus()
                        showsDrawer = true
                    })
                }
            }

            // 멤버들이 그룹콜 중이면 맨 위에 띄운다. (내가 들어가 있으면 화면 가장자리의 통화 표시로 돌아간다)
            val call = room.call
            androidx.compose.animation.AnimatedVisibility(call != null && call.isActive && calls != null && calls.tripId != tripId) {
                if (call != null) com.joonsby.travelmate.feature.trips.call.CallBanner(call, ::startCall, if (summary?.isDirect == true) "통화 중" else "그룹콜 중")
            }

            // 위쪽에 고정된 공지. 누르면 원래 메시지로 이동해 잠깐 강조한다.
            room.pinned?.let { pinned ->
                var menu by remember { mutableStateOf(false) }
                val mediaLabel = chatMediaNoticeLabel(pinned)
                val isLong = mediaLabel == null && !pinned.isCard && ChatLongText.preview(pinned.body) != null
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
                        // 사진·동영상 공지는 작은 미리보기. 누르면 바로 크게 본다.
                        if (mediaLabel != null) {
                            ChatMediaThumbnail(
                                pinned, store, onClick = { openNoticeMedia(pinned) },
                                modifier = Modifier.size(40.dp).semantics { contentDescription = "$mediaLabel 크게 보기" },
                                showsCount = true, cornerRadius = 8.dp,
                            )
                        } else {
                            Icon(Icons.Rounded.Campaign, null, tint = colors.brand, modifier = Modifier.size(24.dp))
                        }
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
                            if (mediaLabel == null) {
                                add(TMMenuItem(if (noticeExpanded) "접기" else "펼쳐 보기", if (noticeExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore) {
                                    noticeExpanded = !noticeExpanded
                                })
                            }
                            add(TMMenuItem("게시판", Icons.AutoMirrored.Rounded.List) { push(RoomPage.Board()) })
                            if (pinned.sender?.id == me) {
                                // 글·게시글은 게시글 쓰기 화면에서 고친다. (공지 체크로 공지 여부도)
                                if (pinned.isEditableText) add(TMMenuItem("수정", Icons.Rounded.Edit) {
                                    focusManager.clearFocus()
                                    postComposer = RoomPostRequest(pinned)
                                })
                                add(TMMenuItem("삭제", Icons.Rounded.Delete, destructive = true) { deleting = pinned })
                            }
                            add(TMMenuItem("공지 내리기", com.joonsby.travelmate.core.designsystem.TMIcons.PinSlash) { pin(null) })
                        })
                    }
                }
            }

            // 메시지 목록: 아래부터 쌓는다 (가장 최근 메시지가 맨 아래).
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // 키보드처럼 대화 쪽 빈 곳을 누르면 이모티콘 창을 닫는다.
                    .then(if (showsStickers) Modifier.pointerInput(Unit) { detectTapGestures { showsStickers = false } } else Modifier),
            ) {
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
                                        searchKeyword = search?.highlightKeyword,
                                        isNotice = isNotice,
                                        actions = RoomMessageActions(
                                            onRetry = { store.retry(item) },
                                            onDiscard = { store.discard(item) },
                                            onOpenCard = {
                                                val target = when (message.kind) {
                                                    "itinerary" -> com.joonsby.travelmate.feature.trips.TripOpenTarget.Itinerary
                                                    "expense" -> com.joonsby.travelmate.feature.trips.TripOpenTarget.Expenses
                                                    "settlement" -> com.joonsby.travelmate.feature.trips.TripOpenTarget.Settlement
                                                    else -> com.joonsby.travelmate.feature.trips.TripOpenTarget.Trip
                                                }
                                                onOpenTrip?.invoke(target) ?: onBack()
                                            },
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
                                            onOpenViewer = ::openViewer,
                                            onReport = { message.sender?.let { reporting = com.joonsby.travelmate.core.model.ReportTarget.Message(message.id, it) } },
                                            onOpenProfile = { message.sender?.let { sender -> profileOf = sender } },
                                        ),
                                        store = store,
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
                            .clickable(role = Role.Button, onClickLabel = "맨 아래로 이동") {
                                scope.launch {
                                    listState.animateScrollToItem(0)
                                    listState.scrollToItem(0)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.KeyboardArrowDown, "맨 아래로 이동", tint = colors.textPrimary, modifier = Modifier.size(24.dp)) }
                }
            }

            if (search != null) {
                RoomSearchToolbar(search, room.members, summary?.createdAt, ::jumpToSearchResult)
            } else {
                val typing = store.typingIn(tripId)
                if (typing.isNotEmpty()) RoomTypingIndicator(typing.map { it.nickname })
                RoomComposer(
                    draftState = draftState,
                    mentionableMembers = mentionableMembers,
                    mentionNames = mentionNames,
                    onDraftChange = { value ->
                        val updated = ChatMentions.expandDeletion(draft, value, mentionNames)
                        if (updated.text != draft.text) {
                            store.setTyping(tripId, editing == null && updated.text.isNotBlank())
                        }
                        draft = updated
                    },
                    editing = editing,
                    replyingTo = replyingTo,
                    currentUserId = me,
                    focusRequester = inputFocus,
                    onCancel = ::cancelCompose,
                    onSubmit = ::submit,
                    store = store,
                    pickedSticker = pickedSticker,
                    showsStickers = showsStickers,
                    onPlus = {
                        focusManager.clearFocus()
                        showsStickers = false
                        showsPlusMenu = true
                    },
                    onToggleStickers = ::toggleStickers,
                    onPickSticker = { pickedSticker = it },
                    onInputFocused = { showsStickers = false },
                )
            }
        }

        TMToast(toast, { toast = null }, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 60.dp), durationMillis = 4_000, fromTop = true)

        // 전체보기·게시판은 오른쪽에서 밀려 들어온다.
        AnimatedContent(
            targetState = pages.lastOrNull(),
            transitionSpec = { slideInHorizontally { it } togetherWith slideOutHorizontally { it } },
            label = "roomPage",
        ) { page ->
            when (page) {
                null -> Box(Modifier)
                is RoomPage.Full -> RoomFullMessage(page.message, onBack = ::pop)
                is RoomPage.Board -> RoomBoard(
                    store, tripId,
                    startTab = page.tab,
                    reloadKey = boardReload,
                    onBack = ::pop,
                    onOpenMessage = { message ->
                        // 게시판을 닫고 채팅방에서 그 메시지로 이동한다.
                        pages = emptyList()
                        jumpToNotice(message, delayMillis = 400)
                    },
                    onCompose = { postComposer = RoomPostRequest(it) },
                    onReadAll = { push(RoomPage.Full(it)) },
                    onOpenViewer = ::openViewer,
                )
            }
        }
    }

    if (showsPlusMenu) {
        RoomPlusMenu(
            onDismiss = { showsPlusMenu = false },
            onAlbum = pickers::openAlbum,
            onCamera = { showsCameraChoice = true },
            onFile = pickers::openFile,
            onLink = { showsLinkComposer = true },
            onPost = { postComposer = RoomPostRequest(null) },
            onTransfer = { showsTransferComposer = true },
            // 정산은 여행 경비라 1:1 채팅방에서는 뺀다.
            onSettlement = if (summary?.isDirect == true) null else ::shareSettlement,
        )
    }
    if (showsCameraChoice) {
        TMActionSheet(
            null, onDismiss = { showsCameraChoice = false },
            actions = listOf(
                TMMenuItem("사진 찍기", Icons.Rounded.PhotoCamera) { pickers.openCamera() },
                TMMenuItem("동영상 찍기", Icons.Rounded.Videocam) { pickers.openVideoCamera() },
            ),
        )
    }
    if (showsLinkComposer) {
        RoomLinkSheet(onSend = { store.send(it, tripId) }, onDismiss = { showsLinkComposer = false })
    }
    if (showsTransferComposer) {
        TransferRequestSheet(store, tripId, onDismiss = { showsTransferComposer = false })
    }
    postComposer?.let { request ->
        PostComposerScreen(
            store, tripId, editing = request.editing,
            onDone = { boardReload++ },
            onDismiss = { postComposer = null },
        )
    }
    if (showsDrawer) {
        ChatDrawer(
            store, tripId,
            onDismiss = { showsDrawer = false },
            onOpenProfile = { member -> profileOf = com.joonsby.travelmate.core.model.ChatSender(member.id, member.nickname, member.profileImageUrl) },
            onOpenMedia = ::openDrawerMedia,
            onOpenBoard = {
                showsDrawer = false
                if (pages.lastOrNull() !is RoomPage.Board) push(RoomPage.Board())
            },
            // 서랍 안의 게시판. 글쓰기·전체 보기는 채팅방 화면이라 서랍을 닫고 연다 (사진 보기는 창이라 위에 뜬다)
            boardPage = { onBack ->
                RoomBoard(
                    store, tripId,
                    startTab = RoomBoardTab.Notices,
                    reloadKey = boardReload,
                    onBack = onBack,
                    onOpenMessage = { message ->
                        showsDrawer = false
                        jumpToNotice(message, delayMillis = 400)
                    },
                    onCompose = { showsDrawer = false; postComposer = RoomPostRequest(it) },
                    onReadAll = { showsDrawer = false; push(RoomPage.Full(it)) },
                    onOpenViewer = ::openViewer,
                )
            },
            onJumpToMessage = { id ->
                showsDrawer = false
                jumpTo(id, delayMillis = 450) { pinError = "너무 오래된 대화라 공지 메시지로 이동하지 못했어요." }
            },
            onLeft = {
                showsDrawer = false
                onBack()
            },
            onOpenTrip = onOpenTrip?.let { open -> { showsDrawer = false; open(com.joonsby.travelmate.feature.trips.TripOpenTarget.Trip) } },
            showsHideCard = showsListActions,
            background = background,
            onBackgroundChange = {
                roomBackground = it
                ChatBackground.save(context, tripId, it)
            },
        )
    }
    profileOf?.let { sender ->
        val member = room.members.firstOrNull { it.id == sender.id }
        com.joonsby.travelmate.feature.trips.friends.ProfileCardSheet(
            user = sender, statusMessage = member?.statusMessage, isMe = sender.id == me,
            onDismiss = { profileOf = null },
            onReport = { reporting = it },
            onBlock = { blocking = it },
            isOwner = member?.isOwner == true,
        )
    }
    reporting?.let { target -> com.joonsby.travelmate.feature.trips.profile.ReportSheet(target, onDismiss = { reporting = null }, onBlocked = { profileOf = null }) }
    blocking?.let { user -> com.joonsby.travelmate.feature.trips.profile.BlockConfirmDialog(user, onDismiss = { blocking = null }, onBlocked = { profileOf = null }) }
    viewer?.let { request ->
        ChatMediaViewer(store, tripId, request.messages, request.startIndex, onDismiss = { viewer = null })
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
