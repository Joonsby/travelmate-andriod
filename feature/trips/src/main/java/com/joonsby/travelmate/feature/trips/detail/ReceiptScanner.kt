package com.joonsby.travelmate.feature.trips.detail

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizerOptionsInterface
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.joonsby.travelmate.core.model.ReceiptParser
import com.joonsby.travelmate.core.model.ReceiptReading
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** 사진에서 글자를 읽는다 (ML Kit, 기기 안에서 처리 — iOS ReceiptScanner 의 Vision 과 같은 역할) */
object ReceiptScanner {
    // 한국어(영문 포함) → 일본어 → 중국어 순. iOS 의 ko·en·ja·zh 와 같은 범위
    private val languages: List<() -> TextRecognizerOptionsInterface> = listOf(
        { KoreanTextRecognizerOptions.Builder().build() },
        { JapaneseTextRecognizerOptions.Builder().build() },
        { ChineseTextRecognizerOptions.Builder().build() },
    )

    suspend fun read(context: Context, uri: Uri): ReceiptReading {
        val image = runCatching { InputImage.fromFilePath(context, uri) }.getOrNull() ?: return ReceiptReading()
        // 금액·가게를 다 찾으면 멈추고, 아니면 가장 많이 찾은(같으면 글자가 많은) 결과를 쓴다
        var best: Pair<ReceiptReading, Int>? = null
        for (options in languages) {
            val lines = recognize(image, options())
            val reading = ReceiptParser.parse(lines)
            if (reading.amount != null && reading.merchant != null) return reading
            val chars = lines.sumOf { it.length }
            val current = best
            if (current == null || score(reading) > score(current.first) ||
                (score(reading) == score(current.first) && chars > current.second)
            ) best = reading to chars
        }
        return best?.first ?: ReceiptReading()
    }

    private fun score(reading: ReceiptReading): Int =
        listOf(reading.amount, reading.merchant, reading.date).count { it != null }

    private suspend fun recognize(image: InputImage, options: TextRecognizerOptionsInterface): List<String> {
        val recognizer = TextRecognition.getClient(options)
        return try {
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
    }
}
