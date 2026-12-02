package com.joonsby.travelmate.feature.trips.ai

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeader
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTextButton
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.model.ItineraryItem
import com.joonsby.travelmate.core.model.PlaceRecommendation
import com.joonsby.travelmate.core.model.PlaceIcon
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.feature.trips.LocalTripsEnvironment
import com.joonsby.travelmate.feature.trips.RouteNumberBadge
import com.joonsby.travelmate.feature.trips.StatusBarIcons
import com.joonsby.travelmate.feature.trips.detail.TripDetailViewModel
import com.joonsby.travelmate.feature.trips.detail.imageVector
import com.joonsby.travelmate.feature.trips.openUrl
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.google.android.gms.maps.model.LatLng as MapLatLng

/**
 * AI 주변 추천 시트 (iOS RecommendationSheet).
 * 주변 실제 장소(Google 인기순)를 먼저 보여 준다. AI 추천은 하루 횟수를 쓰므로 "AI에게 골라 달라하기"를 눌렀을 때만 받는다.
 * 장소마다 바로 "일정에 추가"할 수 있다. 동의하기 전에는 동의 안내만 보여 준다.
 */
@Composable
fun RecommendationSheet(
    viewModel: TripDetailViewModel,
    item: ItineraryItem,
    accent: Color,
    focusPlaceId: String?,
    onDismiss: () -> Unit,
    onAdd: (PlaceRecommendation) -> Unit,
    onMap: () -> Unit,
) {
    val consent by viewModel.aiConsent.collectAsState()
    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Full) {
        if (consent != true) {
            TMSheetHeader("AI 기능 동의", trailing = "닫기" to onDismiss)
            if (consent == false) AIConsentContent(onAgree = { viewModel.grantAIConsent() }, onDecline = onDismiss, modifier = Modifier.weight(1f))
            return@TMSheet
        }
        TMSheetHeader("주변 추천", trailing = "닫기" to onDismiss)
        RecommendationContent(viewModel, item, accent, focusPlaceId, onAdd, onMap, Modifier.weight(1f))
    }
}

@Composable
private fun RecommendationContent(
    viewModel: TripDetailViewModel,
    item: ItineraryItem,
    accent: Color,
    focusPlaceId: String?,
    onAdd: (PlaceRecommendation) -> Unit,
    onMap: () -> Unit,
    modifier: Modifier,
) {
    val ai = viewModel.ai
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val state = ai.recommendations[item.id]
    val phase = state?.phase ?: TripAI.Nearby.Phase.Searching
    val picks = state?.picks.orEmpty()
    val places = state?.places.orEmpty()
    val usage = ai.usage[com.joonsby.travelmate.core.model.AIFeature.Recommendation]
    val outOfQuota = usage?.remaining == 0
    val listState = rememberLazyListState()
    var highlighted by remember { mutableStateOf<String?>(null) }
    // 시트를 닫아도 받던 추천은 계속 받는다. (ViewModel 범위)
    LaunchedEffect(item.id) { viewModel.launchAI { ai.loadNearby(item) } }
    // 일정표에서 누른 추천 카드: 시트가 올라온 뒤 그 장소까지 내려가 잠깐 짚어 준다.
    LaunchedEffect(focusPlaceId, picks.size) {
        val index = picks.indexOfFirst { it.placeId == focusPlaceId }
        if (focusPlaceId == null || index < 0) return@LaunchedEffect
        delay(450)
        listState.animateScrollToItem(2 + index)
        highlighted = focusPlaceId
        delay(1_600)
        highlighted = null
    }
    fun pick(refresh: Boolean = false) = viewModel.launchAI { ai.pickWithAI(item, refresh) }

    LazyColumn(
        modifier.fillMaxWidth(), state = listState,
        contentPadding = PaddingValues(start = TMSpacing.screen, end = TMSpacing.screen, top = TMSpacing.xs, bottom = TMSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        // 머리말
        item {
            Column(Modifier.padding(bottom = TMSpacing.sm), verticalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
                Text(
                    "${TripDates.dayLabel(item.dayDate)} ${item.startTime ?: "시간 미정"} · ${item.title}",
                    style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = accent, maxLines = 1,
                )
                Text("${item.placeName ?: item.title} 근처", style = TMTheme.type.titleSmall, color = TMTheme.colors.textPrimary, maxLines = 2)
                Text(
                    "Google 지도 인기 장소예요. AI 추천은 아래 버튼을 눌러야 받아요.",
                    style = TMTheme.type.caption.copy(fontWeight = FontWeight.Medium), color = TMTheme.colors.textSecondary,
                    modifier = Modifier.padding(top = TMSpacing.xxs),
                )
            }
        }
        // AI 추천
        item {
            val badge = if (phase == TripAI.Nearby.Phase.Done && picks.isNotEmpty()) (if (state?.isNewPick == true) "방금 받음" else "받아 둔 추천 · 횟수 안 씀") else null
            SheetSectionTitle("AI 추천", if (picks.isEmpty()) null else "${picks.size}곳", badge, accent)
        }
        when (phase) {
            TripAI.Nearby.Phase.Searching -> item { AIWorkingCard(searching = true, accent = accent) }
            TripAI.Nearby.Phase.Picking -> item { AIWorkingCard(searching = false, accent = accent) }
            TripAI.Nearby.Phase.Nearby -> item { AIPickButton(usage, accent) { pick() } }
            TripAI.Nearby.Phase.Done -> if (picks.isEmpty()) {
                item {
                    NoticeCard(
                        Icons.Rounded.Search,
                        if (places.isEmpty()) "근처에서 추천할 만한 곳을 찾지 못했어요." else "AI가 고를 만한 곳을 찾지 못했어요. 아래 주변 장소를 둘러보세요.",
                    )
                }
            } else {
                if (picks.any { it.latitude != null }) {
                    item { TMButton("지도로 보기", onMap, kind = TMButtonKind.Secondary, icon = Icons.Rounded.Map, compact = true) }
                }
                picks.forEach { place ->
                    item(key = place.placeId) {
                        PickCard(place, accent, ai.hasItem(place), highlighted == place.placeId, onOpen = { mapsUrl(place)?.let(context::openUrl) }) { onAdd(place) }
                    }
                }
            }
            is TripAI.Nearby.Phase.Failed -> item {
                NoticeCard(Icons.Rounded.Warning, phase.message, tint = TMTheme.colors.danger, actionTitle = if (outOfQuota) null else "다시 시도") {
                    if (picks.isEmpty() && places.isEmpty()) viewModel.launchAI { ai.loadNearby(item) } else pick()
                }
            }
        }
        // 주변 장소
        if (phase == TripAI.Nearby.Phase.Searching || places.isNotEmpty()) {
            item {
                SheetSectionTitle(
                    if (phase == TripAI.Nearby.Phase.Done && picks.isNotEmpty()) "주변 다른 장소" else "주변 장소",
                    if (places.isEmpty()) null else "Google 인기순 ${places.size}곳", null, accent,
                )
            }
            item {
                Column(Modifier.fillMaxWidth().tmCard(padding = TMSpacing.sm)) {
                    if (places.isEmpty()) {
                        repeat(4) { index -> if (index > 0) HorizontalDivider(color = TMTheme.colors.border); PlaceRowSkeleton() }
                    } else {
                        places.forEachIndexed { index, place ->
                            if (index > 0) HorizontalDivider(Modifier.padding(start = 68.dp), color = TMTheme.colors.border)
                            NearbyPlaceRow(place, accent, ai.hasItem(place), onOpen = { mapsUrl(place)?.let(context::openUrl) }) { onAdd(place) }
                        }
                    }
                }
            }
        }
        // 아래쪽
        item {
            Column(Modifier.padding(top = TMSpacing.sm), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
                if (phase == TripAI.Nearby.Phase.Done && !(picks.isEmpty() && places.isEmpty())) {
                    TMButton("AI 추천 다시 받기 (1회 차감)", { pick(refresh = true) }, kind = TMButtonKind.Secondary, icon = Icons.Rounded.Refresh, compact = true, enabled = !outOfQuota)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("장소·사진 Google 지도", style = TMTheme.type.caption, color = TMTheme.colors.textTertiary, modifier = Modifier.weight(1f))
                    usage?.let { AIUsageLabel(it, "AI 추천") }
                }
            }
        }
    }
}

/** "AI에게 골라 달라하기": 누를 때만 AI 를 쓴다. 오늘 남은 횟수를 함께 보여 줘 모르고 쓰지 않게 한다. */
@Composable
private fun AIPickButton(usage: com.joonsby.travelmate.core.model.AIUsage?, accent: Color, onClick: () -> Unit) {
    val isOut = usage?.remaining == 0
    val tint = if (isOut) TMTheme.colors.textTertiary else accent
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(TMRadius.md))
            .background(if (isOut) TMTheme.colors.surfaceMuted else accent.copy(alpha = 0.08f))
            .clickable(enabled = !isOut, role = Role.Button, onClick = onClick).padding(horizontal = TMSpacing.md, vertical = TMSpacing.sm),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Icon(Icons.Rounded.AutoAwesome, null, tint = tint, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("AI에게 골라 달라하기", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.Bold), color = tint)
            if (isOut) {
                Text("오늘 AI 추천을 다 썼어요. 내일 다시 쓸 수 있어요", style = TMTheme.type.caption, color = tint.copy(alpha = 0.85f))
            } else {
                Text("들를 곳을 이유와 함께 골라 줘요", style = TMTheme.type.caption, color = tint.copy(alpha = 0.85f))
                Text(
                    usage?.let { "누르면 1회 차감 · 오늘 ${it.remaining}/${it.limit}회 남음" } ?: "누르면 1회 차감",
                    style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = tint,
                )
            }
        }
        if (!isOut) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

/** AI 가 일하는 동안의 진행 카드. 멈춘 것처럼 보이지 않게 문구를 단계별로 바꾼다. */
@Composable
private fun AIWorkingCard(searching: Boolean, accent: Color) {
    val steps = if (searching) listOf(0 to "주변 장소를 찾고 있어요", 4 to "조금만 기다려 주세요")
    else listOf(0 to "AI가 들르기 좋은 곳을 고르고 있어요", 3 to "AI가 추천 이유를 정리하고 있어요", 7 to "거의 다 됐어요. 조금만 기다려 주세요")
    var elapsed by remember(searching) { mutableIntStateOf(0) }
    LaunchedEffect(searching) {
        while (true) {
            delay(1_000)
            elapsed++
        }
    }
    val text = steps.last { elapsed >= it.first }.second
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(TMRadius.md)).background(accent.copy(alpha = 0.08f)).padding(horizontal = TMSpacing.md),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        CircularProgressIndicator(Modifier.size(18.dp), color = accent, strokeWidth = 2.dp)
        Text(text, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = accent, maxLines = 1)
    }
}

/** 안내·오류 한 줄 카드 (필요하면 오른쪽에 버튼) */
@Composable
private fun NoticeCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector, message: String, tint: Color = TMTheme.colors.textSecondary,
    actionTitle: String? = null, action: () -> Unit = {},
) {
    Row(Modifier.fillMaxWidth().tmCard(padding = TMSpacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
        Text(message, style = TMTheme.type.footnote, color = tint, modifier = Modifier.weight(1f))
        actionTitle?.let { TMTextButton(it, action, bold = true) }
    }
}

/** AI 가 고른 장소 카드: 사진·이름·분류·평점·거리, AI 추천 이유, 일정에 추가. 사진·이름을 누르면 구글 지도로 */
@Composable
private fun PickCard(place: PlaceRecommendation, accent: Color, isAdded: Boolean, highlighted: Boolean, onOpen: () -> Unit, onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().tmCard(padding = TMSpacing.sm)
            .then(if (highlighted) Modifier.border(2.5.dp, accent, RoundedCornerShape(TMRadius.lg)) else Modifier),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Column(Modifier.clickable(role = Role.Button, onClickLabel = "Google 지도에서 열기", onClick = onOpen), verticalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            PlaceThumbnail(place, Modifier.fillMaxWidth().height(150.dp), showsAttribution = true, large = true)
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(place.name, style = TMTheme.type.headline, color = TMTheme.colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    PlaceMeta(place)
                }
                Text("지도 ↗", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = accent)
            }
        }
        place.reason?.takeIf { it.isNotEmpty() }?.let { reason ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.sm)).background(accent.copy(alpha = 0.08f)).padding(horizontal = TMSpacing.sm, vertical = TMSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.AutoAwesome, "AI 추천 이유", tint = accent, modifier = Modifier.padding(top = 2.dp).size(14.dp))
                Text(reason, style = TMTheme.type.footnote, color = TMTheme.colors.textPrimary)
            }
        }
        AddPlaceButton(isAdded, accent, onAdd)
    }
}

/** 주변 장소 한 줄: 사진, 이름, 분류·평점·거리, 일정에 추가(+). 줄을 누르면 구글 지도에서 연다. */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun NearbyPlaceRow(place: PlaceRecommendation, accent: Color, isAdded: Boolean, onOpen: () -> Unit, onAdd: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        // 길게 누르면 일정에 추가 · Google 지도에서 보기 (iOS contextMenu)
        com.joonsby.travelmate.core.designsystem.TMDropdownMenu(
            menu, { menu = false },
            buildList {
                if (!isAdded) add(com.joonsby.travelmate.core.designsystem.TMMenuItem("일정에 추가", Icons.Rounded.Add) { menu = false; onAdd() })
                add(com.joonsby.travelmate.core.designsystem.TMMenuItem("Google 지도에서 보기", Icons.Rounded.Map) { menu = false; onOpen() })
            },
        )
        Row(
            Modifier.weight(1f).combinedClickable(role = Role.Button, onClickLabel = "Google 지도에서 열기", onLongClickLabel = "메뉴", onLongClick = { menu = true }, onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
        ) {
            PlaceThumbnail(place, Modifier.size(56.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(place.name, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                PlaceMeta(place)
                place.photo?.attribution?.let { Text("사진: $it", style = TMTheme.type.caption, color = TMTheme.colors.textTertiary, maxLines = 1) }
            }
        }
        AddPlaceIcon(isAdded, accent, place.name, onAdd)
    }
}

/** 주변 장소를 받기 전 자리 (숨쉬듯 흐려졌다 진해진다) */
@Composable
private fun PlaceRowSkeleton() {
    val alpha by rememberInfiniteTransition(label = "skeleton").animateFloat(1f, 0.45f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "skeleton")
    val color = TMTheme.colors.surfaceMuted
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).alpha(alpha), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(TMRadius.sm)).background(color))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.width(120.dp).height(12.dp).clip(CircleShape).background(color))
            Box(Modifier.width(180.dp).height(10.dp).clip(CircleShape).background(color))
        }
    }
}

/**
 * AI 주변 추천을 지도로 보기 (iOS RecommendationMapSheet): 일정 장소와 AI 가 고른 곳을 한 지도에.
 * 아래 카드 줄을 넘기거나 핀을 누르면 그 장소로 가고, 카드에서 바로 일정에 넣는다. 받아 둔 좌표만 쓴다.
 */
@Composable
fun RecommendationMapSheet(viewModel: TripDetailViewModel, item: ItineraryItem, accent: Color, number: Int?, onDismiss: () -> Unit, onAdd: (PlaceRecommendation) -> Unit) {
    val picks = viewModel.ai.recommendations[item.id]?.picks.orEmpty().filter { it.latitude != null && it.longitude != null }
    var selected by remember { mutableStateOf(picks.firstOrNull()?.placeId) }
    val rowState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        StatusBarIcons(dark = !TMTheme.colors.isDark)
        Column(Modifier.fillMaxSize().background(TMTheme.colors.background)) {
            TMTopBar("${item.placeName ?: item.title} 주변 AI 추천", onBack = null) { TMTextButton("닫기", onDismiss, bold = true) }
            Box(Modifier.weight(1f)) {
                if (!LocalTripsEnvironment.current.config.mapsEnabled) {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Rounded.Map, null, tint = TMTheme.colors.textTertiary, modifier = Modifier.size(30.dp))
                        Text("지도를 불러올 수 없어요", style = TMTheme.type.subheadline, color = TMTheme.colors.textSecondary)
                        Text("지도 설정을 확인해 주세요.", style = TMTheme.type.footnote, color = TMTheme.colors.textTertiary)
                    }
                } else {
                    // 일정 장소 좌표가 없으면 추천 장소만으로 맞춘다
                    val itemLatLng = item.latitude?.let { lat -> item.longitude?.let { MapLatLng(lat, it) } }
                    val coordinates = listOfNotNull(itemLatLng) + picks.map { MapLatLng(it.latitude!!, it.longitude!!) }
                    val camera = rememberCameraPositionState { coordinates.firstOrNull()?.let { position = CameraPosition.fromLatLngZoom(it, 14f) } }
                    var loaded by remember { mutableStateOf(false) }
                    LaunchedEffect(loaded) {
                        if (!loaded || coordinates.size < 2) return@LaunchedEffect
                        val bounds = LatLngBounds.builder().apply { coordinates.forEach { include(it) } }.build()
                        runCatching { camera.move(CameraUpdateFactory.newLatLngBounds(bounds, with(density) { 56.dp.roundToPx() })) }
                    }
                    LaunchedEffect(selected) {
                        val place = picks.firstOrNull { it.placeId == selected } ?: return@LaunchedEffect
                        if (loaded) runCatching { camera.animate(CameraUpdateFactory.newLatLng(MapLatLng(place.latitude!!, place.longitude!!)), 350) }
                    }
                    val highlight = TMTheme.colors.highlight
                    GoogleMap(
                        modifier = Modifier.fillMaxSize(), cameraPositionState = camera,
                        properties = MapProperties(isIndoorEnabled = false),
                        uiSettings = MapUiSettings(compassEnabled = false, mapToolbarEnabled = false, myLocationButtonEnabled = false, zoomControlsEnabled = false, rotationGesturesEnabled = false, tiltGesturesEnabled = false),
                        contentPadding = PaddingValues(bottom = 190.dp),
                        onMapLoaded = { loaded = true },
                    ) {
                        // 일정 장소: 일정표와 같은 번호 배지 + 이름표 (번호가 없으면 장소 핀)
                        if (itemLatLng != null) {
                            val name = item.placeName ?: item.title
                            MarkerComposable(
                                item.id, number ?: 0, name, state = rememberUpdatedMarkerState(itemLatLng),
                                anchor = labeledPinAnchor(32.dp), zIndex = 1f, title = name, onClick = { true },
                            ) {
                                LabeledPin(name, emphasized = true, pinSize = 32.dp) {
                                    if (number != null) RouteNumberBadge(number, accent, 32.dp)
                                    else Box(Modifier.size(32.dp).clip(CircleShape).background(accent).border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Place, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                        picks.forEachIndexed { index, place ->
                            val isSelected = place.placeId == selected
                            val size = if (isSelected) 36.dp else 28.dp
                            MarkerComposable(
                                place.placeId, isSelected,
                                state = rememberUpdatedMarkerState(MapLatLng(place.latitude!!, place.longitude!!)),
                                anchor = labeledPinAnchor(size), zIndex = if (isSelected) 3f else 2f, title = place.name,
                                onClick = {
                                    selected = place.placeId
                                    scope.launch { rowState.animateScrollToItem(index) }
                                    true
                                },
                            ) {
                                LabeledPin(place.name, emphasized = isSelected, pinSize = size) { PickPin(place, size, highlight) }
                            }
                        }
                    }
                }
                // 아래 카드 줄: 넘기면 가운데 카드가 골라지고 지도 핀도 따라간다
                LaunchedEffect(rowState, picks) {
                    androidx.compose.runtime.snapshotFlow {
                        val info = rowState.layoutInfo
                        val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
                        info.visibleItemsInfo.minByOrNull { kotlin.math.abs(it.offset + it.size / 2 - center) }?.index
                    }.collect { index -> if (rowState.isScrollInProgress) index?.let { picks.getOrNull(it) }?.let { selected = it.placeId } }
                }
                LazyRow(
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = TMSpacing.sm).height(androidx.compose.foundation.layout.IntrinsicSize.Max),
                    state = rowState,
                    flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(rowState),
                    contentPadding = PaddingValues(horizontal = TMSpacing.screen, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                ) {
                    itemsIndexed(picks, key = { _, p -> p.placeId }) { _, place ->
                        MapPickCard(
                            place, accent, isSelected = place.placeId == selected, isAdded = viewModel.ai.hasItem(place), onAdd = { onAdd(place) },
                            modifier = Modifier.width(290.dp).fillMaxHeight().clickable(interactionSource = null, indication = null) { selected = place.placeId },
                        )
                    }
                }
            }
        }
    }
}

/** 지도 아래 카드 (iOS MapPickCard): 작은 사진, 이름, 분류·별점·거리, 추천 이유(줄이지 않음), 일정에 추가 · Google 지도 */
@Composable
private fun MapPickCard(place: PlaceRecommendation, accent: Color, isSelected: Boolean, isAdded: Boolean, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val shape = RoundedCornerShape(TMRadius.lg)
    Column(
        modifier.tmShadow(shape).clip(shape).background(TMTheme.colors.surface)
            .border(2.dp, if (isSelected) accent else Color.Transparent, shape).padding(TMSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm)) {
            PlaceThumbnail(place, Modifier.size(56.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(place.name, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.Bold), color = TMTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                PlaceMeta(place, showsCount = false)
                // 지도에서는 추천 이유를 줄이지 않고 다 보여 준다.
                place.reason?.let { Text(it, style = TMTheme.type.caption, color = TMTheme.colors.textPrimary) }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
            if (isAdded) {
                Row(Modifier.weight(1f).heightIn(min = 34.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = TMTheme.colors.success, modifier = Modifier.size(14.dp))
                    Text(" 일정에 있음", style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = TMTheme.colors.success)
                }
            } else {
                TMButton("일정에 추가", onAdd, Modifier.weight(1f), kind = com.joonsby.travelmate.core.designsystem.TMButtonKind.Subtle, compact = true)
            }
            place.googleMapsUri?.let { uri ->
                TMButton(
                    "Google 지도 ↗", { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(uri))) } },
                    kind = com.joonsby.travelmate.core.designsystem.TMButtonKind.Secondary, compact = true, fullWidth = false,
                )
            }
        }
    }
}

// 추천 지도 핀 (iOS RecommendationMap): 핀 아래에 이름표. 지도에 꽂히는 점은 핀의 가운데
private val PIN_PADDING = 6.dp
private val PIN_LABEL_HEIGHT = 18.dp
private val PIN_SPACING = 2.dp

private fun labeledPinAnchor(pinSize: Dp): androidx.compose.ui.geometry.Offset {
    val total = PIN_PADDING + pinSize + PIN_SPACING + PIN_LABEL_HEIGHT + PIN_PADDING
    return androidx.compose.ui.geometry.Offset(0.5f, (PIN_PADDING + pinSize / 2) / total)
}

@Composable
private fun LabeledPin(name: String, emphasized: Boolean, pinSize: Dp, pin: @Composable () -> Unit) {
    Column(
        Modifier.width(132.dp).height(PIN_PADDING + pinSize + PIN_SPACING + PIN_LABEL_HEIGHT + PIN_PADDING).padding(PIN_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(PIN_SPACING),
    ) {
        Box(Modifier.size(pinSize).shadow(if (emphasized) 4.dp else 2.dp, CircleShape, clip = false)) { pin() }
        Box(
            Modifier.widthIn(max = 120.dp).height(PIN_LABEL_HEIGHT).shadow(1.dp, CircleShape)
                .background(Color.White.copy(alpha = 0.92f), CircleShape).padding(horizontal = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color(0xFF1F2933),
                style = TextStyle(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = if (emphasized) FontWeight.Bold else FontWeight.SemiBold),
            )
        }
    }
}

/** AI 추천 핀: 종류 아이콘이 든 색 동그라미 + 반짝이 */
@Composable
private fun PickPin(place: PlaceRecommendation, size: Dp, highlight: Color) {
    val kind = PlaceIcon.guess(place.category.orEmpty(), place.name)
    Box(Modifier.size(size)) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(kind.pinColor ?: highlight).border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
            Icon(kind.imageVector, null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
        }
        Box(Modifier.align(Alignment.TopEnd).offset(5.dp, (-5).dp).clip(CircleShape).background(Color.White).padding(2.dp)) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = highlight, modifier = Modifier.size(size * 0.3f))
        }
    }
}

/** 종류별 색 (식당 빨강, 카페 주황, 쇼핑 보라, 명소 파랑, 자연 초록). 그 밖은 null */
private val PlaceIcon.pinColor: Color?
    get() = when (this) {
        PlaceIcon.Food -> Color(0xFFE5484D)
        PlaceIcon.Cafe -> Color(0xFFD9822B)
        PlaceIcon.Market -> Color(0xFF8E4EC6)
        PlaceIcon.Sight, PlaceIcon.Sunrise, PlaceIcon.Mountain -> Color(0xFF2B7FFF)
        PlaceIcon.Nature, PlaceIcon.Beach -> Color(0xFF2BA471)
        else -> null
    }
