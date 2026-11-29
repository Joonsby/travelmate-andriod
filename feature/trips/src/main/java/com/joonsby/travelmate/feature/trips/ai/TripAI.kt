package com.joonsby.travelmate.feature.trips.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.joonsby.travelmate.core.data.TripRepository
import com.joonsby.travelmate.core.model.AIFeature
import com.joonsby.travelmate.core.model.AIUsage
import com.joonsby.travelmate.core.model.ItineraryItem
import com.joonsby.travelmate.core.model.PlaceRecommendation
import com.joonsby.travelmate.core.model.RecommendationsResponse
import com.joonsby.travelmate.feature.trips.statusCode
import com.joonsby.travelmate.feature.trips.userFacingMessage
import kotlinx.coroutines.CancellationException

/**
 * 여행 상세의 AI 상태: 오늘 남은 횟수와 일정별 주변 추천 (iOS TripDetailViewModel 의 AI 부분).
 * 화면을 열어 둔 동안 다시 부르지 않도록 보관한다.
 */
class TripAI(private val repository: TripRepository, private val tripId: () -> String, private val items: () -> List<ItineraryItem>) {

    // 오늘 AI 사용 횟수

    /** 오늘 남은 AI 사용 횟수 (일정 만들기·주변 추천 따로). 모르면 없다 (불러오지 못해도 표시만 숨긴다) */
    val usage = mutableStateMapOf<AIFeature, AIUsage>()

    /** 이 여행의 오늘 AI 일정 만들기 사용량 (멤버끼리 함께 쓰는 한도) */
    var tripUsage by mutableStateOf<AIUsage?>(null)
        private set

    suspend fun refreshUsage(feature: AIFeature) {
        runCatching { repository.aiUsage(feature) }.onSuccess { usage[feature] = it }
    }

    fun applyUsage(value: AIUsage?, feature: AIFeature) {
        if (value != null) usage[feature] = value
    }

    /** AI 일정 만들기 남은 횟수를 내 것·여행 것 함께 받는다. 여행 한도가 없는 예전 서버면 내 것만. */
    suspend fun refreshItineraryUsage() {
        try {
            val result = repository.itineraryUsage(tripId())
            usage[AIFeature.Itinerary] = result.user
            tripUsage = result.trip
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            refreshUsage(AIFeature.Itinerary)
        }
    }

    fun applyItineraryUsage(user: AIUsage?, trip: AIUsage?) {
        applyUsage(user, AIFeature.Itinerary)
        if (trip != null) tripUsage = trip
    }

    /** AI 일정 만들기에서 보여 줄 남은 횟수: 내 것과 여행 것 중 더 적게 남은 쪽 (second = 여행 것인지) */
    val itineraryUsageForDisplay: Pair<AIUsage, Boolean>?
        get() {
            val mine = usage[AIFeature.Itinerary] ?: return tripUsage?.let { it to true }
            val trip = tripUsage
            return if (trip != null && trip.remaining < mine.remaining) trip to true else mine to false
        }

    // 주변 추천

    /** 일정 하나의 주변 추천. 시트를 열면 주변 장소(Google)를 먼저 받아 보여 주고, AI 가 그중에서 고른 곳을 이어서 받는다. */
    data class Nearby(
        val phase: Phase,
        /** AI 가 고른 곳 (추천 이유 포함) */
        val picks: List<PlaceRecommendation> = emptyList(),
        /** 주변 장소 (인기순). AI 추천을 받은 뒤에는 고르지 않은 나머지 */
        val places: List<PlaceRecommendation> = emptyList(),
        /** 이번에 새로 받은 추천인지 (false 면 오늘 받아 둔 추천: 횟수를 쓰지 않았다) */
        val isNewPick: Boolean = false,
    ) {
        sealed interface Phase {
            /** 주변 장소를 찾는 중 */
            data object Searching : Phase
            /** 주변 장소만 받았다. AI 추천은 버튼을 눌러야 받는다 (하루 횟수를 쓰므로) */
            data object Nearby : Phase
            /** AI 가 고르는 중 */
            data object Picking : Phase
            data object Done : Phase
            data class Failed(val message: String) : Phase
        }

        val isLoading: Boolean get() = phase == Phase.Searching || phase == Phase.Picking
    }

    val recommendations = mutableStateMapOf<String, Nearby>()

    /** 일정표에서 AI 추천 카드를 펼친 일정 (이 화면에 있는 동안만) */
    val expandedPicks = mutableStateMapOf<String, Boolean>()

    fun togglePicks(itemId: String) {
        if (expandedPicks[itemId] == true) expandedPicks.remove(itemId) else expandedPicks[itemId] = true
    }

    /** 추천 장소가 이미 일정에 있는지 (같은 장소 이름) */
    fun hasItem(place: PlaceRecommendation) = items().any { it.placeName == place.name }

    /** 일정이 지워지거나 바뀌면 그 일정의 추천을 버린다. */
    fun forget(itemIds: Collection<String>) {
        itemIds.forEach { recommendations.remove(it); expandedPicks.remove(it) }
    }

    /** 일정마다 저장해 둔 AI 추천을 한 번에 받아 일정표 카드 아래 미리보기에 쓴다. (횟수·Google 비용 없음) */
    suspend fun loadSaved() {
        val saved = runCatching { repository.savedRecommendations(tripId()) }.getOrNull() ?: return
        val ids = items().map { it.id }.toSet()
        saved.filter { it.itemId in ids && recommendations[it.itemId] == null }.forEach {
            recommendations[it.itemId] = Nearby(Nearby.Phase.Done, it.recommendations, it.others.orEmpty())
        }
    }

    /** 추천 시트를 열 때: 주변 장소(Google 인기순)만 받는다. AI 횟수는 쓰지 않는다. 받았거나 받는 중이면 다시 부르지 않는다. */
    suspend fun loadNearby(item: ItineraryItem) {
        recommendations[item.id]?.let { current ->
            // 실패했고 아직 아무 장소도 받지 못한 경우만 다시 찾는다.
            if (!(current.phase is Nearby.Phase.Failed && current.places.isEmpty() && current.picks.isEmpty())) return
        }
        recommendations[item.id] = Nearby(Nearby.Phase.Searching)
        try {
            val nearby = repository.nearbyPlaces(tripId(), item.id)
            applyUsage(nearby.usage, AIFeature.Recommendation)
            val result = nearby.result
            if (result != null) {
                apply(result, item.id)
                return
            }
            // 주변에 고를 곳이 없으면 AI 버튼도 두지 않는다.
            recommendations[item.id] = Nearby(if (nearby.places.isEmpty()) Nearby.Phase.Done else Nearby.Phase.Nearby, places = nearby.places)
        } catch (e: CancellationException) {
            recommendations.remove(item.id)
            throw e
        } catch (e: Exception) {
            recommendations[item.id] = if (e.statusCode == 404) Nearby(Nearby.Phase.Nearby)
            else Nearby(Nearby.Phase.Failed(userFacingMessage(e, "주변 장소를 불러오지 못했어요.")))
            refreshUsage(AIFeature.Recommendation)
        }
    }

    /** "AI에게 골라 달라하기"·"AI 추천 다시 받기": 보이는 주변 장소 중에서 AI 가 고른 곳을 받는다. (AI 1회) */
    suspend fun pickWithAI(item: ItineraryItem, refresh: Boolean = false) {
        val current = recommendations[item.id]
        if (current?.isLoading == true) return
        if (!refresh && current?.phase == Nearby.Phase.Done) return
        val shown = current?.picks.orEmpty() + current?.places.orEmpty()
        recommendations[item.id] = Nearby(Nearby.Phase.Picking, places = shown)
        try {
            val response = repository.recommendations(tripId(), item.id, refresh)
            apply(response, item.id)
            // 방금 새로 받은 추천은 일정표에서 펼친 채로 보여 준다.
            if (!response.cached && response.recommendations.isNotEmpty()) expandedPicks[item.id] = true
        } catch (e: CancellationException) {
            recommendations[item.id] = Nearby(Nearby.Phase.Nearby, places = shown)
            throw e
        } catch (e: Exception) {
            recommendations[item.id] = Nearby(Nearby.Phase.Failed(userFacingMessage(e, "AI 추천을 불러오지 못했어요.")), places = shown)
            refreshUsage(AIFeature.Recommendation)
        }
    }

    private fun apply(response: RecommendationsResponse, itemId: String) {
        val picked = response.recommendations.map { it.placeId }.toSet()
        val others = response.others ?: recommendations[itemId]?.places.orEmpty().filterNot { it.placeId in picked }
        recommendations[itemId] = Nearby(Nearby.Phase.Done, response.recommendations, others, isNewPick = !response.cached)
        applyUsage(response.usage, AIFeature.Recommendation)
    }
}
