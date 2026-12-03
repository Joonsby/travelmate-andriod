package com.joonsby.travelmate.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** 탭 화면 위쪽 헤더: 왼쪽 큰 제목, 오른쪽 원형 아이콘 버튼들 (iOS TMScreenHeader) */
@Composable
fun TMScreenHeader(title: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier
            .fillMaxWidth()
            .background(TMTheme.colors.background)
            .statusBarsPadding()
            .heightIn(min = 44.dp + TMSpacing.sm * 2)
            .padding(horizontal = TMSpacing.screen, vertical = TMSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = TMTheme.type.display,
            color = TMTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs), content = trailing)
    }
}

/** 헤더용 원형 아이콘 버튼 (44dp). dot 이 true 면 오른쪽 위에 주황 점 */
@Composable
fun TMIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, dot: Boolean = false) {
    val colors = TMTheme.colors
    Box(modifier.size(44.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .tmShadow(CircleShape)
                .clip(CircleShape)
                .background(colors.surface)
                .border(0.5.dp, colors.border, CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = contentDescription, onClick = onClick)
                .alpha(if (enabled) 1f else 0.45f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription, tint = colors.brand, modifier = Modifier.size(20.dp))
        }
        if (dot) {
            Box(Modifier.align(Alignment.TopEnd).offset((-4).dp, 6.dp).size(9.dp).clip(CircleShape).background(colors.highlight))
        }
    }
}

/** 밀어 넣은 화면의 위쪽 막대: 뒤로 버튼, 가운데 제목, 오른쪽 글자 버튼들 */
@Composable
fun TMTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    transparent: Boolean = false,
    contentColor: Color = TMTheme.colors.textPrimary,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Box(
        modifier
            .fillMaxWidth()
            .then(if (transparent) Modifier else Modifier.background(TMTheme.colors.background))
            .statusBarsPadding()
            .heightIn(min = 52.dp)
            .padding(horizontal = TMSpacing.xs),
    ) {
        if (onBack != null) {
            Box(
                Modifier.align(Alignment.CenterStart).size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "뒤로", onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "뒤로", tint = if (transparent) contentColor else TMTheme.colors.brand)
            }
        }
        Text(
            title,
            style = TMTheme.type.headline,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 96.dp).semantics { heading() },
        )
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** 막대 위 글자 버튼 (취소·저장·완료·선택) */
@Composable
fun TMTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, bold: Boolean = false, color: Color = TMTheme.colors.brand) {
    Text(
        text,
        style = TMTheme.type.body.copy(fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal),
        color = if (enabled) color else TMTheme.colors.textTertiary,
        modifier = modifier
            .clip(RoundedCornerShape(TMRadius.sm))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = TMSpacing.sm, vertical = TMSpacing.sm),
    )
}

/** 세그먼트 한 칸: 이름, 옆의 작은 숫자(멤버 수 등), 빨간 할 일 배지 */
data class TMSegment(val title: String, val badge: String? = null, val alertCount: Int = 0)

/** iOS TMSegmentedTabs: 옅은 바탕 위 흰 알약이 고른 탭을 표시한다 */
@Composable
fun TMSegmentedControl(options: List<TMSegment>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = TMTheme.colors
    Row(
        modifier.fillMaxWidth().clip(CircleShape).background(colors.surfaceMuted).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, item ->
            val isSelected = index == selected
            val background by animateColorAsState(if (isSelected) colors.surface else Color.Transparent, label = "segment")
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .then(if (isSelected) Modifier.tmShadow(CircleShape) else Modifier)
                    .clip(CircleShape)
                    .background(background)
                    .clickable(role = Role.Tab) { onSelect(index) }
                    .semantics(mergeDescendants = true) { this.selected = isSelected },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    item.title,
                    style = TMTheme.type.subheadline.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold),
                    color = if (isSelected) colors.textPrimary else colors.textSecondary,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                item.badge?.let {
                    Text(
                        it, style = TMTheme.type.caption.copy(fontWeight = FontWeight.Bold),
                        color = if (isSelected) colors.brand else colors.textTertiary, modifier = Modifier.padding(start = 4.dp),
                    )
                }
                if (item.alertCount > 0) TMCountBadge(item.alertCount, Modifier.padding(start = 4.dp))

            }
        }
    }
}

/** 바텀시트 높이 */
enum class TMSheetHeight { Full, Medium, Wrap }

/**
 * 바텀시트. Full 은 화면을 거의 채우고, Medium 은 iOS .tmSheet 처럼 70% 높이, Wrap 은 내용만큼.
 * dismissible 이 false 면 끌어내리거나 바깥을 눌러도 닫히지 않는다 (저장 중 등).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TMSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    height: TMSheetHeight = TMSheetHeight.Medium,
    dismissible: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val canDismiss by rememberUpdatedState(dismissible)
    // 시트는 따로 그려지는 창이라, 바깥 화면이 바뀐 값(버튼 동작 등)을 놓치지 않게 늘 최신 내용을 그린다
    val latestContent by rememberUpdatedState(content)
    val state = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || canDismiss },
    )
    ModalBottomSheet(
        onDismissRequest = { if (canDismiss) onDismiss() },
        sheetState = state,
        containerColor = TMTheme.colors.background,
        dragHandle = {
            Box(Modifier.padding(top = TMSpacing.xs).size(36.dp, 5.dp).clip(CircleShape).background(TMTheme.colors.border))
        },
    ) {
        Column(
            modifier
                .fillMaxWidth()
                .then(when (height) { TMSheetHeight.Full -> Modifier.fillMaxHeight(0.94f); TMSheetHeight.Medium -> Modifier.fillMaxHeight(0.7f); TMSheetHeight.Wrap -> Modifier })
                .nestedScroll(SheetUpwardOverscrollBlocker)
                .imePadding(),
        ) { latestContent() }
    }
}

/** 내용 스크롤이 끝에 닿고 남은 위쪽 스크롤·튕김이 시트를 위로 밀어 출렁이지 않게 막는다. 아래로 끌어 닫기는 그대로 둔다. */
private object SheetUpwardOverscrollBlocker : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (available.y < 0f) Offset(0f, available.y) else Offset.Zero

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        if (available.y < 0f) Velocity(0f, available.y) else Velocity.Zero
}

/** 시트 위쪽: 왼쪽 취소, 가운데 제목, 오른쪽 확인 버튼 */
@Composable
fun TMSheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    leading: Pair<String, () -> Unit>? = null,
    trailing: Pair<String, () -> Unit>? = null,
    trailingEnabled: Boolean = true,
    /** 오른쪽 위 닫기 X 버튼 (iOS xmark) */
    onClose: (() -> Unit)? = null,
) {
    Box(modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = TMSpacing.xs)) {
        leading?.let { (text, action) -> TMTextButton(text, action, Modifier.align(Alignment.CenterStart)) }
        Text(
            title,
            style = TMTheme.type.headline,
            color = TMTheme.colors.textPrimary,
            modifier = Modifier.align(Alignment.Center).semantics { heading() },
        )
        trailing?.let { (text, action) -> TMTextButton(text, action, Modifier.align(Alignment.CenterEnd), enabled = trailingEnabled, bold = true) }
        onClose?.let { close ->
            Box(
                Modifier.align(Alignment.CenterEnd).padding(end = TMSpacing.xs).size(32.dp).clip(CircleShape).background(TMTheme.colors.surfaceMuted)
                    .clickable(role = Role.Button, onClickLabel = "닫기", onClick = close),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "닫기", tint = TMTheme.colors.textSecondary, modifier = Modifier.size(16.dp)) }
        }
    }
}

/** 메뉴 항목. 길게 누르기 메뉴와 고르기 창이 함께 쓴다. */
data class TMMenuItem(
    val title: String,
    val icon: ImageVector? = null,
    val destructive: Boolean = false,
    val dividerBefore: Boolean = false,
    /** 고르기 창(TMActionSheet)에서만 보이는 설명 */
    val subtitle: String? = null,
    /** 눌러도 메뉴를 닫지 않는다 (하위 메뉴 열기·돌아가기) */
    val keepsOpen: Boolean = false,
    val onClick: () -> Unit,
)

/** 길게 누르기·⋯ 버튼 메뉴 (iOS Menu·contextMenu) */
@Composable
fun TMDropdownMenu(expanded: Boolean, onDismiss: () -> Unit, items: List<TMMenuItem>) {
    val colors = TMTheme.colors
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(TMRadius.md),
        modifier = Modifier.widthIn(min = 200.dp),
    ) {
        items.forEachIndexed { index, item ->
            if (item.dividerBefore && index > 0) HorizontalDivider(color = colors.border)
            val tint = if (item.destructive) colors.danger else colors.textPrimary
            DropdownMenuItem(
                text = { Text(item.title, style = TMTheme.type.body, color = tint) },
                onClick = { if (!item.keepsOpen) onDismiss(); item.onClick() },
                trailingIcon = item.icon?.let { { Icon(it, null, tint = tint) } },
                colors = MenuDefaults.itemColors(),
            )
        }
    }
}

/** 당겨서 새로고침. 새로고침하는 동안 위쪽에 브랜드색 표시가 돈다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TMRefreshBox(onRefresh: suspend () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            // 손을 뗀 그 프레임에 바로 켠다. launch 안에서 켜면 한 프레임 늦어 표시가 숨었다 다시 뜬다.
            if (!refreshing) {
                refreshing = true
                scope.launch {
                    val started = System.currentTimeMillis()
                    try {
                        onRefresh()
                    } finally {
                        // 너무 빨리 끝나면 깜빡이므로 잠깐은 보여 준다.
                        val left = 500 - (System.currentTimeMillis() - started)
                        if (left > 0) kotlinx.coroutines.delay(left)
                        refreshing = false
                    }
                }
            }
        },
        modifier = modifier,
        state = state,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state,
                isRefreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = TMTheme.colors.surface,
                color = TMTheme.colors.brand,
            )
        },
    ) { content() }
}

/** 화면 가운데 진행 표시 (불러오는 중) */
@Composable
fun TMLoading(text: String? = null, modifier: Modifier = Modifier, height: Dp = 160.dp) {
    Column(modifier.fillMaxWidth().heightIn(min = height), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        androidx.compose.material3.CircularProgressIndicator(color = TMTheme.colors.brand, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
        if (text != null) {
            Spacer(Modifier.size(TMSpacing.xs))
            Text(text, style = TMTheme.type.subheadline, color = TMTheme.colors.textSecondary)
        }
    }
}
