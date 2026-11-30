package com.joonsby.travelmate.feature.trips.profile

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.joonsby.travelmate.core.data.AppSettings
import com.joonsby.travelmate.core.data.Appearance
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.network.ApiConfig
import com.joonsby.travelmate.feature.trips.settings.DeleteAccountScreen
import com.joonsby.travelmate.feature.trips.settings.LicenseTextScreen
import com.joonsby.travelmate.feature.trips.settings.NotificationSettingsScreen
import com.joonsby.travelmate.feature.trips.settings.OpenSourceLibrary
import com.joonsby.travelmate.feature.trips.settings.OpenSourceLicenses
import com.joonsby.travelmate.feature.trips.settings.OpenSourceLicensesScreen
import com.joonsby.travelmate.feature.trips.settings.SettingsPickerRow
import com.joonsby.travelmate.feature.trips.settings.SettingsRow
import com.joonsby.travelmate.feature.trips.settings.SettingsScaffold
import com.joonsby.travelmate.feature.trips.settings.SettingsSection
import com.joonsby.travelmate.feature.trips.settings.SettingsToggleRow
import com.joonsby.travelmate.feature.trips.settings.StorageUsage
import com.joonsby.travelmate.feature.trips.settings.SupportInfo
import com.joonsby.travelmate.feature.trips.settings.openUri
import com.joonsby.travelmate.feature.trips.settings.openUrl
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val session: SessionManager,
    private val settings: AppSettings,
    config: ApiConfig,
) : ViewModel() {
    val privacyUrl = config.privacyUrl
    val termsUrl = config.termsUrl

    private fun <T> kotlinx.coroutines.flow.Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.Eagerly, initial)

    val appearance = settings.appearance.state(Appearance.System)
    val aiConsent = settings.aiConsent.state(false)
    val chatTextSize = settings.chatTextSize.state("medium")
    val chatBackground = settings.chatBackground.state("standard")
    val photoQuality = settings.photoQuality.state("standard")
    val videoAutoplay = settings.videoAutoplay.state(true)

    var cacheBytes by mutableStateOf<Long?>(null)
        private set

    fun setAppearance(value: Appearance) = viewModelScope.launch { settings.setAppearance(value) }
    fun setAIConsent(value: Boolean) = viewModelScope.launch { settings.setAIConsent(value) }
    fun setChatTextSize(value: String) = viewModelScope.launch { settings.setChatTextSize(value) }
    fun setChatBackground(value: String) = viewModelScope.launch { settings.setChatBackground(value) }
    fun setPhotoQuality(value: String) = viewModelScope.launch { settings.setPhotoQuality(value) }
    fun setVideoAutoplay(value: Boolean) = viewModelScope.launch { settings.setVideoAutoplay(value) }

    fun refreshCache(context: Context) {
        val app = context.applicationContext
        viewModelScope.launch { cacheBytes = withContext(Dispatchers.IO) { StorageUsage.cacheBytes(app) } }
    }

    fun clearCache(context: Context) {
        val app = context.applicationContext
        viewModelScope.launch {
            cacheBytes = withContext(Dispatchers.IO) {
                StorageUsage.clearCaches(app)
                StorageUsage.cacheBytes(app)
            }
        }
    }

    fun logout(then: () -> Unit) {
        viewModelScope.launch {
            session.logout()
            then()
        }
    }
}

/** 설정 안에서 밀어 넣는 화면 */
private enum class SettingsPage { Main, Notifications, Blocked, Licenses, LicenseText, DeleteAccount }

private val chatTextSizes = listOf("small" to "작게", "medium" to "보통", "large" to "크게")
private val chatBackgrounds = listOf("standard" to "기본", "lavender" to "라벤더", "mint" to "민트", "peach" to "피치", "sky" to "하늘")
private val photoQualities = listOf("standard" to "일반 (빠르게)", "high" to "고화질")

/**
 * 설정 (iOS SettingsView): 알림, 채팅, 저장 공간, 화면 모드, 개인정보 보호, 고객 지원·앱 정보, 로그아웃·회원 탈퇴.
 * 하위 화면(알림·차단·라이선스·회원 탈퇴)은 이 화면 안에서 연다.
 * disconnect 는 회원 탈퇴 때 소셜 계정 연결 끊기(카카오 unlink 등)로, 앱 모듈이 넣어 준다.
 * 로그아웃하면 onLogout, 탈퇴가 끝나면 onDeleted 를 부른다.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit = {},
    disconnect: suspend (List<String>) -> Unit = {},
    onDeleted: () -> Unit = onLogout,
) {
    val viewModel: SettingsViewModel = hiltViewModel()
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf(SettingsPage.Main) }
    var licenseName by rememberSaveable { mutableStateOf<String?>(null) }

    when (page) {
        SettingsPage.Main -> Unit
        SettingsPage.Notifications -> {
            BackHandler { page = SettingsPage.Main }
            NotificationSettingsScreen(onBack = { page = SettingsPage.Main })
            return
        }
        SettingsPage.Blocked -> {
            BackHandler { page = SettingsPage.Main }
            BlockedUsersScreen(onBack = { page = SettingsPage.Main })
            return
        }
        SettingsPage.Licenses -> {
            BackHandler { page = SettingsPage.Main }
            OpenSourceLicensesScreen(
                onBack = { page = SettingsPage.Main },
                onOpenText = { library: OpenSourceLibrary -> licenseName = library.name; page = SettingsPage.LicenseText },
            )
            return
        }
        SettingsPage.LicenseText -> {
            val library = OpenSourceLicenses.libraries.firstOrNull { it.name == licenseName }
            if (library != null) {
                BackHandler { page = SettingsPage.Licenses }
                LicenseTextScreen(library, onBack = { page = SettingsPage.Licenses })
                return
            }
            LaunchedEffect(Unit) { page = SettingsPage.Licenses }
            return
        }
        SettingsPage.DeleteAccount -> {
            BackHandler { page = SettingsPage.Main }
            DeleteAccountScreen(onBack = { page = SettingsPage.Main }, disconnect = disconnect, onDeleted = onDeleted)
            return
        }
    }

    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val aiConsent by viewModel.aiConsent.collectAsStateWithLifecycle()
    val chatTextSize by viewModel.chatTextSize.collectAsStateWithLifecycle()
    val chatBackground by viewModel.chatBackground.collectAsStateWithLifecycle()
    val photoQuality by viewModel.photoQuality.collectAsStateWithLifecycle()
    val videoAutoplay by viewModel.videoAutoplay.collectAsStateWithLifecycle()
    var confirmsLogout by remember { mutableStateOf(false) }
    var confirmsClearCache by remember { mutableStateOf(false) }
    val version = remember { SupportInfo.appVersion(context).let { (short, build) -> "$short ($build)" } }
    LaunchedEffect(Unit) { viewModel.refreshCache(context) }
    val cacheBytes = viewModel.cacheBytes

    SettingsScaffold("설정", onBack) {
        SettingsSection(rows = listOf {
            SettingsRow("알림", Icons.Rounded.NotificationsNone, chevron = true) { page = SettingsPage.Notifications }
        })

        SettingsSection(
            "채팅",
            footer = "기본 배경은 채팅방 서랍에서 배경을 따로 고르지 않은 방에 쓰여요. 고화질 사진은 보내는 데 시간이 더 걸려요. 동영상 자동 재생을 켜면 채팅방에서 동영상이 소리 없이 재생되고, 누르면 바로 소리와 함께 재생돼요. 데이터를 아끼려면 꺼 두세요.",
            rows = listOf(
                { SettingsPickerRow("글자 크기", Icons.Rounded.FormatSize, chatTextSizes, chatTextSize) { viewModel.setChatTextSize(it) } },
                { SettingsPickerRow("기본 배경", Icons.Rounded.Palette, chatBackgrounds, chatBackground) { viewModel.setChatBackground(it) } },
                { SettingsPickerRow("보내는 사진 화질", Icons.Rounded.Photo, photoQualities, photoQuality) { viewModel.setPhotoQuality(it) } },
                { SettingsToggleRow("동영상 자동 재생", Icons.Rounded.SmartDisplay, videoAutoplay) { viewModel.setVideoAutoplay(it) } },
            ),
        )

        SettingsSection(
            "저장 공간",
            footer = "채팅에서 본 사진·파일과 링크 미리보기를 기기에 잠시 저장해 둔 공간이에요. 지워도 대화는 그대로이고, 다시 보면 새로 받아요.",
            rows = listOf(
                { SettingsRow("캐시", Icons.Rounded.Storage, value = cacheBytes?.let(StorageUsage::format) ?: "계산 중…") },
                {
                    val enabled = cacheBytes != 0L
                    Text(
                        "캐시 지우기",
                        style = TMTheme.type.body,
                        color = if (enabled) TMTheme.colors.danger else TMTheme.colors.textTertiary,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            .clickable(enabled = enabled, role = Role.Button) { confirmsClearCache = true }
                            .padding(horizontal = TMSpacing.md, vertical = 15.dp),
                    )
                },
            ),
        )

        SettingsSection("화면", rows = listOf {
            SettingsPickerRow("화면 모드", Icons.Rounded.Contrast, Appearance.entries.map { it to it.title }, appearance) { viewModel.setAppearance(it) }
        })

        SettingsSection(
            "개인정보 보호",
            footer = "AI 일정 짜기·주변 추천은 여행지·기간·일정 장소를 OpenAI 또는 Google(Gemini)과 Google 지도에 보내요. 끄면 AI 기능을 쓸 때 다시 동의를 물어요.",
            rows = listOf(
                { SettingsRow("차단한 사용자", Icons.Rounded.Block, chevron = true) { page = SettingsPage.Blocked } },
                { SettingsToggleRow("AI 기능 정보 전송 동의", Icons.Rounded.AutoAwesome, aiConsent) { viewModel.setAIConsent(it) } },
            ),
        )

        SettingsSection(
            "고객 지원·앱 정보",
            rows = buildList {
                if (SupportInfo.CONTACT_EMAIL.isNotEmpty()) {
                    add { SettingsRow("문의하기", Icons.Rounded.MailOutline) { openUri(context, SupportInfo.contactMailUri(context)) } }
                }
                add { SettingsRow("개인정보 처리방침", Icons.Rounded.PrivacyTip) { openUrl(context, viewModel.privacyUrl) } }
                add { SettingsRow("이용약관", Icons.Rounded.Description) { openUrl(context, viewModel.termsUrl) } }
                add { SettingsRow("오픈소스 라이선스", Icons.Rounded.Code, chevron = true) { page = SettingsPage.Licenses } }
                add { SettingsRow("앱 버전", Icons.Rounded.Info, value = version) }
            },
        )

        SettingsSection(
            "계정",
            rows = listOf(
                { SettingsRow("로그아웃", Icons.AutoMirrored.Rounded.Logout, destructive = true) { confirmsLogout = true } },
                { SettingsRow("회원 탈퇴", Icons.Rounded.PersonOff, chevron = true, muted = true) { page = SettingsPage.DeleteAccount } },
            ),
        )
    }

    if (confirmsClearCache) {
        TMAlert(
            title = "캐시를 지울까요?",
            message = "대화와 설정은 그대로예요.",
            confirmText = "지우기",
            destructive = true,
            onConfirm = { viewModel.clearCache(context) },
            onDismiss = { confirmsClearCache = false },
        )
    }
    if (confirmsLogout) {
        TMAlert(
            title = "로그아웃할까요?",
            message = "다시 로그인하면 지금 정보를 그대로 쓸 수 있어요.",
            confirmText = "로그아웃",
            destructive = true,
            onConfirm = { viewModel.logout(onLogout) },
            onDismiss = { confirmsLogout = false },
        )
    }
}
