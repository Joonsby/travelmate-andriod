package com.joonsby.travelmate.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AIPlannerTimelineTest {
    @Test fun mixesByTimeMineFirstUntimedLast() {
        val mine = listOf(ItineraryItem(id = "a", dayDate = "2026-12-06", startTime = "12:00", title = "점심"),
            ItineraryItem(id = "b", dayDate = "2026-12-06", title = "숙소"))
        val ai = listOf(0 to AIDraftItem(dayDate = "2026-12-06", startTime = "12:00", title = "카페"),
            1 to AIDraftItem(dayDate = "2026-12-06", startTime = "09:00", title = "아침"),
            2 to AIDraftItem(dayDate = "2026-12-06", title = "야경"))
        val ids = AIPlannerTimeline.rows(mine, ai).map { it.id }
        assertEquals(listOf("ai-1", "mine-a", "ai-0", "mine-b", "ai-2"), ids)
    }
}
