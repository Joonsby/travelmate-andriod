package com.joonsby.travelmate.feature.trips.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.SwipeAction
import com.joonsby.travelmate.core.designsystem.SwipeActionsRow
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSectionHeader
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.model.Expense
import com.joonsby.travelmate.core.model.ExpenseCategory
import com.joonsby.travelmate.core.model.ExpenseDayGroup
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.core.model.wonText
import com.joonsby.travelmate.feature.trips.RoutePalette
import com.joonsby.travelmate.feature.trips.list.longPressable
import com.joonsby.travelmate.feature.trips.shareText
import kotlinx.coroutines.launch

/** 경비 분류 아이콘 (iOS systemImage 와 같은 뜻) */
val ExpenseCategory.icon: ImageVector
    get() = when (this) {
        ExpenseCategory.Food -> Icons.Rounded.Restaurant
        ExpenseCategory.Transport -> Icons.Rounded.DirectionsCar
        ExpenseCategory.Lodging -> Icons.Rounded.Bed
        ExpenseCategory.Activity -> Icons.Rounded.ConfirmationNumber
        ExpenseCategory.Shopping -> Icons.Rounded.ShoppingBag
        ExpenseCategory.Etc -> Icons.Rounded.MoreHoriz
    }

/**
 * 경비 탭 (iOS ExpensesTab): 지출 내역(날짜별 묶음), 경비 추가. 줄을 누르면 상세, 왼쪽으로 밀면 공유·수정·삭제.
 * 정산 결과 카드는 정산 단계에서 위에 붙인다.
 */
@Composable
fun ExpensesTab(viewModel: TripDetailViewModel, onAdd: () -> Unit, onEdit: (Expense) -> Unit, onOpen: (Expense) -> Unit, adding: Boolean, onOpenSettlement: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var openRowId by remember { mutableStateOf<String?>(null) }
    var toDelete by remember { mutableStateOf<Expense?>(null) }
    val colors = TMTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.lg)) {
        com.joonsby.travelmate.feature.trips.settlement.SettlementCard(viewModel, onOpenDetail = onOpenSettlement, onShare = { viewModel.shareSettlement() })
        Row(verticalAlignment = Alignment.CenterVertically) {
            TMSectionHeader("지출 내역", Modifier.weight(1f), count = viewModel.expenses.size)
            // 옅은 바탕 버튼은 배경에 묻혀 테두리 버튼으로
            Row(
                Modifier.heightIn(min = 38.dp).clip(RoundedCornerShape(12.dp)).background(colors.surface)
                    .border(1.2.dp, colors.brand.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .clickable(enabled = !adding, role = Role.Button, onClick = onAdd).padding(horizontal = TMSpacing.md),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.Add, null, tint = colors.brand, modifier = Modifier.size(18.dp))
                Text("경비 추가", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.brand, maxLines = 1)
            }
        }
        val groups = viewModel.expenseGroups
        when {
            viewModel.expenses.isEmpty() -> TMEmptyState(
                Icons.Rounded.Payments, "아직 지출이 없어요", "함께 쓴 돈을 기록하면\n누가 얼마를 보내야 하는지 계산해 드려요.",
                modifier = Modifier.fillMaxWidth().tmCard(),
            )
            groups != null -> groups.forEach { group ->
                Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                    ExpenseDayHeader(group)
                    ExpenseCard(viewModel, group.expenses, false, openRowId, { openRowId = it }, onEdit, onOpen, { toDelete = it }) { viewModel.share(it) }
                }
            }
            else -> ExpenseCard(viewModel, viewModel.expenses, true, openRowId, { openRowId = it }, onEdit, onOpen, { toDelete = it }) { viewModel.share(it) }
        }
    }
    toDelete?.let { expense ->
        TMAlert(
            "경비를 삭제할까요?", "‘${expense.title}’ ${expense.amount.wonText}이 정산에서 빠져요.", "삭제",
            onConfirm = { scope.launch { viewModel.deleteExpense(expense) } }, onDismiss = { toDelete = null }, destructive = true,
        )
    }
}

/** 지출 내역 날짜 묶음의 머리글: "● 1일차 11/5 (목) ······ 54,000원" */
@Composable
private fun ExpenseDayHeader(group: ExpenseDayGroup) {
    val colors = TMTheme.colors
    Row(Modifier.padding(horizontal = TMSpacing.xxs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        val index = group.dayIndex
        if (index != null) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(RoutePalette.color(index)))
            Text("${index + 1}일차", style = TMTheme.type.headline, color = colors.textPrimary)
        } else if (group.date == null) {
            Text("날짜 없음", style = TMTheme.type.headline, color = colors.textSecondary)
        }
        group.date?.let {
            Text(
                TripDates.dayLabel(it), style = if (index == null) TMTheme.type.headline else TMTheme.type.subheadline,
                color = if (index == null) colors.textPrimary else colors.textSecondary, maxLines = 1,
            )
        }
        Box(Modifier.weight(1f))
        Text(group.total.wonText, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary, maxLines = 1)
    }
}

/** 경비 카드: 줄마다 왼쪽으로 밀면 공유·수정·삭제 버튼이 나온다. (길게 눌러도 같은 메뉴) */
@Composable
private fun ExpenseCard(
    viewModel: TripDetailViewModel, expenses: List<Expense>, showsDate: Boolean,
    openRowId: String?, onOpenRowChange: (String?) -> Unit,
    onEdit: (Expense) -> Unit, onOpen: (Expense) -> Unit, onDelete: (Expense) -> Unit, onShare: (Expense) -> Unit,
) {
    val colors = TMTheme.colors
    val shape = RoundedCornerShape(TMRadius.lg)
    Column(
        Modifier.fillMaxWidth().tmShadow(shape).clip(shape).background(colors.surface)
            .border(0.5.dp, colors.border.copy(alpha = 0.6f), shape).padding(vertical = TMSpacing.xs),
    ) {
        expenses.forEachIndexed { index, expense ->
            val canEdit = viewModel.canEdit(expense)
            val canDelete = viewModel.canDelete(expense)
            SwipeActionsRow(
                expense.id, openRowId, onOpenRowChange,
                listOfNotNull(
                    SwipeAction("공유", Icons.Rounded.Share, colors.brandSecondary) { onShare(expense) },
                    if (canEdit) SwipeAction("수정", Icons.Rounded.Edit, colors.brand) { onEdit(expense) } else null,
                    if (canDelete) SwipeAction("삭제", Icons.Rounded.Delete, colors.danger) { onDelete(expense) } else null,
                ),
            ) {
                var menuOpen by remember { mutableStateOf(false) }
                val haptics = LocalHapticFeedback.current
                Box(
                    Modifier.fillMaxWidth().background(colors.surface).longPressable(
                        onClick = { if (openRowId != null) onOpenRowChange(null) else onOpen(expense) },
                        onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuOpen = true },
                    ).padding(horizontal = TMSpacing.md),
                ) {
                    ExpenseRow(expense, viewModel.displayName(expense.paidBy), showsDate)
                    TMDropdownMenu(
                        menuOpen, { menuOpen = false },
                        listOfNotNull(
                            TMMenuItem("상세 보기", Icons.Rounded.Subject) { onOpen(expense) },
                            TMMenuItem("공유", Icons.Rounded.Share) { onShare(expense) },
                            if (canEdit) TMMenuItem("수정", Icons.Rounded.Edit) { onEdit(expense) } else null,
                            if (canDelete) TMMenuItem("삭제", Icons.Rounded.Delete, destructive = true) { onDelete(expense) } else null,
                        ),
                    )
                }
            }
            if (index < expenses.lastIndex) HorizontalDivider(Modifier.padding(start = 52.dp + TMSpacing.md), color = colors.border)
        }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, payer: String, showsDate: Boolean) {
    val colors = TMTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = TMSpacing.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(colors.brand.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(expense.expenseCategory.icon, null, tint = colors.brand, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(expense.title, style = TMTheme.type.headline, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val day = if (showsDate) expense.spentOn?.let { d -> TripDates.parse(d)?.let { "${it.monthValue}/${it.dayOfMonth}" } } else null
            Text(
                listOfNotNull(day, "$payer 결제", "${expense.shares.size}명 참여").joinToString(" · "),
                style = TMTheme.type.footnote, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        // 금액은 늘 다 보이게 (제목이 대신 줄어든다)
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val original = expense.originalText
            if (original != null) {
                Text(original, style = TMTheme.type.headline, color = colors.textPrimary, maxLines = 1)
                Text("약 ${expense.amount.wonText}", style = TMTheme.type.caption, color = colors.textSecondary, maxLines = 1)
            } else {
                Text(expense.amount.wonText, style = TMTheme.type.headline, color = colors.textPrimary, maxLines = 1)
            }
        }
    }
}
