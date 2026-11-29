package com.joonsby.travelmate.feature.trips.call

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMNotice
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmColor
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.model.TripCall
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import kotlin.math.roundToInt

/** 로그인한 화면이 내려 주는 그룹콜 (없으면 통화 기능을 쓰지 않는 화면) */
val LocalGroupCalls = staticCompositionLocalOf<GroupCallManager?> { null }

/**
 * 로그인한 화면 최상위에 한 번 단다 (iOS groupCallHost): 통화 화면, 통화 화면을 내린 동안 떠 있는 표시,
 * 통화에 들어가지 못했을 때의 알림. 마이크 권한도 여기서 묻는다.
 */
@Composable
fun GroupCallHost(content: @Composable () -> Unit) {
    val calls = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel<GroupCallViewModel>().calls
    val context = LocalContext.current
    val pending = remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pending.value?.complete(granted)
        pending.value = null
    }
    DisposableEffect(calls) {
        calls.requestMicPermission = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                true
            } else {
                pending.value?.complete(false)
                val deferred = CompletableDeferred<Boolean>()
                pending.value = deferred
                launcher.launch(Manifest.permission.RECORD_AUDIO)
                deferred.await()
            }
        }
        onDispose {
            calls.requestMicPermission = null
            pending.value?.complete(false)
            pending.value = null
        }
    }

    CompositionLocalProvider(LocalGroupCalls provides calls) {
        Box(Modifier.fillMaxSize()) {
            content()
            // 통화 화면을 내린 동안 화면 가장자리에 작은 통화 표시를 띄운다.
            AnimatedVisibility(
                calls.tripId != null && !calls.isPresented,
                enter = scaleIn(initialScale = 0.6f) + fadeIn(),
                exit = scaleOut(targetScale = 0.6f) + fadeOut(),
            ) {
                CallBubble(calls)
            }
            AnimatedVisibility(
                calls.isPresented && calls.tripId != null,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
            ) {
                GroupCallScreen(calls)
            }
        }
    }
    calls.errorMessage?.let { message ->
        TMNotice("그룹콜", message) { calls.errorMessage = null }
    }
}

/** 지난 시간 "0:05" · "12:34" · "1:02:03" (iOS Text(style: .timer)) */
@Composable
private fun rememberElapsed(since: Instant?): String {
    val text by produceState(format(since), since) {
        while (true) {
            value = format(since)
            delay(1_000L - System.currentTimeMillis() % 1_000L)
        }
    }
    return text
}

private fun format(since: Instant?): String {
    if (since == null) return ""
    val seconds = Duration.between(since, Instant.now()).seconds.coerceAtLeast(0)
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private val BubbleWidth = 64.dp
private val BubbleHeight = 72.dp

/**
 * 통화 화면을 내린 동안 화면 가장자리에 떠 있는 작은 통화 표시 (카카오톡처럼).
 * 누르면 통화 화면으로 돌아가고, 끌어서 왼쪽·오른쪽 가장자리로 옮길 수 있다.
 */
@Composable
private fun CallBubble(calls: GroupCallManager) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var atStart by rememberSaveable { mutableStateOf(false) }
    var heightRatio by rememberSaveable { mutableStateOf(0.3f) }
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        val width = with(density) { maxWidth.toPx() }
        val height = with(density) { maxHeight.toPx() }
        val w = with(density) { BubbleWidth.toPx() }
        val h = with(density) { BubbleHeight.toPx() }
        val margin = with(density) { TMSpacing.sm.toPx() }
        fun anchor(): Offset = Offset(
            if (atStart) margin else width - margin - w,
            (height * heightRatio - h / 2).coerceIn(0f, (height - h).coerceAtLeast(0f)),
        )
        val position = remember(width, height) { Animatable(anchor(), Offset.VectorConverter) }
        val elapsed = rememberElapsed(calls.connectedAt)
        Column(
            Modifier
                .offset { IntOffset(position.value.x.roundToInt(), position.value.y.roundToInt()) }
                .size(BubbleWidth, BubbleHeight)
                .tmShadow(RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(TMTheme.colors.success)
                .pointerInput(width, height) {
                    detectDragGestures(
                        onDrag = { change, amount ->
                            change.consume()
                            scope.launch { position.snapTo(position.value + amount) }
                        },
                        onDragEnd = {
                            val center = position.value + Offset(w / 2, h / 2)
                            atStart = center.x < width / 2
                            heightRatio = if (height > 0) (center.y / height).coerceIn(0.05f, 0.95f) else 0.3f
                            scope.launch { position.animateTo(anchor()) }
                        },
                    )
                }
                .clickable(role = Role.Button) { calls.isPresented = true }
                .semantics(mergeDescendants = true) { contentDescription = "${calls.title} 그룹콜 중. 눌러서 통화 화면으로 돌아가기" },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            Icon(Icons.Rounded.Call, null, tint = Color.White, modifier = Modifier.size(24.dp))
            if (calls.connectedAt != null) {
                Text(elapsed, style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
            }
        }
    }
}

/** 멤버들이 그룹콜 중일 때 채팅방 위에 보이는 띠. '참여'를 누르면 통화에 들어간다. */
@Composable
fun CallBanner(call: TripCall, onJoin: () -> Unit, title: String = "그룹콜 중") {
    val colors = TMTheme.colors
    val type = TMTheme.type
    val startedAt = remember(call.startedAt) { call.startedAt?.let { runCatching { Instant.parse(it) }.getOrNull() } }
    val elapsed = rememberElapsed(startedAt)
    val names = call.participants.map { it.nickname }.let { names ->
        if (names.size > 2) "${names.take(2).joinToString(", ")} 외 ${names.size - 2}명" else names.joinToString(", ")
    }
    val shape = RoundedCornerShape(TMRadius.md)
    Row(
        Modifier
            .padding(start = TMSpacing.md, end = TMSpacing.md, top = TMSpacing.xs)
            .fillMaxWidth()
            .tmShadow(shape)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border.copy(alpha = 0.7f), shape)
            .padding(TMSpacing.sm)
            .semantics(mergeDescendants = true) { contentDescription = "$title: $names" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Icon(Icons.Rounded.Call, null, tint = colors.success, modifier = Modifier.width(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val style = type.subheadline.copy(fontWeight = FontWeight.SemiBold)
                Text(title, style = style, color = colors.textPrimary)
                if (startedAt != null) Text(elapsed, style = style, color = colors.textSecondary)
            }
            Text(names, style = type.caption, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            "참여",
            style = type.subheadline.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.success)
                .clickable(role = Role.Button, onClick = onJoin)
                .padding(horizontal = TMSpacing.md, vertical = 7.dp),
        )
    }
}

/**
 * 그룹콜 화면: 참여자(말하는 사람은 초록 테두리), 통화 시간, 마이크·스피커·나가기.
 * 왼쪽 위 버튼(또는 뒤로)으로 내리면 통화는 이어지고 작은 통화 표시로 돌아온다.
 */
@Composable
private fun GroupCallScreen(calls: GroupCallManager) {
    BackHandler { calls.isPresented = false }
    LightSystemBarIcons()
    val people = calls.people
    val elapsed = rememberElapsed(calls.connectedAt)
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(tmColor(0x14467A), tmColor(0x0A1A30))))
            // 뒤에 깔린 화면을 누르지 못하게 막는다
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .systemBarsPadding(),
    ) {
        // 위쪽: 내리기 · 방 이름 · 통화 시간과 인원
        Box(Modifier.fillMaxWidth().padding(top = TMSpacing.xs)) {
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(calls.title, style = TMTheme.type.headline, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (calls.phase == GroupCallManager.Phase.Connected && calls.connectedAt != null) "$elapsed · ${people.size}명" else "연결하는 중…",
                    style = TMTheme.type.subheadline,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = TMSpacing.xs)
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "통화 화면 내리기") { calls.isPresented = false },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.KeyboardArrowDown, "통화 화면 내리기", tint = Color.White, modifier = Modifier.size(30.dp)) }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(96.dp),
                contentPadding = PaddingValues(horizontal = TMSpacing.screen, vertical = TMSpacing.xl),
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(TMSpacing.xl),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(people, key = { it.id }) { CallPersonTile(it) }
            }
            if (calls.phase == GroupCallManager.Phase.Connecting) {
                CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp), color = Color.White, strokeWidth = 2.5.dp)
            }
        }

        calls.micNotice?.let { notice ->
            Row(
                Modifier
                    .padding(horizontal = TMSpacing.screen)
                    .clip(RoundedCornerShape(TMRadius.sm))
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = TMSpacing.md, vertical = TMSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.MicOff, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                Text(notice, style = TMTheme.type.caption, color = Color.White.copy(alpha = 0.85f))
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = TMSpacing.lg, bottom = TMSpacing.xl),
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxl, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.Top,
        ) {
            CallControlButton(
                title = if (calls.isMicOn) "마이크" else "마이크 꺼짐",
                icon = if (calls.isMicOn) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                isOn = !calls.isMicOn,
                enabled = calls.phase == GroupCallManager.Phase.Connected,
            ) { calls.toggleMicrophone() }
            CallControlButton(
                title = "스피커",
                icon = if (calls.isSpeakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeMute,
                isOn = calls.isSpeakerOn,
            ) { calls.toggleSpeaker() }
            CallControlButton(title = "나가기", icon = Icons.Rounded.CallEnd, tint = TMTheme.colors.danger) { calls.leave() }
        }
    }
}

/** 통화 화면(어두운 배경) 동안 상태 표시줄 아이콘을 희게 하고, 닫으면 되돌린다. */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val status = controller?.isAppearanceLightStatusBars
        val navigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (status != null) controller.isAppearanceLightStatusBars = status
            if (navigation != null) controller.isAppearanceLightNavigationBars = navigation
        }
    }
}

/** 통화 중인 한 사람: 프로필 사진(말하는 중이면 초록 테두리, 마이크를 끄면 표시)과 이름 */
@Composable
private fun CallPersonTile(person: CallPerson) {
    val ring by animateFloatAsState(if (person.isSpeaking) 1f else 0f, label = "speaking")
    val success = TMTheme.colors.success
    val label = buildString {
        append(person.name)
        if (person.isMuted) append(", 마이크 꺼짐")
        if (person.isSpeaking) append(", 말하는 중")
    }
    Column(
        Modifier.semantics(mergeDescendants = true) { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        Box(Modifier.size(84.dp)) {
            Box(Modifier.matchParentSize().alpha(ring).border(3.dp, success, CircleShape))
            TMAvatar(if (person.isMe) "나" else person.name, Modifier.align(Alignment.Center), size = 76.dp, imageUrl = person.imageUrl)
            if (person.isMuted) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(TMTheme.colors.danger)
                        .border(2.dp, tmColor(0x0D2340), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.MicOff, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
            }
        }
        Text(person.name, style = TMTheme.type.subheadline, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 통화 화면 아래쪽 동그란 버튼 (켜진 상태면 흰 바탕) */
@Composable
private fun CallControlButton(
    title: String,
    icon: ImageVector,
    isOn: Boolean = false,
    tint: Color? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(TMRadius.md))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = title, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(tint ?: if (isOn) Color.White else Color.White.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon, title,
                tint = if (tint != null) Color.White else if (isOn) tmColor(0x0D2340) else Color.White,
                modifier = Modifier.size(28.dp),
            )
        }
        Text(title, style = TMTheme.type.caption, color = Color.White.copy(alpha = 0.85f))
    }
}
