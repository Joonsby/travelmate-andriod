package com.joonsby.travelmate.feature.trips.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.TripDates
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * 여행 기간을 한 번에 고르는 달력 시트 (iOS DateRangePickerSheet).
 * 가는 날을 누르고 오는 날을 누르면 그 사이가 이어져 칠해진다. 같은 날을 두 번 누르거나 오는 날을 고르지 않으면 당일치기.
 */
@Composable
fun DateRangePickerSheet(initialStart: LocalDate, initialEnd: LocalDate, onDismiss: () -> Unit, onDone: (LocalDate, LocalDate) -> Unit) {
    var start by remember { mutableStateOf<LocalDate?>(initialStart) }
    var end by remember { mutableStateOf<LocalDate?>(initialEnd) }
    val today = remember { LocalDate.now() }
    // 오늘(또는 이미 고른 가는 날) 달부터 18개월
    val months = remember {
        val base = YearMonth.from(minOf(today, initialStart))
        (0L until 18L).map { base.plusMonths(it) }
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = months.indexOf(YearMonth.from(initialStart)).coerceAtLeast(0))

    fun select(day: LocalDate) {
        val s = start
        if (s != null && (end == null || end == s)) {
            // 가는 날만 고른 상태: 뒤 날짜면 오는 날, 앞 날짜면 가는 날을 다시 고른다.
            if (day < s) { start = day; end = day } else end = day
        } else {
            start = day
            end = day
        }
    }

    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Full) {
        TMSheetHeader("여행 기간", trailing = "닫기" to onDismiss)
        Row(Modifier.fillMaxWidth().padding(horizontal = TMSpacing.screen, vertical = TMSpacing.xs)) {
            listOf("일", "월", "화", "수", "목", "금", "토").forEachIndexed { index, name ->
                Text(
                    name, style = TMTheme.type.caption, modifier = Modifier.weight(1f),
                    color = when (index) { 0 -> TMTheme.colors.danger; 6 -> TMTheme.colors.brand; else -> TMTheme.colors.textTertiary },
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        HorizontalDivider(color = TMTheme.colors.border)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = TMSpacing.screen, vertical = TMSpacing.md),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.xl),
        ) {
            items(months, key = { it.toString() }) { month ->
                MonthGrid(month, start, end, today, ::select)
            }
        }
        HorizontalDivider(color = TMTheme.colors.border)
        Column(
            Modifier.fillMaxWidth().background(TMTheme.colors.surface).navigationBarsPadding()
                .padding(start = TMSpacing.screen, end = TMSpacing.screen, top = TMSpacing.md, bottom = TMSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            val s = start
            val e = end
            if (s != null && e != null) {
                val nights = ChronoUnit.DAYS.between(s, e).toInt()
                Text(
                    if (nights == 0) "${label(s)} · 당일치기" else "${label(s)} – ${label(e)} · ${nights}박 ${nights + 1}일",
                    style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textPrimary,
                )
            }
            TMButton("이 기간으로 정하기", {
                if (s != null && e != null) {
                    onDone(s, e)
                    onDismiss()
                }
            }, enabled = s != null)
        }
    }
}

private fun label(date: LocalDate) = "${date.monthValue}월 ${date.dayOfMonth}일 (${TripDates.weekday(date)})"

@Composable
private fun MonthGrid(month: YearMonth, start: LocalDate?, end: LocalDate?, today: LocalDate, onSelect: (LocalDate) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Text("${month.year}년 ${month.monthValue}월", style = TMTheme.type.headline, color = TMTheme.colors.textPrimary, modifier = Modifier.padding(start = 4.dp))
        // 일요일 시작: 앞쪽 빈칸 수
        val leading = month.atDay(1).dayOfWeek.value % 7
        val cells: List<LocalDate?> = List(leading) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                week.forEach { day ->
                    Box(Modifier.weight(1f)) { if (day != null) DayCell(day, start, end, today, onSelect) else Spacer(Modifier.height(44.dp)) }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DayCell(day: LocalDate, start: LocalDate?, end: LocalDate?, today: LocalDate, onSelect: (LocalDate) -> Unit) {
    val colors = TMTheme.colors
    val isStart = day == start
    val isEnd = day == end
    val hasRange = start != null && end != null && start != end
    val inRange = start != null && end != null && end > start && day > start && day < end
    val band = colors.brand.copy(alpha = 0.12f)
    val textColor = when {
        isStart || isEnd -> colors.onBrand
        day < today -> colors.textTertiary.copy(alpha = 0.6f)
        day.dayOfWeek == DayOfWeek.SUNDAY -> colors.danger
        else -> colors.textPrimary
    }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 44.dp)
            .clickable(role = Role.Button) { onSelect(day) }
            .semantics {
                contentDescription = "${day.monthValue}월 ${day.dayOfMonth}일 ${TripDates.weekday(day)}요일"
                selected = isStart || isEnd
            },
        contentAlignment = Alignment.Center,
    ) {
        // 이어진 기간 띠 (가는 날은 오른쪽 절반, 오는 날은 왼쪽 절반)
        if (inRange) {
            Box(Modifier.matchParentSize().background(band))
        } else if (hasRange && (isStart || isEnd)) {
            Row(Modifier.matchParentSize()) {
                Box(Modifier.weight(1f).fillMaxSize().background(if (isEnd) band else Color.Transparent))
                Box(Modifier.weight(1f).fillMaxSize().background(if (isStart) band else Color.Transparent))
            }
        }
        if (isStart || isEnd) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(colors.brand))
        } else if (day == today) {
            Box(Modifier.size(42.dp).border(1.dp, colors.brand.copy(alpha = 0.5f), CircleShape))
        }
        Text(
            "${day.dayOfMonth}",
            style = TMTheme.type.callout.copy(fontWeight = if (isStart || isEnd) FontWeight.Bold else FontWeight.Medium),
            color = textColor,
        )
        if ((isStart || isEnd) && hasRange) {
            Text(
                if (isStart) "가는 날" else "오는 날",
                style = TMTheme.type.caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = colors.brand,
                modifier = Modifier.align(Alignment.BottomCenter).offset(y = 12.dp),
            )
        }
    }
}
