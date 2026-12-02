package com.joonsby.travelmate.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * 실시간 연결(/api/chat/ws)로 받는 패킷: "message"(새 메시지), "messageUpdated"(고치거나 지움), "read"(누가 어디까지 읽음),
 * "pin"(공지 바뀜, message 가 null 이면 내림), "call", "tripChanged", "inbox"
 */
@Serializable
data class ChatSocketPacket(
    val type: String,
    val message: ChatMessage? = null,
    val tripId: String? = null,
    val userId: String? = null,
    val lastReadMessageId: String? = null,
    /** 그룹콜 상태 (통화 단계에서 모델을 붙이기 전까지 JSON 그대로) */
    val call: JsonElement? = null,
    /** "tripChanged": 바뀐 부분 (trip | itinerary | expenses | checklist | members) */
    val scope: String? = null,
    /** "tripChanged": 바꾼 회원 */
    val by: String? = null,
    /** "inbox": 알림함의 안 읽은 알림 수 */
    val unreadCount: Int? = null,
    /** "typing": 입력 상태와 그 상태를 보낸 사용자 */
    val typing: Boolean? = null,
    val user: ChatSender? = null,
)
