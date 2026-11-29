package com.joonsby.travelmate.feature.trips.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground

/** 설정 화면 공통 틀: 위 막대 + 가운데 정렬된 스크롤 목록 (iOS List insetGrouped) */
@Composable
internal fun SettingsScaffold(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMTopBar(title, onBack = onBack, actions = actions)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .wrapContentWidth().widthIn(max = 640.dp).fillMaxWidth()
                .padding(horizontal = TMSpacing.screen, vertical = TMSpacing.md),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.xl),
            content = content,
        )
    }
}

/** 한 묶음: 머리글, 카드 안의 줄들(사이 구분선), 아래 설명 */
@Composable
internal fun SettingsSection(title: String? = null, footer: String? = null, rows: List<@Composable () -> Unit>) {
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        if (title != null) {
            Text(title, style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary, modifier = Modifier.padding(start = 4.dp))
        }
        Column(Modifier.fillMaxWidth().tmCard(padding = 0.dp)) {
            rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider(Modifier.padding(start = TMSpacing.md + 22.dp + TMSpacing.sm), color = TMTheme.colors.border.copy(alpha = 0.6f))
                row()
            }
        }
        if (footer != null) {
            Text(footer, style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary, modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
}

/** 아이콘 + 제목 줄. value 는 오른쪽 회색 글자, chevron 은 다음 화면으로 넘어가는 줄 */
@Composable
internal fun SettingsRow(
    title: String,
    icon: ImageVector?,
    value: String? = null,
    valueColor: androidx.compose.ui.graphics.Color? = null,
    chevron: Boolean = false,
    destructive: Boolean = false,
    muted: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val colors = TMTheme.colors
    val tint = when {
        destructive -> colors.danger
        muted -> colors.textSecondary
        else -> colors.brand
    }
    val textColor = when {
        destructive -> colors.danger
        muted -> colors.textSecondary
        else -> colors.textPrimary
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = TMSpacing.md, vertical = TMSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        if (icon != null) Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Text(title, style = TMTheme.type.body, color = textColor, modifier = Modifier.weight(1f))
        if (value != null) Text(value, style = TMTheme.type.body, color = valueColor ?: colors.textSecondary)
        if (chevron) Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary)
    }
}

/** 켜기·끄기 줄 (줄 전체를 눌러도 바뀐다) */
@Composable
internal fun SettingsToggleRow(title: String, icon: ImageVector, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val colors = TMTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .clickable(enabled = enabled, role = Role.Switch) { onChange(!checked) }
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = TMSpacing.md, vertical = TMSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Icon(icon, null, tint = colors.brand, modifier = Modifier.size(22.dp))
        Text(title, style = TMTheme.type.body, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked, null, enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = colors.brand),
        )
    }
}

/** 고르기 줄 (iOS 메뉴 Picker): 오른쪽에 지금 값, 누르면 메뉴 */
@Composable
internal fun <T> SettingsPickerRow(
    title: String,
    icon: ImageVector,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val colors = TMTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .clickable(role = Role.DropdownList) { expanded = true }
            .padding(horizontal = TMSpacing.md, vertical = TMSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Icon(icon, null, tint = colors.brand, modifier = Modifier.size(22.dp))
        Text(title, style = TMTheme.type.body, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Box {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(options.firstOrNull { it.first == selected }?.second.orEmpty(), style = TMTheme.type.body, color = colors.textSecondary)
                Icon(Icons.Rounded.UnfoldMore, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
            }
            TMDropdownMenu(
                expanded = expanded,
                onDismiss = { expanded = false },
                items = options.map { (value, label) ->
                    TMMenuItem(label, icon = if (value == selected) Icons.Rounded.Check else null) { onSelect(value) }
                },
            )
        }
    }
}
