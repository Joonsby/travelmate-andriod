package com.joonsby.travelmate.feature.trips.settlement

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.model.wonText
import com.joonsby.travelmate.feature.trips.detail.TripDetailViewModel

/**
 * 정산 요약 (경비 탭 맨 위, iOS SettlementCard): "정산" 머리 · 내가 보내거나 받을 돈 · 다른 멤버끼리의 송금과 진행 막대 · 자세히 보기.
 * onShare 에는 공유할 정산 글이 온다.
 */
@Composable
fun SettlementCard(viewModel: TripDetailViewModel, onOpenDetail: () -> Unit, onShare: (String) -> Unit) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val settlement = viewModel.settlement
    val me = viewModel.currentUserId

    // 채팅 정산 카드의 '자세히 보기'로 왔으면 바로 연다.
    LaunchedEffect(viewModel.opensSettlementDetail) {
        if (viewModel.opensSettlementDetail) {
            viewModel.opensSettlementDetail = false
            onOpenDetail()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
        // "정산" · 전체 지출 · 공유
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            Text("정산", style = type.titleSmall.bold, color = colors.textPrimary)
            if (settlement.total > 0) {
                Text("전체 지출 ${settlement.total.wonText}", style = type.footnote.digits(), color = colors.textSecondary, maxLines = 1, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(colors.surface).border(1.2.dp, colors.brand.copy(alpha = 0.5f), CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "정산 결과 공유") { onShare(viewModel.settlementShareText()) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Share, "정산 결과 공유", tint = colors.brand, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (settlement.total > 0) {
            val outgoing = settlement.outgoing(me)
            val incoming = settlement.incoming(me)
            val others = settlement.transfers.filter { it.from != me && it.to != me }
            if (outgoing.isEmpty() && incoming.isEmpty()) {
                Row(Modifier.tmCard(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = colors.success, modifier = Modifier.size(18.dp))
                    Text("내가 보내거나 받을 돈은 없어요", style = type.subheadline.semibold, color = colors.success)
                }
            }
            // 내가 할 일(보낼 돈·받을 돈)을 크게
            (outgoing + incoming).forEach { transfer ->
                androidx.compose.runtime.key(transfer.id) { TransferRow(viewModel, transfer) }
            }
            // 다른 멤버끼리의 송금과 진행 막대는 흰 칸 하나에
            if (settlement.transfers.isNotEmpty()) {
                Column(Modifier.settlementBox(TMRadius.lg).padding(TMSpacing.md), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                    others.forEach { OtherTransferRow(viewModel, it) }
                    SettlementProgress(settlement.doneCount, settlement.transfers.size)
                }
            }
            SettlementLinkRow("누가 얼마 썼는지 자세히 보기", Icons.Rounded.Assessment, onOpenDetail)
        } else {
            Row(Modifier.tmCard(), horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Icon(Icons.Rounded.Info, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                Text("지출을 추가하면 누가 누구에게 얼마를 보내면 되는지 계산해 드려요.", style = type.subheadline, color = colors.textSecondary)
            }
        }
    }
}

