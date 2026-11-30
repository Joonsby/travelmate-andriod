package com.joonsby.travelmate.feature.trips.friends

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.joonsby.travelmate.core.designsystem.SwipeAction
import com.joonsby.travelmate.core.designsystem.SwipeActionsRow
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMAppMark
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMChip
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMRefreshBox
import com.joonsby.travelmate.core.designsystem.TMScreenHeader
import com.joonsby.travelmate.core.designsystem.TMSegment
import com.joonsby.travelmate.core.designsystem.TMSegmentedControl
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextField
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMToast
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.designsystem.tmTap
import com.joonsby.travelmate.core.model.AuthUser
import com.joonsby.travelmate.core.model.ChatSender
import com.joonsby.travelmate.core.model.Friend
import com.joonsby.travelmate.core.model.FriendLinkClaim
import com.joonsby.travelmate.core.model.FriendRequest
import com.joonsby.travelmate.core.model.ReportTarget
import com.joonsby.travelmate.feature.trips.ReloadOnForeground
import com.joonsby.travelmate.feature.trips.shareText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class FriendSegment { Friends, Incoming, Outgoing }

/**
 * 친구 탭 (iOS FriendsView): 내 친구 코드 카드, 친구 추가, 친구·받은 요청·보낸 요청 목록.
 *
 * - onEditProfile: 내 프로필 시트의 "프로필 편집" (null 이면 숨김). 누르면 시트를 닫고 부른다.
 * - onReport / onBlock: 친구 프로필 ⋯ 메뉴의 신고하기·차단하기. 차단으로 친구가 목록에서 빠지면 프로필 시트는 저절로 닫힌다.
 * - pendingFriendCode: 친구 초대 링크로 받은 코드. 처리를 시작하면 onFriendCodeConsumed 를 부른다.
 * - headerActions: 머리글 오른쪽 버튼들 (iOS HomeHeaderButtons: 새 여행·알림·설정)
 */
@Composable
fun FriendsScreen(
    viewModel: FriendsViewModel = hiltViewModel(),
    onEditProfile: (() -> Unit)? = null,
    onReport: (ReportTarget) -> Unit = {},
    onBlock: (ChatSender) -> Unit = {},
    pendingFriendCode: String? = null,
    onFriendCodeConsumed: () -> Unit = {},
    headerActions: @Composable RowScope.() -> Unit = {},
) {
    val user by viewModel.user.collectAsState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val scroll = rememberScrollState()
    var segment by remember { mutableStateOf(FriendSegment.Friends) }
    var didPickInitialSegment by remember { mutableStateOf(false) }
    val showsIncoming by viewModel.badge.showsIncoming.collectAsState()
    LaunchedEffect(showsIncoming) {
        if (showsIncoming) { segment = FriendSegment.Incoming; viewModel.badge.showsIncoming.value = false }
    }
    var friendToRemove by remember { mutableStateOf<Friend?>(null) }
    var requestToCancel by remember { mutableStateOf<FriendRequest?>(null) }
    var requestToAnswer by remember { mutableStateOf<Pair<FriendRequest, Boolean>?>(null) }
    var viewingFriendId by remember { mutableStateOf<String?>(null) }
    var openRowId by remember { mutableStateOf<String?>(null) }
    var showsMyProfile by remember { mutableStateOf(false) }
    var linkRequest by remember { mutableStateOf<FriendLinkClaim?>(null) }
    val overview = viewModel.overview

    LaunchedEffect(Unit) { viewModel.load() }
    ReloadOnForeground { viewModel.load() }

    // 처음 불러왔을 때 받은 요청이 있으면 그 탭을 먼저 보여준다.
    LaunchedEffect(overview) {
        if (!didPickInitialSegment && overview != null) {
            didPickInitialSegment = true
            if (overview.incoming.isNotEmpty()) segment = FriendSegment.Incoming
        }
        // 프로필을 보던 친구가 목록에서 빠지면(차단 등) 시트를 닫는다.
        if (overview != null && viewingFriendId != null && overview.friends.none { it.id == viewingFriendId }) viewingFriendId = null
    }

    // 친구 초대 링크로 들어오면 링크를 보낸 사람의 친구 요청이 와 있게 하고, 수락할지 묻는다.
    LaunchedEffect(pendingFriendCode) {
        val code = pendingFriendCode ?: return@LaunchedEffect
        onFriendCodeConsumed()
        if (viewModel.overview == null) viewModel.load()
        val claim = viewModel.claimInvite(code) ?: return@LaunchedEffect
        segment = FriendSegment.Incoming
        linkRequest = claim
    }

    fun select(next: FriendSegment) {
        segment = next
        val empty = when (next) {
            FriendSegment.Friends -> false
            FriendSegment.Incoming -> overview?.incoming?.isEmpty() == true
            FriendSegment.Outgoing -> overview?.outgoing?.isEmpty() == true
        }
        // 비어 있는 요청 탭은 안내 카드가 아래에 잘리지 않게 맨 아래까지 내린다.
        if (empty) scope.launch {
            delay(80)
            scroll.animateScrollTo(scroll.maxValue)
        }
    }

    Box(Modifier.fillMaxSize().tmScreenBackground()) {
        Column(Modifier.fillMaxSize()) {
            TMScreenHeader("친구", trailing = headerActions)
            TMRefreshBox(onRefresh = { viewModel.load() }, modifier = Modifier.weight(1f)) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .wrapContentWidth()
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(start = TMSpacing.screen, end = TMSpacing.screen, top = TMSpacing.xs, bottom = TMSpacing.xxl),
                    verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
                ) {
                    FriendCodeCard(user, overview?.code, onShowProfile = { showsMyProfile = true })
                    AddFriendCard(viewModel)
                    viewModel.errorMessage?.let { error ->
                        TMBanner(TMBannerStyle.Error, error, actionTitle = "새로고침", onAction = { if (!viewModel.isBusy) scope.launch { viewModel.load() } })
                    }
                    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
                        TMSegmentedControl(
                            listOf(
                                TMSegment("친구", badge = "${overview?.friends?.size ?: 0}"),
                                TMSegment("받은 요청", badge = "${overview?.incoming?.size ?: 0}"),
                                TMSegment("보낸 요청", badge = "${overview?.outgoing?.size ?: 0}"),
                            ),
                            selected = segment.ordinal,
                            onSelect = { select(FriendSegment.entries[it]) },
                        )
                        if (overview != null) {
                            when (segment) {
                                FriendSegment.Friends -> FriendsList(
                                    overview.friends, openRowId, { openRowId = it }, viewModel.isBusy,
                                    onOpen = { viewingFriendId = it.id },
                                    onToggleFavorite = { friend ->
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.launch(FriendsViewModel.Action.SetFavorite(friend.id, !friend.isFavorite))
                                    },
                                    onRemove = { friendToRemove = it },
                                )
                                FriendSegment.Incoming -> IncomingList(overview.incoming, viewModel.isBusy) { request, accept -> requestToAnswer = request to accept }
                                FriendSegment.Outgoing -> OutgoingList(overview.outgoing, viewModel.isBusy) { requestToCancel = it }
                            }
                        } else if (viewModel.errorMessage == null) {
                            FriendRowSkeleton()
                        }
                    }
                }
            }
        }
        TMToast(
            viewModel.toast, onDismiss = { viewModel.toast = null },
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp), durationMillis = 2_500,
        )
    }

    // 친구 프로필: 사진·이름·상태 메시지, 여행에 초대하기, ⋯ 에서 즐겨찾기·친구 삭제·신고·차단
    val viewing = viewingFriendId?.let { id -> overview?.friends?.firstOrNull { it.id == id } }
    if (viewing != null) {
        ProfileCardSheet(
            user = ChatSender(viewing.id, viewing.nickname, viewing.profileImageUrl),
            statusMessage = viewing.statusMessage,
            isMe = false,
            onDismiss = { viewingFriendId = null },
            onReport = onReport,
            onBlock = onBlock,
            friend = FriendProfileActions(
                isFavorite = viewing.isFavorite,
                isBusy = viewModel.isBusy,
                onToggleFavorite = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    // 프로필 시트를 내린 뒤에 바꾼다. 시트에 가려 토스트와 카드가 옮겨가는 모습이 안 보이지 않게.
                    viewingFriendId = null
                    scope.launch {
                        delay(350)
                        viewModel.perform(FriendsViewModel.Action.SetFavorite(viewing.id, !viewing.isFavorite))
                    }
                },
                onRemove = { viewModel.launch(FriendsViewModel.Action.RemoveFriend(viewing.id)) },
            ),
        )
    }
    if (showsMyProfile) {
        MyProfileSheet(
            friendCode = overview?.code,
            onDismiss = { showsMyProfile = false },
            onEdit = onEditProfile?.let { edit -> { showsMyProfile = false; edit() } },
        )
    }
    linkRequest?.let { claim ->
        FriendRequestLinkSheet(
            claim,
            onAccept = { claim.requestId?.let { viewModel.perform(FriendsViewModel.Action.Accept(it)) } },
            onLater = { viewModel.toast = "‘받은 요청’에서 언제든 수락할 수 있어요" },
            onDismiss = { linkRequest = null },
        )
    }
    friendToRemove?.let { friend ->
        TMAlert(
            "${friend.nickname}님을 친구에서 삭제할까요?",
            "상대방의 친구 목록에서도 삭제돼요. 다시 친구가 되려면 요청과 수락이 필요해요.",
            "삭제",
            onConfirm = { viewModel.launch(FriendsViewModel.Action.RemoveFriend(friend.id)) },
            onDismiss = { friendToRemove = null },
            destructive = true,
        )
    }
    requestToCancel?.let { request ->
        TMAlert(
            "친구 요청을 취소할까요?",
            "${request.user.nickname}님에게 보낸 친구 요청이 취소돼요. 다시 친구가 되려면 요청을 새로 보내야 해요.",
            "요청 취소",
            onConfirm = { viewModel.launch(FriendsViewModel.Action.RemoveRequest(request.id)) },
            onDismiss = { requestToCancel = null },
            destructive = true,
            dismissText = "닫기",
        )
    }
    requestToAnswer?.let { (request, accept) ->
        val name = request.user.nickname
        TMAlert(
            if (accept) "${name}님의 친구 요청을 수락할까요?" else "${name}님의 친구 요청을 거절할까요?",
            if (accept) "수락하면 서로 친구가 되고, 여행에 바로 초대할 수 있어요." else "${name}님에게 따로 알리지 않아요.",
            if (accept) "수락" else "거절",
            onConfirm = {
                viewModel.launch(if (accept) FriendsViewModel.Action.Accept(request.id) else FriendsViewModel.Action.RemoveRequest(request.id))
            },
            onDismiss = { requestToAnswer = null },
            destructive = !accept,
        )
    }
}

// MARK: 친구 코드 카드

/** 내 친구 코드를 크게 보여주고 복사·공유할 수 있는 카드 */
@Composable
private fun FriendCodeCard(user: AuthUser?, code: String?, onShowProfile: () -> Unit) {
    val colors = TMTheme.colors
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var copiedCount by remember { mutableIntStateOf(0) }
    var showsCopied by remember { mutableStateOf(false) }
    LaunchedEffect(copiedCount) {
        if (!showsCopied) return@LaunchedEffect
        delay(2_000)
        showsCopied = false
    }
    val nickname = user?.nickname.orEmpty()
    val shape = RoundedCornerShape(TMRadius.xl)
    Column(
        Modifier
            .fillMaxWidth()
            .tmShadow(shape)
            .clip(shape)
            .background(colors.brandGradient)
            .drawBehind {
                // 은은한 비행 경로 장식
                val center = Offset(size.width / 2, size.height / 2)
                drawCircle(Color.White.copy(alpha = 0.12f), radius = 110.dp.toPx() - 13.dp.toPx(), center = center + Offset(150.dp.toPx(), (-70).dp.toPx()), style = Stroke(26.dp.toPx()))
                drawCircle(Color.White.copy(alpha = 0.08f), radius = 70.dp.toPx() - 9.dp.toPx(), center = center + Offset(170.dp.toPx(), 80.dp.toPx()), style = Stroke(18.dp.toPx()))
            }
            .padding(TMSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).tmTap(onClick = onShowProfile).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    TMAvatar(nickname.ifEmpty { " " }, imageUrl = user?.profileImageUrl)
                    Box(Modifier.size(44.dp).border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape))
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(nickname, style = TMTheme.type.headline, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        Icon(Icons.Rounded.ChevronRight, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                    }
                    Text("내 친구 코드", style = TMTheme.type.footnote, color = Color.White.copy(alpha = 0.8f))
                }
            }
            TMAppMark(32.dp)
        }

        androidx.compose.foundation.text.selection.SelectionContainer {
        Text(
            code?.let(FriendsViewModel::grouped) ?: "XXXX XXXX XXXX",
            style = TextStyleCode,
            color = if (code == null) Color.White.copy(alpha = 0.35f) else Color.White,
            maxLines = 1,
            modifier = Modifier.semantics {
                contentDescription = code?.let { "친구 코드 ${it.toList().joinToString(" ")}" } ?: "친구 코드 불러오는 중"
            },
        )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            OnGradientButton(
                if (showsCopied) "복사됨" else "복사", if (showsCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                filled = true, enabled = code != null, modifier = Modifier.weight(1f),
            ) {
                code ?: return@OnGradientButton
                context.copyText(code)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                copiedCount++
                showsCopied = true
            }
            if (code != null) {
                OnGradientButton("공유", Icons.Rounded.Share, filled = false, enabled = true, modifier = Modifier.weight(1f)) {
                    context.shareText(FriendInvite.message(code))
                }
            }
        }

        Text("친구가 이 코드를 입력하면 친구 요청이 와요.", style = TMTheme.type.footnote, color = Color.White.copy(alpha = 0.85f))
    }
}

private val TextStyleCode = androidx.compose.ui.text.TextStyle(
    fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 28.sp, letterSpacing = 2.sp,
)

/** 그라데이션 카드 위에 놓이는 버튼 (흰 배경 / 반투명) */
@Composable
private fun OnGradientButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    filled: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tint = if (filled) TMTheme.colors.ink else Color.White
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(if (filled) Color.White else Color.White.copy(alpha = 0.2f))
            .tmTap(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = TMSpacing.md),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = tint)
    }
}

// MARK: 친구 추가

@Composable
private fun AddFriendCard(viewModel: FriendsViewModel) {
    Column(Modifier.fillMaxWidth().tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
        TMTextField(
            label = "친구 추가",
            value = viewModel.codeInput,
            onValueChange = viewModel::updateCode,
            placeholder = "친구 코드 12자리",
            icon = Icons.Rounded.PersonAdd,
            helper = "${viewModel.normalizedCode.length}/12자 · 영문 A–F와 숫자",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (viewModel.canSend) viewModel.launch(FriendsViewModel.Action.Send) }),
            trailing = {
                // 붙여넣기 (iOS PasteButton): 공백·하이픈을 빼고 대문자 12자
                val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(TMTheme.colors.brand)
                        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "붙여넣기") {
                            val pasted = clipboard.getText()?.text.orEmpty()
                            viewModel.updateCode(pasted.uppercase().filter { !it.isWhitespace() && it != '-' }.take(12))
                        },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.ContentPaste, "붙여넣기", tint = Color.White, modifier = Modifier.size(16.dp)) }
            },
        )
        TMButton("친구 요청 보내기", { viewModel.launch(FriendsViewModel.Action.Send) }, icon = Icons.AutoMirrored.Rounded.Send, enabled = viewModel.canSend)
    }
}

// MARK: 목록

/** 친구 목록: 즐겨찾기를 맨 위에 따로 모은다. 왼쪽으로 밀거나 길게 누르면 즐겨찾기·삭제, 누르면 프로필. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FriendsList(
    friends: List<Friend>,
    openRowId: String?,
    onOpenRowChange: (String?) -> Unit,
    isBusy: Boolean,
    onOpen: (Friend) -> Unit,
    onToggleFavorite: (Friend) -> Unit,
    onRemove: (Friend) -> Unit,
) {
    if (friends.isEmpty()) {
        EmptyCard(Icons.Rounded.People, "아직 친구가 없어요", "위의 친구 코드를 공유하고\n함께 여행할 첫 친구를 추가해 보세요.")
        return
    }
    val favorites = friends.filter { it.isFavorite }
    val others = friends.filter { !it.isFavorite }
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        if (favorites.isNotEmpty()) {
            GroupLabel("즐겨찾기", favorites.size)
            favorites.forEach { FriendCard(it, openRowId, onOpenRowChange, isBusy, onOpen, onToggleFavorite, onRemove) }
        }
        if (others.isNotEmpty()) {
            if (favorites.isNotEmpty()) GroupLabel("친구", others.size, Modifier.padding(top = TMSpacing.xs))
            others.forEach { FriendCard(it, openRowId, onOpenRowChange, isBusy, onOpen, onToggleFavorite, onRemove) }
        }
        Text("왼쪽으로 밀면 즐겨찾기하거나 삭제할 수 있어요.", style = TMTheme.type.caption, color = TMTheme.colors.textTertiary)
    }
}

@Composable
private fun GroupLabel(title: String, count: Int, modifier: Modifier = Modifier) {
    Row(modifier.padding(start = TMSpacing.xxs), horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
        Text(title, style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textSecondary)
        Text("$count", style = TMTheme.type.footnote, color = TMTheme.colors.textTertiary)
    }
}

/** 친구 카드. 왼쪽으로 밀면 카드가 통째로 밀리고 그 자리에 즐겨찾기·삭제 버튼이 나타난다. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FriendCard(
    friend: Friend,
    openRowId: String?,
    onOpenRowChange: (String?) -> Unit,
    isBusy: Boolean,
    onOpen: (Friend) -> Unit,
    onToggleFavorite: (Friend) -> Unit,
    onRemove: (Friend) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var menuOpen by remember { mutableStateOf(false) }
    val favoriteTitle = if (friend.isFavorite) "즐겨찾기 해제" else "즐겨찾기"
    val favoriteIcon = if (friend.isFavorite) Icons.Rounded.StarOutline else Icons.Rounded.Star
    val actions = listOf(
        SwipeAction(favoriteTitle, favoriteIcon, FavoriteTint) { onToggleFavorite(friend) },
        SwipeAction("친구 삭제", Icons.Rounded.Delete, TMTheme.colors.danger) { onRemove(friend) },
    )
    SwipeActionsRow(friend.id, openRowId, onOpenRowChange, actions, enabled = !isBusy) {
        Box {
            FriendRow(
                friend, friend.statusMessage?.takeIf { it.isNotBlank() } ?: "함께 여행할 수 있어요",
                Modifier
                    .tmCard(padding = 0.dp)
                    .combinedClickable(
                        interactionSource = null, indication = null, role = Role.Button,
                        onClickLabel = "프로필을 봅니다", onLongClickLabel = "메뉴",
                        onLongClick = {
                            if (!isBusy) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuOpen = true
                            }
                        },
                        onClick = { if (openRowId != null) onOpenRowChange(null) else onOpen(friend) },
                    )
                    .padding(vertical = TMSpacing.sm, horizontal = TMSpacing.md),
            ) {
                if (friend.isFavorite) Icon(Icons.Rounded.Star, "즐겨찾기", tint = FavoriteTint, modifier = Modifier.size(16.dp))
            }
            TMDropdownMenu(
                menuOpen, { menuOpen = false },
                listOf(
                    TMMenuItem(favoriteTitle, favoriteIcon) { onToggleFavorite(friend) },
                    TMMenuItem("친구 삭제", Icons.Rounded.Delete, destructive = true) { onRemove(friend) },
                ),
            )
        }
    }
}

@Composable
private fun FriendRow(friend: Friend, subtitle: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
        TMAvatar(friend.nickname, imageUrl = friend.profileImageUrl)
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(friend.nickname, style = TMTheme.type.headline, color = TMTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

@Composable
private fun IncomingList(requests: List<FriendRequest>, isBusy: Boolean, onAnswer: (FriendRequest, Boolean) -> Unit) {
    if (requests.isEmpty()) {
        EmptyCard(Icons.Rounded.Inbox, "받은 요청이 없어요", "친구가 내 코드로 요청을 보내면 여기에 표시돼요.")
        return
    }
    RowsCard(requests) { request ->
        Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            FriendRow(request.user, "나에게 친구 요청을 보냈어요")
            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                TMButton("수락", { onAnswer(request, true) }, Modifier.weight(1f), compact = true, enabled = !isBusy)
                TMButton("거절", { onAnswer(request, false) }, Modifier.weight(1f), kind = TMButtonKind.Destructive, compact = true, enabled = !isBusy)
            }
        }
    }
}

@Composable
private fun OutgoingList(requests: List<FriendRequest>, isBusy: Boolean, onCancel: (FriendRequest) -> Unit) {
    if (requests.isEmpty()) {
        EmptyCard(Icons.AutoMirrored.Rounded.Send, "보낸 요청이 없어요", "친구 코드를 입력해 친구 요청을 보내 보세요.")
        return
    }
    RowsCard(requests) { request ->
        FriendRow(request.user, "요청을 보냈어요") {
            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                TMChip("대기 중", icon = Icons.Rounded.Schedule, tint = TMTheme.colors.highlight)
                TMButton("취소", { onCancel(request) }, kind = TMButtonKind.Subtle, fullWidth = false, compact = true, enabled = !isBusy)
            }
        }
    }
}

@Composable
private fun RowsCard(items: List<FriendRequest>, row: @Composable (FriendRequest) -> Unit) {
    Column(Modifier.fillMaxWidth().tmCard(padding = TMSpacing.md)) {
        items.forEachIndexed { index, item ->
            Box(Modifier.padding(vertical = TMSpacing.xs)) { row(item) }
            if (index < items.lastIndex) HorizontalDivider(Modifier.padding(start = 56.dp), color = TMTheme.colors.border)
        }
    }
}

@Composable
private fun EmptyCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, message: String) {
    Box(Modifier.fillMaxWidth().tmCard().padding(vertical = TMSpacing.md), contentAlignment = Alignment.Center) {
        TMEmptyState(icon, title, message)
    }
}

@Composable
private fun FriendRowSkeleton() {
    val muted = TMTheme.colors.surfaceMuted
    Column(
        Modifier.fillMaxWidth().tmCard().semantics(mergeDescendants = true) { contentDescription = "친구 목록을 불러오는 중" },
        verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
    ) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).background(muted, CircleShape))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(80.dp, 16.dp).background(muted, RoundedCornerShape(4.dp)))
                    Box(Modifier.size(140.dp, 12.dp).background(muted, RoundedCornerShape(4.dp)))
                }
            }
        }
    }
}

