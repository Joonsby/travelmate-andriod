package com.joonsby.travelmate.feature.trips.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTextField
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.model.AuthUser
import com.joonsby.travelmate.core.model.ProfileChange

/** 내 정보에서 하나씩 고치는 항목 */
enum class ProfileField(val serverKey: String) {
    Nickname("nickname"),
    Email("email"),
    StatusMessage("statusMessage"),
}

/** 닉네임·이메일 입력값 검증. 서버(PATCH /api/me)와 같은 규칙을 앱에서도 먼저 확인한다. (iOS ProfileValidation) */
object ProfileValidation {
    const val NICKNAME_MAX_LENGTH = 20
    const val STATUS_MAX_LENGTH = 60
    private const val EMAIL_MAX_LENGTH = 254
    private val emailPattern = Regex("""^[^\s@]+@[^\s@]+\.[^\s@]+$""")

    fun trimmed(value: String): String = value.trim()

    /** 비어 있으면 null (이메일 삭제) */
    fun normalizedEmail(value: String): String? = trimmed(value).lowercase().ifEmpty { null }

    fun nicknameError(value: String): String? {
        val nickname = trimmed(value)
        if (nickname.isEmpty()) return "닉네임을 입력해 주세요."
        if (nickname.codePointCount(0, nickname.length) > NICKNAME_MAX_LENGTH) return "닉네임은 ${NICKNAME_MAX_LENGTH}자 이하로 입력해 주세요."
        return null
    }

    fun emailError(value: String): String? {
        val email = normalizedEmail(value) ?: return null
        if (email.length > EMAIL_MAX_LENGTH || !emailPattern.matches(email)) return "이메일 형식이 올바르지 않습니다."
        return null
    }

    fun length(value: String): Int = trimmed(value).let { it.codePointCount(0, it.length) }
}

/** Apple 이 만든 무작위 주소인지 */
internal val AuthUser.hasAppleRelayEmail: Boolean
    get() = email?.trim()?.lowercase()?.endsWith("@privaterelay.appleid.com") == true

/**
 * 닉네임 수정, 이메일 등록·수정, 상태 메시지를 각각 따로 하는 화면 (iOS ProfileFieldEditView).
 * 저장에 성공하면 onBack 을 부른다.
 */
@Composable
fun ProfileFieldEditScreen(field: ProfileField, onBack: () -> Unit) {
    val viewModel: ProfileFieldEditViewModel = hiltViewModel(key = "profile-field-${field.name}")
    val user = viewModel.user ?: run {
        Column(Modifier.fillMaxSize().tmScreenBackground()) { TMTopBar("", onBack = onBack) }
        return
    }
    val colors = TMTheme.colors
    val type = TMTheme.type

    var text by rememberSaveable(field) {
        mutableStateOf(
            when (field) {
                ProfileField.Nickname -> user.nickname
                // Apple 이 가린 주소는 입력칸에 채우지 않는다. (직접 쓰고 싶은 이메일을 바로 입력하게)
                ProfileField.Email -> if (user.hasAppleRelayEmail) "" else user.email.orEmpty()
                ProfileField.StatusMessage -> user.statusMessage.orEmpty()
            },
        )
    }
    var confirmsRemoval by remember { mutableStateOf(false) }

    val title = when (field) {
        ProfileField.Nickname -> "닉네임 수정"
        ProfileField.Email -> if (user.email == null) "이메일 등록" else "이메일 수정"
        ProfileField.StatusMessage -> "상태 메시지"
    }
    val validationError = when (field) {
        ProfileField.Nickname -> ProfileValidation.nicknameError(text)
        ProfileField.Email -> if (text.isEmpty()) null else ProfileValidation.emailError(text)
        ProfileField.StatusMessage -> if (ProfileValidation.length(text) > ProfileValidation.STATUS_MAX_LENGTH)
            "상태 메시지는 ${ProfileValidation.STATUS_MAX_LENGTH}자 이하로 입력해 주세요." else null
    }
    val change: ProfileChange = when (field) {
        ProfileField.Nickname -> ProfileChange.Nickname(ProfileValidation.trimmed(text))
        ProfileField.Email -> ProfileChange.Email(ProfileValidation.normalizedEmail(text))
        ProfileField.StatusMessage -> ProfileChange.StatusMessage(ProfileValidation.trimmed(text).ifEmpty { null })
    }
    val hasChanges = when (field) {
        ProfileField.Nickname -> ProfileValidation.trimmed(text) != user.nickname
        ProfileField.Email -> ProfileValidation.normalizedEmail(text) != user.email
        ProfileField.StatusMessage -> ProfileValidation.trimmed(text) != user.statusMessage.orEmpty()
    }
    // 이메일은 비워서 저장하면 삭제되므로 빈 값 저장은 "삭제" 버튼으로만 허용한다.
    val canSave = !viewModel.isSaving && hasChanges && validationError == null &&
        (field != ProfileField.Email || ProfileValidation.normalizedEmail(text) != null)
    val save = { if (canSave) viewModel.save(field, change, onBack) }

    val headline = when (field) {
        ProfileField.Nickname -> "어떻게 불러드릴까요?"
        ProfileField.Email -> when {
            user.hasAppleRelayEmail -> "Apple에서 가린 이메일이에요"
            user.email == null -> "이메일을 등록해 주세요"
            else -> "이메일을 바꿀까요?"
        }
        ProfileField.StatusMessage -> "요즘 어떤 여행을 준비하고 있나요?"
    }
    val description = when (field) {
        ProfileField.Nickname -> "친구 목록과 여행 멤버 목록에 이 이름으로 표시돼요."
        ProfileField.Email -> if (user.hasAppleRelayEmail)
            "그대로 써도 안내 메일을 받을 수 있어요. 다른 이메일을 쓰려면 입력해 주세요." else "계정 안내에 사용할 이메일이에요."
        ProfileField.StatusMessage -> "채팅방 대화상대와 프로필에 이름 아래에 보여요."
    }

    // 저장하는 동안에는 뒤로 가지 않는다.
    BackHandler(enabled = viewModel.isSaving) {}

    Column(Modifier.fillMaxSize().tmScreenBackground().imePadding()) {
        TMTopBar(title, onBack = { if (!viewModel.isSaving) onBack() }) {
            TMTextButton("저장", onClick = save, enabled = canSave, bold = true)
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .wrapContentWidth().widthIn(max = 640.dp).fillMaxWidth()
                .padding(horizontal = TMSpacing.screen, vertical = TMSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Text(headline, style = type.title, color = colors.textPrimary)
                Text(description, style = type.callout, color = colors.textSecondary)
            }

            Column(Modifier.tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
                val onChange = { value: String ->
                    text = value
                    viewModel.clearServerFieldError()
                }
                val actions = KeyboardActions(onDone = { save() })
                when (field) {
                    ProfileField.Nickname -> TMTextField(
                        label = "닉네임", value = text, onValueChange = onChange, placeholder = "닉네임", icon = Icons.Rounded.Person,
                        helper = "${ProfileValidation.length(text)}/${ProfileValidation.NICKNAME_MAX_LENGTH}자 · 친구에게 보이는 이름이에요.",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = actions,
                    )
                    ProfileField.Email -> TMTextField(
                        label = "이메일", value = text, onValueChange = onChange, placeholder = "example@email.com", icon = Icons.Rounded.MailOutline,
                        helper = "친구에게는 보이지 않아요.",
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Email, imeAction = ImeAction.Done,
                        ),
                        keyboardActions = actions,
                    )
                    ProfileField.StatusMessage -> TMTextField(
                        label = "상태 메시지", value = text, onValueChange = onChange, placeholder = "예: 제주 가는 날만 기다리는 중",
                        icon = Icons.Rounded.ChatBubbleOutline,
                        helper = "${ProfileValidation.length(text)}/${ProfileValidation.STATUS_MAX_LENGTH}자 · 비워서 저장하면 지워져요. 친구와 함께 여행하는 멤버에게 보여요.",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = actions,
                    )
                }
                val message = viewModel.serverFieldError ?: if (hasChanges) validationError else null
                if (message != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Error, null, tint = colors.danger, modifier = Modifier.size(14.dp))
                        Text(message, style = type.caption, color = colors.danger)
                    }
                }
            }

            viewModel.errorMessage?.let { TMBanner(TMBannerStyle.Error, it) }

            TMButton(onClick = { save() }, enabled = canSave) {
                if (viewModel.isSaving) {
                    androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), color = colors.onBrand, strokeWidth = 2.dp)
                    Text("저장 중…")
                } else {
                    Text("저장")
                }
            }

            if (field == ProfileField.Email && user.email != null) {
                TMButton(
                    "등록된 이메일 삭제", onClick = { confirmsRemoval = true },
                    kind = TMButtonKind.Destructive, enabled = !viewModel.isSaving,
                )
            }
        }
    }

    if (confirmsRemoval) {
        TMAlert(
            title = "등록된 이메일을 삭제할까요?", message = null, confirmText = "삭제", destructive = true,
            onConfirm = { viewModel.save(field, ProfileChange.Email(null), onBack) },
            onDismiss = { confirmsRemoval = false },
        )
    }
}
