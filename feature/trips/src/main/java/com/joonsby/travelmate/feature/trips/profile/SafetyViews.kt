package com.joonsby.travelmate.feature.trips.profile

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.joonsby.travelmate.core.data.SocialRepository
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMDialogButton
import com.joonsby.travelmate.core.designsystem.TMDialogButtonStyle
import com.joonsby.travelmate.core.designsystem.TMDialogCard
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMIconButton
import com.joonsby.travelmate.core.designsystem.TMLoading
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMNotice
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMRefreshBox
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.model.BlockedUser
import com.joonsby.travelmate.core.model.ChatSender
import com.joonsby.travelmate.core.model.ReportReason
import com.joonsby.travelmate.core.model.ReportTarget
import com.joonsby.travelmate.feature.trips.userFacingMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** 신고·차단 (iOS SafetyCenter). 실패는 화면에 보여 줄 문구로 돌려준다 (성공이면 null). */
@HiltViewModel
class SafetyViewModel @Inject constructor(private val social: SocialRepository) : ViewModel() {
    suspend fun report(target: ReportTarget, reason: ReportReason, detail: String, alsoBlock: Boolean): String? = attempt(
        "신고를 보내지 못했어요. 잠시 후 다시 시도해 주세요.",
    ) {
        social.report(target, reason, detail)
        if (alsoBlock) social.block(target.user.id)
    }

    suspend fun block(userId: String): String? = attempt("잠시 후 다시 시도해 주세요.") { social.block(userId) }

    suspend fun unblock(userId: String): String? = attempt("차단을 해제하지 못했어요.") { social.unblock(userId) }

    suspend fun blockedUsers(): Result<List<BlockedUser>> = try {
        Result.success(social.blockedUsers())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(Exception(userFacingMessage(e, "차단 목록을 불러오지 못했어요.")))
    }

    private suspend fun attempt(fallback: String, block: suspend () -> Unit): String? = try {
        block()
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        userFacingMessage(e, fallback)
    }
}

/**
 * 신고하기 시트 (iOS ReportSheet): 사유를 고르고, 자세한 내용(선택)을 쓰고, 원하면 함께 차단한다.
 * 운영자가 확인해 24시간 안에 처리한다는 안내를 보여 준다. 함께 차단에 성공하면 onBlocked 를 부른다.
 */
@Composable
fun ReportSheet(target: ReportTarget, onDismiss: () -> Unit, onBlocked: () -> Unit = {}) {
    val instance = rememberSaveable { UUID.randomUUID().toString() }
    val viewModel: SafetyViewModel = hiltViewModel(key = "report-$instance")
    val colors = TMTheme.colors
    val type = TMTheme.type
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var reason by rememberSaveable { mutableStateOf<ReportReason?>(null) }
    var detail by rememberSaveable { mutableStateOf("") }
    var alsoBlock by rememberSaveable { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var isDone by rememberSaveable { mutableStateOf(false) }
    val isMessage = target is ReportTarget.Message
    val nickname = target.user.nickname
    val title = if (isMessage) "메시지 신고" else "${nickname}님 신고"

    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Full, dismissible = !isSending) {
        // 가운데 제목 + 오른쪽 닫기
        Box(Modifier.fillMaxWidth().padding(horizontal = TMSpacing.screen).padding(top = TMSpacing.xs, bottom = TMSpacing.sm)) {
            Text(if (isDone) "신고 완료" else title, style = type.headline, color = colors.textPrimary, modifier = Modifier.align(Alignment.Center))
            TMIconButton(Icons.Rounded.Close, "닫기", onClick = onDismiss, modifier = Modifier.align(Alignment.CenterEnd), enabled = !isSending)
        }

        if (isDone) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = TMSpacing.screen).padding(bottom = TMSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
            ) {
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(88.dp).clip(CircleShape).background(colors.success.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.VerifiedUser, null, tint = colors.success, modifier = Modifier.size(40.dp))
                }
                Text("신고가 접수되었어요", style = type.title, color = colors.textPrimary)
                Text(
                    if (alsoBlock) "운영팀이 24시간 안에 확인하고 조치할게요.\n${nickname}님도 차단했어요." else "운영팀이 24시간 안에 확인하고 조치할게요.",
                    style = type.subheadline, color = colors.textSecondary, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.weight(1f))
                TMButton("확인", onClick = onDismiss)
            }
            return@TMSheet
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = TMSpacing.screen).padding(bottom = TMSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
        ) {
            // 누구(어떤 메시지)를 신고하는지 + 상대에게 알리지 않는다는 안내
            Row(Modifier.fillMaxWidth().tmCard(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                TMAvatar(nickname, size = 44.dp, imageUrl = target.user.profileImageUrl)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (isMessage) "${nickname}님의 메시지" else nickname, style = type.headline, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Lock, null, tint = colors.textTertiary, modifier = Modifier.size(12.dp))
                        Text("신고한 사실은 상대에게 알리지 않아요", style = type.caption, color = colors.textTertiary)
                    }
                }
            }

            // 어떤 문제인가요?
            Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                SectionTitle("어떤 문제인가요?")
                val shape = RoundedCornerShape(TMRadius.lg)
                Column(Modifier.fillMaxWidth().tmShadow(shape).clip(shape).background(colors.surface)) {
                    ReportReason.entries.forEachIndexed { index, item ->
                        if (index > 0) HorizontalDivider(color = colors.border.copy(alpha = 0.5f), modifier = Modifier.padding(start = 52.dp))
                        val selected = reason == item
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                .background(if (selected) colors.brand.copy(alpha = 0.06f) else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable(role = Role.RadioButton) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    reason = item
                                }
                                .semantics { this.selected = selected }
                                .padding(horizontal = TMSpacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                        ) {
                            Box(
                                Modifier.size(22.dp).border(2.dp, if (selected) colors.brand else colors.border, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) Box(Modifier.size(12.dp).clip(CircleShape).background(colors.brand))
                            }
                            Text(
                                item.title,
                                style = type.body.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                                color = colors.textPrimary,
                            )
                        }
                    }
                }
            }

            // 자세한 내용 (선택)
            Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                SectionTitle("자세한 내용", note = "선택")
                val shape = RoundedCornerShape(TMRadius.lg)
                Column(
                    Modifier.fillMaxWidth().tmShadow(shape).clip(shape).background(colors.surface).padding(TMSpacing.md),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
                ) {
                    Box(Modifier.fillMaxWidth().heightIn(min = 22.dp * 4)) {
                        if (detail.isEmpty()) Text("어떤 점이 문제인지 알려 주세요", style = type.body, color = colors.textTertiary)
                        BasicTextField(
                            value = detail,
                            onValueChange = { detail = it.take(500) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 22.dp * 4, max = 22.dp * 8),
                            textStyle = type.body.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.brand),
                        )
                    }
                    Text("${detail.length}/500", style = type.caption, color = colors.textTertiary)
                }
            }

            // 함께 차단하기 (체크 상자)
            val blockShape = RoundedCornerShape(TMRadius.lg)
            Row(
                Modifier.fillMaxWidth().tmShadow(blockShape).clip(blockShape).background(colors.surface)
                    .border(1.dp, if (alsoBlock) colors.danger.copy(alpha = 0.4f) else androidx.compose.ui.graphics.Color.Transparent, blockShape)
                    .clickable(role = Role.Checkbox) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        alsoBlock = !alsoBlock
                    }
                    .semantics { selected = alsoBlock }
                    .padding(TMSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
            ) {
                Icon(
                    if (alsoBlock) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, null,
                    tint = if (alsoBlock) colors.danger else colors.textTertiary, modifier = Modifier.size(24.dp),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${nickname}님 차단하기", style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                    Text(
                        "친구에서 삭제되고 서로 친구 요청·1:1 메시지를 보낼 수 없어요. 같은 여행 채팅방에서는 상대 메시지가 보이지 않아요.",
                        style = type.caption, color = colors.textSecondary,
                    )
                }
            }

            error?.let { TMBanner(TMBannerStyle.Error, it) }
        }

        // 맨 아래 고정 신고 버튼 + 처리 안내
        Column(
            Modifier.fillMaxWidth().background(colors.background).padding(horizontal = TMSpacing.screen).padding(top = TMSpacing.sm, bottom = TMSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            TMButton(
                if (reason == null) "신고 사유를 골라 주세요" else "신고하기",
                onClick = {
                    val chosen = reason ?: return@TMButton
                    isSending = true
                    error = null
                    scope.launch {
                        val failure = viewModel.report(target, chosen, detail, alsoBlock)
                        isSending = false
                        if (failure == null) {
                            if (alsoBlock) onBlocked()
                            isDone = true
                        } else {
                            error = failure
                        }
                    }
                },
                loading = isSending,
                enabled = reason != null,
            )
            Text(
                "운영팀이 24시간 안에 확인하고, 이용약관을 어긴 내용은 지우거나 계정을 정지해요.",
                style = type.caption, color = colors.textTertiary, textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String, note: String? = null) {
    Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text, style = TMTheme.type.headline, color = TMTheme.colors.textPrimary)
        if (note != null) Text(note, style = TMTheme.type.caption, color = TMTheme.colors.textTertiary)
    }
}

/**
 * 차단 확인창 (iOS UserSafetyMenu 의 tmConfirm). 차단하는 동안 창을 그대로 두고, 성공하면 onBlocked 후 onDismiss,
 * 실패하면 "차단하지 못했어요" 안내를 띄운다.
 */
@Composable
fun BlockConfirmDialog(user: ChatSender, onDismiss: () -> Unit, onBlocked: () -> Unit = {}) {
    val instance = rememberSaveable { UUID.randomUUID().toString() }
    val viewModel: SafetyViewModel = hiltViewModel(key = "block-$instance")
    val scope = rememberCoroutineScope()
    var isBlocking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val failure = error
    if (failure != null) {
        TMNotice("차단하지 못했어요", failure, onDismiss = onDismiss)
        return
    }
    TMDialogCard(onDismiss = { if (!isBlocking) onDismiss() }) {
        val colors = TMTheme.colors
        Box(Modifier.size(52.dp).clip(CircleShape).background(colors.danger.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Block, null, tint = colors.danger, modifier = Modifier.size(26.dp))
        }
        Text(
            "${user.nickname}님을 차단할까요?",
            style = TMTheme.type.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary,
            modifier = Modifier.padding(top = TMSpacing.md),
        )
        Text(
            "친구에서 삭제되고 서로 친구 요청·1:1 메시지를 보낼 수 없어요. 같은 여행 채팅방에서는 ${user.nickname}님의 메시지가 보이지 않아요. 설정 > 차단한 사용자에서 해제할 수 있어요.",
            style = TMTheme.type.callout, color = colors.textSecondary, modifier = Modifier.padding(top = TMSpacing.xs),
        )
        Row(Modifier.fillMaxWidth().padding(top = TMSpacing.xl), horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            TMDialogButton("취소", TMDialogButtonStyle.Cancel, onDismiss, Modifier.weight(1f), enabled = !isBlocking)
            TMDialogButton("차단", TMDialogButtonStyle.Destructive, {
                isBlocking = true
                scope.launch {
                    val result = viewModel.block(user.id)
                    isBlocking = false
                    if (result == null) {
                        onBlocked()
                        onDismiss()
                    } else {
                        error = result
                    }
                }
            }, Modifier.weight(1f), working = isBlocking)
        }
    }
}

/**
 * 프로필 화면 오른쪽 위 ⋯ 메뉴 (iOS UserSafetyMenu): (화면마다 다른 항목) + 신고하기·차단하기.
 * 신고 시트와 차단 확인창을 스스로 띄운다.
 */
@Composable
fun UserSafetyMenu(user: ChatSender, onBlocked: () -> Unit = {}, extraItems: List<TMMenuItem> = emptyList()) {
    var expanded by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var confirmsBlock by remember { mutableStateOf(false) }
    Box {
        TMIconButton(Icons.Rounded.MoreHoriz, "${user.nickname}님 관리", onClick = { expanded = true })
        TMDropdownMenu(
            expanded = expanded,
            onDismiss = { expanded = false },
            items = extraItems + listOf(
                TMMenuItem("신고하기", Icons.Rounded.Report, dividerBefore = extraItems.isNotEmpty()) { reporting = true },
                TMMenuItem("차단하기", Icons.Rounded.Block, destructive = true) { confirmsBlock = true },
            ),
        )
    }
    if (reporting) ReportSheet(ReportTarget.User(user), onDismiss = { reporting = false }, onBlocked = onBlocked)
    if (confirmsBlock) BlockConfirmDialog(user, onDismiss = { confirmsBlock = false }, onBlocked = onBlocked)
}

/** 설정 > 차단한 사용자: 목록과 차단 해제 (iOS BlockedUsersView) */
@Composable
fun BlockedUsersScreen(onBack: () -> Unit) {
    val viewModel: SafetyViewModel = hiltViewModel(key = "blocked-users")
    val colors = TMTheme.colors
    val type = TMTheme.type
    val scope = rememberCoroutineScope()
    var users by remember { mutableStateOf<List<BlockedUser>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var unblocking by remember { mutableStateOf<BlockedUser?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        viewModel.blockedUsers()
            .onSuccess { users = it; error = null }
            .onFailure { error = it.message }
    }
    LaunchedEffect(Unit) { load() }

    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMTopBar("차단한 사용자", onBack = onBack)
        TMRefreshBox(onRefresh = { load() }, modifier = Modifier.weight(1f)) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = TMSpacing.screen, vertical = TMSpacing.md),
                verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
            ) {
                error?.let { message -> item { TMBanner(TMBannerStyle.Error, message) } }
                val list = users
                when {
                    list == null -> if (error == null) item { TMLoading() }
                    list.isEmpty() -> item {
                        Box(Modifier.fillMaxWidth().padding(top = TMSpacing.xxxl), contentAlignment = Alignment.Center) {
                            TMEmptyState(Icons.Rounded.Block, "차단한 사용자가 없어요", "프로필이나 메시지의 메뉴에서 신고·차단할 수 있어요.")
                        }
                    }
                    else -> {
                        item {
                            Column(Modifier.fillMaxWidth().tmCard(padding = 0.dp)) {
                                list.forEachIndexed { index, user ->
                                    if (index > 0) HorizontalDivider(color = colors.border, modifier = Modifier.padding(start = 68.dp))
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = TMSpacing.md, vertical = TMSpacing.sm),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                                    ) {
                                        TMAvatar(user.nickname, size = 40.dp, imageUrl = user.profileImageUrl)
                                        Text(user.nickname, style = type.body, color = colors.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (busyId == user.id) {
                                            androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), color = colors.brand, strokeWidth = 2.dp)
                                        } else {
                                            TMButton("해제", onClick = { unblocking = user }, kind = TMButtonKind.Secondary, fullWidth = false, compact = true)
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Text(
                                "차단을 해제해도 친구 관계는 되살아나지 않아요. 다시 친구가 되려면 친구 요청을 보내 주세요.",
                                style = type.footnote, color = colors.textSecondary, modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    unblocking?.let { user ->
        TMAlert(
            title = "${user.nickname}님 차단을 해제할까요?",
            message = "다시 1:1 메시지와 친구 요청을 주고받을 수 있고, 채팅방에서 메시지가 다시 보여요.",
            confirmText = "해제",
            onConfirm = {
                busyId = user.id
                scope.launch {
                    val failure = viewModel.unblock(user.id)
                    busyId = null
                    if (failure == null) users = users?.filterNot { it.id == user.id } else error = failure
                }
            },
            onDismiss = { unblocking = null },
        )
    }
}

