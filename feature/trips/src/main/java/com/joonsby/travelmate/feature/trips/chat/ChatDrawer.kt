package com.joonsby.travelmate.feature.trips.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.feature.trips.StatusBarIcons
import com.joonsby.travelmate.feature.trips.editor.FriendInviteSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 서랍 안에서 밀어 넣는 화면 (iOS ChatSidebar.Page 중 media·files·links·settings) */
internal enum class ChatDrawerPage { Media, Files, Links, Settings, Board }

/**
 * 오른쪽에서 밀려 나오는 채팅방 서랍 (iOS ChatSidebar + SidebarDrawer).
 * 사진·동영상 / 파일 / 링크 모아 보기, 공지·게시판, 채팅방 알림, 대화상대·초대, 채팅 목록에서 숨기기.
 *
 * - onOpenMedia: 사진·동영상 썸네일이나 파일을 누르면. 사진 묶음은 그 한 장만 담은 메시지(id = "원래id#순번")를 넘긴다.
 * - onOpenBoard: 공지·게시판 카드를 누르면 (서랍은 닫지 않는다 — 부르는 쪽이 정한다)
 * - boardPage: 있으면 공지·게시판을 서랍 안으로 밀어 넣어 보여 준다 (iOS 와 같음). onOpenBoard 대신 쓴다
 * - onJumpToMessage: iOS 서랍에는 없는 동작이라 지금은 쓰지 않는다 (나중에 공지 이력을 서랍 안에 둘 때용)
 * - onLeft: 채팅 목록에서 숨기고 나면 (iOS 와 같이 채팅방 화면을 닫으라는 뜻)
 * - onOpenTrip: 있으면 위쪽 '여행 이름 · 목적지'를 눌러 그 여행을 연다
 * - showsHideCard: 여행 화면에서 연 채팅방이면 false (맨 아래 숨기기 카드를 뺀다)
 */
@Composable
fun ChatDrawer(
    store: ChatStore,
    tripId: String,
    onDismiss: () -> Unit,
    onOpenMedia: (ChatMessage) -> Unit,
    onOpenBoard: () -> Unit,
    onJumpToMessage: (String) -> Unit,
    onLeft: () -> Unit,
    onOpenTrip: (() -> Unit)?,
    showsHideCard: Boolean = true,
    onOpenProfile: (com.joonsby.travelmate.core.model.TripMember) -> Unit = {},
    background: ChatBackground = ChatBackground.Standard,
    onBackgroundChange: (ChatBackground) -> Unit = {},
    boardPage: (@Composable (onBack: () -> Unit) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var pages by remember { mutableStateOf<List<ChatDrawerPage>>(emptyList()) }
    // 0 = 다 나옴, 1 = 오른쪽 밖으로 숨음
    val hidden = remember { Animatable(1f) }
    var widthPx by remember { mutableFloatStateOf(1f) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { hidden.animateTo(0f, tween(300)) }

    fun close(after: () -> Unit = onDismiss) {
        if (closing) return
        closing = true
        scope.launch {
            hidden.animateTo(1f, tween(250))
            after()
        }
    }

    Dialog(
        onDismissRequest = { if (pages.isNotEmpty()) pages = pages.dropLast(1) else close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false),
    ) {
        // 창 자체의 어둡게 하기는 끄고, 서랍과 함께 움직이는 바탕을 직접 그린다.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        StatusBarIcons(dark = !TMTheme.colors.isDark)
        val density = LocalDensity.current
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 1f - hidden.value }
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(interactionSource = null, indication = null, onClickLabel = "서랍 닫기") { close() },
            )
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .graphicsLayer { translationX = hidden.value * widthPx }
                    .background(TMTheme.colors.background)
                    // 오른쪽으로 밀면 따라오고, 충분히(90dp) 밀었거나 빠르게 밀면 닫힌다. 안쪽 화면을 밀어 넣은 동안에는 끈다.
                    .draggable(
                        rememberDraggableState { delta -> scope.launch { hidden.snapTo((hidden.value + delta / widthPx).coerceIn(0f, 1f)) } },
                        Orientation.Horizontal,
                        enabled = pages.isEmpty() && !closing,
                        onDragStopped = { velocity ->
                            val dragged = hidden.value * widthPx
                            if (dragged > with(density) { 90.dp.toPx() } || velocity > with(density) { 900.dp.toPx() }) close()
                            else hidden.animateTo(0f, tween(200))
                        },
                    ),
            ) {
                AnimatedContent(
                    targetState = pages.lastOrNull(),
                    transitionSpec = {
                        val forward = targetState != null && (initialState == null || pages.size > 1)
                        if (forward) slideInHorizontally(tween(260)) { it } togetherWith slideOutHorizontally(tween(260)) { -it / 3 }
                        else slideInHorizontally(tween(260)) { -it / 3 } togetherWith slideOutHorizontally(tween(260)) { it }
                    },
                    label = "drawer-page",
                ) { page ->
                    val back = { pages = pages.dropLast(1) }
                    when (page) {
                        null -> ChatDrawerHome(
                            store = store, tripId = tripId, showsHideCard = showsHideCard,
                            onClose = { close() },
                            onPush = { pages = pages + it },
                            onOpenMedia = onOpenMedia,
                            onOpenBoard = if (boardPage != null) { { pages = pages + ChatDrawerPage.Board } } else onOpenBoard,
                            onOpenTrip = onOpenTrip,
                            onLeft = { close(onLeft) },
                            onOpenProfile = onOpenProfile,
                        )
                        ChatDrawerPage.Media -> ChatDrawerMediaPage(store, tripId, onBack = back, onOpenMedia = onOpenMedia)
                        ChatDrawerPage.Files -> ChatDrawerListPage(store, tripId, type = "file", title = "파일", onBack = back, onOpenMedia = onOpenMedia)
                        ChatDrawerPage.Links -> ChatDrawerListPage(store, tripId, type = "link", title = "링크", onBack = back, onOpenMedia = onOpenMedia)
                        ChatDrawerPage.Settings -> ChatRoomSettingsPage(background, onBackgroundChange, onBack = back)
                        ChatDrawerPage.Board -> boardPage?.invoke(back)
                    }
                }
            }
        }
    }
}

/** 서랍 첫 화면 */
@Composable
private fun ChatDrawerHome(
    store: ChatStore,
    tripId: String,
    showsHideCard: Boolean,
    onClose: () -> Unit,
    onPush: (ChatDrawerPage) -> Unit,
    onOpenMedia: (ChatMessage) -> Unit,
    onOpenBoard: () -> Unit,
    onOpenTrip: (() -> Unit)?,
    onLeft: () -> Unit,
    onOpenProfile: (com.joonsby.travelmate.core.model.TripMember) -> Unit,
) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val scope = rememberCoroutineScope()
    val room = store.room(tripId)
    val summary = store.summary(tripId)
    val isHidden = summary?.isHidden == true
    var media by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var invites by remember { mutableStateOf(false) }
    var confirmsHide by remember { mutableStateOf(false) }

    LaunchedEffect(tripId) {
        media = try {
            store.media("media", tripId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun setMuted(muted: Boolean) {
        scope.launch { error = store.setMuted(muted, tripId) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(TMSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
    ) {
        // 위쪽: 뒤로(서랍 닫기) · 제목 · 알림 켜고 끄기 · 채팅방 설정
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            DrawerCircleButton(Icons.AutoMirrored.Rounded.ArrowBackIos, "채팅방으로 돌아가기", colors.textPrimary, onClose)
            Column(
                Modifier.weight(1f).then(if (onOpenTrip != null) Modifier.clickable(onClickLabel = "여행 열기", onClick = onOpenTrip) else Modifier),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text("채팅방 서랍", style = type.headline, color = colors.textPrimary)
                if (summary != null) {
                    Text(
                        "${summary.title} · ${summary.destination}", style = type.caption, color = colors.textSecondary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            DrawerCircleButton(
                if (room.muted) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications,
                if (room.muted) "알림 켜기" else "알림 끄기",
                if (room.muted) colors.textTertiary else colors.brand,
            ) { setMuted(!room.muted) }
            DrawerCircleButton(Icons.Rounded.Settings, "채팅방 설정", colors.textSecondary) { onPush(ChatDrawerPage.Settings) }
        }

        // 사진·동영상: 최근 8칸. 카드 빈 곳을 누르면 모아 보기, 썸네일은 그 사진을 크게 본다.
        Column(
            Modifier
                .fillMaxWidth()
                .tmCard(padding = TMSpacing.md)
                .clickable(interactionSource = null, indication = null, onClickLabel = "사진·동영상 모아 보기") { onPush(ChatDrawerPage.Media) },
            verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Icon(Icons.Rounded.PhotoLibrary, null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                Text("사진·동영상", style = type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
            }
            val parts = remember(media) { media.flatMap(::chatDrawerMediaParts).take(8) }
            if (parts.isEmpty()) {
                Text("아직 주고받은 사진·동영상이 없어요.", style = type.caption, color = colors.textTertiary)
            } else {
                parts.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { part ->
                            ChatDrawerThumbnail(store, part, Modifier.weight(1f), radius = 6) { onOpenMedia(part) }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        Column(Modifier.fillMaxWidth().tmCard(padding = TMSpacing.sm)) {
            DrawerRow("파일", Icons.Rounded.Description) { onPush(ChatDrawerPage.Files) }
            HorizontalDivider(color = colors.border)
            DrawerRow("링크", Icons.Rounded.Link) { onPush(ChatDrawerPage.Links) }
        }

        // 공지·게시판: 누르면 지금까지 걸었던 공지와 게시글을 모아 본다.
        Column(
            Modifier.fillMaxWidth().tmCard(padding = TMSpacing.md).clickable(role = Role.Button, onClick = onOpenBoard),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
                Icon(Icons.Rounded.Campaign, null, tint = colors.brand, modifier = Modifier.size(18.dp))
                Text("공지·게시판", style = type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.brand, modifier = Modifier.weight(1f))
                Text("모아 보기", style = type.caption, color = colors.textTertiary)
                Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
            }
            val pinned = room.pinned
            if (pinned != null) {
                val noticeMedia = chatDrawerNoticeMedia(pinned)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                    if (noticeMedia != null) {
                        Box(Modifier.size(44.dp)) {
                            ChatDrawerThumbnail(store, noticeMedia.first, Modifier.fillMaxSize(), radius = 8, onClick = null)
                            if (noticeMedia.count > 1) {
                                Text(
                                    "${noticeMedia.count}", style = type.caption.copy(fontWeight = FontWeight.Bold), color = Color.White,
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp)
                                        .clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 5.dp),
                                )
                            }
                        }
                    }
                    Text(
                        noticeMedia?.label ?: if (pinned.isCard) pinned.payload?.title ?: pinned.body else pinned.body,
                        style = type.subheadline, color = colors.textPrimary, maxLines = 4, overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text("지금 걸린 공지가 없어요.", style = type.subheadline, color = colors.textTertiary)
            }
        }

        // 채팅방 알림 켜고 끄기 (위쪽 종 버튼과 같다)
        Row(
            Modifier.fillMaxWidth().tmCard(padding = TMSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            Icon(
                if (room.muted) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications, null,
                tint = if (room.muted) colors.textTertiary else colors.brand, modifier = Modifier.size(22.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("채팅방 알림", style = type.body, color = colors.textPrimary)
                Text(
                    if (room.muted) "알림을 끈 방은 안 읽은 수가 탭 배지에서 빠져요." else "새 메시지가 오면 알려 드려요.",
                    style = type.caption, color = colors.textTertiary,
                )
            }
            Switch(!room.muted, { on -> setMuted(!on) }, colors = SwitchDefaults.colors(checkedTrackColor = colors.brand))
        }

        // 대화상대
        Column(Modifier.fillMaxWidth().tmCard(padding = TMSpacing.md), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            Text("대화상대 ${room.members.size}", style = type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
            // 대화상대 초대 = 여행 멤버로 추가 (멤버라면 누구나, 내 친구만). 1:1 채팅방에는 초대하지 않는다.
            if (summary?.isDirect != true) {
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { invites = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(colors.brand.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PersonAdd, null, tint = colors.brand, modifier = Modifier.size(20.dp))
                    }
                    Text("대화상대 초대", style = type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.brand)
                }
            }
            room.members.forEach { member ->
                Row(
                    Modifier.fillMaxWidth().clickable(onClickLabel = "프로필 보기") { onOpenProfile(member) }.semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                ) {
                    TMAvatar(member.nickname, size = 40.dp, imageUrl = member.profileImageUrl)
                    Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(member.nickname, style = type.subheadline, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        member.statusMessage?.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = type.caption, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (member.id == store.currentUserId) {
                        Text(
                            "나", style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.onBrand,
                            modifier = Modifier.clip(CircleShape).background(colors.textTertiary).padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (member.isOwner) {
                        Icon(com.joonsby.travelmate.core.designsystem.TMIcons.Crown, "방장", tint = colors.highlight, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Text("초대한 친구는 여행 멤버에도 함께 추가돼요. 내보내기는 방장만 할 수 있어요.", style = type.caption, color = colors.textTertiary)
        }

        error?.let { TMBanner(TMBannerStyle.Error, it, onClose = { error = null }) }

        // 맨 아래: 채팅 목록에서 숨기기 / (숨긴 방이면) 다시 보이기. 채팅방은 여행에 딸려 있어 여기서 나가지 않는다.
        if (showsHideCard) {
            val tint = if (isHidden) colors.brand else colors.textSecondary
            Row(
                Modifier
                    .fillMaxWidth()
                    .tmCard(padding = TMSpacing.md)
                    .clickable(role = Role.Button) {
                        if (isHidden) {
                            // 다시 보이기는 되돌릴 일이 없어 묻지 않고 바로 한다.
                            scope.launch { store.setRoomsHidden(setOf(tripId), false)?.let { error = it } }
                        } else {
                            confirmsHide = true
                        }
                    }
                    .heightIn(min = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
            ) {
                Icon(if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, null, tint = tint, modifier = Modifier.size(20.dp))
                Text(
                    if (isHidden) "채팅 목록에 다시 보이기" else "채팅 목록에서 숨기기",
                    style = type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = tint,
                )
            }
        }
    }

    if (invites) {
        FriendInviteSheet(
            title = "대화상대 초대",
            memberIds = room.members.map { it.id }.toSet(),
            pendingIds = emptySet(),
            isBusy = false,
            linkInvite = null,
            onDismiss = { invites = false },
            add = { friend -> store.invite(friend, tripId) },
        )
    }

    if (confirmsHide) {
        TMAlert(
            title = "채팅 목록에서 숨길까요?",
            message = "‘지난·숨긴 채팅방’으로 옮겨져요. 여행에서 나가는 건 아니라서 일정·경비와 채팅은 그대로예요.",
            confirmText = "숨기기",
            onConfirm = {
                scope.launch {
                    val failure = store.setRoomsHidden(setOf(tripId), true)
                    if (failure != null) error = failure else onLeft()
                }
            },
            onDismiss = { confirmsHide = false },
        )
    }
}

/** 위쪽 원형 버튼 (36dp) */
@Composable
private fun DrawerCircleButton(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(TMTheme.colors.surfaceMuted)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(if (icon == Icons.AutoMirrored.Rounded.ArrowBackIos) 20.dp else 18.dp))
    }
}

/** 파일·링크 줄 */
@Composable
private fun DrawerRow(title: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = TMSpacing.sm, horizontal = TMSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        Icon(icon, null, tint = TMTheme.colors.textPrimary, modifier = Modifier.size(20.dp))
        Text(title, style = TMTheme.type.subheadline, color = TMTheme.colors.textPrimary, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, null, tint = TMTheme.colors.textTertiary, modifier = Modifier.size(18.dp))
    }
}

/** 사진 묶음은 한 장씩 나눈다 (iOS ChatMessage.mediaParts). 묶음이 아니면 그 메시지 하나. */
internal fun chatDrawerMediaParts(message: ChatMessage): List<ChatMessage> {
    val items = message.payload?.items
    if (!message.isAlbum || items == null) return listOf(message)
    return items.mapIndexed { index, item ->
        message.copy(
            id = "${message.id}#$index",
            kind = item.kind ?: "photo",
            payload = com.joonsby.travelmate.core.model.ChatCardPayload(
                fileId = item.fileId, fileName = item.fileName, contentType = item.contentType, size = item.size,
                width = item.width, height = item.height, duration = item.duration, url = item.url,
            ),
        )
    }
}

/** 공지 미리보기: 첫 사진·동영상, 설명("사진", "동영상 0:12", "사진 3장, 동영상 1개"), 개수 (iOS NoticeMedia) */
internal class ChatDrawerNoticeMedia(val first: ChatMessage, val label: String, val count: Int)

internal fun chatDrawerNoticeMedia(message: ChatMessage): ChatDrawerNoticeMedia? {
    if (message.isDeleted || message.kind !in setOf("photo", "video", "album")) return null
    val parts = chatDrawerMediaParts(message)
    val first = parts.firstOrNull() ?: return null
    val label = if (parts.size == 1) {
        if (first.kind == "video") listOfNotNull("동영상", first.payload?.duration?.let(::chatDrawerDuration)).joinToString(" ") else "사진"
    } else {
        val videos = parts.count { it.kind == "video" }
        val photos = parts.size - videos
        listOfNotNull(if (photos > 0) "사진 ${photos}장" else null, if (videos > 0) "동영상 ${videos}개" else null).joinToString(", ")
    }
    return ChatDrawerNoticeMedia(first, label, parts.size)
}

/** "0:12" · "1:02:03" */
internal fun chatDrawerDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** 사진·동영상 썸네일 한 칸 (정사각형). 동영상은 어두운 바탕에 재생 표시 (iOS MediaThumbnail) */
@Composable
internal fun ChatDrawerThumbnail(store: ChatStore, part: ChatMessage, modifier: Modifier = Modifier, radius: Int = 6, onClick: (() -> Unit)?) {
    val colors = TMTheme.colors
    val isVideo = part.kind == "video"
    val url = store.fileUrl(part.payload?.url)
    Box(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(radius.dp))
            .background(if (isVideo) colors.ink else colors.surfaceMuted)
            .then(if (onClick != null && url != null) Modifier.clickable(role = Role.Button, onClickLabel = if (isVideo) "동영상" else "사진", onClick = onClick) else Modifier)
            .semantics { contentDescription = if (isVideo) "동영상" else "사진" },
        contentAlignment = Alignment.Center,
    ) {
        if (isVideo) {
            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(22.dp))
        } else if (url != null) {
            coil3.compose.AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
    }
}
