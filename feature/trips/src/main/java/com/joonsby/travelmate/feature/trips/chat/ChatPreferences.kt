package com.joonsby.travelmate.feature.trips.chat

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.joonsby.travelmate.core.data.AppSettings
import com.joonsby.travelmate.core.designsystem.TMTheme
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/** 채팅 화면에서 쓰는 설정값 (iOS AppPreferences 중 채팅 부분) */
@Immutable
data class ChatPreferences(
    val textSize: String = "medium",
    val background: String = "standard",
    val photoQuality: String = "standard",
    val videoAutoplay: Boolean = true,
)

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface ChatSettingsEntryPoint {
    fun appSettings(): AppSettings
}

internal fun chatAppSettings(context: Context): AppSettings =
    EntryPointAccessors.fromApplication(context.applicationContext, ChatSettingsEntryPoint::class.java).appSettings()

/** 보낼 사진 화질 (iOS PhotoQuality): 긴 변 최대 픽셀과 JPEG 화질 */
internal enum class ChatPhotoQuality(val maxSide: Int, val jpegQuality: Int) {
    Standard(2048, 82),
    High(4096, 92);

    companion object {
        fun from(value: String?) = if (value == "high") High else Standard
        suspend fun current(context: Context): ChatPhotoQuality =
            from(runCatching { chatAppSettings(context).photoQuality.first() }.getOrNull())
    }
}

private val LocalChatPreferences = staticCompositionLocalOf<ChatPreferences?> { null }

/** 설정값을 읽어 아래 화면들(말풍선·크게 보기)에 한 번에 넘긴다. */
@Composable
fun ProvideChatPreferences(content: @Composable () -> Unit) {
    val prefs = observeChatPreferences()
    CompositionLocalProvider(LocalChatPreferences provides prefs, content = content)
}

@Composable
private fun observeChatPreferences(): ChatPreferences {
    val context = LocalContext.current
    val flow = remember(context) {
        val settings = chatAppSettings(context)
        combine(settings.chatTextSize, settings.chatBackground, settings.photoQuality, settings.videoAutoplay) { size, background, quality, autoplay ->
            ChatPreferences(size, background, quality, autoplay)
        }
    }
    val prefs by flow.collectAsState(ChatPreferences())
    return prefs
}

/** 지금 채팅 설정값. ProvideChatPreferences 밖이면 직접 읽는다. */
@Composable
fun chatPreferences(): ChatPreferences = LocalChatPreferences.current ?: observeChatPreferences()

/** 채팅 글자 크기 (iOS ChatTextSize.font: .subheadline / .body / .title3) */
@Composable
fun chatBodyStyle(): TextStyle {
    val type = TMTheme.type
    return when (chatPreferences().textSize) {
        "small" -> type.subheadline
        "large" -> type.titleSmall.copy(fontWeight = FontWeight.Normal)
        else -> type.body
    }
}

/** 채팅방 배경 (iOS ChatBackground). 이 기기의 방마다 따로 고를 수 있고, 없으면 설정의 기본 배경. */
enum class ChatBackground(val storageValue: String, val title: String, private val light: Long, private val dark: Long) {
    Standard("standard", "기본", 0, 0),
    Lavender("lavender", "라벤더", 0xFFECE8FD, 0xFF1C1838),
    Mint("mint", "민트", 0xFFE3F7F1, 0xFF0F2723),
    Peach("peach", "피치", 0xFFFDEDE7, 0xFF2A1915),
    Sky("sky", "하늘", 0xFFE6F1FD, 0xFF111F30);

    val color: Color
        @Composable get() = when (this) {
            Standard -> TMTheme.colors.background
            else -> Color(if (TMTheme.colors.isDark) dark else light)
        }

    companion object {
        fun from(value: String?): ChatBackground? = entries.firstOrNull { it.storageValue == value }

        private fun store(context: Context) = context.applicationContext.getSharedPreferences("chat_backgrounds", Context.MODE_PRIVATE)
        private fun key(tripId: String) = "chat.background.$tripId"

        /** 이 방에 따로 고른 배경 (없으면 null → 설정의 기본 배경) */
        fun saved(context: Context, tripId: String): ChatBackground? = from(store(context).getString(key(tripId), null))

        fun save(context: Context, tripId: String, background: ChatBackground) {
            store(context).edit().putString(key(tripId), background.storageValue).apply()
        }
    }
}
