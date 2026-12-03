package com.joonsby.travelmate.feature.trips.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextField
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmColor
import com.joonsby.travelmate.core.model.ChatLongText
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.core.model.TripMember
import java.text.NumberFormat
import java.util.Locale

/** 보낼 수 있는 글인지 (앞뒤 공백을 뺀 글자 수가 1 ~ 최대). 이모티콘을 골랐으면 글이 없어도 된다. */
internal fun roomCanSend(draft: String, hasSticker: Boolean = false): Boolean =
    ChatLongText.length(draft) in (if (hasSticker) 0 else 1)..ChatLongText.MAX_CHARACTERS

/** 보내려고 고른 이모티콘 */
internal data class RoomPickedSticker(val id: String, val glyph: String)

/**
 * 채팅방 아래 입력줄 (iOS inputBar): 답장·수정 표시, 길이 초과 경고, 고른 이모티콘, + 버튼,
 * 여러 줄 입력칸(오른쪽 안 이모티콘 버튼), 보내기 버튼. 이모티콘 창은 키보드 자리(입력줄 아래)에 연다.
 * 고치는 중에는 + 와 이모티콘 버튼을 숨긴다.
 */
@Composable
internal fun RoomComposer(
    draftState: State<TextFieldValue>,
    mentionableMembers: List<TripMember>,
    mentionNames: List<String>,
    onDraftChange: (TextFieldValue) -> Unit,
    editing: ChatMessage?,
    replyingTo: ChatMessage?,
    currentUserId: String,
    focusRequester: FocusRequester,
    onCancel: () -> Unit,
    onSubmit: () -> Unit,
    store: ChatStore,
    pickedSticker: RoomPickedSticker?,
    showsStickers: Boolean,
    onPlus: () -> Unit,
    onToggleStickers: () -> Unit,
    onPickSticker: (RoomPickedSticker?) -> Unit,
    onInputFocused: () -> Unit,
) {
    val draft by draftState
    val colors = TMTheme.colors
    val type = TMTheme.type
    val mentionStyle = remember(mentionNames, colors.brand) {
        VisualTransformation { text ->
            TransformedText(ChatMentions.highlight(text, mentionNames, colors.brand), OffsetMapping.Identity)
        }
    }
    val canSend = roomCanSend(draft.text, pickedSticker != null)
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val keyboardShown by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    // 내비게이션 바를 숨긴 기기는 하단 여백이 0 이라 버튼이 화면 끝에 붙는다
    val navigationBars = WindowInsets.navigationBars
    val hasNavigationBar by remember(navigationBars, density) { derivedStateOf { navigationBars.getBottom(density) > 0 } }
    Column(Modifier.fillMaxWidth().background(colors.surface).navigationBarsPadding()) {
        if (editing == null) {
            MentionPicker(draft, mentionableMembers) { member ->
                onDraftChange(ChatMentions.insert(draftState.value, member.nickname))
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.border)
        // 입력칸 위: 답장할 메시지 또는 고치는 중 표시
        val target = editing ?: replyingTo
        if (target != null) {
            Row(
                Modifier.fillMaxWidth().padding(start = TMSpacing.md, end = TMSpacing.md, top = TMSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
            ) {
                Icon(if (editing != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply, null, tint = colors.brand, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    val name = if (target.sender?.id == currentUserId) "나" else target.sender?.nickname ?: "알 수 없음"
                    Text(
                        if (editing != null) "메시지 수정" else "${name}에게 답장",
                        style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                    )
                    Text(
                        roomPreviewText(target),
                        style = type.caption,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    Icons.Rounded.Cancel,
                    contentDescription = if (editing != null) "수정 취소" else "답장 취소",
                    tint = colors.textTertiary,
                    modifier = Modifier.size(32.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onCancel).padding(5.dp),
                )
            }
        }
        // 한 번에 보낼 수 있는 길이를 넘으면 글자 수를 알려 준다.
        val length = ChatLongText.length(draft.text)
        if (length > ChatLongText.MAX_CHARACTERS) {
            val number = NumberFormat.getInstance(Locale.KOREA)
            Row(
                Modifier.fillMaxWidth().padding(start = TMSpacing.md, end = TMSpacing.md, top = TMSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.Error, null, tint = colors.danger, modifier = Modifier.size(14.dp))
                Text(
                    "${number.format(length)}/${number.format(ChatLongText.MAX_CHARACTERS)}자 · 한 번에 보낼 수 있는 길이를 넘었어요",
                    style = type.caption,
                    color = colors.danger,
                )
            }
        }
        // 보내려고 고른 이모티콘 (보내기를 누르면 보낸다)
        pickedSticker?.let { sticker ->
            StickerPickPreview(sticker.id, sticker.glyph, store, onRemove = { onPickSticker(null) })
        }
        Row(
            Modifier.fillMaxWidth().padding(start = TMSpacing.md, end = TMSpacing.md, top = TMSpacing.xs,
                bottom = if (keyboardShown || showsStickers || !hasNavigationBar) TMSpacing.sm else TMSpacing.xs),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            if (editing == null) {
                // 사진·동영상·파일·링크·송금 요청·정산 공유
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceMuted)
                        .clickable(role = Role.Button, onClickLabel = "사진, 파일, 송금 요청 보내기", onClick = onPlus),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Add, "사진, 파일, 송금 요청 보내기", tint = colors.textSecondary, modifier = Modifier.size(24.dp)) }
            }
            Row(
                Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(colors.surfaceMuted),
                verticalAlignment = Alignment.Bottom,
            ) {
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    textStyle = type.body.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.brand),
                    visualTransformation = mentionStyle,
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        // 입력칸을 누르면 이모티콘 창 대신 키보드를 연다.
                        .onFocusChanged { if (it.isFocused) onInputFocused() },
                    decorationBox = { inner ->
                        Box(
                            Modifier.padding(start = TMSpacing.md, end = if (editing == null) 0.dp else TMSpacing.md,
                                top = 10.dp, bottom = 10.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (draft.text.isEmpty()) {
                                Text(if (editing != null) "고칠 내용" else "메시지 보내기", style = type.body, color = colors.textTertiary)
                            }
                            inner()
                        }
                    },
                )
                if (editing == null) {
                    val label = if (showsStickers) "키보드" else "이모티콘"
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .clickable(role = Role.Button, onClickLabel = label, onClick = onToggleStickers),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (showsStickers) Icons.Rounded.Keyboard else Icons.Rounded.EmojiEmotions,
                            label,
                            tint = if (showsStickers) colors.brand else colors.textSecondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (canSend) colors.brand else colors.textTertiary.copy(alpha = 0.5f))
                    .clickable(enabled = canSend, role = Role.Button, onClickLabel = if (editing != null) "수정 완료" else "보내기", onClick = onSubmit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (editing != null) Icons.Rounded.Check else Icons.Rounded.ArrowUpward,
                    contentDescription = if (editing != null) "수정 완료" else "보내기",
                    tint = colors.onBrand,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        // 키보드 자리에 여는 이모티콘 창
        if (showsStickers) {
            StickerPanel(store, onPick = { id, glyph -> onPickSticker(RoomPickedSticker(id, glyph)) })
        }
    }
}

@Composable
private fun MentionPicker(draft: TextFieldValue, members: List<TripMember>, onPick: (TripMember) -> Unit) {
    val candidates = remember(draft.text, draft.selection, members) { ChatMentions.candidates(draft, members) }
    if (candidates.isEmpty()) return
    val colors = TMTheme.colors
    LazyRow(
        contentPadding = PaddingValues(horizontal = TMSpacing.screen),
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        items(candidates, key = { it.id }) { member ->
            Row(
                Modifier.clip(RoundedCornerShape(TMRadius.md)).background(colors.surface)
                    .clickable(role = Role.Button) { onPick(member) }.padding(TMSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TMAvatar(member.nickname, size = 24.dp, imageUrl = member.profileImageUrl)
                Text(member.nickname, style = TMTheme.type.footnote, color = colors.textPrimary)
            }
        }
    }
}

/** + 메뉴의 한 칸 */
private class RoomPlusItem(val title: String, val icon: ImageVector, val tint: Color, val onClick: () -> Unit)

/**
 * + 메뉴 (iOS ChatPlusMenu): 앨범 · 카메라 · 파일 · 링크 · 게시글 · 송금 요청 · 정산 공유를 4칸 격자로.
 * 정산 공유는 1:1 채팅방에서 뺀다 (onSettlement = null). 고르면 시트를 닫고 그 동작을 한다.
 */
@Composable
internal fun RoomPlusMenu(
    onDismiss: () -> Unit,
    onAlbum: () -> Unit,
    onCamera: () -> Unit,
    onFile: () -> Unit,
    onLink: () -> Unit,
    onPost: () -> Unit,
    onTransfer: () -> Unit,
    onSettlement: (() -> Unit)?,
) {
    val colors = TMTheme.colors
    val items = buildList {
        add(RoomPlusItem("앨범", Icons.Rounded.PhotoLibrary, colors.brandSecondary, onAlbum))
        add(RoomPlusItem("카메라", Icons.Rounded.PhotoCamera, colors.brand, onCamera))
        add(RoomPlusItem("파일", Icons.Rounded.Description, tmColor(0x4FA3F7), onFile))
        add(RoomPlusItem("링크", Icons.Rounded.Link, tmColor(0xE8A317), onLink))
        add(RoomPlusItem("게시글", Icons.Rounded.EditNote, tmColor(0x7C5CFA), onPost))
        add(RoomPlusItem("송금 요청", Icons.Rounded.Payments, colors.highlight, onTransfer))
        if (onSettlement != null) add(RoomPlusItem("정산 공유", Icons.Rounded.Calculate, colors.ink, onSettlement))
    }
    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Wrap) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(TMSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
        ) {
            items.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
                    row.forEach { item ->
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) {
                                    onDismiss()
                                    item.onClick()
                                }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
                        ) {
                            Box(
                                Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(item.tint),
                                contentAlignment = Alignment.Center,
                            ) { Icon(item.icon, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
                            Text(item.title, style = TMTheme.type.caption, color = colors.textPrimary, maxLines = 1)
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** 링크 입력에서 보낼 주소. 주소 형식이 아니면 null ("naver.com" 처럼 앞을 빼도 된다) */
private fun roomLinkUrl(text: String): String? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null
    val url = chatDrawerFirstLink(if ("://" in trimmed) trimmed else "https://$trimmed") ?: return null
    val host = url.substringAfter("://").substringBefore('/').substringBefore('?')
    return url.takeIf { '.' in host && !host.startsWith('.') && !host.endsWith('.') }
}

/** 링크 보내기 (iOS LinkComposer): 링크와 함께 보낼 말. 보내면 "말 + 줄바꿈 + 링크" 글로 보낸다. */
@Composable
internal fun RoomLinkSheet(onSend: (String) -> Unit, onDismiss: () -> Unit) {
    var link by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val url = roomLinkUrl(link)
    fun send() {
        val target = url ?: return
        val text = comment.trim()
        onSend(if (text.isEmpty()) target else "$text\n$target")
        onDismiss()
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Medium) {
        TMSheetHeader("링크 보내기", leading = "취소" to onDismiss, trailing = "보내기" to ::send, trailingEnabled = url != null)
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(TMSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
        ) {
            TMTextField(
                label = "링크",
                value = link,
                onValueChange = { link = it },
                placeholder = "https://",
                icon = Icons.Rounded.Link,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                focusRequester = focus,
            )
            TMTextField(
                label = "함께 보낼 말 (선택)",
                value = comment,
                onValueChange = { comment = it },
                placeholder = "숙소 후보예요",
                icon = Icons.AutoMirrored.Rounded.Chat,
            )
            // 보내기 전에 링크 미리보기를 보여 준다
            url?.let { LinkPreviewCard(it, fillWidth = true) }
        }
    }
}
