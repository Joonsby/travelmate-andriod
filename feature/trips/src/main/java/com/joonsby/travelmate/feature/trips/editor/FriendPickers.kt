package com.joonsby.travelmate.feature.trips.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMToast
import com.joonsby.travelmate.feature.trips.shareText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMLoading
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.model.Friend
import com.joonsby.travelmate.feature.trips.LocalTripsEnvironment
import com.joonsby.travelmate.feature.trips.userFacingMessage
import kotlinx.coroutines.launch

/** 새 여행에 함께 갈 친구 고르기 (여러 명). 완료를 누르면 고른 친구를 돌려준다. */
@Composable
fun CompanionPickerSheet(selected: List<Friend>, onDismiss: () -> Unit, onDone: (List<Friend>) -> Unit) {
    val repository = LocalTripsEnvironment.current.repository
    var friends by remember { mutableStateOf<List<Friend>?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf(selected.map { it.id }.toSet()) }
    LaunchedEffect(Unit) {
        runCatching { repository.friends() }
            .onSuccess { friends = it }
            .onFailure { errorMessage = userFacingMessage(it, "친구 목록을 불러오지 못했습니다.") }
    }
    TMSheet(onDismiss = onDismiss) {
        TMSheetHeader(
            "멤버 고르기",
            leading = "취소" to onDismiss,
            trailing = (if (picked.isEmpty()) "완료" else "완료 (${picked.size})") to {
                onDone(friends.orEmpty().filter { it.id in picked })
                onDismiss()
            },
            trailingEnabled = friends != null,
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = TMSpacing.screen, vertical = TMSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
        ) {
            errorMessage?.let { TMBanner(TMBannerStyle.Error, it) }
            val list = friends
            when {
                list == null && errorMessage == null -> TMLoading("친구 목록을 불러오는 중…")
                list != null && list.isEmpty() -> TMEmptyState(Icons.Rounded.People, "아직 친구가 없어요", "친구 탭에서 친구 코드를 공유하고\n먼저 친구를 추가해 주세요.")
                list != null -> Column(Modifier.tmCard()) {
                    list.forEach { friend ->
                        val isPicked = friend.id in picked
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { picked = if (isPicked) picked - friend.id else picked + friend.id }
                                .semantics { this.selected = isPicked }
                                .padding(vertical = TMSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                        ) {
                            TMAvatar(friend.nickname, imageUrl = friend.profileImageUrl)
                            Text(friend.nickname, style = TMTheme.type.headline, color = TMTheme.colors.textPrimary, modifier = Modifier.weight(1f))
                            Icon(
                                if (isPicked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                                tint = if (isPicked) TMTheme.colors.brand else TMTheme.colors.textTertiary, modifier = Modifier.size(26.dp),
                            )
                        }
                        if (friend.id != list.last().id) HorizontalDivider(Modifier.padding(start = 56.dp), color = TMTheme.colors.border)
                    }
                }
            }
        }
    }
}

/** 초대 시트 맨 위 '링크로 초대' 카드가 하는 일 */
class LinkInviteActions(
    /** 방장만 지금 링크를 끄고 새 링크로 바꿀 수 있다. */
    val canReset: Boolean,
    /** 보낼 초대 글(링크·코드)을 만든다. 실패하면 (null, 오류 문구) */
    val message: suspend () -> Pair<String?, String?>,
    /** 지금까지 보낸 링크를 끈다. 실패하면 오류 문구 */
    val reset: suspend () -> String?,
)

/**
 * 멤버 초대: 위에는 링크로 초대(카카오톡 등), 아래에는 아직 멤버가 아닌 친구 목록.
 * 받은 사람이 수락하면 멤버가 된다. add 는 초대하고, 실패하면 오류 문구를 돌려준다.
 */
@Composable
fun FriendInviteSheet(
    title: String,
    memberIds: Set<String>,
    pendingIds: Set<String>,
    isBusy: Boolean,
    linkInvite: LinkInviteActions?,
    onDismiss: () -> Unit,
    add: suspend (Friend) -> String?,
) {
    val repository = LocalTripsEnvironment.current.repository
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var friends by remember { mutableStateOf<List<Friend>?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var addingId by remember { mutableStateOf<String?>(null) }
    var invitedIds by remember { mutableStateOf(setOf<String>()) }
    var toast by remember { mutableStateOf<String?>(null) }
    var preparingLink by remember { mutableStateOf(false) }
    var confirmsReset by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        runCatching { repository.friends() }
            .onSuccess { friends = it }
            .onFailure { errorMessage = userFacingMessage(it, "친구 목록을 불러오지 못했습니다.") }
    }
    val candidates = friends.orEmpty().filterNot { it.id in memberIds }
    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Full) {
        TMSheetHeader(title, trailing = "완료" to onDismiss)
        Box(Modifier.weight(1f)) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = TMSpacing.screen, vertical = TMSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
            ) {
                errorMessage?.let { TMBanner(TMBannerStyle.Error, it) }
                if (linkInvite != null) {
                    LinkInviteCard(
                        canReset = linkInvite.canReset,
                        preparing = preparingLink,
                        enabled = !preparingLink && !isBusy,
                        onShare = {
                            scope.launch {
                                preparingLink = true
                                val (message, error) = linkInvite.message()
                                preparingLink = false
                                errorMessage = error
                                message?.let(context::shareText)
                            }
                        },
                        onReset = { confirmsReset = true },
                    )
                    Text(
                        "친구 중에서 초대", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textSecondary,
                        modifier = Modifier.padding(start = TMSpacing.xxs, top = TMSpacing.xs),
                    )
                }
                when {
                    friends == null && errorMessage == null -> TMLoading("친구 목록을 불러오는 중…")
                    friends != null && candidates.isEmpty() -> TMEmptyState(
                        Icons.Rounded.People, "초대할 친구가 없어요",
                        when {
                            !friends.isNullOrEmpty() -> "친구들이 모두 이 여행에 함께하고 있어요."
                            linkInvite != null -> "친구가 아니어도 위 링크로 초대할 수 있어요."
                            else -> "친구 탭에서 친구 코드를 공유하고\n먼저 친구를 추가해 주세요."
                        },
                    )
                    candidates.isNotEmpty() -> {
                        Column(Modifier.tmCard()) {
                            candidates.forEach { friend ->
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = TMSpacing.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                                ) {
                                    TMAvatar(friend.nickname, imageUrl = friend.profileImageUrl)
                                    val waiting = friend.id in invitedIds || friend.id in pendingIds
                                    Column(Modifier.weight(1f)) {
                                        Text(friend.nickname, style = TMTheme.type.headline, color = TMTheme.colors.textPrimary)
                                        if (waiting) {
                                            Text("수락 대기 중", style = TMTheme.type.caption, color = TMTheme.colors.textTertiary)
                                        }
                                    }
                                    TMButton(
                                        if (waiting) "다시 보내기" else "초대",
                                        {
                                            if (addingId == null) {
                                                addingId = friend.id
                                                scope.launch {
                                                    try {
                                                        errorMessage = add(friend)
                                                        if (errorMessage == null) {
                                                            invitedIds = invitedIds + friend.id
                                                            toast = if (waiting) "${friend.nickname}님에게 초대를 다시 보냈어요"
                                                            else "${friend.nickname}님에게 초대를 보냈어요"
                                                        }
                                                    } finally {
                                                        addingId = null
                                                    }
                                                }
                                            }
                                        },
                                        kind = if (waiting) TMButtonKind.Subtle else TMButtonKind.Primary,
                                        fullWidth = false, compact = true, enabled = !isBusy && addingId == null, loading = addingId == friend.id,
                                    )
                                }
                                if (friend.id != candidates.last().id) HorizontalDivider(Modifier.padding(start = 56.dp), color = TMTheme.colors.border)
                            }
                        }
                        Text(
                            "초대받은 친구가 수락하면 여행 멤버와 채팅방 대화상대에 함께 들어가요. 내보내기는 방장만 할 수 있어요.",
                            style = TMTheme.type.footnote, color = TMTheme.colors.textTertiary,
                        )
                    }
                }
            }
            TMToast(toast, onDismiss = { toast = null }, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = TMSpacing.md))
        }
    }
    if (confirmsReset && linkInvite != null) {
        TMAlert(
            "새 초대 링크로 바꿀까요?", "지금까지 보낸 링크와 초대 코드는 더 이상 쓸 수 없어요. 링크가 원하지 않는 곳에 퍼졌을 때 쓰세요.",
            "바꾸기",
            onConfirm = {
                scope.launch {
                    errorMessage = linkInvite.reset()
                    if (errorMessage == null) toast = "예전 링크를 껐어요. 다음에 보내면 새 링크가 만들어져요"
                }
            },
            onDismiss = { confirmsReset = false }, dismissText = "닫기",
        )
    }
}

/** 링크로 초대: 앱이 없거나 친구가 아닌 사람에게 카카오톡 등으로 링크를 보낸다. */
@Composable
private fun LinkInviteCard(canReset: Boolean, preparing: Boolean, enabled: Boolean, onShare: () -> Unit, onReset: () -> Unit) {
    Column(Modifier.tmCard(), verticalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(TMTheme.colors.brand.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Link, null, tint = TMTheme.colors.brand, modifier = Modifier.size(20.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("링크로 초대", style = TMTheme.type.headline, color = TMTheme.colors.textPrimary)
                Text("카카오톡 등으로 보내면 앱이 없는 사람도 가입하고 바로 초대를 받아요.", style = TMTheme.type.caption, color = TMTheme.colors.textSecondary)
            }
        }
        TMButton("초대 링크 보내기", onShare, icon = Icons.Rounded.Share, loading = preparing, enabled = enabled)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("링크는 7일 동안 쓸 수 있어요", style = TMTheme.type.caption, color = TMTheme.colors.textTertiary, modifier = Modifier.weight(1f))
            if (canReset) {
                Text(
                    "새 링크로 바꾸기", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = TMTheme.colors.textSecondary.copy(alpha = if (enabled) 1f else 0.45f),
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(enabled = enabled, role = Role.Button, onClick = onReset).padding(4.dp),
                )
            }
        }
    }
}
