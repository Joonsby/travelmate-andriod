package com.joonsby.travelmate.feature.trips.detail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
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
import com.joonsby.travelmate.feature.trips.DestinationCover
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

/** 방장이 한 화면에서 여행 표지를 고르고 표시할 부분을 맞춘다. */
@Composable
fun CoverSheet(trip: Trip, onDismiss: () -> Unit, onSaved: (TripDetail) -> Unit) {
    val repository = LocalTripsEnvironment.current.repository
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var chatOpen by remember { mutableStateOf(false) }
    var choice by remember(trip.id) { mutableStateOf<CoverChoice?>(trip.cover?.let { CoverChoice.Current(it.url) }) }
    val initialFocus = (trip.cover?.focusY ?: 0.5).toFloat()
    var focusY by remember(trip.id) { mutableFloatStateOf(initialFocus) }
    var busy by remember { mutableStateOf(false) }
    var loadingAlbum by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmsReset by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val enabled = !busy && !loadingAlbum
    val changed = choice != null && (choice !is CoverChoice.Current || focusY != initialFocus)

    fun pick(c: CoverChoice) {
        if (choice == c) return
        focusY = 0.5f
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
        loadingAlbum = true
        scope.launch {
            try {
                pick(CoverChoice.Album(shrinkToJpeg(context.applicationContext, uri)))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "사진을 읽지 못했어요. 다른 사진을 골라 주세요."
            } finally {
                loadingAlbum = false
            }
        }
    }

    TMSheet(onDismiss = onDismiss, dismissible = !busy) {
        Box(Modifier.fillMaxWidth()) {
            TMSheetHeader("표지 사진", leading = "취소" to { if (!busy) onDismiss() })
            if (trip.cover != null) {
                Box(Modifier.align(Alignment.CenterEnd)) {
                    IconButton(onClick = { menuOpen = true }, enabled = enabled) {
                        Icon(Icons.Rounded.MoreHoriz, "표지 옵션")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("기본 사진으로 되돌리기") }, onClick = {
                            menuOpen = false
                            confirmsReset = true
                        })
                    }
                }
            }
        }
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = TMSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
        ) {
            val selected = choice
            if (selected == null) {
                DestinationCover(trip.destination, Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(TMRadius.lg)))
            } else {
                AdjustFrame(selected.image, focusY, enabled) { focusY = it }
            }
            error?.let { TMBanner(TMBannerStyle.Error, it) }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.md)).background(TMTheme.colors.surface)) {
                CoverRow(Icons.Rounded.PhotoLibrary, "내 앨범에서 고르기", enabled = enabled) {
                    album.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                TMButton("추천 사진", { chatOpen = false }, Modifier.weight(1f), compact = true,
                    kind = if (chatOpen) TMButtonKind.Subtle else TMButtonKind.Secondary)
                TMButton("채팅방 사진", { chatOpen = true }, Modifier.weight(1f), compact = true,
                    kind = if (chatOpen) TMButtonKind.Secondary else TMButtonKind.Subtle)
            }
            if (chatOpen) {
                ChatPhotos(trip.id, (selected as? CoverChoice.Chat)?.fileId, enabled) {
                    pick(CoverChoice.Chat(it.fileId, it.url))
                }
            } else {
                CandidateGrid(trip.id, (selected as? CoverChoice.Place)?.name, enabled) {
                    pick(CoverChoice.Place(it.name, it.path))
                }
            }
        }
        TMButton("저장", ::save, Modifier.padding(horizontal = TMSpacing.screen, vertical = TMSpacing.sm).navigationBarsPadding(),
            enabled = enabled && changed, loading = busy)
    }
    if (confirmsReset) {
        AlertDialog(
            onDismissRequest = { confirmsReset = false },
            title = { Text("기본 사진으로 되돌릴까요?") },
            text = { Text("여행지의 기본 사진이 표지에 표시돼요.") },
            confirmButton = {
                TMTextButton("되돌리기", {
                    confirmsReset = false
                    run("기본 사진으로 바꾸지 못했어요.") {
                        repository.resetCover(trip.id)
                    }
                })
            },
            dismissButton = { TMTextButton("취소", { confirmsReset = false }) },
        )
    }
}

@Composable
private fun CoverRow(icon: ImageVector, title: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = TMTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = TMSpacing.md, vertical = TMSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Icon(icon, null, tint = colors.brand, modifier = Modifier.size(22.dp))
        Text(title, style = TMTheme.type.body, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
    }
}

/** 이 여행지의 Google 사진 (장소 기능이 꺼진 서버면 안 보인다) */
@Composable
private fun CandidateGrid(tripId: String, selectedName: String?, enabled: Boolean, onPick: (CoverCandidate) -> Unit) {
    val repository = LocalTripsEnvironment.current.repository
    var photos by remember { mutableStateOf<List<CoverCandidate>?>(null) }
    LaunchedEffect(tripId) {
        photos = try { repository.coverCandidates(tripId) } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }
    }
    val list = photos ?: return TMLoading(height = 120.dp)
    if (list.isEmpty()) {
        Text("추천 사진이 아직 없어요.", style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        Text("여행지 추천 사진", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textSecondary)
        ThumbGrid(list.map { it.path }, list.indexOfFirst { it.name == selectedName }, enabled) { onPick(list[it]) }
    }
}

@Composable
private fun ChatPhotos(tripId: String, selectedId: String?, enabled: Boolean, onPick: (CoverChatPhoto) -> Unit) {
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
    ThumbGrid(list.map { it.url }, list.indexOfFirst { it.fileId == selectedId }, enabled) { onPick(list[it]) }
    Spacer(Modifier.height(TMSpacing.md))
}

/** 3열 4:3 썸네일 */
@Composable
private fun ThumbGrid(urls: List<String>, selectedIndex: Int, enabled: Boolean, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        urls.chunked(3).forEachIndexed { row, chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                chunk.forEachIndexed { col, url ->
                    val index = row * 3 + col
                    Box(
                        modifier = Modifier.weight(1f).aspectRatio(4f / 3f).clip(RoundedCornerShape(TMRadius.sm)).background(TMTheme.colors.surfaceMuted)
                            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "이 사진으로") { onPick(index) },
                    ) {
                        AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                        if (index == selectedIndex) {
                            Icon(Icons.Rounded.CheckCircle, "선택한 사진", tint = TMTheme.colors.brand,
                                modifier = Modifier.align(Alignment.TopEnd).padding(TMSpacing.xs).clip(CircleShape).background(Color.White))
                        }
                    }
                }
                repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 끌어서 표지에 보일 부분을 맞춘다 (틀보다 넘치는 만큼만 움직인다) */
@Composable
private fun AdjustFrame(image: Any, focusY: Float, enabled: Boolean, onChange: (Float) -> Unit) {
    var frame by remember { mutableStateOf(IntSize.Zero) }
    var photo by remember(image) { mutableStateOf(IntSize.Zero) }
    val overflow = if (frame.width == 0 || photo.width == 0 || photo.height == 0) 0f else {
        val scale = max(frame.width.toFloat() / photo.width, frame.height.toFloat() / photo.height)
        max(0f, photo.height * scale - frame.height)
    }
    val currentFocus by rememberUpdatedState(focusY)
    val update by rememberUpdatedState(onChange)
    Box(
        Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(TMRadius.lg)).background(TMTheme.colors.surfaceMuted)
            .onSizeChanged { frame = it }
            .pointerInput(overflow, enabled) {
                if (enabled && overflow > 0f) {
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
