package com.joonsby.travelmate.feature.trips.settlement

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmColor
import com.joonsby.travelmate.core.model.PayoutMethod
import com.joonsby.travelmate.core.model.TossTransferLink

/** 토스 브랜드 파란색 */
internal val TossBlue = tmColor(0x3182F6)

/** 토스 앱을 열지 못했을 때 안내 */
internal const val TossOpenFailed = "토스 앱을 열 수 없어요. 토스가 설치되어 있는지 확인하거나, 계좌번호와 금액을 복사해 은행 앱에서 보내 주세요."

/** 토스 송금 링크를 열어 본다. 열었으면 null, 아니면 화면에 보여 줄 안내 */
internal fun Context.openTossTransfer(payout: PayoutMethod?, amount: Int, tripTitle: String): String? {
    val memo = "${tripTitle.take(TossTransferLink.MAX_MESSAGE_LENGTH - 3)} 정산"
    return when (val made = TossTransferLink.make(payout?.bankName, payout?.accountNumber, amount, memo)) {
        is TossTransferLink.Made.Failed -> made.problem.message
        is TossTransferLink.Made.Ok -> try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(made.link.url())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            null
        } catch (_: ActivityNotFoundException) {
            TossOpenFailed
        } catch (_: SecurityException) {
            TossOpenFailed
        }
    }
}

/** 토스 파란색 "토스로 송금" 버튼 (iOS TossTransferButton) */
@Composable
internal fun TossTransferButton(onClick: () -> Unit, modifier: Modifier = Modifier, title: String = "토스로 송금", compact: Boolean = false, enabled: Boolean = true) {
    val logo = if (compact) 16.dp else 18.dp
    Row(
        modifier
            .heightIn(min = if (compact) 36.dp else 44.dp)
            .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
            .background(TossBlue)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = TMSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 파란 버튼 위에서 묻히지 않게 흰 동그라미 위에 토스 표시
        Box(Modifier.size(logo * 1.36f).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            val asset = com.joonsby.travelmate.core.model.BankDirectory.logo("토스뱅크")?.asset
            if (asset != null) {
                coil3.compose.AsyncImage("file:///android_asset/$asset", null, modifier = Modifier.size(logo))
            } else {
                Icon(Icons.Rounded.Bolt, null, tint = TossBlue, modifier = Modifier.size(logo * 0.9f))
            }
        }
        Text(
            title,
            style = (if (compact) TMTheme.type.footnote else TMTheme.type.subheadline).copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
