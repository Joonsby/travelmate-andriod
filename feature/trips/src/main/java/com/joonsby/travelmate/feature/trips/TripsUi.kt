package com.joonsby.travelmate.feature.trips

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.joonsby.travelmate.core.designsystem.CoverGradient
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMChip
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmColor
import com.joonsby.travelmate.core.designsystem.tmShadow
import com.joonsby.travelmate.core.model.Trip
import com.joonsby.travelmate.core.model.TripCover
import com.joonsby.travelmate.core.model.TripMember
import com.joonsby.travelmate.core.model.TripSchedule
import com.joonsby.travelmate.core.model.durationText
import com.joonsby.travelmate.core.model.schedule
import com.joonsby.travelmate.core.model.shortDateRange

/** 일차마다 쓰는 색 (일정 목록·지도 동선·지출 날짜가 같은 색) */
object RoutePalette {
    @Composable
    fun color(dayIndex: Int): Color {
        val colors = TMTheme.colors
        val palette = listOf(colors.brand, colors.highlight, colors.brandSecondary, tmColor(0x4FA3F7), tmColor(0xE8A317), tmColor(0xD6457A))
        return palette[dayIndex % palette.size]
    }
}

/** 동선 순번 배지 (지도 핀과 일정 목록에서 같은 모양) */
@Composable
fun RouteNumberBadge(number: Int, color: Color, size: Dp = 28.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(color).border(if (size > 20.dp) 2.dp else 1.5.dp, Color.White, CircleShape)
            .semantics { contentDescription = "${number}번" },
        contentAlignment = Alignment.Center,
    ) {
        Text("$number", color = Color.White, style = TMTheme.type.caption.copy(fontSize = (size.value * 0.5f).sp, fontWeight = FontWeight.Bold))
    }
}

/** 여행지 표지: 방장이 고른 표지(cover)가 있으면 그 사진, 없으면 여행지 대표 사진. 불러오는 동안과 실패했을 때는 그라데이션과 비행기 */
@Composable
fun DestinationCover(destination: String, modifier: Modifier = Modifier, cover: TripCover? = null, attributionEnd: Dp = TMSpacing.md) {
    val places = LocalTripsEnvironment.current.places
    val areaPhoto by produceState<Pair<String, String?>?>(null, destination, cover == null) {
        value = if (cover != null) null else runCatching { places.area(destination) }.getOrNull()?.photo?.let { photo ->
            places.absoluteUrl(photo.path)?.let { it to photo.attribution }
        }
    }
    val photo = cover?.let { it.url to it.attribution } ?: areaPhoto
    // focusY(0~1) 를 세로 정렬(-1~1)로 바꿔 사진의 그 부분이 보이게 한다
    val alignment = BiasAlignment(0f, ((cover?.focusY ?: 0.5).toFloat() * 2f - 1f).coerceIn(-1f, 1f))
    BoxWithConstraints(modifier.clip(RoundedCornerShape(0.dp)).background(CoverGradient.brush(destination)).clearAndSetSemantics {}) {
        Icon(
            Icons.Rounded.Flight,
            null,
            tint = Color.White.copy(alpha = 0.14f),
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = maxWidth * 0.28f, y = -maxHeight * 0.08f)
                .size(minOf(maxHeight * 0.5f, 96.dp))
                .rotate(66f),
        )
        photo?.let { (url, attribution) ->
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, alignment = alignment, modifier = Modifier.fillMaxSize())
            if (attribution != null && maxWidth >= 160.dp) {
                Text(
                    "사진: $attribution · Google",
                    color = Color.White.copy(alpha = 0.8f),
                    style = TMTheme.type.caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Normal),
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(start = TMSpacing.md, end = attributionEnd, top = TMSpacing.xs, bottom = TMSpacing.xs),
                )
            }
        }
    }
}

/** 다가오는 여행 카드: 표지 위에 여행지·제목, 아래에 날짜와 칩 */
@Composable
fun TripCard(trip: Trip, modifier: Modifier = Modifier, unread: Int = 0) {
    val colors = TMTheme.colors
    val schedule = trip.schedule()
    val shape = RoundedCornerShape(TMRadius.xl)
    Column(
        modifier
            .fillMaxWidth()
            .tmShadow(shape)
            .clip(shape)
            .background(colors.surface)
            .border(0.5.dp, colors.border.copy(alpha = 0.6f), shape)
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(
                    trip.title, trip.destination, trip.shortDateRange(), trip.durationText,
                    trip.memberCount?.takeIf { it > 1 }?.let { "${it}명 함께" }, schedule.accessibilityText, trip.settlementTodo?.label, unread.takeIf { it > 0 }?.let { "안 읽은 메시지 ${it}개" },
                ).joinToString(", ")
            },
    ) {
        Box(Modifier.fillMaxWidth().height(184.dp)) {
            DestinationCover(trip.destination, Modifier.fillMaxSize(), cover = trip.cover)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0f), Color.Black.copy(alpha = 0.7f)))))
            Column(
                Modifier.align(Alignment.BottomStart).padding(start = TMSpacing.md, end = TMSpacing.md, top = TMSpacing.md, bottom = TMSpacing.xl + TMSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(TMSpacing.xxs),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Place, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(16.dp))
                    Text(trip.destination, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = Color.White.copy(alpha = 0.9f), maxLines = 1)
                }
                Text(trip.title, style = TMTheme.type.title, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            schedule.badgeText?.let { DDayBadge(it, emphasized = schedule != TripSchedule.Finished, modifier = Modifier.padding(TMSpacing.sm)) }
            // 오른쪽 위: 정산에서 내가 할 일(먼저) · 안 읽은 메시지
            Row(Modifier.align(Alignment.TopEnd).padding(TMSpacing.sm), horizontalArrangement = Arrangement.spacedBy(TMSpacing.xxs)) {
                val badge = Modifier.clip(CircleShape)
                trip.settlementTodo?.let { todo ->
                    Row(
                        badge.background(Color.White).border(1.5.dp, colors.danger, CircleShape).padding(horizontal = TMSpacing.sm, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(Icons.Rounded.Paid, null, tint = colors.danger, modifier = Modifier.size(14.dp))
                        Text(todo.badgeText, style = TMTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = colors.danger, maxLines = 1)
                    }
                }
                if (unread > 0) {
                    Row(
                        badge.background(colors.danger).padding(horizontal = TMSpacing.sm, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(Icons.Rounded.ChatBubble, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text(if (unread > 99) "99+" else "$unread", style = TMTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1)
                    }
                }
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(TMSpacing.md),
            // 한 줄에 들어가면 날짜 오른쪽에 칩을, 아니면 날짜 아래 줄에 칩을 둔다 (iOS ViewThatFits).
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.padding(end = TMSpacing.sm), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.CalendarMonth, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                Text(trip.shortDateRange(), style = TMTheme.type.subheadline, color = colors.textSecondary, maxLines = 1, softWrap = false)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                trip.memberCount?.takeIf { it > 1 }?.let { TMChip("${it}명", icon = Icons.Rounded.People, tint = colors.brandSecondary) }
                trip.durationText?.let { TMChip(it, tint = colors.brand) }
            }
        }
    }
}

@Composable
fun DDayBadge(text: String, emphasized: Boolean, modifier: Modifier = Modifier) {
    Text(
        text,
        style = TMTheme.type.caption.copy(fontWeight = FontWeight.Bold),
        color = if (emphasized) TMTheme.colors.ink else Color.White,
        modifier = modifier
            .clip(CircleShape)
            .background(if (emphasized) Color.White else Color.White.copy(alpha = 0.25f))
            .padding(horizontal = TMSpacing.sm, vertical = TMSpacing.xxs + 2.dp),
    )
}

/** 지난 여행·휴지통 줄: 작은 표지 + 제목·날짜. isSelected 가 null 이 아니면 앞에 체크 표시 */
@Composable
fun PastTripRow(trip: Trip, modifier: Modifier = Modifier, note: String? = null, isSelected: Boolean? = null) {
    val colors = TMTheme.colors
    Row(
        modifier.fillMaxWidth().padding(TMSpacing.xs).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        if (isSelected != null) {
            Icon(
                if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                if (isSelected) "선택됨" else "선택 안 됨",
                tint = if (isSelected) colors.brand else colors.textTertiary,
                modifier = Modifier.size(26.dp),
            )
        }
        DestinationCover(trip.destination, Modifier.size(56.dp).clip(RoundedCornerShape(TMRadius.sm)), cover = trip.cover)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(trip.title, style = TMTheme.type.headline, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${trip.destination} · ${trip.shortDateRange()}", style = TMTheme.type.footnote, color = colors.textSecondary, maxLines = 2)
            if (note != null) Text(note, style = TMTheme.type.caption, color = colors.highlight)
        }
    }
}

/** 목록 안에서 새 여행을 바로 만드는 점선 카드 */
@Composable
fun CreateTripCard(onClick: () -> Unit) {
    val colors = TMTheme.colors
    val shape = RoundedCornerShape(TMRadius.lg)
    val dash = colors.brand.copy(alpha = 0.35f)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface.copy(alpha = 0.6f))
            .drawBehind {
                drawRoundRect(
                    color = dash,
                    cornerRadius = CornerRadius(TMRadius.lg.toPx()),
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
                )
            }
            .clickable(onClickLabel = "새 여행을 만드는 화면을 엽니다", onClick = onClick)
            .padding(TMSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(colors.brandGradient), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, null, tint = colors.onBrand)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("새 여행 만들기", style = TMTheme.type.headline, color = colors.textPrimary)
            Text("다음 목적지를 계획해 보세요", style = TMTheme.type.footnote, color = colors.textSecondary)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary)
    }
}

/** 멤버 프로필을 겹쳐 보여 준다 (최대 4명 + 나머지 수) */
@Composable
fun MemberAvatarStack(members: List<TripMember>) {
    if (members.isEmpty()) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = "멤버 ${members.size}명: ${members.joinToString(", ") { it.nickname }}"
        },
    ) {
        members.take(4).forEachIndexed { index, member ->
            TMAvatar(
                member.nickname,
                imageUrl = member.profileImageUrl,
                size = 30.dp,
                modifier = Modifier.offset(x = (-10 * index).dp).border(2.dp, Color.White, CircleShape),
            )
        }
        val shown = minOf(members.size, 4)
        if (members.size > 4) {
            Box(
                Modifier.offset(x = (-10 * shown).dp).size(30.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Text("+${members.size - 4}", style = TMTheme.type.caption.copy(fontWeight = FontWeight.Bold), color = TMTheme.colors.ink)
            }
        }
        Text(
            "${members.size}명 함께해요",
            style = TMTheme.type.caption.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier.offset(x = (-10 * (shown + if (members.size > 4) 1 else 0)).dp).padding(start = TMSpacing.md + 4.dp),
        )
    }
}

/** 불러오는 동안 카드 모양의 자리 표시 */
@Composable
fun TripListSkeleton() {
    val colors = TMTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(horizontal = TMSpacing.screen).padding(top = TMSpacing.xs)
            .semantics { contentDescription = "여행 목록을 불러오는 중" },
        verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
    ) {
        repeat(2) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.xl)).background(colors.surface)) {
                Box(Modifier.fillMaxWidth().height(168.dp).background(colors.surfaceMuted))
                Column(Modifier.padding(TMSpacing.md), verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                    Box(Modifier.width(140.dp).height(18.dp).clip(RoundedCornerShape(4.dp)).background(colors.surfaceMuted))
                    Box(Modifier.width(110.dp).height(15.dp).clip(RoundedCornerShape(4.dp)).background(colors.surfaceMuted))
                }
            }
        }
    }
}
