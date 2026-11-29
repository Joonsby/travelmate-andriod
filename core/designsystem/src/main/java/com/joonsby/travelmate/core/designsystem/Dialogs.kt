package com.joonsby.travelmate.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

/** 확인창 버튼 모양 */
enum class TMDialogButtonStyle { Cancel, Primary, Destructive }

/** 확인창 버튼: 높이 50, 모서리 14 (iOS TMDialogButton) */
@Composable
fun TMDialogButton(text: String, style: TMDialogButtonStyle, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, working: Boolean = false) {
    val colors = TMTheme.colors
    val fill = when (style) {
        TMDialogButtonStyle.Cancel -> colors.surfaceMuted
        TMDialogButtonStyle.Primary -> colors.brand
        TMDialogButtonStyle.Destructive -> colors.danger
    }
    val label = if (style == TMDialogButtonStyle.Cancel) colors.textPrimary else Color.White
    Box(
        modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(fill)
            .clickable(enabled = enabled && !working, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f),
        contentAlignment = Alignment.Center,
    ) {
        if (working) CircularProgressIndicator(Modifier.size(20.dp), color = label, strokeWidth = 2.dp)
        else Text(text, style = TMTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = label)
    }
}

/** 가운데 뜨는 카드 (확인창 바탕): 너비 최대 330, 모서리 24, 안쪽 여백 22 */
@Composable
fun TMDialogCard(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .padding(horizontal = 8.dp)
                .widthIn(max = 330.dp)
                .fillMaxWidth()
                .shadow(24.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.12f))
                .clip(RoundedCornerShape(24.dp))
                .background(TMTheme.colors.surface)
                .padding(22.dp),
            content = content,
        )
    }
}

/** 확인창 (삭제·나가기 등): 제목·설명, 아래에 취소·확인 버튼 두 개 (iOS tmConfirm) */
@Composable
fun TMAlert(
    title: String,
    message: String?,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    dismissText: String? = "취소",
) {
    TMDialogCard(onDismiss) {
        Text(title, style = TMTheme.type.titleSmall.copy(fontWeight = FontWeight.Bold), color = TMTheme.colors.textPrimary)
        if (message != null) {
            Text(message, style = TMTheme.type.callout, color = TMTheme.colors.textSecondary, modifier = Modifier.padding(top = TMSpacing.xs))
        }
        Row(Modifier.fillMaxWidth().padding(top = TMSpacing.xl), horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            if (dismissText != null) TMDialogButton(dismissText, TMDialogButtonStyle.Cancel, onDismiss, Modifier.weight(1f))
            TMDialogButton(
                confirmText, if (destructive) TMDialogButtonStyle.Destructive else TMDialogButtonStyle.Primary,
                { onDismiss(); onConfirm() }, Modifier.weight(1f),
            )
        }
    }
}

/** 안내만 하는 확인창 (확인 버튼 하나) */
@Composable
fun TMNotice(title: String, message: String?, onDismiss: () -> Unit) {
    TMAlert(title, message, "확인", onConfirm = {}, onDismiss = onDismiss, dismissText = null)
}

/** 고르기 창: 제목·설명 아래에 아이콘·이름·설명이 있는 줄들, 맨 아래 취소 (iOS tmChoiceDialog) */
@Composable
fun TMActionSheet(title: String?, message: String? = null, onDismiss: () -> Unit, actions: List<TMMenuItem>) {
    val colors = TMTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .padding(horizontal = 8.dp)
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .shadow(30.dp, RoundedCornerShape(26.dp), ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.12f))
                .clip(RoundedCornerShape(26.dp))
                .background(colors.surface),
        ) {
            if (title != null || message != null) {
                Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = TMSpacing.sm), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (title != null) Text(title, style = TMTheme.type.headline, color = colors.textPrimary)
                    if (message != null) Text(message, style = TMTheme.type.footnote, color = colors.textSecondary)
                }
            }
            actions.forEach { action -> ChoiceRow(action, onDismiss) }
            HorizontalDivider(color = colors.border, modifier = Modifier.padding(top = TMSpacing.xs))
            Text(
                "취소",
                style = TMTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onDismiss).padding(vertical = TMSpacing.md),
            )
        }
    }
}

@Composable
private fun ChoiceRow(action: TMMenuItem, onDismiss: () -> Unit) {
    val colors = TMTheme.colors
    val tint = if (action.destructive) colors.danger else colors.textPrimary
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button) { onDismiss(); action.onClick() }.padding(horizontal = 22.dp, vertical = TMSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        action.icon?.let { icon: ImageVector ->
            val iconTint = if (action.destructive) colors.danger else colors.brand
            Box(Modifier.size(36.dp).clip(CircleShape).background(iconTint.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(action.title, style = TMTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = tint)
            action.subtitle?.let { Text(it, style = TMTheme.type.footnote, color = colors.textSecondary) }
        }
    }
}
