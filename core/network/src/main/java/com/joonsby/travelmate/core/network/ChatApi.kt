package com.joonsby.travelmate.core.network

import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.core.model.ChatNotice
import com.joonsby.travelmate.core.model.ChatReadPosition
import com.joonsby.travelmate.core.model.ChatRoomInfo
import com.joonsby.travelmate.core.model.ChatRoomSummary
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** 여행별 단체 채팅 API (iOS ChatService). 첨부·그룹콜은 다음 단계에서 붙인다. */
interface ChatApi {
    @GET("chats") suspend fun chats(): List<ChatRoomSummary>

    /** before: 이 메시지보다 이전 것, after: 이 메시지 이후 것. 둘 다 없으면 최신 메시지 */
    @GET("trips/{id}/messages")
    suspend fun messages(@Path("id") tripId: String, @Query("before") before: String?, @Query("after") after: String?, @Query("limit") limit: Int): List<ChatMessage>

    @POST("trips/{id}/messages") suspend fun send(@Path("id") tripId: String, @Body body: ChatSendBody): ChatMessage
    @PATCH("trips/{id}/messages/{mid}") suspend fun edit(@Path("id") tripId: String, @Path("mid") messageId: String, @Body body: ChatEditBody): ChatMessage
    @DELETE("trips/{id}/messages/{mid}") suspend fun delete(@Path("id") tripId: String, @Path("mid") messageId: String): ChatMessage
    @POST("trips/{id}/messages/read") suspend fun markRead(@Path("id") tripId: String, @Body body: ChatMessageIdBody): Response<Unit>
    @GET("trips/{id}/messages/reads") suspend fun reads(@Path("id") tripId: String): List<ChatReadPosition>
    @GET("trips/{id}/messages/search")
    suspend fun search(@Path("id") tripId: String, @Query("q") keyword: String?, @Query("senderId") senderId: String?): List<ChatMessage>

    @GET("trips/{id}/chat") suspend fun roomInfo(@Path("id") tripId: String): ChatRoomInfo
    @PUT("trips/{id}/chat/pin") suspend fun pin(@Path("id") tripId: String, @Body body: ChatMessageIdBody): ChatRoomInfo
    @DELETE("trips/{id}/chat/pin") suspend fun unpin(@Path("id") tripId: String): ChatRoomInfo
    @GET("trips/{id}/chat/notices") suspend fun notices(@Path("id") tripId: String): List<ChatNotice>
    @PUT("trips/{id}/chat/mute") suspend fun mute(@Path("id") tripId: String, @Body body: ChatMuteBody): Response<Unit>
    @PUT("trips/{id}/chat/hidden") suspend fun hide(@Path("id") tripId: String, @Body body: ChatHiddenBody): Response<Unit>
    @PUT("chats/{id}/pinned") suspend fun pinRoom(@Path("id") tripId: String, @Body body: ChatPinnedBody): Response<Unit>
}

/**
 * 보내기 본문. 글: body. 공유 카드: kind + targetId. 게시글: kind="post" + body. 답글: replyToId.
 * clientId 는 같은 메시지를 두 번 저장하지 않게 하는 임시 id
 */
@Serializable
data class ChatSendBody(
    val body: String? = null,
    val clientId: String,
    val replyToId: String? = null,
    val kind: String? = null,
    val targetId: String? = null,
    val stickerId: String? = null,
)

@Serializable data class ChatEditBody(val body: String)
@Serializable data class ChatMessageIdBody(val messageId: String)
@Serializable data class ChatMuteBody(val muted: Boolean)
@Serializable data class ChatHiddenBody(val hidden: Boolean)
@Serializable data class ChatPinnedBody(val pinned: Boolean)
