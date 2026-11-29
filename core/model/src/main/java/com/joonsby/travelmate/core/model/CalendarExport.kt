package com.joonsby.travelmate.core.model

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * 여행 일정을 기기 캘린더에 넣을 내용 (iOS CalendarExport.entries).
 * 캘린더가 출발·일정 전에 알려 주므로 푸시 알림 없이도 알림을 받을 수 있다.
 */
object CalendarExport {
    /**
     * start·end 는 epoch 밀리초. 종일 일정은 UTC 자정 기준이다 (Android 캘린더 규칙).
     * reminderMinutes: 시작 몇 분 전에 알릴지, null 이면 알림 없음.
     */
    data class Entry(
        val title: String,
        val location: String?,
        val notes: String?,
        val start: Long,
        val end: Long,
        val isAllDay: Boolean,
        val reminderMinutes: Int?,
    )

    /** 시간 있는 일정은 30분 전 */
    const val ITEM_REMINDER = 30
    /** 여행 전체 일정은 출발 전날 오전 9시 (종일 일정 시작 15시간 전) */
    const val TRIP_REMINDER = 15 * 60

    /** 넣을 일정들. includesTrip 이면 여행 기간 전체(종일)도 함께 넣는다. */
    fun entries(trip: Trip, items: List<ItineraryItem>, includesTrip: Boolean, zone: ZoneId = ZoneId.systemDefault()): List<Entry> {
        val signature = "여행짜자 · ${trip.title}"
        val result = mutableListOf<Entry>()
        val start = TripDates.parse(trip.startDate)
        val last = TripDates.parse(trip.endDate)
        if (includesTrip && start != null && last != null) {
            result += Entry("✈️ ${trip.title}", trip.destination, signature, utcDay(start), utcDay(last.plusDays(1)), true, TRIP_REMINDER)
        }
        for (item in items) {
            val day = TripDates.parse(item.dayDate) ?: continue
            val location = listOf(item.placeName, item.address).firstOrNull { !it.isNullOrEmpty() }
            val notes = listOfNotNull(item.memo?.takeIf { it.isNotEmpty() }, signature).joinToString("\n\n")
            val time = TripDates.parseTime(item.startTime)
            result += if (time != null) {
                val begin = day.atTime(time).atZone(zone).toInstant().toEpochMilli()
                Entry(item.title, location, notes, begin, begin + 60 * 60 * 1000, false, ITEM_REMINDER)
            } else {
                Entry(item.title, location, notes, utcDay(day), utcDay(day.plusDays(1)), true, null)
            }
        }
        return result
    }

    private fun utcDay(date: LocalDate) = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}
