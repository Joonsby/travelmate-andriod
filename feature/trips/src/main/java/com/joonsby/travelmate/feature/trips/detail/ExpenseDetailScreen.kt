package com.joonsby.travelmate.feature.trips.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.data.TripChange
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMChip
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMRefreshBox
import com.joonsby.travelmate.core.designsystem.TMSectionHeader
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.model.Expense
import com.joonsby.travelmate.core.model.TMCurrency
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.core.model.wonText
import com.joonsby.travelmate.feature.trips.ReloadOnForeground
import com.joonsby.travelmate.feature.trips.ReloadOnTripChange
import kotlinx.coroutines.launch

/** 지출 상세 (iOS ExpenseDetailView): 금액·분류·결제자·날짜, 참가자별 부담, 이 경비만 본 송금, 삭제 */
@Composable
fun ExpenseDetailScreen(viewModel: TripDetailViewModel, expenseId: String, onBack: () -> Unit, onEdit: (String) -> Unit) {
    val expense = viewModel.expenses.firstOrNull { it.id == expenseId }
    val scope = rememberCoroutineScope()
    var confirmsDelete by remember { mutableStateOf(false) }
    LaunchedEffect(expenseId) { viewModel.refreshExpense(expenseId) }
    ReloadOnForeground { viewModel.refreshExpense(expenseId) }
    ReloadOnTripChange(viewModel.trip.id, setOf(TripChange.Scope.Expenses)) { viewModel.refreshExpense(expenseId) }
    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMTopBar("지출 상세", onBack = onBack) { if (expense != null && viewModel.canEdit(expense)) TMTextButton("수정", { onEdit(expense.id) }, bold = true) }
        if (expense == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                TMEmptyState(Icons.Rounded.DeleteForever, "삭제된 경비예요", "다른 멤버가 이 경비를 지웠을 수 있어요.")
            }
            return@Column
        }
        TMRefreshBox(onRefresh = { viewModel.refreshExpense(expenseId) }, modifier = Modifier.weight(1f)) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = TMSpacing.screen, vertical = TMSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
            ) {
                Summary(viewModel, expense)
                Shares(viewModel, expense)
                viewModel.errorMessage?.let { TMBanner(TMBannerStyle.Error, it) }
                if (viewModel.canDelete(expense)) {
                    TMButton("경비 삭제", { confirmsDelete = true }, kind = TMButtonKind.Destructive, icon = Icons.Rounded.Delete, enabled = !viewModel.isBusy)
                } else {
                    Text(viewModel.deleteRestriction(expense), style = TMTheme.type.footnote, color = TMTheme.colors.textTertiary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
    if (confirmsDelete && expense != null) {
        TMAlert(
            "경비를 삭제할까요?", "‘${expense.title}’ ${expense.amount.wonText}이 정산에서 빠져요.", "삭제",
            onConfirm = { scope.launch { if (viewModel.deleteExpense(expense)) onBack() } }, onDismiss = { confirmsDelete = false }, destructive = true,
        )
    }
}

@Composable
private fun Summary(viewModel: TripDetailViewModel, expense: Expense) {
    val colors = TMTheme.colors
    Column(Modifier.fillMaxWidth().tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(expense.expenseCategory.icon, null, tint = colors.brandSecondary, modifier = Modifier.size(14.dp))
            Text(expense.expenseCategory.title, style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.brandSecondary)
        }
        Text(expense.title, style = TMTheme.type.title, color = colors.textPrimary)
        val original = expense.originalText
        if (original != null) {
            Text(original, style = TMTheme.type.display, color = colors.textPrimary)
            val rate = "%,.4f".format(expense.exchangeRate ?: 0.0).trimEnd('0').trimEnd('.')
            Text("약 ${expense.amount.wonText} · 1 ${expense.currency.orEmpty()} = ${rate}원", style = TMTheme.type.footnote, color = colors.textSecondary)
        } else {
            Text(expense.amount.wonText, style = TMTheme.type.display, color = colors.textPrimary)
        }
        HorizontalDivider(color = colors.border)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.CreditCard, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
            Text("${viewModel.displayName(expense.paidBy)} 결제", style = TMTheme.type.subheadline, color = colors.textSecondary)
            expense.createdBy?.takeIf { it != expense.paidBy }?.let {
                Text("· ${viewModel.displayName(it)} 등록", style = TMTheme.type.subheadline, color = colors.textSecondary, maxLines = 1)
            }
            Box(Modifier.weight(1f))
            expense.spentOn?.let {
                Icon(Icons.Rounded.CalendarMonth, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                Text(TripDates.dayLabel(it), style = TMTheme.type.subheadline, color = colors.textSecondary)
            }
        }
    }
}

@Composable
private fun Shares(viewModel: TripDetailViewModel, expense: Expense) {
    val colors = TMTheme.colors
    val me = viewModel.currentUserId
    val payerShares = expense.paidBy?.let { payer -> expense.shares.any { it.userId == payer } } ?: true
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        TMSectionHeader("참가자별 부담", count = expense.shares.size)
        Column(Modifier.fillMaxWidth().tmCard(), verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            expense.shares.forEach { share ->
                val member = viewModel.person(share.userId)
                Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                    TMAvatar(member?.nickname ?: "?", imageUrl = member?.profileImageUrl, size = 32.dp)
                    Text(
                        viewModel.displayName(share.userId), color = colors.textPrimary,
                        style = TMTheme.type.body.copy(fontWeight = if (share.userId == me) FontWeight.Bold else FontWeight.Normal),
                    )
                    if (share.userId == expense.paidBy) TMChip("결제", tint = colors.brandSecondary)
                    Box(Modifier.weight(1f))
                    val tint = if (share.isFixed) colors.brand else colors.textPrimary
                    val weight = if (share.isFixed) FontWeight.Bold else FontWeight.Normal
                    Column(horizontalAlignment = Alignment.End) {
                        val original = share.originalAmount
                        if (original != null && expense.isForeign) {
                            Text(TMCurrency.find(expense.currency).format(original), style = TMTheme.type.subheadline.copy(fontWeight = weight), color = tint)
                            Text("약 ${share.amount.wonText}", style = TMTheme.type.caption, color = colors.textTertiary)
                        } else {
                            Text(share.amount.wonText, style = TMTheme.type.subheadline.copy(fontWeight = weight), color = tint)
                        }
                    }
                    Text(
                        if (share.isFixed) "직접" else "자동", style = TMTheme.type.caption, textAlign = TextAlign.End,
                        color = if (share.isFixed) colors.brand else colors.textTertiary, modifier = Modifier.width(28.dp),
                    )
                }
            }
            val payer = expense.paidBy
            if (!payerShares && payer != null) {
                Text("결제한 ${viewModel.displayName(payer)}은(는) 이 경비를 부담하지 않아요.", style = TMTheme.type.caption, color = colors.textSecondary)
            }
            HorizontalDivider(color = colors.border)
            val debts = expense.shares.filter { it.userId != expense.paidBy && it.amount > 0 }
            if (debts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("이 경비만 보면", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
                    debts.forEach { share ->
                        Text("${viewModel.displayName(share.userId)} → ${viewModel.displayName(expense.paidBy)} ${share.amount.wonText}", style = TMTheme.type.footnote, color = colors.textPrimary)
                    }
                    Text("실제로 보낼 금액은 모든 경비를 합쳐 계산한 정산 결과를 확인해 주세요.", style = TMTheme.type.caption, color = colors.textTertiary)
                }
            }
        }
    }
}
