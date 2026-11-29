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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UnfoldMore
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMClearTextButton
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMSegment
import com.joonsby.travelmate.core.designsystem.TMSegmentedControl
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.core.model.TripMember
import com.joonsby.travelmate.feature.trips.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class RoomSearchMode(val title: String) { Text("텍스트"), Person("사람"), Date("날짜") }

/**
 * 채팅방 검색 막대 (iOS ChatSearchBar). 입력줄 자리에 나타난다.
 * 텍스트·사람으로 찾아 ▲(이전)·▼(다음)으로 옮겨 다니고, 날짜는 그날의 첫 대화로 이동한다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RoomSearchBar(store: ChatStore, tripId: String, onJump: (String) -> Unit, onClose: () -> Unit) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var mode by remember { mutableStateOf(RoomSearchMode.Text) }
    var keyword by remember { mutableStateOf("") }
    var person by remember { mutableStateOf<TripMember?>(null) }
    var date by remember { mutableStateOf(LocalDate.now()) }
    // 최신 순 결과. 0 이 가장 최근 것이다.
    var results by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showsPeople by remember { mutableStateOf(false) }
    var showsDatePicker by remember { mutableStateOf(false) }
    val members = store.room(tripId).members

    suspend fun jump() {
        val target = results.getOrNull(index) ?: return
        busy = true
        try {
            if (store.reveal(target.id, tripId)) onJump(target.id) else status = "너무 오래된 대화라 이동하지 못했어요."
        } finally {
            busy = false
        }
    }

    suspend fun run() {
        val word = keyword.trim()
        when (mode) {
            RoomSearchMode.Text -> if (word.isEmpty()) return
            RoomSearchMode.Person -> if (person == null) return
            RoomSearchMode.Date -> return
        }
        busy = true
        try {
            results = store.search(
                if (mode == RoomSearchMode.Text) word.take(50) else null,
                if (mode == RoomSearchMode.Person) person?.id else null,
                tripId,
            )
            index = 0
            status = if (results.isEmpty()) "찾는 대화가 없어요." else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            status = userFacingMessage(e, "검색하지 못했어요.")
        } finally {
            busy = false
        }
        if (results.isNotEmpty()) {
            focusManager.clearFocus()
            jump()
        }
    }

    fun move(step: Int) {
        val next = index + step
        if (next !in results.indices) return
        index = next
        scope.launch { jump() }
    }

    LaunchedEffect(mode) {
        results = emptyList()
        index = 0
        status = null
        if (mode == RoomSearchMode.Text) runCatching { focus.requestFocus() }
    }

    @Composable
    fun navigator() {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(18.dp), color = colors.brand, strokeWidth = 2.dp)
            } else if (results.isNotEmpty()) {
                Text("${index + 1}/${results.size}", style = type.caption, color = colors.textSecondary)
            }
            val canUp = !busy && index + 1 < results.size
            val canDown = !busy && index > 0
            Icon(
                Icons.Rounded.KeyboardArrowUp, "이전 결과", tint = colors.brand,
                modifier = Modifier.size(34.dp).clip(CircleShape).alpha(if (canUp) 1f else 0.35f)
                    .clickable(enabled = canUp, role = Role.Button) { move(1) }.padding(5.dp),
            )
            Icon(
                Icons.Rounded.KeyboardArrowDown, "다음 결과", tint = colors.brand,
                modifier = Modifier.size(34.dp).clip(CircleShape).alpha(if (canDown) 1f else 0.35f)
                    .clickable(enabled = canDown, role = Role.Button) { move(-1) }.padding(5.dp),
            )
        }
    }

    Column(Modifier.fillMaxWidth().background(colors.surface).navigationBarsPadding()) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.border)
        Column(Modifier.fillMaxWidth().padding(horizontal = TMSpacing.md, vertical = TMSpacing.sm), verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                TMSegmentedControl(
                    RoomSearchMode.entries.map { TMSegment(it.title) },
                    selected = mode.ordinal,
                    onSelect = { mode = RoomSearchMode.entries[it] },
                    modifier = Modifier.weight(1f),
                )
                TMTextButton("닫기", onClose, bold = true)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                when (mode) {
                    RoomSearchMode.Text -> {
                        Row(
                            Modifier.weight(1f).heightIn(min = 38.dp).clip(RoundedCornerShape(12.dp)).background(colors.surfaceMuted).padding(horizontal = TMSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
                        ) {
                            Icon(Icons.Rounded.Search, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
                            BasicTextField(
                                value = keyword,
                                onValueChange = { keyword = it },
                                singleLine = true,
                                textStyle = type.body.copy(color = colors.textPrimary),
                                cursorBrush = SolidColor(colors.brand),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { scope.launch { run() } }),
                                modifier = Modifier.weight(1f).focusRequester(focus),
                                decorationBox = { inner ->
                                    Box {
                                        if (keyword.isEmpty()) Text("대화 내용 검색", style = type.body, color = colors.textTertiary)
                                        inner()
                                    }
                                },
                            )
                            // 지우면 찾은 결과도 비운다.
                            if (keyword.isNotEmpty()) {
                                TMClearTextButton(onClick = {
                                    keyword = ""
                                    results = emptyList()
                                    index = 0
                                    status = null
                                    runCatching { focus.requestFocus() }
                                }, height = 32.dp)
                            }
                        }
                        navigator()
                    }
                    RoomSearchMode.Person -> {
                        Box {
                            Row(
                                Modifier.heightIn(min = 38.dp).clip(RoundedCornerShape(12.dp)).background(colors.surfaceMuted)
                                    .clickable(role = Role.Button) { showsPeople = true }.padding(horizontal = TMSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
                            ) {
                                val selected = person
                                if (selected != null) {
                                    TMAvatar(selected.nickname, size = 24.dp, imageUrl = selected.profileImageUrl)
                                    Text(selected.nickname, style = type.subheadline, color = colors.textPrimary, maxLines = 1)
                                } else {
                                    Icon(Icons.Rounded.AccountCircle, null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                                    Text("사람 고르기", style = type.subheadline, color = colors.textPrimary)
                                }
                                Icon(Icons.Rounded.UnfoldMore, null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                            }
                            TMDropdownMenu(showsPeople, { showsPeople = false }, members.map { member ->
                                TMMenuItem(if (member.id == store.currentUserId) "${member.nickname} (나)" else member.nickname) {
                                    person = member
                                    scope.launch { run() }
                                }
                            })
                        }
                        Spacer(Modifier.weight(1f))
                        navigator()
                    }
                    RoomSearchMode.Date -> {
                        Row(
                            Modifier.heightIn(min = 38.dp).clip(RoundedCornerShape(12.dp)).background(colors.surfaceMuted)
                                .clickable(role = Role.Button, onClickLabel = "날짜") { showsDatePicker = true }.padding(horizontal = TMSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(date.format(DateTimeFormatter.ofPattern("y. M. d.", Locale.KOREAN)), style = type.subheadline, color = colors.textPrimary)
                        }
                        Spacer(Modifier.weight(1f))
                        TMButton(
                            "이 날로 이동",
                            onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        val id = store.firstMessage(date, tripId)
                                        if (id == null) {
                                            status = "그날 이후 대화가 없어요."
                                        } else {
                                            val found = store.room(tripId).messages.firstOrNull { it.message.id == id }?.message?.localDate()
                                            status = if (found == date) null else "그날은 대화가 없어 다음 대화로 이동했어요."
                                            onJump(id)
                                        }
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            kind = TMButtonKind.Subtle,
                            icon = Icons.Rounded.CalendarMonth,
                            fullWidth = false,
                            compact = true,
                            enabled = !busy,
                        )
                    }
                }
            }
            status?.let { Text(it, style = type.caption, color = colors.textSecondary) }
        }
    }

    if (showsDatePicker) {
        val today = LocalDate.now()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(today)
            },
        )
        DatePickerDialog(
            onDismissRequest = { showsDatePicker = false },
            confirmButton = {
                TMTextButton("확인", {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    showsDatePicker = false
                }, bold = true)
            },
            dismissButton = { TMTextButton("취소", { showsDatePicker = false }) },
        ) { DatePicker(state) }
    }
}
