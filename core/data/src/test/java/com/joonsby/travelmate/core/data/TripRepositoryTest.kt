package com.joonsby.travelmate.core.data

import com.joonsby.travelmate.core.model.ChecklistChange
import com.joonsby.travelmate.core.model.ItineraryDraft
import com.joonsby.travelmate.core.network.ApiConfig
import com.joonsby.travelmate.core.network.ApiError
import com.joonsby.travelmate.core.network.FriendApi
import com.joonsby.travelmate.core.network.NetworkFactory
import com.joonsby.travelmate.core.network.TripApi
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TripRepositoryTest {
    private val server = MockWebServer()
    private lateinit var repository: TripRepository

    @Before
    fun setUp() {
        server.start()
        val config = ApiConfig(server.url("/api").toString())
        val retrofit = NetworkFactory.retrofit(config, NetworkFactory.baseClient())
        repository = TripRepository(retrofit.create(TripApi::class.java), retrofit.create(FriendApi::class.java), config)
    }

    @After
    fun tearDown() = server.close()

    @Test
    fun itineraryBodySendsNullsSoEditsCanClearFields() {
        val body = TripRepository.itineraryBody(ItineraryDraft("2026-11-01", null, "일출", null, null, null, null, null)).toString()
        assertEquals(
            """{"dayDate":"2026-11-01","startTime":null,"title":"일출","placeName":null,"address":null,"latitude":null,"longitude":null,"memo":null}""",
            body,
        )
    }

    @Test
    fun checklistBodySendsOnlyChangedFieldsAndExplicitNullAssignee() {
        assertEquals("""{"done":true}""", TripRepository.checklistBody(ChecklistChange(done = true)).toString())
        assertEquals("""{"assigneeId":null}""", TripRepository.checklistBody(ChecklistChange(assigneeSet = true)).toString())
        assertEquals("""{"assigneeId":"7"}""", TripRepository.checklistBody(ChecklistChange(assigneeSet = true, assigneeId = "7")).toString())
    }

    @Test
    fun tripDetailSplitsTripAndMembers() = runTest {
        server.enqueue(
            MockResponse.Builder().code(200).addHeader("Content-Type", "application/json").body(
                """{"id":"5","title":"도쿄","destination":"일본 도쿄","startDate":"2026-11-01","endDate":"2026-11-03",
                "createdAt":"2026-10-01T00:00:00.000Z","updatedAt":"2026-10-01T00:00:00Z","myRole":"owner","memberCount":2,"extra":1,
                "members":[{"id":"1","nickname":"나","role":"owner","profileImageUrl":null},{"id":"2","nickname":"친구","role":"member","profileImageUrl":"https://x/p.jpg"}]}""",
            ).build(),
        )
        val detail = repository.trip("5")
        assertEquals("도쿄", detail.trip.title)
        assertTrue(detail.trip.isOwner)
        assertEquals(listOf("1", "2"), detail.members.map { it.id })
        assertEquals("https://x/p.jpg", detail.members[1].profileImageUrl)
        assertEquals("/api/trips/5", server.takeRequest().url.encodedPath)
    }

    @Test
    fun emptyResponseErrorsBecomeServerErrors() = runTest {
        server.enqueue(MockResponse.Builder().code(403).body("""{"error":{"message":"방장만 삭제할 수 있습니다."}}""").build())
        val error = runCatching { repository.moveToTrash("5") }.exceptionOrNull()
        assertTrue(error is ApiError.Server)
        assertEquals("방장만 삭제할 수 있습니다.", (error as ApiError.Server).serverMessage)
    }
}
