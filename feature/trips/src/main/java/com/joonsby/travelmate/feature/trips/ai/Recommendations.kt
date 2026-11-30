package com.joonsby.travelmate.feature.trips.ai

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.joonsby.travelmate.feature.trips.detail.imageVector
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.joonsby.travelmate.core.designsystem.CoverGradient
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.ItineraryItem
import com.joonsby.travelmate.core.model.PlaceRecommendation
import com.joonsby.travelmate.core.model.distanceText
import com.joonsby.travelmate.feature.trips.googleMapsUrl
import com.joonsby.travelmate.feature.trips.openUrl

/** 별점 색 (iOS 0xF5B301) */
internal val StarColor = Color(0xFFF5B301)

/** 장소를 구글 지도에서 여는 주소. Google 이 준 주소를 쓰고, 없으면 이름·주소·좌표로 찾는다. */
internal fun mapsUrl(place: PlaceRecommendation): String? =
    place.googleMapsUri ?: run {
        val lat = place.latitude ?: return null
        val lng = place.longitude ?: return null
        googleMapsUrl(place.name, place.address, lat, lng)
    }

/**
 * 일정 카드 아래쪽의 "AI 주변 추천" 줄 (iOS RecommendationTrigger). 누르면 추천 시트가 열린다.
 * AI 추천을 받아 둔 일정은 한 줄로 접어 두고, 누르면 사진·설명 카드를 펼쳐 옆으로 넘겨 본다.
 */
@Composable
fun RecommendationRow(
    ai: TripAI,
    item: ItineraryItem,
    accent: Color,
    onAdd: (PlaceRecommendation) -> Unit,
    onMap: () -> Unit,
    onOpenPlace: (PlaceRecommendation) -> Unit,
    onOpen: () -> Unit,
) {
    val state = ai.recommendations[item.id]
    val picks = if (state?.phase == TripAI.Nearby.Phase.Done) state.picks else emptyList()
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = TMTheme.colors.border.copy(alpha = 0.5f))
        if (picks.isEmpty()) {
            val title = when (state?.phase) {
                TripAI.Nearby.Phase.Searching -> "주변 장소를 찾는 중"
                TripAI.Nearby.Phase.Picking -> "AI가 주변 장소를 고르는 중"
                TripAI.Nearby.Phase.Nearby -> if (state.places.isNotEmpty()) "주변 장소 ${state.places.size}곳 보기" else "주변 할 만한 곳 보기"
                else -> "주변 할 만한 곳 보기"
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button, onClickLabel = "이 일정 주변의 명소·맛집·카페 보기", onClick = onOpen)
                    ,
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = accent, modifier = Modifier.size(16.dp))
                Text(title, style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = accent, maxLines = 1, modifier = Modifier.weight(1f))
                if (state?.isLoading == true) CircularProgressIndicator(Modifier.size(12.dp), color = accent, strokeWidth = 1.5.dp)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = accent, modifier = Modifier.size(18.dp))
            }
        } else {
            val expanded = ai.expandedPicks[item.id] == true
            val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
            val names = picks.take(2).joinToString(", ") { it.name } + if (picks.size > 2) " 외 ${picks.size - 2}곳" else ""
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .clickable(role = Role.Button, onClickLabel = if (expanded) "추천 카드를 접어요" else "추천 이유와 사진을 펼쳐 봐요") { ai.togglePicks(item.id) }
                    ,
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = accent, modifier = Modifier.size(16.dp))
                Text("AI 추천 ${picks.size}곳", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = accent)
                Text(
                    if (expanded) "" else "· $names", style = TMTheme.type.footnote.copy(fontWeight = FontWeight.Medium), color = TMTheme.colors.textSecondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Icon(Icons.Rounded.KeyboardArrowDown, null, tint = accent, modifier = Modifier.size(18.dp).rotate(rotation))
            }
            AnimatedVisibility(expanded) {
                Column(Modifier.padding(bottom = TMSpacing.xs), verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                    ) {
                        picks.forEach { place ->
                            PickPreviewCard(place, accent, ai.hasItem(place), { onAdd(place) }, Modifier.clickable { onOpenPlace(place) })
                        }
                        // 카드 끝: 주변 다른 장소까지 전체 보기
                        Column(
                            Modifier.width(110.dp).fillMaxHeight().clip(RoundedCornerShape(TMRadius.lg)).background(accent.copy(alpha = 0.08f))
                                .clickable(role = Role.Button, onClick = onOpen),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TMSpacing.xs, Alignment.CenterVertically),
                        ) {
                            Icon(Icons.Rounded.GridView, null, tint = accent)
                            Text("전체 보기", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.Bold), color = accent)
                            Text("주변 다른 장소까지", style = TMTheme.type.caption, color = TMTheme.colors.textSecondary)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.heightIn(min = 32.dp).clickable(role = Role.Button, onClick = onMap),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Map, null, tint = accent, modifier = Modifier.size(14.dp))
                            Text("지도로 보기", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = accent)
                        }
                        Box(Modifier.weight(1f))
                        Row(
                            Modifier.heightIn(min = 32.dp).clickable(role = Role.Button, onClick = onOpen),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("주변 다른 장소까지 전체 보기", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = accent, maxLines = 1)
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = accent, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

/** 일정 카드 아래 AI 추천 카드: 사진(촬영자 표기), 이름, 분류·평점·거리, AI 추천 이유, 일정에 추가 */
@Composable
internal fun PickPreviewCard(place: PlaceRecommendation, accent: Color, isAdded: Boolean, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(
        modifier.width(196.dp).clip(RoundedCornerShape(TMRadius.lg)).background(TMTheme.colors.surfaceMuted.copy(alpha = 0.6f)).padding(TMSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        PlaceThumbnail(place, Modifier.fillMaxWidth().height(80.dp), showsAttribution = true)
        Text(place.name, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.Bold), color = TMTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        PlaceMeta(place, showsCount = false)
        place.reason?.let { reason ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.AutoAwesome, "AI 추천 이유", tint = accent, modifier = Modifier.padding(top = 2.dp).size(12.dp))
                Text(reason, style = TMTheme.type.caption, color = TMTheme.colors.textPrimary, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
            if (isAdded) {
                Row(Modifier.weight(1f).heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = TMTheme.colors.success, modifier = Modifier.size(14.dp))
                    Text(" 일정에 있음", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.success)
                }
            } else {
                Box(
                    Modifier.weight(1f).heightIn(min = 36.dp).clip(RoundedCornerShape(TMRadius.sm)).background(accent.copy(alpha = 0.12f))
                        .clickable(role = Role.Button, onClick = onAdd),
                    contentAlignment = Alignment.Center,
                ) { Text("일정에 추가", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = accent) }
            }
            mapsUrl(place)?.let { url ->
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(TMRadius.sm)).background(TMTheme.colors.surface)
                        .border(1.dp, TMTheme.colors.border, RoundedCornerShape(TMRadius.sm))
                        .clickable(role = Role.Button, onClickLabel = "${place.name} Google 지도에서 보기") { context.openUrl(url) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Map, null, tint = accent, modifier = Modifier.size(16.dp)) }
            }
        }
    }
}

/**
 * 장소 사진 (iOS PlaceThumbnail). 사진이 없는 곳·불러오는 중·불러오지 못함을 구분해 보여 준다.
 * - 사진 없음: 이름으로 만든 색 + 분류 아이콘 + "사진 없음"
 * - 불러오는 중: 색 + 돌아가는 표시
 * - 불러오지 못함: 한 번 더 받아 보고, 그래도 안 되면 색 + 경고 아이콘 + "불러오지 못함"
 * Google 사진이면 촬영자를 사진 위에 적는다.
 */
@Composable
internal fun PlaceThumbnail(place: PlaceRecommendation, modifier: Modifier, showsAttribution: Boolean = false, large: Boolean = false) {
    Box(modifier.clip(RoundedCornerShape(TMRadius.sm)).background(CoverGradient.brush(place.name)), contentAlignment = Alignment.Center) {
        val photo = place.photo
        if (photo == null) {
            ThumbnailStatus(com.joonsby.travelmate.core.model.PlaceIcon.guess(place.category, place.name).imageVector, "사진 없음", large)
        } else {
            var attempt by remember(photo.path) { mutableIntStateOf(0) }
            coil3.compose.SubcomposeAsyncImage(
                model = coil3.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current).data(photo.path).memoryCacheKey(photo.path + attempt).build(),
                contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                loading = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.CircularProgressIndicator(Modifier.size(if (large) 28.dp else 16.dp), color = Color.White, strokeWidth = 2.dp)
                    }
                },
                error = {
                    // 한 번만 다시 받아 본다
                    LaunchedEffect(Unit) { if (attempt == 0) attempt = 1 }
                    if (attempt > 0) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ThumbnailStatus(Icons.Rounded.Warning, if (large) "사진을 불러오지 못했어요" else "불러오지 못함", large)
                    }
                },
            )
            if (showsAttribution) photo.attribution?.let {
                Text(
                    "사진: $it", style = TMTheme.type.caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium), color = Color.White, maxLines = 1,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ThumbnailStatus(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, large: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (large) 4.dp else 2.dp)) {
        Icon(icon, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(if (large) 32.dp else 18.dp))
        Text(text, style = TMTheme.type.caption.copy(fontSize = if (large) 12.sp else 9.sp, fontWeight = FontWeight.SemiBold), color = Color.White.copy(alpha = 0.9f), maxLines = 1)
    }
}

/** 분류 · ★평점 (리뷰 수) · 거리 */
@Composable
internal fun PlaceMeta(place: PlaceRecommendation, showsCount: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        val parts = mutableListOf<@Composable () -> Unit>()
        place.category?.let { parts += { Text(it, style = TMTheme.type.caption, color = TMTheme.colors.textSecondary, maxLines = 1) } }
        place.rating?.let { rating ->
            parts += {
                Icon(Icons.Rounded.Star, null, tint = StarColor, modifier = Modifier.size(12.dp))
                val count = if (showsCount) place.ratingCount?.let { " (%,d)".format(it) }.orEmpty() else ""
                Text("%.1f".format(rating) + count, style = TMTheme.type.caption, color = TMTheme.colors.textSecondary, maxLines = 1)
            }
        }
        place.distanceText()?.let { parts += { Text(it, style = TMTheme.type.caption, color = TMTheme.colors.textSecondary, maxLines = 1) } }
        parts.forEachIndexed { index, part ->
            if (index > 0) Text("·", style = TMTheme.type.caption, color = TMTheme.colors.textSecondary)
            part()
        }
    }
}

/** 지도 위치가 없는 일정의 카드 아래쪽: 장소를 넣으면 AI 주변 추천을 쓸 수 있다고 알려 주고 수정 화면으로 보낸다. */
@Composable
fun RecommendationPlaceHint(accent: Color, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = TMTheme.colors.border.copy(alpha = 0.5f))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp)
                .clickable(role = Role.Button, onClickLabel = "일정 수정 화면에서 장소 넣기", onClick = onClick)
                .padding(horizontal = TMSpacing.md),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = accent, modifier = Modifier.size(16.dp))
            Text("장소를 넣으면 주변 추천", style = TMTheme.type.footnote, color = TMTheme.colors.textTertiary, maxLines = 1, modifier = Modifier.weight(1f))
            Text("장소 넣기", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = accent)
        }
    }
}

/** "일정에 추가" (이미 일정에 있으면 표시만) */
@Composable
internal fun AddPlaceButton(isAdded: Boolean, accent: Color, onClick: () -> Unit) {
    if (isAdded) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp).clip(RoundedCornerShape(TMRadius.sm)).background(TMTheme.colors.success.copy(alpha = 0.1f)),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Rounded.Check, null, tint = TMTheme.colors.success, modifier = Modifier.size(16.dp))
            Text(" 일정에 있어요", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.success)
        }
    } else {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp).clip(RoundedCornerShape(TMRadius.sm)).background(accent.copy(alpha = 0.12f))
                .clickable(role = Role.Button, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Rounded.Add, null, tint = accent, modifier = Modifier.size(16.dp))
            Text(" 일정에 추가", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = accent)
        }
    }
}

/** 주변 장소 한 줄의 + 버튼 (이미 일정에 있으면 체크) */
@Composable
internal fun AddPlaceIcon(isAdded: Boolean, accent: Color, name: String, onClick: () -> Unit) {
    if (isAdded) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.CheckCircle, "일정에 있어요", tint = TMTheme.colors.success) }
    } else {
        Box(
            Modifier.size(44.dp).clickable(role = Role.Button, onClickLabel = "$name 일정에 추가", onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, null, tint = accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** 시트 안의 작은 섹션 제목 */
@Composable
internal fun SheetSectionTitle(title: String, detail: String?, badge: String?, accent: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        Text(title, style = TMTheme.type.headline, color = TMTheme.colors.textPrimary)
        detail?.let { Text(it, style = TMTheme.type.caption, color = TMTheme.colors.textTertiary) }
        Box(Modifier.weight(1f))
        badge?.let {
            Text(
                it, style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = accent, maxLines = 1,
                modifier = Modifier.widthIn(max = 200.dp).clip(CircleShape).background(accent.copy(alpha = 0.1f)).padding(horizontal = TMSpacing.xs, vertical = 3.dp),
            )
        }
    }
}
