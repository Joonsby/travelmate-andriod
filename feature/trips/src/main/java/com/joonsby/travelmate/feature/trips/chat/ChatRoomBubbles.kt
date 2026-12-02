package com.joonsby.travelmate.feature.trips.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.Report
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.ChatLongText
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.core.model.TripDates
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 채팅방의 시간 표기 (iOS ChatTimeFormat) */
internal object RoomTimeFormat {
    private val time = DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN)
    private val day = DateTimeFormatter.ofPattern("y년 M월 d일 EEEE", Locale.KOREAN)
    private val monthDay = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN)
    private val monthDayTime = DateTimeFormatter.ofPattern("M월 d일 a h:mm", Locale.KOREAN)

    private fun zoned(text: String?) = TripDates.parseInstant(text)?.atZone(ZoneId.systemDefault())

    /** 말풍선 옆: "오후 3:20" */
    fun messageTime(createdAt: String): String = zoned(createdAt)?.format(time).orEmpty()

    /** 날짜 구분선: "2026년 10월 23일 금요일" */
    fun dayHeader(date: LocalDate): String = date.format(day)

    /** 오늘이면 "오후 3:20", 어제면 "어제", 그 전이면 "10월 21일" */
    fun listTime(createdAt: String): String {
        val date = zoned(createdAt) ?: return ""
        val today = LocalDate.now()
        return when (date.toLocalDate()) {
            today -> date.format(time)
            today.minusDays(1) -> "어제"
            else -> date.format(monthDay)
        }
    }

    /** "10월 20일 오후 3:10" */
    fun monthDayTime(text: String?): String? = zoned(text)?.format(monthDayTime)
}

/** 같은 사람이 5분 안에 이어 보낸 메시지는 한 묶음으로 본다. */
internal fun roomSameGroup(a: ChatMessage?, b: ChatMessage?): Boolean {
    if (a == null || b == null || a.isSystem || b.isSystem) return false
    val sa = a.sender?.id ?: return false
    if (sa != b.sender?.id) return false
    val ta: Instant = a.createdInstant ?: return false
    val tb: Instant = b.createdInstant ?: return false
    return abs(tb.epochSecond - ta.epochSecond) < 300 && a.localDate() == b.localDate()
}

/** 날짜가 바뀌는 곳에 넣는 구분선 */
@Composable
internal fun RoomDayDivider(date: LocalDate) {
    Box(Modifier.fillMaxWidth().padding(vertical = TMSpacing.sm), contentAlignment = Alignment.Center) {
        Text(
            RoomTimeFormat.dayHeader(date),
            style = TMTheme.type.caption,
            color = TMTheme.colors.textSecondary,
            modifier = Modifier.clip(CircleShape).background(TMTheme.colors.surfaceMuted).padding(horizontal = TMSpacing.sm, vertical = 5.dp),
        )
    }
}

/** 가운데에 보이는 안내 메시지 ("민지님이 들어왔어요", "공지를 등록했어요") */
@Composable
internal fun RoomSystemMessage(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = TMSpacing.xs), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = TMTheme.type.caption,
            color = TMTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(TMTheme.colors.surfaceMuted.copy(alpha = 0.7f))
                .padding(horizontal = TMSpacing.sm, vertical = 5.dp),
        )
    }
}

/** 말풍선 한 줄이 부르는 동작 */
internal class RoomMessageActions(
    val onRetry: () -> Unit,
    val onDiscard: () -> Unit,
    val onOpenCard: () -> Unit,
    val onPin: () -> Unit,
    val onReply: () -> Unit,
    val onEdit: () -> Unit,
    val onDelete: () -> Unit,
    val onCopy: () -> Unit,
    val onSelectText: () -> Unit,
    val onShowAll: () -> Unit,
    val onOpenReply: () -> Unit,
    /** 사진·동영상을 누르면 크게 보기 (메시지, 묶음 안 순서) */
    val onOpenViewer: (ChatMessage, Int) -> Unit,
    /** 다른 사람 메시지 신고 */
    val onReport: () -> Unit = {},
    /** 프로필 사진을 누르면 대화상대 프로필 */
    val onOpenProfile: () -> Unit = {},
)

/** 답장 미리보기 등에 쓸 짧은 글. 내용이 비어 있으면 종류 이름 ("사진", "이모티콘" …) */
internal fun roomPreviewText(kind: String?, body: String, title: String? = null): String {
    if (kind in listOf("itinerary", "expense", "settlement") && !title.isNullOrBlank()) return title
    if (body.isNotBlank()) return body
    return when (kind) {
        "photo" -> "사진"
        "video" -> "동영상"
        "file" -> "파일"
        "album" -> "사진 묶음"
        "sticker" -> "이모티콘"
        "transfer" -> "송금 요청"
        "itinerary" -> "일정"
        "expense" -> "경비"
        "settlement" -> "정산"
        "post" -> "게시글"
        else -> body
    }
}

internal fun roomPreviewText(message: ChatMessage): String = roomPreviewText(message.kind, message.body, message.payload?.title)

/**
 * 길게 누르기. 안쪽에 누르기를 받는 버튼(사진·파일 등)이 있어도 먼저 알아채도록 Initial 단계에서 본다.
 * 길게 눌렀으면 손을 뗄 때까지의 이벤트를 써 버려 안쪽 버튼이 눌리지 않게 한다.
 */
internal fun Modifier.roomLongPress(enabled: Boolean, onLongPress: () -> Unit): Modifier =
    if (!enabled) this else pointerInput(Unit) {
        val current = onLongPress
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                    if (!change.pressed || change.isConsumed) return@withTimeoutOrNull true
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull true
                }
                @Suppress("UNREACHABLE_CODE")
                true
            }
            if (ended == null) {
                current()
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }
    }

private val ReplyThreshold = 56.dp

/**
 * 말풍선 한 개 (iOS MessageRow). 내 메시지는 오른쪽 파란 말풍선, 멤버의 메시지는 왼쪽에 이름·프로필과 함께.
 * 묶음의 첫 메시지에만 프로필·이름, 마지막에만 시간을 붙인다. 왼쪽으로 밀면 답장한다.
 */
@Composable
internal fun RoomMessageRow(
    item: ChatStore.DisplayMessage,
    isMine: Boolean,
    unreadCount: Int,
    startsGroup: Boolean,
    endsGroup: Boolean,
    isHighlighted: Boolean,
    isNotice: Boolean,
    actions: RoomMessageActions,
    store: ChatStore,
    searchKeyword: String? = null,
) {
    val message = item.message
    val colors = TMTheme.colors
    val canReply = item.status == ChatStore.DisplayMessage.Status.Sent && !message.isDeleted
    val density = LocalDensity.current
    val threshold = with(density) { ReplyThreshold.toPx() }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val currentActions by rememberUpdatedState(actions)
    val drag = remember { Animatable(0f) }
    var reached by remember { mutableStateOf(false) }
    val highlight by animateFloatAsState(if (isHighlighted) 0.18f else 0f, label = "highlight")

    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = if (startsGroup) TMSpacing.sm else 3.dp)
            .then(
                if (!canReply) Modifier else Modifier.pointerInput(message.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (reached) currentActions.onReply()
                            reached = false
                            scope.launch { drag.animateTo(0f) }
                        },
                        onDragCancel = {
                            reached = false
                            scope.launch { drag.animateTo(0f) }
                        },
                    ) { change, amount ->
                        // 왼쪽으로 밀 때만 따라온다. 일정 거리 뒤로는 멈춘다.
                        val next = (drag.value + amount).coerceIn(-threshold * 1.4f, 0f)
                        if (next != drag.value) change.consume()
                        scope.launch { drag.snapTo(next) }
                        val nowReached = -next >= threshold
                        if (nowReached && !reached) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        reached = nowReached
                    }
                },
            ),
    ) {
        if (drag.value < 0f) {
            Icon(
                Icons.AutoMirrored.Rounded.Reply,
                contentDescription = null,
                tint = if (reached) colors.brand else colors.textTertiary,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = TMSpacing.xxs)
                    .size(26.dp)
                    .scale(if (reached) 1.1f else 0.85f)
                    .alpha(min(1f, -drag.value / threshold)),
            )
        }
        Box(
            Modifier
                .offset { IntOffset(drag.value.roundToInt(), 0) }
                .fillMaxWidth()
                .background(colors.highlight.copy(alpha = highlight), RoundedCornerShape(14.dp)),
        ) {
            if (isMine) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs, Alignment.End),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    RoomMeta(item, isMine, unreadCount, endsGroup, actions)
                    Box(Modifier.weight(1f, fill = false)) { RoomBubble(item, isMine, isNotice, actions, store, searchKeyword) }
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(end = 24.dp), horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                    if (startsGroup) {
                        TMAvatar(
                            message.sender?.nickname ?: "?", size = 36.dp, imageUrl = message.sender?.profileImageUrl,
                            modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape).clickable(enabled = message.sender != null, onClickLabel = "프로필 보기", onClick = actions.onOpenProfile),
                        )
                    } else {
                        Spacer(Modifier.width(36.dp))
                    }
                    Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (startsGroup) {
                            Text(message.sender?.nickname ?: "알 수 없음", style = TMTheme.type.caption, color = colors.textSecondary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs), verticalAlignment = Alignment.Bottom) {
                            Box(Modifier.weight(1f, fill = false)) { RoomBubble(item, isMine, isNotice, actions, store, searchKeyword) }
                            RoomMeta(item, isMine, unreadCount, endsGroup, actions)
                        }
                    }
                }
            }
        }
    }
}

/** 말풍선 옆 시간·보내는 중·실패 표시 */
@Composable
private fun RoomMeta(item: ChatStore.DisplayMessage, isMine: Boolean, unreadCount: Int, endsGroup: Boolean, actions: RoomMessageActions) {
    val colors = TMTheme.colors
    when (item.status) {
        // 사진·동영상은 말풍선 위에 올라가는 비율을 보여 주므로 옆 표시는 생략한다.
        ChatStore.DisplayMessage.Status.Sending -> if (item.message.kind !in listOf("photo", "video", "album"))
            CircularProgressIndicator(Modifier.padding(bottom = 4.dp).size(12.dp), color = colors.textTertiary, strokeWidth = 1.5.dp)
        ChatStore.DisplayMessage.Status.Failed -> {
            var menu by remember { mutableStateOf(false) }
            Box {
                Icon(
                    Icons.Rounded.Error,
                    contentDescription = "보내지 못함. 다시 보내기 또는 삭제",
                    tint = colors.danger,
                    modifier = Modifier.size(24.dp).clip(CircleShape).combinedClickable(onClick = { menu = true }),
                )
                TMDropdownMenu(
                    menu, { menu = false },
                    listOf(
                        TMMenuItem("다시 보내기", Icons.Rounded.Refresh, onClick = actions.onRetry),
                        TMMenuItem("삭제", Icons.Rounded.Delete, destructive = true, onClick = actions.onDiscard),
                    ),
                )
            }
        }
        ChatStore.DisplayMessage.Status.Sent -> if (endsGroup || unreadCount > 0) {
            Column(horizontalAlignment = if (isMine) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                if (unreadCount > 0) {
                    Text("$unreadCount", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.highlight, style = TMTheme.type.caption)
                }
                if (endsGroup) {
                    Text(RoomTimeFormat.messageTime(item.message.createdAt), style = TMTheme.type.caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal), color = colors.textTertiary)
                }
            }
        }
    }
}

/** 말풍선 본체 + 길게 누르기 메뉴 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoomBubble(item: ChatStore.DisplayMessage, isMine: Boolean, isNotice: Boolean, actions: RoomMessageActions, store: ChatStore, searchKeyword: String?) {
    val message = item.message
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val sent = item.status == ChatStore.DisplayMessage.Status.Sent
    val isSending = item.status == ChatStore.DisplayMessage.Status.Sending
    val hasMenu = sent && !message.isDeleted
    val isAttachment = !message.isDeleted && message.kind in listOf("photo", "video", "file", "album")
    Box {
        Box(
            Modifier
                .roomLongPress(hasMenu) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menu = true
                }
                .then(
                    if (message.isPost) {
                        Modifier.combinedClickable(interactionSource = null, indication = null, onClick = actions.onShowAll)
                    } else {
                        Modifier
                    },
                )
                .semantics { if (hasMenu) onLongClick("메뉴") { menu = true; true } },
        ) {
            when {
                message.isSticker -> StickerBubble(message, store, isSending = isSending)
                // 정산 카드는 보는 사람마다 다르게 보이고, 안에 송금 버튼이 있어 카드 전체를 버튼으로 감싸지 않는다.
                message.isCard && message.kind == "settlement" ->
                    SettlementChatCardView(message, store, store.currentUserId, onOpen = actions.onOpenCard)
                message.isCard -> ChatShareCardView(message, store, onOpen = actions.onOpenCard)
                isAttachment -> AttachmentBubble(item, store, isMine, onOpenViewer = actions.onOpenViewer)
                message.isPost -> RoomPostCard(message, isNotice)
                message.isTransferRequest -> TransferRequestCard(message, store, isMine)
                else -> androidx.compose.foundation.layout.Column(
                    horizontalAlignment = if (isMine) androidx.compose.ui.Alignment.End else androidx.compose.ui.Alignment.Start,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                ) {
                    RoomTextBubble(item, isMine, actions, store.room(item.message.tripId).members.map { it.nickname }, searchKeyword)
                    // 글에 링크가 있으면 미리보기 카드를 붙인다.
                    if (!message.isDeleted) chatDrawerFirstLink(message.body)?.let { LinkPreviewCard(it) }
                }
            }
        }
        if (hasMenu) {
            // 사진·사진 묶음은 '크게 보기'가 맨 위 (묶음이면 첫 사진)
            val photoIndex = when (message.kind) {
                "photo" -> 0
                "album" -> message.payload?.items.orEmpty().indexOfFirst { (it.kind ?: "photo") == "photo" }.takeIf { it >= 0 }
                else -> null
            }
            val items = buildList {
                if (photoIndex != null) add(TMMenuItem("크게 보기", Icons.Rounded.OpenInFull, onClick = { actions.onOpenViewer(message, photoIndex) }))
                add(TMMenuItem("답장", Icons.AutoMirrored.Rounded.Reply, onClick = actions.onReply))
                if (!message.isRichContent) {
                    add(TMMenuItem("복사", Icons.Rounded.ContentCopy, onClick = actions.onCopy))
                    add(TMMenuItem("텍스트 선택", Icons.Rounded.SelectAll, onClick = actions.onSelectText))
                }
                add(TMMenuItem(if (isNotice) "공지 내리기" else "공지로 등록", Icons.Rounded.Campaign, onClick = actions.onPin))
                if (isMine) {
                    if (message.isEditableText) add(TMMenuItem("수정", Icons.Rounded.Edit, onClick = actions.onEdit))
                    add(TMMenuItem("삭제", Icons.Rounded.Delete, destructive = true, onClick = actions.onDelete))
                } else if (!message.isSystem && message.sender != null) {
                    add(TMMenuItem("신고", Icons.Rounded.Report, destructive = true, onClick = actions.onReport))
                }
            }
            TMDropdownMenu(menu, { menu = false }, items)
        }
    }
}

/** 답글 말풍선 위쪽의 원래 메시지 미리보기. 누르면 원래 메시지로 이동한다. */
@Composable
private fun RoomReplyQuote(message: ChatMessage, isMine: Boolean, onOpen: () -> Unit) {
    val reply = message.replyTo ?: return
    val colors = TMTheme.colors
    val tint = if (isMine) colors.onBrand.copy(alpha = 0.85f) else colors.textSecondary
    Row(
        Modifier
            .padding(bottom = 4.dp)
            .height(IntrinsicSize.Min)
            .combinedClickable(interactionSource = null, indication = null, onClickLabel = "원래 메시지로 이동", onClick = onOpen),
    ) {
        Box(Modifier.width(2.dp).fillMaxHeight().background(if (isMine) colors.onBrand.copy(alpha = 0.6f) else colors.brand.copy(alpha = 0.6f)))
        Column(Modifier.padding(start = TMSpacing.xs), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("${reply.senderNickname ?: "알 수 없음"}에게 답장", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = tint)
            Text(
                if (reply.deleted == true) reply.body else roomPreviewText(reply.kind, reply.body),
                style = TMTheme.type.caption.copy(fontStyle = if (reply.deleted == true) FontStyle.Italic else FontStyle.Normal),
                color = tint,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RoomTextBubble(item: ChatStore.DisplayMessage, isMine: Boolean, actions: RoomMessageActions, mentionNames: List<String>, searchKeyword: String?) {
    val message = item.message
    val colors = TMTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val longPreview = if (message.isEditableText) ChatLongText.preview(message.body) else null
    Column(
        Modifier
            .alpha(if (item.status == ChatStore.DisplayMessage.Status.Sending) 0.6f else 1f)
            .clip(shape)
            .background(if (isMine) colors.brand else colors.surface)
            .then(if (isMine) Modifier else Modifier.border(1.dp, colors.border.copy(alpha = 0.6f), shape))
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .width(IntrinsicSize.Max),
    ) {
        RoomReplyQuote(message, isMine, actions.onOpenReply)
        if (message.isDeleted) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val tint = if (isMine) colors.onBrand.copy(alpha = 0.8f) else colors.textTertiary
                Icon(Icons.Rounded.Block, null, tint = tint, modifier = Modifier.size(15.dp))
                Text(message.body, style = TMTheme.type.subheadline.copy(fontStyle = FontStyle.Italic), color = tint)
            }
        } else {
            val text = longPreview ?: message.body
            val bodyColor = if (isMine) colors.onBrand else colors.textPrimary
            val mentionColor = if (isMine) colors.onBrand else colors.brand
            val styledText = remember(text, mentionNames, mentionColor, searchKeyword) {
                markSearchMatches(ChatMentions.highlight(AnnotatedString(text), mentionNames, mentionColor), searchKeyword)
            }
            if (message.isEdited) {
                RoomEditedLayout(
                    singleLine = '\n' !in text,
                    body = { Text(styledText, style = chatBodyStyle(), color = bodyColor) },
                    label = {
                        Text(
                            "수정됨",
                            style = TMTheme.type.caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                            color = if (isMine) colors.onBrand.copy(alpha = 0.75f) else colors.textTertiary,
                            maxLines = 1,
                        )
                    },
                )
            } else {
                Text(styledText, style = chatBodyStyle(), color = bodyColor)
            }
            // 긴 글은 앞부분만 보여 주고, 말풍선 아래 '전체보기'로 전체를 연다.
            if (longPreview != null) {
                HorizontalDivider(Modifier.padding(top = TMSpacing.xs), thickness = 0.5.dp, color = if (isMine) colors.onBrand.copy(alpha = 0.3f) else colors.border)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(interactionSource = null, indication = null, onClick = actions.onShowAll)
                        .padding(top = TMSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val tint = if (isMine) colors.onBrand else colors.textSecondary
                    Text("전체보기", style = TMTheme.type.subheadline, color = tint, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, null, tint = tint, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

private fun markSearchMatches(text: AnnotatedString, keyword: String?): AnnotatedString {
    if (keyword.isNullOrBlank()) return text
    var start = text.text.indexOf(keyword, ignoreCase = true)
    if (start < 0) return text
    val builder = AnnotatedString.Builder(text)
    val marker = SpanStyle(color = Color(0xFF302500), background = Color(0xFFFFDF70))
    while (start >= 0) {
        val end = start + keyword.length
        builder.addStyle(marker, start, end)
        start = text.text.indexOf(keyword, startIndex = end, ignoreCase = true)
    }
    return builder.toAnnotatedString()
}

/** "수정됨"을 한 줄짜리 글이면 바로 오른쪽에, 여러 줄이면 오른쪽 아래에 붙인다. */
@Composable
private fun RoomEditedLayout(singleLine: Boolean, body: @Composable () -> Unit, label: @Composable () -> Unit) {
    val gap = with(LocalDensity.current) { 6.dp.roundToPx() }
    Layout(content = { body(); label() }) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val labelPlaceable = measurables[1].measure(loose)
        val oneLineWidth = measurables[0].maxIntrinsicWidth(constraints.maxHeight)
        val inline = singleLine && oneLineWidth + gap + labelPlaceable.width <= constraints.maxWidth
        if (inline) {
            val text = measurables[0].measure(loose)
            val height = max(text.height, labelPlaceable.height)
            layout(text.width + gap + labelPlaceable.width, height) {
                text.place(0, height - text.height)
                labelPlaceable.place(text.width + gap, height - labelPlaceable.height - 2)
            }
        } else {
            val text = measurables[0].measure(loose)
            val width = max(text.width, labelPlaceable.width)
            layout(width, text.height + 2 + labelPlaceable.height) {
                text.place(0, 0)
                labelPlaceable.place(width - labelPlaceable.width, text.height + 2)
            }
        }
    }
}

/** 채팅방에 보이는 게시글 (iOS PostCard): '게시글'(공지면 '공지') 표시와 앞부분 몇 줄. 누르면 전체를 본다. */
@Composable
private fun RoomPostCard(message: ChatMessage, isNotice: Boolean) {
    val colors = TMTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val label = if (isNotice) "공지" else "게시글"
    Column(
        Modifier
            .width(240.dp)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, if (isNotice) colors.brand.copy(alpha = 0.5f) else colors.border.copy(alpha = 0.7f), shape)
            .padding(TMSpacing.sm)
            .semantics(mergeDescendants = true) { contentDescription = "$label: ${message.body}" },
        verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(if (isNotice) Icons.Rounded.Campaign else Icons.Rounded.Description, null, tint = colors.brand, modifier = Modifier.size(14.dp))
            Text(label, style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.brand)
        }
        Text(message.body, style = TMTheme.type.subheadline, color = colors.textPrimary, maxLines = 6, overflow = TextOverflow.Ellipsis)
        HorizontalDivider(color = colors.border)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("자세히 보기", style = TMTheme.type.caption, color = colors.textSecondary)
            if (message.isEdited) Text("· 수정됨", style = TMTheme.type.caption, color = colors.textTertiary)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Rounded.ChevronRight, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
        }
    }
}
