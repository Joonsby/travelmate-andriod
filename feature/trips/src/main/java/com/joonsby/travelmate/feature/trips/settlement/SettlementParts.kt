package com.joonsby.travelmate.feature.trips.settlement

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pending
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.Settlement
import com.joonsby.travelmate.core.model.wonText
import com.joonsby.travelmate.feature.trips.detail.TripDetailViewModel

/** 숫자 폭을 고르게 (iOS monospacedDigit) */
internal fun TextStyle.digits(): TextStyle = copy(fontFeatureSettings = "tnum")

internal val TextStyle.semibold: TextStyle get() = copy(fontWeight = FontWeight.SemiBold)
internal val TextStyle.bold: TextStyle get() = copy(fontWeight = FontWeight.Bold)

/** 다른 멤버끼리의 송금 한 줄: "박서준 → 김민지 22,000원 ✓" */
@Composable
internal fun OtherTransferRow(viewModel: TripDetailViewModel, transfer: Settlement.Transfer) {
    val colors = TMTheme.colors
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        TMAvatar(viewModel.displayName(transfer.from), size = 26.dp, imageUrl = viewModel.person(transfer.from)?.profileImageUrl)
        Text(
            "${viewModel.displayName(transfer.from)} → ${viewModel.displayName(transfer.to)}",
            style = TMTheme.type.subheadline, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(transfer.amount.wonText, style = TMTheme.type.subheadline.digits(), color = colors.textSecondary, maxLines = 1)
        SettlementStateIcon(transfer.state, neutral = true)
    }
}

/** 송금 상태 아이콘 (끝남 ✓ · 기다림 · 못 받음). neutral: 나와 상관없는 다툼은 "확인 중"으로만 */
@Composable
internal fun SettlementStateIcon(state: Settlement.PaymentState, neutral: Boolean = false) {
    val colors = TMTheme.colors
    val (icon, tint, label) = when (state) {
        Settlement.PaymentState.Confirmed -> Triple(Icons.Rounded.CheckCircle, colors.success, "받았다고 확인함")
        Settlement.PaymentState.Sent -> Triple(Icons.AutoMirrored.Rounded.Send, colors.brand, "보냈다고 함")
        Settlement.PaymentState.Disputed ->
            if (neutral) Triple(Icons.Rounded.Pending, colors.textTertiary, "확인 중")
            else Triple(Icons.Rounded.Error, colors.danger, "아직 못 받았다고 함")
        Settlement.PaymentState.Pending -> Triple(Icons.Rounded.Schedule, colors.textTertiary, "아직")
    }
    Icon(icon, label, tint = tint, modifier = Modifier.size(18.dp))
}

/** 화면을 열거나 펼치는 줄: 아이콘 · 제목 · (오른쪽 글) · ›. expanded 가 null 이면 화면 이동 */
@Composable
internal fun SettlementLinkRow(title: String, icon: ImageVector, onClick: () -> Unit, trailing: String? = null, expanded: Boolean? = null) {
    val colors = TMTheme.colors
    val shape = RoundedCornerShape(12.dp)
    val rotation by animateFloatAsState(if (expanded == true) 180f else 0f, label = "chevron")
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.borderStrong, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = TMSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(colors.brand.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = colors.brand, modifier = Modifier.size(18.dp))
        }
        Text(title, style = TMTheme.type.subheadline.semibold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = TMTheme.type.footnote, color = colors.textSecondary, maxLines = 1)
        Icon(
            if (expanded == null) Icons.AutoMirrored.Rounded.KeyboardArrowRight else Icons.Rounded.KeyboardArrowDown,
            null, tint = colors.textSecondary, modifier = Modifier.size(20.dp).rotate(rotation),
        )
    }
}

/** 정산 진행 막대: "2건 중 1건 끝" */
@Composable
internal fun SettlementProgress(done: Int, total: Int) {
    val colors = TMTheme.colors
    val finished = done >= total
    val tint = if (finished) colors.success else colors.brand
    val fraction by animateFloatAsState(done.toFloat() / maxOf(total, 1), label = "progress")
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("정산 진행", style = TMTheme.type.footnote.semibold, color = colors.textSecondary, maxLines = 1, modifier = Modifier.weight(1f))
            Text(if (finished) "모두 끝났어요 🎉" else "${total}건 중 ${done}건 끝", style = TMTheme.type.footnote.semibold, color = tint, maxLines = 1)
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(colors.surfaceMuted)) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(tint))
        }
    }
}

/** 두 번 체크 (나도 보냈고 상대도 확인함) */
@Composable
internal fun DoubleCheck(size: Dp = 26.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(TMTheme.colors.success), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(13.dp).offset(x = (-3).dp))
        Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(13.dp).offset(x = 3.dp))
    }
}

/** 카드 테두리 칸 (흰 바탕 + 테두리) */
@Composable
internal fun Modifier.settlementBox(radius: Dp = TMRadius.lg): Modifier {
    val shape = RoundedCornerShape(radius)
    return fillMaxWidth().clip(shape).background(TMTheme.colors.surface).border(1.dp, TMTheme.colors.borderStrong, shape)
}

