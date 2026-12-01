package com.joonsby.travelmate.core.network

import com.joonsby.travelmate.core.model.*
import com.joonsby.travelmate.core.model.ChecklistDraft
import com.joonsby.travelmate.core.model.ChecklistItem
import com.joonsby.travelmate.core.model.FriendOverview
import com.joonsby.travelmate.core.model.ItineraryItem
import com.joonsby.travelmate.core.model.PlacePhotos
import com.joonsby.travelmate.core.model.PendingTripInvitation
import com.joonsby.travelmate.core.model.PlaceArea
import com.joonsby.travelmate.core.model.PlaceInfo
import com.joonsby.travelmate.core.model.PlaceSuggestion
import com.joonsby.travelmate.core.model.Trip
import com.joonsby.travelmate.core.model.TripDraft
import com.joonsby.travelmate.core.model.TripInvitation
import com.joonsby.travelmate.core.model.TripInviteLink
import com.joonsby.travelmate.core.model.TripMember
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** 여행·멤버·휴지통·일정·체크리스트 (`/api/trips/...`) */
interface TripApi {
    @GET("trips") suspend fun trips(): List<Trip>

    /** 여행 필드와 members 를 한 객체로 보낸다 → TripRepository 가 나눈다 */
    @GET("trips/{id}") suspend fun trip(@Path("id") id: String): JsonObject
    @POST("trips") suspend fun create(@Body draft: TripDraft): JsonObject
    @PUT("trips/{id}") suspend fun update(@Path("id") id: String, @Body draft: TripDraft): JsonObject

    /** 휴지통으로 옮기기 (방장만) */
    @DELETE("trips/{id}") suspend fun delete(@Path("id") id: String): Response<Unit>

    @GET("trips/trash") suspend fun trash(): List<Trip>
    @POST("trips/trash/{id}/restore") suspend fun restore(@Path("id") id: String): JsonObject
    @DELETE("trips/trash/{id}") suspend fun deletePermanently(@Path("id") id: String): Response<Unit>
    @DELETE("trips/trash") suspend fun emptyTrash(): Response<Unit>

    // 표지 사진 (방장만). 바꾸면 여행 상세를 돌려준다
    @GET("trips/{id}/cover/candidates") suspend fun coverCandidates(@Path("id") tripId: String): CoverCandidates
    @Headers("$LONG_TIMEOUT_HEADER: 60")
    @PUT("trips/{id}/cover/image") suspend fun uploadCover(@Path("id") tripId: String, @Query("focusY") focusY: Double, @Body jpeg: RequestBody): JsonObject
    /** 본문: { photoName | fileId, focusY } 또는 { focusY } (위치만) */
    @PUT("trips/{id}/cover") suspend fun chooseCover(@Path("id") tripId: String, @Body body: JsonObject): JsonObject
    @DELETE("trips/{id}/cover") suspend fun resetCover(@Path("id") tripId: String): JsonObject
    /** 채팅방 서랍의 사진·동영상 (표지 고르기용) */
    @GET("trips/{id}/messages/media") suspend fun chatMedia(@Path("id") tripId: String, @Query("type") type: String = "media"): List<ChatMessage>

    /** 멤버 초대: 받은 사람이 수락해야 멤버가 된다. 지금 멤버 목록을 돌려준다 (초대한 사람은 아직 없다). */
    @POST("trips/{id}/members") suspend fun addMember(@Path("id") tripId: String, @Body body: UserIdBody): List<TripMember>
    @DELETE("trips/{id}/members/{userId}") suspend fun removeMember(@Path("id") tripId: String, @Path("userId") userId: String): Response<Unit>
    @PUT("trips/{id}/owner") suspend fun transferOwnership(@Path("id") tripId: String, @Body body: UserIdBody): List<TripMember>

    // 여행 초대
    @GET("me/trip-invitations") suspend fun myInvitations(): List<TripInvitation>
    @POST("me/trip-invitations/{id}/accept") suspend fun acceptInvitation(@Path("id") id: String): Trip
    @DELETE("me/trip-invitations/{id}") suspend fun declineInvitation(@Path("id") id: String): Response<Unit>
    @GET("trips/{id}/invitations") suspend fun tripInvitations(@Path("id") tripId: String): List<PendingTripInvitation>
    @DELETE("trips/{id}/invitations/{invitationId}") suspend fun cancelInvitation(@Path("id") tripId: String, @Path("invitationId") id: String): Response<Unit>
    @POST("trips/{id}/invite-link") suspend fun inviteLink(@Path("id") tripId: String): TripInviteLink
    @DELETE("trips/{id}/invite-link") suspend fun revokeInviteLink(@Path("id") tripId: String): Response<Unit>
    /** 받은 초대 코드로 초대를 받는다 */
    @POST("me/trip-invite-links/{code}/claim") suspend fun claimInviteLink(@Path("code") code: String): TripInvitation

    @GET("trips/{id}/itinerary") suspend fun itinerary(@Path("id") tripId: String): List<ItineraryItem>
    @GET("trips/{id}/itinerary/{itemId}/photos") suspend fun placePhotos(@Path("id") tripId: String, @Path("itemId") itemId: String): PlacePhotos

    /** 본문은 [itineraryBody] 로 만든다 (빈 값도 null 로 보내야 지워진다) */
    @POST("trips/{id}/itinerary") suspend fun createItem(@Path("id") tripId: String, @Body body: JsonObject): ItineraryItem
    @PUT("trips/{id}/itinerary/{itemId}") suspend fun updateItem(@Path("id") tripId: String, @Path("itemId") itemId: String, @Body body: JsonObject): ItineraryItem
    @DELETE("trips/{id}/itinerary/{itemId}") suspend fun deleteItem(@Path("id") tripId: String, @Path("itemId") itemId: String): Response<Unit>
    @POST("trips/{id}/itinerary/batch-delete") suspend fun deleteItems(@Path("id") tripId: String, @Body body: IdsBody): DeletedCount

    // 경비
    @GET("trips/{id}/expenses") suspend fun expenses(@Path("id") tripId: String): List<Expense>
    @GET("trips/{id}/expenses/{expenseId}") suspend fun expense(@Path("id") tripId: String, @Path("expenseId") id: String): Expense
    @POST("trips/{id}/expenses") suspend fun createExpense(@Path("id") tripId: String, @Body body: JsonObject): Expense
    @PUT("trips/{id}/expenses/{expenseId}") suspend fun updateExpense(@Path("id") tripId: String, @Path("expenseId") id: String, @Body body: JsonObject): Expense
    @DELETE("trips/{id}/expenses/{expenseId}") suspend fun deleteExpense(@Path("id") tripId: String, @Path("expenseId") id: String): Response<Unit>
    // 정산 (보냈어요·받았어요 기록은 사람이 표시한 것)
    @GET("trips/{id}/settlement") suspend fun settlement(@Path("id") tripId: String): Settlement
    @POST("trips/{id}/settlement/payments") suspend fun markSent(@Path("id") tripId: String, @Body body: TransferMarkBody): Settlement
    @DELETE("trips/{id}/settlement/payments/{to}") suspend fun cancelSent(@Path("id") tripId: String, @Path("to") to: String): Settlement
    @POST("trips/{id}/settlement/payments/{from}/confirm") suspend fun confirmReceived(@Path("id") tripId: String, @Path("from") from: String, @Body body: TransferMarkBody): Settlement
    @POST("trips/{id}/settlement/payments/{from}/dispute") suspend fun dispute(@Path("id") tripId: String, @Path("from") from: String): Settlement
    @POST("trips/{id}/settlement/payments/{to}/reaffirm") suspend fun reaffirm(@Path("id") tripId: String, @Path("to") to: String): Settlement
    @GET("exchange-rates") suspend fun exchangeRate(@Query("from") currency: String): ExchangeRate

    // AI (일정 초안·주변 추천). 오래 걸리는 요청은 LONG_TIMEOUT_HEADER 로 100초까지 기다린다.
    @POST("trips/{id}/itinerary/batch") suspend fun createItems(@Path("id") tripId: String, @Body body: JsonObject): List<ItineraryItem>
    @Headers("$LONG_TIMEOUT_HEADER: 1")
    @POST("trips/{id}/ai/itinerary") suspend fun generateItinerary(@Path("id") tripId: String, @Body body: AIItineraryRequest): AIItineraryDraft
    @Headers("$LONG_TIMEOUT_HEADER: 1")
    @POST("trips/{id}/ai/itinerary/places") suspend fun checkAIPlaces(@Path("id") tripId: String, @Body body: AIPlaceCheckBody): AIPlaceCheckResult
    @GET("trips/{id}/ai/itinerary/latest") suspend fun latestItinerary(@Path("id") tripId: String): AIItineraryLatest
    @DELETE("trips/{id}/ai/itinerary/latest") suspend fun discardLatestItinerary(@Path("id") tripId: String): Response<Unit>
    @GET("trips/{id}/ai/itinerary/usage") suspend fun itineraryUsage(@Path("id") tripId: String): AIItineraryUsage
    @POST("trips/{id}/ai/itinerary/confirm") suspend fun confirmItinerary(@Path("id") tripId: String): AIConfirmResponse
    @Headers("$LONG_TIMEOUT_HEADER: 1")
    @POST("trips/{id}/places/resolve") suspend fun resolvePlaces(@Path("id") tripId: String, @Body body: PlaceResolveBody): PlaceResolutions
    @GET("me/ai-usage") suspend fun aiUsage(@Query("kind") kind: String): AIUsage
    @GET("trips/{id}/recommendations") suspend fun savedRecommendations(@Path("id") tripId: String): List<SavedRecommendation>
    @GET("trips/{id}/itinerary/{itemId}/nearby") suspend fun nearbyPlaces(@Path("id") tripId: String, @Path("itemId") itemId: String): NearbyPlacesResponse
    @Headers("$LONG_TIMEOUT_HEADER: 1")
    @GET("trips/{id}/itinerary/{itemId}/recommendations")
    suspend fun recommendations(@Path("id") tripId: String, @Path("itemId") itemId: String, @Query("refresh") refresh: String? = null): RecommendationsResponse

    @GET("trips/{id}/checklist") suspend fun checklist(@Path("id") tripId: String): List<ChecklistItem>

    /** 이미 있는 이름은 서버가 건너뛰고, 새로 만든 것만 돌려준다 */
    @POST("trips/{id}/checklist/batch") suspend fun addChecklist(@Path("id") tripId: String, @Body body: ChecklistBatchBody): List<ChecklistItem>
    @PATCH("trips/{id}/checklist/{itemId}") suspend fun updateChecklist(@Path("id") tripId: String, @Path("itemId") itemId: String, @Body body: JsonObject): ChecklistItem
    @DELETE("trips/{id}/checklist/{itemId}") suspend fun deleteChecklist(@Path("id") tripId: String, @Path("itemId") itemId: String): Response<Unit>
}

/** Google 장소 검색 (서버를 거친다. Google 키는 서버에만 있다) */
interface PlaceApi {
    @GET("places/autocomplete")
    suspend fun autocomplete(
        @Query("q") query: String,
        @Query("kind") kind: String,
        @Query("session") session: String,
        @Query("lat") latitude: Double? = null,
        @Query("lng") longitude: Double? = null,
    ): SuggestionsResponse

    @GET("places/details/{id}")
    suspend fun details(@Path("id") placeId: String, @Query("session") session: String? = null, @Query("full") full: String? = null): PlaceInfo

    @GET("places/area") suspend fun area(@Query("q") destination: String): AreaResponse
}

interface FriendApi {
    @GET("friends") suspend fun overview(): FriendOverview
}

@Serializable data class UserIdBody(val userId: String)
@Serializable data class IdsBody(val ids: List<String>)
@Serializable data class DeletedCount(val deleted: Int = 0)
@Serializable data class ChecklistBatchBody(val items: List<ChecklistDraft>)
@Serializable data class SuggestionsResponse(val suggestions: List<PlaceSuggestion> = emptyList())
@Serializable data class AreaResponse(val area: PlaceArea? = null)
