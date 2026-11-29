package com.joonsby.travelmate.feature.trips.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.joonsby.travelmate.core.data.SessionManager
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(private val session: SessionManager) : ViewModel() {
    fun logout(then: () -> Unit) {
        viewModelScope.launch {
            session.logout()
            then()
        }
    }
}

/**
 * 설정 (iOS SettingsView 중 Android 에서 이미 동작하는 것만): 개인정보 보호 > 차단한 사용자, 계정 > 로그아웃.
 * 차단한 사용자는 이 화면 안에서 연다. 로그아웃을 확인하면 SessionManager.logout() 을 부른 뒤 onLogout 을 부른다.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, onLogout: () -> Unit = {}) {
    val viewModel: SettingsViewModel = hiltViewModel()
    var showsBlocked by remember { mutableStateOf(false) }
    var confirmsLogout by remember { mutableStateOf(false) }

    if (showsBlocked) {
        androidx.activity.compose.BackHandler { showsBlocked = false }
        BlockedUsersScreen(onBack = { showsBlocked = false })
        return
    }

    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMTopBar("설정", onBack = onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .wrapContentWidth().widthIn(max = 640.dp).fillMaxWidth()
                .padding(horizontal = TMSpacing.screen, vertical = TMSpacing.md),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.xl),
        ) {
            SettingsSection("개인정보 보호") {
                SettingsRow("차단한 사용자", Icons.Rounded.Block, chevron = true) { showsBlocked = true }
            }
            SettingsSection("계정") {
                SettingsRow("로그아웃", Icons.AutoMirrored.Rounded.Logout, destructive = true) { confirmsLogout = true }
            }
        }
    }

    if (confirmsLogout) {
        TMAlert(
            title = "로그아웃할까요?",
            message = "다시 로그인하면 지금 정보를 그대로 쓸 수 있어요.",
            confirmText = "로그아웃",
            onConfirm = { viewModel.logout(onLogout) },
            onDismiss = { confirmsLogout = false },
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        Text(title, style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary, modifier = Modifier.padding(start = 4.dp))
        Column(Modifier.fillMaxWidth().tmCard(padding = 0.dp)) { content() }
    }
}

@Composable
private fun SettingsRow(title: String, icon: ImageVector, chevron: Boolean = false, destructive: Boolean = false, onClick: () -> Unit) {
    val colors = TMTheme.colors
    val tint = if (destructive) colors.danger else colors.brand
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = TMSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Text(title, style = TMTheme.type.body, color = if (destructive) colors.danger else colors.textPrimary, modifier = Modifier.weight(1f))
        if (chevron) Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary)
    }
}
