package com.joonsby.travelmate.feature.trips.chat

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.core.network.ApiJson
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/**
 * 이모티콘(스티커) 목록 (iOS Stickers.swift). 서버의 /stickers/catalog.json 에서 모든 묶음을 한 번에 받는다.
 * - 기본: Microsoft Fluent Emoji 3D (HEIC). 사람 이모티콘은 피부색 5가지가 있다.
 * - 움직이는: Google Noto Emoji Animation (Lottie JSON) — Android 는 Lottie 의존성이 없어 이모지 글자로 보여 준다.
 * - 트래비: TravelMate 캐릭터 (HEIC)
 */
@Serializable
data class StickerCatalog(val packs: List<StickerPack> = emptyList())

@Serializable
data class StickerPack(
    val id: String,
    val title: String,
    /** 그림 형식: "heic"(없거나 모르면) 또는 "lottie" */
    val format: String? = null,
    /** 출처 표기 */
    val attribution: String? = null,
    val groups: List<StickerGroup> = emptyList(),
) {
    val stickerFormat: StickerFormat get() = StickerFormat.from(format)
}

/** 이모티콘 그림 형식: 멈춘 그림(HEIC) 또는 움직이는 그림(Lottie JSON) */
enum class StickerFormat(val fileExtension: String) {
    // 멈춘 그림은 HEIC 대신 같은 그림의 WebP 를 받는다 (Android 는 HEIC 의 투명 배경을 못 읽는다)
    Heic("webp"), Lottie("json");

    companion object {
        /** 모르는 형식은 멈춘 그림으로 본다. */
        fun from(value: String?) = if (value == "lottie") Lottie else Heic
    }
}

@Serializable
data class StickerGroup(val id: String, val title: String, val stickers: List<Sticker> = emptyList())

@Serializable
data class Sticker(
    /** "<묶음>/<이름>" — 그림은 /stickers/<id>.heic (움직이는 이모티콘은 .json) */
    val id: String,
    /** 같은 뜻의 이모지 글자 (그림을 받는 동안·목록 미리보기) */
    val glyph: String,
    val name: String? = null,
    /** 피부색 버전 (밝은 → 어두운 5가지). 사람 이모티콘에만 있다. */
    val tones: List<StickerTone>? = null,
) {
    val packId: String get() = id.substringBefore('/')

    /** 고른 피부색의 이모티콘. 0 = 기본, 1…5 = 밝은 → 어두운. 그 색이 없으면 기본 그림. */
    fun toned(tone: Int): Sticker {
        val list = tones
        if (tone > 0 && list != null && tone - 1 in list.indices) return Sticker(list[tone - 1].id, list[tone - 1].glyph, name)
        return Sticker(id, glyph, name)
    }
}

@Serializable
data class StickerTone(val id: String, val glyph: String)

/**
 * 이모티콘 목록, 최근 쓴 이모티콘, 고른 피부색 (iOS StickerLibrary.shared).
 * 목록은 앱이 켜져 있는 동안 한 번만 받는다. 최근·피부색은 SharedPreferences 에 남는다.
 */
object StickerLibrary {
    /** 피부색 이름 (0 기본 … 5 어두운) */
    val toneNames = listOf("기본", "밝은 피부색", "중간 밝은 피부색", "중간 피부색", "중간 어두운 피부색", "어두운 피부색")

    var catalog by mutableStateOf<StickerCatalog?>(null)
        private set
    var failed by mutableStateOf(false)
        private set
    var recent by mutableStateOf<List<Sticker>>(emptyList())
        private set
    /** 사람 이모티콘에 쓸 피부색 (0 기본, 1…5) */
    var tone by mutableStateOf(0)
        private set

    private var formats: Map<String, StickerFormat> = emptyMap()
    private var isLoading = false
    private var prefs: android.content.SharedPreferences? = null
    private const val PREFS = "tm_stickers"
    private const val RECENT_KEY = "TMRecentStickers"
    private const val TONE_KEY = "TMStickerTone"
    private const val RECENT_LIMIT = 24
    /** 목록을 받기 전에도 채팅의 이모티콘을 바로 그리도록 알고 있는 묶음의 형식 */
    private val knownFormats = mapOf("fluent" to StickerFormat.Heic, "noto" to StickerFormat.Lottie, "travi" to StickerFormat.Heic)

    /** 저장해 둔 최근 목록·피부색을 읽는다 (처음 한 번만). 화면이 알아서 부른다. */
    fun attach(context: Context) {
        if (prefs != null) return
        val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = preferences
        preferences.getString(RECENT_KEY, null)?.let { saved ->
            runCatching { ApiJson.decodeFromString(ListSerializer(Sticker.serializer()), saved) }.onSuccess { recent = it }
        }
        tone = preferences.getInt(TONE_KEY, 0).coerceIn(0, 5)
    }

    suspend fun load(store: ChatStore) {
        if (catalog != null || isLoading) return
        isLoading = true
        failed = false
        try {
            applyCatalog(ApiJson.decodeFromJsonElement(StickerCatalog.serializer(), store.stickerCatalog()))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        } finally {
            isLoading = false
        }
    }

    fun applyCatalog(value: StickerCatalog) {
        formats = value.packs.associate { it.id to it.stickerFormat }
        catalog = value
    }

    /** 이모티콘 그림 형식. 모르는 묶음이고 목록도 아직 없으면 null (받은 뒤 다시 그린다). */
    fun format(id: String): StickerFormat? {
        val pack = id.substringBefore('/')
        (formats[pack] ?: knownFormats[pack])?.let { return it }
        return if (catalog == null) null else StickerFormat.Heic
    }

    /** 보낸 이모티콘을 최근 목록 맨 앞에 둔다. */
    fun use(sticker: Sticker) {
        val plain = Sticker(sticker.id, sticker.glyph, sticker.name)
        recent = (listOf(plain) + recent.filterNot { it.id == plain.id }).take(RECENT_LIMIT)
        prefs?.edit()?.putString(RECENT_KEY, ApiJson.encodeToString(ListSerializer(Sticker.serializer()), recent))?.apply()
    }

    fun chooseTone(value: Int) {
        tone = value.coerceIn(0, 5)
        prefs?.edit()?.putInt(TONE_KEY, tone)?.apply()
    }

    /** 이모티콘 보내기: 최근 목록에 넣고 채팅방에 보낸다. (iOS: StickerLibrary.use + store.sendSticker) */
    fun send(store: ChatStore, stickerId: String, glyph: String, tripId: String, replyTo: ChatMessage? = null) {
        use(Sticker(stickerId, glyph))
        store.sendSticker(stickerId, glyph, tripId, replyTo)
    }

    /** 그림 파일 주소 (/stickers/<id>.webp, 움직이는 이모티콘은 .json) */
    fun fileUrl(store: ChatStore, id: String, format: StickerFormat): String? = store.absoluteUrl("/stickers/$id.${format.fileExtension}")
}

/** 움직이는 이모티콘을 어떻게 보여 줄지 */
sealed interface StickerMotion {
    /** 첫 장면에 멈춤 (이모티콘 창 격자) */
    data object Still : StickerMotion
    /** 계속 반복 (보내기 전 미리보기) */
    data object Loop : StickerMotion
    /** 몇 번 움직이고 멈춤 (채팅 메시지) */
    data class Play(val times: Int) : StickerMotion
}

/** 이모티콘 그림. 받는 동안이나 받지 못하면 같은 뜻의 이모지 글자를 보여 준다. */
@Composable
fun StickerImage(stickerId: String, store: ChatStore, modifier: Modifier = Modifier, size: Dp = 60.dp, glyph: String = "", motion: StickerMotion = StickerMotion.Still) {
    StickerLibrary.attach(LocalContext.current)
    val format = StickerLibrary.format(stickerId)
    val glyphSize = with(LocalDensity.current) { (size * 0.62f).toSp() }
    var loaded by remember(stickerId) { mutableStateOf(false) }
    if (format == null) LaunchedEffect(Unit) { StickerLibrary.load(store) }
    Box(
        modifier.size(size).semantics { contentDescription = "이모티콘 $glyph" },
        contentAlignment = Alignment.Center,
    ) {
        if (!loaded) Text(glyph, fontSize = glyphSize)
        if (format == StickerFormat.Heic) {
            val url = StickerLibrary.fileUrl(store, stickerId, format)
            if (url != null) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(size),
                    onState = { loaded = it is AsyncImagePainter.State.Success },
                )
            }
        } else if (format == StickerFormat.Lottie) {
            val url = StickerLibrary.fileUrl(store, stickerId, format)
            if (url != null) {
                val composition by com.airbnb.lottie.compose.rememberLottieComposition(com.airbnb.lottie.compose.LottieCompositionSpec.Url(url))
                if (composition != null) loaded = true
                val progress = when (motion) {
                    StickerMotion.Still -> { { 0f } }
                    StickerMotion.Loop -> com.airbnb.lottie.compose.animateLottieCompositionAsState(composition, iterations = com.airbnb.lottie.compose.LottieConstants.IterateForever).let { state -> { state.progress } }
                    is StickerMotion.Play -> com.airbnb.lottie.compose.animateLottieCompositionAsState(composition, iterations = motion.times).let { state -> { state.progress } }
                }
                com.airbnb.lottie.compose.LottieAnimation(composition, progress, Modifier.size(size))
            }
        }
    }
}

/** 채팅방의 이모티콘 메시지 (iOS: 120pt, 보내는 중이면 흐리게) */
@Composable
fun StickerBubble(message: ChatMessage, store: ChatStore, modifier: Modifier = Modifier, isSending: Boolean = false) {
    val stickerId = message.payload?.stickerId ?: return
    StickerImage(stickerId, store, modifier.alpha(if (isSending) 0.6f else 1f), size = 120.dp, glyph = message.body, motion = StickerMotion.Play(3))
}
