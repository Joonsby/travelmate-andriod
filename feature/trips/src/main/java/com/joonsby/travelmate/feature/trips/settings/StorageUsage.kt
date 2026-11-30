package com.joonsby.travelmate.feature.trips.settings

import android.content.Context
import coil3.SingletonImageLoader
import java.io.File
import java.util.Locale

/** 저장 공간: 받은 사진·파일 캐시 (iOS AppStorageUsage). Coil 디스크 캐시는 cacheDir/image_cache 안에 있다. */
internal object StorageUsage {
    /** 지금 캐시가 차지하는 크기 (바이트) */
    fun cacheBytes(context: Context): Long = folderBytes(context.cacheDir)

    /** 캐시를 지운다. 대화·설정은 그대로이고, 사진은 다시 볼 때 새로 받는다. */
    fun clearCaches(context: Context) {
        com.joonsby.travelmate.feature.trips.chat.LinkPreviewStore.clear()
        val loader = SingletonImageLoader.get(context)
        loader.memoryCache?.clear()
        val coilDir = loader.diskCache?.directory?.toFile()
        loader.diskCache?.clear()
        // Coil 이 열어 둔 디스크 캐시 폴더는 clear() 로 비우고, 나머지만 직접 지운다.
        context.cacheDir.listFiles()?.forEach { file ->
            if (coilDir != null && file.canonicalPath == coilDir.canonicalPath) return@forEach
            runCatching { file.deleteRecursively() }
        }
    }

    private fun folderBytes(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { runCatching { it.length() }.getOrDefault(0L) }

    /** iOS ByteCountFormatter(.file) 처럼 1000 단위로 보여 준다: "12.3 MB" */
    fun format(bytes: Long): String {
        if (bytes < 1000) return if (bytes == 0L) "0 KB" else "$bytes bytes"
        val units = listOf("KB", "MB", "GB", "TB")
        var value = bytes / 1000.0
        var index = 0
        while (value >= 1000 && index < units.lastIndex) {
            value /= 1000
            index++
        }
        val text = if (value >= 100 || index == 0) String.format(Locale.US, "%.0f", value) else String.format(Locale.US, "%.1f", value)
        return "$text ${units[index]}"
    }
}
