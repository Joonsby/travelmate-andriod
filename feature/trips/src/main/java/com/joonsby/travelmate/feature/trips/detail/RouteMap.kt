package com.joonsby.travelmate.feature.trips.detail

import android.content.Context
import com.google.android.gms.maps.MapsInitializer

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.PointOfInterest
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMLoading
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSectionHeader
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.model.PlaceInfo
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.feature.trips.StatusBarIcons
import com.joonsby.travelmate.feature.trips.LocalTripsEnvironment
import com.joonsby.travelmate.feature.trips.RouteNumberBadge
import com.joonsby.travelmate.feature.trips.RoutePalette
import com.joonsby.travelmate.feature.trips.googleDirectionsUrl
import com.joonsby.travelmate.feature.trips.googleMapsUrl
import com.joonsby.travelmate.feature.trips.openUrl
import kotlin.math.roundToInt
import com.google.android.gms.maps.model.LatLng as MapLatLng

/** 첫 여행 상세를 열기 전에 지도 SDK 초기화를 시작한다. */
fun warmTravelMaps(context: Context) {
    MapsInitializer.initialize(context.applicationContext)
}

/** 작은 지도는 일정 핀만 보이게 주변 장소·대중교통 아이콘을 끈다. */
private const val QUIET_STYLE = """[{"featureType":"poi","stylers":[{"visibility":"off"}]},
 {"featureType":"transit","elementType":"labels.icon","stylers":[{"visibility":"off"}]}]"""

/** 같은 날 지점 사이 직선거리 합 (미터) */
fun List<RouteStop>.straightLineDistance(): Double = zipWithNext().sumOf { (a, b) ->
    if (a.dayIndex != b.dayIndex) 0.0 else {
        val result = FloatArray(1)
        android.location.Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, result)
        result[0].toDouble()
    }
}

/** "장소 3곳 · 직선거리 약 4.2km" */
fun routeSummary(stops: List<RouteStop>): String {
    val distance = stops.straightLineDistance()
    val text = if (distance < 1000) "${distance.roundToInt()}m" else "%.1fkm".format(distance / 1000)
    return if (stops.size > 1) "장소 ${stops.size}곳 · 직선거리 약 $text" else "장소 ${stops.size}곳"
}

/** 일정 탭 위쪽의 동선 카드: 날짜 선택, 지도, 장소 수·거리, 크게 보기 */
@Composable
fun RouteMapCard(viewModel: TripDetailViewModel, selectedDay: String?, onSelectDay: (String?) -> Unit) {
    var fullScreen by remember { mutableStateOf(false) }
    val stops = viewModel.routeStops(selectedDay)
    val allStops = viewModel.routeStops()
    Column(Modifier.tmCard(), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TMSectionHeader("여행 동선", Modifier.weight(1f))
            TMButton("크게 보기", { fullScreen = true }, kind = TMButtonKind.Subtle, icon = Icons.Rounded.OpenInFull, fullWidth = false, compact = true, enabled = allStops.isNotEmpty())
        }
        DayChips(viewModel, selectedDay, onSelectDay)
        Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(TMRadius.lg))) {
            if (stops.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().background(TMTheme.colors.surfaceMuted),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.Map, null, tint = TMTheme.colors.brand, modifier = Modifier.size(30.dp))
                    Text(
                        if (allStops.isEmpty()) "일정에 장소를 추가하면\n지도에 동선이 그려져요" else "이 날은 장소가 있는 일정이 없어요",
                        style = TMTheme.type.subheadline, color = TMTheme.colors.textSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            } else {
                // 스크롤 중에 지도가 끌려 움직이지 않도록 고정하고, 누르면 크게 보기로 연다.
                RouteMap(stops, interactive = false)
                Box(Modifier.fillMaxSize().clickable(onClickLabel = "여행 동선 지도 크게 보기") { fullScreen = true })
            }
        }
        if (stops.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
                Icon(Icons.Rounded.Route, null, tint = TMTheme.colors.textSecondary, modifier = Modifier.size(16.dp))
                Text(routeSummary(stops), style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary)
            }
        }
    }
    if (fullScreen) FullScreenRouteMap(viewModel, selectedDay, onSelectDay) { fullScreen = false }
}

/** 전체 / 1일차 / 2일차 … */
@Composable
private fun DayChips(viewModel: TripDetailViewModel, selectedDay: String?, onSelect: (String?) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        DayChip("전체", null, selectedDay == null) { onSelect(null) }
        viewModel.days.forEachIndexed { index, day ->
            DayChip("${index + 1}일차", RoutePalette.color(index), selectedDay == day) { onSelect(day) }
        }
    }
}

@Composable
/** color 가 null 이면 '전체': 날짜 색 점 세 개를 겹친다. 고른 칩의 점에는 흰 테두리를 둘러 어떤 색이든 보이게 한다. */
private fun DayChip(title: String, color: Color?, isSelected: Boolean, onClick: () -> Unit) {
    val colors = TMTheme.colors
    Row(
        Modifier.heightIn(min = 32.dp).clip(CircleShape).background(if (isSelected) colors.ink else colors.surfaceMuted)
            .clickable(role = Role.Tab, onClick = onClick).semantics { selected = isSelected }.padding(horizontal = TMSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxs),
    ) {
        if (color != null) DayDot(color, isSelected)
        else Row(horizontalArrangement = Arrangement.spacedBy((-3).dp)) { repeat(3) { DayDot(RoutePalette.color(it), isSelected) } }
        Text(title, style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = if (isSelected) colors.onBrand else colors.textPrimary)
    }
}

@Composable
private fun DayDot(color: Color, isSelected: Boolean) {
    Box(
        Modifier.size(9.dp).clip(CircleShape).background(color)
            .then(if (isSelected) Modifier.border(1.2.dp, Color.White, CircleShape) else Modifier),
    )
}

/**
 * 동선 지도: 번호 핀과 같은 날 지점을 잇는 날짜 색 점선.
 * interactive 가 false 면 끌거나 확대할 수 없는 작은 지도. focused 가 있으면 그 지점으로 확대한다.
 */
@Composable
fun RouteMap(
    stops: List<RouteStop>,
    interactive: Boolean,
    modifier: Modifier = Modifier,
    focusedStopId: String? = null,
    focusedPoint: MapLatLng? = null,
    bottomPadding: androidx.compose.ui.unit.Dp = 0.dp,
    onSelectStop: (RouteStop) -> Unit = {},
    onSelectPlace: (PointOfInterest) -> Unit = {},
) {
    if (!LocalTripsEnvironment.current.config.mapsEnabled) {
        MapUnavailable(modifier, LocalTripsEnvironment.current.config.showsDeveloperHints)
        return
    }
    val density = LocalDensity.current
    val camera = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(MapLatLng(stops.first().latitude, stops.first().longitude), 12f) }
    var loaded by remember { mutableStateOf(false) }
    val framingKey = stops.joinToString { it.id } + "#" + (focusedStopId ?: "") + "#" + focusedPoint
    LaunchedEffect(framingKey, loaded) {
        if (!loaded || stops.isEmpty()) return@LaunchedEffect
        val focus = stops.firstOrNull { it.id == focusedStopId }?.let { MapLatLng(it.latitude, it.longitude) } ?: focusedPoint
        val update = when {
            focus != null -> CameraUpdateFactory.newLatLngZoom(focus, 15f)
            stops.size == 1 -> CameraUpdateFactory.newLatLngZoom(MapLatLng(stops[0].latitude, stops[0].longitude), 14f)
            else -> {
                val bounds = LatLngBounds.builder().apply { stops.forEach { include(MapLatLng(it.latitude, it.longitude)) } }.build()
                CameraUpdateFactory.newLatLngBounds(bounds, with(density) { 48.dp.roundToPx() })
            }
        }
        runCatching { if (interactive) camera.animate(update, 400) else camera.move(update) }
    }
    val style = remember(interactive) { if (interactive) null else MapStyleOptions(QUIET_STYLE) }
    GoogleMap(
        modifier = modifier.fillMaxSize().semantics {
            contentDescription = if (stops.isEmpty()) "지도에 표시할 장소가 없어요"
            else "여행 동선 지도: " + stops.joinToString { "${it.number}번 ${it.item.placeName ?: it.item.title}" }
        },
        cameraPositionState = camera,
        properties = MapProperties(mapStyleOptions = style, isIndoorEnabled = false),
        uiSettings = MapUiSettings(
            compassEnabled = false, indoorLevelPickerEnabled = false, mapToolbarEnabled = false, myLocationButtonEnabled = false,
            rotationGesturesEnabled = false, tiltGesturesEnabled = false, zoomControlsEnabled = false,
            scrollGesturesEnabled = interactive, zoomGesturesEnabled = interactive,
        ),
        contentPadding = PaddingValues(bottom = bottomPadding),
        onMapLoaded = { loaded = true },
        onPOIClick = { if (interactive) onSelectPlace(it) },
    ) {
        stops.groupBy { it.dayIndex }.forEach { (dayIndex, dayStops) ->
            if (dayStops.size > 1) {
                Polyline(
                    points = dayStops.map { MapLatLng(it.latitude, it.longitude) },
                    color = RoutePalette.color(dayIndex),
                    width = with(density) { 3.dp.toPx() },
                    pattern = listOf(Dash(with(density) { 6.dp.toPx() }), Gap(with(density) { 6.dp.toPx() })),
                    zIndex = 0f,
                )
            }
        }
        stops.forEach { stop ->
            val focused = stop.id == focusedStopId
            val color = RoutePalette.color(stop.dayIndex)
            MarkerComposable(
                stop.id, focused, color,
                state = rememberUpdatedMarkerState(MapLatLng(stop.latitude, stop.longitude)),
                anchor = androidx.compose.ui.geometry.Offset(0.5f, 0.5f),
                zIndex = if (focused) 2f else 1f,
                title = "${stop.number}번 ${stop.item.placeName ?: stop.item.title}",
                onClick = {
                    onSelectStop(stop)
                    true
                },
            ) {
                Box(Modifier.padding(if (focused) 6.dp else 3.dp)) {
                    RouteNumberBadge(stop.number, color, if (focused) 38.dp else 28.dp)
                }
            }
        }
    }
}

/** 구글 지도 키가 없을 때 지도 자리 */
@Composable
private fun MapUnavailable(modifier: Modifier, showsHint: Boolean) {
    Column(modifier.fillMaxSize().background(TMTheme.colors.surfaceMuted).padding(TMSpacing.md), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.Map, null, tint = TMTheme.colors.textTertiary, modifier = Modifier.size(30.dp))
        Text("지도를 불러올 수 없어요", style = TMTheme.type.subheadline, color = TMTheme.colors.textSecondary)
        if (showsHint) {
            Text(
                "local.properties 의 travelmate.mapsApiKey 에 구글 지도 Android 키를 넣어 주세요",
                style = TMTheme.type.caption, color = TMTheme.colors.textTertiary, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** 크게 보기: 화면 전체 지도 + 날짜 선택 + 아래쪽 장소 카드 줄 */
@Composable
private fun FullScreenRouteMap(viewModel: TripDetailViewModel, selectedDay: String?, onSelectDay: (String?) -> Unit, onDismiss: () -> Unit) {
    var focusedStopId by remember { mutableStateOf<String?>(null) }
    var focusedPlace by remember { mutableStateOf<PointOfInterest?>(null) }
    var infoStop by remember { mutableStateOf<RouteStop?>(null) }
    var infoPlace by remember { mutableStateOf<PointOfInterest?>(null) }
    var cardsHeight by remember { mutableIntStateOf(0) }
    val stops = viewModel.routeStops(selectedDay)
    LaunchedEffect(selectedDay) {
        focusedStopId = null
        focusedPlace = null
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        StatusBarIcons(dark = !TMTheme.colors.isDark)
        Column(Modifier.fillMaxSize().background(TMTheme.colors.background)) {
            TMTopBar("여행 동선", onBack = null) { TMTextButton("완료", onDismiss, bold = true) }
            DayChips(viewModel, selectedDay, onSelectDay, Modifier.padding(horizontal = TMSpacing.screen, vertical = TMSpacing.xs))
            Box(Modifier.weight(1f)) {
                if (stops.isNotEmpty()) {
                    RouteMap(
                        stops, interactive = true,
                        focusedStopId = focusedStopId,
                        focusedPoint = focusedPlace?.latLng,
                        bottomPadding = with(LocalDensity.current) { cardsHeight.toDp() },
                        onSelectStop = {
                            focusedPlace = null
                            focusedStopId = it.id
                            infoStop = it
                        },
                        onSelectPlace = {
                            focusedStopId = null
                            focusedPlace = it
                            infoPlace = it
                        },
                    )
                    Row(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                            .onSizeChanged { cardsHeight = it.height }
                            .horizontalScroll(rememberScrollState()).padding(horizontal = TMSpacing.screen, vertical = TMSpacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
                    ) {
                        stops.forEach { stop ->
                            val isFocused = stop.id == focusedStopId
                            val color = RoutePalette.color(stop.dayIndex)
                            Row(
                                Modifier.widthIn(max = 260.dp).tmShadow(RoundedCornerShape(TMRadius.md)).clip(RoundedCornerShape(TMRadius.md))
                                    .background(TMTheme.colors.surface)
                                    .border(2.dp, if (isFocused) color else Color.Transparent, RoundedCornerShape(TMRadius.md))
                                    .clickable(onClickLabel = if (isFocused) "전체 동선으로 돌아갑니다" else "지도에서 이 장소로 이동합니다") {
                                        // 같은 카드를 다시 누르면 전체 동선으로 돌아간다.
                                        focusedPlace = null
                                        focusedStopId = if (isFocused) null else stop.id
                                    }
                                    .padding(TMSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
                            ) {
                                RouteNumberBadge(stop.number, color, 24.dp)
                                Column {
                                    Text(stop.item.title, style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textPrimary, maxLines = 1)
                                    Text(
                                        "${stop.dayIndex + 1}일차 ${stop.item.startTime.orEmpty()} · ${stop.item.placeName.orEmpty()}",
                                        style = TMTheme.type.caption, color = TMTheme.colors.textSecondary, maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("이 날은 장소가 있는 일정이 없어요", style = TMTheme.type.subheadline, color = TMTheme.colors.textSecondary)
                    }
                }
            }
        }
        infoStop?.let { RouteStopInfoSheet(viewModel, it) { infoStop = null } }
        infoPlace?.let { MapPlaceInfoSheet(it) { infoPlace = null } }
    }
}

/** 지도에서 누른 일정 장소: 날짜·시간, 장소 이름·주소, 메모, 길찾기·구글 지도 */
@Composable
private fun RouteStopInfoSheet(viewModel: TripDetailViewModel, stop: RouteStop, onDismiss: () -> Unit) {
    val item = stop.item
    val color = RoutePalette.color(stop.dayIndex)
    val context = LocalContext.current
    TMSheet(onDismiss = onDismiss) {
        TMSheetHeader("장소 정보", trailing = "닫기" to onDismiss)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(TMSpacing.screen), verticalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                RouteNumberBadge(stop.number, color, 34.dp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "${stop.dayIndex + 1}일차 · ${TripDates.dayLabel(item.dayDate)} · ${item.startTime ?: "시간 미정"}",
                        style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = color,
                    )
                    Text(item.title, style = TMTheme.type.titleSmall, color = TMTheme.colors.textPrimary)
                }
            }
            if (item.placeName != null || item.address != null) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    item.placeName?.let { IconLine(Icons.Rounded.Place, it, bold = true) }
                    item.address?.let { Text(it, style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary) }
                }
            }
            item.memo?.takeIf { it.isNotEmpty() }?.let {
                Text(
                    it, style = TMTheme.type.subheadline, color = TMTheme.colors.textSecondary,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.sm)).background(TMTheme.colors.surfaceMuted).padding(TMSpacing.sm),
                )
            }
            if (item.hasCoordinate) ItineraryPlacePhotos(viewModel, item)
            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                TMButton("길찾기", { context.openUrl(googleDirectionsUrl(stop.latitude, stop.longitude)) }, Modifier.weight(1f), icon = Icons.Rounded.Directions)
                TMButton(
                    "구글 지도", { context.openUrl(googleMapsUrl(item.placeName ?: item.title, item.address, stop.latitude, stop.longitude)) },
                    Modifier.weight(1f), kind = TMButtonKind.Secondary, icon = Icons.Rounded.Map,
                )
            }
        }
    }
}

/** 지도에 원래 있는 장소(식당·명소 등): 종류·평점·영업 중, 주소, 전화, 영업시간, 길찾기·구글 지도 */
@Composable
private fun MapPlaceInfoSheet(place: PointOfInterest, onDismiss: () -> Unit) {
    val places = LocalTripsEnvironment.current.places
    val context = LocalContext.current
    var info by remember { mutableStateOf<PlaceInfo?>(null) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var hoursOpen by remember { mutableStateOf(false) }
    val name = place.name.replace("\n", " ")
    LaunchedEffect(retry) {
        failed = false
        runCatching { places.details(place.placeId, null, full = true) }.onSuccess { info = it }.onFailure { failed = true }
    }
    TMSheet(onDismiss = onDismiss) {
        TMSheetHeader("장소 정보", trailing = "닫기" to onDismiss)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(TMSpacing.screen), verticalArrangement = Arrangement.spacedBy(TMSpacing.md)) {
            Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
                Text(info?.name ?: name, style = TMTheme.type.titleSmall, color = TMTheme.colors.textPrimary)
                info?.let { summary(it) }?.let { Text(it, style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary) }
            }
            val current = info
            when {
                current != null -> {
                    current.address?.let { IconLine(Icons.Rounded.Place, it) }
                    current.phone?.let { phone ->
                        Row(
                            Modifier.clickable { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.filter(Char::isDigit)))) } },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
                        ) {
                            Icon(Icons.Rounded.Phone, null, tint = TMTheme.colors.brand, modifier = Modifier.size(18.dp))
                            Text(phone, style = TMTheme.type.subheadline, color = TMTheme.colors.brand)
                        }
                    }
                    current.openingHours?.takeIf { it.isNotEmpty() }?.let { hours ->
                        Row(Modifier.fillMaxWidth().clickable { hoursOpen = !hoursOpen }, verticalAlignment = Alignment.CenterVertically) {
                            Text("영업시간", style = TMTheme.type.subheadline, color = TMTheme.colors.textPrimary, modifier = Modifier.weight(1f))
                            Icon(if (hoursOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = TMTheme.colors.textTertiary)
                        }
                        if (hoursOpen) Column { hours.forEach { Text(it, style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary) } }
                    }
                    // 사진 (Google 장소 사진 · 촬영자 표기)
                    current.photos?.takeIf { it.isNotEmpty() }?.let { photos ->
                        PlacePhotoStrip(photos.map { it.copy(path = places.absoluteUrl(it.path) ?: it.path) }, current.name)
                    }
                }
                failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("장소 정보를 불러오지 못했어요.", style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary)
                    TMTextButton("다시 시도", { retry++ }, bold = true)
                }
                else -> TMLoading("장소 정보를 불러오는 중…", height = 60.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                TMButton("길찾기", { context.openUrl(googleDirectionsUrl(place.latLng.latitude, place.latLng.longitude, place.placeId)) }, Modifier.weight(1f), icon = Icons.Rounded.Directions)
                TMButton(
                    "구글 지도",
                    { context.openUrl(info?.googleMapsUri ?: googleMapsUrl(name, info?.address, place.latLng.latitude, place.latLng.longitude)) },
                    Modifier.weight(1f), kind = TMButtonKind.Secondary, icon = Icons.Rounded.Map,
                )
            }
            Text("장소 정보 Google 지도", style = TMTheme.type.caption, color = TMTheme.colors.textTertiary)
            Spacer(Modifier.height(TMSpacing.md))
        }
    }
}

/** "관광 명소 · ★ 4.5 (12,840) · 영업 중" */
private fun summary(info: PlaceInfo): String? = buildList {
    info.type?.let(::add)
    info.rating?.let { add("★ %.1f".format(it) + (info.ratingCount?.let { c -> " (%,d)".format(c) }.orEmpty())) }
    info.openNow?.let { add(if (it) "영업 중" else "영업 종료") }
}.takeIf { it.isNotEmpty() }?.joinToString(" · ")

@Composable
private fun IconLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, bold: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        Icon(icon, null, tint = TMTheme.colors.textSecondary, modifier = Modifier.size(18.dp))
        Text(text, style = TMTheme.type.subheadline.copy(fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal), color = TMTheme.colors.textPrimary)
    }
}
