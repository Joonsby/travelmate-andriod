package com.joonsby.travelmate.core.network

import com.joonsby.travelmate.core.model.AuthUser
import com.joonsby.travelmate.core.model.BlockedUser
import com.joonsby.travelmate.core.model.FriendLinkClaim
import com.joonsby.travelmate.core.model.FriendOverview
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

/** 친구·신고·차단·내 프로필·알림 설정·알림함 */
interface SocialApi {
    @GET("friends") suspend fun friends(): FriendOverview
    /** 친구 코드로 친구 요청 */
    @POST("friends/requests") suspend fun sendRequest(@Body body: FriendCodeBody): Response<Unit>
    @POST("friends/requests/{id}/accept") suspend fun accept(@Path("id") id: String): Response<Unit>
    /** 받은 요청 거절 / 보낸 요청 취소 */
    @DELETE("friends/requests/{id}") suspend fun removeRequest(@Path("id") id: String): Response<Unit>
    @DELETE("friends/{id}") suspend fun removeFriend(@Path("id") id: String): Response<Unit>
    @PUT("friends/{id}/favorite") suspend fun addFavorite(@Path("id") id: String): Response<Unit>
    @DELETE("friends/{id}/favorite") suspend fun removeFavorite(@Path("id") id: String): Response<Unit>
    /** 친구 초대 링크(코드)로 들어옴 */
    @POST("friends/invite-links/{code}/claim") suspend fun claimInviteLink(@Path("code") code: String): FriendLinkClaim

    @POST("reports") suspend fun report(@Body body: ReportBody): JsonObject
    @GET("me/blocks") suspend fun blockedUsers(): List<BlockedUser>
    @PUT("me/blocks/{id}") suspend fun block(@Path("id") id: String): Response<Unit>
    @DELETE("me/blocks/{id}") suspend fun unblock(@Path("id") id: String): Response<Unit>

    /** 닉네임·이메일·상태 메시지 중 하나 고치기 (보낸 칸만 바뀐다. null 이면 지운다) */
    @PATCH("me") suspend fun updateProfile(@Body body: JsonObject): AuthUser
    @Headers("$LONG_TIMEOUT_HEADER: 60")
    @PUT("me/profile-image") suspend fun setProfileImage(@Body jpeg: RequestBody): AuthUser
    @DELETE("me/profile-image") suspend fun clearProfileImage(): AuthUser

    // 알림 설정·알림함
    @GET("me/notifications") suspend fun notificationSettings(): com.joonsby.travelmate.core.model.NotificationSettings
    @PUT("me/notifications") suspend fun saveNotificationSettings(@Body body: com.joonsby.travelmate.core.model.NotificationSettings): com.joonsby.travelmate.core.model.NotificationSettings
    @GET("me/inbox") suspend fun inbox(): com.joonsby.travelmate.core.model.InboxPage
    @POST("me/inbox/{id}/read") suspend fun markInboxRead(@Path("id") id: String): com.joonsby.travelmate.core.model.InboxCount
    @POST("me/inbox/read-all") suspend fun markInboxAllRead(): com.joonsby.travelmate.core.model.InboxCount
    @DELETE("me/inbox/{id}") suspend fun deleteInbox(@Path("id") id: String): com.joonsby.travelmate.core.model.InboxCount
}

@Serializable data class FriendCodeBody(val code: String)
@Serializable data class ReportBody(val messageId: String? = null, val userId: String? = null, val reason: String, val detail: String? = null)
