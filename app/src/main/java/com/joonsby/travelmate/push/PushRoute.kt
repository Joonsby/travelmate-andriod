package com.joonsby.travelmate.push

/** 알림을 눌렀을 때 열 곳 (iOS PushRoute). 서버 알림 데이터 { type, tripId?, userId? } */
sealed interface PushRoute {
    /** 채팅·통화: 그 채팅방 */
    data class Chat(val tripId: String) : PushRoute
    /** 여행 초대·소식·전날 알림: 그 여행 */
    data class Trip(val tripId: String) : PushRoute
    /** 친구 요청·수락: 친구 탭 */
    data object Friends : PushRoute
    /** 정산: 그 여행의 정산 화면 */
    data class Settlement(val tripId: String) : PushRoute

    companion object {
        fun from(type: String?, tripId: String?): PushRoute? {
            val id = tripId?.takeIf { it.isNotBlank() }
            return when (type) {
                "chat", "call" -> id?.let(::Chat)
                "invite", "inviteAccepted", "tripNews", "tripReminder" -> id?.let(::Trip)
                "friendRequest", "friendAccepted" -> Friends
                "settlement" -> id?.let(::Settlement)
                else -> null
            }
        }

        /** 알림 종류별 채널 */
        fun channelFor(type: String?): String = when (type) {
            "chat" -> PushChannels.CHAT
            "call" -> PushChannels.CALL
            "friendRequest", "friendAccepted" -> PushChannels.FRIEND
            "settlement" -> PushChannels.SETTLEMENT
            "tripReminder", "settlementReminder" -> PushChannels.REMINDER
            else -> PushChannels.TRIP
        }
    }
}

object PushChannels {
    const val CHAT = "chat"
    const val CALL = "call"
    const val TRIP = "trip"
    const val FRIEND = "friend"
    const val SETTLEMENT = "settlement"
    const val REMINDER = "reminder"
}
