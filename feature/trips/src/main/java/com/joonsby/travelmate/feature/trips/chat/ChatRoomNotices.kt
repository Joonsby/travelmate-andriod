package com.joonsby.travelmate.feature.trips.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.saveable.rememberSaveable
import com.joonsby.travelmate.core.designsystem.TMSegment
import com.joonsby.travelmate.core.designsystem.TMSegmentedControl
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMChip
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMLoading
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.model.ChatLongText
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.core.model.ChatNotice
import com.joonsby.travelmate.feature.trips.shareText
import com.joonsby.travelmate.feature.trips.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 긴 메시지 전체보기 (iOS FullMessageView): 전체 글과 오른쪽 위 공유 버튼 */
@Composable
internal fun RoomFullMessage(message: ChatMessage, onBack: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(TMTheme.colors.surface)) {
        TMTopBar("${message.sender?.nickname ?: "알 수 없음"}님의 메시지", onBack = onBack) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).clickable(role = Role.Button, onClickLabel = "공유") { context.shareText(message.body) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Share, "공유", tint = TMTheme.colors.brand) }
        }
        SelectionContainer(Modifier.weight(1f)) {
            Text(
                message.body,
                style = TMTheme.type.body,
                color = TMTheme.colors.textPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = TMSpacing.screen, vertical = TMSpacing.md),
            )
        }
    }
}

/** 메시지 글자를 골라 복사하는 시트 (iOS SelectableTextSheet) */
@Composable
internal fun RoomSelectableTextSheet(message: ChatMessage, onCopy: () -> Unit, onDismiss: () -> Unit) {
    var copied by remember { mutableStateOf(false) }
    TMSheet(onDismiss) {
        TMSheetHeader("텍스트 선택", trailing = "닫기" to onDismiss)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(TMSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            Text("글자를 길게 눌러 원하는 부분만 골라 복사할 수 있어요.", style = TMTheme.type.caption, color = TMTheme.colors.textTertiary)
            SelectionContainer {
                Text(
                    message.body,
                    style = TMTheme.type.body,
                    color = TMTheme.colors.textPrimary,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.md)).background(TMTheme.colors.surface).padding(TMSpacing.md),
                )
            }
        }
        TMButton(
            if (copied) "복사했어요" else "전체 복사",
            onClick = { onCopy(); copied = true },
            icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
            modifier = Modifier.padding(TMSpacing.screen),
        )
    }
}

/** "10월 20일 오후 3:10 ~ 10월 21일 오전 9:00" (지금 공지는 "~ 지금") */
private fun roomNoticePeriod(notice: ChatNotice): String {
    val start = RoomTimeFormat.monthDayTime(notice.pinnedAt).orEmpty()
    return "$start ~ ${RoomTimeFormat.monthDayTime(notice.unpinnedAt) ?: "지금"}"
}

/** 게시판의 칸 */
internal enum class RoomBoardTab { Notices, Posts }

/**
 * 게시판 (iOS ChatNoticeHistory): 위쪽 '공지 | 게시글' 칸과 오른쪽 위 글쓰기.
 * 수정·글쓰기는 게시글 쓰기 화면(onCompose)에서 하고, 다 쓰면 reloadKey 를 바꿔 다시 불러온다.
 */
@Composable
internal fun RoomBoard(
    store: ChatStore,
    tripId: String,
    startTab: RoomBoardTab,
    reloadKey: Any?,
    onBack: () -> Unit,
    onOpenMessage: (ChatMessage) -> Unit,
    onCompose: (editing: ChatMessage?) -> Unit,
    onReadAll: (ChatMessage) -> Unit,
    onOpenViewer: (ChatMessage, Int) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(startTab) }
    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMTopBar("게시판", onBack = onBack) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).clickable(role = Role.Button, onClickLabel = "글쓰기") { onCompose(null) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.EditNote, "글쓰기", tint = TMTheme.colors.brand) }
        }
        TMSegmentedControl(
            listOf(TMSegment("공지"), TMSegment("게시글")),
            selected = tab.ordinal,
            onSelect = { tab = RoomBoardTab.entries[it] },
            modifier = Modifier.padding(start = TMSpacing.md, end = TMSpacing.md, top = TMSpacing.xs),
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                RoomBoardTab.Notices -> RoomNoticeHistory(
                    store, tripId, reloadKey,
                    onOpenMessage = onOpenMessage, onEdit = { onCompose(it) }, onReadAll = onReadAll, onOpenViewer = onOpenViewer,
                )
                RoomBoardTab.Posts -> ChatBoardPosts(
                    store, tripId,
                    onOpenMessage = onOpenMessage, onEdit = { onCompose(it) }, onReadAll = onReadAll, reloadKey = reloadKey,
                )
            }
        }
    }
}

/**
 * 게시판의 공지 모아 보기 (iOS ChatNoticeHistory 의 '공지' 칸).
 * 같은 메시지를 여러 번 걸었으면 가장 최근 것 하나만 보인다.
 */
@Composable
private fun RoomNoticeHistory(
    store: ChatStore,
    tripId: String,
    reloadKey: Any?,
    onOpenMessage: (ChatMessage) -> Unit,
    onEdit: (ChatMessage) -> Unit,
    onReadAll: (ChatMessage) -> Unit,
    onOpenViewer: (ChatMessage, Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var notices by remember { mutableStateOf<List<ChatNotice>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<ChatMessage?>(null) }
    var working by remember { mutableStateOf(false) }
    val pinnedId = store.room(tripId).pinned?.id

    suspend fun load() {
        try {
            val seen = HashSet<String>()
            notices = store.notices(tripId).filter { notice -> notice.message?.id?.let(seen::add) ?: true }
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = userFacingMessage(e, "게시판을 불러오지 못했어요.")
        }
    }

    fun act(block: suspend () -> String?) {
        scope.launch {
            working = true
            try {
                block()?.let { error = it } ?: load()
            } finally {
                working = false
            }
        }
    }

    LaunchedEffect(tripId, reloadKey) { load() }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val list = notices
            LazyColumn(
                contentPadding = PaddingValues(TMSpacing.md),
                verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            ) {
                error?.let { message -> item { TMBanner(TMBannerStyle.Error, message) } }
                items(list.orEmpty(), key = { it.id }) { notice ->
                    NoticeCard(
                        notice, isCurrent = notice.message?.id != null && notice.message?.id == pinnedId,
                        isMine = notice.message?.sender?.id == store.currentUserId, working = working, store = store,
                        onOpenMessage = onOpenMessage, onEdit = onEdit, onReadAll = onReadAll, onOpenViewer = onOpenViewer,
                        onPin = { message -> act { store.setPinned(message, tripId) } },
                        onDelete = { deleting = it },
                    )
                }
            }
            when {
                list == null && error == null -> TMLoading(modifier = Modifier.align(Alignment.Center))
                list?.isEmpty() == true -> TMEmptyState(
                    Icons.Rounded.Campaign, "공지가 없어요",
                    "글쓰기에서 '공지'를 체크하거나, 메시지를 길게 눌러 공지로 등록할 수 있어요.",
                    Modifier.align(Alignment.Center),
                )
            }
        }
    }

    deleting?.let { message ->
        TMAlert(
            title = "삭제할까요?",
            message = if (message.id == pinnedId) "지금 공지도 함께 내려가고, 채팅방에서도 ‘삭제된 메시지입니다.’로 바뀌어요."
            else "채팅방에서도 ‘삭제된 메시지입니다.’로 바뀌어요.",
            confirmText = "삭제",
            destructive = true,
            onConfirm = { act { store.delete(message) } },
            onDismiss = { deleting = null },
        )
    }
}

/** 카드 한 개: 쓴 사람·시각 / 내용 / 등록한 사람·기간 · 메시지로 이동 · 메뉴 */
@Composable
private fun NoticeCard(
    notice: ChatNotice,
    isCurrent: Boolean,
    isMine: Boolean,
    working: Boolean,
    store: ChatStore,
    onOpenMessage: (ChatMessage) -> Unit,
    onEdit: (ChatMessage) -> Unit,
    onReadAll: (ChatMessage) -> Unit,
    onOpenViewer: (ChatMessage, Int) -> Unit,
    onPin: (ChatMessage?) -> Unit,
    onDelete: (ChatMessage) -> Unit,
) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val message = notice.message
    val isDeleted = message?.isDeleted ?: true
    var menu by remember { mutableStateOf(false) }
    Column(
        Modifier
            .tmCard(padding = TMSpacing.md)
            .then(if (isCurrent) Modifier.border(1.dp, colors.brand.copy(alpha = 0.35f), RoundedCornerShape(TMRadius.lg)) else Modifier),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            Text(message?.sender?.nickname ?: "알 수 없음", style = type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
            if (message != null) {
                Text(
                    RoomTimeFormat.listTime(message.createdAt) + if (message.isEdited) " · 수정됨" else "",
                    style = type.caption, color = colors.textTertiary,
                )
            }
            Spacer(Modifier.weight(1f))
            if (isCurrent) TMChip("지금 공지", icon = Icons.Rounded.Campaign, tint = colors.brand)
        }
        if (message != null && !isDeleted && message.kind in listOf("photo", "video", "file", "album")) {
            // 메시지 종류에 맞게 채팅방과 같은 모양으로
            AttachmentBubble(ChatStore.DisplayMessage(message), store, isMine = false, onOpenViewer = onOpenViewer)
        } else if (message != null && !isDeleted && message.isCard) {
            ChatShareCardView(message, store, onOpen = null, modifier = Modifier.widthIn(max = 280.dp))
        } else if (message != null && !isDeleted && message.isTransferRequest) {
            TransferRequestCard(message, store, isMine = false)
        } else if (message != null && !isDeleted && message.isSticker) {
            StickerImage(message.payload?.stickerId.orEmpty(), store, size = 96.dp, glyph = message.body)
        } else if (message != null && !isDeleted) {
            // 목록에서는 8줄까지만 보여 주고 '전체보기'로 전체를 연다.
            Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                val text = if (message.isCard) message.payload?.title ?: message.body else message.body
                Text(text, style = type.body, color = colors.textPrimary, maxLines = 8, overflow = TextOverflow.Ellipsis)
                val isLong = text.split('\n').size > 8 || text.length > 200 || ChatLongText.preview(text) != null
                if (isLong) {
                    Text(
                        "전체보기", style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.brand,
                        modifier = Modifier.clickable(role = Role.Button) { onReadAll(message) },
                    )
                }
            }
        } else {
            Text("삭제된 메시지입니다.", style = type.subheadline.copy(fontStyle = FontStyle.Italic), color = colors.textTertiary)
        }
        HorizontalDivider(color = colors.border)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("${notice.pinnedBy?.nickname ?: "누군가"}님이 공지로 등록", style = type.caption, color = colors.textTertiary)
                Text(roomNoticePeriod(notice), style = type.caption, color = colors.textTertiary)
            }
            if (message != null && !isDeleted) {
                TMTextButton("메시지로 이동", { onOpenMessage(message) }, bold = true)
                Box {
                    Icon(
                        Icons.Rounded.MoreHoriz, "게시글 메뉴", tint = colors.textSecondary,
                        modifier = Modifier.size(32.dp, 28.dp).clickable(enabled = !working, role = Role.Button) { menu = true },
                    )
                    TMDropdownMenu(menu, { menu = false }, buildList {
                        if (isMine && message.isEditableText) add(TMMenuItem("수정", Icons.Rounded.Edit) { onEdit(message) })
                        if (isCurrent) add(TMMenuItem("공지 내리기", Icons.Rounded.Campaign) { onPin(null) })
                        else add(TMMenuItem("다시 공지로", Icons.Rounded.Campaign) { onPin(message) })
                        if (isMine) add(TMMenuItem("삭제", Icons.Rounded.Delete, destructive = true) { onDelete(message) })
                    })
                }
            }
        }
    }
}
