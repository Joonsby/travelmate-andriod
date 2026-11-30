package com.joonsby.travelmate.feature.trips.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/** 링크 미리보기 정보: 페이지 제목과 대표 이미지 주소. 한 번 불러온 것은 앱이 켜져 있는 동안 기억한다. (iOS LinkPreviewStore) */
object LinkPreviewStore {
    data class Preview(val title: String?, val imageUrl: String?)

    private val cache = java.util.concurrent.ConcurrentHashMap<String, Preview>()

    fun clear() = cache.clear()

    fun cached(url: String): Preview? = cache[url]

    suspend fun preview(url: String): Preview? {
        cache[url]?.let { return it }
        val preview = withContext(Dispatchers.IO) { runCatching { fetch(url) }.getOrNull() } ?: return null
        cache[url] = preview
        return preview
    }

    private fun fetch(url: String): Preview? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 6_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 (KHTML, like Gecko) Mobile Safari/537.36")
            setRequestProperty("Accept", "text/html,application/xhtml+xml")
        }
        try {
            if (connection.responseCode !in 200..299) return null
            val type = connection.contentType.orEmpty()
            if (!type.contains("html", ignoreCase = true)) return null
            // 머리 부분만 읽는다 (최대 512KB)
            val bytes = connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (out.size() < 512 * 1024) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    if (out.toString(Charsets.ISO_8859_1.name()).contains("</head>", ignoreCase = true)) break
                }
                out.toByteArray()
            }
            val charset = Regex("charset=([\\w-]+)", RegexOption.IGNORE_CASE).find(type)?.groupValues?.get(1)
                ?: Regex("<meta[^>]+charset=[\"']?([\\w-]+)", RegexOption.IGNORE_CASE).find(String(bytes, Charsets.ISO_8859_1))?.groupValues?.get(1)
            val html = runCatching { String(bytes, charset(charset ?: "UTF-8")) }.getOrElse { String(bytes, Charsets.UTF_8) }
            val title = meta(html, "og:title") ?: meta(html, "twitter:title")
                ?: Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)?.let(::decode)?.trim()
            val image = (meta(html, "og:image") ?: meta(html, "twitter:image"))?.let { runCatching { URI(connection.url.toString()).resolve(it).toString() }.getOrNull() }
            return Preview(title?.takeIf { it.isNotBlank() }, image?.takeIf { it.startsWith("http") })
        } finally {
            connection.disconnect()
        }
    }

    private fun meta(html: String, key: String): String? {
        val tags = Regex("<meta\\s[^>]*>", RegexOption.IGNORE_CASE).findAll(html)
        for (tag in tags) {
            val text = tag.value
            val name = Regex("(?:property|name)\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)
            if (!name.equals(key, ignoreCase = true)) continue
            val content = Regex("content\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)
            if (!content.isNullOrBlank()) return decode(content).trim()
        }
        return null
    }

    private fun decode(text: String): String = text
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#x27;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
        .replace(Regex("&#(\\d+);")) { it.groupValues[1].toIntOrNull()?.let { code -> String(Character.toChars(code)) } ?: it.value }
}

/** 링크 미리보기 카드 (제목·사이트·대표 이미지). 누르면 링크를 연다. (iOS LinkPreviewCard) */
@Composable
fun LinkPreviewCard(url: String, modifier: Modifier = Modifier, fillWidth: Boolean = false) {
    val colors = TMTheme.colors
    val uriHandler = LocalUriHandler.current
    var preview by remember(url) { mutableStateOf(LinkPreviewStore.cached(url)) }
    LaunchedEffect(url) { if (preview == null) preview = LinkPreviewStore.preview(url) }
    val host = remember(url) { runCatching { URI(url).host }.getOrNull() ?: url }
    val shape = RoundedCornerShape(14.dp)
    val width = if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(240.dp)
    Column(
        modifier.then(width).clip(shape).background(colors.surface).border(1.dp, colors.border.copy(alpha = 0.7f), shape)
            .clickable(role = Role.Button, onClickLabel = "링크 열기") { runCatching { uriHandler.openUri(url) } }
            .semantics { contentDescription = "링크 ${preview?.title ?: url}" },
    ) {
        preview?.imageUrl?.let { image ->
            coil3.compose.AsyncImage(image, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(120.dp))
        }
        Column(Modifier.fillMaxWidth().padding(TMSpacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                preview?.title ?: host, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(host, style = TMTheme.type.caption, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
