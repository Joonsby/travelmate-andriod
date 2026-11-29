package com.joonsby.travelmate.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 밀어서 나오는 원형 버튼 하나 */
data class SwipeAction(val title: String, val icon: ImageVector, val tint: Color, val onClick: () -> Unit)

/**
 * 카카오톡식 밀기: 줄을 왼쪽으로 밀면 줄째 밀려나고 오른쪽에 원형 버튼이 나온다. 한 번에 한 줄만 열린다([openRowId]).
 * iOS SwipeActionsRow 와 같은 수치(버튼 52, 간격 12, 절반 넘게 밀면 열림)를 쓴다.
 */
@Composable
fun SwipeActionsRow(
    id: String,
    openRowId: String?,
    onOpenRowChange: (String?) -> Unit,
    actions: List<SwipeAction>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    buttonSize: Dp = 52.dp,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val spacing = TMSpacing.sm
    val revealPx = with(density) { (buttonSize * actions.size + spacing * (actions.size + 1)).toPx() }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val isOpen = openRowId == id

    LaunchedEffect(isOpen, revealPx) {
        offset.animateTo(if (isOpen) -revealPx else 0f, tween(250))
    }
    LaunchedEffect(enabled) {
        if (!enabled && isOpen) onOpenRowChange(null)
    }
    val progress = if (revealPx == 0f) 0f else (-offset.value / revealPx).coerceIn(0f, 1f)

    Box(
        modifier.semantics {
            customActions = actions.map { action -> CustomAccessibilityAction(action.title) { action.onClick(); true } }
        },
    ) {
        Row(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = spacing)
                .scale(0.6f + 0.4f * progress)
                .alpha(progress),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEach { action ->
                Box(
                    Modifier
                        .size(buttonSize)
                        .clip(CircleShape)
                        .background(action.tint)
                        .clickable(role = Role.Button) {
                            onOpenRowChange(null)
                            action.onClick()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(action.icon, action.title, tint = Color.White, modifier = Modifier.size(buttonSize * 0.42f))
                }
            }
        }
        Box(
            Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = enabled && actions.isNotEmpty(),
                    state = rememberDraggableState { delta ->
                        scope.launch { offset.snapTo((offset.value + delta).coerceIn(-revealPx * 1.15f, 0f)) }
                    },
                    onDragStopped = { velocity ->
                        val final = offset.value + velocity * 0.1f
                        val open = final < -revealPx / 2
                        if (open) onOpenRowChange(id) else if (isOpen) onOpenRowChange(null)
                        offset.animateTo(if (open) -revealPx else 0f, tween(250))
                    },
                ),
        ) {
            content()
        }
    }
}

/** 누르는 동작 (물결 없이). 밀다가 손을 떼면 눌리지 않는다. */
fun Modifier.tmTap(enabled: Boolean = true, onClick: () -> Unit): Modifier =
    this.clickable(interactionSource = null, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
