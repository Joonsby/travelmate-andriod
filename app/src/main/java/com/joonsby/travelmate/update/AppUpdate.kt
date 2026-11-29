package com.joonsby.travelmate.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.joonsby.travelmate.BuildConfig
import com.joonsby.travelmate.core.data.APP_SCOPE
import com.joonsby.travelmate.core.designsystem.TMAppMark
import com.joonsby.travelmate.core.designsystem.TMDialogButton
import com.joonsby.travelmate.core.designsystem.TMDialogButtonStyle
import com.joonsby.travelmate.core.designsystem.TMDialogCard
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.network.AppConfig
import com.joonsby.travelmate.core.network.AppConfigApi
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/** 업데이트 안내 판단 (iOS AppUpdateRule) */
object AppUpdateRule {
    /** "1.0.10" 처럼 점으로 나눈 숫자를 차례로 비교한다. 모자란 자리는 0으로 본다. */
    fun isVersion(version: String, lowerThan: String): Boolean {
        val a = version.split('.').map { it.toIntOrNull() ?: 0 }
        val b = lowerThan.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x < y
        }
        return false
    }

    sealed interface Decision {
        data object None : Decision
        /** 최신 버전보다 낮다: '새 버전이 나왔어요' (한 버전에 한 번) */
        data class Optional(val latest: String) : Decision
        /** 최소 버전보다 낮다: 화면 전체를 막는다 */
        data class Required(val latest: String) : Decision
    }

    /** skippedVersion: '새 버전이 나왔어요'를 이미 보여 준 최신 버전 */
    fun decide(current: String, config: AppConfig.Platform, skippedVersion: String?): Decision = when {
        isVersion(current, config.minimumVersion) -> Decision.Required(config.latestVersion)
        isVersion(current, config.latestVersion) && skippedVersion != config.latestVersion -> Decision.Optional(config.latestVersion)
        else -> Decision.None
    }
}

/**
 * 앱이 켜질 때·앱으로 돌아올 때 서버에 최신·최소 버전을 묻고, 필요하면 업데이트 안내를 띄운다.
 * 서버에 연결되지 않거나 android 설정이 없으면 아무것도 띄우지 않는다. (서버 문제로 사용자가 갇히지 않게)
 */
@Singleton
class AppUpdateCenter @Inject constructor(
    @ApplicationContext context: Context,
    private val api: AppConfigApi,
    @Named(APP_SCOPE) private val scope: CoroutineScope,
) {
    data class Offer(val latest: String, val message: String?, val storeUrl: String)

    private val prefs = context.getSharedPreferences("app_update", Context.MODE_PRIVATE)
    private val _optional = MutableStateFlow<Offer?>(null)
    val optionalOffer: StateFlow<Offer?> = _optional.asStateFlow()
    private val _required = MutableStateFlow<Offer?>(null)
    val requiredOffer: StateFlow<Offer?> = _required.asStateFlow()
    private val checking = AtomicBoolean(false)

    fun check() {
        if (!checking.compareAndSet(false, true)) return
        scope.launch {
            try {
                val config = runCatching { api.appConfig() }.getOrNull()?.android ?: return@launch
                val offer = Offer(config.latestVersion, config.message, config.storeUrl ?: FALLBACK_STORE_URL)
                when (AppUpdateRule.decide(CURRENT_VERSION, config, prefs.getString(SKIPPED_KEY, null))) {
                    is AppUpdateRule.Decision.Required -> _required.value = offer
                    is AppUpdateRule.Decision.Optional -> {
                        _required.value = null
                        // 한 버전에 한 번만 묻는다. ('나중에'를 눌러도, 업데이트를 눌러도)
                        prefs.edit().putString(SKIPPED_KEY, config.latestVersion).apply()
                        _optional.value = offer
                    }
                    AppUpdateRule.Decision.None -> _required.value = null
                }
            } finally {
                checking.set(false)
            }
        }
    }

    fun dismissOptional() {
        _optional.value = null
    }

    companion object {
        const val CURRENT_VERSION = BuildConfig.VERSION_NAME
        const val FALLBACK_STORE_URL = "https://play.google.com/store/apps/details?id=com.joonsby.travelmate"
        private const val SKIPPED_KEY = "skippedVersion"
    }
}

private fun Context.openStore(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** 앱 맨 바깥에 둔다: 켜질 때·돌아올 때 업데이트를 확인하고 안내를 띄운다. */
@Composable
fun AppUpdatePrompt(center: AppUpdateCenter) {
    val context = LocalContext.current
    LifecycleStartEffect(Unit) {
        center.check()
        onStopOrDispose {}
    }
    val optional by center.optionalOffer.collectAsStateWithLifecycle()
    val required by center.requiredOffer.collectAsStateWithLifecycle()
    required?.let { offer ->
        RequiredUpdateScreen(offer) { context.openStore(offer.storeUrl) }
        return
    }
    optional?.let { offer ->
        OptionalUpdateDialog(offer, onLater = center::dismissOptional) {
            center.dismissOptional()
            context.openStore(offer.storeUrl)
        }
    }
}

/** 선택 업데이트: 흰 카드 창 */
@Composable
private fun OptionalUpdateDialog(offer: AppUpdateCenter.Offer, onLater: () -> Unit, onUpdate: () -> Unit) {
    val colors = TMTheme.colors
    TMDialogCard(onDismiss = onLater) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            TMAppMark(48.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("새 버전이 나왔어요", style = TMTheme.type.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                Text("${AppUpdateCenter.CURRENT_VERSION} → ${offer.latest}", style = TMTheme.type.footnote, color = colors.textSecondary)
            }
        }
        Text(
            offer.message ?: "새 기능과 개선 사항을 만나 보세요.",
            style = TMTheme.type.callout, color = colors.textSecondary,
            modifier = Modifier.padding(top = TMSpacing.sm),
        )
        Row(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            TMDialogButton("나중에", TMDialogButtonStyle.Cancel, onLater, Modifier.weight(1f))
            TMDialogButton("업데이트", TMDialogButtonStyle.Primary, onUpdate, Modifier.weight(1f))
        }
    }
}

/** 필수 업데이트: 화면 전체를 덮는다. 스토어로 가는 버튼만 있다. */
@Composable
private fun RequiredUpdateScreen(offer: AppUpdateCenter.Offer, onUpdate: () -> Unit) {
    val colors = TMTheme.colors
    // 뒤로 가기로 닫히지 않게 막는다.
    BackHandler {}
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            // 아래 화면을 누르지 못하게 터치를 받는다.
            .clickable(indication = null, interactionSource = null) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = TMSpacing.screen)
            .padding(bottom = TMSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
    ) {
        Spacer(Modifier.weight(1f))
        TMAppMark(96.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            Text("업데이트가 필요해요", style = TMTheme.type.display, color = colors.textPrimary)
            Text(
                "새 버전에서 여행짜자를 계속 쓸 수 있어요.\nPlay 스토어에서 업데이트해 주세요.",
                style = TMTheme.type.body, color = colors.textSecondary, textAlign = TextAlign.Center,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
            VersionPill("지금", AppUpdateCenter.CURRENT_VERSION, colors.textSecondary)
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
            VersionPill("최신", offer.latest, colors.brand)
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.brand)
                    .clickable(onClick = onUpdate),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Text("Play 스토어에서 업데이트", style = TMTheme.type.headline, color = Color.White, modifier = Modifier.padding(start = 6.dp))
            }
            Text("업데이트한 뒤 앱을 다시 열면 이어서 쓸 수 있어요.", style = TMTheme.type.caption, color = colors.textTertiary)
        }
    }
}

@Composable
private fun VersionPill(title: String, version: String, tint: Color) {
    val colors = TMTheme.colors
    Row(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(50))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(50))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = TMTheme.type.footnote, color = colors.textTertiary)
        Text(version, style = TMTheme.type.footnote.copy(fontWeight = FontWeight.Bold), color = tint)
    }
}
