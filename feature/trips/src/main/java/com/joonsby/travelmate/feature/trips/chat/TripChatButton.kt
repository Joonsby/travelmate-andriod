package com.joonsby.travelmate.feature.trips.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmTap

/** 여행 상세 오른쪽 아래의 채팅 버튼: 이 여행의 멤버 채팅방으로 넘어간다. 안 읽은 메시지가 있으면 빨간 숫자를 붙인다. */
@Composable
fun TripChatButton(unread: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = TMTheme.colors
    Box(modifier.semantics {
        role = Role.Button
        contentDescription = if (unread > 0) "멤버 채팅, 안 읽은 메시지 ${unread}개" else "멤버 채팅"
    }) {
        Box(
            Modifier.size(62.dp).shadow(10.dp, CircleShape, ambientColor = colors.brand, spotColor = colors.brand)
                .clip(CircleShape).background(colors.brandGradient).border(3.dp, Color.White, CircleShape).tmTap(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Forum, null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        if (unread > 0) {
            Text(
                if (unread > 99) "99+" else "$unread", style = TMTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp).clip(CircleShape).background(colors.danger)
                    .border(2.dp, Color.White, CircleShape).padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}
