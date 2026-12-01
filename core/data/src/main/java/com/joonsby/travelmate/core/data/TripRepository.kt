package com.joonsby.travelmate.core.data

import com.joonsby.travelmate.core.model.PlacePhoto
import com.joonsby.travelmate.core.model.*
import com.joonsby.travelmate.core.model.ChecklistChange
import com.joonsby.travelmate.core.model.ChecklistDraft
import com.joonsby.travelmate.core.model.ChecklistItem
import com.joonsby.travelmate.core.model.FormerMember
import com.joonsby.travelmate.core.model.Friend
import com.joonsby.travelmate.core.model.ItineraryDraft
import com.joonsby.travelmate.core.model.ItineraryItem
import com.joonsby.travelmate.core.model.LatLng
import com.joonsby.travelmate.core.model.PendingTripInvitation
import com.joonsby.travelmate.core.model.Person
import com.joonsby.travelmate.core.model.PlaceArea
import com.joonsby.travelmate.core.model.PlaceInfo
import com.joonsby.travelmate.core.model.PlaceSearchKind
import com.joonsby.travelmate.core.model.PlaceSuggestion
import com.joonsby.travelmate.core.model.Trip
import com.joonsby.travelmate.core.model.TripDetail
import com.joonsby.travelmate.core.model.TripDraft
import com.joonsby.travelmate.core.model.TripInvitation
import com.joonsby.travelmate.core.model.TripInviteLink
import com.joonsby.travelmate.core.model.TripMember
import com.joonsby.travelmate.core.network.ApiConfig
import com.joonsby.travelmate.core.network.ApiError
import com.joonsby.travelmate.core.network.ApiJson
import com.joonsby.travelmate.core.network.ChecklistBatchBody
import com.joonsby.travelmate.core.network.FriendApi
import com.joonsby.travelmate.core.network.IdsBody
import com.joonsby.travelmate.core.network.PlaceApi
import com.joonsby.travelmate.core.network.TripApi
import com.joonsby.travelmate.core.network.UserIdBody
import com.joonsby.travelmate.core.network.apiCall
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

/** 여행·일정·체크리스트·멤버 API. 실패는 모두 [ApiError] 로 던진다. 프로필 사진 주소는 절대 주소로 바꿔 돌려준다. */
@Singleton
class TripRepository @Inject constructor(
    private val api: TripApi,
    private val friendApi: FriendApi,
    private val config: ApiConfig,
) {
    suspend fun trips(): List<Trip> = apiCall { api.trips().map(::absolute) }
    suspend fun trip(id: String): TripDetail = apiCall { detail(api.trip(id)) }
    suspend fun create(draft: TripDraft): TripDetail = apiCall { detail(api.create(draft)) }
    suspend fun update(id: String, draft: TripDraft): TripDetail = apiCall { detail(api.update(id, draft)) }
    suspend fun moveToTrash(id: String) = apiCall { api.delete(id).requireSuccess() }

    suspend fun trash(): List<Trip> = apiCall { api.trash().map(::absolute) }
    suspend fun restore(id: String): TripDetail = apiCall { detail(api.restore(id)) }
    suspend fun deletePermanently(id: String) = apiCall { api.deletePermanently(id).requireSuccess() }

    // 표지 사진 (방장만)
    suspend fun coverCandidates(tripId: String): List<CoverCandidate> =
        apiCall { api.coverCandidates(tripId).photos.map { it.copy(path = config.resolve(it.path) ?: it.path) } }
    suspend fun uploadCover(tripId: String, jpeg: ByteArray, focusY: Double): TripDetail =
        apiCall { detail(api.uploadCover(tripId, focusY, jpeg.toRequestBody("image/jpeg".toMediaType()))) }
    suspend fun chooseCover(tripId: String, focusY: Double, photoName: String? = null, fileId: String? = null): TripDetail =
        apiCall { detail(api.chooseCover(tripId, coverBody(focusY, photoName, fileId))) }
    suspend fun resetCover(tripId: String): TripDetail = apiCall { detail(api.resetCover(tripId)) }

    /** 채팅방에 올라온 사진 (앨범 안의 사진 포함, 동영상 제외) */
    suspend fun coverChatPhotos(tripId: String): List<CoverChatPhoto> = apiCall {
        api.chatMedia(tripId).filterNot { it.isDeleted }.flatMap { message ->
            when (message.kind) {
                "photo" -> listOfNotNull(message.payload?.let { p -> p.fileId?.let { id -> p.url?.let { CoverChatPhoto(id, it) } } })
                "album" -> message.payload?.items.orEmpty().filter { it.kind != "video" && it.url != null }.map { CoverChatPhoto(it.fileId, it.url!!) }
                else -> emptyList()
            }
        }.map { it.copy(url = config.resolve(it.url) ?: it.url) }
    }

    suspend fun addMember(tripId: String, userId: String): List<TripMember> =
        apiCall { api.addMember(tripId, UserIdBody(userId)).map(::absolute) }
    suspend fun removeMember(tripId: String, userId: String) = apiCall { api.removeMember(tripId, userId).requireSuccess() }
    suspend fun transferOwnership(tripId: String, userId: String): List<TripMember> =
        apiCall { api.transferOwnership(tripId, UserIdBody(userId)).map(::absolute) }

    // 여행 초대
    suspend fun myInvitations(): List<TripInvitation> = apiCall { api.myInvitations().map { it.copy(inviter = absolute(it.inviter)) } }
    suspend fun acceptInvitation(id: String): Trip = apiCall { absolute(api.acceptInvitation(id)) }
    suspend fun declineInvitation(id: String) = apiCall { api.declineInvitation(id).requireSuccess() }
    suspend fun tripInvitations(tripId: String): List<PendingTripInvitation> =
        apiCall { api.tripInvitations(tripId).map { it.copy(invitee = absolute(it.invitee), inviter = absolute(it.inviter)) } }
    suspend fun cancelInvitation(tripId: String, id: String) = apiCall { api.cancelInvitation(tripId, id).requireSuccess() }
    suspend fun inviteLink(tripId: String): TripInviteLink = apiCall { api.inviteLink(tripId) }
    suspend fun revokeInviteLink(tripId: String) = apiCall { api.revokeInviteLink(tripId).requireSuccess() }
    suspend fun claimInviteLink(code: String): TripInvitation = apiCall { api.claimInviteLink(code).let { it.copy(inviter = absolute(it.inviter)) } }

    suspend fun itinerary(tripId: String): List<ItineraryItem> = apiCall { api.itinerary(tripId) }

    /** 일정 장소의 Google 사진 (주소는 절대 주소로 바꿔 돌려준다) */
    suspend fun placePhotos(tripId: String, itemId: String): List<PlacePhoto> =
        apiCall { api.placePhotos(tripId, itemId).photos.map { it.copy(path = config.resolve(it.path) ?: it.path) } }
    suspend fun createItem(tripId: String, draft: ItineraryDraft): ItineraryItem = apiCall { api.createItem(tripId, itineraryBody(draft)) }
    suspend fun updateItem(tripId: String, id: String, draft: ItineraryDraft): ItineraryItem =
        apiCall { api.updateItem(tripId, id, itineraryBody(draft)) }
    suspend fun deleteItem(tripId: String, id: String) = apiCall { api.deleteItem(tripId, id).requireSuccess() }
    suspend fun deleteItems(tripId: String, ids: List<String>) { apiCall { api.deleteItems(tripId, IdsBody(ids)) } }

    // 경비

    suspend fun expenses(tripId: String): List<Expense> = apiCall { api.expenses(tripId) }
    suspend fun expense(tripId: String, id: String): Expense = apiCall { api.expense(tripId, id) }
    suspend fun createExpense(tripId: String, draft: ExpenseDraft): Expense = apiCall { api.createExpense(tripId, expenseBody(draft)) }
    suspend fun updateExpense(tripId: String, id: String, draft: ExpenseDraft): Expense = apiCall { api.updateExpense(tripId, id, expenseBody(draft)) }
    suspend fun deleteExpense(tripId: String, id: String) = apiCall { api.deleteExpense(tripId, id).requireSuccess() }
    suspend fun settlement(tripId: String): Settlement = apiCall { api.settlement(tripId) }
    suspend fun markSent(tripId: String, to: String, amount: Int): Settlement = apiCall { api.markSent(tripId, TransferMarkBody(to, amount)) }
    suspend fun cancelSent(tripId: String, to: String): Settlement = apiCall { api.cancelSent(tripId, to) }
    suspend fun confirmReceived(tripId: String, from: String, amount: Int): Settlement = apiCall { api.confirmReceived(tripId, from, TransferMarkBody(null, amount)) }
    suspend fun dispute(tripId: String, from: String): Settlement = apiCall { api.dispute(tripId, from) }
    suspend fun reaffirm(tripId: String, to: String): Settlement = apiCall { api.reaffirm(tripId, to) }
    suspend fun exchangeRate(currency: String): ExchangeRate = apiCall { api.exchangeRate(currency) }

    // AI

    /** 여러 일정을 한 번에 저장 (AI 초안에서 고른 일정) */
    suspend fun createItems(tripId: String, drafts: List<ItineraryDraft>): List<ItineraryItem> =
        apiCall { api.createItems(tripId, buildJsonObject { put("items", JsonArray(drafts.map(::itineraryBody))) }) }
    suspend fun generateItinerary(tripId: String, request: AIItineraryRequest): AIItineraryDraft = apiCall { api.generateItinerary(tripId, request) }
    suspend fun checkAIPlaces(tripId: String, items: List<AIPlaceCheckItem>): AIPlaceCheckResult =
        apiCall { api.checkAIPlaces(tripId, AIPlaceCheckBody(items)) }
    suspend fun latestItinerary(tripId: String): AIItineraryLatest = apiCall { api.latestItinerary(tripId) }
    suspend fun discardLatestItinerary(tripId: String) { apiCall { api.discardLatestItinerary(tripId).requireSuccess() } }
    suspend fun itineraryUsage(tripId: String): AIItineraryUsage = apiCall { api.itineraryUsage(tripId) }
    suspend fun confirmItinerary(tripId: String): AIItineraryUsage = apiCall { api.confirmItinerary(tripId).let { AIItineraryUsage(it.usage, it.tripUsage) } }
    suspend fun resolvePlaces(tripId: String, names: List<String>, near: LatLng?): List<PlaceResolution> =
        apiCall { api.resolvePlaces(tripId, PlaceResolveBody(names, near)).places }
    suspend fun aiUsage(feature: AIFeature): AIUsage = apiCall { api.aiUsage(feature.serverName) }
    suspend fun savedRecommendations(tripId: String): List<SavedRecommendation> =
        apiCall { api.savedRecommendations(tripId).map { it.copy(recommendations = it.recommendations.map(::absolute), others = it.others?.map(::absolute)) } }
    suspend fun nearbyPlaces(tripId: String, itemId: String): NearbyPlacesResponse = apiCall {
        api.nearbyPlaces(tripId, itemId).let { it.copy(places = it.places.map(::absolute), result = it.result?.let(::absolute)) }
    }
    suspend fun recommendations(tripId: String, itemId: String, refresh: Boolean): RecommendationsResponse =
        apiCall { absolute(api.recommendations(tripId, itemId, if (refresh) "1" else null)) }

    private fun absolute(place: PlaceRecommendation) = place.copy(photo = place.photo?.let { it.copy(path = config.resolve(it.path) ?: it.path) })
    private fun absolute(response: RecommendationsResponse) =
        response.copy(recommendations = response.recommendations.map(::absolute), others = response.others?.map(::absolute))

    suspend fun checklist(tripId: String): List<ChecklistItem> = apiCall { api.checklist(tripId) }
    suspend fun addChecklist(tripId: String, drafts: List<ChecklistDraft>): List<ChecklistItem> =
        apiCall { api.addChecklist(tripId, ChecklistBatchBody(drafts)) }
    suspend fun updateChecklist(tripId: String, id: String, change: ChecklistChange): ChecklistItem =
        apiCall { api.updateChecklist(tripId, id, checklistBody(change)) }
    suspend fun deleteChecklist(tripId: String, id: String) = apiCall { api.deleteChecklist(tripId, id).requireSuccess() }

    /** 친구 목록 (즐겨찾는 친구 먼저) */
    suspend fun friends(): List<Friend> = apiCall {
        val all = friendApi.overview().friends.map { it.copy(profileImageUrl = config.resolve(it.profileImageUrl)) }
        all.filter { it.isFavorite } + all.filterNot { it.isFavorite }
    }

    private fun detail(json: JsonObject): TripDetail {
        val trip = absolute(ApiJson.decodeFromJsonElement(Trip.serializer(), json))
        val members = json["members"]?.let { ApiJson.decodeFromJsonElement(ListSerializer(TripMember.serializer()), it) }.orEmpty()
        val former = json["formerMembers"]?.let { ApiJson.decodeFromJsonElement(ListSerializer(FormerMember.serializer()), it) }.orEmpty()
        return TripDetail(trip, members.map(::absolute), former.map { it.copy(profileImageUrl = config.resolve(it.profileImageUrl)) })
    }

    private fun absolute(trip: Trip) = trip.copy(cover = trip.cover?.let { it.copy(url = config.resolve(it.url) ?: it.url) })
    private fun absolute(member: TripMember) = member.copy(profileImageUrl = config.resolve(member.profileImageUrl))
    private fun absolute(person: Person) = person.copy(profileImageUrl = config.resolve(person.profileImageUrl))

    companion object {
        /** 일정 본문. 비어 있는 값도 null 로 보낸다 (수정할 때 지워지게). */
        fun itineraryBody(draft: ItineraryDraft): JsonObject = buildJsonObject {
            put("dayDate", draft.dayDate)
            put("startTime", draft.startTime)
            put("title", draft.title)
            put("placeName", draft.placeName)
            put("address", draft.address)
            put("latitude", draft.latitude)
            put("longitude", draft.longitude)
            put("memo", draft.memo)
        }

        /** 경비 본문. 원화면 amount, 외화면 원래 금액·환율을 보낸다. 날짜는 없어도 null 로 보낸다 (지우기). */
        fun expenseBody(draft: ExpenseDraft): JsonObject = buildJsonObject {
            put("title", draft.title)
            put("currency", draft.currency)
            if (draft.currency == "KRW") put("amount", draft.amount)
            else {
                draft.originalAmount?.let { put("originalAmount", it) }
                draft.exchangeRate?.let { put("exchangeRate", it) }
            }
            put("category", draft.category.serverName)
            put("paidBy", draft.paidBy)
            put("spentOn", draft.spentOn)
            put("shares", JsonArray(draft.shares.map { buildJsonObject { put("userId", it.userId); put("fixed", it.fixed); put("amount", it.amount) } }))
            draft.updatedAt?.let { put("updatedAt", it) }
        }

        /** 표지 고르기 본문. 후보 사진(photoName)·채팅방 사진(fileId)이 없으면 위치만 바꾼다 */
        fun coverBody(focusY: Double, photoName: String? = null, fileId: String? = null): JsonObject = buildJsonObject {
            photoName?.let { put("photoName", it) }
            fileId?.let { put("fileId", it) }
            put("focusY", focusY)
        }

        /** 체크리스트 수정 본문. 바꾸는 값만 보낸다. 담당자는 null(담당 없음)도 보내야 해서 따로 표시한다. */
        fun checklistBody(change: ChecklistChange): JsonObject = buildJsonObject {
            change.title?.let { put("title", it) }
            change.done?.let { put("done", it) }
            if (change.assigneeSet) put("assigneeId", change.assigneeId?.let(::JsonPrimitive) ?: JsonNull)
        }
    }
}

/** Google 장소 검색 (서버를 거친다) */
@Singleton
class PlaceRepository @Inject constructor(private val api: PlaceApi, private val config: ApiConfig) {
    private val areas = mutableMapOf<String, PlaceArea?>()

    suspend fun autocomplete(query: String, kind: PlaceSearchKind, near: LatLng?, session: String): List<PlaceSuggestion> =
        apiCall { api.autocomplete(query, kind.serverName, session, near?.latitude, near?.longitude).suggestions }

    suspend fun details(placeId: String, session: String?, full: Boolean): PlaceInfo =
        apiCall { api.details(placeId, session, if (full) "1" else null) }

    /** 여행지의 중심·대표 사진. 같은 여행지는 한 번만 묻는다. 못 찾으면 null */
    suspend fun area(destination: String): PlaceArea? {
        val key = destination.trim().lowercase()
        synchronized(areas) { if (areas.containsKey(key)) return areas[key] }
        val area = apiCall { api.area(destination).area }
        synchronized(areas) { areas[key] = area }
        return area
    }

    /** "/places/photo?..." 같은 상대 경로를 절대 주소로 */
    fun absoluteUrl(path: String?): String? = config.resolve(path)
}

/** 204 같은 빈 응답: 실패면 서버 오류로 바꾼다 */
fun Response<*>.requireSuccess() {
    if (!isSuccessful) throw ApiError.fromResponse(code(), errorBody()?.string())
}
