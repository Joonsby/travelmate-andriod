package com.joonsby.travelmate.feature.trips.chat

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.ChatAlbumItem
import com.joonsby.travelmate.core.model.ChatMessage
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * 사진·동영상·파일·사진 묶음 말풍선 (iOS AttachmentBubble + AlbumBubble).
 * 보내는 중이면 고른 사진을 어둡게 깔고 올라간 비율을 동그라미로 보여 준다. 보내지 못했으면 흐리게.
 * 사진·동영상을 누르면 onOpenViewer(메시지, 묶음 안 순서)를 부른다. 파일은 받아서 연다.
 */
@Composable
fun AttachmentBubble(
    display: ChatStore.DisplayMessage,
    store: ChatStore,
    isMine: Boolean,
    onOpenViewer: (ChatMessage, startIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = display.message
    val isSending = display.status == ChatStore.DisplayMessage.Status.Sending
    Box(modifier.alpha(if (display.status == ChatStore.DisplayMessage.Status.Failed) 0.6f else 1f)) {
        when (message.kind) {
            "album" -> AttachmentAlbum(display, store, isSending, onOpenViewer)
            "photo" -> AttachmentPhoto(display, store, isSending, onOpenViewer)
            "video" -> AttachmentVideo(display, store, isSending, onOpenViewer)
            else -> AttachmentFile(display, store)
        }
    }
}

private val BubbleShape = RoundedCornerShape(16.dp)

/** 사진 비율에 맞춘 크기 (긴 변 220) */
private fun attachmentMediaSize(width: Int?, height: Int?): DpSize {
    val ratio = ((width ?: 4).toFloat() / max(height ?: 3, 1)).coerceIn(0.5f, 2f)
    return if (ratio >= 1f) DpSize(220.dp, (220 / ratio).dp) else DpSize((220 * ratio).dp, 220.dp)
}

@Composable
private fun AttachmentPhoto(display: ChatStore.DisplayMessage, store: ChatStore, isSending: Boolean, onOpenViewer: (ChatMessage, Int) -> Unit) {
    val colors = TMTheme.colors
    val payload = display.message.payload
    val url = store.fileUrl(payload?.url)
    val upload = display.upload
    val size = attachmentMediaSize(payload?.width ?: upload?.width, payload?.height ?: upload?.height)
    val label = if (isSending) display.progress?.let { "사진 보내는 중 ${(it * 100).toInt()}%" } ?: "사진 준비 중" else "사진"
    Box(
        Modifier
            .size(size)
            .clip(BubbleShape)
            .background(colors.surfaceMuted)
            .clickable(enabled = url != null && !isSending) { onOpenViewer(display.message, 0) }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        when {
            upload != null -> {
                AsyncImage(model = upload.bytes, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if (isSending) {
                    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.35f)))
                    AttachmentProgressRing(display.progress)
                }
            }
            isSending -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = colors.textSecondary)
                Text("사진 준비 중…", style = TMTheme.type.caption, color = colors.textSecondary)
            }
            url != null -> RemoteImage(url, failureText = "사진을 불러오지 못했어요")
            else -> AttachmentPlaceholder(Icons.Rounded.Image, "사진")
        }
    }
}

/** 서버 사진: 불러오는 동안 돌아가는 표시, 실패하면 안내 */
@Composable
private fun RemoteImage(url: String, failureText: String?, modifier: Modifier = Modifier.fillMaxSize()) {
    var phase by remember(url) { mutableIntStateOf(0) }
    Box(modifier, contentAlignment = Alignment.Center) {
        AsyncImage(
            model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            onState = { phase = when (it) { is AsyncImagePainter.State.Success -> 1; is AsyncImagePainter.State.Error -> 2; else -> 0 } },
        )
        when (phase) {
            0 -> if (failureText != null) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = TMTheme.colors.textTertiary)
            2 -> if (failureText != null) AttachmentPlaceholder(Icons.Rounded.Image, failureText)
            else Icon(Icons.Rounded.Image, null, tint = TMTheme.colors.textTertiary)
        }
    }
}

@Composable
private fun AttachmentPlaceholder(icon: ImageVector, text: String) {
    val colors = TMTheme.colors
    Column(
        Modifier.fillMaxSize().background(colors.surfaceMuted),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, null, tint = colors.textTertiary, modifier = Modifier.size(26.dp))
        Text(text, style = TMTheme.type.caption, color = colors.textTertiary)
    }
}

@Composable
private fun AttachmentVideo(display: ChatStore.DisplayMessage, store: ChatStore, isSending: Boolean, onOpenViewer: (ChatMessage, Int) -> Unit) {
    val payload = display.message.payload
    val url = store.fileUrl(payload?.url)
    val upload = display.upload
    val size = attachmentMediaSize(payload?.width ?: upload?.width, payload?.height ?: upload?.height)
    val duration = payload?.duration ?: upload?.duration
    val poster = if (upload?.poster == null && !isSending) rememberChatMediaPoster(url) else null
    val autoplays = chatPreferences().videoAutoplay && url != null && !isSending
    var rendering by remember(url) { mutableStateOf(false) }
    Box(
        Modifier
            .size(size)
            .clip(BubbleShape)
            .background(TMTheme.colors.ink)
            .clickable(enabled = url != null && !isSending) { onOpenViewer(display.message, 0) }
            .semantics { contentDescription = "동영상" + (duration?.let { " ${it}초" } ?: "") },
        contentAlignment = Alignment.Center,
    ) {
        // 설정의 동영상 자동 재생: 소리 없이 반복 재생, 누르면 크게 소리와 함께 본다.
        if (autoplays && url != null) InlineVideoPlayer(url, Modifier.fillMaxSize(), onRendering = { rendering = true })
        if (!(autoplays && rendering)) {
            upload?.poster?.let { AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            poster?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        }
        if (isSending) {
            AttachmentProgressRing(display.progress)
        } else if (autoplays) {
            Icon(
                Icons.AutoMirrored.Rounded.VolumeOff, null, tint = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                    .clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).padding(6.dp).size(14.dp),
            )
        } else {
            Icon(Icons.Rounded.PlayCircle, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(48.dp))
        }
        duration?.let {
            Text(
                chatMediaDuration(it),
                style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold, color = Color.White),
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun AttachmentFile(display: ChatStore.DisplayMessage, store: ChatStore) {
    val colors = TMTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val payload = display.message.payload
    val url = store.fileUrl(payload?.url)
    val name = payload?.fileName ?: display.upload?.fileName ?: "파일"
    val size = payload?.size ?: display.upload?.bytes?.size?.toLong()
    var isDownloading by remember { mutableStateOf(false) }
    Row(
        Modifier
            .width(240.dp)
            .clip(BubbleShape)
            .background(colors.surface)
            .border(1.dp, colors.border.copy(alpha = 0.7f), BubbleShape)
            .clickable(enabled = url != null && !isDownloading) {
                val target = url ?: return@clickable
                isDownloading = true
                scope.launch {
                    val saved = ChatMediaFiles.downloadToCache(context, target, name)
                    isDownloading = false
                    if (saved == null) {
                        Toast.makeText(context, "파일을 받지 못했어요.", Toast.LENGTH_SHORT).show()
                    } else {
                        val type = payload?.contentType ?: saved.second ?: AttachmentFileProvider.mimeType(name) ?: "application/octet-stream"
                        runCatching { ChatMediaFiles.open(context, saved.first, type) }
                    }
                }
            }
            .semantics(mergeDescendants = true) { contentDescription = "파일 $name" }
            .padding(TMSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(colors.brand.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(attachmentFileIcon(payload?.contentType ?: display.upload?.contentType), null, tint = colors.brand, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(size?.let(::attachmentByteCount).orEmpty(), style = TMTheme.type.caption, color = colors.textSecondary)
        }
        if (isDownloading || display.upload != null || display.status == ChatStore.DisplayMessage.Status.Sending) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.textSecondary)
        }
    }
}

/** 파일 종류별 아이콘 */
fun attachmentFileIcon(contentType: String?): ImageVector {
    val type = contentType?.lowercase() ?: return Icons.Rounded.InsertDriveFile
    return when {
        type == "application/pdf" -> Icons.Rounded.PictureAsPdf
        type.contains("spreadsheet") || type.contains("excel") || type == "text/csv" -> Icons.Rounded.TableChart
        type.contains("presentation") || type.contains("powerpoint") -> Icons.Rounded.Slideshow
        type.contains("zip") || type.contains("compressed") || type.contains("x-tar") || type.contains("x-7z") || type.contains("x-rar") -> Icons.Rounded.FolderZip
        type.startsWith("audio/") -> Icons.Rounded.GraphicEq
        type.startsWith("text/") -> Icons.Rounded.Description
        else -> Icons.Rounded.InsertDriveFile
    }
}

/** "350KB", "1.2MB" */
fun attachmentByteCount(bytes: Long): String = when {
    bytes < 1_000 -> "${bytes}바이트"
    bytes < 1_000_000 -> "${(bytes + 500) / 1_000}KB"
    bytes < 1_000_000_000 -> String.format(Locale.US, "%.1fMB", bytes / 1_000_000.0)
    else -> String.format(Locale.US, "%.2fGB", bytes / 1_000_000_000.0)
}

// MARK: 사진 묶음

private val AlbumWidth = 240.dp
private val AlbumSpacing = 2.dp

/** 줄마다 몇 장씩 놓을지 (3장씩, 끝이 1장 남으면 2 + 2) */
fun attachmentAlbumRows(count: Int): List<Int> {
    if (count <= 2) return if (count > 0) listOf(count) else emptyList()
    return when (count % 3) {
        0 -> List(count / 3) { 3 }
        1 -> List(count / 3 - 1) { 3 } + listOf(2, 2)
        else -> List(count / 3) { 3 } + listOf(2)
    }
}

@Composable
private fun AttachmentAlbum(display: ChatStore.DisplayMessage, store: ChatStore, isSending: Boolean, onOpenViewer: (ChatMessage, Int) -> Unit) {
    val items = display.message.payload?.items.orEmpty()
    val rows = attachmentAlbumRows(items.size)
    val videos = items.count { it.kind == "video" }
    val summary = chatMediaSummary(items.size - videos, videos)
    val singleHeight = items.firstOrNull()?.let { AlbumWidth / ((it.width ?: 4).toFloat() / max(it.height ?: 3, 1)).coerceIn(0.5f, 2f) } ?: AlbumWidth
    Box(
        Modifier
            .width(AlbumWidth)
            .clip(BubbleShape)
            .semantics { contentDescription = if (isSending) "$summary 보내는 중" else summary },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AlbumSpacing)) {
            var start = 0
            for (columns in rows) {
                val side: Dp = (AlbumWidth - AlbumSpacing * (columns - 1)) / columns
                val first = start
                Row(horizontalArrangement = Arrangement.spacedBy(AlbumSpacing)) {
                    for (index in first until first + columns) {
                        AlbumCell(
                            item = items[index],
                            index = index,
                            url = if (isSending) null else store.fileUrl(items[index].url),
                            thumbnail = display.albumThumbnails?.getOrNull(index),
                            modifier = Modifier.size(side, if (items.size == 1) singleHeight else side),
                            onClick = { onOpenViewer(display.message, index) },
                        )
                    }
                }
                start += columns
            }
        }
        if (isSending) {
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                    AttachmentProgressRing(display.progress)
                    val count = items.size
                    Text(
                        display.progress?.let { "${min(count, floor(it * count).toInt() + 1)}/$count" } ?: "준비 중…",
                        style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold, color = Color.White),
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumCell(item: ChatAlbumItem, index: Int, url: String?, thumbnail: ByteArray?, modifier: Modifier, onClick: () -> Unit) {
    val colors = TMTheme.colors
    val isVideo = item.kind == "video"
    Box(
        modifier
            .background(if (isVideo) colors.ink else colors.surfaceMuted)
            .clickable(enabled = url != null, onClick = onClick)
            .semantics { contentDescription = if (isVideo) "동영상 ${index + 1}" else "사진 ${index + 1}" },
        contentAlignment = Alignment.Center,
    ) {
        if (thumbnail != null) {
            AsyncImage(model = thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else if (url != null) {
            if (isVideo) {
                rememberChatMediaPoster(url)?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            } else {
                RemoteImage(url, failureText = null)
            }
        }
        if (isVideo) {
            Box(Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).padding(8.dp)) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
            item.duration?.let {
                Text(
                    chatMediaDuration(it),
                    style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp)
                        .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
    }
}

// MARK: 올리는 중 표시

/** 흰 동그라미가 올라간 만큼 차오르고 가운데에 %를 쓴다. 준비 중(null)이면 돌아가는 표시 (iOS UploadProgressRing) */
@Composable
fun AttachmentProgressRing(progress: Float?, modifier: Modifier = Modifier) {
    Box(modifier.size(46.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 3.dp.toPx()
            drawCircle(Color.Black.copy(alpha = 0.35f))
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawCircle(Color.White.copy(alpha = 0.3f), radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
            if (progress != null) {
                drawArc(
                    Color.White, startAngle = -90f, sweepAngle = 360f * max(0.03f, progress.coerceAtMost(1f)), useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        if (progress != null) {
            Text("${(progress * 100).toInt()}%", style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White))
        } else {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
        }
    }
}

