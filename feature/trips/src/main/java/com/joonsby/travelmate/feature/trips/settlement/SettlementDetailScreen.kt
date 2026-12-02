package com.joonsby.travelmate.feature.trips.settlement

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowRight
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.SportsScore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joonsby.travelmate.core.data.TripChange
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMRefreshBox
import com.joonsby.travelmate.core.designsystem.TMSectionHeader
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMToast
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.model.Expense
import com.joonsby.travelmate.core.model.Settlement
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.core.model.wonText
import com.joonsby.travelmate.feature.trips.ReloadOnForeground
import com.joonsby.travelmate.feature.trips.ReloadOnTripChange
import com.joonsby.travelmate.feature.trips.detail.TripDetailViewModel
import kotlin.math.abs

/**
 * 정산 결과 화면 (iOS SettlementDetailView): 결론 카드 → 내 송금 → 누가 얼마 냈나 → 송금 흐름 → 지출별 내역 → 안내.
 * onOpenExpense 가 있으면 지출별 내역의 줄을 눌러 지출 상세를 연다.
 */
@Composable
fun SettlementDetailScreen(viewModel: TripDetailViewModel, onBack: () -> Unit, onOpenExpense: ((String) -> Unit)? = null) {
    val settlement = viewModel.settlement
    ReloadOnForeground { viewModel.reloadSettlement() }
    ReloadOnTripChange(viewModel.trip.id, setOf(TripChange.Scope.Expenses, TripChange.Scope.Members)) { viewModel.reloadSettlement() }
    Box(Modifier.fillMaxSize().tmScreenBackground()) {
        Column(Modifier.fillMaxSize()) {
            TMTopBar("정산 결과", onBack = onBack)
            TMRefreshBox(onRefresh = { viewModel.reloadSettlement() }, modifier = Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()
                        .padding(horizontal = TMSpacing.screen, vertical = TMSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
                ) {
                    viewModel.errorMessage?.let { TMBanner(TMBannerStyle.Error, it, onClose = { viewModel.errorMessage = null }) }
                    Hero(viewModel, settlement)
                    MyTransfers(viewModel, settlement)
                    People(viewModel, settlement)
                    Flows(viewModel, settlement)
                    ExpenseBreakdown(viewModel, onOpenExpense)
                    Notice()
                }
            }
        }
        TMToast(viewModel.notice, onDismiss = { viewModel.notice = null }, modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp), durationMillis = 4_000, fromTop = true)
    }
}

/** 계산 결과일 뿐 실제 거래 상태가 아니라는 안내 */
@Composable
private fun Notice() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        Icon(Icons.Rounded.Info, null, tint = TMTheme.colors.brand, modifier = Modifier.size(16.dp))
        Text(
            "지금까지 기록한 경비로 계산한 결과예요. 앱에서 돈이 오가지는 않아요. 보냈어요·받았어요는 멤버가 직접 표시한 기록이고, 경비를 고치면 결과도 바로 바뀌어요.",
            style = TMTheme.type.caption, color = TMTheme.colors.textTertiary, modifier = Modifier.weight(1f),
        )
    }
}

/** 맨 위 파란 카드: 누구에게 보낼/받을 돈 → 큰 금액 → 알약, 아래 띠에 내가 낸 돈 | 내 몫 | 전체 지출 */
@Composable
private fun Hero(viewModel: TripDetailViewModel, settlement: Settlement) {
    val me = viewModel.currentUserId
    val mine = settlement.balance(me)
    val outgoing = settlement.outgoing(me)
    val incoming = settlement.incoming(me)
    val mineAll = outgoing + incoming
    val sending = outgoing.isNotEmpty()
    val list = if (sending) outgoing else incoming
    val open = mineAll.isNotEmpty() && !mineAll.all { it.state == Settlement.PaymentState.Confirmed }
    val label = if (!open) "내 정산" else {
        val who = if (list.size == 1) "${viewModel.displayName(if (sending) list[0].to else list[0].from)}님에게" else "${list.size}명에게"
        "$who ${if (sending) "보낼 돈" else "받을 돈"}"
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.xl)).background(TMTheme.colors.brandGradient).semantics(mergeDescendants = true) {}) {
        Column(Modifier.fillMaxWidth().padding(TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = TMTheme.type.subheadline.semibold, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (open) {
                Text(list.sumOf { it.amount }.wonText, style = TMTheme.type.display.copy(fontSize = 38.sp, lineHeight = 44.sp).digits(), color = Color.White, maxLines = 1)
                Row(
                    Modifier.padding(top = 2.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.SportsScore, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Text(if (sending) "보내면 내 정산이 끝나요" else "받으면 내 정산이 끝나요", style = TMTheme.type.footnote.semibold, color = Color.White)
                }
            } else {
                Text(
                    when {
                        settlement.total == 0 -> "아직 기록한 지출이 없어요"
                        mineAll.isEmpty() -> "보내거나 받을 돈이 없어요"
                        else -> "모두 끝났어요 🎉"
                    },
                    style = TMTheme.type.title.copy(fontSize = 26.sp, lineHeight = 32.sp), color = Color.White, maxLines = 1,
                )
            }
        }
        if (settlement.total > 0) {
            Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.12f)).padding(vertical = TMSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                HeroStat("내가 낸 돈", mine.paid.wonText, Modifier.weight(1f))
                HeroDivider()
                HeroStat("내 몫", mine.owed.wonText, Modifier.weight(1f))
                HeroDivider()
                HeroStat("전체 지출", settlement.total.wonText, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeroDivider() = Box(Modifier.width(1.dp).height(30.dp).background(Color.White.copy(alpha = 0.25f)))

@Composable
private fun HeroStat(title: String, value: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = TMTheme.type.caption, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
        Text(value, style = TMTheme.type.footnote.bold.digits(), color = Color.White, maxLines = 1)
    }
}

/** 내가 보내거나 받을 돈 (토스로 송금·체크 줄 등 할 일) */
@Composable
private fun MyTransfers(viewModel: TripDetailViewModel, settlement: Settlement) {
    val me = viewModel.currentUserId
    val mine = settlement.outgoing(me) + settlement.incoming(me)
    if (mine.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        mine.forEach { key(it.id) { TransferRow(viewModel, it) } }
    }
}

/** 사람마다 한 줄: 냈어요 / 썼어요 · 결과 금액과 받아요/보내요 알약. 누르면 결제한 경비가 펼쳐진다. */
@Composable
private fun People(viewModel: TripDetailViewModel, settlement: Settlement) {
    if (settlement.balances.isEmpty() || settlement.total <= 0) return
    val me = viewModel.currentUserId
    val ordered = settlement.balances.filter { it.userId == me } + settlement.balances.filter { it.userId != me }
    var expandedPerson by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        TMSectionHeader("누가 얼마 냈고 얼마 썼나")
        Column(Modifier.settlementBox(TMRadius.lg).padding(horizontal = TMSpacing.md)) {
            ordered.forEachIndexed { index, balance ->
                PersonRow(viewModel, balance, expandedPerson == balance.userId) {
                    expandedPerson = if (expandedPerson == balance.userId) null else balance.userId
                }
                if (index < ordered.lastIndex) HorizontalDivider(color = TMTheme.colors.border)
            }
        }
        Text("받아요 = 낸 돈이 쓴 돈보다 많은 사람, 보내요 = 적은 사람", style = TMTheme.type.caption, color = TMTheme.colors.textSecondary)
    }
}

@Composable
private fun PersonRow(viewModel: TripDetailViewModel, balance: Settlement.Balance, expanded: Boolean, onToggle: () -> Unit) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val id = balance.userId
    val name = viewModel.displayName(id)
    val tint = when {
        balance.balance > 0 -> colors.success
        balance.balance < 0 -> colors.highlight
        else -> colors.textSecondary
    }
    val result = when {
        balance.balance > 0 -> "받아요"
        balance.balance < 0 -> "보내요"
        else -> "딱 맞아요"
    }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
    Column(Modifier.padding(vertical = TMSpacing.sm), verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onToggle)
                .semantics(mergeDescendants = true) {
                    contentDescription = "$name, 냈어요 ${balance.paid.wonText}, 썼어요 ${balance.owed.wonText}, $result ${abs(balance.balance).wonText}"
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            TMAvatar(name, size = 36.dp, imageUrl = viewModel.person(id)?.profileImageUrl)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = type.subheadline.bold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("냈어요  ${balance.paid.wonText}", style = type.footnote.digits(), color = colors.textSecondary, maxLines = 1)
                Text("썼어요  ${balance.owed.wonText}", style = type.footnote.digits(), color = colors.textSecondary, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(abs(balance.balance).wonText, style = type.headline.digits(), color = tint, maxLines = 1)
                Text(
                    result, style = type.caption.bold, color = Color.White, maxLines = 1,
                    modifier = Modifier.clip(CircleShape).background(tint).padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = colors.textSecondary, modifier = Modifier.size(20.dp).rotate(rotation))
        }
        AnimatedVisibility(expanded) {
            val paidExpenses = viewModel.expenses.filter { it.paidBy == id }
            Column(
                Modifier.padding(start = 48.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.surfaceMuted.copy(alpha = 0.7f)).padding(TMSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (paidExpenses.isEmpty()) {
                    Text("결제한 경비가 없어요", style = type.footnote, color = colors.textSecondary)
                } else {
                    paidExpenses.forEach { expense ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(expense.title, style = type.footnote, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(expense.amount.wonText, style = type.footnote.digits(), color = colors.textSecondary, maxLines = 1)
                        }
                    }
                }
                HorizontalDivider(color = colors.border)
                Text("쓴 돈은 함께 나눈 경비마다 이 사람 몫을 더한 금액이에요.", style = type.caption, color = colors.textSecondary)
            }
        }
    }
}

/** "이렇게 보내면 끝나요": 사진 → 금액 화살표 → 사진. 내 송금은 파란색으로 */
@Composable
private fun Flows(viewModel: TripDetailViewModel, settlement: Settlement) {
    if (settlement.transfers.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        TMSectionHeader("이렇게 보내면 끝나요", count = settlement.transfers.size)
        Column(Modifier.tmCard(), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            settlement.transfers.forEach { FlowRow(viewModel, it) }
            Box(Modifier.padding(top = TMSpacing.xxs)) { SettlementProgress(settlement.doneCount, settlement.transfers.size) }
            Text("송금 횟수가 적도록 묶은 결과라 원래 각 경비를 결제한 사람과 다를 수 있어요.", style = TMTheme.type.caption, color = TMTheme.colors.textTertiary)
        }
    }
}

@Composable
private fun FlowRow(viewModel: TripDetailViewModel, transfer: Settlement.Transfer) {
    val colors = TMTheme.colors
    val me = viewModel.currentUserId
    val mine = transfer.from == me || transfer.to == me
    val line = if (mine) colors.brand else colors.border
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (mine) colors.brand.copy(alpha = 0.07f) else Color.Transparent)
            .padding(vertical = 6.dp, horizontal = TMSpacing.xs)
            .semantics(mergeDescendants = true) {
                contentDescription = "${viewModel.displayName(transfer.from)}이(가) ${viewModel.displayName(transfer.to)}에게 ${transfer.amount.wonText}"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        FlowPerson(viewModel, transfer.from)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(transfer.amount.wonText, style = TMTheme.type.subheadline.bold.digits(), color = if (mine) colors.brand else colors.textPrimary, maxLines = 1)
                SettlementStateIcon(transfer.state, neutral = !mine)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(2.dp).background(line))
                Icon(Icons.AutoMirrored.Rounded.ArrowRight, null, tint = line, modifier = Modifier.size(16.dp).offset(x = (-5).dp))
            }
        }
        FlowPerson(viewModel, transfer.to)
    }
}

@Composable
private fun FlowPerson(viewModel: TripDetailViewModel, id: String) {
    val name = viewModel.displayName(id)
    Column(Modifier.width(56.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        TMAvatar(name, size = 32.dp, imageUrl = viewModel.person(id)?.profileImageUrl)
        Text(
            name, style = TMTheme.type.caption.copy(fontSize = 11.sp, fontWeight = if (id == viewModel.currentUserId) FontWeight.Bold else FontWeight.Medium),
            color = TMTheme.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ExpenseBreakdown(viewModel: TripDetailViewModel, onOpenExpense: ((String) -> Unit)?) {
    val expenses = viewModel.expenses
    if (expenses.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        TMSectionHeader("지출별 부담 내역", count = expenses.size)
        Column(Modifier.tmCard()) {
            expenses.forEachIndexed { index, expense ->
                ExpenseRow(viewModel, expense, onOpenExpense)
                if (index < expenses.lastIndex) HorizontalDivider(color = TMTheme.colors.border)
            }
        }
        if (expenses.any { it.isForeign }) {
            Text("외화 경비는 입력할 때의 환율로 원화로 바꿔 계산했어요.", style = TMTheme.type.caption, color = TMTheme.colors.textTertiary)
        }
    }
}

@Composable
private fun ExpenseRow(viewModel: TripDetailViewModel, expense: Expense, onOpenExpense: ((String) -> Unit)?) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val myShare = expense.shares.firstOrNull { it.userId == viewModel.currentUserId }
    Row(
        Modifier.fillMaxWidth()
            .then(if (onOpenExpense != null) Modifier.clickable(role = Role.Button) { onOpenExpense(expense.id) } else Modifier)
            .padding(vertical = TMSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(expense.title, style = type.subheadline.semibold, color = colors.textPrimary)
            Text(
                listOfNotNull(expense.spentOn?.let(TripDates::dayLabel), "${viewModel.displayName(expense.paidBy)} 결제", "${expense.shares.size}명").joinToString(" · "),
                style = type.caption, color = colors.textSecondary,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(expense.originalText ?: expense.amount.wonText, style = type.subheadline.digits(), color = colors.textPrimary, maxLines = 1)
            Text(
                myShare?.let { "내 부담 ${it.amount.wonText}" } ?: "내 부담 없음",
                style = type.caption.digits(), color = if (myShare == null) colors.textTertiary else colors.brand, maxLines = 1,
            )
        }
        if (onOpenExpense != null) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = colors.textTertiary, modifier = Modifier.padding(top = 2.dp).size(18.dp))
        }
    }
}
