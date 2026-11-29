package com.joonsby.travelmate.feature.trips.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.ItineraryItem
import com.joonsby.travelmate.core.model.PlacePhoto
import kotlinx.coroutines.CancellationException

/** 장소 사진 가로 목록 (Google 사진은 촬영자 표기가 필수라 사진 아래에 함께 적는다) */
@Composable
fun PlacePhotoStrip(photos: List<PlacePhoto>, placeName: String) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        photos.forEachIndexed { index, photo ->
            Column(Modifier.width(180.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                AsyncImage(
                    model = photo.path, contentDescription = "$placeName 사진 ${index + 1}", contentScale = ContentScale.Crop,
                    modifier = Modifier.size(180.dp, 120.dp).clip(RoundedCornerShape(TMRadius.sm)).background(TMTheme.colors.surfaceMuted),
                )
                photo.attribution?.let { Text("사진: $it", style = TMTheme.type.caption, color = TMTheme.colors.textSecondary, maxLines = 1) }
            }
        }
    }
}

/** 저장된 일정 장소의 실제 사진 (iOS ItineraryPlacePhotos). 받아 둔 사진이 있으면 바로 보여 준다. */
@Composable
fun ItineraryPlacePhotos(viewModel: TripDetailViewModel, item: ItineraryItem) {
    // 장소가 바뀌면 사진도 다시 받는다.
    val key = "${item.id}|${item.placeName.orEmpty()}|${item.latitude}|${item.longitude}"
    var retry by remember { mutableIntStateOf(0) }
    var photos by remember(key) { mutableStateOf(viewModel.cachedPlacePhotos(key)) }
    var failed by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key, retry) {
        if (photos != null && retry == 0) return@LaunchedEffect
        photos = null
        failed = false
        photos = try {
            viewModel.placePhotos(item).also { viewModel.storePlacePhotos(key, it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
            emptyList()
        }
    }
    val list = photos
    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        when {
            list == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                CircularProgressIndicator(Modifier.size(14.dp), color = TMTheme.colors.textTertiary, strokeWidth = 1.5.dp)
                Text("장소 사진을 불러오는 중…", style = TMTheme.type.caption, color = TMTheme.colors.textTertiary)
            }
            list.isNotEmpty() -> {
                PlacePhotoStrip(list, item.placeName ?: item.title)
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
