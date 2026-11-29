package com.joonsby.travelmate.feature.trips.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMNotice
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.model.ChatRoomSummary
import com.joonsby.travelmate.core.model.ChatSender
import com.joonsby.travelmate.core.model.Friend
import com.joonsby.travelmate.core.model.TripDates
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 프로필 아래쪽 버튼: 여행에 초대하기 (iOS ProfileTripInviteButton). 누르면 TripInvitePicker 를 연다. */
@Composable
fun ProfileTripInviteButton(store: ChatStore, peer: ChatSender, modifier: Modifier = Modifier) {
    var showsPicker by remember { mutableStateOf(false) }
    TMButton("여행에 초대하기", { showsPicker = true }, modifier, icon = Icons.Rounded.Luggage)
    if (showsPicker) TripInvitePicker(store, peer, onDismiss = { showsPicker = false })
}

/**
 * 초대할 여행 고르기 (iOS TripInvitePicker): 끝나지 않은 내 여행 목록. 누르면 초대를 보낸다. (받은 사람이 수락하면 멤버가 된다)
 * 1:1 방과 이미 함께하는 여행(대화상대를 불러온 방만 알 수 있다)은 뺀다.
 */
@Composable
fun TripInvitePicker(store: ChatStore, peer: ChatSender, onDismiss: () -> Unit) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val scope = rememberCoroutineScope()
    var invitingId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var invitedTitle by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { if (store.rooms.isEmpty()) store.loadRooms() }

    val today = LocalDate.now()
    val trips = store.rooms
        .filter { room ->
            val end = TripDates.parse(room.endDate)
            !room.isDirect && end != null && !end.isBefore(today) &&
                store.room(room.tripId).members.none { it.id == peer.id }
        }
        .sortedBy { it.startDate }

    fun invite(room: ChatRoomSummary) {
        invitingId = room.tripId
        scope.launch {
            val friend = Friend(id = peer.id, nickname = peer.nickname, profileImageUrl = peer.profileImageUrl)
            val failure = store.invite(friend, room.tripId)
            if (failure != null) error = failure else invitedTitle = room.title
            invitingId = null
        }
    }

    TMSheet(onDismiss = onDismiss) {
        TMSheetHeader("${peer.nickname}님을 초대할 여행", leading = "닫기" to onDismiss)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = TMSpacing.screen, vertical = TMSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            if (trips.isEmpty()) {
                TMEmptyState(
                    Icons.Rounded.Luggage, "초대할 여행이 없어요", "새 여행을 만들면 ${peer.nickname}님을 초대할 수 있어요.",
                    Modifier.align(Alignment.CenterHorizontally).padding(top = TMSpacing.xl),
                )
            } else {
                Column(Modifier.fillMaxWidth().tmCard()) {
                    trips.forEach { room ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(enabled = invitingId == null, role = Role.Button) { invite(room) }
                                .padding(vertical = TMSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(room.title, style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                                Text(inviteTripDates(room), style = type.footnote, color = colors.textSecondary)
                            }
                            if (invitingId == room.tripId) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = colors.brand, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.PersonAdd, null, tint = colors.brand)
                            }
                        }
                        if (room.tripId != trips.last().tripId) HorizontalDivider(color = colors.border)
                    }
                }
                Text(
                    "${peer.nickname}님이 초대를 수락하면 그 여행의 멤버가 되어 일정·경비·채팅을 함께 봐요. 대화는 들어온 뒤의 것부터 보여요.",
                    style = type.footnote, color = colors.textTertiary,
                )
            }
        }
    }

    error?.let { TMNotice("여행 초대", it) { error = null } }
    invitedTitle?.let { title ->
        TMAlert(
            title = "초대를 보냈어요",
            message = "${peer.nickname}님에게 ‘$title’ 초대를 보냈어요. 수락하면 멤버가 돼요.",
            confirmText = "확인",
            onConfirm = onDismiss,
            onDismiss = { invitedTitle = null },
            dismissText = null,
        )
    }
}

/** "12월 3일 – 12월 6일" (날짜를 모르면 목적지) */
private fun inviteTripDates(room: ChatRoomSummary): String {
    val start = TripDates.parse(room.startDate) ?: return room.destination
    val end = TripDates.parse(room.endDate) ?: return room.destination
    return "${start.monthValue}월 ${start.dayOfMonth}일 – ${end.monthValue}월 ${end.dayOfMonth}일"
}
