package com.joonsby.travelmate.feature.trips.chat

import android.Manifest
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import com.joonsby.travelmate.core.designsystem.TMActionSheet
import com.joonsby.travelmate.core.designsystem.TMAlert
import com.joonsby.travelmate.core.designsystem.TMDropdownMenu
import com.joonsby.travelmate.core.designsystem.TMMenuItem
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.core.model.PlacePhoto
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.feature.trips.StatusBarIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

/** 크게 보기의 한 장: 어느 메시지의 몇 번째 사진·동영상인지 */
class ChatMediaViewerItem(val message: ChatMessage, val part: ChatMessage, val partIndex: Int) {
    val isVideo: Boolean get() = part.kind == "video"
    val key: String get() = "${message.id}#$partIndex"
}

/** 메시지들의 사진·동영상을 한 장씩 펼친다 (묶음은 안의 것을 하나씩). 지운 메시지와 파일은 뺀다. */
fun chatMediaViewerItems(messages: List<ChatMessage>): List<ChatMediaViewerItem> =
    messages.filter { !it.isDeleted && it.kind in listOf("photo", "video", "album") }.flatMap { message ->
        message.chatMediaParts().mapIndexedNotNull { index, part ->
            if (part.kind == "photo" || part.kind == "video") ChatMediaViewerItem(message, part, index) else null
        }
    }

/** 말풍선의 onOpenViewer(메시지, 묶음 안 순서)를 ChatMediaViewer 의 startIndex 로 바꾼다. 못 찾으면 0 */
fun chatMediaViewerIndex(messages: List<ChatMessage>, message: ChatMessage, partIndex: Int): Int =
    chatMediaViewerItems(messages).indexOfFirst { it.message.id == message.id && it.partIndex == partIndex }.coerceAtLeast(0)

private val ViewerTime = DateTimeFormatter.ofPattern("yyyy. M. d. a h:mm", Locale.KOREAN)

/**
 * 사진·동영상 크게 보기 (iOS PhotoViewer + VideoViewer).
 * 좌우로 넘기고, 위나 아래로 밀면 닫힌다. 두 손가락·두 번 눌러 확대. 한 번 누르면 위아래 버튼을 숨기고 보인다.
 * messages 는 넘겨 볼 메시지들(보낸 순서), startIndex 는 [chatMediaViewerItems] 기준 순서 ([chatMediaViewerIndex] 로 구한다).
 */
@Composable
fun ChatMediaViewer(
    store: ChatStore,
    @Suppress("UNUSED_PARAMETER") tripId: String,
    messages: List<ChatMessage>,
    startIndex: Int,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        StatusBarIcons(dark = false)
        val items = remember(messages) { chatMediaViewerItems(messages) }
        if (items.isEmpty()) {
            LaunchedEffect(Unit) { onDismiss() }
            return@Dialog
        }
        ViewerContent(store, items, startIndex.coerceIn(0, items.size - 1), onDismiss)
    }
}

private class ViewerDismiss(val onDrag: (Float) -> Unit, val onEnd: (Float) -> Unit)

/** 장소 사진은 채팅의 확대·넘기기 동작과 출처 표기만 사용한다. */
@Composable
internal fun PlacePhotoViewer(photos: List<PlacePhoto>, placeName: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        StatusBarIcons(dark = false)
        val pager = rememberPagerState { photos.size }
        val scope = rememberCoroutineScope()
        val threshold = with(LocalDensity.current) { 100.dp.toPx() }
        var showsControls by remember { mutableStateOf(true) }
        var dragY by remember { mutableFloatStateOf(0f) }
        val latestDismiss by rememberUpdatedState(onDismiss)
        val dismiss = remember(threshold) {
            ViewerDismiss(
                onDrag = { dragY += it },
                onEnd = {
                    if (abs(dragY) > threshold) latestDismiss()
                    else scope.launch { animate(dragY, 0f) { value, _ -> dragY = value } }
                },
            )
        }
        ViewerSystemBars(visible = showsControls && dragY == 0f)
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(state = pager, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { page ->
                ViewerPhotoPage(photos[page].path, { dragY }, dismiss) { showsControls = !showsControls }
            }
            if (showsControls && dragY == 0f) {
                Row(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                        .statusBarsPadding().padding(TMSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                ) {
                    ViewerCircleButton(Icons.Rounded.ChevronLeft, "닫기", onClick = onDismiss)
                    Text(placeName, style = TMTheme.type.headline, color = Color.White, maxLines = 1)
                }
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                        .navigationBarsPadding().padding(TMSpacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("${pager.currentPage + 1} / ${photos.size}", style = TMTheme.type.caption, color = Color.White)
                    val attribution = photos[pager.currentPage].attribution
                    Text(listOfNotNull(attribution?.let { "사진: $it" }, "Google 지도").joinToString(" · "),
                        style = TMTheme.type.caption, color = Color.White)
                }
            }
        }
    }
}

@Stable
private class ViewerZoom {
    var scale by mutableFloatStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)
    var bounds = IntSize.Zero

    fun clamp(value: Offset): Offset {
        val maxX = bounds.width * (scale - 1) / 2
        val maxY = bounds.height * (scale - 1) / 2
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }
}

@Composable
private fun ViewerContent(store: ChatStore, items: List<ChatMediaViewerItem>, startIndex: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = startIndex) { items.size }
    var showsControls by remember { mutableStateOf(true) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var notice by remember { mutableStateOf<String?>(null) }
    var showsGrid by remember { mutableStateOf(false) }
    var choosesSave by remember { mutableStateOf(false) }
    var showsMenu by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }
    var pendingSave by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmsDelete by remember { mutableStateOf(false) }
    val current = items[pager.currentPage.coerceIn(0, items.size - 1)]
    val currentUrl = store.fileUrl(current.part.payload?.url)
    val deniedText = "저장하지 못했어요. 설정에서 사진 접근을 허용해 주세요."

    ViewerSystemBars(visible = showsControls && dragY == 0f)
    BackHandler(enabled = showsGrid) { showsGrid = false }

    LaunchedEffect(notice) {
        if (notice != null && !isWorking) {
            delay(1800)
            notice = null
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = pendingSave
        pendingSave = null
        if (granted) action?.invoke() else notice = deniedText
    }

    fun withSavePermission(action: () -> Unit) {
        if (ChatMediaFiles.needsWritePermission(context)) {
            pendingSave = action
            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else action()
    }

    fun saveCurrent() = withSavePermission {
        val url = currentUrl ?: return@withSavePermission
        val isVideo = current.isVideo
        scope.launch {
            isWorking = true
            val saved = ChatMediaFiles.saveToGallery(context, url, isVideo)
            isWorking = false
            notice = if (saved) "사진 앱에 저장했어요" else deniedText
        }
    }

    fun saveAlbum(message: ChatMessage) = withSavePermission {
        val parts = message.chatMediaParts().filter { it.kind == "photo" || it.kind == "video" }
        scope.launch {
            isWorking = true
            notice = "저장하는 중 0/${parts.size}"
            var saved = 0
            parts.forEachIndexed { index, part ->
                notice = "저장하는 중 ${index + 1}/${parts.size}"
                val url = store.fileUrl(part.payload?.url) ?: return@forEachIndexed
                if (ChatMediaFiles.saveToGallery(context, url, part.kind == "video")) saved += 1
            }
            isWorking = false
            notice = when (saved) {
                0 -> deniedText
                parts.size -> "묶음 ${parts.size}개를 사진 앱에 저장했어요"
                else -> "${saved}개를 저장했어요. ${parts.size - saved}개는 저장하지 못했어요."
            }
        }
    }

    fun shareCurrent() {
        val url = currentUrl ?: return
        val item = current
        scope.launch {
            isWorking = true
            val ext = ChatMediaFiles.extension(item.part.payload?.contentType, item.isVideo)
            val file = ChatMediaFiles.downloadToCache(context, url, item.part.payload?.fileName ?: "media.$ext")
            isWorking = false
            if (file == null) {
                notice = "사진을 불러오지 못했어요"
                return@launch
            }
            val type = file.second ?: item.part.payload?.contentType ?: if (item.isVideo) "video/mp4" else "image/jpeg"
            runCatching { ChatMediaFiles.share(context, file.first, type) }
        }
    }

    fun copyCurrent() {
        val url = currentUrl ?: return
        scope.launch {
            val file = ChatMediaFiles.downloadToCache(context, url, current.part.payload?.fileName ?: "photo.jpg")
            if (file != null && runCatching { ChatMediaFiles.copyImage(context, file.first) }.isSuccess) notice = "사진을 복사했어요"
        }
    }

    val threshold = with(density) { 120.dp.toPx() }
    val flingThreshold = with(density) { 900.dp.toPx() }
    val latestDismiss by androidx.compose.runtime.rememberUpdatedState(onDismiss)
    val dismiss = remember {
        ViewerDismiss(
            onDrag = { dragY += it },
            onEnd = { velocity ->
                if (abs(dragY) > threshold || abs(velocity) > flingThreshold) {
                    latestDismiss()
                } else {
                    scope.launch { animate(dragY, 0f) { value, _ -> dragY = value } }
                }
            },
        )
    }
    val fade = 1f - min(0.7f, abs(dragY) / with(density) { 400.dp.toPx() })

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = fade))) {
        HorizontalPager(state = pager, beyondViewportPageCount = 1, key = { items[it].key }, modifier = Modifier.fillMaxSize()) { page ->
            val item = items[page]
            val url = store.fileUrl(item.part.payload?.url)
            val toggle = { showsControls = !showsControls }
            if (item.isVideo) {
                ViewerVideoPage(
                    url = url,
                    width = item.part.payload?.width,
                    height = item.part.payload?.height,
                    isCurrent = pager.currentPage == page,
                    showsControls = showsControls && dragY == 0f,
                    dismiss = dismiss,
                    onTap = toggle,
                )
            } else {
                ViewerPhotoPage(url = url, dragY = { dragY }, dismiss = dismiss, onTap = toggle)
            }
        }

        AnimatedVisibility(showsControls && dragY == 0f, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(start = TMSpacing.md, end = TMSpacing.md, top = TMSpacing.xxs, bottom = TMSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
            ) {
                ViewerCircleButton(Icons.Rounded.ChevronLeft, "뒤로", onClick = onDismiss)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    val sender = current.message.sender
                    val name = if (sender != null && sender.id == store.currentUserId) "나" else sender?.nickname ?: "알 수 없음"
                    Text(name, style = TMTheme.type.headline, color = Color.White, maxLines = 1)
                    val time = TripDates.parseInstant(current.message.createdAt)?.atZone(ZoneId.systemDefault())?.format(ViewerTime)
                    if (time != null) {
                        Text(time, style = TMTheme.type.caption, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
                    } else if (items.size > 1) {
                        Text("${pager.currentPage + 1} / ${items.size}", style = TMTheme.type.caption, color = Color.White.copy(alpha = 0.8f))
                    }
                }
                if (items.size > 1) ViewerCircleButton(Icons.Rounded.GridView, "사진 모아 보기") { showsGrid = true }
            }
        }

        AnimatedVisibility(showsControls && dragY == 0f, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))))
                    .navigationBarsPadding()
                    .padding(start = TMSpacing.md, end = TMSpacing.md, top = TMSpacing.xl, bottom = TMSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val isAlbum = current.message.isAlbum && current.message.chatMediaParts().size > 1
                ViewerCircleButton(Icons.Rounded.Download, "사진 앱에 저장", enabled = !isWorking && currentUrl != null) {
                    if (isAlbum) choosesSave = true else saveCurrent()
                }
                // 내가 보낸 사진 한 장은 여기서 지울 수 있다 (묶음은 채팅방에서)
                if (!isAlbum && current.message.sender?.id == store.currentUserId) {
                    Spacer(Modifier.width(TMSpacing.sm))
                    ViewerCircleButton(Icons.Rounded.DeleteOutline, "삭제", enabled = !isWorking) { confirmsDelete = true }
                }
                Spacer(Modifier.weight(1f))
                Box {
                    Row(
                        Modifier.height(48.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f))
                            .clickable { showsMenu = true }.padding(horizontal = TMSpacing.md)
                            .semantics { contentDescription = "더보기" },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    TMDropdownMenu(
                        expanded = showsMenu,
                        onDismiss = { showsMenu = false },
                        items = buildList {
                            if (!current.isVideo) add(TMMenuItem("사진 복사", Icons.Rounded.ContentCopy) { showsMenu = false; copyCurrent() })
                            if (items.size > 1) add(TMMenuItem("모아 보기", Icons.Rounded.GridView) { showsMenu = false; showsGrid = true })
                        },
                    )
                }
                Spacer(Modifier.weight(1f))
                ViewerCircleButton(Icons.Rounded.Share, "공유", enabled = !isWorking && currentUrl != null) { shareCurrent() }
            }
        }

        notice?.let {
            Text(
                it,
                style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = TMSpacing.lg)
                    .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = TMSpacing.md, vertical = TMSpacing.sm),
            )
        }

        if (showsGrid) {
            ViewerGrid(store, items, selected = pager.currentPage, onSelect = { index ->
                showsGrid = false
                scope.launch { pager.scrollToPage(index) }
            }, onClose = { showsGrid = false })
        }
    }

    if (confirmsDelete) {
        TMAlert(
            "사진을 삭제할까요?", "멤버들의 채팅방에서도 ‘삭제된 메시지입니다.’로 바뀌어요.", "삭제", destructive = true,
            onConfirm = {
                val message = current.message
                scope.launch {
                    val error = store.delete(message)
                    if (error == null) onDismiss() else notice = error
                }
            },
            onDismiss = { confirmsDelete = false },
        )
    }
    if (choosesSave) {
        val parts = current.message.chatMediaParts()
        val videos = parts.count { it.kind == "video" }
        TMActionSheet(
            title = "사진 저장",
            onDismiss = { choosesSave = false },
            actions = listOf(
                TMMenuItem("이 사진만 저장", Icons.Rounded.Image) { saveCurrent() },
                TMMenuItem("묶음 전체 저장", Icons.Rounded.PhotoLibrary, subtitle = chatMediaSummary(parts.size - videos, videos)) { saveAlbum(current.message) },
            ),
        )
    }
}

/** 버튼을 숨길 때 상태 표시줄도 숨긴다. */
@Composable
private fun ViewerSystemBars(visible: Boolean) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    val controller = remember(window) { WindowCompat.getInsetsController(window, view) }
    DisposableEffect(controller, visible) {
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (visible) controller.show(WindowInsetsCompat.Type.statusBars()) else controller.hide(WindowInsetsCompat.Type.statusBars())
        onDispose {}
    }
}

@Composable
private fun ViewerCircleButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(24.dp))
    }
}

/**
 * 크게 보기 손짓: 세로로 밀면 닫기, 두 손가락·확대 중이면 확대·이동, 가로는 넘기기(페이저)에 맡긴다.
 */
private fun Modifier.viewerGestures(zoom: ViewerZoom?, dismiss: ViewerDismiss): Modifier = pointerInput(zoom, dismiss) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        // 0 미정 · 1 확대 · 2 닫기 · 3 넘기기
        var mode = 0
        var total = Offset.Zero
        val tracker = VelocityTracker()
        val slop = viewConfiguration.touchSlop
        while (true) {
            val event = awaitPointerEvent()
            if (event.changes.none { it.pressed }) break
            val pressed = event.changes.count { it.pressed }
            if (mode == 0 && event.changes.any { it.isConsumed }) mode = 3
            if (zoom != null && (mode == 0 || mode == 1) && (pressed >= 2 || zoom.scale > 1.01f)) mode = 1
            when (mode) {
                0 -> {
                    total += event.calculatePan()
                    if (total.getDistance() > slop) mode = if (abs(total.y) > abs(total.x) * 1.3f) 2 else 3
                    if (mode == 2) event.changes.forEach { it.consume() }
                }
                1 -> if (zoom != null) {
                    zoom.scale = (zoom.scale * event.calculateZoom()).coerceIn(1f, 4f)
                    zoom.offset = zoom.clamp(zoom.offset + event.calculatePan())
                    event.changes.forEach { it.consume() }
                }
                2 -> {
                    val change = event.changes.first()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    dismiss.onDrag(event.calculatePan().y)
                    event.changes.forEach { it.consume() }
                }
            }
        }
        if (mode == 2) dismiss.onEnd(tracker.calculateVelocity().y)
        if (zoom != null && zoom.scale < 1.05f) zoom.reset()
    }
}

@Composable
private fun ViewerPhotoPage(url: String?, dragY: () -> Float, dismiss: ViewerDismiss, onTap: () -> Unit) {
    val context = LocalContext.current
    val zoom = remember { ViewerZoom() }
    var phase by remember(url) { mutableIntStateOf(0) }
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { zoom.bounds = it }
            .pointerInput(zoom) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tap ->
                        if (zoom.scale > 1.01f) {
                            zoom.reset()
                        } else {
                            zoom.scale = 2.5f
                            val center = Offset(size.width / 2f, size.height / 2f)
                            zoom.offset = zoom.clamp((center - tap) * 1.5f)
                        }
                    },
                )
            }
            .viewerGestures(zoom, dismiss),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            val request = remember(url) { ImageRequest.Builder(context).data(url).size(coil3.size.Size.ORIGINAL).build() }
            AsyncImage(
                model = request,
                contentDescription = "사진",
                contentScale = ContentScale.Fit,
                onState = { phase = when (it) { is AsyncImagePainter.State.Success -> 1; is AsyncImagePainter.State.Error -> 2; else -> 0 } },
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    val drag = dragY()
                    val shrink = 1f - min(0.15f, abs(drag) / 2000f)
                    scaleX = zoom.scale * shrink
                    scaleY = zoom.scale * shrink
                    translationX = zoom.offset.x
                    translationY = zoom.offset.y + drag
                },
            )
        }
        when {
            url == null || phase == 2 -> Text("사진을 불러오지 못했어요", style = TMTheme.type.subheadline, color = Color.White.copy(alpha = 0.7f))
            phase == 0 -> CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
        }
    }
}

@Composable
private fun ViewerVideoPage(
    url: String?,
    width: Int?,
    height: Int?,
    isCurrent: Boolean,
    showsControls: Boolean,
    dismiss: ViewerDismiss,
    onTap: () -> Unit,
) {
    var view by remember { mutableStateOf<VideoView?>(null) }
    var prepared by remember { mutableStateOf(false) }
    var rendering by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var autoplayed by remember { mutableStateOf(false) }
    var seeking by remember { mutableStateOf(false) }
    var position by remember { mutableIntStateOf(0) }
    var duration by remember { mutableIntStateOf(0) }
    var ratio by remember {
        mutableFloatStateOf(if (width != null && height != null && width > 0 && height > 0) width.toFloat() / height else 0f)
    }
    val poster = rememberChatMediaPoster(url)
    val autoplay = chatPreferences().videoAutoplay

    // 설정의 동영상 자동 재생이 켜져 있으면 보고 있는 장이 될 때 (처음 한 번) 바로 재생, 다른 장으로 넘기면 멈춘다.
    LaunchedEffect(isCurrent, prepared) {
        val player = view ?: return@LaunchedEffect
        if (!isCurrent) {
            if (player.isPlaying) player.pause()
            playing = false
        } else if (prepared && !autoplayed && autoplay) {
            autoplayed = true
            player.start()
            playing = true
        }
    }
    LaunchedEffect(playing) {
        while (playing) {
            view?.let { if (!seeking) position = it.currentPosition }
            delay(200)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) }
            .viewerGestures(null, dismiss),
        contentAlignment = Alignment.Center,
    ) {
        val sized = if (ratio > 0f) Modifier.aspectRatio(ratio) else Modifier.fillMaxSize()
        if (url != null) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        isClickable = false
                        isFocusable = false
                        setOnPreparedListener { mp ->
                            duration = mp.duration.coerceAtLeast(0)
                            if (ratio <= 0f && mp.videoWidth > 0 && mp.videoHeight > 0) ratio = mp.videoWidth.toFloat() / mp.videoHeight
                            mp.setOnInfoListener { _, what, _ ->
                                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) rendering = true
                                false
                            }
                            prepared = true
                        }
                        setOnCompletionListener {
                            playing = false
                            position = duration
                        }
                        setOnErrorListener { _, _, _ ->
                            failed = true
                            playing = false
                            true
                        }
                        setVideoURI(Uri.parse(url))
                        view = this
                    }
                },
                onRelease = { it.stopPlayback() },
                modifier = sized,
            )
        }
        if (!rendering && poster != null) {
            Image(poster, null, contentScale = ContentScale.Fit, modifier = sized)
        }
        when {
            url == null || failed -> Text("동영상을 불러오지 못했어요", style = TMTheme.type.subheadline, color = Color.White.copy(alpha = 0.7f))
            !prepared || (playing && !rendering) -> CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
            !playing -> Box(
                Modifier.size(64.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                    .clickable {
                        val player = view ?: return@clickable
                        if (position >= duration && duration > 0) player.seekTo(0)
                        player.start()
                        playing = true
                    }
                    .semantics { contentDescription = "재생" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }
        if (showsControls && prepared && !failed) {
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                    .padding(start = TMSpacing.md, end = TMSpacing.md, bottom = 88.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
            ) {
                Icon(
                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "일시정지" else "재생",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp).clip(CircleShape).clickable {
                        val player = view ?: return@clickable
                        if (playing) {
                            player.pause()
                            playing = false
                        } else {
                            if (position >= duration && duration > 0) player.seekTo(0)
                            player.start()
                            playing = true
                        }
                    },
                )
                Text(chatMediaDuration(position / 1000), style = TMTheme.type.caption, color = Color.White, modifier = Modifier.width(40.dp))
                Slider(
                    value = position.toFloat().coerceIn(0f, duration.toFloat().coerceAtLeast(1f)),
                    onValueChange = {
                        seeking = true
                        position = it.toInt()
                    },
                    onValueChangeFinished = {
                        view?.seekTo(position)
                        seeking = false
                    },
                    valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.3f)),
                    modifier = Modifier.weight(1f),
                )
                Text(chatMediaDuration(duration / 1000), style = TMTheme.type.caption, color = Color.White)
            }
        }
    }
}

/** 모아 보기: 넘겨 볼 사진·동영상을 바둑판으로, 누르면 그 장으로 넘어간다. */
@Composable
private fun ViewerGrid(store: ChatStore, items: List<ChatMediaViewerItem>, selected: Int, onSelect: (Int) -> Unit, onClose: () -> Unit) {
    val colors = TMTheme.colors
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = TMSpacing.md)) {
            Text("사진 ${items.size}장", style = TMTheme.type.headline, color = colors.textPrimary, modifier = Modifier.align(Alignment.Center))
            Text(
                "닫기",
                style = TMTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
                color = colors.brand,
                modifier = Modifier.align(Alignment.CenterEnd).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClose).padding(TMSpacing.xs),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        ) {
            itemsIndexed(items, key = { _, item -> item.key }) { index, item ->
                val cell = Modifier.aspectRatio(1f).then(if (index == selected) Modifier.border(3.dp, colors.brand) else Modifier)
                val url = store.fileUrl(item.part.payload?.url)
                Box(
                    cell.background(if (item.isVideo) colors.ink else colors.surfaceMuted).clickable { onSelect(index) }
                        .semantics { contentDescription = "사진 ${index + 1}" },
                    contentAlignment = Alignment.Center,
                ) {
                    if (item.isVideo) {
                        rememberChatMediaPoster(url)?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    } else if (url != null) {
                        AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}
