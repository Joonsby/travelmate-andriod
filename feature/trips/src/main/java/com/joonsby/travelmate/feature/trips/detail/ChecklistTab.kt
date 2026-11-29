package com.joonsby.travelmate.feature.trips.detail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.PersonAddAlt
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.SwipeAction
import com.joonsby.travelmate.core.designsystem.SwipeActionsRow
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMClearTextButton
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTextField
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.designsystem.tmTap
import com.joonsby.travelmate.core.model.ChecklistItem
import com.joonsby.travelmate.core.model.ChecklistKind
import kotlinx.coroutines.launch

private val ChecklistKind.icon get() = if (this == ChecklistKind.Packing) Icons.Rounded.Luggage else Icons.Rounded.Checklist

/** 준비 탭: 멤버와 함께 쓰는 준비물·할 일. 줄을 누르면 체크, 오른쪽에서 담당자, 왼쪽으로 밀어 이름 수정·삭제 */
@Composable
fun ChecklistTab(viewModel: TripDetailViewModel) {
    var openRowId by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<ChecklistItem?>(null) }
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.lg)) {
        if (viewModel.checklistError != null && viewModel.checklist.isEmpty()) {
            TMBanner(TMBannerStyle.Error, viewModel.checklistError.orEmpty(), actionTitle = "다시 시도", onAction = { scope.launch { viewModel.loadChecklist() } })
        }
        if (viewModel.isPastTrip) PastTripNotice()
        ProgressCard(viewModel.checklistDoneCount, viewModel.checklist.size, ChecklistKind.entries.map { kind -> kind to viewModel.checklist(kind).count { !it.done } })
        ChecklistKind.entries.forEach { kind ->
            ChecklistSection(viewModel, kind, openRowId, { openRowId = it }) { renaming = it }
        }
    }
    renaming?.let { item ->
        var text by remember(item.id) { mutableStateOf(item.title) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            containerColor = TMTheme.colors.surface,
            title = { Text("이름 바꾸기", style = TMTheme.type.headline, color = TMTheme.colors.textPrimary) },
            text = { TMTextField("", text, { text = it }, placeholder = "항목 이름") },
            confirmButton = { TMTextButton("저장", { viewModel.rename(item, text); renaming = null }, bold = true) },
            dismissButton = { TMTextButton("취소", { renaming = null }) },
        )
    }
}

/** 맨 위 진행률: "6/8 완료" + 막대 + 종류별 남은 개수 */
@Composable
private fun ProgressCard(done: Int, total: Int, remaining: List<Pair<ChecklistKind, Int>>) {
    val colors = TMTheme.colors
    val finished = total > 0 && done == total
    val ratio by animateFloatAsState(if (total == 0) 0f else done.toFloat() / total, label = "progress")
    Column(Modifier.tmCard().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (finished) "준비 끝! 즐거운 여행 되세요" else "여행 준비", style = TMTheme.type.headline, color = colors.textPrimary, modifier = Modifier.weight(1f))
            Text("$done/$total 완료", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = if (finished) colors.success else colors.brand)
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(colors.surfaceMuted)) {
            if (ratio > 0f) {
                Box(
                    Modifier.fillMaxWidth(ratio).fillMaxHeight().clip(CircleShape)
                        .then(if (finished) Modifier.background(colors.success) else Modifier.background(colors.brandGradient)),
                )
            }
        }
        Text(
            if (total == 0) "챙길 물건과 할 일을 적어 두면 멤버와 함께 체크할 수 있어요."
            else remaining.joinToString(" · ") { (kind, count) -> "${kind.title} ${count}개 남음" },
            style = TMTheme.type.footnote, color = colors.textSecondary,
        )
    }
}

@Composable
private fun ChecklistSection(
    viewModel: TripDetailViewModel,
    kind: ChecklistKind,
    openRowId: String?,
    onOpenRowChange: (String?) -> Unit,
    onRename: (ChecklistItem) -> Unit,
) {
    val colors = TMTheme.colors
    val items = viewModel.checklist(kind)
    val scope = rememberCoroutineScope()
    val suggestions = remember(viewModel.checklist) {
        val all = if (kind == ChecklistKind.Packing) listOf("여권·신분증", "충전기·보조배터리", "상비약", "선크림", "세면도구", "우산", "잠옷", "멀티어댑터", "보조 가방")
        else listOf("숙소 예약 확인", "교통편 예매", "렌터카 예약", "맛집 예약", "여행자 보험", "환전", "날씨 확인")
        val existing = viewModel.checklist.filter { it.kind == kind }.map { it.title }.toSet()
        all.filterNot { it in existing }
    }
    val shape = RoundedCornerShape(TMRadius.lg)
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            Icon(kind.icon, null, tint = colors.textPrimary)
            Text(kind.title, style = TMTheme.type.titleSmall, color = colors.textPrimary)
            if (items.isNotEmpty()) Text("${items.count { it.done }}/${items.size}", style = TMTheme.type.subheadline, color = colors.textTertiary)
        }
        Column(Modifier.fillMaxWidth().tmShadow(shape).clip(shape).background(colors.surface).border(0.5.dp, colors.border.copy(alpha = 0.6f), shape)) {
            items.forEach { item ->
                if (viewModel.isPastTrip) {
                    // 끝난 여행: 무엇을 챙겼는지 보기만 한다.
                    ChecklistRow(viewModel, item, readOnly = true) {}
                } else {
                    SwipeActionsRow(
                        item.id, openRowId, onOpenRowChange,
                        listOf(
                            SwipeAction("이름 수정", Icons.Rounded.Edit, colors.brand) { onRename(item) },
                            SwipeAction("삭제", Icons.Rounded.Delete, colors.danger) { viewModel.deleteChecklistItem(item) },
                        ),
                        buttonSize = 36.dp,
                    ) {
                        ChecklistRow(viewModel, item) { if (openRowId != null) onOpenRowChange(null) else viewModel.toggle(item) }
                    }
                }
                if (item.id != items.lastOrNull()?.id || !viewModel.isPastTrip) HorizontalDivider(Modifier.padding(start = 52.dp), color = colors.border)
            }
            if (viewModel.isPastTrip) {
                if (items.isEmpty()) {
                    Text(
                        if (kind == ChecklistKind.Packing) "적어 둔 준비물이 없어요" else "적어 둔 할 일이 없어요",
                        style = TMTheme.type.subheadline, color = colors.textTertiary,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = TMSpacing.md, vertical = TMSpacing.md),
                    )
                }
            } else {
                AddRow(kind) { title -> scope.launch { viewModel.addChecklist(listOf(title), kind) } }
            }
        }
        if (suggestions.isNotEmpty() && !viewModel.isPastTrip) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                suggestions.forEach { title ->
                    Row(
                        Modifier.heightIn(min = 32.dp).clip(CircleShape).background(colors.brand.copy(alpha = 0.08f))
                            .clickable(onClickLabel = "$title ${kind.title}에 추가") { scope.launch { viewModel.addChecklist(listOf(title), kind) } }
                            .padding(horizontal = TMSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = colors.brand, modifier = Modifier.size(14.dp))
                        Text(title, style = TMTheme.type.footnote.copy(fontWeight = FontWeight.Medium), color = colors.brand)
                    }
                }
            }
        }
    }
}

/** 맨 아래 바로 입력해 추가하는 칸. 완료를 누르면 추가되고 이어서 입력할 수 있다. */
@Composable
private fun AddRow(kind: ChecklistKind, onAdd: (String) -> Unit) {
    val colors = TMTheme.colors
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    fun add() {
        val title = text.trim()
        text = ""
        if (title.isNotEmpty()) onAdd(title)
        focus.requestFocus()
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = TMSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Icon(Icons.Rounded.AddCircle, null, tint = colors.brand, modifier = Modifier.width(28.dp))
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) Text(if (kind == ChecklistKind.Packing) "준비물 추가 (예: 여권)" else "할 일 추가 (예: 숙소 예약 확인)", style = TMTheme.type.body, color = colors.textTertiary)
            BasicTextField(
                text, { text = it }, Modifier.fillMaxWidth().focusRequester(focus),
                textStyle = TMTheme.type.body.copy(color = colors.textPrimary), singleLine = true,
                cursorBrush = SolidColor(colors.brand),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
            )
        }
        if (text.isNotEmpty()) TMClearTextButton(onClick = { text = "" })
        if (text.isNotBlank()) TMTextButton("추가", ::add, bold = true)
    }
}

/** 체크리스트 한 줄: 체크 표시, 이름, 담당자 */
@Composable
private fun ChecklistRow(viewModel: TripDetailViewModel, item: ChecklistItem, readOnly: Boolean = false, onToggle: () -> Unit) {
    val colors = TMTheme.colors
    Row(
        Modifier.fillMaxWidth().background(colors.surface).heightIn(min = 52.dp).padding(horizontal = TMSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Row(
            Modifier.weight(1f).tmTap(enabled = !readOnly, onClick = onToggle).padding(vertical = TMSpacing.xs)
                .semantics(mergeDescendants = true) { stateDescription = if (item.done) "완료" else "안 함" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            Icon(
                if (item.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                tint = if (item.done) colors.success else colors.textTertiary, modifier = Modifier.width(28.dp),
            )
            Text(
                item.title, style = TMTheme.type.body.copy(textDecoration = if (item.done) TextDecoration.LineThrough else null),
                color = if (item.done) colors.textTertiary else colors.textPrimary, modifier = Modifier.weight(1f),
            )
        }
        // 보기만 할 때는 담당자가 있을 때만 보여 준다.
        if (!readOnly || item.assigneeId != null) AssigneeMenu(viewModel, item, readOnly)
    }
}

/** 담당자 고르기. 담당이 없으면 흐린 사람 아이콘 */
@Composable
private fun AssigneeMenu(viewModel: TripDetailViewModel, item: ChecklistItem, readOnly: Boolean) {
    val colors = TMTheme.colors
    var open by remember { mutableStateOf(false) }
    val assignee = viewModel.member(item.assigneeId)
    Box {
        val label = if (item.assigneeId == null) "담당자 정하기" else "담당 ${viewModel.displayName(item.assigneeId)}"
        if (assignee != null) {
            Row(
                Modifier.heightIn(min = 30.dp).clip(CircleShape).background(colors.surfaceMuted)
                    .clickable(enabled = !readOnly) { open = true }.semantics(mergeDescendants = true) { contentDescription = label }
                    .padding(start = 3.dp, end = TMSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TMAvatar(assignee.nickname, imageUrl = assignee.profileImageUrl, size = 22.dp)
                Text(viewModel.displayName(assignee.id), style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary, maxLines = 1)
            }
        } else {
            Box(Modifier.size(36.dp).clip(CircleShape).clickable(enabled = !readOnly, onClickLabel = label) { open = true }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PersonAddAlt, label, tint = colors.textTertiary)
            }
        }
        TMDropdownMenu(
            open, { open = false },
            listOf(TMMenuItem("다 같이 (담당 없음)", if (item.assigneeId == null) Icons.Rounded.Check else Icons.Rounded.Groups) { viewModel.assign(item, null) }) +
                viewModel.members.map { member ->
                    TMMenuItem(viewModel.displayName(member.id), if (item.assigneeId == member.id) Icons.Rounded.Check else null) { viewModel.assign(item, member.id) }
                },
        )
    }
}
