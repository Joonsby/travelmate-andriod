package com.joonsby.travelmate.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class TripPresentationTest {
    private val today = LocalDate.of(2026, 11, 10)

    private fun trip(start: String, end: String, id: String = "1") =
        Trip(id = id, title = "t$id", destination = "d", startDate = start, endDate = end)

    @Test
    fun scheduleFollowsIosRules() {
        assertEquals(TripSchedule.Upcoming(5), trip("2026-11-15", "2026-11-17").schedule(today))
        assertEquals(TripSchedule.StartsToday, trip("2026-11-10", "2026-11-12").schedule(today))
        assertEquals(TripSchedule.Ongoing(2, 4), trip("2026-11-09", "2026-11-12").schedule(today))
        assertEquals(TripSchedule.Finished, trip("2026-11-01", "2026-11-09").schedule(today))
        assertEquals(TripSchedule.Unknown, trip("2026-13-01", "x").schedule(today))
        assertEquals("여행 중 · 2/4일", TripSchedule.Ongoing(2, 4).badgeText)
    }

    @Test
    fun durationAndRange() {
        assertEquals("당일", trip("2026-11-10", "2026-11-10").durationText)
        assertEquals("3박 4일", trip("2026-11-10", "2026-11-13").durationText)
        assertEquals("11월 1일 (일) – 11월 5일 (목)", trip("2026-11-01", "2026-11-05").shortDateRange(today))
        assertEquals("2027년 1월 1일 (금)", trip("2027-01-01", "2027-01-01").shortDateRange(today))
        assertEquals("11/4 (수)", TripDates.dayLabel("2026-11-04"))
        assertEquals(listOf("2026-12-30", "2026-12-31", "2027-01-01"), trip("2026-12-30", "2027-01-01").days)
    }

    @Test
    fun groupsUpcomingNearestFirstAndPastRecentFirst() {
        val trips = listOf(
            trip("2026-12-01", "2026-12-02", "a"), trip("2026-11-20", "2026-11-21", "b"),
            trip("2026-10-01", "2026-10-02", "c"), trip("2026-11-01", "2026-11-02", "d"),
        )
        val (upcoming, past) = trips.groupedBySchedule(today)
        assertEquals(listOf("b", "a"), upcoming.map { it.id })
        assertEquals(listOf("d", "c"), past.map { it.id })
    }

    @Test
    fun purgeNoteRoundsUp() {
        val now = Instant.parse("2026-11-10T00:00:00Z")
        assertEquals("26일 뒤 완전히 삭제돼요", trip("a", "b").copy(purgeAt = "2026-12-05T12:00:00.000Z").purgeNote(now))
        assertEquals("곧 완전히 삭제돼요", trip("a", "b").copy(purgeAt = "2026-11-10T20:00:00Z").purgeNote(now))
        assertNull(trip("a", "b").purgeNote(now))
    }
}
