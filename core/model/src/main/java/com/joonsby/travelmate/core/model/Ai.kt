package com.joonsby.travelmate.core.model

import kotlinx.serialization.Serializable

/** AI 일정 만들기 요청 (취향). days 는 채울 날 ("YYYY-MM-DD"), null 이면 여행 전체 */
@Serializable
data class AIItineraryRequest(
    /** "relaxed" | "normal" | "packed" */
    val pace: String,
    val interests: List<String>,
    val mustVisit: String? = null,
    val notes: String? = null,
    val days: List<String>? = null,
)

/** 서버가 Google 장소 검색으로 찾은 실제 장소 */
@Serializable
data class AIPlace(
    val name: String,
    val address: String? = null,
    val latitude: Double,
    val longitude: Double,
    val googlePlaceId: String? = null,
    val googleMapsUri: String? = null,
)

/** AI 가 만든 일정 초안 한 개 */
@Serializable
data class AIDraftItem(
    val dayDate: String,
    val startTime: String? = null,
    val title: String,
    val placeName: String? = null,
    val memo: String? = null,
    /** 서버가 찾아 붙인 실제 장소 (없으면 앱이 한 번 더 찾는다) */
    val place: AIPlace? = null,
    /** 비용을 아끼려고 서버가 아직 찾지 않은 장소. 실제로 추가할 때만 확인한다. */
    val placePending: Boolean? = null,
)

/** 동선이 너무 멀어 뺀 AI 일정 */
@Serializable
data class RemovedAIItem(val dayDate: String, val startTime: String? = null, val title: String, val placeName: String? = null, val reason: String)

/** 오늘 AI 사용량 (기능별, 한국 시간 자정에 초기화) */
@Serializable
data class AIUsage(val used: Int, val limit: Int, val remaining: Int, val resetsAt: String? = null)

@Serializable
data class AIItineraryDraft(
    val summary: String = "",
    val items: List<AIDraftItem> = emptyList(),
    val removed: List<RemovedAIItem>? = null,
    val usage: AIUsage? = null,
    /** 이 여행의 오늘 사용량 (멤버끼리 함께 쓰는 한도) */
    val tripUsage: AIUsage? = null,
)

/** 가장 최근에 만든 AI 일정. 1분 넘게 걸려서, 화면을 나갔다 와도 이어 볼 수 있게 서버가 하루 동안 보관한다. */
@Serializable
data class AIItineraryLatest(
    /** "none" | "generating" | "ready" | "failed" */
    val status: String,
    val days: List<String>? = null,
    val draft: AIItineraryDraft? = null,
    val error: String? = null,
    val startedAt: String? = null,
    val generatedAt: String? = null,
)

/** 오늘 남은 AI 일정 만들기 횟수: 내 것과 이 여행 것 */
@Serializable
data class AIItineraryUsage(val user: AIUsage, val trip: AIUsage? = null)

@Serializable
data class AIConfirmResponse(val usage: AIUsage, val tripUsage: AIUsage? = null)

/** 추가하려고 고른 AI 일정 하나 (장소 확인 요청). ref 는 초안 안의 위치 */
@Serializable
data class AIPlaceCheckItem(val ref: Int, val dayDate: String, val startTime: String? = null, val title: String, val placeName: String? = null)

@Serializable
data class AIPlaceCheckBody(val items: List<AIPlaceCheckItem>)

@Serializable
data class AIPlaceCheckResult(val places: List<Found> = emptyList(), val removed: List<Removed> = emptyList()) {
    @Serializable data class Found(val ref: Int, val place: AIPlace? = null)
    @Serializable data class Removed(val ref: Int, val reason: String)
}

/** 장소 이름 찾기 요청·결과 (AI 일정의 장소 이름 → 실제 장소) */
@Serializable
data class PlaceResolveBody(val names: List<String>, val near: LatLng? = null)

@Serializable
data class PlaceResolution(val query: String, val place: AIPlace? = null)

@Serializable
data class PlaceResolutions(val places: List<PlaceResolution> = emptyList())

/** 하루 한도를 따로 세는 AI 기능 */
enum class AIFeature(val serverName: String) { Itinerary("itinerary"), Recommendation("recommendation") }

/** 일정 주변 추천 장소 (실제 장소 정보 + AI 추천 이유) */
@Serializable
data class PlaceRecommendation(
    val placeId: String,
    val name: String,
    val category: String? = null,
    val rating: Double? = null,
    val ratingCount: Int? = null,
    val address: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val distanceMeters: Int? = null,
    val googleMapsUri: String? = null,
    val reason: String? = null,
    val photo: PlacePhoto? = null,
)

@Serializable
data class RecommendationsResponse(
    val generatedAt: String? = null,
    val cached: Boolean = false,
    val recommendations: List<PlaceRecommendation> = emptyList(),
    /** AI 가 고르지 않은 나머지 주변 장소 (인기순) */
    val others: List<PlaceRecommendation>? = null,
    val usage: AIUsage? = null,
)

/** 여행 상세를 열 때 한 번에 받는, 일정마다 저장해 둔 AI 추천 */
@Serializable
data class SavedRecommendation(
    val itemId: String,
    val generatedAt: String? = null,
    val recommendations: List<PlaceRecommendation> = emptyList(),
    val others: List<PlaceRecommendation>? = null,
)

/** 추천 시트를 열면 먼저 받는 주변 장소 (Google 인기순). 이미 만든 추천이 있으면 result 로 온다. */
@Serializable
data class NearbyPlacesResponse(
    val places: List<PlaceRecommendation> = emptyList(),
    val result: RecommendationsResponse? = null,
    val usage: AIUsage? = null,
)

/** 추천 장소의 거리 표시 ("350m" / "1.2km") */
fun PlaceRecommendation.distanceText(): String? = distanceMeters?.let { if (it < 1000) "${it}m" else "%.1fkm".format(it / 1000.0) }

/**
 * AI 일정 미리보기의 하루 시간표: 내 일정(고정)과 AI 제안을 시간 순으로 섞는다. (iOS AIPlannerTimeline)
 * 시간이 같으면 내 일정이 먼저, 시간 없는 일정은 그날 끝에 둔다.
 */
object AIPlannerTimeline {
    sealed interface Row {
        val id: String
        data class Mine(val item: ItineraryItem) : Row { override val id get() = "mine-${item.id}" }
        /** index: 초안(AIItineraryDraft.items) 안의 위치 */
        data class Suggestion(val index: Int, val item: AIDraftItem) : Row { override val id get() = "ai-$index" }
    }

    fun rows(mine: List<ItineraryItem>, suggestions: List<Pair<Int, AIDraftItem>>): List<Row> {
        val rows = mine.map { Row.Mine(it) } + suggestions.map { Row.Suggestion(it.first, it.second) }
        return rows.sortedWith(compareBy<Row>({
            when (it) { is Row.Mine -> it.item.startTime ?: "99:99"; is Row.Suggestion -> it.item.startTime ?: "99:99" }
        }, { if (it is Row.Mine) 0 else 1 }, { if (it is Row.Suggestion) it.index else 0 }))
    }
}
