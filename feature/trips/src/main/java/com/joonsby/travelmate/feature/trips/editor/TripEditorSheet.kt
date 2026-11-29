package com.joonsby.travelmate.feature.trips.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMChip
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTextField
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.model.Friend
import com.joonsby.travelmate.core.model.PlaceSearchKind
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.core.model.TripDetail
import com.joonsby.travelmate.core.model.TripDraft
import com.joonsby.travelmate.feature.trips.LocalTripsEnvironment
import com.joonsby.travelmate.feature.trips.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

sealed interface TripEditorMode {
    data object Create : TripEditorMode
    data class Edit(val detail: TripDetail) : TripEditorMode
}

/** 여행 만들기·수정 (화면을 거의 채우는 시트). 저장에 성공하면 서버가 돌려준 여행으로 onSaved 를 부르고 닫는다. */
@Composable
fun TripEditorSheet(mode: TripEditorMode, onDismiss: () -> Unit, onSaved: (TripDetail) -> Unit) {
    val env = LocalTripsEnvironment.current
    val scope = rememberCoroutineScope()
    val editing = (mode as? TripEditorMode.Edit)?.detail
    val initialStart = remember { editing?.trip?.startDate?.let(TripDates::parse) ?: LocalDate.now().plusDays(7) }
    var title by remember { mutableStateOf(editing?.trip?.title.orEmpty()) }
    var destination by remember { mutableStateOf(editing?.trip?.destination.orEmpty()) }
    var startDate by remember { mutableStateOf(initialStart) }
    var endDate by remember { mutableStateOf(editing?.trip?.endDate?.let(TripDates::parse) ?: initialStart.plusDays(2)) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showsSuggestions by remember { mutableStateOf(false) }
    val companions = remember { mutableStateListOf<Friend>() }
    var pickingCompanions by remember { mutableStateOf(false) }
    // 도시·지역뿐 아니라 리조트·호텔 같은 장소도 여행지로 고를 수 있게 종류를 가리지 않고 찾는다.
    val search = remember { PlaceSearchState(env.places, PlaceSearchKind.Place, scope) }

    val draft = TripDraft(title.trim(), destination.trim(), TripDates.format(startDate), TripDates.format(endDate))
    val canSave = !isSaving && draft.title.isNotEmpty() && draft.destination.isNotEmpty() &&
        draft.title.length <= 50 && draft.destination.length <= 50 && endDate >= startDate
    val dayCount = ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1

    fun save() {
        if (!canSave) return
        isSaving = true
        errorMessage = null
        scope.launch {
            try {
                var saved = when (mode) {
                    TripEditorMode.Create -> env.repository.create(draft)
                    is TripEditorMode.Edit -> env.repository.update(mode.detail.trip.id, draft)
                }
                // 새 여행이면 고른 친구에게 초대를 보낸다. (못 보낸 친구는 여행 화면 멤버 탭에서 다시 초대할 수 있다)
                if (mode == TripEditorMode.Create) {
                    companions.forEach { friend ->
                        runCatching { env.repository.addMember(saved.trip.id, friend.id) }.onSuccess { members ->
                            saved = saved.copy(members = members, trip = saved.trip.copy(memberCount = members.size))
                        }
                    }
                }
                onSaved(saved)
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = userFacingMessage(e, "여행을 저장하지 못했습니다.")
            } finally {
                isSaving = false
            }
        }
    }

    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Full, dismissible = !isSaving) {
        TMSheetHeader(
            title = if (editing != null) "여행 수정" else "새 여행",
            leading = "취소" to onDismiss,
            trailing = (if (editing != null) "저장" else "만들기") to ::save,
            trailingEnabled = canSave,
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = TMSpacing.screen, vertical = TMSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
        ) {
            Column(Modifier.tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.lg)) {
                TMTextField(
                    "여행 이름", title, { title = it }, placeholder = "예: 제주도 가족여행", icon = Icons.Rounded.Luggage,
                    helper = "${title.trim().length}/50자",
                )
                Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                    TMTextField(
                        "여행지", destination,
                        {
                            destination = it
                            showsSuggestions = true
                            search.update(it)
                        },
                        placeholder = "도시, 지역, 리조트 등을 검색해요", icon = Icons.Rounded.Place,
                    )
                    if (showsSuggestions) {
                        PlaceSuggestionList(search.suggestions) {
                            destination = it.title
                            showsSuggestions = false
                            search.clear()
                        }
                    }
                }
            }

            Column(Modifier.tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("여행 기간", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textSecondary, modifier = Modifier.weight(1f))
                    if (endDate >= startDate) TMChip(TripDates.durationText(dayCount).orEmpty(), tint = TMTheme.colors.brand)
                }
                DateRow("출발", startDate) {
                    startDate = it
                    if (endDate < it) endDate = it
                }
                HorizontalDivider(color = TMTheme.colors.border)
                DateRow("도착", endDate, minDate = startDate) { endDate = it }
            }

            if (editing == null) {
                Column(Modifier.tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("멤버", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textSecondary, modifier = Modifier.weight(1f))
                        if (companions.isNotEmpty()) TMChip("나 포함 ${companions.size + 1}명", tint = TMTheme.colors.brand)
                    }
                    if (companions.isEmpty()) {
                        Text("함께 갈 친구를 고르면 여행을 만들 때 초대를 보내요. 친구가 수락하면 여행과 채팅방에 들어와요.", style = TMTheme.type.caption, color = TMTheme.colors.textTertiary)
                    } else {
                        companions.toList().forEach { friend ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                                TMAvatar(friend.nickname, imageUrl = friend.profileImageUrl, size = 32.dp)
                                Text(friend.nickname, style = TMTheme.type.body, color = TMTheme.colors.textPrimary, maxLines = 1, modifier = Modifier.weight(1f))
                                Icon(
                                    Icons.Rounded.Cancel, "${friend.nickname} 빼기", tint = TMTheme.colors.textTertiary,
                                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(14.dp)).clickable { companions.remove(friend) },
                                )
                            }
                        }
                    }
                    TMButton(
                        if (companions.isEmpty()) "멤버 추가" else "멤버 더 고르기", { pickingCompanions = true },
                        kind = TMButtonKind.Secondary, icon = Icons.Rounded.PersonAdd, compact = true, enabled = !isSaving,
                    )
                }
            }

            errorMessage?.let { TMBanner(TMBannerStyle.Error, it) }
            TMButton(if (isSaving) "저장 중…" else if (editing != null) "저장" else "여행 만들기", ::save, loading = isSaving, enabled = canSave)
            Spacer(Modifier.navigationBarsPadding())
        }
    }

    if (pickingCompanions) {
        CompanionPickerSheet(selected = companions.toList(), onDismiss = { pickingCompanions = false }) {
            companions.clear()
            companions.addAll(it)
        }
    }
}

/** "출발   11월 1일 (토)" 한 줄. 누르면 달력이 뜬다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRow(label: String, date: LocalDate, minDate: LocalDate? = null, maxDate: LocalDate? = null, onChange: (LocalDate) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { picking = true },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = TMTheme.type.body, color = TMTheme.colors.textPrimary, modifier = Modifier.weight(1f))
        Text(
            TripDates.monthDayWeekday(date),
            style = TMTheme.type.body,
            color = TMTheme.colors.brand,
            modifier = Modifier.clip(RoundedCornerShape(TMRadius.sm)).background(TMTheme.colors.surfaceMuted).padding(horizontal = TMSpacing.sm, vertical = 6.dp),
        )
    }
    if (picking) {
        val minMillis = minDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
        val maxMillis = maxDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    (minMillis == null || utcTimeMillis >= minMillis) && (maxMillis == null || utcTimeMillis <= maxMillis)
            },
        )
        val colors = DatePickerDefaults.colors(
            containerColor = TMTheme.colors.surface,
            selectedDayContainerColor = TMTheme.colors.brand,
            todayDateBorderColor = TMTheme.colors.brand,
            todayContentColor = TMTheme.colors.brand,
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TMTextButton("확인", {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    picking = false
                }, bold = true)
            },
            dismissButton = { TMTextButton("취소", { picking = false }) },
            colors = colors,
        ) {
            DatePicker(state, colors = colors, showModeToggle = false)
        }
    }
}
