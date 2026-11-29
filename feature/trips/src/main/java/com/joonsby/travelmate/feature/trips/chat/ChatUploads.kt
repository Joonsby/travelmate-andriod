package com.joonsby.travelmate.feature.trips.chat

/** 채팅에 올릴 파일 하나 (iOS ChatUpload) */
data class ChatUpload(
    /** "photo" | "video" | "file" */
    val kind: String,
    val bytes: ByteArray,
    val contentType: String,
    val fileName: String,
    val width: Int? = null,
    val height: Int? = null,
    /** 동영상 길이(초) */
    val duration: Int? = null,
    /** 동영상의 첫 장면 JPEG (보내는 동안 미리보기). 서버에는 보내지 않는다. */
    val poster: ByteArray? = null,
) {
    override fun equals(other: Any?) = this === other
    override fun hashCode() = System.identityHashCode(this)
}

/** 보낼 첨부 하나: 종류("photo" | "video" | "file")와 올릴 내용을 만드는 일 (불러오기·줄이기) */
class PendingAttachment(val kind: String, val prepare: suspend () -> ChatUpload)

object ChatAlbum {
    /** 묶음 하나에 넣는 사진·동영상 수 (서버도 같은 기준) */
    const val MAX = 30
    /** 그중 동영상 수 */
    const val VIDEO_MAX = 10

    /**
     * 고른 순서("photo" | "video")를 묶음들로 나눈다. 30개 또는 동영상 10개가 차면 다음 묶음으로 넘기고,
     * 마지막 묶음이 하나만 남지 않게 앞 묶음에서 하나 넘긴다. (사진 31장 → 29 + 2)
     */
    fun chunks(kinds: List<String>): List<IntRange> {
        val sizes = mutableListOf<Int>()
        var count = 0
        var videos = 0
        for (kind in kinds) {
            val isVideo = kind == "video"
            if (count == MAX || (isVideo && videos == VIDEO_MAX)) {
                sizes += count
                count = 0
                videos = 0
            }
            count += 1
            if (isVideo) videos += 1
        }
        if (count > 0) sizes += count
        if (sizes.size > 1 && sizes.last() == 1) {
            sizes[sizes.size - 2] -= 1
            sizes[sizes.size - 1] += 1
        }
        var start = 0
        return sizes.map { size -> (start until start + size).also { start += size } }
    }
}

object ChatImages {
    /** 보내는 중인 묶음 칸에 쓸 작은 미리보기 JPEG (긴 변 360px). 못 만들면 null */
    fun thumbnail(bytes: ByteArray?, maxSide: Int = 360): ByteArray? {
        bytes ?: return null
        return runCatching {
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return null
            java.io.ByteArrayOutputStream().use { out ->
                bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, out)
                bitmap.recycle()
                out.toByteArray()
            }
        }.getOrNull()
    }
}
