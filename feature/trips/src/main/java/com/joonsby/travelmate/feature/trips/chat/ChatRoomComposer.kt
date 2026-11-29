package com.joonsby.travelmate.feature.trips.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.ChatLongText
import com.joonsby.travelmate.core.model.ChatMessage
import java.text.NumberFormat
import java.util.Locale

/** 보낼 수 있는 글인지 (앞뒤 공백을 뺀 글자 수가 1 ~ 최대) */
internal fun roomCanSend(draft: String): Boolean = ChatLongText.length(draft) in 1..ChatLongText.MAX_CHARACTERS

/**
 * 채팅방 아래 입력줄 (iOS inputBar): 답장·수정 표시, 길이 초과 경고, 여러 줄 입력칸, 보내기 버튼.
 * + 메뉴(사진·파일·송금 요청 등)와 이모티콘 창은 채팅 ②에서 붙인다.
 */
@Composable
internal fun RoomComposer(
    draft: TextFieldValue,
    onDraftChange: (TextFieldValue) -> Unit,
    editing: ChatMessage?,
    replyingTo: ChatMessage?,
    currentUserId: String,
    focusRequester: FocusRequester,
    onCancel: () -> Unit,
    onSubmit: () -> Unit,
) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val canSend = roomCanSend(draft.text)
    Column(Modifier.fillMaxWidth().background(colors.surface).navigationBarsPadding()) {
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
                        if (target.isCard) target.payload?.title ?: target.body else target.body,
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
        Row(
            Modifier.fillMaxWidth().padding(horizontal = TMSpacing.md, vertical = TMSpacing.xs),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            BasicTextField(
                value = draft,
                onValueChange = onDraftChange,
                textStyle = type.body.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.brand),
                maxLines = 5,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                decorationBox = { inner ->
                    Box(
                        Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surfaceMuted)
                            .padding(horizontal = TMSpacing.md, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (draft.text.isEmpty()) {
                            Text(if (editing != null) "고칠 내용" else "메시지 보내기", style = type.body, color = colors.textTertiary)
                        }
                        inner()
                    }
                },
            )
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
    }
}
