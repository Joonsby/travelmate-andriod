package com.joonsby.travelmate.core.model

import kotlinx.serialization.Serializable

/** 신고 사유. serverName 은 서버 `POST /reports` 의 reason 과 같다. */
enum class ReportReason(val serverName: String, val title: String) {
    Spam("spam", "스팸·광고"),
    Abuse("abuse", "욕설·괴롭힘"),
    Sexual("sexual", "음란물·성적인 내용"),
    Violence("violence", "폭력·위협"),
    Hate("hate", "혐오·차별 표현"),
    Illegal("illegal", "불법 정보·사기"),
    Impersonation("impersonation", "다른 사람 사칭"),
    Other("other", "기타"),
}

/** 신고할 대상: 채팅 메시지(보낸 사람 포함) 또는 사용자(프로필) */
sealed interface ReportTarget {
    /** 신고되는 사람 */
    val user: ChatSender

    data class Message(val id: String, val sender: ChatSender) : ReportTarget {
        override val user: ChatSender get() = sender
    }

    data class User(override val user: ChatSender) : ReportTarget
}

/** 차단한 사용자 (설정 > 차단한 사용자) */
@Serializable
data class BlockedUser(val id: String, val nickname: String, val profileImageUrl: String? = null)

/** 친구 초대 링크로 들어왔을 때 서버가 한 일 */
@Serializable
data class FriendLinkClaim(
    /** requested(링크를 보낸 사람의 친구 요청이 와 있다) | accepted(바로 친구가 됐다) | friends(이미 친구) */
    val status: String,
    val requestId: String? = null,
    val user: Friend,
)

/** 내 정보 고치기: 하나씩 바꾼다. null 이면 지운다 (닉네임은 지울 수 없다) */
sealed interface ProfileChange {
    data class Nickname(val value: String) : ProfileChange
    data class Email(val value: String?) : ProfileChange
    data class StatusMessage(val value: String?) : ProfileChange
}
