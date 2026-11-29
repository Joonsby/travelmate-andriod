package com.joonsby.travelmate.feature.trips.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joonsby.travelmate.core.designsystem.SwipeAction
import com.joonsby.travelmate.core.designsystem.SwipeActionsRow
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMCountBadge
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMIconButton
import com.joonsby.travelmate.core.designsystem.TMLoading
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMRefreshBox
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.designsystem.tmTap
import com.joonsby.travelmate.core.model.InboxNotification
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.feature.trips.notifications.NotificationInbox
import com.joonsby.travelmate.feature.trips.notifications.NotificationInboxViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/** 알림을 눌렀을 때 열 곳 (iOS PushRoute 중 알림함이 쓰는 것) */
sealed interface InboxRoute {
    data class Trip(val tripId: String) : InboxRoute
    data object Friends : InboxRoute
    data class Settlement(val tripId: String) : InboxRoute
}

/** 누르면 열 곳 (내보내짐처럼 열 곳이 없으면 null) */
val InboxNotification.route: InboxRoute?
    get() = when (kind) {
        // 아직 수락 전이라 여행을 열 수 없으면 내 여행 탭(받은 초대 카드)만 보인다.
        "tripInvite", "inviteAccepted", "ownerTransferred" -> tripId?.let { InboxRoute.Trip(it) }
        "friendRequest", "friendAccepted" -> InboxRoute.Friends
        "settlementSent", "settlementDisputed" -> tripId?.let { InboxRoute.Settlement(it) }
        else -> null
    }

/** 사진이 없을 때 쓰는 아이콘 */
private val InboxNotification.icon: ImageVector
    get() = when (kind) {
        "tripInvite" -> Icons.Rounded.Mail
        "inviteAccepted" -> Icons.Rounded.HowToReg
        "friendRequest", "friendAccepted" -> Icons.Rounded.People
        "memberRemoved" -> Icons.Rounded.PersonRemove
        "ownerTransferred" -> Icons.Rounded.WorkspacePremium
        "settlementSent" -> Icons.Rounded.Paid
        "settlementDisputed" -> Icons.Rounded.Error
        else -> Icons.Rounded.Notifications
    }

/** 알림 화면이 쓰는 알림함. 화면을 닫아도 읽음·삭제 요청이 끊기지 않게 ViewModel 범위에서 보낸다. */
@HiltViewModel
class NotificationsViewModel @Inject constructor(val inbox: NotificationInbox) : ViewModel() {
    fun markRead(item: InboxNotification) { viewModelScope.launch { inbox.markRead(item) } }
    fun markAllRead() { viewModelScope.launch { inbox.markAllRead() } }
    fun delete(item: InboxNotification) { viewModelScope.launch { inbox.delete(item) } }
}

/**
 * 알림 화면 (iOS NotificationsView, 홈 화면 종 아이콘으로 밀어 넣는다). 채팅 알림은 없다.
 * 위에는 '모두 읽음', 알림을 왼쪽으로 밀면 삭제. 누르면 읽음으로 바꾸고 onOpen 으로 그 화면을 연다.
 */
@Composable
fun NotificationsScreen(onBack: () -> Unit, onOpen: (InboxRoute) -> Unit) {
    val viewModel: NotificationsViewModel = hiltViewModel()
    val inbox = viewModel.inbox
    var openRowId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { inbox.refresh() }

    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMTopBar("알림", onBack = onBack) {
            TMTextButton("모두 읽음", { viewModel.markAllRead() }, Modifier.padding(end = TMSpacing.sm), enabled = inbox.unreadCount > 0)
        }
        TMRefreshBox(onRefresh = { inbox.refresh() }, modifier = Modifier.weight(1f).fillMaxWidth()) {
            val items = inbox.items
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = TMSpacing.screen, vertical = TMSpacing.md),
                verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                inbox.errorMessage?.let { error ->
                    item(key = "error") { TMBanner(TMBannerStyle.Error, error, Modifier.widthIn(max = 640.dp)) }
                }
                when {
                    items == null -> if (inbox.errorMessage == null) item(key = "loading") { TMLoading(modifier = Modifier.padding(top = TMSpacing.xxl)) }
                    items.isEmpty() -> item(key = "empty") {
                        TMEmptyState(
                            Icons.Rounded.NotificationsOff, "알림이 없어요",
                            "여행 초대, 친구 요청 같은 소식이 오면\n여기에 모아 보여 드려요.",
                            Modifier.padding(top = TMSpacing.xxl),
                        )
                    }
                    else -> items(items, key = { it.id }) { item ->
                        SwipeActionsRow(
                            id = item.id,
                            openRowId = openRowId,
                            onOpenRowChange = { openRowId = it },
                            actions = listOf(SwipeAction("삭제", Icons.Rounded.Delete, TMTheme.colors.danger) { viewModel.delete(item) }),
                            modifier = Modifier.widthIn(max = 640.dp).animateItem(),
                        ) {
                            NotificationRow(item, Modifier.tmTap {
                                if (openRowId != null) {
                                    openRowId = null
                                } else {
                                    viewModel.markRead(item)
                                    item.route?.let(onOpen)
                                }
                            })
                        }
                    }
                }
            }
        }
    }
}

/** 알림 한 줄: 보낸 사람 사진(작은 종류 아이콘), 내용, 시간. 안 읽은 알림은 옅은 브랜드색 바탕과 점. */
@Composable
private fun NotificationRow(item: InboxNotification, modifier: Modifier = Modifier) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val shape = RoundedCornerShape(TMRadius.lg)
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.surface, shape)
            .background(if (item.read) colors.surface else colors.brand.copy(alpha = 0.07f), shape)
            .border(0.5.dp, colors.border.copy(alpha = 0.6f), shape)
            .padding(TMSpacing.md)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Box {
            val actor = item.actor
            if (actor != null) {
                TMAvatar(actor.nickname, size = 44.dp, imageUrl = actor.profileImageUrl)
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(3.dp, 3.dp).size(20.dp)
                        .background(colors.surface, CircleShape).padding(2.dp)
                        .background(colors.brand, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(item.icon, null, tint = Color.White, modifier = Modifier.size(10.dp))
                }
            } else {
                Box(Modifier.size(44.dp).background(colors.surfaceMuted, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(item.icon, null, tint = colors.brand, modifier = Modifier.size(20.dp))
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                item.body,
                style = type.subheadline.copy(fontWeight = if (item.read) FontWeight.Normal else FontWeight.SemiBold),
                color = if (item.read) colors.textSecondary else colors.textPrimary,
            )
            Text(InboxTimeFormat.listTime(item.createdAt), style = type.caption, color = colors.textTertiary)
        }
        if (!item.read) {
            Box(
                Modifier.padding(top = 6.dp).size(8.dp).background(colors.brandSecondary, CircleShape)
                    .semantics { stateDescription = "안 읽음" },
            )
        }
    }
}

/** iOS ChatTimeFormat.listTime: 오늘이면 "오후 3:20", 어제면 "어제", 그 전이면 "10월 21일" (해가 다르면 "2025. 10. 21.") */
private object InboxTimeFormat {
    private val time = DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN)
    private val monthDay = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN)
    private val full = DateTimeFormatter.ofPattern("yyyy. M. d.", Locale.KOREAN)

    fun listTime(createdAt: String): String {
        val date = TripDates.parseInstant(createdAt)?.atZone(ZoneId.systemDefault()) ?: return ""
        val today = LocalDate.now()
        val day = date.toLocalDate()
        return when {
            day == today -> date.format(time)
            day == today.minusDays(1) -> "어제"
            day.year == today.year -> date.format(monthDay)
            else -> date.format(full)
        }
    }
}

// 홈 화면 상단 버튼

/** 홈 화면(내 여행·채팅·친구·내 정보) 오른쪽 위: + 새 여행 · 종(알림) · 톱니바퀴(설정). TMScreenHeader 의 trailing 에 넣는다. */
@Composable
fun HomeHeaderButtons(
    onCreateTrip: (() -> Unit)?,
    onOpenNotifications: () -> Unit,
    onOpenSettings: (() -> Unit)?,
) {
    if (onCreateTrip != null) TMIconButton(Icons.Rounded.Add, "새 여행 만들기", onCreateTrip)
    NotificationsBellButton(onOpenNotifications)
    if (onOpenSettings != null) TMIconButton(Icons.Rounded.Settings, "설정", onOpenSettings)
}

/** 종 아이콘: 안 읽은 알림 수를 띄우고 누르면 알림 화면을 연다. */
@Composable
fun NotificationsBellButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val inbox = hiltViewModel<NotificationInboxViewModel>().inbox
    val count = inbox.unreadCount
    Box(modifier.semantics { if (count > 0) stateDescription = "안 읽은 알림 ${count}개" }) {
        TMIconButton(Icons.Rounded.NotificationsNone, "알림", onClick)
        if (count > 0) {
            TMCountBadge(count, Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp))
        }
    }
}

