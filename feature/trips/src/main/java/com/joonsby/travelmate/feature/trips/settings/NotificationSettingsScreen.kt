package com.joonsby.travelmate.feature.trips.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewModelScope
import com.joonsby.travelmate.core.data.SocialRepository
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.NotificationSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificationSettingsViewModel @Inject constructor(private val repository: SocialRepository) : ViewModel() {
    var settings by mutableStateOf<NotificationSettings?>(null)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    /** 저장 요청 순서 (마지막 요청의 응답만 반영한다) */
    private var saveSequence by mutableIntStateOf(0)

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        try {
            settings = repository.notificationSettings()
            errorMessage = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            errorMessage = "알림 설정을 불러오지 못했어요. 잠시 후 다시 시도해 주세요."
        }
    }

    /** 바로 화면에 반영하고 서버에 저장한다. 실패하면 되돌린다. 가장 마지막 저장의 결과만 반영한다. */
    fun save(next: NotificationSettings) {
        val previous = settings
        settings = next
        saveSequence += 1
        val mine = saveSequence
        viewModelScope.launch {
            try {
                val saved = repository.saveNotificationSettings(next)
                if (mine != saveSequence) return@launch
                settings = saved
                errorMessage = null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (mine != saveSequence) return@launch
                settings = previous
                errorMessage = "알림 설정을 저장하지 못했어요. 잠시 후 다시 시도해 주세요."
            }
        }
    }
}

/** 기기 알림 권한 상태 (iOS UNAuthorizationStatus 대응) */
private enum class DevicePermission { NotDetermined, Denied, Authorized }

/**
 * 앱이 POST_NOTIFICATIONS 를 선언했을 때만 기기 알림 줄을 보여 준다.
 * 아직 푸시를 받지 않는 빌드에서는 권한 안내가 의미 없어서 숨긴다.
 */
private fun declaresNotificationPermission(context: Context): Boolean = runCatching {
    @Suppress("DEPRECATION")
    val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
    info.requestedPermissions?.contains("android.permission.POST_NOTIFICATIONS") == true
}.getOrDefault(false)

/** 설정 > 알림: 기기 알림 권한과 종류별 켜기·끄기 (iOS NotificationSettingsView) */
@Composable
fun NotificationSettingsScreen(onBack: () -> Unit) {
    val viewModel: NotificationSettingsViewModel = hiltViewModel()
    val context = LocalContext.current
    val showsPermission = remember { declaresNotificationPermission(context) }
    var asked by remember { mutableStateOf(false) }
    var permission by remember { mutableStateOf(DevicePermission.Authorized) }

    fun refreshPermission() {
        permission = when {
            NotificationManagerCompat.from(context).areNotificationsEnabled() -> DevicePermission.Authorized
            Build.VERSION.SDK_INT >= 33 && !asked &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ->
                DevicePermission.NotDetermined
            else -> DevicePermission.Denied
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        asked = true
        refreshPermission()
    }
    LaunchedEffect(Unit) { refreshPermission() }
    // 기기 설정에서 알림을 켜고 돌아오면 바로 반영한다.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refreshPermission() }

    val settings = viewModel.settings
    val loaded = settings != null

    fun toggle(title: String, icon: ImageVector, get: (NotificationSettings) -> Boolean, set: (NotificationSettings, Boolean) -> NotificationSettings): @Composable () -> Unit = {
        SettingsToggleRow(title, icon, checked = settings?.let(get) ?: true, enabled = loaded) { value ->
            settings?.let { viewModel.save(set(it, value)) }
        }
    }

    SettingsScaffold("알림", onBack) {
        if (showsPermission) {
            SettingsSection(
                footer = if (permission == DevicePermission.Denied) "기기 설정에서 알림이 꺼져 있어 아래 알림을 받을 수 없어요." else null,
                rows = listOf {
                    when (permission) {
                        DevicePermission.NotDetermined -> SettingsRow("알림 허용하기", Icons.Rounded.NotificationsActive) {
                            if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        DevicePermission.Denied -> SettingsRow(
                            "기기 설정에서 켜기", Icons.Rounded.NotificationsOff, value = "꺼짐", valueColor = TMTheme.colors.danger,
                        ) {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(intent) }
                        }
                        DevicePermission.Authorized -> SettingsRow("이 기기 알림", Icons.Rounded.Notifications, value = "켜짐")
                    }
                },
            )
        }

        viewModel.errorMessage?.let { TMBanner(TMBannerStyle.Error, it) }

        SettingsSection(
            "채팅",
            footer = "채팅방마다 알림을 끄려면 채팅방 서랍이나 채팅 목록에서 방을 왼쪽으로 밀어 '알림 끄기'를 누르세요. 보고 있는 채팅방의 새 메시지는 알리지 않아요.",
            rows = listOf(
                toggle("채팅 새 메시지", Icons.Rounded.Forum, { it.chat }) { s, v -> s.copy(chat = v) },
                toggle("통화 시작", Icons.Rounded.Phone, { it.call }) { s, v -> s.copy(call = v) },
            ),
        )
        SettingsSection(
            "여행",
            footer = "여행 시작 전날 오후 8시에 알려 드려요.",
            rows = listOf(
                toggle("여행 초대", Icons.Rounded.Luggage, { it.invite }) { s, v -> s.copy(invite = v) },
                toggle("새 멤버·정산 공유", Icons.Rounded.Groups, { it.tripNews }) { s, v -> s.copy(tripNews = v) },
                toggle("여행 시작 전날 알림", Icons.Rounded.EditCalendar, { it.tripReminder }) { s, v -> s.copy(tripReminder = v) },
            ),
        )
        SettingsSection(
            "정산",
            footer = "경비가 바뀐 지 3일이 지나도 보낼 돈이나 확인할 돈이 남아 있으면 하루 한 번 오전 10시에 알려 드려요. 정산이 끝나면 더 알리지 않아요.",
            rows = listOf(
                toggle("보냈어요·받았어요", Icons.Rounded.Paid, { it.settlement }) { s, v -> s.copy(settlement = v) },
                toggle("남은 정산 다시 알림", Icons.Rounded.Autorenew, { it.settlementReminder }) { s, v -> s.copy(settlementReminder = v) },
            ),
        )
        SettingsSection(
            "친구",
            rows = listOf(toggle("친구 요청·수락", Icons.Rounded.People, { it.friend }) { s, v -> s.copy(friend = v) }),
        )
        SettingsSection(
            footer = "안 읽은 채팅과 알림함 수를 홈 화면 앱 아이콘에 보여 줘요.",
            rows = listOf(toggle("앱 아이콘에 숫자 표시", Icons.Rounded.Apps, { it.badge }) { s, v -> s.copy(badge = v) }),
        )
    }
}
