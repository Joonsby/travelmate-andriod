package com.joonsby.travelmate.feature.trips.chat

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMClearTextButton
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.core.model.TripMember
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.feature.trips.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZoneId

internal class RoomSearchState(private val store: ChatStore, private val tripId: String) {
    var keyword by mutableStateOf("")
    var person by mutableStateOf<TripMember?>(null)
    var highlightKeyword by mutableStateOf<String?>(null)
        private set
    var results by mutableStateOf<List<ChatMessage>>(emptyList())
        private set
    var index by mutableIntStateOf(0)
        private set
    var status by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    fun clear() {
        results = emptyList()
        index = 0
        status = null
        highlightKeyword = null
    }

    suspend fun run(onJump: (String) -> Unit) {
        if (busy) return
        clear()
        val word = keyword.trim().take(50).ifEmpty { null }
        if (word == null && person == null) return
        busy = true
        try {
            results = store.search(word, person?.id, tripId)
            highlightKeyword = word
            if (results.isEmpty()) status = "찾는 대화가 없어요." else reveal(onJump)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            status = userFacingMessage(e, "검색하지 못했어요.")
        } finally {
            busy = false
        }
    }

    suspend fun move(step: Int, onJump: (String) -> Unit) {
        val next = index + step
        if (busy || next !in results.indices) return
        index = next
        busy = true
        try {
            reveal(onJump)
        } finally {
            busy = false
        }
    }

    private suspend fun reveal(onJump: (String) -> Unit) {
        val target = results[index].id
        status = if (store.reveal(target, tripId)) {
            onJump(target)
            null
        } else "너무 오래된 대화라 이동하지 못했어요."
    }

    suspend fun jumpTo(day: LocalDate, onJump: (String) -> Unit) {
        if (busy) return
        busy = true
        try {
            val id = store.firstMessage(day, tripId)
            val found = store.room(tripId).messages.firstOrNull { it.message.id == id }?.message?.localDate()
            status = when {
                id == null -> "그날 이후 대화가 없어요."
                found != day -> "그날은 대화가 없어 다음 대화로 이동했어요."
                else -> null
            }
            if (id != null) onJump(id)
        } finally {
            busy = false
        }
    }
}

@Composable
internal fun RoomSearchField(state: RoomSearchState, onClose: () -> Unit, onJump: (String) -> Unit) {
    val colors = TMTheme.colors
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    fun submit() {
        focusManager.clearFocus()
        scope.launch { state.run(onJump) }
    }
    LaunchedEffect(focus) { focus.requestFocus() }
    Row(
        Modifier.fillMaxWidth().background(colors.background).statusBarsPadding().padding(TMSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceMuted).padding(horizontal = TMSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            Icon(Icons.Rounded.Search, "검색", tint = colors.textSecondary,
                modifier = Modifier.size(24.dp).clickable(enabled = !state.busy, role = Role.Button, onClick = ::submit))
            BasicTextField(
                value = state.keyword,
                onValueChange = { state.keyword = it },
                readOnly = state.busy,
                singleLine = true,
                textStyle = TMTheme.type.body.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.brand),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
                modifier = Modifier.weight(1f).focusRequester(focus),
                decorationBox = { inner ->
                    Box {
                        if (state.keyword.isEmpty()) Text("대화 내용 검색", style = TMTheme.type.body, color = colors.textTertiary)
                        inner()
                    }
                },
            )
            if (state.keyword.isNotEmpty() && !state.busy) {
                TMClearTextButton(onClick = { state.keyword = ""; state.clear() }, height = 32.dp)
            }
        }
        TMTextButton("닫기", onClose, bold = true)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RoomSearchToolbar(
    state: RoomSearchState,
    members: List<TripMember>,
    roomCreatedAt: String?,
    onJump: (String) -> Unit,
) {
    val colors = TMTheme.colors
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var showsPeople by remember { mutableStateOf(false) }
    var showsDatePicker by remember { mutableStateOf(false) }
    var date by remember { mutableStateOf(LocalDate.now()) }

    Column(Modifier.fillMaxWidth().background(colors.surface).navigationBarsPadding()) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.border)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = TMSpacing.sm, vertical = TMSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                TMTextButton(state.person?.nickname ?: "사람", { showsPeople = true }, enabled = !state.busy)
                TMDropdownMenu(showsPeople, { showsPeople = false }, listOf(
                    TMMenuItem("모든 사람") {
                        state.person = null
                        focusManager.clearFocus()
                        scope.launch { state.run(onJump) }
                    },
                ) + members.map { member ->
                    TMMenuItem(member.nickname) {
                        state.person = member
                        focusManager.clearFocus()
                        scope.launch { state.run(onJump) }
                    }
                })
            }
            TMTextButton("날짜", { focusManager.clearFocus(); showsDatePicker = true }, enabled = !state.busy)
            Spacer(Modifier.weight(1f))
            if (state.busy) {
                CircularProgressIndicator(Modifier.size(18.dp), color = colors.brand, strokeWidth = 2.dp)
            } else if (state.results.isNotEmpty()) {
                Text("${state.index + 1}/${state.results.size}", style = TMTheme.type.caption, color = colors.textSecondary)
            }
            SearchArrow(Icons.Rounded.KeyboardArrowUp, "이전 결과", !state.busy && state.index + 1 < state.results.size) {
                scope.launch { state.move(1, onJump) }
            }
            SearchArrow(Icons.Rounded.KeyboardArrowDown, "다음 결과", !state.busy && state.index > 0) {
                scope.launch { state.move(-1, onJump) }
            }
        }
        state.status?.let {
            Text(it, Modifier.padding(horizontal = TMSpacing.md, vertical = TMSpacing.xs), style = TMTheme.type.caption, color = colors.textSecondary)
        }
    }

    if (showsDatePicker) {
        val today = LocalDate.now()
        val earliest = TripDates.parseInstant(roomCreatedAt)?.atZone(ZoneId.systemDefault())?.toLocalDate()?.coerceAtMost(today)
        val initial = earliest?.let { date.coerceIn(it, today) } ?: date.coerceAtMost(today)
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = (earliest?.year ?: 1900)..today.year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val day = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    return day <= today && (earliest == null || day >= earliest)
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = { showsDatePicker = false },
            confirmButton = {
                TMTextButton("이동", {
                    picker.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        scope.launch { state.jumpTo(date, onJump) }
                    }
                    showsDatePicker = false
                }, enabled = picker.selectedDateMillis != null, bold = true)
            },
            dismissButton = { TMTextButton("취소", { showsDatePicker = false }) },
        ) { DatePicker(picker) }
    }
}

@Composable
private fun SearchArrow(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Icon(
        icon, label, tint = TMTheme.colors.brand,
        modifier = Modifier.size(36.dp).clip(CircleShape).alpha(if (enabled) 1f else 0.35f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(5.dp),
    )
}
