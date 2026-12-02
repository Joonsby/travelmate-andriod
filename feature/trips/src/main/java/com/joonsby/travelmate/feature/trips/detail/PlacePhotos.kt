package com.joonsby.travelmate.feature.trips.detail

import android.net.Uri
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.ItineraryItem
import com.joonsby.travelmate.core.model.PlacePhoto
import com.joonsby.travelmate.feature.trips.chat.PlacePhotoViewer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PlaceCoverHeight = 160.dp

internal fun PlacePhoto.thumbnailUrl(): String =
    Uri.parse(path).buildUpon().appendQueryParameter("w", "600").build().toString()

internal suspend fun prefetchPlacePhotos(context: Context, viewModel: TripDetailViewModel, items: List<ItineraryItem>) {
    delay(800)
    val pending = items.filter { it.hasCoordinate && viewModel.cachedPlacePhotos(viewModel.placePhotoKey(it)) == null }.iterator()
    coroutineScope {
        repeat(2) {
            launch {
                while (pending.hasNext()) {
                    val item = pending.next()
                    val first = try {
                        viewModel.placePhotos(item).firstOrNull()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                    if (first != null) {
                        SingletonImageLoader.get(context).execute(
                            ImageRequest.Builder(context).data(first.thumbnailUrl()).size(600).build(),
                        )
                    }
                }
            }
        }
    }
}

/** 장소 사진 가로 목록 (Google 사진은 촬영자 표기가 필수라 사진 아래에 함께 적는다) */
@Composable
fun PlacePhotoStrip(photos: List<PlacePhoto>, placeName: String) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        itemsIndexed(photos) { index, photo ->
            Column(Modifier.width(180.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                AsyncImage(
                    model = photo.thumbnailUrl(), contentDescription = "$placeName 사진 ${index + 1}", contentScale = ContentScale.Crop,
                    modifier = Modifier.size(180.dp, 120.dp).clip(RoundedCornerShape(TMRadius.sm)).background(TMTheme.colors.surfaceMuted),
                )
                photo.attribution?.let { Text("사진: $it", style = TMTheme.type.caption, color = TMTheme.colors.textSecondary, maxLines = 1) }
            }
        }
    }
}

@Composable
private fun PlaceCoverPhoto(photos: List<PlacePhoto>, placeName: String, visibleOnce: Boolean) {
    val first = photos.first()
    var showsGallery by remember(photos) { mutableStateOf(false) }
    val title = if (photos.size > 1) "$placeName 사진 ${photos.size}장 보기" else "$placeName 사진 크게 보기"
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            Modifier.fillMaxWidth().height(PlaceCoverHeight).clip(RoundedCornerShape(TMRadius.sm))
                .clickable(role = Role.Button, onClickLabel = title) { showsGallery = true },
        ) {
            if (visibleOnce) PlacePhotoImage(first.thumbnailUrl(), "$placeName 사진", ContentScale.Crop)
            if (photos.size > 1) {
                Text(
                    "${photos.size}장",
                    Modifier.align(Alignment.BottomEnd).padding(TMSpacing.xs).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 8.dp, vertical = 4.dp),
                    style = TMTheme.type.caption,
                    color = Color.White,
                )
            }
        }
        first.attribution?.let { Text("사진: $it", style = TMTheme.type.caption, color = TMTheme.colors.textSecondary, maxLines = 1) }
    }
    if (showsGallery) PlacePhotoViewer(photos, placeName) { showsGallery = false }
}

@Composable
private fun PlacePhotoImage(url: String, description: String, scale: ContentScale) {
    var loading by remember(url) { mutableStateOf(true) }
    var failed by remember(url) { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(TMTheme.colors.surfaceMuted), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = url, contentDescription = description, contentScale = scale, modifier = Modifier.matchParentSize(),
            onSuccess = { loading = false; failed = false },
            onError = { loading = false; failed = true },
        )
        if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        if (failed) Text("사진을 불러오지 못했어요.", style = TMTheme.type.caption, color = TMTheme.colors.textSecondary)
    }
}

/** 저장된 일정 장소의 실제 사진 (iOS ItineraryPlacePhotos). 받아 둔 사진이 있으면 바로 보여 준다. */
@Composable
fun ItineraryPlacePhotos(viewModel: TripDetailViewModel, item: ItineraryItem) {
    // 장소가 바뀌면 사진도 다시 받는다.
    val key = viewModel.placePhotoKey(item)
    var retry by remember(key) { mutableIntStateOf(0) }
    var hasBeenVisible by remember(key) { mutableStateOf(false) }
    var photos by remember(key) { mutableStateOf(viewModel.cachedPlacePhotos(key)) }
    var failed by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key, retry, hasBeenVisible) {
        if (!hasBeenVisible) return@LaunchedEffect
        if (photos != null && retry == 0) return@LaunchedEffect
        photos = null
        failed = false
        photos = try {
            viewModel.placePhotos(item)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
            emptyList()
        }
    }
    val list = photos
    Column(
        Modifier.onVisibilityChanged(minFractionVisible = 0.01f) { visible -> if (visible) hasBeenVisible = true },
        verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        when {
            list == null -> Box(
                Modifier.fillMaxWidth().height(PlaceCoverHeight).clip(RoundedCornerShape(TMRadius.sm)).background(TMTheme.colors.surfaceMuted),
                contentAlignment = Alignment.Center,
            ) {
                if (hasBeenVisible) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            }
            list.isNotEmpty() -> {
                PlaceCoverPhoto(list, item.placeName ?: item.title, hasBeenVisible)
                Text("장소·사진 Google 지도", style = TMTheme.type.caption, color = TMTheme.colors.textTertiary)
            }
            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (failed) "장소 사진을 불러오지 못했어요." else "등록된 장소 사진이 없어요.",
                    style = TMTheme.type.caption, color = TMTheme.colors.textTertiary,
                )
                if (failed) Text(
                    " 다시 시도", style = TMTheme.type.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = TMTheme.colors.brand,
                    modifier = Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) { retry += 1 }.padding(vertical = 6.dp),
                )
            }
        }
    }
}
