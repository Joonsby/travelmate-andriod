package com.joonsby.travelmate.core.network

import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody
import okio.BufferedSink

/** 파일 올리기 본문. 보낸 비율(0~1)을 onProgress 로 알려 준다 (64KB 단위) */
class ProgressRequestBody(
    private val bytes: ByteArray,
    contentType: String,
    private val onProgress: ((Float) -> Unit)? = null,
) : RequestBody() {
    private val type = contentType.toMediaTypeOrNull()

    override fun contentType(): MediaType? = type
    override fun contentLength(): Long = bytes.size.toLong()

    override fun writeTo(sink: BufferedSink) {
        var offset = 0
        while (offset < bytes.size) {
            val count = minOf(CHUNK, bytes.size - offset)
            sink.write(bytes, offset, count)
            offset += count
            onProgress?.invoke(offset.toFloat() / bytes.size)
        }
    }

    private companion object {
        const val CHUNK = 64 * 1024
    }
}
