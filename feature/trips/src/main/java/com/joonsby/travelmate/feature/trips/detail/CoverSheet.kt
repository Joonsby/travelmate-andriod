package com.joonsby.travelmate.feature.trips.detail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMLoading
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.CoverCandidate
import com.joonsby.travelmate.core.model.CoverChatPhoto
import com.joonsby.travelmate.core.model.Trip
import com.joonsby.travelmate.core.model.TripDetail
import com.joonsby.travelmate.feature.trips.LocalTripsEnvironment
import com.joonsby.travelmate.feature.trips.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** 고른 사진: 어디서 왔는지에 따라 저장 요청이 다르다 */
private sealed interface CoverChoice {
    val image: Any
    data class Place(val name: String, override val image: String) : CoverChoice
    data class Chat(val fileId: String, override val image: String) : CoverChoice
    class Album(val jpeg: ByteArray) : CoverChoice { override val image: Any get() = jpeg }
    data class Current(override val image: String) : CoverChoice
}

/** 표지 사진 바꾸기 (방장만): 여행지 추천 사진 · 앨범 · 채팅방 사진 → 보일 부분 맞추기 */
@Composable
fun CoverSheet(trip: Trip, onDismiss: () -> Unit, onSaved: (TripDetail) -> Unit) {
    val repository = LocalTripsEnvironment.current.repository
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var chatOpen by remember { mutableStateOf(false) }
    var choice by remember { mutableStateOf<CoverChoice?>(null) }
    var focusY by remember { mutableFloatStateOf(0.5f) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun pick(c: CoverChoice) {
        focusY = if (c is CoverChoice.Current) (trip.cover?.focusY ?: 0.5).toFloat() else 0.5f
        error = null
        choice = c
    }

    fun run(fallback: String, request: suspend () -> TripDetail) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                onSaved(request())
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = userFacingMessage(e, fallback)
            } finally {
                busy = false
            }
        }
    }

    fun save() {
        val focus = (focusY * 1000).roundToInt() / 1000.0
        run("표지를 저장하지 못했어요.") {
            when (val c = choice) {
                is CoverChoice.Place -> repository.chooseCover(trip.id, focus, photoName = c.name)
                is CoverChoice.Chat -> repository.chooseCover(trip.id, focus, fileId = c.fileId)
                is CoverChoice.Album -> repository.uploadCover(trip.id, c.jpeg, focus)
                is CoverChoice.Current, null -> repository.chooseCover(trip.id, focus)
            }
        }
    }

    val album = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                pick(CoverChoice.Album(shrinkToJpeg(context.applicationContext, uri)))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "사진을 읽지 못했어요. 다른 사진을 골라 주세요."
            }
        }
    }

    TMSheet(onDismiss = onDismiss, dismissible = !busy) {
        // 하위 단계에서 뒤로 가기는 시트를 닫지 않고 앞 단계로
        BackHandler(choice != null || chatOpen) {
            if (choice != null) { choice = null; error = null } else chatOpen = false
        }
        val current = choice
        when {
            current != null -> {
                SubHeader("보일 부분 맞추기", onBack = { choice = null; error = null }, trailing = "저장" to ::save, trailingEnabled = !busy)
                Column(Modifier.padding(horizontal = TMSpacing.screen), verticalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
                    AdjustFrame(current.image, focusY) { focusY = it }
                    Text("여행 상세와 여행 목록 카드에 이 부분이 보여요.", style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary)
                    error?.let { TMBanner(TMBannerStyle.Error, it) }
                }
            }
            chatOpen -> {
                SubHeader("채팅방 사진", onBack = { chatOpen = false })
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = TMSpacing.screen).navigationBarsPadding()) {
                    ChatPhotos(trip.id) { pick(CoverChoice.Chat(it.fileId, it.url)) }
                }
            }
            else -> {
                TMSheetHeader("표지 사진", onClose = onDismiss)
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = TMSpacing.screen).navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
                ) {
                    CandidateGrid(trip.id) { pick(CoverChoice.Place(it.name, it.path)) }
                    error?.let { TMBanner(TMBannerStyle.Error, it) }
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.md)).background(TMTheme.colors.surface)) {
                        CoverRow(Icons.Rounded.PhotoLibrary, "앨범에서 고르기") {
                            album.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        HorizontalDivider(color = TMTheme.colors.border)
                        CoverRow(Icons.Rounded.Forum, "채팅방 사진에서 고르기") { chatOpen = true }
                        trip.cover?.let { cover ->
                            HorizontalDivider(color = TMTheme.colors.border)
                            CoverRow(Icons.Rounded.Visibility, "보이는 부분 다시 맞추기") { pick(CoverChoice.Current(cover.url)) }
                            HorizontalDivider(color = TMTheme.colors.border)
                            CoverRow(Icons.Rounded.Refresh, "기본 사진으로", muted = true, enabled = !busy) {
                                run("기본 사진으로 바꾸지 못했어요.") { repository.resetCover(trip.id) }
                            }
                        }
                    }
                    Spacer(Modifier.height(TMSpacing.md))
                }
            }
        }
    }
}

/** 하위 화면 위쪽: ‹ / 제목 / 오른쪽 버튼 */
@Composable
private fun SubHeader(title: String, onBack: () -> Unit, trailing: Pair<String, () -> Unit>? = null, trailingEnabled: Boolean = true) {
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = TMSpacing.xs)) {
        Box(
            Modifier.align(Alignment.CenterStart).size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "뒤로", onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "뒤로", tint = TMTheme.colors.textPrimary, modifier = Modifier.size(22.dp)) }
        Text(title, style = TMTheme.type.headline, color = TMTheme.colors.textPrimary, modifier = Modifier.align(Alignment.Center).semantics { heading() })
        trailing?.let { (text, action) -> TMTextButton(text, action, Modifier.align(Alignment.CenterEnd), enabled = trailingEnabled, bold = true) }
    }
}

@Composable
private fun CoverRow(icon: ImageVector, title: String, muted: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = TMTheme.colors
    val tint = if (muted) colors.textSecondary else colors.textPrimary
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = TMSpacing.md, vertical = TMSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Icon(icon, null, tint = if (muted) colors.textSecondary else colors.brand, modifier = Modifier.size(22.dp))
        Text(title, style = TMTheme.type.body, color = tint, modifier = Modifier.weight(1f))
        if (!muted) Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
    }
}

/** 이 여행지의 Google 사진 (장소 기능이 꺼진 서버면 안 보인다) */
@Composable
private fun CandidateGrid(tripId: String, onPick: (CoverCandidate) -> Unit) {
    val repository = LocalTripsEnvironment.current.repository
    var photos by remember { mutableStateOf<List<CoverCandidate>?>(null) }
    LaunchedEffect(tripId) {
        photos = try { repository.coverCandidates(tripId) } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }
    }
    val list = photos ?: return TMLoading(height = 120.dp)
    if (list.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        Text("여행지 추천 사진", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textSecondary)
        ThumbGrid(list.map { it.path }) { onPick(list[it]) }
    }
}

@Composable
private fun ChatPhotos(tripId: String, onPick: (CoverChatPhoto) -> Unit) {
    val repository = LocalTripsEnvironment.current.repository
    var photos by remember { mutableStateOf<List<CoverChatPhoto>?>(null) }
    LaunchedEffect(tripId) {
        photos = try { repository.coverChatPhotos(tripId) } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }
    }
    val list = photos ?: return TMLoading()
    if (list.isEmpty()) {
        Text("채팅방에 올라온 사진이 아직 없어요.", style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary, modifier = Modifier.padding(vertical = TMSpacing.lg))
        return
    }
    ThumbGrid(list.map { it.url }) { onPick(list[it]) }
    Spacer(Modifier.height(TMSpacing.md))
}

/** 3열 4:3 썸네일 */
@Composable
private fun ThumbGrid(urls: List<String>, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        urls.chunked(3).forEachIndexed { row, chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                chunk.forEachIndexed { col, url ->
                    AsyncImage(
                        model = url, contentDescription = "이 사진으로", contentScale = ContentScale.Crop,
                        modifier = Modifier.weight(1f).aspectRatio(4f / 3f).clip(RoundedCornerShape(TMRadius.sm)).background(TMTheme.colors.surfaceMuted)
                            .clickable(role = Role.Button) { onPick(row * 3 + col) },
                    )
                }
                repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 끌어서 표지에 보일 부분을 맞춘다 (틀보다 넘치는 만큼만 움직인다) */
@Composable
private fun AdjustFrame(image: Any, focusY: Float, onChange: (Float) -> Unit) {
    var frame by remember { mutableStateOf(IntSize.Zero) }
    var photo by remember(image) { mutableStateOf(IntSize.Zero) }
    val overflow = if (frame.width == 0 || photo.width == 0 || photo.height == 0) 0f else {
        val scale = max(frame.width.toFloat() / photo.width, frame.height.toFloat() / photo.height)
        max(0f, photo.height * scale - frame.height)
    }
    val currentFocus by rememberUpdatedState(focusY)
    val update by rememberUpdatedState(onChange)
    Box(
        Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(TMRadius.lg)).background(TMTheme.colors.surfaceMuted)
            .onSizeChanged { frame = it }
            .pointerInput(overflow) {
                if (overflow > 0f) {
                    var focus = currentFocus
                    detectVerticalDragGestures(onDragStart = { focus = currentFocus }) { pointer, dy ->
                        pointer.consume()
                        focus = (focus - dy / overflow).coerceIn(0f, 1f)
                        update(focus)
                    }
                }
            },
    ) {
        AsyncImage(
            model = image, contentDescription = null, contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0f, focusY * 2f - 1f),
            onSuccess = { photo = IntSize(it.result.image.width, it.result.image.height) },
            modifier = Modifier.fillMaxSize(),
        )
        Text(
            if (overflow > 0f) "위아래로 끌어서 맞추기" else "사진 전체가 표지에 보여요",
            style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = Color.White,
            modifier = Modifier.align(Alignment.BottomCenter).padding(TMSpacing.sm).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = TMSpacing.sm, vertical = 4.dp),
        )
    }
}

/** 긴 변 1600px JPEG(85) 로 줄인다 (서버 5MB 제한, 올리는 시간). 사진 방향은 ImageDecoder 가 맞춘다 */
private suspend fun shrinkToJpeg(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
    val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val longest = max(info.size.width, info.size.height)
        if (longest > 1600) {
            val scale = 1600f / longest
            decoder.setTargetSize(max(1, (info.size.width * scale).roundToInt()), max(1, (info.size.height * scale).roundToInt()))
        }
    }
    ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        bitmap.recycle()
        out.toByteArray()
    }
}
