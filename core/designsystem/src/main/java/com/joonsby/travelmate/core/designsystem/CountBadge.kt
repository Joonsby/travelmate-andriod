package com.joonsby.travelmate.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 빨간 숫자 배지 (안 읽은 수·할 일 수). 한 자리면 동그라미, 길면 알약. 숫자는 위아래·좌우 가운데 */
@Composable
fun TMCountBadge(
    count: Int,
    modifier: Modifier = Modifier,
    color: Color = TMTheme.colors.danger,
    size: Dp = 18.dp,
    fontSize: TextUnit = 11.sp,
) {
    Box(
        modifier.defaultMinSize(minWidth = size, minHeight = size).clip(CircleShape).background(color).padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (count > 99) "99+" else "$count",
            color = Color.White,
            textAlign = TextAlign.Center,
            style = TMTheme.type.caption.copy(
                fontSize = fontSize, lineHeight = fontSize, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum",
                // 글꼴 위아래 여백을 빼야 숫자가 동그라미 정가운데에 온다
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
            ),
        )
    }
}
