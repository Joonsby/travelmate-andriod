package com.joonsby.travelmate.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class CalendarExportTest {
    private val trip = Trip(id = "t", title = "제주", destination = "제주도", startDate = "2026-12-06", endDate = "2026-12-08")
    private val seoul = ZoneId.of("Asia/Seoul")

    @Test fun includesWholeTripAsAllDay() {
        val entries = CalendarExport.entries(trip, emptyList(), includesTrip = true, zone = seoul)
        assertEquals(1, entries.size)
        val e = entries[0]
        assertEquals("✈️ 제주", e.title)
        assertTrue(e.isAllDay)
        assertEquals(LocalDate.of(2026, 12, 6).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), e.start)
        // 종료는 마지막 날 다음 날 0시
        assertEquals(LocalDate.of(2026, 12, 9).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), e.end)
        assertEquals(CalendarExport.TRIP_REMINDER, e.reminderMinutes)
    }

    @Test fun timedItemLastsOneHourWithReminder() {
        val item = ItineraryItem(id = "i", dayDate = "2026-12-06", startTime = "10:30", title = "공항", placeName = "제주국제공항", memo = "렌터카")
        val e = CalendarExport.entries(trip, listOf(item), includesTrip = false, zone = seoul).single()
        assertEquals(LocalDate.of(2026, 12, 6).atTime(10, 30).atZone(seoul).toInstant().toEpochMilli(), e.start)
        assertEquals(60 * 60 * 1000L, e.end - e.start)
        assertEquals("제주국제공항", e.location)
        assertEquals("렌터카\n\n여행짜자 · 제주", e.notes)
        assertEquals(30, e.reminderMinutes)
    }

    @Test fun untimedItemIsAllDayWithoutReminder() {
        val item = ItineraryItem(id = "i", dayDate = "2026-12-07", title = "체크인")
        val e = CalendarExport.entries(trip, listOf(item), includesTrip = false, zone = seoul).single()
        assertTrue(e.isAllDay)
        assertNull(e.reminderMinutes)
    }
}
