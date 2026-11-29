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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMChip
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMLoading
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.model.ChatLongText
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.feature.trips.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 게시글 쓰기·고치기 시트 (iOS PostComposer). 왼쪽 위 '공지'를 체크하면 올리면서 바로 공지로 건다.
 * 쓰던 내용이 있으면 끌어내려 닫히지 않고, 왼쪽 위 x 로 닫을 때 지울지 묻는다.
 * onDone: 올리거나 고친 뒤 (게시판을 새로 불러온다). onDismiss: 시트를 닫는다 (onDone 뒤에도 불린다).
 */
@Composable
fun PostComposerScreen(store: ChatStore, tripId: String, editing: ChatMessage?, onDone: () -> Unit, onDismiss: () -> Unit) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val scope = rememberCoroutineScope()
    val wasNotice = remember(editing?.id) { editing?.let { store.room(tripId).pinned?.id == it.id } ?: false }
    var text by remember(editing?.id) { mutableStateOf(editing?.body.orEmpty()) }
    var asNotice by remember(editing?.id) { mutableStateOf(wasNotice) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmsDiscard by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    val trimmed = text.trim()
    val length = ChatLongText.length(text)
    val hasChanges = editing?.let { trimmed != it.body || asNotice != wasNotice } ?: trimmed.isNotEmpty()
    val canSave = !saving && trimmed.isNotEmpty() && length <= ChatLongText.MAX_CHARACTERS && hasChanges

    fun close() {
        if (hasChanges && !saving) confirmsDiscard = true else onDismiss()
    }
    fun save() {
        saving = true
        error = null
        scope.launch {
            val failure = if (editing != null) store.updatePost(editing, text, asNotice) else store.sendPost(text, asNotice, tripId)
            saving = false
            if (failure != null) {
                error = failure
            } else {
                onDone()
                onDismiss()
            }
        }
    }

    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Full, dismissible = !saving && !hasChanges) {
        // 위쪽: 닫기 · 공지 체크 / 제목 / 올리기
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = TMSpacing.xs)) {
            Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Close, "닫기", tint = colors.textSecondary,
                    modifier = Modifier.size(40.dp).clip(CircleShape).clickable(enabled = !saving, role = Role.Button, onClick = ::close).padding(8.dp),
                )
                Row(
                    Modifier
                        .clip(RoundedCornerShape(TMRadius.sm))
                        .clickable(role = Role.Checkbox) { asNotice = !asNotice }
                        .semantics(mergeDescendants = true) {
                            contentDescription = "공지로 등록"
                            stateDescription = if (asNotice) "선택됨" else "선택 안 됨"
                        }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        if (asNotice) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, null,
                        tint = if (asNotice) colors.brand else colors.textSecondary, modifier = Modifier.size(20.dp),
                    )
                    Text("공지", style = type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                }
            }
            Text(if (editing == null) "게시글 쓰기" else "게시글 수정", style = type.headline, color = colors.textPrimary, modifier = Modifier.align(Alignment.Center))
            Box(Modifier.align(Alignment.CenterEnd)) {
                if (saving) {
                    CircularProgressIndicator(Modifier.padding(horizontal = TMSpacing.sm).size(20.dp), color = colors.brand, strokeWidth = 2.dp)
                } else {
                    TMTextButton(if (editing == null) "올리기" else "저장", ::save, enabled = canSave, bold = true)
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).navigationBarsPadding().padding(TMSpacing.md),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            val shape = RoundedCornerShape(TMRadius.md)
            Box(
                Modifier.fillMaxWidth().weight(1f).clip(shape).background(colors.surface)
                    .border(1.dp, colors.border.copy(alpha = 0.7f), shape).padding(TMSpacing.sm),
            ) {
                if (text.isEmpty()) {
                    Text("멤버들과 나눌 내용을 적어 주세요.\n예: 숙소 정보, 집합 장소, 준비물", style = type.body, color = colors.textTertiary)
                }
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxSize().focusRequester(focus),
                    textStyle = type.body.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.brand),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val message = error
                if (message != null) {
                    Text(message, style = type.caption, color = colors.danger, modifier = Modifier.weight(1f))
                } else {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (asNotice) {
                            Icon(Icons.Rounded.Campaign, null, tint = colors.brand, modifier = Modifier.size(14.dp))
                            Text(if (editing == null) "올리면 바로 공지로 걸려요." else "저장하면 공지로 걸려요.", style = type.caption, color = colors.brand)
                        }
                    }
                }
                Text(
                    "$length/${ChatLongText.MAX_CHARACTERS}", style = type.caption,
                    color = if (length > ChatLongText.MAX_CHARACTERS) colors.danger else colors.textTertiary,
                )
            }
        }
    }

    if (confirmsDiscard) {
        TMAlert(
            title = if (editing == null) "쓰던 게시글을 지울까요?" else "고친 내용을 버릴까요?",
            message = "지금까지 쓴 내용은 남지 않아요.",
            confirmText = if (editing == null) "지우기" else "버리기",
            onConfirm = onDismiss,
            onDismiss = { confirmsDiscard = false },
            destructive = true,
            dismissText = "계속 쓰기",
        )
    }
}

/**
 * 게시판의 '게시글' 칸 (iOS ChatNoticeHistory 의 posts 탭): 멤버들이 쓴 게시글 목록.
 * 카드마다 쓴 사람·시각, 내용(8줄 + 전체보기), 메시지로 이동, 메뉴(수정·공지로 등록/내리기·삭제).
 * reloadKey 를 바꾸면 다시 불러온다 (글쓰기·수정 뒤). 탭·위쪽 막대·글쓰기 버튼은 감싸는 화면이 그린다.
 */
@Composable
fun ChatBoardPosts(
    store: ChatStore,
    tripId: String,
    onOpenMessage: (ChatMessage) -> Unit,
    onEdit: (ChatMessage) -> Unit,
    onReadAll: (ChatMessage) -> Unit,
    modifier: Modifier = Modifier,
    reloadKey: Any? = null,
) {
    val scope = rememberCoroutineScope()
    var posts by remember { mutableStateOf<List<ChatMessage>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<ChatMessage?>(null) }
    var working by remember { mutableStateOf(false) }
    val pinnedId = store.room(tripId).pinned?.id

    suspend fun load() {
        try {
            posts = store.media("post", tripId)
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

    Box(modifier.fillMaxSize()) {
        val list = posts
        LazyColumn(
            contentPadding = PaddingValues(TMSpacing.md),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        ) {
            error?.let { message -> item { TMBanner(TMBannerStyle.Error, message) } }
            items(list.orEmpty(), key = { it.id }) { message ->
                PostBoardCard(
                    message, store, isCurrent = message.id == pinnedId, isMine = message.sender?.id == store.currentUserId, working = working,
                    onOpenMessage = onOpenMessage, onEdit = onEdit, onReadAll = onReadAll,
                    onPin = { target -> act { store.setPinned(target, tripId) } },
                    onDelete = { deleting = it },
                )
            }
        }
        when {
            list == null && error == null -> TMLoading(modifier = Modifier.align(Alignment.Center))
            list?.isEmpty() == true -> TMEmptyState(
                Icons.Rounded.Description, "게시글이 없어요",
                "오른쪽 위 글쓰기로 숙소 정보·집합 장소처럼 오래 볼 내용을 남겨 보세요.",
                Modifier.align(Alignment.Center),
            )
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

@Composable
private fun PostBoardCard(
    message: ChatMessage,
    store: ChatStore,
    isCurrent: Boolean,
    isMine: Boolean,
    working: Boolean,
    onOpenMessage: (ChatMessage) -> Unit,
    onEdit: (ChatMessage) -> Unit,
    onReadAll: (ChatMessage) -> Unit,
    onPin: (ChatMessage?) -> Unit,
    onDelete: (ChatMessage) -> Unit,
) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    var menu by remember { mutableStateOf(false) }
    Column(
        Modifier
            .tmCard(padding = TMSpacing.md)
            .then(if (isCurrent) Modifier.border(1.dp, colors.brand.copy(alpha = 0.35f), RoundedCornerShape(TMRadius.lg)) else Modifier),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            Text(message.sender?.nickname ?: "알 수 없음", style = type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
            Text(RoomTimeFormat.listTime(message.createdAt) + if (message.isEdited) " · 수정됨" else "", style = type.caption, color = colors.textTertiary)
            Spacer(Modifier.weight(1f))
            if (isCurrent) TMChip("지금 공지", icon = Icons.Rounded.Campaign, tint = colors.brand)
        }
        when {
            message.isDeleted -> Text("삭제된 메시지입니다.", style = type.subheadline.copy(fontStyle = FontStyle.Italic), color = colors.textTertiary)
            message.isCard -> ChatShareCardView(message, store, onOpen = null)
            message.isTransferRequest -> TransferRequestCard(message, store, isMine = false)
            message.isSticker -> StickerImage(message.payload?.stickerId.orEmpty(), store, size = 96.dp, glyph = message.body)
            else -> Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Text(message.body, style = type.body, color = colors.textPrimary, maxLines = 8, overflow = TextOverflow.Ellipsis)
                val body = message.body
                val isLong = body.split('\n').size > 8 || body.length > 200 || ChatLongText.preview(body) != null
                if (isLong) {
                    Text(
                        "전체보기", style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.brand,
                        modifier = Modifier.clickable(role = Role.Button) { onReadAll(message) },
                    )
                }
            }
        }
        HorizontalDivider(color = colors.border)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            Spacer(Modifier.weight(1f))
            if (!message.isDeleted) {
                TMTextButton("메시지로 이동", { onOpenMessage(message) }, bold = true)
                Box {
                    Icon(
                        Icons.Rounded.MoreHoriz, "게시글 메뉴", tint = colors.textSecondary,
                        modifier = Modifier.size(32.dp, 28.dp).clickable(enabled = !working, role = Role.Button) { menu = true },
                    )
                    TMDropdownMenu(menu, { menu = false }, buildList {
                        if (isMine && message.isEditableText) add(TMMenuItem("수정", Icons.Rounded.Edit) { onEdit(message) })
                        if (isCurrent) add(TMMenuItem("공지 내리기", Icons.Rounded.Campaign) { onPin(null) })
                        else add(TMMenuItem("공지로 등록", Icons.Rounded.Campaign) { onPin(message) })
                        if (isMine) add(TMMenuItem("삭제", Icons.Rounded.Delete, destructive = true) { onDelete(message) })
                    })
                }
            }
        }
    }
}
