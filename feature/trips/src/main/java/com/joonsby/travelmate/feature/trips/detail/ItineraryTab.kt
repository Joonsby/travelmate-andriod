package com.joonsby.travelmate.feature.trips.detail

import com.joonsby.travelmate.feature.trips.ai.RecommendationMapSheet
import com.joonsby.travelmate.feature.trips.ai.RecommendationSheet
import com.joonsby.travelmate.feature.trips.ai.RecommendationPlaceHint
import com.joonsby.travelmate.feature.trips.ai.RecommendationRow
import com.joonsby.travelmate.core.designsystem.tmShadow
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.ItineraryItem
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.feature.trips.RouteNumberBadge
import com.joonsby.travelmate.feature.trips.RoutePalette
import com.joonsby.travelmate.feature.trips.googleMapsUrl
import com.joonsby.travelmate.feature.trips.list.SelectionHeader
import com.joonsby.travelmate.feature.trips.list.longPressable
import com.joonsby.travelmate.feature.trips.openUrl
import com.joonsby.travelmate.feature.trips.shareText

/** 일정 편집 대상: 새 일정(그날) 또는 기존 일정 */
sealed interface ItineraryEditTarget {
    data class New(val day: String) : ItineraryEditTarget
    data class Edit(val item: ItineraryItem) : ItineraryEditTarget
    /** 추천 장소로 새 일정 (기준 일정 뒤로) */
    data class Suggested(val base: ItineraryItem, val place: com.joonsby.travelmate.core.model.PlaceRecommendation) : ItineraryEditTarget
}

/** 일정 탭: 동선 지도 카드, 날짜별 타임라인, 일정 추가·수정·삭제, 여러 개 골라 삭제 */
@Composable
fun ItineraryTab(
    viewModel: TripDetailViewModel,
    isSelecting: Boolean,
    selectedIds: Set<String>,
    onSelectingChange: (Boolean) -> Unit,
    onSelectedChange: (Set<String>) -> Unit,
    onAddToCalendar: (ItineraryItem) -> Unit,
    /** AI로 일정 짜기 (null 이면 여행 전체) */
    onOpenAIPlanner: (List<String>?) -> Unit = {},
    /** 한 장으로 보기 */
    onOpenSummary: () -> Unit = {},
) {
    var editing by remember { mutableStateOf<ItineraryEditTarget?>(null) }
    var toDelete by remember { mutableStateOf<ItineraryItem?>(null) }
    /** AI 주변 추천 시트를 띄운 일정 (일차 색, 바로 보여 줄 장소) */
    var recommending by remember { mutableStateOf<Triple<ItineraryItem, Color, String?>?>(null) }
    /** 일정 장소와 AI 추천 장소를 지도로 보기 (일차 색, 일정표 번호) */
    var mapping by remember { mutableStateOf<Triple<ItineraryItem, Color, Int?>?>(null) }
    var mapDay by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    fun tap(item: ItineraryItem) {
        if (isSelecting) onSelectedChange(if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id)
        else if (!viewModel.isPastTrip) editing = ItineraryEditTarget.Edit(item)
    }

    fun menu(item: ItineraryItem): List<TMMenuItem> = buildList {
        // 끝난 여행은 공유만 (수정·삭제 없음)
        if (!viewModel.isPastTrip) {
            add(TMMenuItem("수정", Icons.Rounded.Edit) { editing = ItineraryEditTarget.Edit(item) })
            add(TMMenuItem("삭제", Icons.Rounded.Delete, destructive = true) { toDelete = item })
        }
        add(TMMenuItem("공유", Icons.Rounded.Share) { viewModel.share(item) })
        // 끝난 여행은 공유만 (수정·삭제·캘린더에 넣기 없음)
        if (!viewModel.isPastTrip) add(TMMenuItem("캘린더에 추가", Icons.Rounded.EditCalendar) { onAddToCalendar(item) })
    }

    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.lg)) {
        // 일정을 그림 한 장으로 요약 (일정이 하나라도 있을 때)
        if (viewModel.items.isNotEmpty()) {
            val summary = remember(viewModel.items, viewModel.members, viewModel.trip) {
                com.joonsby.travelmate.core.model.TripSummary.make(viewModel.trip, viewModel.days, viewModel.items, viewModel.members.size)
            }
            TripSummaryEntryCard(summary, onOpenSummary)
        }
        if (viewModel.isPastTrip) PastTripNotice()
        RouteMapCard(viewModel, mapDay) { mapDay = it }
        // 끝난 여행에서는 AI 를 숨긴다. (새로 계획할 일이 없고, 열 때마다 AI·장소 검색 비용이 든다)
        if (!viewModel.isPastTrip) AIPlannerEntryCard(hasItems = viewModel.items.isNotEmpty()) { onOpenAIPlanner(null) }

        if (viewModel.items.isNotEmpty() && isSelecting) {
            SelectionHeader(selectedIds, viewModel.items.map { it.id }.toSet(), onSelectedChange, { onSelectingChange(false) }, emptyText = "삭제할 일정을 고르세요")
        }

        viewModel.days.forEachIndexed { index, day ->
            val color = RoutePalette.color(index)
            Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                    Text("${index + 1}일차", style = TMTheme.type.titleSmall, color = TMTheme.colors.textPrimary)
                    Text(TripDates.dayTitle(day), style = TMTheme.type.subheadline, color = TMTheme.colors.textSecondary, modifier = Modifier.weight(1f))
                    // 끝난 여행은 일정을 보기만 한다 (추가·선택 없음)
                    if (!isSelecting && !viewModel.isPastTrip) {
                        TMButton("일정 추가", { editing = ItineraryEditTarget.New(day) }, kind = TMButtonKind.Subtle, icon = Icons.Rounded.Add, fullWidth = false, compact = true)
                        if (index == 0 && viewModel.items.isNotEmpty()) {
                            TMButton("선택", { onSelectingChange(true) }, kind = TMButtonKind.Subtle, fullWidth = false, compact = true)
                        }
                    }
                }
                val items = viewModel.items(day)
                if (items.isEmpty()) {
                    Text(
                        "아직 일정이 없어요", style = TMTheme.type.subheadline, color = TMTheme.colors.textTertiary,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.md)).background(TMTheme.colors.surface.copy(alpha = 0.6f)).padding(TMSpacing.md),
                    )
                } else {
                    val numbers = viewModel.routeStops(day).associate { it.id to it.number }
                    Column {
                        items.forEachIndexed { i, item ->
                            val isLast = i == items.lastIndex
                            Row(
                                Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(bottom = if (isLast) 0.dp else TMSpacing.sm)
                                    .then(if (isSelecting) Modifier.clickable { tap(item) } else Modifier),
                                horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                            ) {
                                TimelineRail(item.startTime, isLast, color, isSelecting, item.id in selectedIds)
                                ItineraryCard(
                                    item, numbers[item.id], color,
                                    isSelected = isSelecting && item.id in selectedIds,
                                    showsMenu = !isSelecting,
                                    onTap = { tap(item) },
                                    menuItems = { menu(item) },
                                    modifier = Modifier.weight(1f),
                                    footer = when {
                                        isSelecting -> null
                                        // 장소가 있는 일정은 사진과 AI 주변 추천(누르면 시트)을 붙인다. 끝난 여행은 AI 를 숨긴다.
                                        item.hasCoordinate -> ({
                                            Column(Modifier.padding(start = TMSpacing.md, end = TMSpacing.md, bottom = TMSpacing.sm), verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                                                ItineraryPlacePhotos(viewModel, item)
                                                if (!viewModel.isPastTrip) {
                                                    RecommendationRow(
                                                        viewModel.ai, item, color,
                                                        onAdd = { editing = ItineraryEditTarget.Suggested(item, it) },
                                                        onMap = { mapping = Triple(item, color, numbers[item.id]) },
                                                        onOpenPlace = { recommending = Triple(item, color, it.placeId) },
                                                        onOpen = { recommending = Triple(item, color, null) },
                                                    )
                                                }
                                            }
                                        })
                                        // 장소(좌표)가 없으면 추천을 못 하므로, 숨기지 말고 장소를 넣도록 안내한다.
                                        !viewModel.isPastTrip -> ({ RecommendationPlaceHint(color) { editing = ItineraryEditTarget.Edit(item) } })
                                        else -> null
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    recommending?.let { (item, accent, focus) ->
        RecommendationSheet(
            viewModel, item, accent, focus, onDismiss = { recommending = null },
            onAdd = { editing = ItineraryEditTarget.Suggested(item, it) },
            onMap = { mapping = Triple(item, accent, viewModel.routeStops(item.dayDate).firstOrNull { it.id == item.id }?.number) },
        )
    }
    mapping?.let { (item, accent, number) ->
        RecommendationMapSheet(viewModel, item, accent, number, onDismiss = { mapping = null }) { editing = ItineraryEditTarget.Suggested(item, it) }
    }
    editing?.let { target -> ItineraryEditorSheet(viewModel, target) { editing = null } }
    toDelete?.let { item ->
        TMAlert("일정을 삭제할까요?", "‘${item.title}’ 일정이 삭제돼요.", "삭제", onConfirm = { viewModel.deleteItem(item) }, onDismiss = { toDelete = null }, destructive = true)
    }
}

/** 일정 왼쪽의 시간 + 다음 일정으로 이어지는 세로선. 선택 모드에서는 체크 표시 */
@Composable
private fun TimelineRail(time: String?, isLast: Boolean, color: Color, isSelecting: Boolean, isSelected: Boolean) {
    Column(Modifier.width(44.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        if (isSelecting) {
            Icon(
                if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                if (isSelected) "선택됨" else "선택 안 됨",
                tint = if (isSelected) TMTheme.colors.danger else TMTheme.colors.textTertiary,
                modifier = Modifier.padding(top = TMSpacing.md).size(24.dp),
            )
        } else {
            Text(
                time ?: "—",
                style = TMTheme.type.footnote.copy(fontWeight = FontWeight.Bold),
                color = if (time == null) TMTheme.colors.textTertiary else color,
                modifier = Modifier.padding(top = TMSpacing.md + 2.dp),
            )
        }
        if (!isLast) Box(Modifier.width(2.dp).weight(1f).clip(CircleShape).background(TMTheme.colors.border))
    }
}

/** 일정 카드: 제목, 장소(동선 번호·지도), 메모. 오른쪽 위 ⋯ 와 길게 누르기에 같은 메뉴 */
@Composable
private fun ItineraryCard(
    item: ItineraryItem,
    routeNumber: Int?,
    color: Color,
    isSelected: Boolean,
    showsMenu: Boolean,
    onTap: () -> Unit,
    menuItems: () -> List<TMMenuItem>,
    modifier: Modifier = Modifier,
    /** 카드 아래쪽 (장소 사진) */
    footer: (@Composable () -> Unit)? = null,
) {
    val colors = TMTheme.colors
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var menuOpen by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(TMRadius.lg)
    Box(
        modifier
            .clip(shape)
            .background(colors.surface)
            .border(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.danger else colors.border.copy(alpha = 0.7f), shape),
    ) {
        Column(Modifier.fillMaxWidth()) {
        // 카드 위쪽(제목·장소·메모)만 누르면 수정이 열린다. 아래 사진·추천 줄은 자기 동작만 한다. (iOS 와 같음)
        Column(
            Modifier.fillMaxWidth().longPressable(onClick = onTap, onLongClick = {
                if (showsMenu) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                }
            }).padding(TMSpacing.md),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            Text(item.title, style = TMTheme.type.headline, color = colors.textPrimary, modifier = Modifier.padding(end = if (showsMenu) TMSpacing.xl else 0.dp))
            item.placeName?.let { place ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                    if (routeNumber != null) RouteNumberBadge(routeNumber, color, 20.dp)
                    else Icon(Icons.Rounded.Place, null, tint = color, modifier = Modifier.size(18.dp))
                    Text(place, style = TMTheme.type.subheadline, color = colors.textSecondary, maxLines = 1, modifier = Modifier.weight(1f))
                    if (item.latitude != null && item.longitude != null) {
                        Row(
                            Modifier.clip(CircleShape).background(color.copy(alpha = 0.12f))
                                .clickable(onClickLabel = "$place 구글 지도에서 보기") {
                                    context.openUrl(googleMapsUrl(place, item.address, item.latitude!!, item.longitude!!))
                                }
                                .padding(horizontal = TMSpacing.xs, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Rounded.Map, null, tint = color, modifier = Modifier.size(14.dp))
                            Text("지도", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = color)
                        }
                    }
                }
            }
            item.memo?.let { Text(it, style = TMTheme.type.footnote, color = colors.textTertiary) }
        }
        footer?.invoke()
        }
        if (showsMenu) {
            Box(Modifier.align(Alignment.TopEnd)) {
                Box(
                    Modifier.size(44.dp).clickable(onClickLabel = "${item.title} 메뉴") { menuOpen = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.MoreHoriz, "${item.title} 메뉴", tint = colors.textTertiary) }
                TMDropdownMenu(menuOpen, { menuOpen = false }, menuItems())
            }
        }
    }
}

/** 일정 탭의 "AI로 일정 짜기" 진입 카드 */
@Composable
private fun AIPlannerEntryCard(hasItems: Boolean, onClick: () -> Unit) {
    val colors = TMTheme.colors
    Row(
        Modifier.fillMaxWidth().tmShadow(RoundedCornerShape(TMRadius.lg)).clip(RoundedCornerShape(TMRadius.lg)).background(colors.brandGradient)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).padding(TMSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(TMRadius.sm)).background(Color.White.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = colors.onBrand, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("AI로 일정 짜기", style = TMTheme.type.headline, color = colors.onBrand)
            Text(
                if (hasItems) "내 일정은 그대로 두고 빈 시간을 채워 드려요" else "취향만 고르면 날짜별 일정을 만들어 드려요",
                style = TMTheme.type.footnote, color = colors.onBrand.copy(alpha = 0.9f),
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = colors.onBrand, modifier = Modifier.size(20.dp))
    }
}
