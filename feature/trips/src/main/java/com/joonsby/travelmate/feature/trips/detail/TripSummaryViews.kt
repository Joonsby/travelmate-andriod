package com.joonsby.travelmate.feature.trips.detail

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Tram
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.TravelMateTheme
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.model.PlaceIcon
import com.joonsby.travelmate.core.model.TripDates
import com.joonsby.travelmate.core.model.TripSummary
import com.joonsby.travelmate.feature.trips.RoutePalette
import com.joonsby.travelmate.feature.trips.chat.AttachmentMaker
import com.joonsby.travelmate.feature.trips.chat.ChatMediaFiles
import com.joonsby.travelmate.feature.trips.chat.ChatStore
import com.joonsby.travelmate.feature.trips.chat.PendingAttachment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// 일정 탭의 입구

/** 일정 탭 맨 위: "한 장으로 보기". 누르면 요약 그림을 크게 보여 주고 이미지로 공유할 수 있다. (iOS TripSummaryEntryCard) */
@Composable
fun TripSummaryEntryCard(summary: TripSummary, onClick: () -> Unit) {
    val colors = TMTheme.colors
    Row(
        Modifier.fillMaxWidth().tmCard(padding = TMSpacing.md).clickable(role = Role.Button, onClickLabel = "한 장으로 보기", onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(TMRadius.sm)).background(colors.brand.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Collections, null, tint = colors.brand, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("한 장으로 보기", style = TMTheme.type.headline, color = colors.textPrimary)
            Text("일정을 화살표로 이은 그림 한 장으로 정리해요", style = TMTheme.type.footnote, color = colors.textSecondary)
        }
        // 날짜 색 점: 일정이 있는 날만 진하게
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            summary.days.take(7).forEach { day ->
                Box(Modifier.size(7.dp).clip(CircleShape).background(RoutePalette.color(day.index).copy(alpha = if (day.stops.isEmpty()) 0.25f else 1f)))
            }
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
    }
}

// 크게 보기·공유

/**
 * 요약 그림을 크게 보여 주고, 아래 버튼으로 채팅방에 올리거나 이미지로 공유한다. (iOS TripSummarySheet)
 * chat 이 null 이면(멤버가 아니면) 채팅방에 올리기를 숨긴다.
 */
@Composable
fun TripSummaryScreen(summary: TripSummary, tripId: String, chat: ChatStore?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var isPosting by remember { mutableStateOf(false) }
    var postResult by remember { mutableStateOf<String?>(null) }

    // 화면에 그린 포스터를 그대로 이미지로 만든다 (한 번 그려진 뒤)
    LaunchedEffect(summary) {
        image = null
        kotlinx.coroutines.delay(300)
        image = runCatching { layer.toImageBitmap().asAndroidBitmap() }.getOrNull()
    }

    suspend fun jpegFile(bitmap: Bitmap, name: String): File = withContext(Dispatchers.IO) {
        // 둥근 모서리 바깥이 검게 나오지 않게 흰 바탕 위에 그린다
        val flat = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(flat).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(bitmap.copy(Bitmap.Config.ARGB_8888, false), 0f, 0f, null) }
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        File(dir, name).also { file -> file.outputStream().use { flat.compress(Bitmap.CompressFormat.JPEG, 92, it) } }
    }

    fun share(bitmap: Bitmap) = scope.launch {
        runCatching { ChatMediaFiles.share(context, jpegFile(bitmap, "${summary.title} 일정.jpg".replace('/', ' ')), "image/jpeg") }
    }

    fun post(bitmap: Bitmap, store: ChatStore) = scope.launch {
        isPosting = true
        postResult = null
        postResult = try {
            val file = jpegFile(bitmap, "trip-summary-${System.currentTimeMillis()}.jpg")
            store.sendAttachments(listOf(PendingAttachment("photo") { AttachmentMaker.photo(context, Uri.fromFile(file), "trip-summary.jpg") }), tripId)
            "채팅방에 올렸어요"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "그림을 올리지 못했어요."
        } finally {
            isPosting = false
        }
    }

    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMTopBar("한 장으로 보기", onBack)
        Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = TMSpacing.lg), contentAlignment = Alignment.TopCenter) {
            TravelMateTheme(darkTheme = false) {
                TripSummaryPoster(
                    summary,
                    Modifier.shadow(12.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.1f), spotColor = Color.Black.copy(alpha = 0.1f))
                        .drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        },
                )
            }
        }
        Column(
            Modifier.fillMaxWidth().background(TMTheme.colors.surface).navigationBarsPadding().padding(horizontal = TMSpacing.screen, vertical = TMSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            postResult?.let { Text(it, style = TMTheme.type.footnote, color = TMTheme.colors.textSecondary) }
            val bitmap = image
            if (bitmap != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                    if (chat != null) {
                        TMButton("채팅방에 올리기", { post(bitmap, chat) }, Modifier.weight(1f), kind = TMButtonKind.Secondary, icon = Icons.Rounded.Forum, loading = isPosting)
                    }
                    TMButton("이미지로 공유", { share(bitmap) }, Modifier.weight(1f), icon = Icons.Rounded.Share)
                }
            } else {
                TMButton("그림을 만드는 중…", {}, icon = Icons.Rounded.HourglassTop, enabled = false)
            }
        }
    }
}

// 요약 그림

private val PosterWidth = 360.dp
private val SnakeWidth = PosterWidth - 40.dp
private val ColumnX = listOf(60.dp, 160.dp, 260.dp)
private val RowHeight = 120.dp
private val NodeSize = 40.dp
/** 장소 한 칸(일차 표시 + 동그라미 + 이름)의 높이와, 그 안에서 동그라미 가운데까지의 거리 */
private val CellHeight = 104.dp
private val NodeCenterInCell = 40.dp
private val CellWidth = 110.dp

/** 여행 일정 한 장: 제목·날짜, 그리고 모든 장소를 화살표로 이어 지그재그로 굽이치는 길 그림 (iOS TripSummaryPoster) */
@Composable
fun TripSummaryPoster(summary: TripSummary, modifier: Modifier = Modifier) {
    val colors = TMTheme.colors
    Column(
        modifier.width(PosterWidth).clip(RoundedCornerShape(24.dp)).background(colors.surface).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
    ) {
        // 머리: 여행지 · 제목 · 날짜·기간·인원
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.LocationOn, null, tint = colors.brand, modifier = Modifier.size(14.dp))
                Text(summary.destination, style = TMTheme.type.footnote.copy(fontWeight = FontWeight.Bold), color = colors.brand)
            }
            Text(summary.title, style = TMTheme.type.title, color = colors.textPrimary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Text(summary.dateRange, style = TMTheme.type.subheadline, color = colors.textSecondary)
                summary.duration?.let { PosterChip(it, colors.brand) }
                if (summary.memberCount > 1) PosterChip("${summary.memberCount}명", colors.brandSecondary)
            }
        }
        RouteSnake(summary)
        if (summary.freeDays.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.WbSunny, null, tint = colors.textSecondary, modifier = Modifier.size(14.dp))
                Text(
                    summary.freeDays.joinToString("·") { "${it.index + 1}일차" } + "는 자유 일정이에요",
                    style = TMTheme.type.footnote, color = colors.textSecondary,
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            Text("여행짜자 여행 일정", style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold), color = colors.textTertiary)
        }
    }
}

@Composable
private fun PosterChip(text: String, tint: Color) {
    Text(
        text, style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = tint,
        modifier = Modifier.clip(CircleShape).background(tint.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

private class SnakeNode(val stop: TripSummary.Stop, val dayIndex: Int, val isFirstOfDay: Boolean, val x: Dp, val y: Dp, val row: Int)

/**
 * 장소들을 순서대로 한 줄에 3개씩 놓고, 줄 끝에서 둥글게 꺾어 다음 줄은 반대 방향으로 잇는 길.
 * 선 색은 도착하는 장소의 날짜 색이고, 날짜가 바뀌는 구간은 점선이다. 그날의 첫 장소 위에 "N일차"를 붙인다.
 */
@Composable
private fun RouteSnake(summary: TripSummary) {
    val nodes = remember(summary) {
        summary.orderedStops.mapIndexed { index, entry ->
            val row = index / 3
            val column = index % 3
            val x = if (row % 2 == 0) ColumnX[column] else ColumnX[2 - column]
            SnakeNode(entry.stop, entry.dayIndex, entry.isFirstOfDay, x, NodeCenterInCell + RowHeight * row, row)
        }
    }
    val rows = (nodes.size + 2) / 3
    val height = RowHeight * maxOf(rows - 1, 0) + CellHeight
    val dayColors = (0 until maxOf(summary.days.size, 1)).map { RoutePalette.color(it) }

    Box(Modifier.width(SnakeWidth).height(height)) {
        // 길과 화살표
        Canvas(Modifier.matchParentSize()) {
            nodes.zipWithNext().forEach { (from, to) ->
                val color = dayColors[to.dayIndex % dayColors.size]
                val dash = if (from.dayIndex == to.dayIndex) null else PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 8.dp.toPx()))
                val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash)
                val start = Offset(from.x.toPx(), from.y.toPx())
                val end = Offset(to.x.toPx(), to.y.toPx())
                if (from.row == to.row) {
                    drawPath(Path().apply { moveTo(start.x, start.y); lineTo(end.x, end.y) }, color.copy(alpha = 0.55f), style = stroke)
                    drawArrow(color, Offset((start.x + end.x) / 2, start.y), if (end.x > start.x) 0f else 180f)
                } else {
                    // 줄 끝에서 바깥쪽으로 반원을 그리며 아래 줄로 내려간다.
                    val turnsRight = from.x >= ColumnX[2]
                    val radius = (end.y - start.y) / 2
                    val center = Offset(start.x, start.y + radius)
                    drawArc(
                        color.copy(alpha = 0.55f), startAngle = -90f, sweepAngle = if (turnsRight) 180f else -180f, useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius), size = Size(radius * 2, radius * 2), style = stroke,
                    )
                    drawArrow(color, Offset(center.x + if (turnsRight) radius else -radius, center.y), 90f)
                }
            }
        }
        // 장소
        nodes.forEach { node ->
            SnakeCell(summary, node, dayColors[node.dayIndex % dayColors.size], Modifier.offset(x = node.x - CellWidth / 2, y = node.y - NodeCenterInCell))
        }
    }
}

/** 작은 채운 삼각형 화살표 (angle 0 = 오른쪽) */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawArrow(color: Color, at: Offset, angle: Float) {
    val size = 5.dp.toPx()
    rotate(angle, at) {
        drawPath(
            Path().apply {
                moveTo(at.x + size, at.y)
                lineTo(at.x - size * 0.8f, at.y - size)
                lineTo(at.x - size * 0.8f, at.y + size)
                close()
            },
            color,
        )
    }
}

@Composable
private fun SnakeCell(summary: TripSummary, node: SnakeNode, color: Color, modifier: Modifier) {
    val colors = TMTheme.colors
    Column(modifier.width(CellWidth).height(CellHeight), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val day = if (node.isFirstOfDay) summary.days.firstOrNull { it.index == node.dayIndex } else null
        if (day != null) {
            Box(Modifier.height(16.dp).clip(CircleShape).background(color).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) {
                Text(
                    "${day.index + 1}일차 · ${TripDates.dayLabel(day.date)}",
                    style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, lineHeight = 12.sp), color = Color.White, maxLines = 1, softWrap = false,
                )
            }
        } else {
            Spacer(Modifier.height(16.dp))
        }
        Box(
            Modifier.size(NodeSize).shadow(4.dp, CircleShape, ambientColor = color.copy(alpha = 0.35f), spotColor = color.copy(alpha = 0.35f))
                .clip(CircleShape).background(color).border(3.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(node.stop.icon.imageVector, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.width(88.dp).height(40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                node.stop.name, style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 13.sp), color = colors.textPrimary,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            node.stop.time?.let {
                Text(it, style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Medium, lineHeight = 11.sp), color = colors.textTertiary)
            }
        }
    }
}

/** 장소 아이콘 (iOS SF Symbols 와 같은 뜻의 Material 아이콘) */
internal val PlaceIcon.imageVector: ImageVector
    get() = when (this) {
        PlaceIcon.Airport -> Icons.Rounded.Flight
        PlaceIcon.Stay -> Icons.Rounded.Hotel
        PlaceIcon.Cafe -> Icons.Rounded.LocalCafe
        PlaceIcon.Food -> Icons.Rounded.Restaurant
        PlaceIcon.Ferry -> Icons.Rounded.DirectionsBoat
        PlaceIcon.Train -> Icons.Rounded.Tram
        PlaceIcon.Drive -> Icons.Rounded.DirectionsCar
        PlaceIcon.Bike -> Icons.AutoMirrored.Rounded.DirectionsBike
        PlaceIcon.Beach -> Icons.Rounded.BeachAccess
        PlaceIcon.Sunrise -> Icons.Rounded.WbTwilight
        PlaceIcon.Market -> Icons.Rounded.ShoppingBag
        PlaceIcon.Nature -> Icons.Rounded.Park
        PlaceIcon.Sight -> Icons.Rounded.PhotoCamera
        PlaceIcon.Mountain -> Icons.Rounded.Landscape
        PlaceIcon.Place -> Icons.Rounded.Place
    }
