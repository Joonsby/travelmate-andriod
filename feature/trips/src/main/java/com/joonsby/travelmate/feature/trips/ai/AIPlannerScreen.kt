package com.joonsby.travelmate.feature.trips.ai

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMNotice
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSegment
import com.joonsby.travelmate.core.designsystem.TMSegmentedControl
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTextField
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.model.AIDraftItem
import com.joonsby.travelmate.core.model.AIPlannerTimeline
import com.joonsby.travelmate.core.model.AIUsage
import com.joonsby.travelmate.core.model.ItineraryItem
import com.joonsby.travelmate.core.model.RemovedAIItem
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.feature.trips.LocalTripsEnvironment
import com.joonsby.travelmate.feature.trips.detail.TripDetailViewModel
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant

/**
 * AI로 일정 짜기 (iOS AIPlannerView). 동의하기 전에는 동의 안내만 보여 준다.
 * 만들거나 추가하는 동안에는 뒤로 갈 수 없다. initialDays 가 있으면 그 날만 골라 둔다.
 */
@Composable
fun AIPlannerScreen(viewModel: TripDetailViewModel, initialDays: List<String>?, onBack: () -> Unit) {
    val consent by viewModel.aiConsent.collectAsState()
    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        when (consent) {
            null -> Unit
            false -> {
                TMTopBar("AI 기능 동의", onBack = onBack)
                AIConsentContent(onAgree = { viewModel.grantAIConsent() }, onDecline = onBack, modifier = Modifier.weight(1f))
            }
            true -> AIPlanner(viewModel, initialDays, onBack)
        }
    }
}

@Composable
private fun AIPlanner(viewModel: TripDetailViewModel, initialDays: List<String>?, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val repository = LocalTripsEnvironment.current.repository
    val state = remember { AIPlannerState(viewModel, repository, scope, initialDays) }
    LaunchedEffect(Unit) { state.start() }
    val locked = state.isGenerating || state.isSaving
    BackHandler(locked) {}

    TMTopBar("AI로 일정 짜기", onBack = if (locked) null else onBack)
    AnimatedContent(state.isGenerating, Modifier.fillMaxSize(), transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) }, label = "ai") { generating ->
        if (generating) {
            AIGeneratingView(state.generatingTitle, state.fillsGaps)
        } else {
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 640.dp)
                        .fillMaxWidth().padding(horizontal = TMSpacing.screen, vertical = TMSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
                ) {
                    if (state.draft != null) Preview(viewModel, state) else Form(viewModel, state)
                    state.errorMessage?.let { TMBanner(TMBannerStyle.Error, it) }
                }
                BottomBar(viewModel, state, onDone = onBack)
            }
        }
    }
    if (state.droppedOnSave.isNotEmpty()) {
        TMNotice("일정 ${state.droppedOnSave.size}개는 넣지 않았어요", "여행지에서 너무 멀어요.\n" + state.droppedOnSave.joinToString("\n")) {
            state.droppedOnSave = emptyList()
            if (state.savedWithDrops) onBack()
        }
    }
}

// 취향 입력

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Form(viewModel: TripDetailViewModel, state: AIPlannerState) {
    val colors = TMTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(TMRadius.md)).background(colors.brandGradient), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = colors.onBrand, modifier = Modifier.size(26.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("${viewModel.trip.destination} · ${viewModel.days.size}일", style = TMTheme.type.headline, color = colors.textPrimary)
            Text(
                if (viewModel.items.isEmpty()) "취향을 고르면 날짜별 일정을 만들어 드려요. 저장 전에 확인하고 고를 수 있어요."
                else "내 일정은 그대로 두고, 고른 날의 빈 시간만 채워 드려요. 저장 전에 확인하고 고를 수 있어요.",
                style = TMTheme.type.footnote, color = colors.textSecondary,
            )
        }
    }

    // 채울 날
    Column(Modifier.fillMaxWidth().tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("채울 날", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary, modifier = Modifier.weight(1f))
            val allChosen = state.targetDays.size == viewModel.days.size
            TMTextButton(if (allChosen) "모두 해제" else "모두 선택", { state.targetDays = if (allChosen) emptySet() else viewModel.days.toSet() }, bold = true)
        }
        viewModel.days.forEachIndexed { index, day ->
            val isOn = day in state.targetDays
            val count = viewModel.items(day).size
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.sm)).background(if (isOn) colors.brand else colors.surfaceMuted)
                    .clickable(role = Role.Checkbox) { state.targetDays = if (isOn) state.targetDays - day else state.targetDays + day }
                    .semantics { selected = isOn }
                    .padding(horizontal = TMSpacing.md, vertical = TMSpacing.sm),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
            ) {
                val tint = if (isOn) colors.onBrand else colors.textPrimary
                Text("${index + 1}일차", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.Bold), color = tint)
                Text(TripDates.dayLabel(day), style = TMTheme.type.subheadline, color = tint, modifier = Modifier.weight(1f))
                Text(if (count > 0) "내 일정 ${count}개" else "비어 있음", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = tint.copy(alpha = 0.8f))
                Icon(if (isOn) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = tint, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            when {
                state.chosenDays.isEmpty() -> "AI가 채울 날을 하나 이상 골라 주세요."
                state.fillsGaps -> "고른 날의 내 일정 ${state.myItemCount}개는 그대로 두고, 그 사이 빈 시간을 채워요."
                else -> "고른 날은 아직 비어 있어서 일정을 새로 짜요."
            },
            style = TMTheme.type.caption, color = if (state.chosenDays.isEmpty()) colors.danger else colors.textTertiary,
        )
    }

    // 밀도·관심사
    Column(Modifier.fillMaxWidth().tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Text("일정 밀도", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
        val paces = AIPlannerState.Pace.entries
        TMSegmentedControl(paces.map { TMSegment(it.title) }, paces.indexOf(state.pace), { state.pace = paces[it] })
        Text("관심사", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary, modifier = Modifier.padding(top = TMSpacing.xs))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs), verticalArrangement = Arrangement.spacedBy(TMSpacing.xs), maxItemsInEachRow = 3) {
            AIPlannerState.INTERESTS.forEach { interest ->
                val isOn = interest in state.interests
                Box(
                    Modifier.weight(1f).heightIn(min = 38.dp).clip(RoundedCornerShape(TMRadius.sm)).background(if (isOn) colors.brand else colors.surfaceMuted)
                        .clickable(role = Role.Checkbox) { state.interests = if (isOn) state.interests - interest else state.interests + interest }
                        .semantics { selected = isOn },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(interest, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = if (isOn) colors.onBrand else colors.textPrimary, maxLines = 1)
                }
            }
        }
    }

    Column(Modifier.fillMaxWidth().tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
        TMTextField("꼭 가고 싶은 곳 (선택)", state.mustVisit, { state.mustVisit = it.take(200) }, placeholder = "예: 우도, 성산일출봉", icon = Icons.Rounded.StarOutline)
        TMTextField("요청 사항 (선택)", state.notes, { state.notes = it.take(300) }, placeholder = "예: 렌터카 이동, 아침 일찍은 싫어요", icon = Icons.Rounded.ChatBubbleOutline)
    }
}

// 미리보기

@Composable
private fun Preview(viewModel: TripDetailViewModel, state: AIPlannerState) {
    val draft = state.draft ?: return
    val colors = TMTheme.colors
    // 여러 안을 만들었으면 1안·2안… 중에서 골라 본다.
    if (state.optionCount > 1) {
        TMSegmentedControl((0 until state.optionCount).map { TMSegment("${it + 1}안") }, state.optionIndex ?: 0, state::switchTo)
    }
    Column(Modifier.fillMaxWidth().tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = colors.brand, modifier = Modifier.size(14.dp))
            Text("AI 추천 일정", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.Bold), color = colors.brand)
        }
        state.resumedAt?.let { Text(madeAtText(it), style = TMTheme.type.caption, color = colors.textTertiary) }
        Text(draft.summary.ifEmpty { "추천 일정을 만들었어요." }, style = TMTheme.type.callout, color = colors.textPrimary)
        Text(
            if (state.draftDays.any { viewModel.items(it).isNotEmpty() }) "자물쇠가 붙은 회색 일정은 내 일정이라 그대로 둬요. 추가할 AI 제안을 고르세요."
            else "추가할 일정을 고르세요.",
            style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary,
        )
        Text(
            if (draft.items.any { it.placePending == true }) "처음 보는 장소는 추가할 때 Google 지도에서 위치를 찾아요. 찾지 못한 곳은 지도 위치 없이 넣어요."
            else "장소는 Google 지도에서 찾아 위치를 붙이고, 찾지 못한 곳은 지도 위치 없이 넣어요.",
            style = TMTheme.type.footnote, color = colors.textSecondary,
        )
        if (state.isResolving) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                CircularProgressIndicator(Modifier.size(14.dp), color = colors.brand, strokeWidth = 1.5.dp)
                Text("장소 위치를 찾는 중…", style = TMTheme.type.footnote, color = colors.textSecondary)
            }
        }
    }
    draft.removed?.takeIf { it.isNotEmpty() }?.let { RemovedCard(viewModel, it) }
    viewModel.days.forEachIndexed { dayIndex, day ->
        val suggestions = draft.items.withIndex().filter { it.value.dayDate == day }.map { it.index to it.value }
        // 채우려고 고른 날은 AI 제안이 없어도 보여 준다.
        if (day in state.draftDays || suggestions.isNotEmpty()) {
            DaySection(viewModel, state, dayIndex, day, AIPlannerTimeline.rows(viewModel.items(day), suggestions))
        }
    }
}

private fun madeAtText(iso: String): String {
    val made = TripDates.parseInstant(iso) ?: return "방금 만든 일정이에요"
    val minutes = Duration.between(made, Instant.now()).toMinutes()
    return when {
        minutes < 1 -> "방금 만든 일정이에요"
        minutes < 60 -> "${minutes}분 전에 만든 일정이에요"
        minutes < 60 * 24 -> "${minutes / 60}시간 전에 만든 일정이에요"
        minutes < 60 * 24 * 7 -> "${minutes / (60 * 24)}일 전에 만든 일정이에요"
        else -> "${minutes / (60 * 24 * 7)}주 전에 만든 일정이에요"
    }
}

/** 하루 시간표: 내 일정(고정)과 AI 제안을 시간 순으로 섞어 어디에 끼워지는지 보여 준다. */
@Composable
private fun DaySection(viewModel: TripDetailViewModel, state: AIPlannerState, dayIndex: Int, day: String, rows: List<AIPlannerTimeline.Row>) {
    val colors = TMTheme.colors
    val suggestionCount = rows.count { it is AIPlannerTimeline.Row.Suggestion }
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${dayIndex + 1}일차 · ${TripDates.dayLabel(day)}", style = TMTheme.type.titleSmall, color = colors.textPrimary, modifier = Modifier.weight(1f))
            Text(
                if (suggestionCount > 0) "AI 제안 ${suggestionCount}개" else "AI 제안 없음",
                style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = if (suggestionCount > 0) colors.brand else colors.textTertiary,
            )
        }
        if (rows.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().tmCard()) {
                rows.forEachIndexed { i, row ->
                    when (row) {
                        is AIPlannerTimeline.Row.Mine -> MineRow(row.item)
                        is AIPlannerTimeline.Row.Suggestion -> DraftRow(state, row.index, row.item)
                    }
                    if (i < rows.lastIndex) HorizontalDivider(Modifier.padding(start = 40.dp), color = colors.border)
                }
            }
        }
        if (suggestionCount == 0) {
            Text(
                if (rows.isEmpty()) "이 날에 넣을 만한 일정을 찾지 못했어요."
                else "이 날은 내 일정으로 이미 충분해서 더 넣지 않았어요. 더 넣고 싶으면 '알차게'로 다시 만들어 보세요.",
                style = TMTheme.type.caption, color = colors.textTertiary,
            )
        }
    }
}

/** 내 일정 (고정): 자물쇠와 흐린 글씨. 고를 수 없고 그대로 둔다. */
@Composable
private fun MineRow(item: ItineraryItem) {
    val colors = TMTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = TMSpacing.sm), horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Icon(Icons.Rounded.Lock, null, tint = colors.textTertiary, modifier = Modifier.padding(top = 2.dp).size(16.dp).widthIn(min = 24.dp))
        Text(item.startTime ?: "—", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.textTertiary, modifier = Modifier.widthIn(min = 40.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Text(item.title, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
                Text(
                    "내 일정", style = TMTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = colors.textTertiary,
                    modifier = Modifier.clip(CircleShape).background(colors.surfaceMuted).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            item.placeName?.let { PlaceLine(it, colors.textTertiary, colors.textTertiary) }
        }
    }
}

@Composable
private fun PlaceLine(name: String, iconTint: androidx.compose.ui.graphics.Color, textColor: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Rounded.Place, null, tint = iconTint, modifier = Modifier.size(14.dp))
        Text(name, style = TMTheme.type.caption, color = textColor)
    }
}

/** AI 제안 한 줄: 누르면 추가할 일정으로 고르거나 뺀다. 같은 시간에 내 일정이 있으면 고를 수 없다. */
@Composable
private fun DraftRow(state: AIPlannerState, index: Int, item: AIDraftItem) {
    val colors = TMTheme.colors
    val conflict = state.conflict(item)
    val isOn = index in state.selected
    val found = state.places[index] != null
    Row(
        Modifier.fillMaxWidth().alpha(if (conflict == null) 1f else 0.5f)
            .clickable(enabled = conflict == null, role = Role.Checkbox) { state.toggle(index) }
            .semantics { selected = isOn }
            .padding(vertical = TMSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Icon(
            if (isOn) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
            tint = if (isOn) colors.brand else colors.textTertiary, modifier = Modifier.size(24.dp),
        )
        Text(item.startTime ?: "—", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.brand, modifier = Modifier.padding(top = 2.dp).widthIn(min = 40.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.title, style = TMTheme.type.headline, color = colors.textPrimary)
            item.placeName?.let { name ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Place, null, tint = if (found) colors.highlight else colors.textTertiary, modifier = Modifier.size(14.dp))
                    Text(name, style = TMTheme.type.subheadline, color = colors.textSecondary)
                }
                if (!found && item.placePending == true) Text("추가할 때 위치를 찾아요", style = TMTheme.type.caption, color = colors.textTertiary)
                else if (!found && !state.isResolving) Text("위치 확인 필요", style = TMTheme.type.caption, color = colors.textTertiary)
            }
            item.memo?.let { Text(it, style = TMTheme.type.footnote, color = colors.textTertiary) }
            conflict?.let { Text("이미 '${it.title}' 일정이 같은 시간에 있어 뺐어요.", style = TMTheme.type.caption, color = colors.danger) }
        }
    }
}

/** 동선이 너무 먼 곳이라 서버가 뺀 일정 (예: 오사카 여행에 삿포로) */
@Composable
private fun RemovedCard(viewModel: TripDetailViewModel, removed: List<RemovedAIItem>) {
    val colors = TMTheme.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.md)).background(colors.highlight.copy(alpha = 0.08f)).padding(TMSpacing.md),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.RemoveCircleOutline, null, tint = colors.highlight, modifier = Modifier.size(16.dp))
            Text("일정 ${removed.size}개는 넣지 않았어요", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.highlight)
        }
        removed.forEach { item ->
            val dayNumber = viewModel.days.indexOf(item.dayDate).coerceAtLeast(0) + 1
            val place = item.placeName?.takeIf { it != item.title }?.let { " ($it)" }.orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("${dayNumber}일차 · ${item.title}$place", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                Text(item.reason, style = TMTheme.type.caption, color = colors.textSecondary)
            }
        }
        Text("가고 싶은 곳이라면 일정에 직접 추가하거나, 요청 사항에 적어 다시 만들어 보세요.", style = TMTheme.type.caption, color = colors.textTertiary)
    }
}

// 아래쪽 버튼

@Composable
private fun BottomBar(viewModel: TripDetailViewModel, state: AIPlannerState, onDone: () -> Unit) {
    val colors = TMTheme.colors
    Column(
        Modifier.fillMaxWidth().background(colors.surface).navigationBarsPadding().padding(horizontal = TMSpacing.screen, vertical = TMSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        if (state.draft == null) {
            // 내 횟수와 이 여행 횟수(멤버끼리 함께) 중 더 적게 남은 쪽을 보여 준다.
            viewModel.ai.itineraryUsageForDisplay?.let { (usage, isTrip) ->
                if (usage.remaining == 0) {
                    Text(
                        if (isTrip) "이 여행은 오늘 AI 일정 만들기를 멤버와 함께 ${usage.limit}회 모두 썼어요. 자정이 지나면 다시 쓸 수 있어요."
                        else "오늘 AI 일정 만들기를 모두 썼어요. 자정이 지나면 다시 ${usage.limit}회를 쓸 수 있어요.",
                        style = TMTheme.type.footnote, color = colors.danger, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AIUsageLabel(usage, if (isTrip) "이 여행 AI 일정" else "AI 일정")
                        Text(
                            if (isTrip) "일정에 추가할 때 1회 차감 · 멤버와 함께 쓰는 횟수예요" else "일정에 추가할 때 1회 차감 · 다시 만들기는 횟수를 쓰지 않아요",
                            style = TMTheme.type.caption, color = colors.textTertiary,
                        )
                    }
                }
            }
            if (state.optionCount > 0) {
                TMButton(
                    if (state.optionCount == 1) "만들어 둔 일정 다시 보기" else "만들어 둔 일정 다시 보기 (${state.optionCount}개)",
                    state::showLastOption, kind = TMButtonKind.Secondary, icon = Icons.AutoMirrored.Rounded.Undo,
                )
            }
            TMButton(
                if (state.fillsGaps) "AI로 빈 시간 채우기" else "AI 일정 만들기", state::generate, icon = Icons.Rounded.AutoAwesome,
                enabled = !state.isGenerating && state.chosenDays.isNotEmpty() && viewModel.ai.itineraryUsageForDisplay?.first?.remaining != 0,
            )
        } else {
            TMButton(
                when {
                    state.isCheckingPlaces -> "장소 위치를 찾는 중…"
                    state.isSaving -> "추가하는 중…"
                    else -> "선택한 일정 ${state.selected.size}개 추가"
                },
                { state.save(onDone) }, loading = state.isSaving,
                enabled = state.selected.isNotEmpty() && !state.isSaving && !state.isResolving,
            )
            TMButton("취향 바꿔서 다시 만들기", state::backToForm, kind = TMButtonKind.Secondary, enabled = !state.isSaving)
        }
    }
}

/** "오늘 남은 AI 추천 8/10회". 얼마 남지 않으면 주황, 다 쓰면 빨강 */
@Composable
fun AIUsageLabel(usage: AIUsage, name: String) {
    val colors = TMTheme.colors
    val tint = when {
        usage.remaining == 0 -> colors.danger
        usage.remaining <= maxOf(1, usage.limit / 5) -> colors.highlight
        else -> colors.textSecondary
    }
    Text("오늘 남은 $name ${usage.remaining}/${usage.limit}회", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = tint, maxLines = 1)
}

/** AI 가 일정을 만드는 동안의 화면: 반짝이는 표시와 지금 하는 일(3초마다 바뀜) */
@Composable
private fun AIGeneratingView(title: String, fillsGaps: Boolean) {
    val colors = TMTheme.colors
    val steps = listOf(
        if (fillsGaps) "내 일정과 빈 시간을 살펴보는 중" else "여행지와 날짜를 살펴보는 중",
        "취향에 맞는 장소를 고르는 중", "하루 동선을 맞추는 중", "식사·휴식 시간을 넣는 중", "시간표를 다듬는 중",
    )
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (step < steps.lastIndex) {
            delay(3_000)
            step++
        }
    }
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(1_200), RepeatMode.Reverse), label = "pulse")
    Column(
        Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = TMSpacing.screen),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
    ) {
        Spacer(Modifier.weight(1f))
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(150.dp).scale(pulse).clip(CircleShape).background(colors.brand.copy(alpha = 0.12f)))
            Box(Modifier.size(96.dp).clip(CircleShape).background(colors.brandGradient), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = colors.onBrand, modifier = Modifier.size(40.dp))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            Text(title, style = TMTheme.type.titleSmall, color = colors.textPrimary, textAlign = TextAlign.Center)
            Text("${steps[step]}…", style = TMTheme.type.subheadline, color = colors.brand)
        }
        CircularProgressIndicator(Modifier.size(24.dp), color = colors.brand, strokeWidth = 2.dp)
        Spacer(Modifier.weight(1f))
        Text(
            "1분 넘게 걸릴 수 있어요.\n다 만들 때까지 이 화면을 나갈 수 없어요. 끝나면 바로 결과를 보여 드릴게요.",
            style = TMTheme.type.footnote, color = colors.textTertiary, textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = TMSpacing.xl),
        )
    }
}
