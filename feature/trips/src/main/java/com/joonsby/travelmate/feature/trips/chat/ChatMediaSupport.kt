package com.joonsby.travelmate.feature.trips.chat

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.ChatCardPayload
import com.joonsby.travelmate.core.model.ChatMessage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

// MARK: 묶음 펼치기 · 설명

/** 묶음이면 안의 사진·동영상을 하나씩 메시지로 펼친다 (iOS mediaParts). 묶음이 아니면 자기 자신 하나 */
fun ChatMessage.chatMediaParts(): List<ChatMessage> {
    val items = payload?.items
    if (!isAlbum || items == null) return listOf(this)
    return items.mapIndexed { index, item ->
        ChatMessage(
            id = "$id#$index", tripId = tripId, body = body, createdAt = createdAt, sender = sender,
            kind = item.kind ?: "photo",
            payload = ChatCardPayload(
                fileId = item.fileId, fileName = item.fileName, contentType = item.contentType, size = item.size,
                width = item.width, height = item.height, duration = item.duration, url = item.url,
            ),
        )
    }
}

/** 동영상 길이: "0:12", "1:02:03" */
fun chatMediaDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** "사진 3장", "사진 3장, 동영상 2개" */
fun chatMediaSummary(photos: Int, videos: Int): String =
    listOfNotNull(if (photos > 0) "사진 ${photos}장" else null, if (videos > 0) "동영상 ${videos}개" else null).joinToString(", ")

/** 공지 줄 등에 보일 설명: "사진", "동영상 0:12", "사진 3장, 동영상 1개". 사진·동영상이 아니면 null (iOS NoticeMedia.label) */
fun chatMediaNoticeLabel(message: ChatMessage): String? {
    if (message.isDeleted || message.kind !in listOf("photo", "video", "album")) return null
    val parts = message.chatMediaParts()
    val first = parts.firstOrNull() ?: return null
    if (parts.size == 1) {
        if (first.kind != "video") return "사진"
        return listOfNotNull("동영상", first.payload?.duration?.let(::chatMediaDuration)).joinToString(" ")
    }
    val videos = parts.count { it.kind == "video" }
    return chatMediaSummary(parts.size - videos, videos)
}

// MARK: 동영상 첫 장면

/** 서버 동영상의 첫 장면 (긴 변 360px). 다 받지 않고 필요한 구간만 읽는다. */
internal object ChatMediaPosters {
    private val cache = LruCache<String, ImageBitmap>(80)
    private val inFlight = mutableMapOf<String, CompletableDeferred<ImageBitmap?>>()

    fun cached(url: String): ImageBitmap? = cache.get(url)

    suspend fun load(url: String): ImageBitmap? {
        cache.get(url)?.let { return it }
        val (deferred, owner) = synchronized(inFlight) {
            inFlight[url]?.let { it to false } ?: CompletableDeferred<ImageBitmap?>().also { inFlight[url] = it }.let { it to true }
        }
        if (!owner) return deferred.await()
        val image = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(url, emptyMap())
                retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 360, 360)?.asImageBitmap()
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
        if (image != null) cache.put(url, image)
        synchronized(inFlight) { inFlight.remove(url) }
        deferred.complete(image)
        return image
    }
}

/** 동영상 첫 장면을 불러와 돌려준다. (불러오는 동안 null) */
@Composable
internal fun rememberChatMediaPoster(url: String?): ImageBitmap? {
    var poster by remember(url) { mutableStateOf(url?.let(ChatMediaPosters::cached)) }
    LaunchedEffect(url) {
        if (url != null && poster == null) poster = ChatMediaPosters.load(url)
    }
    return poster
}

// MARK: 받기 · 저장 · 공유 · 열기

internal object ChatMediaFiles {
    class Downloaded(val bytes: ByteArray, val contentType: String?)

    /** 서명된 주소라 인증 머리글 없이 받는다. */
    suspend fun download(url: String): Downloaded? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15_000
                connection.readTimeout = 60_000
                if (connection.responseCode != 200) return@runCatching null
                Downloaded(connection.inputStream.use { it.readBytes() }, connection.contentType?.substringBefore(';')?.trim())
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    /** 받아서 캐시 폴더에 원래 이름으로 둔다 (공유·열기용) */
    suspend fun downloadToCache(context: Context, url: String, fileName: String): Pair<File, String?>? {
        val downloaded = download(url) ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val file = AttachmentFileProvider.newFile(context, fileName, folder = UUID.randomUUID().toString())
                file.writeBytes(downloaded.bytes)
                file to downloaded.contentType
            }.getOrNull()
        }
    }

    fun extension(mimeType: String?, isVideo: Boolean): String = when (mimeType?.lowercase()) {
        "image/jpeg", "image/jpg" -> "jpg"
        "image/png" -> "png"
        "image/gif" -> "gif"
        "image/webp" -> "webp"
        "image/heic" -> "heic"
        "image/heif" -> "heif"
        "video/mp4" -> "mp4"
        "video/quicktime" -> "mov"
        else -> if (isVideo) "mp4" else "jpg"
    }

    /** Android 9 이하는 저장 권한이 있어야 한다. */
    fun needsWritePermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    /** 받아서 기기 사진 보관함(MediaStore)에 넣는다. 성공하면 true */
    suspend fun saveToGallery(context: Context, url: String, isVideo: Boolean): Boolean {
        val downloaded = download(url) ?: return false
        return withContext(Dispatchers.IO) {
            runCatching {
                val mime = downloaded.contentType?.takeIf { it.startsWith(if (isVideo) "video/" else "image/") }
                    ?: if (isVideo) "video/mp4" else "image/jpeg"
                val name = "TravelMate_${System.currentTimeMillis()}.${extension(mime, isVideo)}"
                val resolver = context.contentResolver
                val collection = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, (if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) + "/TravelMate")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                }
                val uri = resolver.insert(collection, values) ?: return@runCatching false
                try {
                    resolver.openOutputStream(uri)?.use { it.write(downloaded.bytes) } ?: error("no stream")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                    }
                    true
                } catch (e: Exception) {
                    resolver.delete(uri, null, null)
                    false
                }
            }.getOrDefault(false)
        }
    }

    fun share(context: Context, file: File, mimeType: String) {
        val uri = AttachmentFileProvider.uriFor(context, file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** 받은 파일을 그 형식을 여는 앱으로 연다. 열 앱이 없으면 공유 창을 띄운다. */
    fun open(context: Context, file: File, mimeType: String) {
        val uri = AttachmentFileProvider.uriFor(context, file)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(view)
        } catch (e: ActivityNotFoundException) {
            share(context, file, mimeType)
        }
    }

    /** 사진을 클립보드에 (다른 앱에 붙여 넣기) */
    fun copyImage(context: Context, file: File) {
        val uri: Uri = AttachmentFileProvider.uriFor(context, file)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(ClipData.newUri(context.contentResolver, "사진", uri))
    }
}

// MARK: 서랍 · 공지 미리보기 칸

/**
 * 사진·동영상 메시지 한 칸 (서랍 모아 보기 격자, 공지 줄 미리보기). 묶음이면 첫 장을 보여 준다.
 * 크기는 modifier 로 정한다. showsCount 면 묶음 개수를 오른쪽 아래에 얹는다.
 */
@Composable
fun ChatMediaThumbnail(
    message: ChatMessage,
    store: ChatStore,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showsCount: Boolean = false,
    cornerRadius: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val colors = TMTheme.colors
    val parts = message.chatMediaParts()
    val first = parts.firstOrNull()
    val isVideo = first?.kind == "video"
    val url = store.fileUrl(first?.payload?.url)
    Box(
        modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(if (isVideo) colors.ink else colors.surfaceMuted)
            .clickable(onClick = onClick)
            .semantics { contentDescription = chatMediaNoticeLabel(message) ?: "사진" },
        contentAlignment = Alignment.Center,
    ) {
        if (isVideo) {
            rememberChatMediaPoster(url)?.let {
                androidx.compose.foundation.Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Box(Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).padding(5.dp)) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
            first?.payload?.duration?.takeIf { !showsCount || parts.size == 1 }?.let { duration ->
                Text(
                    chatMediaDuration(duration),
                    style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                        .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        } else if (url != null) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (showsCount && parts.size > 1) {
            Text(
                "${parts.size}",
                style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White),
                modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp)
                    .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
    }
}
