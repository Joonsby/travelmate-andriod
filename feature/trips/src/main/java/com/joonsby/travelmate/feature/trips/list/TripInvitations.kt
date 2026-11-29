package com.joonsby.travelmate.feature.trips.list

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Place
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMDialogButton
import com.joonsby.travelmate.core.designsystem.TMDialogButtonStyle
import com.joonsby.travelmate.core.designsystem.TMDialogCard
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSectionHeader
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.core.model.TripInvitation
import com.joonsby.travelmate.core.model.TripInviteCode
import com.joonsby.travelmate.feature.trips.DestinationCover
import kotlinx.coroutines.launch
import java.time.temporal.ChronoUnit

/** "12월 3일" */
private fun monthDay(day: String): String? = TripDates.parse(day)?.let { "${it.monthValue}월 ${it.dayOfMonth}일" }

/** 내 여행 목록 맨 위: 받은 여행 초대. 수락하면 멤버가 되어 여행이 열리고, 거절하면 사라진다. */
@Composable
fun TripInvitationCards(invitations: List<TripInvitation>, onAccept: suspend (TripInvitation) -> Unit, onDecline: suspend (TripInvitation) -> Unit) {
    if (invitations.isEmpty()) return
    val scope = rememberCoroutineScope()
    var workingId by remember { mutableStateOf<String?>(null) }
    var declining by remember { mutableStateOf<TripInvitation?>(null) }
    val colors = TMTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        TMSectionHeader("받은 여행 초대", count = invitations.size)
        invitations.forEach { invitation ->
            val shape = RoundedCornerShape(TMRadius.lg)
            Column(
                Modifier.fillMaxWidth().tmShadow(shape).clip(shape).background(colors.surface)
                    .border(1.dp, colors.brand.copy(alpha = 0.35f), shape).padding(TMSpacing.md),
                verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                    TMAvatar(invitation.inviter.nickname, imageUrl = invitation.inviter.profileImageUrl, size = 40.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${invitation.inviter.nickname}님이 여행에 초대했어요", style = TMTheme.type.footnote, color = colors.textSecondary)
                        Text(invitation.trip.title, style = TMTheme.type.headline, color = colors.textPrimary, maxLines = 1)
                        Text(details(invitation.trip), style = TMTheme.type.caption, color = colors.textTertiary, maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                    TMButton("거절", { declining = invitation }, Modifier.weight(1f), kind = TMButtonKind.Secondary, compact = true, enabled = workingId == null)
                    TMButton(
                        "수락하고 함께하기",
                        {
                            workingId = invitation.id
                            scope.launch { onAccept(invitation); workingId = null }
                        },
                        Modifier.weight(1f), compact = true, enabled = workingId == null, loading = workingId == invitation.id,
                    )
                }
            }
        }
    }
    declining?.let { invitation -> TripInviteDeclineDialog(invitation, onDecline = { onDecline(invitation) }) { declining = null } }
}

/** "제주 · 12월 3일 – 12월 6일 · 3명" */
private fun details(trip: TripInvitation.TripInfo): String = buildList {
    add(trip.destination)
    val start = monthDay(trip.startDate)
    val end = monthDay(trip.endDate)
    if (start != null && end != null) add("$start – $end")
    trip.memberCount?.let { add("${it}명") }
}.joinToString(" · ")

/** "초대를 거절할까요?" 확인창 (초대 카드와 초대 시트가 함께 쓴다) */
@Composable
fun TripInviteDeclineDialog(invitation: TripInvitation, onDecline: suspend () -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    TMDialogCard(onDismiss = { if (!working) onClose() }) {
        Text("초대를 거절할까요?", style = TMTheme.type.titleSmall.copy(fontWeight = FontWeight.Bold), color = TMTheme.colors.textPrimary)
        Text(
            "${invitation.inviter.nickname}님에게 따로 알리지 않아요.\n다시 초대받으면 함께할 수 있어요.",
            style = TMTheme.type.callout, color = TMTheme.colors.textSecondary, modifier = Modifier.padding(top = TMSpacing.xs),
        )
        Row(Modifier.fillMaxWidth().padding(top = TMSpacing.xl), horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            TMDialogButton("돌아가기", TMDialogButtonStyle.Cancel, onClose, Modifier.weight(1f), enabled = !working)
            TMDialogButton("거절하기", TMDialogButtonStyle.Destructive, {
                working = true
                scope.launch {
                    onDecline()
                    working = false
                    onClose()
                }
            }, Modifier.weight(1f), working = working)
        }
    }
}

/**
 * 초대 코드로 받은 여행 초대 시트: 여행지 사진 위에 초대한 사람, 여행 이름·장소·날짜·인원, '함께하기'.
 * '나중에 할게요'는 그냥 닫는다(내 여행 탭의 '받은 여행 초대'에 남는다). 거절은 맨 아래 옅게, 한 번 더 묻는다.
 */
@Composable
fun TripInvitationSheet(invitation: TripInvitation, onAccept: suspend () -> Boolean, onDecline: suspend () -> Boolean, onLater: () -> Unit) {
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var declining by remember { mutableStateOf(false) }
    val trip = invitation.trip
    val colors = TMTheme.colors
    TMSheet(onDismiss = onLater, height = TMSheetHeight.Wrap, dismissible = !working) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = TMSpacing.sm).height(150.dp + 36.dp)) {
                DestinationCover(trip.destination.ifEmpty { trip.title }, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(TMRadius.lg)))
                TMAvatar(
                    invitation.inviter.nickname, imageUrl = invitation.inviter.profileImageUrl, size = 72.dp,
                    modifier = Modifier.align(Alignment.BottomCenter).border(4.dp, colors.surface, CircleShape),
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = TMSpacing.screen).padding(top = TMSpacing.sm, bottom = TMSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${invitation.inviter.nickname}님이 여행에 초대했어요", style = TMTheme.type.subheadline, color = colors.textSecondary)
                    Text(trip.title, style = TMTheme.type.title, color = colors.textPrimary, textAlign = TextAlign.Center, maxLines = 2)
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.lg)).background(colors.surfaceMuted).padding(TMSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                ) {
                    if (trip.destination.isNotEmpty()) InfoRow(Icons.Rounded.Place, trip.destination)
                    sheetDates(trip)?.let { InfoRow(Icons.Rounded.CalendarMonth, it) }
                    trip.memberCount?.takeIf { it > 0 }?.let { InfoRow(Icons.Rounded.People, "지금 ${it}명이 함께하고 있어요") }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                    TMButton("함께하기", {
                        working = true
                        scope.launch { onAccept(); working = false }
                    }, loading = working, enabled = !working)
                    TMTextButton("나중에 할게요", onLater, enabled = !working, color = colors.textSecondary, bold = true)
                    Text(
                        "초대 거절하기", style = TMTheme.type.footnote, color = colors.textTertiary,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = !working) { declining = true }.padding(8.dp),
                    )
                }
            }
        }
    }
    if (declining) {
        TripInviteDeclineDialog(invitation, onDecline = { onDecline() }) { declining = false }
    }
}

@Composable
private fun InfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Icon(icon, null, tint = TMTheme.colors.brand, modifier = Modifier.width(22.dp).size(18.dp))
        Text(text, style = TMTheme.type.subheadline, color = TMTheme.colors.textPrimary)
    }
}

/** "12월 20일 – 12월 23일 · 3박 4일" */
private fun sheetDates(trip: TripInvitation.TripInfo): String? {
    val start = TripDates.parse(trip.startDate) ?: return null
    val end = TripDates.parse(trip.endDate) ?: return null
    val nights = ChronoUnit.DAYS.between(start, end).toInt()
    val range = if (nights == 0) monthDay(trip.startDate) else "${monthDay(trip.startDate)} – ${monthDay(trip.endDate)}"
    return if (nights == 0) "$range · 당일치기" else "$range · ${nights}박 ${nights + 1}일"
}

/** 초대 코드 입력 (6자리). 다 넣으면 바로 확인한다. 형식이 맞으면 시트를 닫고 onSubmit 으로 넘긴다. (iOS InviteCodeEntrySheet) */
@Composable
fun InviteCodeEntrySheet(onDismiss: () -> Unit, onSubmit: (String) -> Unit) {
    val length = TripInviteCode.LENGTH
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    fun submit() {
        val code = TripInviteCode.normalized(text)
        if (code == null) {
            invalid = true
            return
        }
        onDismiss()
        onSubmit(code)
    }
    fun update(value: String) {
        text = TripInviteCode.typed(value)
        invalid = false
        if (text.length == length) submit()
    }
    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Wrap) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = TMSpacing.screen, end = TMSpacing.screen, top = TMSpacing.lg, bottom = TMSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
        ) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(TMTheme.colors.brand.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ConfirmationNumber, null, tint = TMTheme.colors.brand, modifier = Modifier.size(24.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
                Text("초대 코드 입력", style = TMTheme.type.title, color = TMTheme.colors.textPrimary)
                Text("받은 초대 메시지에 있는 6자리 코드를 넣어 주세요.", style = TMTheme.type.caption, color = TMTheme.colors.textSecondary)
            }
            Box {
                // 보이지 않는 입력칸 위에 글자 칸 6개를 그린다.
                BasicTextField(
                    text, ::update,
                    Modifier.focusRequester(focus).size(1.dp).offset(x = (-100).dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
                Row(Modifier.fillMaxWidth().clickable { focus.requestFocus() }, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                    repeat(length) { index ->
                        val char = text.getOrNull(index)?.toString().orEmpty()
                        val current = index == minOf(text.length, length - 1)
                        Box(
                            Modifier.weight(1f).heightIn(min = 56.dp).clip(RoundedCornerShape(TMRadius.md))
                                .background(TMTheme.colors.surfaceMuted)
                                .border(1.5.dp, if (invalid) TMTheme.colors.danger else if (current) TMTheme.colors.brand else Color.Transparent, RoundedCornerShape(TMRadius.md)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(char, style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold), color = TMTheme.colors.textPrimary)
                        }
                    }
                }
            }
            Text(
                if (invalid) "코드를 다시 확인해 주세요" else "예: AB2CD3",
                style = TMTheme.type.caption, color = if (invalid) TMTheme.colors.danger else TMTheme.colors.textTertiary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                TMButton("붙여넣기", {
                    val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                    clip?.getItemAt(0)?.coerceToText(context)?.toString()?.let { pasted ->
                        // 링크를 통째로 붙여넣어도 코드만 꺼낸다.
                        update(TripInviteCode.pasted(pasted))
                    }
                }, Modifier.weight(1f), kind = TMButtonKind.Secondary, icon = Icons.Rounded.ContentPaste)
                TMButton("확인", ::submit, Modifier.weight(1f), enabled = text.length == length)
            }
        }
    }
}
