package com.joonsby.travelmate.core.model

import kotlinx.serialization.Serializable

/** 여행 하나. 서버 `/api/trips` 응답과 키 이름이 같다. 날짜는 "YYYY-MM-DD", 시각은 ISO 8601 문자열 그대로 둔다. */
@Serializable
data class Trip(
    val id: String,
    val title: String,
    val destination: String,
    val startDate: String,
    val endDate: String,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val ownerId: String? = null,
    /** "owner"(방장) 또는 "member"(멤버) */
    val myRole: String? = null,
    /** 나를 포함한 멤버 수 */
    val memberCount: Int? = null,
    /** 휴지통 목록에서만 온다 */
    val deletedAt: String? = null,
    /** 휴지통에서 완전히 지워지는 때 (휴지통 목록에서만 온다) */
    val purgeAt: String? = null,
    /** 정산에서 내가 할 일 (보낼 돈·확인할 돈). 없으면 null */
    val settlementTodo: SettlementTodo? = null,
    /** 방장이 고른 표지. null(예전 서버도)이면 여행지 대표 사진 */
    val cover: TripCover? = null,
) {
    val isOwner: Boolean get() = myRole == "owner"
}

/** 여행 표지 사진. focusY 는 세로로 보일 위치 (0 맨 위 ~ 1 맨 아래) */
@Serializable
data class TripCover(val url: String, val attribution: String? = null, val focusY: Double = 0.5)

/** 표지 후보: 여행지 Google 사진 (name 으로 고른다) */
@Serializable
data class CoverCandidate(val name: String, val path: String, val attribution: String? = null)

@Serializable
data class CoverCandidates(val photos: List<CoverCandidate> = emptyList())

/** 표지로 고를 수 있는 채팅방 사진 */
data class CoverChatPhoto(val fileId: String, val url: String)

@Serializable
data class TripMember(
    val id: String,
    val nickname: String,
    val profileImageUrl: String? = null,
    /** "owner" 또는 "member" */
    val role: String = "member",
    val statusMessage: String? = null,
) {
    val isOwner: Boolean get() = role == "owner"
}

/** 정산을 마치고 나간 멤버. 경비·정산에 이름이 남아 있다 */
@Serializable
data class FormerMember(val id: String, val nickname: String, val profileImageUrl: String? = null, val leftAt: String? = null)

/** 여행 상세: 서버는 여행 필드와 members 를 한 객체에 함께 보낸다. formerMembers 는 예전 서버에 없다. */
data class TripDetail(val trip: Trip, val members: List<TripMember>, val formerMembers: List<FormerMember> = emptyList())

@Serializable
data class TripDraft(val title: String, val destination: String, val startDate: String, val endDate: String)

/** 날짜별 일정 한 개 */
@Serializable
data class ItineraryItem(
    val id: String,
    val dayDate: String,
    /** "HH:MM". 시간 없는 일정은 null */
    val startTime: String? = null,
    val title: String,
    val placeName: String? = null,
    val address: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val memo: String? = null,
) {
    val hasCoordinate: Boolean get() = latitude != null && longitude != null
}

/** 일정 만들기·수정 입력값. 값이 없는 항목도 null 로 보내야 수정할 때 지워진다 (TripApi 가 null 을 그대로 보낸다). */
data class ItineraryDraft(
    val dayDate: String,
    val startTime: String?,
    val title: String,
    val placeName: String?,
    val address: String?,
    val latitude: Double?,
    val longitude: Double?,
    val memo: String?,
)

@Serializable
enum class ChecklistKind(val title: String) {
    @kotlinx.serialization.SerialName("packing") Packing("준비물"),
    @kotlinx.serialization.SerialName("todo") Todo("할 일"),
}

/** 준비물·할 일 체크리스트 항목. 멤버 모두가 함께 추가하고 체크한다. */
@Serializable
data class ChecklistItem(
    val id: String,
    val kind: ChecklistKind,
    val title: String,
    /** 담당자. null 이면 다 같이 */
    val assigneeId: String? = null,
    val done: Boolean = false,
    val doneBy: String? = null,
    val doneAt: String? = null,
    val createdBy: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class ChecklistDraft(val title: String, val kind: ChecklistKind, val assigneeId: String? = null)

/** 체크리스트 항목 수정: 보낸 값만 바뀐다. [assigneeSet] 이 true 면 assigneeId(null 이면 담당 없음)를 보낸다. */
data class ChecklistChange(
    val title: String? = null,
    val done: Boolean? = null,
    val assigneeSet: Boolean = false,
    val assigneeId: String? = null,
)

@Serializable
data class Friend(
    val id: String,
    val nickname: String,
    val profileImageUrl: String? = null,
    val statusMessage: String? = null,
    val favorite: Boolean? = null,
) {
    val isFavorite: Boolean get() = favorite == true
}

@Serializable
data class FriendRequest(val id: String, val user: Friend)

@Serializable
data class FriendOverview(
    val code: String,
    val friends: List<Friend> = emptyList(),
    val incoming: List<FriendRequest> = emptyList(),
    val outgoing: List<FriendRequest> = emptyList(),
)

/** 장소 검색 종류: 가게·명소·주소(place) 또는 도시·지역·나라(region) */
enum class PlaceSearchKind(val serverName: String) { Place("place"), Region("region") }

/** 장소 자동완성 후보 (Google). 고르면 placeId 로 좌표·주소를 받아 온다. */
@Serializable
data class PlaceSuggestion(val placeId: String, val title: String, val subtitle: String? = null)

@Serializable
data class PlacePhoto(
    /** "/places/photo?..." (API 기본 주소 뒤에 붙여 연다) */
    val path: String,
    /** 사진 촬영자 표기 (Google 사진은 표기가 필수) */
    val attribution: String? = null,
)

/** Google 장소 정보. 검색으로 고른 장소는 이름·주소·좌표만, full 로 받으면 종류·평점·영업시간·전화·사진까지 */
@Serializable
data class PlaceInfo(
    val name: String,
    val address: String? = null,
    val latitude: Double,
    val longitude: Double,
    val googlePlaceId: String? = null,
    val googleMapsUri: String? = null,
    val type: String? = null,
    val rating: Double? = null,
    val ratingCount: Int? = null,
    val openNow: Boolean? = null,
    val openingHours: List<String>? = null,
    val phone: String? = null,
    val photos: List<PlacePhoto>? = null,
)

/** 여행지의 중심·크기·대표 사진 */
@Serializable
data class PlaceArea(val center: LatLng, val radiusMeters: Double = 0.0, val photo: PlacePhoto? = null)

@Serializable
data class LatLng(val latitude: Double, val longitude: Double)

/** 검색으로 고른 장소 (좌표가 없으면 NaN 대신 null) */
data class ResolvedPlace(val name: String, val address: String?, val latitude: Double?, val longitude: Double?)

/** 채팅·초대에 쓰는 사람 정보 */
@Serializable
data class Person(val id: String, val nickname: String, val profileImageUrl: String? = null)

/** 내가 받은 여행 초대. 수락하면 멤버가 된다. */
@Serializable
data class TripInvitation(val id: String, val trip: TripInfo, val inviter: Person, val createdAt: String? = null) {
    /** 아직 멤버가 아니라 간단한 정보만 온다 */
    @Serializable
    data class TripInfo(
        val id: String,
        val title: String,
        val destination: String,
        val startDate: String,
        val endDate: String,
        val memberCount: Int? = null,
    )
}

/** 이 여행에서 수락을 기다리는 초대 (멤버 탭) */
@Serializable
data class PendingTripInvitation(val id: String, val invitee: Person, val inviter: Person, val createdAt: String? = null)

/** 여행 초대 링크 (초대 코드 6자리, 7일 동안 쓸 수 있다) */
@Serializable
data class TripInviteLink(val code: String, val url: String, val expiresAt: String? = null)

/** 일정 장소의 Google 사진 목록 (GET /trips/:id/itinerary/:itemId/photos) */
@Serializable
data class PlacePhotos(val photos: List<PlacePhoto> = emptyList())
