package com.joonsby.travelmate.feature.trips.chat

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.joonsby.travelmate.core.network.ApiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 고른 사진·동영상·파일을 서버에 올릴 형태(ChatUpload)로 바꾼다. (iOS ChatUploadMaker)
 * 사진은 설정의 화질(긴 변 2048/4096px) JPEG 로 줄여 보내고(10MB 제한), 동영상은 50MB, 파일은 20MB까지 받는다.
 * 실패는 채팅방이 그대로 보여 주는 한국어 문구로 던진다.
 */
object AttachmentMaker {
    const val MAX_PHOTO_BYTES = 10 * 1024 * 1024
    const val MAX_VIDEO_BYTES = 50 * 1024 * 1024
    const val MAX_FILE_BYTES = 20 * 1024 * 1024

    // ChatStore 는 ApiError 의 문구만 그대로 보여 주므로 그 형태로 던진다.
    private fun problem(message: String): Exception = ApiError.Server(400, message, emptyMap())
    private fun unreadable() = problem("파일을 읽지 못했어요. 다른 파일을 골라 주세요.")

    /** 사진 앱에서 고른 항목 하나 (사진 또는 동영상) */
    fun pending(context: Context, uri: Uri): PendingAttachment {
        val app = context.applicationContext
        val isVideo = app.contentResolver.getType(uri)?.startsWith("video/") == true
        return if (isVideo) PendingAttachment("video") { video(app, uri) } else PendingAttachment("photo") { photo(app, uri) }
    }

    /** 사진을 줄여 JPEG 로 만든다. 크기·화질은 설정의 사진 화질을 따르고, 10MB 를 넘으면 화질을 낮춘다. EXIF 회전은 ImageDecoder 가 반영한다. */
    suspend fun photo(context: Context, uri: Uri, fileName: String = "photo.jpg"): ChatUpload = withContext(Dispatchers.IO) {
        val setting = ChatPhotoQuality.current(context)
        val maxSide = setting.maxSide
        val decoded = try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val longest = max(width, height)
                if (longest > maxSide) {
                    val scale = maxSide.toFloat() / longest
                    decoder.setTargetSize(max(1, (width * scale).roundToInt()), max(1, (height * scale).roundToInt()))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw unreadable()
        }
        // 투명한 부분은 JPEG 에서 검게 나오므로 흰 바탕에 얹는다.
        val bitmap = if (decoded.hasAlpha()) {
            Bitmap.createBitmap(decoded.width, decoded.height, Bitmap.Config.ARGB_8888).also { opaque ->
                Canvas(opaque).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(decoded, 0f, 0f, null) }
                decoded.recycle()
            }
        } else decoded
        try {
            var quality = setting.jpegQuality
            var data = jpeg(bitmap, quality)
            while (data.size > MAX_PHOTO_BYTES && quality > 30) {
                quality -= 10
                data = jpeg(bitmap, quality)
            }
            if (data.isEmpty()) throw unreadable()
            ChatUpload(kind = "photo", bytes = data, contentType = "image/jpeg", fileName = fileName, width = bitmap.width, height = bitmap.height)
        } finally {
            bitmap.recycle()
        }
    }

    /** 동영상 (mp4·mov). 길이·크기·첫 장면을 함께 만든다. */
    suspend fun video(context: Context, uri: Uri): ChatUpload = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val (name, size) = nameAndSize(resolver, uri)
        val tooLarge = "동영상은 50MB까지 보낼 수 있어요."
        if (size != null && size > MAX_VIDEO_BYTES) throw problem(tooLarge)
        val bytes = read(resolver, uri, MAX_VIDEO_BYTES) ?: throw problem(tooLarge)
        if (bytes.isEmpty()) throw unreadable()
        var width: Int? = null
        var height: Int? = null
        var duration: Int? = null
        var poster: ByteArray? = null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (w != null && h != null) {
                val rotated = rotation % 180 != 0
                width = if (rotated) h else w
                height = if (rotated) w else h
            }
            val millis = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            duration = millis?.takeIf { it > 0 }?.let { ((it + 500) / 1000).toInt() }?.takeIf { it > 0 }
            poster = retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 360, 360)?.let { frame ->
                jpeg(frame, 80).also { frame.recycle() }
            }
        } catch (_: Exception) {
            // 정보를 못 읽어도 동영상은 보낸다.
        } finally {
            runCatching { retriever.release() }
        }
        val type = resolver.getType(uri)
        val isQuickTime = type == "video/quicktime" || name?.endsWith(".mov", ignoreCase = true) == true
        ChatUpload(
            kind = "video", bytes = bytes, contentType = if (isQuickTime) "video/quicktime" else "video/mp4",
            fileName = name ?: if (isQuickTime) "video.mov" else "video.mp4",
            width = width, height = height, duration = duration, poster = poster,
        )
    }

    /** 그 밖의 파일 (파일 앱에서 고른 것) */
    suspend fun file(context: Context, uri: Uri): ChatUpload = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val (name, size) = nameAndSize(resolver, uri)
        val tooLarge = "파일은 20MB까지 보낼 수 있어요."
        if (size != null && size > MAX_FILE_BYTES) throw problem(tooLarge)
        val bytes = read(resolver, uri, MAX_FILE_BYTES) ?: throw problem(tooLarge)
        if (bytes.isEmpty()) throw unreadable()
        val fileName = name ?: "file"
        val type = resolver.getType(uri)?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
            ?: AttachmentFileProvider.mimeType(fileName)
            ?: "application/octet-stream"
        ChatUpload(kind = "file", bytes = bytes, contentType = type, fileName = fileName)
    }

    private fun jpeg(bitmap: Bitmap, quality: Int): ByteArray = ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        out.toByteArray()
    }

    private fun nameAndSize(resolver: ContentResolver, uri: Uri): Pair<String?, Long?> {
        if (uri.scheme == ContentResolver.SCHEME_FILE) {
            val file = uri.path?.let(::File)
            return file?.name to file?.length()
        }
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null to null
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (nameIndex >= 0 && !cursor.isNull(nameIndex)) cursor.getString(nameIndex) else null
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null
                name?.takeIf { it.isNotBlank() } to size
            }
        }.getOrNull() ?: (null to null)
    }

    /** 끝까지 읽는다. limit 를 넘으면 null */
    private fun read(resolver: ContentResolver, uri: Uri, limit: Int): ByteArray? {
        val input = try {
            resolver.openInputStream(uri)
        } catch (e: Exception) {
            null
        } ?: throw unreadable()
        return input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > limit) return null
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
    }
}

/** 채팅방 + 메뉴의 앨범·카메라·파일을 여는 버튼들 */
class AttachmentPickers internal constructor(
    private val album: () -> Unit,
    private val camera: () -> Unit,
    private val videoCamera: () -> Unit,
    private val file: () -> Unit,
) {
    /** 사진 앨범: 사진·동영상을 여러 개, 고른 순서대로 */
    fun openAlbum() = album()

    /** 카메라로 사진 찍기 */
    fun openCamera() = camera()

    /** 카메라로 동영상 찍기 */
    fun openVideoCamera() = videoCamera()

    /** 파일 하나 고르기 */
    fun openFile() = file()
}

/**
 * 앨범(사진 선택기)·카메라·파일 고르기를 준비한다. 고르면 onPicked 로 보낼 첨부들을 넘긴다.
 * (준비·줄이기는 PendingAttachment.prepare 에서 한다 — ChatStore.sendAttachments 에 그대로 넘기면 된다)
 * 카메라를 쓸 수 없으면 onError 로 알린다.
 */
@Composable
fun rememberAttachmentPickers(
    onPicked: (List<PendingAttachment>) -> Unit,
    onError: (String) -> Unit = {},
): AttachmentPickers {
    val context = LocalContext.current
    val app = context.applicationContext
    val picked by rememberUpdatedState(onPicked)
    val error by rememberUpdatedState(onError)
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    var videoPath by rememberSaveable { mutableStateOf<String?>(null) }

    val albumLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) picked(uris.map { AttachmentMaker.pending(app, it) })
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val path = cameraPath ?: return@rememberLauncherForActivityResult
        cameraPath = null
        val file = File(path)
        if (!saved || !file.exists() || file.length() == 0L) {
            file.delete()
            return@rememberLauncherForActivityResult
        }
        picked(listOf(PendingAttachment("photo") {
            try {
                AttachmentMaker.photo(app, Uri.fromFile(file))
            } finally {
                file.delete()
            }
        }))
    }
    val videoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { saved ->
        val path = videoPath ?: return@rememberLauncherForActivityResult
        videoPath = null
        val file = File(path)
        if (!saved || !file.exists() || file.length() == 0L) {
            file.delete()
            return@rememberLauncherForActivityResult
        }
        picked(listOf(PendingAttachment("video") {
            try {
                AttachmentMaker.video(app, AttachmentFileProvider.uriFor(app, file))
            } finally {
                file.delete()
            }
        }))
    }
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) picked(listOf(PendingAttachment("file") { AttachmentMaker.file(app, uri) }))
    }

    fun launchCamera(name: String, remember: (String?) -> Unit, launch: (Uri) -> Unit) {
        if (!app.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            error("이 기기에서는 카메라를 쓸 수 없어요.")
            return
        }
        val file = AttachmentFileProvider.newFile(app, name)
        remember(file.path)
        try {
            launch(AttachmentFileProvider.uriFor(app, file))
        } catch (e: ActivityNotFoundException) {
            remember(null)
            error("이 기기에서는 카메라를 쓸 수 없어요.")
        }
    }

    return remember(albumLauncher, cameraLauncher, videoLauncher, fileLauncher) {
        AttachmentPickers(
            album = {
                runCatching {
                    albumLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }
            },
            camera = { launchCamera("camera-${UUID.randomUUID()}.jpg", { cameraPath = it }) { cameraLauncher.launch(it) } },
            videoCamera = { launchCamera("camera-${UUID.randomUUID()}.mp4", { videoPath = it }) { videoLauncher.launch(it) } },
            file = { runCatching { fileLauncher.launch(arrayOf("*/*")) } },
        )
    }
}
