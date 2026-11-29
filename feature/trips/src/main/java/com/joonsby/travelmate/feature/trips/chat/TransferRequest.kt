package com.joonsby.travelmate.feature.trips.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Payments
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextField
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.AmountInput
import com.joonsby.travelmate.core.model.ChatCardPayload
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.core.model.wonText
import com.joonsby.travelmate.feature.trips.settlement.TossTransferButton
import kotlinx.coroutines.launch

/**
 * "나에게 보내 주세요" 카드 (iOS TransferRequestCard). 받은 멤버는 토스로 송금하기·계좌 복사를 쓸 수 있다.
 * 송금 여부는 기록하지 않는다. 카드 전체를 누르기로 감싸지 않는다.
 */
@Composable
fun TransferRequestCard(message: ChatMessage, store: ChatStore, isMine: Boolean, modifier: Modifier = Modifier) {
    val payload = message.payload ?: ChatCardPayload()
    val colors = TMTheme.colors
    val type = TMTheme.type
    val context = LocalContext.current
    var notice by remember { mutableStateOf<String?>(null) }
    val shape = RoundedCornerShape(16.dp)
    val amount = payload.amount ?: 0
    val accountText = "${payload.bankName.orEmpty()} ${payload.accountNumber.orEmpty()}${payload.accountHolder?.let { " ($it)" }.orEmpty()} ${"%,d".format(amount)}원"

    Column(modifier.width(250.dp).clip(shape).background(colors.surface).border(1.dp, colors.border.copy(alpha = 0.7f), shape)) {
        Row(
            Modifier.fillMaxWidth().background(colors.highlight).padding(horizontal = TMSpacing.md, vertical = TMSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Rounded.Payments, null, tint = Color.White, modifier = Modifier.size(14.dp))
            Text("송금 요청", style = type.caption.copy(fontWeight = FontWeight.Bold), color = Color.White)
        }
        Column(Modifier.fillMaxWidth().padding(TMSpacing.md), verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            Text(amount.wonText, style = type.titleSmall, color = colors.textPrimary)
            payload.title?.let { Text(it, style = type.subheadline, color = colors.textSecondary) }
            Text(
                "${if (isMine) "내" else message.sender?.nickname ?: "멤버"} 계좌 · ${payload.bankName.orEmpty()} ${payload.accountNumber.orEmpty()}",
                style = type.caption, color = colors.textTertiary,
            )
            if (isMine) {
                Text("멤버가 이 카드에서 토스로 보내거나 계좌를 복사할 수 있어요.", style = type.caption, color = colors.textTertiary)
            } else {
                TossTransferButton(
                    { notice = context.openChatTossLink(payload.bankName, payload.accountNumber, amount, "여행짜자") },
                    Modifier.fillMaxWidth(), title = "토스로 송금하기", compact = true,
                )
                TMButton(
                    "계좌 복사",
                    {
                        context.copyChatText(accountText)
                        notice = "계좌번호와 금액을 복사했어요"
                    },
                    kind = TMButtonKind.Subtle, icon = Icons.Rounded.ContentCopy, compact = true,
                )
            }
            notice?.let { Text(it, style = type.caption, color = colors.textSecondary) }
            Text("앱에서 돈이 오가지 않고, 송금했는지도 기록하지 않아요.", style = type.caption.copy(fontSize = 11.sp), color = colors.textTertiary)
        }
    }
}

/**
 * 송금 요청 보내기: 금액과 메모 (iOS TransferRequestComposer). 보내면 store.sendTransferRequest 로 카드를 보낸다.
 * 내 계좌가 없는 등 실패하면 서버 문구를 배너로 보여 준다. (iOS 도 계좌 등록 화면으로 보내지 않는다)
 */
@Composable
fun TransferRequestSheet(store: ChatStore, tripId: String, onDismiss: () -> Unit) {
    val colors = TMTheme.colors
    val scope = rememberCoroutineScope()
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val amount = amountText.filter(Char::isDigit).toIntOrNull()?.takeIf { it in 1..1_000_000_000 }

    fun send() {
        // 누르는 순간의 입력값으로 보낸다 (시트 안 버튼이 예전 값을 붙잡고 있지 않게)
        val value = amountText.toIntOrNull()?.takeIf { it in 1..1_000_000_000 } ?: return
        sending = true
        scope.launch {
            val trimmed = note.trim()
            val memo = trimmed.takeIf { it.isNotEmpty() }?.let { it.substring(0, it.offsetByCodePoints(0, minOf(30, it.codePointCount(0, it.length)))) }
            error = store.sendTransferRequest(value, memo, tripId)
            sending = false
            if (error == null) onDismiss()
        }
    }

    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Medium, dismissible = !sending) {
        TMSheetHeader(
            "송금 요청",
            leading = "취소" to onDismiss,
            trailing = "보내기" to ::send,
            trailingEnabled = amount != null && !sending,
        )
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(TMSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
        ) {
            TMTextField(
                label = "받을 금액",
                value = amountText,
                // 숫자만 담고 세 자리 콤마는 보여 줄 때만 찍는다 (입력 중 커서가 밀리지 않게)
                onValueChange = { amountText = it.filter(Char::isDigit).trimStart('0').take(10) },
                visualTransformation = TransferAmountGrouping,
                placeholder = "0",
                icon = Icons.Rounded.Payments,
                helper = amount?.wonText,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                focusRequester = focus,
            )
            TMTextField(label = "메모 (선택)", value = note, onValueChange = { note = it }, placeholder = "택시비", icon = Icons.AutoMirrored.Rounded.Notes)
            Text(
                "내 계좌로 보내 달라는 카드를 보내요. 멤버는 카드에서 토스로 송금하거나 계좌를 복사할 수 있어요. 앱에서 돈이 오가지는 않아요.",
                style = TMTheme.type.caption, color = colors.textTertiary,
            )
            error?.let { TMBanner(TMBannerStyle.Error, it) }
        }
    }
}

/** 숫자만 있는 입력에 세 자리마다 콤마를 찍어 보여 준다 (1234000 → 1,234,000) */
private object TransferAmountGrouping : androidx.compose.ui.text.input.VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.input.TransformedText {
        val digits = text.text
        val grouped = AmountInput.grouped(digits)
        val mapping = object : androidx.compose.ui.text.input.OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                // 숫자를 offset 개 지난 자리 (콤마는 건너뛴다)
                var seen = 0
                grouped.forEachIndexed { index, c -> if (seen == offset) return index; if (c.isDigit()) seen++ }
                return grouped.length
            }
            override fun transformedToOriginal(offset: Int) = grouped.take(offset).count(Char::isDigit)
        }
        return androidx.compose.ui.text.input.TransformedText(androidx.compose.ui.text.AnnotatedString(grouped), mapping)
    }
}
