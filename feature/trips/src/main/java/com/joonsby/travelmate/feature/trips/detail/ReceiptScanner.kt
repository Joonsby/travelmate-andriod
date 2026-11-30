package com.joonsby.travelmate.feature.trips.detail

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.joonsby.travelmate.core.model.ReceiptParser
import com.joonsby.travelmate.core.model.ReceiptReading
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** 사진에서 글자를 읽는다 (ML Kit, 기기 안에서 처리 — iOS ReceiptScanner 의 Vision 과 같은 역할) */
object ReceiptScanner {
    suspend fun read(context: Context, uri: Uri): ReceiptReading {
        val image = runCatching { InputImage.fromFilePath(context, uri) }.getOrNull() ?: return ReceiptReading()
        val recognizer = TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        val lines = try {
            suspendCancellableCoroutine { continuation ->
                recognizer.process(image)
                    .addOnSuccessListener { text ->
                        // 위에서 아래 순서로
                        val result = text.textBlocks.flatMap { it.lines }
                            .sortedBy { it.boundingBox?.top ?: 0 }
                            .map { it.text }
                        continuation.resume(result)
                    }
                    .addOnFailureListener { continuation.resume(emptyList()) }
            }
        } finally {
            recognizer.close()
        }
        return ReceiptParser.parse(lines)
    }
}
