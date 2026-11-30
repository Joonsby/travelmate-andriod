package com.joonsby.travelmate.feature.trips.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme

/**
 * AI 기능 동의 안내 (iOS AIConsentView, App Review 5.1.2 · Play 사용자 데이터 정책).
 * 개인 데이터를 외부 AI 에 보내기 전에 무엇을 어디로 보내는지 알리고 명시적으로 동의를 받는다.
 */
@Composable
fun AIConsentContent(onAgree: () -> Unit, onDecline: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(TMSpacing.screen).widthIn(max = 560.dp),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
    ) {
        Icon(Icons.Rounded.AutoAwesome, null, tint = TMTheme.colors.brand, modifier = Modifier.size(40.dp))
        Text("AI 기능을 쓰려면 동의가 필요해요", style = TMTheme.type.title, color = TMTheme.colors.textPrimary)
        Text("AI 일정 짜기와 주변 추천은 아래 정보를 외부 AI·지도 서비스에 보내 결과를 받아요.", style = TMTheme.type.body, color = TMTheme.colors.textSecondary)
        ConsentSection(
            "보내는 정보", Icons.Rounded.UploadFile,
            listOf("여행 이름, 여행지, 기간", "고른 여행 속도·관심사, 꼭 가고 싶은 곳, 요청 사항", "이미 있는 일정의 날짜·시간·제목·장소와 위치"),
        )
        ConsentSection(
            "받는 곳", Icons.Rounded.Business,
            listOf("OpenAI (ChatGPT) 또는 Google (Gemini) — AI 일정·추천 이유 만들기", "Google 지도 (Places) — 장소 찾기와 사진"),
        )
        ConsentSection("보내지 않는 정보", Icons.Rounded.Lock, listOf("이름·이메일·프로필 사진, 채팅, 계좌, 경비"))
        Text(
            "받는 곳은 각자의 개인정보 처리방침에 따라 정보를 처리해요. 동의하지 않아도 AI 기능 말고 다른 기능은 그대로 쓸 수 있고, 설정 > 개인정보 보호에서 언제든 동의를 철회할 수 있어요.",
            style = TMTheme.type.footnote, color = TMTheme.colors.textTertiary,
        )
        Column(Modifier.padding(top = TMSpacing.xs), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            TMButton("동의하고 계속하기", onAgree)
            TMButton("동의하지 않음", onDecline, kind = TMButtonKind.Subtle)
        }
    }
}

@Composable
private fun ConsentSection(title: String, icon: ImageVector, lines: List<String>) {
    Column(
        Modifier.fillMaxWidth().background(TMTheme.colors.surface, RoundedCornerShape(TMRadius.md)).padding(TMSpacing.md),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            Icon(icon, null, tint = TMTheme.colors.textPrimary, modifier = Modifier.size(18.dp))
            Text(title, style = TMTheme.type.headline, color = TMTheme.colors.textPrimary)
        }
        lines.forEach { Text("• $it", style = TMTheme.type.subheadline, color = TMTheme.colors.textSecondary) }
    }
}
