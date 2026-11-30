package com.joonsby.travelmate.feature.trips.friends

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.automirrored.rounded.Subject
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.data.SessionState
import com.joonsby.travelmate.core.data.SocialRepository
import com.joonsby.travelmate.core.designsystem.TMActionSheet
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMChip
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextField
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.designsystem.tmTap
import com.joonsby.travelmate.core.model.AuthUser
import com.joonsby.travelmate.core.model.ProfileChange
import com.joonsby.travelmate.feature.trips.chat.AttachmentMaker
import com.joonsby.travelmate.feature.trips.shareText
import com.joonsby.travelmate.feature.trips.userFacingMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 내 프로필 시트의 동작: 사진 바꾸기·지우기, 상태 메시지 */
@HiltViewModel
class MyProfileViewModel @Inject constructor(
    private val repository: SocialRepository,
    session: SessionManager,
) : ViewModel() {
    val user: StateFlow<AuthUser?> = session.state
        .map { (it as? SessionState.SignedIn)?.user }
        .stateIn(viewModelScope, SharingStarted.Eagerly, (session.state.value as? SessionState.SignedIn)?.user)

    var isWorkingPhoto by mutableStateOf(false)
        private set
    var photoError by mutableStateOf<String?>(null)
        private set

    /** 앨범에서 고른 사진(JPEG 로 줄여서) / null 이면 기본 사진으로 */
    fun savePhoto(context: Context, uri: android.net.Uri?) {
        val app = context.applicationContext
        viewModelScope.launch {
            isWorkingPhoto = true
            photoError = null
            try {
                val jpeg = uri?.let { AttachmentMaker.photo(app, it, "profile.jpg").bytes }
                repository.setProfileImage(jpeg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                photoError = userFacingMessage(e, "프로필 사진을 바꾸지 못했어요.")
            } finally {
                isWorkingPhoto = false
            }
        }
    }

    /** 상태 메시지 저장 (비우면 지운다). 실패하면 문구를 돌려준다. */
    suspend fun saveStatus(text: String): String? = try {
        repository.updateProfile(ProfileChange.StatusMessage(text.trim().ifEmpty { null }))
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        userFacingMessage(e, "저장하지 못했어요. 잠시 후 다시 시도해 주세요.")
    }
}

/** 내 프로필 아래쪽 버튼 줄: 친구 탭에서는 프로필 편집·공유, 내 정보에서는 내 친구 코드와 복사·친구 초대 */
enum class MyProfileFooter { EditAndShare, FriendCode }

/**
 * 친구에게 보이는 내 프로필 (iOS MyProfileSheet).
 * - 사진을 누르면: 프로필 사진 보기 · 앨범에서 고르기 · 기본 사진으로
 * - 상태 메시지 칩을 누르면 바로 쓰거나 고치는 시트
 * - friendCode 가 null 이면(아직 못 불러옴) 공유 버튼을 숨긴다. onEdit 이 null 이면 "프로필 편집"을 숨긴다.
 */
@Composable
fun MyProfileSheet(
    friendCode: String?,
    onDismiss: () -> Unit,
    onEdit: (() -> Unit)? = null,
    footer: MyProfileFooter = MyProfileFooter.EditAndShare,
    viewModel: MyProfileViewModel = hiltViewModel(),
) {
    val user by viewModel.user.collectAsState()
    val context = LocalContext.current
    var choosesPhoto by remember { mutableStateOf(false) }
    var showsPhoto by remember { mutableStateOf(false) }
    var confirmsDefaultPhoto by remember { mutableStateOf(false) }
    var writesStatus by remember { mutableStateOf(false) }
    // 사진 고르기·자르기는 내 정보 탭과 같은 흐름 (앨범 → 자르기 → 올리기)
    val photo = hiltViewModel<com.joonsby.travelmate.feature.trips.profile.ProfileViewModel>()
    var editingFromAlbum by remember { mutableStateOf(false) }
    var isReadingAlbum by remember { mutableStateOf(false) }
    val openAlbum = com.joonsby.travelmate.feature.trips.profile.rememberProfilePhotoPicker(
        onPicked = { bitmap -> editingFromAlbum = true; photo.startEditing(bitmap) },
        onError = photo::showPhotoError,
        onLoading = { isReadingAlbum = it },
    )

    val editing = user
    ProfileCardSheetFrame(
        onDismiss = onDismiss,
        leading = { TMChip("친구에게 보이는 내 프로필", Modifier.padding(start = TMSpacing.xs), icon = Icons.Rounded.Visibility, tint = TMTheme.colors.brand) },
        // 상태 메시지 쓰기는 시트 안으로 밀어 넣는다 (iOS 와 같음)
        page = if (writesStatus && editing != null) {
            { StatusMessageEditPage(editing.statusMessage.orEmpty(), viewModel::saveStatus, onBack = { writesStatus = false }) }
        } else null,
    ) {
        val me = user
        if (me == null) {
            Box(Modifier.size(1.dp))
        } else {
            ProfileCard(
                name = me.nickname,
                avatar = { MyAvatar(me, viewModel.isWorkingPhoto || photo.isUploadingPhoto || photo.isLoadingPhoto || isReadingAlbum) { choosesPhoto = true } },
                badges = { TMChip("나", tint = TMTheme.colors.brand) },
                status = {
                    MyStatusMessageChip(me.statusMessage, Modifier.tmTap { writesStatus = true }, centered = true)
                },
                actions = {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                        viewModel.photoError?.let { TMBanner(TMBannerStyle.Error, it) }
                        if (footer == MyProfileFooter.FriendCode) {
                            FriendCodeFooter(friendCode)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                                if (onEdit != null) {
                                    TMButton("프로필 편집", onEdit, Modifier.weight(1f), icon = Icons.Rounded.Edit)
                                }
                                if (friendCode != null) {
                                    TMButton(
                                        "내 프로필 공유", { context.shareText(FriendInvite.message(friendCode)) }, Modifier.weight(1f),
                                        kind = TMButtonKind.Secondary, icon = Icons.Rounded.Share,
                                    )
                                }
                            }
                        }
                    }
                },
            )
        }
    }

    val me = user
    if (choosesPhoto && me != null) {
        val hasPhoto = me.profileImageUrl != null
        TMActionSheet(
            title = "프로필 사진",
            onDismiss = { choosesPhoto = false },
            actions = com.joonsby.travelmate.feature.trips.profile.profilePhotoActions(
                hasPhoto = hasPhoto,
                view = { showsPhoto = true },
                edit = { editingFromAlbum = false; photo.editCurrentPhoto(context) },
                pick = openAlbum,
                reset = { confirmsDefaultPhoto = true },
            ),
        )
    }
    if (confirmsDefaultPhoto) {
        TMAlert(
            "기본 프로필로 바꿀까요?", "지금 프로필 사진은 지워져요.", "바꾸기", destructive = true,
            onConfirm = { viewModel.savePhoto(context, null) }, onDismiss = { confirmsDefaultPhoto = false },
        )
    }
    photo.editingPhoto?.let { bitmap ->
        com.joonsby.travelmate.feature.trips.profile.ProfilePhotoEditor(
            image = bitmap,
            onCancel = { photo.stopEditing(); if (editingFromAlbum) openAlbum() },
            onDone = { jpeg -> photo.stopEditing(); photo.savePhoto(jpeg) },
        )
    }
    if (showsPhoto) me?.profileImageUrl?.let { ProfilePhotoViewer(it, me?.nickname.orEmpty()) { showsPhoto = false } }
}

/** 큰 사진. 어디를 눌러도 보기·바꾸기·기본 사진 선택지가 뜬다. */
@Composable
private fun MyAvatar(user: AuthUser, working: Boolean, onTap: () -> Unit) {
    val colors = TMTheme.colors
    Box(
        Modifier.size(ProfileCardAvatarSize).tmShadow(CircleShape).tmTap(enabled = !working, onClick = onTap)
            .semantics { contentDescription = "프로필 사진" },
    ) {
        TMAvatar(user.nickname, size = ProfileCardAvatarSize, imageUrl = user.profileImageUrl)
        Box(Modifier.matchParentSize().border(3.dp, colors.surface, CircleShape))
        if (working) {
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.35f), CircleShape), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
            }
        }
        Box(
            Modifier.align(Alignment.BottomEnd).size(28.dp).background(colors.surface, CircleShape).border(1.dp, colors.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PhotoCamera, null, tint = colors.textPrimary, modifier = Modifier.size(14.dp))
        }
    }
}

/** 내 정보에서 연 내 프로필의 아래쪽: 내 친구 코드 + 코드 복사·친구 초대 */
@Composable
private fun FriendCodeFooter(code: String?) {
    val colors = TMTheme.colors
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Column(
            Modifier.fillMaxWidth().background(colors.surfaceMuted, RoundedCornerShape(TMRadius.md)).padding(vertical = TMSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text("내 친구 코드", style = TMTheme.type.caption, color = colors.textSecondary)
            Text(
                code?.let(FriendsViewModel::grouped) ?: "0000 0000 0000",
                style = TMTheme.type.titleSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
                color = if (code == null) colors.textTertiary else colors.textPrimary,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            TMButton(
                if (copied) "복사했어요" else "코드 복사",
                {
                    code?.let { context.copyText(it) }
                    copied = true
                },
                Modifier.weight(1f), kind = TMButtonKind.Secondary, icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy, enabled = code != null,
            )
            TMButton(
                "친구 초대", { code?.let { context.shareText(FriendInvite.message(it)) } }, Modifier.weight(1f),
                icon = Icons.Rounded.Share, enabled = code != null,
            )
        }
    }
}

internal fun Context.copyText(text: String, label: String = "친구 코드") {
    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text))
}

private const val STATUS_MAX_LENGTH = 60

/** 내 정보 탭의 프로필 시트에서 쓰는 상태 메시지 쓰기 화면 */
@Composable
internal fun MyStatusMessageEditPage(initial: String, onBack: () -> Unit, viewModel: MyProfileViewModel = hiltViewModel()) {
    StatusMessageEditPage(initial, viewModel::saveStatus, onBack)
}

/** 상태 메시지 쓰기 (iOS ProfileFieldEditView .statusMessage). 프로필 시트 안에 밀어 넣는 화면. 비워서 저장하면 지운다. */
@Composable
private fun StatusMessageEditPage(initial: String, save: suspend (String) -> String?, onBack: () -> Unit) {
    val onDismiss = onBack
    val colors = TMTheme.colors
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(initial) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val trimmed = text.trim()
    val canSave = !saving && trimmed.length <= STATUS_MAX_LENGTH && trimmed != initial
    fun submit() {
        if (!canSave) return
        saving = true
        error = null
        scope.launch {
            val failure = save(trimmed)
            saving = false
            if (failure == null) onDismiss() else error = failure
        }
    }
    androidx.activity.compose.BackHandler(enabled = !saving, onBack = onDismiss)
    Column {
        TMSheetHeader("상태 메시지", leading = "취소" to onDismiss, trailing = "저장" to ::submit, trailingEnabled = canSave)
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = TMSpacing.screen, end = TMSpacing.screen, top = TMSpacing.md, bottom = TMSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
                Text("요즘 어떤 여행을 준비하고 있나요?", style = TMTheme.type.title, color = colors.textPrimary)
                Text("채팅방 대화상대와 프로필에 이름 아래에 보여요.", style = TMTheme.type.subheadline, color = colors.textSecondary)
            }
            val focus = remember { androidx.compose.ui.focus.FocusRequester() }
            LaunchedEffect(Unit) {
                delay(150)
                runCatching { focus.requestFocus() }
            }
            TMTextField(
                label = "상태 메시지",
                value = text,
                onValueChange = { text = it },
                placeholder = "예: 제주 가는 날만 기다리는 중",
                icon = Icons.AutoMirrored.Rounded.Subject,
                helper = "${trimmed.length}/${STATUS_MAX_LENGTH}자 · 비워서 저장하면 지워져요. 친구와 함께 여행하는 멤버에게 보여요.",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                focusRequester = focus,
            )
            error?.let { TMBanner(TMBannerStyle.Error, it) }
            if (saving) Text("저장 중…", style = TMTheme.type.footnote, color = colors.textSecondary)
        }
    }
}
