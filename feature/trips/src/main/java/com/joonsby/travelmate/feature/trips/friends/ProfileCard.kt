package com.joonsby.travelmate.feature.trips.friends

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMChip
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMIconButton
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmColor
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.designsystem.tmTap
import com.joonsby.travelmate.core.model.ChatSender
import com.joonsby.travelmate.core.model.ReportTarget
import com.joonsby.travelmate.feature.trips.StatusBarIcons
import com.joonsby.travelmate.feature.trips.chat.ChatViewModel
import com.joonsby.travelmate.feature.trips.chat.ProfileTripInviteButton

/** 친구 초대로 공유하는 글과 링크 (iOS FriendInvite · InviteLink.url) */
object FriendInvite {
    private const val HOST = "api-travelmate.fit-plate.com"

    fun url(code: String): String = "https://$HOST/invite/$code"

    fun message(code: String): String =
        "여행짜자에서 함께 여행 계획 세워요!\n" +
            "내 친구 코드: $code\n" +
            "\n" +
            "링크를 누르고 가입하면 내 친구 요청이 와 있어요.\n" +
            "친구 추가하기: ${url(code)}"
}

/** 즐겨찾기 별 색 (iOS FriendsView.favoriteTint) */
val FavoriteTint = tmColor(0xF2B21B)

/** 프로필 사진 지름 */
val ProfileCardAvatarSize = 88.dp

/**
 * 프로필 카드: 사진, 이름(옆에 배지), 상태 메시지, 아래쪽 버튼 줄 (iOS ProfileCard).
 * 내 프로필·친구 프로필·대화상대 프로필이 모두 이 카드를 쓴다.
 */
@Composable
fun ProfileCard(
    name: String,
    avatar: @Composable () -> Unit,
    badges: @Composable RowScope.() -> Unit = {},
    status: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {},
) {
    Column(
        Modifier.fillMaxWidth().padding(start = TMSpacing.screen, end = TMSpacing.screen, top = TMSpacing.xxs, bottom = TMSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        avatar()
        Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = TMTheme.type.titleSmall, color = TMTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            badges()
        }
        status()
        Box(Modifier.fillMaxWidth().padding(top = TMSpacing.xs), contentAlignment = Alignment.Center) { actions() }
    }
}

/** 카드의 사진 (테두리·그림자). 사진이 있으면 누를 수 있다. */
@Composable
fun ProfileCardAvatar(name: String, imageUrl: String?, onTap: () -> Unit = {}) {
    Box(
        Modifier
            .size(ProfileCardAvatarSize)
            .tmShadow(CircleShape)
            .tmTap(enabled = imageUrl != null, onClick = onTap)
            .semantics { contentDescription = "$name 프로필 사진" },
    ) {
        TMAvatar(name, size = ProfileCardAvatarSize, imageUrl = imageUrl)
        Box(Modifier.matchParentSize().border(3.dp, TMTheme.colors.surface, CircleShape))
    }
}


/** 다른 사람 프로필의 상태 메시지 (없으면 흐린 안내 글) */
@Composable
fun ProfileCardStatusText(message: String?, placeholder: String = "상태 메시지가 없어요.") {
    val text = message?.takeIf { it.isNotBlank() }
    Text(
        text ?: placeholder,
        style = TMTheme.type.subheadline,
        color = if (text == null) TMTheme.colors.textTertiary else TMTheme.colors.textSecondary,
        textAlign = TextAlign.Center,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * 내 상태 메시지 자리 (iOS MyStatusMessageChip): 없으면 점선 "+ 상태 메시지 추가", 있으면 연한 바탕 칩에 글과 연필.
 */
@Composable
fun MyStatusMessageChip(message: String?, modifier: Modifier = Modifier, centered: Boolean = false) {
    val colors = TMTheme.colors
    val text = message?.takeIf { it.isNotBlank() }
    if (text != null) {
        Row(
            modifier
                .background(colors.surfaceMuted, RoundedCornerShape(TMRadius.md))
                .padding(horizontal = TMSpacing.sm, vertical = TMSpacing.xs)
                .semantics(mergeDescendants = true) { contentDescription = "상태 메시지 $text" },
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text, style = TMTheme.type.subheadline, color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis,
                textAlign = if (centered) TextAlign.Center else TextAlign.Start, modifier = Modifier.weight(1f, fill = false),
            )
            Icon(Icons.Rounded.Edit, null, tint = colors.brand, modifier = Modifier.size(15.dp))
        }
    } else {
        val dash = colors.brand.copy(alpha = 0.6f)
        Row(
            modifier
                .drawBehind {
                    drawRoundRect(
                        dash, cornerRadius = CornerRadius(size.height / 2),
                        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                    )
                }
                .padding(horizontal = TMSpacing.sm, vertical = TMSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Add, null, tint = colors.brand, modifier = Modifier.size(15.dp))
            Text("상태 메시지 추가", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.brand)
        }
    }
}

/**
 * 프로필 카드를 담는 시트 (내용 높이에 맞춘다). 위쪽 줄: 왼쪽 [leading](메뉴·칩), 오른쪽 "닫기".
 */
@Composable
fun ProfileCardSheetFrame(
    onDismiss: () -> Unit,
    leading: @Composable () -> Unit = {},
    dismissible: Boolean = true,
    page: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Wrap, dismissible = dismissible) {
        SheetPages(page) {
            Column {
                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = TMSpacing.xs)) {
                    Box(Modifier.align(Alignment.CenterStart)) { leading() }
                    TMTextButton("닫기", onDismiss, Modifier.align(Alignment.CenterEnd), bold = true)
                }
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = TMSpacing.md)) { content() }
            }
        }
    }
}

/** 시트 안에서 화면 하나를 오른쪽에서 밀어 넣는다 (iOS 시트 안 navigationDestination). page 가 null 이면 content */
@Composable
internal fun SheetPages(page: (@Composable () -> Unit)?, content: @Composable () -> Unit) {
    // 닫히는 동안에도 밀려 나가는 화면을 그리도록 마지막 page 를 들고 있는다
    var last by remember { mutableStateOf(page) }
    if (page != null) last = page
    androidx.compose.animation.AnimatedContent(
        targetState = page != null,
        transitionSpec = {
            if (targetState) androidx.compose.animation.slideInHorizontally { it } togetherWith androidx.compose.animation.slideOutHorizontally { -it / 3 }
            else androidx.compose.animation.slideInHorizontally { -it / 3 } togetherWith androidx.compose.animation.slideOutHorizontally { it }
        },
        label = "sheet-page",
    ) { showsPage ->
        if (showsPage) last?.invoke() else content()
    }
}

/** 프로필 사진 크게 보기 (내 정보 탭과 같은 뷰어: 확대·밀어 닫기·저장·공유) */
@Composable
fun ProfilePhotoViewer(imageUrl: String, name: String = "", onDismiss: () -> Unit) {
    com.joonsby.travelmate.feature.trips.profile.ProfilePhotoViewer(imageUrl, name, onDismiss)
}

/**
 * 친구 프로필에서만 쓰는 것 (iOS FriendProfileSheet): 이름 옆 별, 아래쪽 "여행에 초대하기", ⋯ 메뉴의 즐겨찾기·친구 삭제.
 * onToggleFavorite·onRemove 는 시트를 닫는 것까지 맡지 않는다 (onRemove 뒤에는 시트가 스스로 닫힌다).
 */
data class FriendProfileActions(
    val isFavorite: Boolean,
    val isBusy: Boolean,
    val onToggleFavorite: () -> Unit,
    val onRemove: () -> Unit,
)

/**
 * 다른 사람·나의 프로필 카드 시트 (iOS MemberProfileSheet / FriendProfileSheet).
 *
 * - isMe: 이름 옆 "나" 칩, 상태 메시지 안내가 "내 정보에서 상태 메시지를 쓸 수 있어요.", ⋯ 메뉴 없음
 * - isOwner: 이름 옆 방장 표시 (여행 대화상대)
 * - friend: 친구 탭에서 열 때만 넘긴다 → 별 배지, "여행에 초대하기"(ProfileTripInviteButton), 메뉴에 즐겨찾기·친구 삭제.
 *   null 이면(채팅방 대화상대) iOS 처럼 아래쪽 버튼이 없다.
 * - ⋯ 메뉴의 "신고하기"는 onReport(ReportTarget.User(user)), "차단하기"는 onBlock(user) 만 부른다.
 *   신고 시트·차단 확인과 차단 뒤 시트 닫기는 부르는 쪽이 맡는다.
 */
@Composable
fun ProfileCardSheet(
    user: ChatSender,
    statusMessage: String?,
    isMe: Boolean,
    onDismiss: () -> Unit,
    onReport: (ReportTarget) -> Unit,
    onBlock: (ChatSender) -> Unit,
    isOwner: Boolean = false,
    friend: FriendProfileActions? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var confirmsRemove by remember { mutableStateOf(false) }
    var showsPhoto by remember { mutableStateOf(false) }

    ProfileCardSheetFrame(
        onDismiss = onDismiss,
        leading = {
            if (!isMe) {
                Box {
                    TMIconButton(Icons.Rounded.MoreHoriz, "${user.nickname}님 관리", { menuOpen = true }, enabled = friend?.isBusy != true)
                    val items = buildList {
                        if (friend != null) {
                            add(
                                TMMenuItem(
                                    if (friend.isFavorite) "즐겨찾기 해제" else "즐겨찾기 추가",
                                    if (friend.isFavorite) Icons.Rounded.StarOutline else Icons.Rounded.Star,
                                    onClick = friend.onToggleFavorite,
                                ),
                            )
                            add(TMMenuItem("친구 삭제", Icons.Rounded.PersonRemove, destructive = true) { confirmsRemove = true })
                        }
                        add(TMMenuItem("신고하기", Icons.Rounded.Flag, dividerBefore = friend != null) { onReport(ReportTarget.User(user)) })
                        add(TMMenuItem("차단하기", Icons.Rounded.Block, destructive = true) { onBlock(user) })
                    }
                    TMDropdownMenu(menuOpen, { menuOpen = false }, items)
                }
            }
        },
    ) {
        ProfileCard(
            name = user.nickname,
            avatar = { ProfileCardAvatar(user.nickname, user.profileImageUrl) { showsPhoto = true } },
            badges = {
                if (friend?.isFavorite == true) {
                    Icon(Icons.Rounded.Star, "즐겨찾기", tint = FavoriteTint, modifier = Modifier.size(20.dp))
                }
                if (isOwner) {
                    Icon(com.joonsby.travelmate.core.designsystem.TMIcons.Crown, "방장", tint = TMTheme.colors.highlight, modifier = Modifier.size(20.dp))
                }
                if (isMe) TMChip("나", tint = TMTheme.colors.brand)
            },
            status = {
                ProfileCardStatusText(
                    statusMessage,
                    placeholder = if (isMe) "내 정보에서 상태 메시지를 쓸 수 있어요." else "상태 메시지가 없어요.",
                )
            },
            actions = {
                if (friend != null && !isMe) {
                    val store = hiltViewModel<ChatViewModel>().store
                    ProfileTripInviteButton(store, user)
                }
            },
        )
    }
    if (confirmsRemove && friend != null) {
        TMAlert(
            title = "${user.nickname}님을 친구에서 삭제할까요?",
            message = "상대방의 친구 목록에서도 삭제돼요. 다시 친구가 되려면 요청과 수락이 필요해요.",
            confirmText = "삭제",
            onConfirm = {
                friend.onRemove()
                onDismiss()
            },
            onDismiss = { confirmsRemove = false },
            destructive = true,
        )
    }
    if (showsPhoto) user.profileImageUrl?.let { ProfilePhotoViewer(it, user.nickname) { showsPhoto = false } }
}
