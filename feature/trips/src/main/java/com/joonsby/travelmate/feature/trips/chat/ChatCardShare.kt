package com.joonsby.travelmate.feature.trips.chat

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.joonsby.travelmate.core.data.PayoutRepository
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmColor
import com.joonsby.travelmate.core.model.ChatCardPayload
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.core.model.ChatSettlementTransfer
import com.joonsby.travelmate.core.model.ExpenseCategory
import com.joonsby.travelmate.core.model.PayoutMethod
import com.joonsby.travelmate.core.model.TMCurrency
import com.joonsby.travelmate.core.model.TossTransferLink
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.core.model.wonText
import com.joonsby.travelmate.feature.trips.detail.icon
import com.joonsby.travelmate.feature.trips.settlement.TossTransferButton
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId
import javax.inject.Inject

private val CardShape = RoundedCornerShape(16.dp)
private fun Int.grouped(): String = "%,d".format(this)

/** 토스 송금 링크를 연다. 결과 안내 문구를 돌려준다. (iOS openURL 의 accepted 분기) */
internal fun Context.openChatTossLink(bank: String?, accountNumber: String?, amount: Int, memo: String): String =
    when (val made = TossTransferLink.make(bank, accountNumber, amount, memo)) {
        is TossTransferLink.Made.Failed -> made.problem.message
        is TossTransferLink.Made.Ok -> try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(made.link.url())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "토스 앱을 열었어요. 받는 분과 금액이 맞는지 꼭 확인해 주세요."
        } catch (_: ActivityNotFoundException) {
            "토스 앱을 열 수 없어요. 계좌 복사로 은행 앱에서 보내 주세요."
        } catch (_: SecurityException) {
            "토스 앱을 열 수 없어요. 계좌 복사로 은행 앱에서 보내 주세요."
        }
    }

internal fun Context.copyChatText(text: String) {
    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("계좌", text))
}

/** 카드 머리 띠: 아이콘 · 제목 · (오른쪽) */
@Composable
private fun CardHeader(icon: ImageVector, title: String, background: Color, vertical: Int = 7, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().background(background).padding(horizontal = TMSpacing.sm, vertical = vertical.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxs),
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(14.dp))
        Text(title, style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

/**
 * 채팅방에 공유된 일정·경비 카드 (iOS ChatShareCard). 공유한 때의 내용을 보여 준다.
 * onOpen 이 있으면 카드를 눌러 여행 화면으로 간다. 말풍선(RoomBubble)이 이미 누르기를 받으면 null 로 둔다.
 */
@Composable
fun ChatShareCardView(message: ChatMessage, store: ChatStore, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) {
    val payload = message.payload ?: ChatCardPayload()
    val kind = message.kind.orEmpty()
    val colors = TMTheme.colors
    val isItinerary = kind == "itinerary"
    val isSettlement = kind == "settlement"
    // 경비 카드 머리 색: 다크 모드에서도 흰 글씨가 잘 보이도록 진한 청록
    val expenseHeader = if (colors.isDark) tmColor(0x178A6E) else tmColor(0x1C9E80)
    Column(
        modifier
            .widthIn(min = 180.dp, max = 240.dp)
            .fillMaxWidth()
            .clip(CardShape)
            .background(colors.surface)
            .border(1.dp, colors.border.copy(alpha = 0.7f), CardShape)
            .then(if (onOpen != null) Modifier.clickable(role = Role.Button, onClickLabel = "여행에서 보기", onClick = onOpen) else Modifier),
    ) {
        CardHeader(
            if (isItinerary) Icons.Rounded.Event else if (isSettlement) Icons.Rounded.Receipt else Icons.Rounded.Payments,
            if (isItinerary) "일정 공유" else if (isSettlement) "정산 공유" else "경비 공유",
            if (isItinerary) colors.brand else if (isSettlement) colors.ink else expenseHeader,
        ) { Icon(Icons.Rounded.ChevronRight, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
        Column(Modifier.fillMaxWidth().padding(TMSpacing.sm), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when {
                isItinerary -> ItineraryBody(payload)
                isSettlement -> SettlementSummaryBody(payload)
                else -> ExpenseBody(payload)
            }
        }
    }
}

@Composable
private fun ItineraryBody(payload: ChatCardPayload) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    payload.dayDate?.let { day ->
        Text(
            listOfNotNull(TripDates.dayTitle(day), payload.startTime).joinToString(" · "),
            style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.brand,
        )
    }
    Text(payload.title ?: "일정", style = type.headline, color = colors.textPrimary)
    payload.placeName?.let { place ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.Place, null, tint = colors.textSecondary, modifier = Modifier.size(15.dp))
            Text(place, style = type.subheadline, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    payload.memo?.let { Text(it, style = type.footnote, color = colors.textTertiary, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun SettlementSummaryBody(payload: ChatCardPayload) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    Text("총 지출", style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
    Text("${(payload.total ?: 0).grouped()}원", style = type.titleSmall, color = colors.textPrimary)
    val transfers = payload.transfers.orEmpty()
    transfers.take(4).forEach { transfer ->
        TransferLine("${transfer.fromNickname ?: "?"} → ${transfer.toNickname ?: "?"}", "${transfer.amount.grouped()}원", colors.textPrimary)
    }
    if (transfers.size > 4) Text("외 ${transfers.size - 4}건", style = type.caption, color = colors.textTertiary)
}

@Composable
private fun ExpenseBody(payload: ChatCardPayload) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val category = ExpenseCategory.from(payload.category)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(category.icon, null, tint = colors.brandSecondary, modifier = Modifier.size(14.dp))
        Text(category.title, style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.brandSecondary)
    }
    Text(payload.title ?: "경비", style = type.headline, color = colors.textPrimary)
    payload.amount?.let { amount ->
        val original = payload.originalAmount
        val code = payload.currency
        if (original != null && code != null && code != "KRW") {
            Text(TMCurrency.find(code).format(original), style = type.titleSmall, color = colors.textPrimary)
            Text("약 ${amount.grouped()}원", style = type.footnote, color = colors.textSecondary)
        } else {
            Text("${amount.grouped()}원", style = type.titleSmall, color = colors.textPrimary)
        }
    }
    val details = listOfNotNull(
        payload.paidByNickname?.let { "$it 결제" },
        payload.splitCount?.takeIf { it > 1 }?.let { "${it}명이 나눠 내요" },
    )
    if (details.isNotEmpty()) Text(details.joinToString(" · "), style = type.footnote, color = colors.textSecondary)
}

/** 채팅 정산 카드가 받는 사람의 계좌를 찾을 때 쓰는 여행 멤버 계좌 (iOS TripPayoutLookup). 여행마다 한 번 불러온다. */
@HiltViewModel
class ChatCardPayoutViewModel @Inject constructor(private val payouts: PayoutRepository) : ViewModel() {
    private val cache = mutableMapOf<String, Map<String, PayoutMethod>>()

    suspend fun load(tripId: String): Map<String, PayoutMethod> = cache[tripId] ?: try {
        payouts.tripPayouts(tripId).filter { !it.isEmpty }.associateBy { it.userId }.also { cache[tripId] = it }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyMap()
    }
}

/**
 * 채팅방의 정산 카드 (iOS SettlementChatCard). 보는 사람에 따라 다르게 보인다.
 * - 보낼 사람: "김민지님에게 14,000원"과 토스로 송금·계좌 복사
 * - 받을 사람: 받을 돈 합계와 누가 보낼지
 * - 둘 다 아니면: 정산할 돈이 없다는 안내
 * 맨 아래 '자세히 보기'(onOpen)로 지금 정산 화면을 연다. 카드 전체를 누르기로 감싸지 않는다.
 * payoutLookup 을 주지 않으면 Hilt 로 [ChatCardPayoutViewModel] 을 쓴다.
 */
@Composable
fun SettlementChatCardView(
    message: ChatMessage,
    store: ChatStore,
    currentUserId: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    payoutLookup: (suspend (tripId: String) -> Map<String, PayoutMethod>)? = null,
) {
    val lookup = payoutLookup ?: hiltViewModel<ChatCardPayoutViewModel>().let { vm -> vm::load }
    val payload = message.payload ?: ChatCardPayload()
    val colors = TMTheme.colors
    val type = TMTheme.type
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var payouts by remember { mutableStateOf<Map<String, PayoutMethod>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeId by remember { mutableIntStateOf(0) }
    val transfers = payload.transfers.orEmpty()
    val outgoing = transfers.filter { it.from == currentUserId }
    val incoming = transfers.filter { it.to == currentUserId }

    LaunchedEffect(noticeId) {
        if (notice != null) {
            delay(5_000)
            notice = null
        }
    }
    fun show(text: String) {
        notice = text
        noticeId += 1
    }
    suspend fun payout(userId: String): PayoutMethod? {
        if (payouts == null) {
            loading = true
            payouts = lookup(message.tripId)
            loading = false
        }
        return payouts?.get(userId)
    }
    fun missingAccount(t: ChatSettlementTransfer) = "${t.toNickname ?: "받는 분"}님이 아직 정산 계좌를 등록하지 않았어요. 채팅으로 계좌를 물어봐 주세요."
    fun sendWithToss(t: ChatSettlementTransfer) = scope.launch {
        val p = payout(t.to) ?: return@launch show(missingAccount(t))
        show(context.openChatTossLink(p.bankName, p.accountNumber, t.amount, "여행 정산"))
    }
    fun copyAccount(t: ChatSettlementTransfer) = scope.launch {
        val text = payout(t.to)?.accountText(t.amount) ?: return@launch show(missingAccount(t))
        context.copyChatText(text)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        show("계좌를 복사했어요 · $text")
    }

    Column(
        modifier
            .widthIn(min = 220.dp, max = 264.dp)
            .fillMaxWidth()
            .clip(CardShape)
            .background(colors.surface)
            .border(1.dp, colors.border.copy(alpha = 0.7f), CardShape),
    ) {
        CardHeader(Icons.Rounded.Receipt, "정산", colors.ink, vertical = 8) {
            Text("총 ${(payload.total ?: 0).wonText}", style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
        }
        Column(Modifier.fillMaxWidth().padding(TMSpacing.sm), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            when {
                outgoing.isNotEmpty() -> {
                    Text("내가 보낼 돈", style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
                    outgoing.forEach { t ->
                        Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${t.toNickname ?: "멤버"}님에게", style = type.subheadline, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                Text(t.amount.wonText, style = type.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                            }
                            Row(Modifier.alpha(if (loading) 0.45f else 1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TossTransferButton({ sendWithToss(t) }, Modifier.weight(1f), compact = true, enabled = !loading)
                                Row(
                                    Modifier
                                        .weight(1f)
                                        .heightIn(min = 36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.surfaceMuted)
                                        .clickable(enabled = !loading, role = Role.Button) { copyAccount(t) },
                                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, null, tint = colors.textPrimary, modifier = Modifier.size(15.dp))
                                    Text("계좌 복사", style = type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                                }
                            }
                        }
                    }
                }
                incoming.isNotEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("내가 받을 돈", style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
                    Text(incoming.sumOf { it.amount }.wonText, style = type.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.success)
                    incoming.forEach { t ->
                        TransferLine("${t.fromNickname ?: "멤버"}님이 보내요", t.amount.wonText, colors.textPrimary)
                    }
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = colors.success, modifier = Modifier.size(16.dp))
                        Text("내가 보내거나 받을 돈은 없어요", style = type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.success)
                    }
                    transfers.take(3).forEach { t ->
                        TransferLine("${t.fromNickname ?: "?"} → ${t.toNickname ?: "?"}", t.amount.wonText, colors.textSecondary)
                    }
                    if (transfers.size > 3) Text("외 ${transfers.size - 3}건", style = type.caption, color = colors.textTertiary)
                }
            }
            notice?.let { text ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Info, null, tint = colors.textSecondary, modifier = Modifier.size(14.dp).padding(top = 1.dp))
                    Text(text, style = type.caption, color = colors.textSecondary)
                }
            }
            // 공유한 날 기준이라는 안내 + 자세히 보기
            Row(
                Modifier.fillMaxWidth().heightIn(min = 32.dp).clickable(role = Role.Button, onClickLabel = "여행의 정산 화면을 엽니다", onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val day = message.createdInstant?.atZone(ZoneId.systemDefault())?.toLocalDate()
                val style = type.footnote.copy(fontWeight = FontWeight.SemiBold)
                Text("${day?.let { "${it.monthValue}월 ${it.dayOfMonth}일" }.orEmpty()} 기준", style = style, color = colors.textTertiary)
                Spacer(Modifier.weight(1f))
                Text("자세히 보기", style = style, color = colors.brand)
                Icon(Icons.Rounded.ChevronRight, null, tint = colors.brand, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun TransferLine(label: String, amount: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = TMTheme.type.footnote, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(4.dp))
        Text(amount, style = TMTheme.type.footnote, color = color)
    }
}
