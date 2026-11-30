package com.joonsby.travelmate.feature.trips.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.feature.trips.StatusBarIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 편집할 사진 불러오기 (앨범 사진은 긴 변 2400px 이하로 줄여 연다. 사진 방향도 맞춘다) */
object ProfilePhotoLoader {
    private const val MAX_PIXEL = 2400

    suspend fun fromUri(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = max(info.size.width, info.size.height)
            if (longest > MAX_PIXEL) {
                val scale = MAX_PIXEL.toFloat() / longest
                decoder.setTargetSize(max(1, (info.size.width * scale).roundToInt()), max(1, (info.size.height * scale).roundToInt()))
            }
        }
    }

    /** 지금 프로필 사진 (Coil 캐시를 함께 쓴다) */
    suspend fun fromUrl(context: Context, url: String): Bitmap {
        val request = ImageRequest.Builder(context).data(url).allowHardware(false).build()
        val result = SingletonImageLoader.get(context).execute(request)
        return (result as? SuccessResult)?.image?.toBitmap() ?: error("사진을 받지 못했어요")
    }
}

/**
 * 프로필 사진 자르기 계산 (iOS PhotoCropGeometry).
 * 한 변이 side 인 정사각형 칸에 사진을 꽉 채워 놓은 것을 배율 1 로 하고,
 * zoom 배 확대한 뒤 사진 가운데를 칸 가운데에서 offset 만큼 옮긴 상태를 다룬다. (단위: 화면 px)
 */
internal class PhotoCropGeometry(private val imageWidth: Float, private val imageHeight: Float, private val side: Float) {
    val fillScale: Float
        get() = if (imageWidth <= 0 || imageHeight <= 0) 1f else max(side / imageWidth, side / imageHeight)

    fun displaySize(zoom: Float) = Size(imageWidth * fillScale * zoom, imageHeight * fillScale * zoom)

    fun clamp(zoom: Float, offset: Offset): Offset {
        val size = displaySize(zoom)
        val maxX = max(0f, (size.width - side) / 2)
        val maxY = max(0f, (size.height - side) / 2)
        return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
    }

    /** 칸이 감싸는 사진 부분 (사진 좌표). 늘 정사각형이고 사진 안에 있다. */
    fun cropRect(zoom: Float, offset: Offset): RectF {
        val scale = fillScale * zoom
        val size = displaySize(zoom)
        val x = (size.width / 2 - offset.x - side / 2) / scale
        val y = (size.height / 2 - offset.y - side / 2) / scale
        val length = side / scale
        val left = min(max(0f, x), max(0f, imageWidth - length))
        val top = min(max(0f, y), max(0f, imageHeight - length))
        return RectF(left, top, left + min(length, imageWidth), top + min(length, imageHeight))
    }

    companion object {
        const val MAX_ZOOM = 5f

        /** 사진에서 crop 부분만 잘라 한 변이 maxSide 픽셀 이하인 정사각형 JPEG 로 만든다. (투명한 곳은 흰 바탕) */
        fun renderJpeg(image: Bitmap, crop: RectF, maxSide: Int = 1080): ByteArray {
            val pixels = max(1, min(maxSide, crop.width().roundToInt()))
            val output = Bitmap.createBitmap(pixels, pixels, Bitmap.Config.ARGB_8888)
            Canvas(output).apply {
                drawColor(android.graphics.Color.WHITE)
                val ratio = pixels / max(crop.width(), 1f)
                val matrix = Matrix().apply {
                    postTranslate(-crop.left, -crop.top)
                    postScale(ratio, ratio)
                }
                drawBitmap(image, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
            }
            return ByteArrayOutputStream().use { stream ->
                output.compress(Bitmap.CompressFormat.JPEG, 80, stream)
                output.recycle()
                stream.toByteArray()
            }
        }

        /** 왼쪽(시계 반대 방향)으로 90도 돌린 사진 */
        fun rotatedLeft(image: Bitmap): Bitmap =
            Bitmap.createBitmap(image, 0, 0, image.width, image.height, Matrix().apply { postRotate(-90f) }, true)
    }
}

/**
 * 프로필 사진 편집 (iOS ProfilePhotoEditor): 동그라미 안에 담을 부분을 두 손가락으로 확대·축소하고 끌어서 맞춘 뒤 완료를 누른다.
 * 두 번 누르면 누른 곳을 2배로 확대, 확대한 상태에서 두 번 누르면 원래대로. 아래 버튼: 왼쪽으로 90도 돌리기, 원래대로.
 * 완료를 누르면 동그라미를 감싼 정사각형만 잘라 JPEG(한 변 1080px 이하)로 돌려준다. (올리기는 부른 쪽에서 한다)
 */
@Composable
fun ProfilePhotoEditor(image: Bitmap, onCancel: () -> Unit, onDone: (ByteArray) -> Unit) {
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        StatusBarIcons(dark = false)
        PhotoEditorContent(image, onCancel, onDone)
    }
}

@Composable
private fun PhotoEditorContent(original: Bitmap, onCancel: () -> Unit, onDone: (ByteArray) -> Unit) {
    val type = TMTheme.type
    val brand = TMTheme.colors.brand
    val scope = rememberCoroutineScope()
    var image by remember(original) { mutableStateOf(original) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var side by remember { mutableFloatStateOf(0f) }
    var isAdjusting by remember { mutableStateOf(false) }
    var isFinishing by remember { mutableStateOf(false) }
    val geometry = remember(image, side) { PhotoCropGeometry(image.width.toFloat(), image.height.toFloat(), side) }
    val currentGeometry by rememberUpdatedState(geometry)
    val isEdited = abs(zoom - 1) > 0.001f || abs(offset.x) > 0.5f || abs(offset.y) > 0.5f || image !== original
    val gridAlpha by animateFloatAsState(if (isAdjusting) 1f else 0f, tween(200), label = "grid")

    fun reset() {
        zoom = 1f
        offset = Offset.Zero
    }

    fun animateTo(targetZoom: Float, targetOffset: Offset) {
        val startZoom = zoom
        val startOffset = offset
        scope.launch {
            val progress = Animatable(0f)
            progress.animateTo(1f, tween(300)) {
                zoom = startZoom + (targetZoom - startZoom) * value
                offset = startOffset + (targetOffset - startOffset) * value
            }
        }
    }

    BackHandler(onBack = onCancel)

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        // 위 막대: 취소 · 프로필 사진 · 완료
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = TMSpacing.screen).padding(top = TMSpacing.md, bottom = TMSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "취소", style = type.body, color = Color.White,
                modifier = Modifier.widthIn(min = 56.dp).heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onCancel).padding(vertical = TMSpacing.sm),
            )
            Text("프로필 사진", style = type.headline, color = Color.White, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Box(Modifier.widthIn(min = 56.dp).heightIn(min = 44.dp), contentAlignment = Alignment.CenterEnd) {
                if (isFinishing) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = brand, strokeWidth = 2.dp)
                } else {
                    Text(
                        "완료", style = type.body.copy(fontWeight = FontWeight.Bold), color = brand,
                        modifier = Modifier.clickable(enabled = side > 0, role = Role.Button) {
                            isFinishing = true
                            val crop = geometry.cropRect(zoom, offset)
                            val source = image
                            scope.launch {
                                try {
                                    val jpeg = withContext(Dispatchers.Default) { PhotoCropGeometry.renderJpeg(source, crop) }
                                    onDone(jpeg)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    isFinishing = false
                                }
                            }
                        }.padding(vertical = TMSpacing.sm),
                    )
                }
            }
        }

        // 자르는 칸
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth()
                .semantics { contentDescription = "프로필 사진으로 쓸 부분, ${(zoom * 100).roundToInt()}% 확대" },
        ) {
            val density = LocalDensity.current
            val margin = with(density) { 24.dp.toPx() }
            val boxWidth = constraints.maxWidth.toFloat()
            val boxHeight = constraints.maxHeight.toFloat()
            val boxSide = max(1f, min(boxWidth, boxHeight) - margin * 2)
            androidx.compose.runtime.SideEffect { if (side != boxSide) side = boxSide }
            val bitmap = remember(image) { image.asImageBitmap() }
            Canvas(
                Modifier.fillMaxSize()
                    .pointerInput(image) {
                        detectTransformGestures(panZoomLock = false) { centroid, pan, gestureZoom, _ ->
                            isAdjusting = true
                            val g = currentGeometry
                            val newZoom = (zoom * gestureZoom).coerceIn(1f, PhotoCropGeometry.MAX_ZOOM)
                            val factor = newZoom / zoom
                            // 손가락 사이(칸 가운데 기준)를 중심으로 확대한다.
                            val c = centroid - Offset(size.width / 2f, size.height / 2f)
                            val moved = c + (offset - c) * factor + pan
                            zoom = newZoom
                            offset = g.clamp(newZoom, moved)
                        }
                    }
                    .pointerInput(image) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.none { it.pressed }) isAdjusting = false
                            }
                        }
                    }
                    .pointerInput(image) {
                        detectTapGestures(onDoubleTap = { point ->
                            val g = currentGeometry
                            if (zoom > 1.01f) {
                                animateTo(1f, Offset.Zero)
                            } else {
                                // 누른 곳을 가운데로 2배 확대
                                val c = point - Offset(size.width / 2f, size.height / 2f)
                                animateTo(2f, g.clamp(2f, (offset - c) * 2f))
                            }
                        })
                    },
            ) {
                val display = geometry.displaySize(zoom)
                val center = Offset(this.size.width / 2, this.size.height / 2)
                val topLeft = center + offset - Offset(display.width / 2, display.height / 2)
                drawImage(
                    bitmap,
                    dstOffset = IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()),
                    dstSize = IntSize(display.width.roundToInt(), display.height.roundToInt()),
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
                )
                val circle = Path().apply {
                    addOval(androidx.compose.ui.geometry.Rect(center, side / 2))
                }
                // 동그라미 밖은 어둡게
                val dim = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(androidx.compose.ui.geometry.Rect(Offset.Zero, this@Canvas.size))
                    addOval(androidx.compose.ui.geometry.Rect(center, side / 2))
                }
                drawPath(dim, Color.Black.copy(alpha = 0.6f))
                // 움직이는 동안만 3x3 안내선
                if (gridAlpha > 0f) {
                    clipPath(circle) {
                        val left = center.x - side / 2
                        val top = center.y - side / 2
                        for (step in 1..2) {
                            val x = left + side * step / 3
                            val y = top + side * step / 3
                            drawLine(Color.White.copy(alpha = 0.5f * gridAlpha), Offset(x, top), Offset(x, top + side), 1f)
                            drawLine(Color.White.copy(alpha = 0.5f * gridAlpha), Offset(left, y), Offset(left + side, y), 1f)
                        }
                    }
                }
                drawCircle(Color.White.copy(alpha = 0.85f), radius = side / 2 - 2f, center = center, style = Stroke(width = 1.5.dp.toPx()))
            }
        }

        // 아래 막대: 안내 · 회전 · 원래대로
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = TMSpacing.screen).padding(top = TMSpacing.md, bottom = TMSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
        ) {
            Text(
                "두 손가락으로 확대·축소하고, 끌어서 위치를 맞춰 주세요.",
                style = type.footnote, color = Color.White.copy(alpha = 0.7f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Row(Modifier.fillMaxWidth()) {
                EditorToolButton("회전", Icons.AutoMirrored.Rounded.RotateLeft) {
                    // 사진이 바뀌면 처음 모습(가운데, 배율 1)으로 다시 놓는다.
                    image = PhotoCropGeometry.rotatedLeft(image)
                    reset()
                }
                Spacer(Modifier.weight(1f))
                EditorToolButton("원래대로", Icons.AutoMirrored.Rounded.Undo, enabled = isEdited) {
                    if (image === original) animateTo(1f, Offset.Zero) else {
                        image = original
                        reset()
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorToolButton(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.alpha(if (enabled) 1f else 0.4f).clip(CircleShape).background(Color.White.copy(alpha = 0.16f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp).padding(horizontal = TMSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(title, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
    }
}

/**
 * 앨범에서 프로필 사진 고르기 (Android 사진 선택 도구 → 자르기·확대 화면).
 * 돌려받은 함수를 부르면 사진 선택 도구가 열린다. 사진을 고르면 onPicked 로 편집할 사진을, 읽지 못하면 onError 로 문구를 준다.
 * (iOS AlbumPhotoPickerSheet 대신. 편집을 취소했을 때 앨범으로 돌아가려면 부른 쪽에서 다시 연다)
 */
@Composable
fun rememberProfilePhotoPicker(onPicked: (Bitmap) -> Unit, onError: (String) -> Unit, onLoading: (Boolean) -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picked by rememberUpdatedState(onPicked)
    val failed by rememberUpdatedState(onError)
    val loading by rememberUpdatedState(onLoading)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            loading(true)
            try {
                picked(ProfilePhotoLoader.fromUri(context.applicationContext, uri))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed("사진을 읽지 못했어요. 다른 사진을 골라 주세요.")
            } finally {
                loading(false)
            }
        }
    }
    return remember(launcher) {
        { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    }
}

/** 프로필 사진 크게 보기: 두 손가락·두 번 눌러 확대, 아래로 밀면 닫힌다. (iOS PhotoViewer 의 한 장 보기) */
@Composable
fun ProfilePhotoViewer(url: String, name: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        StatusBarIcons(dark = false)
        var scale by remember { mutableFloatStateOf(1f) }
        var pan by remember { mutableStateOf(Offset.Zero) }
        var dragY by remember { mutableFloatStateOf(0f) }
        var bounds by remember { mutableStateOf(IntSize.Zero) }
        val dismissDistance = with(LocalDensity.current) { 120.dp.toPx() }
        fun clamp(value: Offset): Offset {
            val maxX = bounds.width * (scale - 1) / 2
            val maxY = bounds.height * (scale - 1) / 2
            return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
        }
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = (1f - abs(dragY) / (dismissDistance * 3)).coerceIn(0.3f, 1f)))
                .onSizeChanged { bounds = it },
        ) {
            coil3.compose.AsyncImage(
                model = url,
                contentDescription = "$name 프로필 사진",
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, delta, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            pan = clamp(pan + delta)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            if (scale > 1.01f) { scale = 1f; pan = Offset.Zero } else scale = 2f
                        })
                    }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = { if (abs(dragY) > dismissDistance) onDismiss() else dragY = 0f },
                            onDragCancel = { dragY = 0f },
                        ) { change, amount ->
                            if (scale <= 1.01f) {
                                change.consume()
                                dragY += amount
                            }
                        }
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = pan.x
                        translationY = pan.y + dragY
                    },
            )
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = TMSpacing.xs, vertical = TMSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "닫기", onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "닫기", tint = Color.White)
                }
                Text(name, style = TMTheme.type.headline, color = Color.White, modifier = Modifier.padding(start = TMSpacing.xs))
            }
            ProfilePhotoActions(url, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** 사진 크게 보기 아래 버튼: 사진 앱에 저장 · 사진 복사 · 공유 (iOS PhotoViewer 와 같음) */
@Composable
private fun ProfilePhotoActions(url: String, modifier: Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var notice by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    val denied = "저장하지 못했어요. 설정에서 사진 접근을 허용해 주세요."
    androidx.compose.runtime.LaunchedEffect(notice) { if (notice != null) { kotlinx.coroutines.delay(1800); notice = null } }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scope.launch { notice = if (com.joonsby.travelmate.feature.trips.chat.ChatMediaFiles.saveToGallery(context, url, false)) "사진 앱에 저장했어요" else denied } else notice = denied
    }
    fun save() {
        if (com.joonsby.travelmate.feature.trips.chat.ChatMediaFiles.needsWritePermission(context)) permission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        else scope.launch { working = true; notice = if (com.joonsby.travelmate.feature.trips.chat.ChatMediaFiles.saveToGallery(context, url, false)) "사진 앱에 저장했어요" else denied; working = false }
    }
    fun withFile(action: (java.io.File, String) -> Unit) = scope.launch {
        working = true
        val file = com.joonsby.travelmate.feature.trips.chat.ChatMediaFiles.downloadToCache(context, url, "profile.jpg")
        working = false
        if (file == null) notice = "사진을 불러오지 못했어요" else runCatching { action(file.first, file.second ?: "image/jpeg") }
    }
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = TMSpacing.md, vertical = TMSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfileViewerButton(Icons.Rounded.Download, "사진 앱에 저장", !working) { save() }
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            ProfileViewerButton(Icons.Rounded.ContentCopy, "사진 복사", !working) {
                withFile { file, _ -> com.joonsby.travelmate.feature.trips.chat.ChatMediaFiles.copyImage(context, file); notice = "사진을 복사했어요" }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            ProfileViewerButton(Icons.Rounded.Share, "공유", !working) {
                withFile { file, type -> com.joonsby.travelmate.feature.trips.chat.ChatMediaFiles.share(context, file, type) }
            }
        }
        notice?.let {
            Text(
                it, style = TMTheme.type.subheadline.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = Color.White,
                modifier = Modifier.align(Alignment.TopCenter).padding(bottom = TMSpacing.lg).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = TMSpacing.md, vertical = TMSpacing.sm),
            )
        }
    }
}

@Composable
private fun ProfileViewerButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = Color.White.copy(alpha = if (enabled) 1f else 0.4f)) }
}
