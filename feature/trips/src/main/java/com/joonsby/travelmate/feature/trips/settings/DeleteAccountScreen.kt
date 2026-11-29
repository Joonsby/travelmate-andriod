package com.joonsby.travelmate.feature.trips.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.designsystem.tmTap
import com.joonsby.travelmate.core.network.ApiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DeleteAccountViewModel @Inject constructor(private val session: SessionManager) : ViewModel() {
    var isDeleting by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    fun delete(disconnect: suspend (List<String>) -> Unit, onDeleted: () -> Unit) {
        if (isDeleting) return
        errorMessage = null
        isDeleting = true
        viewModelScope.launch {
            try {
                session.deleteAccount(disconnect)
                onDeleted()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = deletionMessage(e)
            } finally {
                isDeleting = false
            }
        }
    }

    private fun deletionMessage(error: Throwable): String = when (error) {
        is ApiError.Unauthorized -> "로그인이 만료되었습니다. 다시 로그인한 뒤 탈퇴해 주세요."
        is ApiError.Server -> error.serverMessage ?: error.userMessage
        is ApiError -> error.userMessage
        else -> "회원 탈퇴를 완료하지 못했습니다. 잠시 후 다시 시도해 주세요."
    }
}

/**
 * 회원 탈퇴 (iOS DeleteAccountView). 삭제되는 정보를 먼저 보여 주고, 확인 체크와 마지막 확인 창을 거쳐야 탈퇴한다.
 * disconnect 는 소셜 계정 연결 끊기(카카오 unlink 등)로, 앱 모듈이 넣어 준다.
 */
@Composable
fun DeleteAccountScreen(
    onBack: () -> Unit,
    disconnect: suspend (List<String>) -> Unit = {},
    onDeleted: () -> Unit = {},
) {
    val viewModel: DeleteAccountViewModel = hiltViewModel()
    val colors = TMTheme.colors
    val type = TMTheme.type
    var acknowledged by rememberSaveable { mutableStateOf(false) }
    var confirmsDeletion by remember { mutableStateOf(false) }
    val deleting = viewModel.isDeleting

    // 탈퇴 처리 중에는 뒤로 갈 수 없다.
    BackHandler(enabled = deleting) {}

    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMTopBar("회원 탈퇴", onBack = if (deleting) null else onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .wrapContentWidth().widthIn(max = 640.dp).fillMaxWidth()
                .padding(horizontal = TMSpacing.screen, vertical = TMSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.xl),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                Icon(Icons.Rounded.Warning, null, tint = colors.danger, modifier = Modifier.size(40.dp))
                Text("정말 탈퇴하시겠어요?", style = type.title, color = colors.textPrimary)
                Text("탈퇴하면 아래 정보가 바로 삭제되며 되돌릴 수 없어요.", style = type.callout, color = colors.textSecondary)
            }

            Column(Modifier.tmCard(padding = TMSpacing.lg), verticalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
                DeletionItem(Icons.Rounded.AccountCircle, "프로필 정보(닉네임, 이메일, 프로필 사진)")
                DeletionItem(Icons.Rounded.Link, "카카오·구글 로그인 연결")
                DeletionItem(Icons.Rounded.People, "친구 목록과 주고받은 친구 요청")
                DeletionItem(Icons.Rounded.QrCode, "내 친구 코드")
            }

            Text(
                "같은 카카오·구글 계정으로 다시 로그인하면 새 회원으로 가입돼요. 이전 친구 관계는 복구되지 않아요.",
                style = type.footnote, color = colors.textTertiary,
            )

            // 체크박스 모양 토글 (행 전체를 눌러 켜고 끔)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .toggleable(acknowledged, enabled = !deleting, role = Role.Checkbox) { acknowledged = it }
                    .semantics { stateDescription = if (acknowledged) "선택됨" else "선택 안 됨" },
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
            ) {
                Icon(
                    if (acknowledged) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, null,
                    tint = if (acknowledged) colors.danger else colors.textTertiary, modifier = Modifier.size(24.dp),
                )
                Text(
                    "위 내용을 모두 확인했으며, 회원 탈퇴에 동의합니다.",
                    style = type.subheadline.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary,
                    modifier = Modifier.weight(1f).padding(top = 2.dp),
                )
            }

            viewModel.errorMessage?.let { TMBanner(TMBannerStyle.Error, it) }

            // 빨간 배경의 탈퇴 버튼
            val enabled = acknowledged && !deleting
            Row(
                Modifier.fillMaxWidth().heightIn(min = 54.dp)
                    .alpha(if (enabled) 1f else 0.4f)
                    .clip(RoundedCornerShape(TMRadius.md))
                    .background(colors.danger)
                    .tmTap(enabled = enabled) { confirmsDeletion = true },
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (deleting) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = colors.onBrand, strokeWidth = 2.dp)
                    Text("탈퇴 처리 중…", style = type.headline, color = colors.onBrand)
                } else {
                    Text("회원 탈퇴", style = type.headline, color = colors.onBrand)
                }
            }
        }
    }

    if (confirmsDeletion) {
        TMAlert(
            title = "정말 탈퇴할까요?",
            message = "모든 정보가 삭제되며 되돌릴 수 없어요.",
            confirmText = "탈퇴",
            destructive = true,
            onConfirm = { viewModel.delete(disconnect, onDeleted) },
            onDismiss = { confirmsDeletion = false },
        )
    }
}

@Composable
private fun DeletionItem(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Icon(icon, null, tint = TMTheme.colors.danger, modifier = Modifier.size(22.dp))
        Text(text, style = TMTheme.type.subheadline, color = TMTheme.colors.textPrimary, modifier = Modifier.weight(1f).padding(top = 1.dp))
    }
}
