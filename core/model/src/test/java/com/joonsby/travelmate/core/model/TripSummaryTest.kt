package com.joonsby.travelmate.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TripSummaryTest {
    @Test
    fun guessesIconsInRuleOrder() {
        assertEquals(PlaceIcon.Beach, PlaceIcon.guess("협재 해수욕장 일몰"))
        assertEquals(PlaceIcon.Sunrise, PlaceIcon.guess("성산일출봉 일출"))
        assertEquals(PlaceIcon.Airport, PlaceIcon.guess("제주공항 도착", "제주국제공항"))
        assertEquals(PlaceIcon.Mountain, PlaceIcon.guess("새별 오름"))
        assertEquals(PlaceIcon.Mountain, PlaceIcon.guess("남산 산책"))
        assertEquals(PlaceIcon.Train, PlaceIcon.guess("서울역 출발"))
        assertEquals(PlaceIcon.Place, PlaceIcon.guess("어딘가"))
    }

    @Test
    fun sortsTimedStopsFirstThenOriginalOrder() {
        val trip = Trip("1", "제주", "제주", "2026-12-06", "2026-12-07")
        val items = listOf(
            ItineraryItem("a", "2026-12-06", null, "산책"),
            ItineraryItem("b", "2026-12-06", "13:00", "점심"),
            ItineraryItem("c", "2026-12-06", "09:00", "공항"),
            ItineraryItem("d", "2026-12-06", null, "카페"),
        )
        val summary = TripSummary.make(trip, listOf("2026-12-06", "2026-12-07"), items, 3)
        assertEquals(listOf("c", "b", "a", "d"), summary.days[0].stops.map { it.id })
        assertEquals(listOf(1), summary.freeDays.map { it.index })
        assertEquals(4, summary.stopCount)
        assertEquals(true, summary.orderedStops.first().isFirstOfDay)
    }
}
