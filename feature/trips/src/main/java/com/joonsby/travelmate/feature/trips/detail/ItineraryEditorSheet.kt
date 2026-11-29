package com.joonsby.travelmate.feature.trips.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMClearTextButton
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMNotice
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTextField
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.model.ItineraryDraft
import com.joonsby.travelmate.core.model.ItineraryItem
import com.joonsby.travelmate.core.model.PlaceSearchKind
import com.joonsby.travelmate.core.model.ResolvedPlace
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.feature.trips.LocalTripsEnvironment
import com.joonsby.travelmate.feature.trips.editor.PlaceSearchState
import com.joonsby.travelmate.feature.trips.editor.PlaceSuggestionList
import kotlinx.coroutines.launch
import java.time.LocalTime

/** 일정 추가·수정: 제목, 날짜, 시간(선택), 장소 검색(선택), 메모 */
@Composable
fun ItineraryEditorSheet(viewModel: TripDetailViewModel, target: ItineraryEditTarget, onDismiss: () -> Unit) {
    val env = LocalTripsEnvironment.current
    val scope = rememberCoroutineScope()
    val editingItem = (target as? ItineraryEditTarget.Edit)?.item
    // 추천 장소로 만들기: 기준 일정 1시간 30분 뒤로 잡고, 장소·이름·추천 이유를 채운다.
    val suggested = target as? ItineraryEditTarget.Suggested
    val suggestedTime = suggested?.let { TripDates.parseTime(it.base.startTime)?.plusMinutes(90) }
    var day by remember {
        mutableStateOf(editingItem?.dayDate ?: suggested?.base?.dayDate ?: (target as ItineraryEditTarget.New).day)
    }
    var hasTime by remember { mutableStateOf(editingItem?.let { it.startTime != null } ?: suggested?.let { it.base.startTime != null } ?: true) }
    var time by remember { mutableStateOf(TripDates.parseTime(editingItem?.startTime) ?: suggestedTime ?: LocalTime.of(10, 0)) }
    var title by remember { mutableStateOf(editingItem?.title ?: suggested?.place?.name.orEmpty()) }
    var memo by remember { mutableStateOf(editingItem?.memo ?: suggested?.place?.reason.orEmpty()) }
    var place by remember {
        mutableStateOf(
            editingItem?.placeName?.let { ResolvedPlace(it, editingItem.address, editingItem.latitude, editingItem.longitude) }
                ?: suggested?.place?.takeIf { it.latitude != null && it.longitude != null }
                    ?.let { ResolvedPlace(it.name, it.address, it.latitude, it.longitude) },
        )
    }
    var placeQuery by remember { mutableStateOf("") }
    var isChangingPlace by remember { mutableStateOf(false) }
    var isResolving by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var conflictAlert by remember { mutableStateOf<ItineraryItem?>(null) }
    var pickingTime by remember { mutableStateOf(false) }
    var pickingDay by remember { mutableStateOf(false) }
    val search = remember { PlaceSearchState(env.places, PlaceSearchKind.Place, scope) }
    // 장소 검색은 여행지 근처 결과를 먼저 보여 준다.
    LaunchedEffect(Unit) { search.near = viewModel.searchCenter() }

    val trimmedTitle = title.trim()
    val canSave = !isSaving && trimmedTitle.isNotEmpty() && trimmedTitle.length <= 100 && memo.length <= 500

    fun startChangingPlace() {
        val current = place ?: return
        isChangingPlace = true
        placeQuery = current.name
        search.update(current.name)
    }

    fun save() {
        if (!canSave) return
        val startTime = if (hasTime) TripDates.formatTime(time) else null
        viewModel.conflictingItem(day, startTime, editingItem?.id)?.let {
            conflictAlert = it
            return
        }
        isSaving = true
        val memoText = memo.trim()
        val draft = ItineraryDraft(
            dayDate = day, startTime = startTime, title = trimmedTitle,
            placeName = place?.name, address = place?.address,
            latitude = place?.latitude, longitude = place?.longitude,
            memo = memoText.ifEmpty { null },
        )
        scope.launch {
            if (viewModel.saveItem(draft, editingItem?.id)) onDismiss()
            isSaving = false
        }
    }

    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Full, dismissible = !isSaving) {
        TMSheetHeader(
            if (editingItem != null) "일정 수정" else "일정 추가",
            leading = "취소" to onDismiss,
            trailing = "저장" to ::save,
            trailingEnabled = canSave,
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = TMSpacing.screen, vertical = TMSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
        ) {
            Column(Modifier.tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
                TMTextField("일정", title, { title = it }, placeholder = "예: 성산일출봉 일출 보기", icon = Icons.AutoMirrored.Rounded.Notes)
                // 날짜 (메뉴로 고른다)
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("날짜", style = TMTheme.type.body, color = TMTheme.colors.textPrimary, modifier = Modifier.weight(1f))
                    Box {
                        Row(
                            Modifier.clip(RoundedCornerShape(TMRadius.sm)).clickable { pickingDay = true }.padding(horizontal = TMSpacing.xs, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val index = viewModel.days.indexOf(day)
                            Text(if (index >= 0) "${index + 1}일차 · ${TripDates.dayTitle(day)}" else TripDates.dayTitle(day), style = TMTheme.type.body, color = TMTheme.colors.brand)
                            Icon(Icons.Rounded.ExpandMore, null, tint = TMTheme.colors.brand)
                        }
                        TMDropdownMenu(pickingDay, { pickingDay = false }, viewModel.days.mapIndexed { index, d ->
                            TMMenuItem("${index + 1}일차 · ${TripDates.dayTitle(d)}") { day = d }
                        })
                    }
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("시간 정하기", style = TMTheme.type.body, color = TMTheme.colors.textPrimary, modifier = Modifier.weight(1f))
                    Switch(hasTime, { hasTime = it }, colors = SwitchDefaults.colors(checkedTrackColor = TMTheme.colors.brand))
                }
                if (hasTime) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { pickingTime = true }, verticalAlignment = Alignment.CenterVertically) {
                        Text("시작 시간", style = TMTheme.type.body, color = TMTheme.colors.textPrimary, modifier = Modifier.weight(1f))
                        Text(
                            koreanTime(time), style = TMTheme.type.body, color = TMTheme.colors.brand,
                            modifier = Modifier.clip(RoundedCornerShape(TMRadius.sm)).background(TMTheme.colors.surfaceMuted).padding(horizontal = TMSpacing.sm, vertical = 6.dp),
                        )
                    }
                }
            }

            Column(Modifier.tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                val current = place
                if (current != null && !isChangingPlace) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                        Row(
                            Modifier.weight(1f).clickable(onClickLabel = "다른 장소로 바꿉니다") { startChangingPlace() },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                        ) {
                            Icon(Icons.Rounded.Place, null, tint = TMTheme.colors.highlight, modifier = Modifier.size(28.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(current.name, style = TMTheme.type.headline, color = TMTheme.colors.textPrimary)
                                current.address?.let { Text(it, style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary) }
                            }
                        }
                        TMButton("변경", ::startChangingPlace, kind = TMButtonKind.Subtle, fullWidth = false, compact = true)
                        Icon(
                            Icons.Rounded.Cancel, "장소 지우기", tint = TMTheme.colors.textTertiary,
                            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(14.dp)).clickable { place = null },
                        )
                    }
                } else {
                    TMTextField(
                        if (isChangingPlace) "장소 변경" else "장소 (선택)", placeQuery,
                        { placeQuery = it; search.update(it) },
                        placeholder = "장소 이름이나 주소로 검색", icon = Icons.Rounded.Search, showsClearAlways = true,
                    )
                    if (isChangingPlace && current != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                            Icon(Icons.Rounded.Place, null, tint = TMTheme.colors.textTertiary, modifier = Modifier.size(16.dp))
                            Text("지금 장소: ${current.name}", style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary, maxLines = 1, modifier = Modifier.weight(1f))
                            TMTextButton("변경 취소", {
                                isChangingPlace = false
                                placeQuery = ""
                                search.clear()
                            }, bold = true)
                        }
                    }
                    if (isResolving) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), color = TMTheme.colors.brand, strokeWidth = 2.dp)
                    }
                    PlaceSuggestionList(search.suggestions) { suggestion ->
                        scope.launch {
                            isResolving = true
                            search.resolve(suggestion)?.let { resolved ->
                                // 제목이 비었거나 예전 장소 이름 그대로면 새 장소 이름으로 바꾼다.
                                if (title.trim().isEmpty() || title.trim() == place?.name) title = resolved.name
                                place = resolved
                                isChangingPlace = false
                                placeQuery = ""
                                search.clear()
                            }
                            isResolving = false
                        }
                    }
                }
            }

            Column(Modifier.tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Text("메모 (선택)", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textSecondary)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.md)).background(TMTheme.colors.surfaceMuted).padding(TMSpacing.md),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (memo.isEmpty()) Text("준비물, 예약 번호 등", style = TMTheme.type.body, color = TMTheme.colors.textTertiary)
                        BasicTextField(
                            memo, { memo = it }, Modifier.fillMaxWidth().heightIn(min = 66.dp),
                            textStyle = TMTheme.type.body.copy(color = TMTheme.colors.textPrimary),
                            cursorBrush = SolidColor(TMTheme.colors.brand), maxLines = 6,
                        )
                    }
                    if (memo.isNotEmpty()) TMClearTextButton(onClick = { memo = "" }, height = 22.dp)
                }
                Text("${memo.length}/500자", style = TMTheme.type.caption, color = if (memo.length > 500) TMTheme.colors.danger else TMTheme.colors.textTertiary)
            }

            viewModel.errorMessage?.let { TMBanner(TMBannerStyle.Error, it) }
            TMButton(if (editingItem != null) "저장" else "일정 추가", ::save, loading = isSaving, enabled = canSave)
            Spacer(Modifier.navigationBarsPadding())
        }
    }

    if (pickingTime) TimePickerDialog(time, onDismiss = { pickingTime = false }) { time = it }
    conflictAlert?.let { item ->
        TMNotice(
            "같은 시간에 일정이 있어요",
            "${TripDates.dayTitle(day)} ${item.startTime.orEmpty()}에 '${item.title}' 일정이 이미 있어요. 다른 시간을 골라 주세요.",
        ) { conflictAlert = null }
    }
}

/** "오전 10:00" */
private fun koreanTime(time: LocalTime): String {
    val period = if (time.hour < 12) "오전" else "오후"
    val hour = (time.hour % 12).let { if (it == 0) 12 else it }
    return "$period $hour:%02d".format(time.minute)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(initial: LocalTime, onDismiss: () -> Unit, onConfirm: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = false)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(TMRadius.lg)).background(TMTheme.colors.surface).padding(TMSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("시작 시간", style = TMTheme.type.headline, color = TMTheme.colors.textPrimary, modifier = Modifier.fillMaxWidth().padding(bottom = TMSpacing.md))
            TimePicker(
                state,
                colors = TimePickerDefaults.colors(
                    clockDialSelectedContentColor = TMTheme.colors.onBrand,
                    selectorColor = TMTheme.colors.brand,
                    timeSelectorSelectedContainerColor = TMTheme.colors.brand.copy(alpha = 0.15f),
                    timeSelectorSelectedContentColor = TMTheme.colors.brand,
                    periodSelectorSelectedContainerColor = TMTheme.colors.brand.copy(alpha = 0.15f),
                    periodSelectorSelectedContentColor = TMTheme.colors.brand,
                ),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TMTextButton("취소", onDismiss)
                TMTextButton("확인", {
                    onConfirm(LocalTime.of(state.hour, state.minute))
                    onDismiss()
                }, bold = true)
            }
        }
    }
}
