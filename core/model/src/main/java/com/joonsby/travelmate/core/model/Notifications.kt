package com.joonsby.travelmate.core.model

import kotlinx.serialization.Serializable

/** 알림 종류별 켜기·끄기 (서버 /me/notifications). 예전 서버가 보내지 않는 칸은 켜짐으로 본다. */
@Serializable
data class NotificationSettings(
    /** 채팅 새 메시지 (방별로도 끌 수 있다) */
    val chat: Boolean = true,
    /** 통화 시작 */
    val call: Boolean = true,
    /** 여행에 초대됨 */
    val invite: Boolean = true,
    /** 친구 요청·수락 */
    val friend: Boolean = true,
    /** 정산: 보냈어요·받았어요·못 받았어요 */
    val settlement: Boolean = true,
    /** 여행 소식: 새 멤버, 정산 결과 공유 */
    val tripNews: Boolean = true,
    /** 여행 시작 전날 알림 */
    val tripReminder: Boolean = true,
    /** 남은 정산 다시 알림 */
    val settlementReminder: Boolean = true,
    /** 앱 아이콘에 숫자 표시 */
    val badge: Boolean = true,
)

/** 알림함 한 줄 (홈 화면 종 아이콘. 채팅 알림은 없다) */
@Serializable
data class InboxNotification(
    val id: String,
    /** tripInvite | inviteAccepted | friendRequest | friendAccepted | memberRemoved | ownerTransferred | settlementSent | settlementDisputed */
    val kind: String,
    val body: String,
    val read: Boolean = false,
    val createdAt: String,
    val tripId: String? = null,
    val actor: ChatSender? = null,
)

@Serializable
data class InboxPage(val notifications: List<InboxNotification> = emptyList(), val unreadCount: Int = 0)

@Serializable
data class InboxCount(val unreadCount: Int = 0)
