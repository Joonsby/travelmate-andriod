package com.joonsby.travelmate.feature.trips.settlement

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.model.PayoutMethod
import com.joonsby.travelmate.core.model.Settlement
import com.joonsby.travelmate.core.model.Settlement.PaymentState
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.core.model.wonText
import com.joonsby.travelmate.feature.trips.detail.TripDetailViewModel
import com.joonsby.travelmate.feature.trips.payout.PayoutSettingsSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** '토스로 송금'을 누른 뒤의 안내 */
private sealed interface TossAttempt {
    data object Opened : TossAttempt
    data class Failed(val message: String) : TossAttempt
}

private enum class CheckStage { Unsent, Sent, Confirmed }

/**
 * 내가 보낼 돈 / 받을 돈 한 건 (iOS TransferRow).
 * 앱이 돈을 보내지는 않는다. 보냈어요/받았어요는 사람이 표시한 기록이다.
 */
@Composable
internal fun TransferRow(viewModel: TripDetailViewModel, transfer: Settlement.Transfer) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me = viewModel.currentUserId
    val sending = transfer.from == me
    val otherId = if (sending) transfer.to else transfer.from
    val otherName = "${viewModel.displayName(otherId)}님"
    val needsTalk = transfer.state == PaymentState.Disputed && transfer.payment?.needsTalk == true
    val reaffirmed = transfer.state == PaymentState.Sent && transfer.payment?.reaffirmedAt != null

    var working by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var feedbackId by remember { mutableIntStateOf(0) }
    var tossAttempt by remember { mutableStateOf<TossAttempt?>(null) }
    var awaitsReturn by remember { mutableStateOf(false) }
    var asksSent by remember { mutableStateOf(false) }
    var asksDispute by remember { mutableStateOf(false) }
    var asksReaffirm by remember { mutableStateOf(false) }
    var asksCash by remember { mutableStateOf(false) }
    var editsPayout by remember { mutableStateOf(false) }

    // 서버에 표시하는 동안 버튼을 막는다.
    fun act(operation: suspend () -> Unit) {
        if (working) return
        working = true
        scope.launch {
            try { operation() } finally { working = false }
        }
    }

    // 복사하고 무엇을 복사했는지 아래에 잠깐 보여 준다.
    fun copy(text: String, notice: String) {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("정산", text))
        feedback = notice
        feedbackId++
    }
    LaunchedEffect(feedbackId) {
        if (feedback != null) {
            delay(4_000)
            feedback = null
        }
    }

    fun sendWithToss(payout: PayoutMethod?) {
        val problem = context.openTossTransfer(payout, transfer.amount, viewModel.trip.title)
        tossAttempt = if (problem == null) TossAttempt.Opened else TossAttempt.Failed(problem)
        awaitsReturn = problem == null
    }

    // 토스에서 돌아오면 보냈는지 한 번 묻는다. (앱은 송금이 끝났는지 알 수 없다)
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentState by rememberUpdatedState(transfer.state)
    val currentAwaits by rememberUpdatedState(awaitsReturn)
    DisposableEffect(lifecycleOwner) {
        var left = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> left = true
                Lifecycle.Event.ON_RESUME -> if (left && currentAwaits) {
                    left = false
                    awaitsReturn = false
                    if (currentState != PaymentState.Sent && currentState != PaymentState.Confirmed) asksSent = true
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val tint = when (transfer.state) {
        PaymentState.Confirmed -> colors.success
        PaymentState.Disputed -> colors.danger
        else -> if (sending) colors.brand else colors.success
    }
    val shape = RoundedCornerShape(TMRadius.lg)
    Column(
        Modifier
            .fillMaxWidth()
            .tmShadow(shape)
            .clip(shape)
            .background(colors.surface)
            .border(1.5.dp, tint.copy(alpha = 0.45f), shape),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            // 왼쪽 굵은 색 띠
            Box(Modifier.width(5.dp).fillMaxHeight().background(tint))
            Column(Modifier.weight(1f).padding(TMSpacing.md), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                // 보내는 사람은 못 받았다는 답을 받았을 때만 상태 칩. 한 줄에 다 안 들어가면 금액 아래로 내린다 (iOS ViewThatFits)
                val showsChip = sending && transfer.state == PaymentState.Disputed
                val avatar: @Composable () -> Unit = { TMAvatar(viewModel.displayName(otherId), size = 40.dp, imageUrl = viewModel.person(otherId)?.profileImageUrl) }
                val amount: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            if (sending) "${otherName}에게 보낼 돈" else "${otherName}에게 받을 돈",
                            style = type.footnote, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(transfer.amount.wonText, style = type.title.digits(), color = if (sending) colors.textPrimary else colors.success, maxLines = 1)
                    }
                }
                val chip: @Composable () -> Unit = { StateChip(sending, transfer.state, needsTalk) }
                FitsOrStacks(
                    Modifier.semantics(mergeDescendants = true) {},
                    probe = {
                        Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) { avatar(); amount(); if (showsChip) chip() }
                    },
                    oneLine = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                            avatar()
                            Box(Modifier.weight(1f)) { amount() }
                            if (showsChip) chip()
                        }
                    },
                    stacked = {
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                            avatar()
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
                                amount()
                                if (showsChip) chip()
                            }
                        }
                    },
                )

                if (sending) {
                    val payout = viewModel.payout(transfer.to)
                    val accountText = payout?.accountText(transfer.amount)
                    val copyAccount: (() -> Unit)? = accountText?.let { text -> { copy(text, "계좌가 복사되었어요 · $text") } }
                    when (transfer.state) {
                        PaymentState.Sent -> SentCheckRow(viewModel, transfer, CheckStage.Sent, reaffirmed, onMark = {}, onCancel = { act { viewModel.cancelSent(transfer) } })
                        PaymentState.Confirmed -> SentCheckRow(viewModel, transfer, CheckStage.Confirmed, reaffirmed, onMark = {}, onCancel = {})
                        PaymentState.Pending -> {
                            TransferButtons({ sendWithToss(payout) }, copyAccount)
                            SentCheckRow(viewModel, transfer, CheckStage.Unsent, reaffirmed, onMark = { act { viewModel.markSent(transfer) } }, onCancel = {})
                            tossAttempt?.let { TossHelp(it, payout, transfer.amount, { tossAttempt = null }, ::copy) }
                        }
                        PaymentState.Disputed -> {
                            if (needsTalk) {
                                StatusLine("못 받았다는 답이 두 번 오갔어요. 앱에서는 더 주고받지 않으니 ${otherName}과 직접 확인해 주세요.", Icons.Rounded.People, colors.danger)
                            } else {
                                StatusLine("${otherName}이 아직 못 받았대요. 토스나 은행 앱에서 보낸 내역을 확인해 주세요.", Icons.Rounded.Error, colors.danger)
                            }
                            TransferButtons({ sendWithToss(payout) }, copyAccount)
                            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                                // 실제로 보냈는데 못 받았다는 답을 받은 경우: 받은 사람에게 다시 확인할 차례를 넘긴다.
                                if (!needsTalk) {
                                    ActionButton("보낸 게 맞아요", Modifier.weight(1f), Icons.Rounded.Verified, filled = true) { asksReaffirm = true }
                                }
                                ActionButton("다시 보냈어요", Modifier.weight(1f), Icons.AutoMirrored.Rounded.Send) { act { viewModel.markSent(transfer) } }
                            }
                            tossAttempt?.let { TossHelp(it, payout, transfer.amount, { tossAttempt = null }, ::copy) }
                        }
                    }
                    AnimatedVisibility(feedback != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = colors.success, modifier = Modifier.size(14.dp))
                            Text(feedback.orEmpty(), style = type.caption.semibold, color = colors.success)
                        }
                    }
                } else {
                    ReceiverActions(
                        viewModel, transfer, otherName, needsTalk, reaffirmed,
                        onDispute = { asksDispute = true },
                        onConfirm = { act { viewModel.confirmReceived(transfer) } },
                        onCash = { asksCash = true },
                        onRegisterAccount = { editsPayout = true },
                    )
                }
                History(viewModel, transfer)
            }
        }
    }

    if (asksSent) {
        TMAlert(
            "${otherName}에게 ${transfer.amount.wonText} 보냈어요?", "보냈다고 표시하면 ${otherName}에게 알려 드려요.", "보냈어요",
            onConfirm = { act { viewModel.markSent(transfer) } }, onDismiss = { asksSent = false }, dismissText = "아직이요",
        )
    }
    if (asksDispute) {
        // 못 받았다고 알리기 전에 통장을 먼저 보게 한다.
        val tail = if (transfer.payment?.isLastDispute == true) "이번에 알리면 앱에서는 더 주고받지 않고, 두 분이 직접 확인하게 돼요."
        else "${otherName}에게 못 받았다고 알려요."
        TMAlert(
            "정말 아직 못 받았나요?", "통장이나 토스 앱에서 입금 내역을 먼저 확인해 주세요. $tail", "못 받았어요",
            onConfirm = { act { viewModel.disputeReceived(transfer) } }, onDismiss = { asksDispute = false }, destructive = true, dismissText = "다시 볼게요",
        )
    }
    if (asksCash) {
        TMAlert(
            "현금 등으로 이미 받았나요?",
            "${otherName}이 앱에서 보냈다고 표시하지 않아도, 받았다고 확인하면 이 정산이 끝나요. ${otherName}에게도 알려 드려요.", "받았어요",
            onConfirm = { act { viewModel.confirmReceived(transfer) } }, onDismiss = { asksCash = false }, dismissText = "아직이요",
        )
    }
    if (asksReaffirm) {
        TMAlert(
            "보낸 게 맞나요?",
            "토스나 은행 앱의 이체 내역을 한 번 더 확인해 주세요. ${otherName}에게 통장을 다시 확인해 달라고 알려요. 또 못 받았다고 하면 두 분이 직접 확인하게 돼요.",
            "보낸 게 맞아요",
            onConfirm = { act { viewModel.reaffirmSent(transfer) } }, onDismiss = { asksReaffirm = false }, dismissText = "다시 볼게요",
        )
    }
    if (editsPayout) {
        PayoutSettingsSheet(reason = null, onDismiss = { editsPayout = false }, onSaved = { scope.launch { viewModel.loadPayouts() } })
    }
}

/** 토스로 송금 + 계좌 복사 */
@Composable
private fun TransferButtons(onToss: () -> Unit, onCopyAccount: (() -> Unit)?) {
    Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        TossTransferButton(onToss, Modifier.weight(1f))
        if (onCopyAccount != null) SmallButton("계좌 복사", Icons.Rounded.ContentCopy, Modifier.weight(1f), onCopyAccount)
    }
}

@Composable
private fun StateChip(sending: Boolean, state: PaymentState, needsTalk: Boolean) {
    val colors = TMTheme.colors
    val (text, color) = when {
        needsTalk -> "직접 확인 필요" to colors.danger
        sending -> when (state) {
            PaymentState.Pending -> "아직 안 보냈어요" to colors.highlight
            PaymentState.Sent -> "보냈어요" to colors.brand
            PaymentState.Confirmed -> "받았대요" to colors.success
            PaymentState.Disputed -> "못 받았대요" to colors.danger
        }
        else -> when (state) {
            PaymentState.Pending -> "아직 안 받았어요" to colors.textTertiary
            PaymentState.Sent -> "보냈대요" to colors.highlight
            PaymentState.Confirmed -> "받았어요" to colors.success
            PaymentState.Disputed -> "못 받았다고 했어요" to colors.danger
        }
    }
    Text(
        text, style = TMTheme.type.caption.semibold, color = color, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.12f)).padding(horizontal = TMSpacing.xs, vertical = 4.dp),
    )
}

/** 보내는 사람의 체크 줄: ○ 보내기 전(눌러서 체크) → ✓ 보냈어요(취소) → ✓✓ 끝났어요 */
@Composable
private fun SentCheckRow(viewModel: TripDetailViewModel, transfer: Settlement.Transfer, stage: CheckStage, reaffirmed: Boolean, onMark: () -> Unit, onCancel: () -> Unit) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val name = viewModel.displayName(transfer.to)
    val title = when (stage) {
        CheckStage.Unsent -> "송금을 마쳤으면 체크해 주세요"
        CheckStage.Sent -> if (reaffirmed) "보낸 게 맞다고 했어요" else "보냈어요"
        CheckStage.Confirmed -> "끝났어요"
    }
    val tail = when (stage) {
        CheckStage.Unsent -> "님에게 알려 드려요"
        CheckStage.Sent -> if (reaffirmed) "님에게 다시 확인해 달라고 했어요" else "님에게 알렸어요"
        CheckStage.Confirmed -> "님이 받았다고 확인했어요"
    }
    val shape = RoundedCornerShape(12.dp)
    val background = when (stage) {
        CheckStage.Confirmed -> colors.success.copy(alpha = 0.1f)
        CheckStage.Unsent -> colors.brand.copy(alpha = 0.06f)
        CheckStage.Sent -> colors.surface
    }
    val border = when (stage) {
        CheckStage.Confirmed -> colors.success.copy(alpha = 0.5f)
        CheckStage.Unsent -> colors.brand.copy(alpha = 0.35f)
        CheckStage.Sent -> colors.borderStrong
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(1.2.dp, border, shape)
            .then(if (stage == CheckStage.Unsent) Modifier.clickable(role = Role.Button, onClickLabel = "송금을 마쳤어요. 체크하면 ${name}님에게 알려 드려요", onClick = onMark) else Modifier)
            .padding(TMSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            when (stage) {
                CheckStage.Unsent -> Icon(Icons.Rounded.RadioButtonUnchecked, null, tint = colors.textSecondary, modifier = Modifier.size(28.dp))
                CheckStage.Sent -> Icon(Icons.Rounded.CheckCircle, null, tint = colors.brand, modifier = Modifier.size(28.dp))
                CheckStage.Confirmed -> DoubleCheck()
            }
        }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = type.subheadline.semibold, color = if (stage == CheckStage.Confirmed) colors.success else colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row {
                if (stage == CheckStage.Unsent) Text("체크하면 ", style = type.caption, color = colors.textSecondary, maxLines = 1)
                Text(name, style = type.caption, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Text(tail, style = type.caption, color = colors.textSecondary, maxLines = 1)
            }
        }
        // 취소는 상대가 확인하기 전에만
        if (stage == CheckStage.Sent && !reaffirmed) {
            Text(
                "취소", style = type.footnote.semibold, color = colors.brand,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onCancel).padding(horizontal = 6.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ReceiverActions(
    viewModel: TripDetailViewModel,
    transfer: Settlement.Transfer,
    otherName: String,
    needsTalk: Boolean,
    reaffirmed: Boolean,
    onDispute: () -> Unit,
    onConfirm: () -> Unit,
    onCash: () -> Unit,
    onRegisterAccount: () -> Unit,
) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    when (transfer.state) {
        PaymentState.Sent -> {
            if (reaffirmed) StatusLine("${otherName}이 보낸 게 맞대요. 입금자명과 날짜로 통장을 다시 확인해 주세요.", Icons.Rounded.Verified, colors.highlight)
            else StatusLine("${otherName}이 보냈대요. 통장에 들어왔는지 확인해 주세요.", Icons.AutoMirrored.Rounded.Send, colors.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                ActionButton("아직 못 받았어요", Modifier.weight(1f), tint = colors.danger, onClick = onDispute)
                ActionButton("받았어요", Modifier.weight(1f), Icons.Rounded.Check, tint = colors.success, filled = true, onClick = onConfirm)
            }
        }
        PaymentState.Confirmed -> DoneRow("받았다고 확인했어요")
        PaymentState.Disputed -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(if (needsTalk) Icons.Rounded.People else Icons.Rounded.Error, null, tint = colors.danger, modifier = Modifier.size(16.dp).padding(top = 1.dp))
                Text(if (needsTalk) "두 번 오갔어요. ${otherName}과 직접 확인해 주세요." else "아직 못 받았다고 알렸어요", style = type.footnote, color = colors.danger)
            }
            ActionButton("받았어요", icon = Icons.Rounded.Check, tint = colors.success, compact = true, onClick = onConfirm)
        }
        PaymentState.Pending -> {
            // 받을 사람은 지금 할 일이 없다. 현금 등으로 이미 받았으면 확인창으로 표시한다.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Icon(Icons.Rounded.Notifications, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                Text("보내면 알려 드려요", style = type.footnote.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Row(
                    Modifier.height(34.dp).clip(CircleShape).background(colors.surface).border(1.2.dp, colors.borderStrong, CircleShape)
                        .clickable(role = Role.Button, onClick = onCash).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Payments, null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                    Text("현금으로 받았어요", style = type.footnote.semibold, color = colors.textPrimary, maxLines = 1)
                }
            }
            if (viewModel.payout(viewModel.currentUserId) == null) {
                SettlementLinkRow("받을 계좌 등록하기", Icons.Rounded.AccountBalance, onRegisterAccount, trailing = "멤버가 쉽게 보내요")
            }
        }
    }
}

/** 받은 사람이 확인해 끝난 줄 */
@Composable
private fun DoneRow(detail: String) {
    val colors = TMTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(colors.success.copy(alpha = 0.1f)).border(1.dp, colors.success.copy(alpha = 0.5f), shape)
            .padding(TMSpacing.sm).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) { DoubleCheck() }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("끝났어요", style = TMTheme.type.subheadline.semibold, color = colors.success)
            Text(detail, style = TMTheme.type.caption, color = colors.textSecondary, maxLines = 1)
        }
    }
}

/** 토스를 연 뒤(또는 열지 못했을 때)의 안내와 계좌번호·금액 따로 복사 */
@Composable
private fun TossHelp(attempt: TossAttempt, payout: PayoutMethod?, amount: Int, onClose: () -> Unit, copy: (String, String) -> Unit) {
    val colors = TMTheme.colors
    val account = payout?.accountNumber?.trim()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.sm)).background(colors.surface).padding(TMSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            val opened = attempt is TossAttempt.Opened
            Icon(if (opened) Icons.Rounded.Info else Icons.Rounded.Warning, null, tint = if (opened) colors.brand else colors.highlight, modifier = Modifier.size(16.dp))
            Text(
                when (attempt) {
                    // 토스가 열렸다는 것만 알 수 있다. 값이 채워졌다고 말하지 않는다.
                    TossAttempt.Opened -> "토스 앱을 열었어요. 받는 분 은행·계좌번호·금액이 채워지지 않을 수 있으니, 송금 전에 토스 화면에서 꼭 확인해 주세요. 비어 있으면 아래에서 복사해 붙여 넣으면 돼요."
                    is TossAttempt.Failed -> attempt.message
                },
                style = TMTheme.type.caption, color = colors.textPrimary, modifier = Modifier.weight(1f),
            )
            Icon(Icons.Rounded.Close, "안내 닫기", tint = colors.textTertiary, modifier = Modifier.size(20.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose).padding(3.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            if (!account.isNullOrEmpty()) {
                CopyChip("계좌번호 복사", Modifier.weight(1f)) {
                    val bank = payout.bankName?.let { "$it " }.orEmpty()
                    // 은행·토스 앱에 붙여 넣기 좋게 숫자만 복사한다.
                    copy(account.filter { it.isDigit() }, "계좌번호를 복사했어요 · $bank$account")
                }
            }
            CopyChip("금액 복사", Modifier.weight(1f)) { copy(amount.toString(), "보낼 금액 ${amount.wonText}을 복사했어요.") }
        }
    }
}

@Composable
private fun CopyChip(title: String, modifier: Modifier, onClick: () -> Unit) {
    val colors = TMTheme.colors
    Row(
        modifier.heightIn(min = 32.dp).clip(CircleShape).background(colors.brand.copy(alpha = 0.12f)).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = TMSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.ContentCopy, null, tint = colors.brand, modifier = Modifier.size(14.dp))
        Text(title, style = TMTheme.type.caption.semibold, color = colors.brand, maxLines = 1)
    }
}

/** 무언가를 바꾸는 버튼. filled: 중요한 쪽(채움), 아니면 테두리. compact: 줄 오른쪽에 붙는 작은 버튼 */
@Composable
private fun ActionButton(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = TMTheme.colors.brand,
    filled: Boolean = false,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val content = if (filled) Color.White else tint
    Row(
        modifier
            .heightIn(min = if (compact) 36.dp else 44.dp)
            .clip(shape)
            .background(if (filled) tint else TMTheme.colors.surface)
            .then(if (filled) Modifier else Modifier.border(1.2.dp, tint.copy(alpha = 0.6f), shape))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) TMSpacing.sm else TMSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, tint = content, modifier = Modifier.size(18.dp))
        Text(title, style = TMTheme.type.subheadline.semibold, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 보조 버튼: 흰 바탕 + 테두리 */
@Composable
private fun SmallButton(title: String, icon: ImageVector?, modifier: Modifier, onClick: () -> Unit) {
    val colors = TMTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.heightIn(min = 44.dp).clip(shape).background(colors.surface).border(1.2.dp, colors.borderStrong, shape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = TMSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
        Text(title, style = TMTheme.type.subheadline.semibold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StatusLine(text: String, icon: ImageVector, tint: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp).padding(top = 1.dp))
        Text(text, style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary, modifier = Modifier.weight(1f))
    }
}

// 기록

private val dayFormat = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)
private val timeFormat = DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN)

/** 누가 언제 무엇을 눌렀는지 (세로 타임라인). 두 번 이상 오갔을 때만 펼칠 수 있게 둔다. */
@Composable
private fun History(viewModel: TripDetailViewModel, transfer: Settlement.Transfer) {
    val events = transfer.payment?.history ?: return
    if (events.size < 2) return
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.padding(top = TMSpacing.xxs), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        SettlementLinkRow(
            "주고받은 기록", Icons.Rounded.History, { expanded = !expanded },
            trailing = "${events.size}개", expanded = expanded,
        )
        AnimatedVisibility(expanded) { HistoryList(viewModel, events) }
    }
}

@Composable
private fun HistoryList(viewModel: TripDetailViewModel, events: List<Settlement.Payment.Event>) {
    val zone = ZoneId.systemDefault()
    val dated = events.map { it to TripDates.parseInstant(it.at)?.atZone(zone) }
    val days = dated.groupBy { it.second?.toLocalDate() }.toList().sortedBy { it.first }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TMTheme.colors.surface).padding(TMSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        days.forEach { (day, rows) ->
            Column {
                Text(day?.format(dayFormat).orEmpty(), style = TMTheme.type.caption.semibold, color = TMTheme.colors.textTertiary, modifier = Modifier.padding(bottom = TMSpacing.xxs))
                rows.forEachIndexed { index, (event, time) ->
                    HistoryRow(viewModel, event, time?.format(timeFormat).orEmpty(), isFirst = index == 0, isLast = index == rows.lastIndex)
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(viewModel: TripDetailViewModel, event: Settlement.Payment.Event, time: String, isFirst: Boolean, isLast: Boolean) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val (title, icon, tint) = when (event.kind) {
        "sent" -> Triple("보냈어요", Icons.AutoMirrored.Rounded.Send, colors.brand)
        "cancelled" -> Triple("보냈어요 취소", Icons.AutoMirrored.Rounded.Undo, colors.textTertiary)
        "confirmed" -> Triple("받았어요", Icons.Rounded.Check, colors.success)
        "disputed" -> Triple("아직 못 받았어요", Icons.Rounded.PriorityHigh, colors.danger)
        "reaffirmed" -> Triple("보낸 게 맞아요", Icons.Rounded.Verified, colors.brand)
        else -> Triple(event.kind, Icons.Rounded.RadioButtonUnchecked, colors.textTertiary)
    }
    Row(Modifier.fillMaxWidth().height(44.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Box(Modifier.width(24.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).width(2.dp).background(if (isFirst) Color.Transparent else colors.border))
                Box(Modifier.weight(1f).width(2.dp).background(if (isLast) Color.Transparent else colors.border))
            }
            Box(Modifier.size(24.dp).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(viewModel.displayName(event.actorId), style = type.subheadline.bold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Text(title, style = type.subheadline, color = if (event.kind == "disputed") colors.danger else colors.textPrimary, maxLines = 1)
            val amount = event.amount
            if (amount != null && (event.kind == "sent" || event.kind == "confirmed")) {
                Text(amount.toInt().wonText, style = type.footnote.digits(), color = colors.textSecondary, maxLines = 1)
            }
        }
        Text(time, style = type.caption.digits(), color = colors.textTertiary, maxLines = 1)
    }
}

/**
 * 한 줄(probe 의 실제 폭)이 들어가면 oneLine, 아니면 stacked 를 그린다 (iOS ViewThatFits).
 * 카드가 높이를 미리 묻기(IntrinsicSize) 때문에 SubcomposeLayout 이 아닌 Layout 으로 만든다.
 */
@Composable
private fun FitsOrStacks(
    modifier: Modifier,
    probe: @Composable () -> Unit,
    oneLine: @Composable () -> Unit,
    stacked: @Composable () -> Unit,
) {
    androidx.compose.ui.layout.Layout(listOf(probe, oneLine, stacked), modifier) { (probes, lines, stacks), constraints ->
        val needed = probes.maxOfOrNull { it.maxIntrinsicWidth(androidx.compose.ui.unit.Constraints.Infinity) } ?: 0
        val chosen = if (needed <= constraints.maxWidth) lines else stacks
        val placeables = chosen.map { it.measure(constraints.copy(minHeight = 0)) }
        layout(placeables.maxOfOrNull { it.width } ?: 0, placeables.maxOfOrNull { it.height } ?: 0) {
            placeables.forEach { it.placeRelative(0, 0) }
        }
    }
}
