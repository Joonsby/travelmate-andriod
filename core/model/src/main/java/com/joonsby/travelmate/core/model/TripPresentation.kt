package com.joonsby.travelmate.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/** 여행 카드에 표시할 일정 상태 (iOS TripSchedule 과 같은 규칙) */
sealed interface TripSchedule {
    data class Upcoming(val daysLeft: Int) : TripSchedule
    data object StartsToday : TripSchedule
    data class Ongoing(val day: Int, val totalDays: Int) : TripSchedule
    data object Finished : TripSchedule
    data object Unknown : TripSchedule

    val isPast: Boolean get() = this == Finished

    /** 카드 배지 (D-12, D-DAY, 여행 중 · 2/5일, 지난 여행) */
    val badgeText: String?
        get() = when (this) {
            is Upcoming -> "D-$daysLeft"
            StartsToday -> "D-DAY"
            is Ongoing -> "여행 중 · $day/${totalDays}일"
            Finished -> "지난 여행"
            Unknown -> null
        }

    val accessibilityText: String?
        get() = when (this) {
            is Upcoming -> "${daysLeft}일 남음"
            StartsToday -> "오늘 출발"
            is Ongoing -> "여행 ${totalDays}일 중 ${day}일째"
            Finished -> "지난 여행"
            Unknown -> null
        }
}

object TripDates {
    private val weekdays = listOf("월", "화", "수", "목", "금", "토", "일")

    /** "YYYY-MM-DD" → 날짜. 해석할 수 없으면 null */
    fun parse(day: String?): LocalDate? = try {
        day?.let(LocalDate::parse)
    } catch (_: DateTimeParseException) {
        null
    }

    fun format(date: LocalDate): String = date.toString()

    /** "HH:MM" → 시각 */
    fun parseTime(time: String?): LocalTime? {
        val parts = time?.split(":")?.mapNotNull { it.toIntOrNull() } ?: return null
        if (parts.size != 2 || parts[0] !in 0..23 || parts[1] !in 0..59) return null
        return LocalTime.of(parts[0], parts[1])
    }

    fun formatTime(time: LocalTime): String = "%02d:%02d".format(time.hour, time.minute)

    /** ISO 8601 시각 (밀리초가 있어도 없어도) */
    fun parseInstant(text: String?): Instant? {
        if (text.isNullOrBlank()) return null
        return try {
            OffsetDateTime.parse(text).toInstant()
        } catch (_: DateTimeParseException) {
            try { Instant.parse(text) } catch (_: DateTimeParseException) { null }
        }
    }

    fun weekday(date: LocalDate): String = weekdays[date.dayOfWeek.value - 1]

    /** "11월 1일 (토)". 올해가 아니면 앞에 연도를 붙인다. */
    fun monthDayWeekday(date: LocalDate, today: LocalDate = LocalDate.now()): String {
        val base = "${date.monthValue}월 ${date.dayOfMonth}일 (${weekday(date)})"
        return if (date.year != today.year) "${date.year}년 $base" else base
    }

    /** 일정 화면의 날짜 머리: "11월 4일 (수)" (연도 없이) */
    fun dayTitle(day: String): String = parse(day)?.let { "${it.monthValue}월 ${it.dayOfMonth}일 (${weekday(it)})" } ?: day

    /** 지도·요약용 짧은 날짜: "11/4 (수)" */
    fun dayLabel(day: String): String = parse(day)?.let { "${it.monthValue}/${it.dayOfMonth} (${weekday(it)})" } ?: day

    /** "N박 M일" (당일은 "당일") */
    fun durationText(dayCount: Int): String? = when {
        dayCount <= 0 -> null
        dayCount == 1 -> "당일"
        else -> "${dayCount - 1}박 ${dayCount}일"
    }
}

/** 시작일·종료일을 포함한 일수. 날짜를 해석할 수 없으면 null */
val Trip.dayCount: Int?
    get() {
        val start = TripDates.parse(startDate) ?: return null
        val end = TripDates.parse(endDate) ?: return null
        return ChronoUnit.DAYS.between(start, end).toInt() + 1
    }

val Trip.durationText: String? get() = dayCount?.let(TripDates::durationText)

fun Trip.schedule(today: LocalDate = LocalDate.now()): TripSchedule {
    val start = TripDates.parse(startDate) ?: return TripSchedule.Unknown
    val end = TripDates.parse(endDate) ?: return TripSchedule.Unknown
    val untilStart = ChronoUnit.DAYS.between(today, start).toInt()
    val untilEnd = ChronoUnit.DAYS.between(today, end).toInt()
    return when {
        untilStart > 0 -> TripSchedule.Upcoming(untilStart)
        untilEnd < 0 -> TripSchedule.Finished
        untilStart == 0 -> TripSchedule.StartsToday
        else -> TripSchedule.Ongoing(-untilStart + 1, dayCount ?: 1)
    }
}

/** "11월 1일 (토) – 11월 5일 (수)". 올해가 아닌 날짜에는 연도를 붙인다. */
fun Trip.shortDateRange(today: LocalDate = LocalDate.now()): String {
    val start = TripDates.parse(startDate) ?: return "$startDate ~ $endDate"
    val end = TripDates.parse(endDate) ?: return "$startDate ~ $endDate"
    val first = TripDates.monthDayWeekday(start, today)
    return if (start == end) first else "$first – ${TripDates.monthDayWeekday(end, today)}"
}

/** 여행 날짜들 ("YYYY-MM-DD", 최대 60일) */
val Trip.days: List<String>
    get() {
        val start = TripDates.parse(startDate) ?: return emptyList()
        val end = TripDates.parse(endDate) ?: return emptyList()
        if (start > end) return emptyList()
        return generateSequence(start) { it.plusDays(1) }.takeWhile { it <= end }.take(60).map(TripDates::format).toList()
    }

/** 다가오는·진행 중인 여행(가까운 순)과 지난 여행(최근 순)으로 나눈다. */
fun List<Trip>.groupedBySchedule(today: LocalDate = LocalDate.now()): Pair<List<Trip>, List<Trip>> {
    val past = filter { it.schedule(today).isPast }.sortedByDescending { it.startDate }
    val upcoming = filterNot { it.schedule(today).isPast }.sortedBy { it.startDate }
    return upcoming to past
}

/** 휴지통: "26일 뒤 완전히 삭제돼요" (하루도 남지 않으면 "곧 완전히 삭제돼요") */
fun Trip.purgeNote(now: Instant = Instant.now()): String? {
    val purgeAt = TripDates.parseInstant(purgeAt) ?: return null
    val days = ceil((purgeAt.toEpochMilli() - now.toEpochMilli()) / 86_400_000.0).toInt()
    return if (days <= 1) "곧 완전히 삭제돼요" else "${days}일 뒤 완전히 삭제돼요"
}
