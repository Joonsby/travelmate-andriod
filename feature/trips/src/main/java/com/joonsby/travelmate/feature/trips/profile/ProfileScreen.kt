package com.joonsby.travelmate.feature.trips.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.joonsby.travelmate.core.designsystem.TMActionSheet
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMChip
import com.joonsby.travelmate.core.designsystem.TMIconButton
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMRefreshBox
import com.joonsby.travelmate.core.designsystem.TMScreenHeader
import com.joonsby.travelmate.core.designsystem.TMSectionHeader
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmColor
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.model.AuthUser
import com.joonsby.travelmate.core.model.BankDirectory
import com.joonsby.travelmate.core.model.PayoutMethod
import com.joonsby.travelmate.core.model.SocialProvider
import com.joonsby.travelmate.feature.trips.ReloadOnForeground
import com.joonsby.travelmate.feature.trips.payout.BankBadge
import com.joonsby.travelmate.feature.trips.payout.PayoutSettingsSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * 내 정보 탭 (iOS ProfileView): 프로필(사진·닉네임·상태 메시지, 아래 줄에 로그인 계정), 정산 계좌, 이메일·가입일.
 * 화면 모드·로그아웃 등은 설정(오른쪽 위 톱니바퀴)에 있다.
 * 닉네임·상태 메시지·이메일을 누르면 onEditField 로 알린다 (부른 쪽이 [ProfileFieldEditScreen] 을 연다).
 */
@Composable
fun ProfileScreen(onOpenSettings: () -> Unit, onEditField: (ProfileField) -> Unit) {
    val viewModel: ProfileViewModel = hiltViewModel()
    val user by viewModel.user.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choosesPhoto by remember { mutableStateOf(false) }
    var showsPhoto by remember { mutableStateOf(false) }
    var confirmsDefaultPhoto by remember { mutableStateOf(false) }
    var showsPublicProfile by rememberSaveable { mutableStateOf(false) }
    var editsPayout by rememberSaveable { mutableStateOf(false) }
    /** 편집 중인 사진이 앨범에서 온 것인지 (편집을 취소하면 앨범을 다시 연다) */
    var editingFromAlbum by remember { mutableStateOf(false) }
    var isReadingAlbum by remember { mutableStateOf(false) }

    val openAlbum = rememberProfilePhotoPicker(
        onPicked = { bitmap: Bitmap ->
            editingFromAlbum = true
            viewModel.startEditing(bitmap)
        },
        onError = viewModel::showPhotoError,
        onLoading = { isReadingAlbum = it },
    )

    ReloadOnForeground { viewModel.refresh() }

    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMScreenHeader("내 정보") {
            val home = com.joonsby.travelmate.feature.trips.settings.LocalHomeActions.current
            com.joonsby.travelmate.feature.trips.settings.HomeHeaderButtons(home.onCreateTrip, home.onOpenNotifications, onOpenSettings)
        }
        val current = user
        if (current != null) {
            TMRefreshBox(onRefresh = { viewModel.refresh() }, modifier = Modifier.weight(1f)) {
                ProfileContent(
                    user = current,
                    viewModel = viewModel,
                    isWorkingPhoto = viewModel.isUploadingPhoto || viewModel.isLoadingPhoto || isReadingAlbum,
                    onPhoto = { choosesPhoto = true },
                    onEditField = onEditField,
                    onShowPublicProfile = { showsPublicProfile = true },
                    onEditPayout = { editsPayout = true },
                )
            }
        }
    }

    val current = user ?: return
    if (choosesPhoto) {
        TMActionSheet(
            title = "프로필 사진",
            onDismiss = { choosesPhoto = false },
            actions = profilePhotoActions(
                hasPhoto = current.profileImageUrl != null,
                view = { showsPhoto = true },
                edit = { editingFromAlbum = false; viewModel.editCurrentPhoto(context) },
                pick = openAlbum,
                reset = { confirmsDefaultPhoto = true },
            ),
        )
    }
    if (confirmsDefaultPhoto) {
        TMAlert(
            title = "기본 프로필로 바꿀까요?", message = "지금 프로필 사진은 지워져요.", confirmText = "바꾸기", destructive = true,
            onConfirm = { viewModel.savePhoto(null) }, onDismiss = { confirmsDefaultPhoto = false },
        )
    }
    if (showsPhoto) {
        val url = current.profileImageUrl
        if (url != null) ProfilePhotoViewer(url, current.nickname, onDismiss = { showsPhoto = false }) else showsPhoto = false
    }
    viewModel.editingPhoto?.let { bitmap ->
        ProfilePhotoEditor(
            image = bitmap,
            onCancel = {
                viewModel.stopEditing()
                // 앨범에서 고른 사진이면 고르던 앨범으로 돌아간다.
                if (editingFromAlbum) openAlbum()
            },
            onDone = { jpeg ->
                viewModel.stopEditing()
                viewModel.savePhoto(jpeg)
            },
        )
    }
    if (showsPublicProfile) {
        MyPublicProfileSheet(
            user = current,
            friendCode = viewModel.friendCode,
            isWorkingPhoto = viewModel.isUploadingPhoto || viewModel.isLoadingPhoto || isReadingAlbum,
            onPhoto = { choosesPhoto = true },
            onLoadCode = { viewModel.loadFriendCode() },
            onDismiss = { showsPublicProfile = false },
        )
    }
    if (editsPayout) {
        PayoutSettingsSheet(
            reason = null,
            onDismiss = {
                editsPayout = false
                scope.launch { viewModel.loadPayout() }
            },
            onSaved = { scope.launch { viewModel.loadPayout() } },
        )
    }
}

/** 프로필 사진을 눌렀을 때 뜨는 선택지 (iOS ProfilePhotoActions) */
internal fun profilePhotoActions(hasPhoto: Boolean, view: () -> Unit, edit: () -> Unit, pick: () -> Unit, reset: () -> Unit): List<TMMenuItem> = buildList {
    if (hasPhoto) {
        add(TMMenuItem("프로필 사진 보기", Icons.Rounded.Visibility, onClick = view))
        add(TMMenuItem("사진 수정", Icons.Rounded.Crop, subtitle = "자르기·확대", onClick = edit))
    }
    add(TMMenuItem("앨범에서 고르기", Icons.Rounded.PhotoLibrary, onClick = pick))
    if (hasPhoto) add(TMMenuItem("기본 사진으로", Icons.Rounded.AccountCircle, destructive = true, onClick = reset))
}

@Composable
private fun ProfileContent(
    user: AuthUser,
    viewModel: ProfileViewModel,
    isWorkingPhoto: Boolean,
    onPhoto: () -> Unit,
    onEditField: (ProfileField) -> Unit,
    onShowPublicProfile: () -> Unit,
    onEditPayout: () -> Unit,
) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .wrapContentWidth().widthIn(max = 640.dp).fillMaxWidth()
            .padding(horizontal = TMSpacing.screen, vertical = TMSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.xl),
    ) {
        ProfileHeaderCard(user, isWorkingPhoto, onPhoto, onEditField, onShowPublicProfile)
        viewModel.photoError?.let { TMBanner(TMBannerStyle.Error, it, onClose = viewModel::clearPhotoError) }

        Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            TMSectionHeader("정산 계좌")
            PayoutSummaryCard(viewModel.payout, viewModel.payoutLoaded, onEditPayout)
        }

        Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            TMSectionHeader("계정 정보")
            Column(Modifier.fillMaxWidth().tmCard()) {
                val email = user.email
                val label = when {
                    user.hasAppleRelayEmail -> "이메일, Apple에서 가린 이메일, 수정"
                    email != null -> "이메일 $email, 수정"
                    else -> "이메일 등록하기"
                }
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { onEditField(ProfileField.Email) }
                        .semantics(mergeDescendants = true) { contentDescription = label }
                        .padding(vertical = TMSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                ) {
                    Text("이메일", style = type.subheadline, color = colors.textSecondary)
                    Spacer(Modifier.weight(1f))
                    when {
                        // Apple 이 만든 무작위 주소 대신 무엇인지 알 수 있게 보여 준다.
                        user.hasAppleRelayEmail -> Text("Apple에서 가린 이메일", style = type.subheadline.copy(fontWeight = FontWeight.Medium), color = colors.textSecondary, maxLines = 1)
                        email != null -> Text(email, style = type.subheadline.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, modifier = Modifier.weight(1f, fill = false))
                        else -> Text("등록하기", style = type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.brand)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
                }
                HorizontalDivider(color = colors.border)
                Row(Modifier.fillMaxWidth().padding(vertical = TMSpacing.sm), horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                    Text("가입일", style = type.subheadline, color = colors.textSecondary)
                    Spacer(Modifier.weight(1f))
                    Text(joinedText(user.createdAt), style = type.subheadline.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary)
                }
            }
        }
    }
}

/** 가입일: "2026년 11월 29일" (읽지 못하면 —) */
internal fun joinedText(createdAt: String?): String {
    val raw = createdAt ?: return "—"
    val instant = runCatching { Instant.parse(raw) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(raw).toInstant() }.getOrNull()
        ?: return "—"
    return DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.KOREA).format(instant.atZone(ZoneId.systemDefault()))
}

@Composable
private fun ProfileHeaderCard(
    user: AuthUser,
    isWorkingPhoto: Boolean,
    onPhoto: () -> Unit,
    onEditField: (ProfileField) -> Unit,
    onShowPublicProfile: () -> Unit,
) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    Column(Modifier.fillMaxWidth().tmCard(padding = 0.dp)) {
        // 사진 왼쪽, 이름·상태 메시지 오른쪽
        Row(Modifier.fillMaxWidth().padding(TMSpacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
            EditableAvatar(user, size = 72.dp, badge = 26.dp, isWorking = isWorkingPhoto, onClick = onPhoto)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Row(
                    Modifier.clickable(role = Role.Button) { onEditField(ProfileField.Nickname) }
                        .semantics(mergeDescendants = true) { contentDescription = "닉네임 ${user.nickname}, 수정" },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
                ) {
                    Text(user.nickname, style = type.title, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Icon(Icons.Rounded.Edit, null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
                }
                MyStatusMessageChip(user.statusMessage) { onEditField(ProfileField.StatusMessage) }
            }
        }
        HorizontalDivider(color = colors.border, modifier = Modifier.padding(horizontal = TMSpacing.md))
        // 아래 줄: 어느 계정으로 로그인했는지 · 친구에게 보이는 모습
        Row(
            Modifier.fillMaxWidth().padding(horizontal = TMSpacing.md, vertical = TMSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            user.linkedProviders.firstOrNull()?.let { provider ->
                ProviderIcon(provider, 18.dp)
                Text("${provider.displayName} 계정으로 로그인 중", style = type.footnote, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.clickable(role = Role.Button, onClick = onShowPublicProfile).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("친구에게 보이는 모습", style = type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.brand)
                Icon(Icons.Rounded.ChevronRight, null, tint = colors.brand, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/** 카메라 표시가 붙은 내 프로필 사진. 사진 어디를 눌러도 사진 선택지가 열린다. */
@Composable
private fun EditableAvatar(user: AuthUser, size: Dp, badge: Dp, isWorking: Boolean, onClick: () -> Unit) {
    val colors = TMTheme.colors
    Box(
        Modifier.size(size)
            .clickable(enabled = !isWorking, role = Role.Button, onClickLabel = "사진 보기, 수정, 바꾸기를 고를 수 있어요", onClick = onClick)
            .semantics { contentDescription = "프로필 사진" },
    ) {
        Box(Modifier.size(size).tmShadow(CircleShape).clip(CircleShape).border(3.dp, colors.surface, CircleShape)) {
            TMAvatar(user.nickname, size = size, imageUrl = user.profileImageUrl)
            Box(Modifier.size(size).border(3.dp, colors.surface, CircleShape))
            if (isWorking) {
                Box(Modifier.size(size).background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                }
            }
        }
        Box(
            Modifier.align(Alignment.BottomEnd).size(badge).clip(CircleShape).background(colors.surface).border(1.dp, colors.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PhotoCamera, null, tint = colors.textPrimary, modifier = Modifier.size(badge * 0.5f))
        }
    }
}

/** 내 상태 메시지 자리: 없으면 점선 느낌의 "+ 상태 메시지 추가", 있으면 연한 바탕의 칩에 글과 연필 (iOS MyStatusMessageChip) */
@Composable
private fun MyStatusMessageChip(message: String?, onClick: () -> Unit) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    if (message != null) {
        Row(
            Modifier.clip(RoundedCornerShape(TMRadius.md)).background(colors.surfaceMuted)
                .clickable(role = Role.Button, onClickLabel = "눌러서 고쳐요", onClick = onClick)
                .semantics(mergeDescendants = true) { contentDescription = "상태 메시지 $message" }
                .padding(horizontal = TMSpacing.sm, vertical = TMSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            Text(message, style = type.subheadline, color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Icon(Icons.Rounded.Edit, null, tint = colors.brand, modifier = Modifier.size(14.dp))
        }
    } else {
        Row(
            Modifier.clip(CircleShape).border(1.dp, colors.brand.copy(alpha = 0.6f), CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = TMSpacing.sm, vertical = TMSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Rounded.Add, null, tint = colors.brand, modifier = Modifier.size(14.dp))
            Text("상태 메시지 추가", style = type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.brand)
        }
    }
}

/** 카카오(노란 말풍선) / 구글(흰 바탕 G) / Apple(검은 바탕) 아이콘 */
@Composable
internal fun ProviderIcon(provider: SocialProvider, size: Dp) {
    val (background, foreground) = when (provider) {
        SocialProvider.Kakao -> tmColor(0xFEE500) to Color.Black.copy(alpha = 0.85f)
        SocialProvider.Google -> Color.White to tmColor(0x4285F4)
        SocialProvider.Apple -> Color.Black to Color.White
    }
    Box(
        Modifier.size(size).clip(CircleShape).background(background)
            .then(if (provider == SocialProvider.Google) Modifier.border(0.5.dp, tmColor(0xDADCE0), CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        when (provider) {
            SocialProvider.Kakao -> Icon(Icons.Rounded.ChatBubble, null, tint = foreground, modifier = Modifier.size(size * 0.5f))
            SocialProvider.Google -> androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(com.joonsby.travelmate.core.designsystem.R.drawable.ic_google_g), null, Modifier.size(size * 0.55f),
            )
            SocialProvider.Apple -> Icon(com.joonsby.travelmate.core.designsystem.TMIcons.Apple, null, tint = foreground, modifier = Modifier.size(size * 0.55f))
        }
    }
}

/**
 * 정산 계좌 카드 (iOS PayoutSummaryCard): 은행 배지 · "은행 · 예금주" · 계좌번호, 오른쪽에 복사 버튼.
 * 카드 어디를 눌러도 계좌 변경 시트가 열린다. 계좌가 없으면 등록 안내와 "등록" 버튼 한 줄.
 */
@Composable
private fun PayoutSummaryCard(payout: PayoutMethod?, isLoaded: Boolean, onEdit: () -> Unit) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        Box(Modifier.fillMaxWidth().tmCard().clickable(enabled = isLoaded, role = Role.Button, onClick = onEdit)) {
            when {
                payout != null && payout.hasAccount -> {
                    val bank = payout.bankName?.let { BankDirectory.canonicalName(it) ?: it }.orEmpty()
                    val number = BankDirectory.displayNumber(payout.accountNumber.orEmpty(), bank)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                        BankBadge(bank, size = 40.dp)
                        Column(
                            Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "$bank 계좌번호 $number" },
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                listOfNotNull(bank, payout.accountHolder?.takeIf { it.isNotEmpty() }).joinToString(" · "),
                                style = type.footnote, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(number, style = type.headline.copy(fontFeatureSettings = "tnum"), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        val tint = if (copied) colors.success else colors.brand
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = if (copied) "계좌번호를 복사했어요" else "계좌번호 복사") {
                                copyText(context, payout.accountNumber.orEmpty())
                                copied = true
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(36.dp).clip(CircleShape).background(tint.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                                Icon(if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy, if (copied) "계좌번호를 복사했어요" else "계좌번호 복사", tint = tint, modifier = Modifier.size(18.dp))
                            }
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
                    }
                }
                isLoaded -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(colors.brand.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.AccountBalance, null, tint = colors.brand, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("등록된 계좌가 없어요", style = type.headline, color = colors.textPrimary)
                        Text("경비를 올리려면 정산 받을 계좌가 필요해요", style = type.footnote, color = colors.textSecondary)
                    }
                    TMButton("등록", onClick = onEdit, fullWidth = false, compact = true)
                }
                else -> Text(
                    "계좌 정보를 불러오는 중…", style = type.subheadline, color = colors.textSecondary,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).wrapContentWidth(Alignment.Start).padding(vertical = TMSpacing.sm),
                )
            }
        }
        if (payout?.hasAccount == true) {
            Text("카드를 누르면 계좌를 바꿀 수 있어요", style = type.caption, color = colors.textTertiary, modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("TravelMate", text))
}

/** 친구 초대로 공유하는 글: 친구 코드와 초대 링크 (iOS FriendInvite.message) */
internal fun friendInviteMessage(code: String): String = """
    |여행짜자에서 함께 여행 계획 세워요!
    |내 친구 코드: $code
    |
    |링크를 누르고 가입하면 내 친구 요청이 와 있어요.
    |친구 추가하기: https://api-travelmate.fit-plate.com/invite/$code
""".trimMargin()

/**
 * 친구에게 보이는 내 프로필 (iOS MyProfileSheet, 내 정보에서 연 모양): 프로필 카드 + 아래쪽에 내 친구 코드와 복사·친구 초대.
 */
@Composable
private fun MyPublicProfileSheet(
    user: AuthUser,
    friendCode: String?,
    isWorkingPhoto: Boolean,
    onPhoto: () -> Unit,
    onLoadCode: suspend () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    // 상태 메시지 쓰기는 시트 안으로 밀어 넣는다 (iOS 와 같음)
    var writesStatus by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { onLoadCode() }

    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Wrap) {
      com.joonsby.travelmate.feature.trips.friends.SheetPages(
        if (writesStatus) { { com.joonsby.travelmate.feature.trips.friends.MyStatusMessageEditPage(user.statusMessage.orEmpty(), onBack = { writesStatus = false }) } } else null,
      ) {
      Column {
        Box(Modifier.fillMaxWidth().padding(horizontal = TMSpacing.md)) {
            TMChip("친구에게 보이는 내 프로필", Modifier.align(Alignment.CenterStart), icon = Icons.Rounded.Visibility, tint = colors.brand)
            TMTextButton("닫기", onDismiss, Modifier.align(Alignment.CenterEnd), bold = true)
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = TMSpacing.screen).padding(top = TMSpacing.xxs, bottom = TMSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            EditableAvatar(user, size = 88.dp, badge = 28.dp, isWorking = isWorkingPhoto, onClick = onPhoto)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Text(user.nickname, style = type.titleSmall, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                TMChip("나", tint = colors.brand)
            }
            MyStatusMessageChip(user.statusMessage) { writesStatus = true }

            // 내 친구 코드 + 복사·친구 초대 (코드를 받기 전에도 같은 크기의 자리를 잡아 둔다)
            val code = friendCode
            Column(Modifier.fillMaxWidth().padding(top = TMSpacing.xs).alpha(if (code == null) 0.4f else 1f), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.md)).background(colors.surfaceMuted).padding(vertical = TMSpacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text("내 친구 코드", style = type.caption, color = colors.textSecondary)
                    Text(
                        (code ?: "············").chunked(4).joinToString(" "),
                        style = type.titleSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                    TMButton(
                        if (copied) "복사했어요" else "코드 복사",
                        onClick = { if (code != null) { copyText(context, code); copied = true } },
                        modifier = Modifier.weight(1f), kind = TMButtonKind.Secondary,
                        icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy, enabled = code != null,
                    )
                    TMButton(
                        "친구 초대",
                        onClick = {
                            if (code != null) {
                                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, friendInviteMessage(code))
                                context.startActivity(Intent.createChooser(send, null))
                            }
                        },
                        modifier = Modifier.weight(1f), icon = Icons.Rounded.Share, enabled = code != null,
                    )
                }
            }
        }
      }
      }
    }
}

