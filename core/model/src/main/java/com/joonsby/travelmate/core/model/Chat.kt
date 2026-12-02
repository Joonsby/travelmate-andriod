package com.joonsby.travelmate.core.model

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZoneId

/** 메시지를 보낸 사람. 탈퇴한 회원의 메시지는 sender 가 null 이다. */
@Serializable
data class ChatSender(val id: String, val nickname: String, val profileImageUrl: String? = null)

/** 여행 채팅방의 메시지 한 개 (iOS ChatMessage) */
@Serializable
data class ChatMessage(
    val id: String,
    val tripId: String,
    val body: String,
    /** 앱이 보낼 때 붙인 임시 id. 보내는 중인 말풍선을 서버 메시지로 바꿀 때 쓴다. */
    val clientId: String? = null,
    val createdAt: String,
    val sender: ChatSender? = null,
    /** "text"·"system"·"itinerary"·"expense"·"settlement"·"photo"·"video"·"file"·"post"·"album"·"transfer"·"sticker" */
    val kind: String? = null,
    val payload: ChatCardPayload? = null,
    /** 마지막으로 고친 때 ("수정됨" 표시) */
    val editedAt: String? = null,
    /** 지운 메시지면 true. 내용은 서버가 "삭제된 메시지입니다."로 바꿔 보낸다. */
    val deleted: Boolean? = null,
    /** 답글이면 원래 메시지 미리보기 */
    val replyTo: ChatReply? = null,
) {
    val isSystem: Boolean get() = kind == "system"
    val isDeleted: Boolean get() = deleted == true
    val isCard: Boolean get() = !isDeleted && (kind == "itinerary" || kind == "expense" || kind == "settlement")
    val isAttachment: Boolean get() = !isDeleted && (kind == "photo" || kind == "video" || kind == "file")
    val isPost: Boolean get() = !isDeleted && kind == "post"
    val isAlbum: Boolean get() = !isDeleted && kind == "album"
    val isTransferRequest: Boolean get() = !isDeleted && kind == "transfer"
    val isSticker: Boolean get() = !isDeleted && kind == "sticker" && payload?.stickerId != null
    /** 말풍선 대신 카드·사진 등으로 그리는 메시지 (복사하지 않는다) */
    val isRichContent: Boolean get() = isCard || isAttachment || isAlbum || isTransferRequest || isSticker
    val isEdited: Boolean get() = editedAt != null && !isDeleted
    /** 고칠 수 있는 글 메시지인지 */
    val isEditableText: Boolean get() = ((kind ?: "text") == "text" || kind == "post") && !isDeleted
    /** 서버 id 순서 (보내는 중이면 0) */
    val order: Long get() = id.toLongOrNull() ?: 0L
    val createdInstant get() = TripDates.parseInstant(createdAt)
    fun localDate(zone: ZoneId = ZoneId.systemDefault()): LocalDate? = createdInstant?.atZone(zone)?.toLocalDate()
}


/** 긴 글 메시지: 말풍선에는 앞부분만 보여 주고 '전체보기'로 전체를 연다. */
object ChatLongText {
    /** 한 메시지에 보낼 수 있는 최대 글자 수 (서버와 같은 기준: 유니코드 글자 수) */
    const val MAX_CHARACTERS = 10_000
    const val PREVIEW_CHARACTERS = 500
    const val PREVIEW_LINES = 30

    /** 말풍선에 보여 줄 앞부분 (끝에 " ..."). 줄일 필요가 없으면 null */
    fun preview(text: String): String? {
        var characters = 0
        var lines = 1
        var index = 0
        while (index < text.length) {
            if (characters == PREVIEW_CHARACTERS) return cut(text, index)
            val cp = text.codePointAt(index)
            if (cp == '\n'.code) {
                lines += 1
                if (lines > PREVIEW_LINES) return cut(text, index)
            }
            characters += 1
            index += Character.charCount(cp)
        }
        return null
    }

    /** 보낼 글의 길이 (앞뒤 공백을 빼고 유니코드 글자 수로) */
    fun length(text: String): Int = text.trim().let { it.codePointCount(0, it.length) }

    private fun cut(text: String, index: Int) = text.substring(0, index).trim() + " ..."
}

/** 답글이 가리키는 원래 메시지 미리보기 */
@Serializable
data class ChatReply(
    val id: String,
    val kind: String? = null,
    val senderId: String? = null,
    val senderNickname: String? = null,
    val body: String,
    val deleted: Boolean? = null,
)

/** 공유 카드·첨부 내용. 종류에 따라 필요한 값만 채워진다. */
@Serializable
data class ChatCardPayload(
    val itemId: String? = null,
    val dayDate: String? = null,
    val startTime: String? = null,
    val placeName: String? = null,
    val address: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val memo: String? = null,
    val expenseId: String? = null,
    val amount: Int? = null,
    val category: String? = null,
    val spentOn: String? = null,
    val paidBy: String? = null,
    val paidByNickname: String? = null,
    val splitCount: Int? = null,
    val currency: String? = null,
    val originalAmount: Double? = null,
    val total: Int? = null,
    val transfers: List<ChatSettlementTransfer>? = null,
    val fileId: String? = null,
    val fileName: String? = null,
    val contentType: String? = null,
    val size: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val duration: Int? = null,
    val url: String? = null,
    val bankName: String? = null,
    val accountNumber: String? = null,
    val accountHolder: String? = null,
    val title: String? = null,
    val stickerId: String? = null,
    val items: List<ChatAlbumItem>? = null,
    val mentions: List<String>? = null,
)

@Serializable
data class ChatAlbumItem(
    val fileId: String,
    val kind: String? = null,
    val fileName: String? = null,
    val contentType: String? = null,
    val size: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val duration: Int? = null,
    val url: String? = null,
)

@Serializable
data class ChatSettlementTransfer(
    val from: String,
    val to: String,
    val amount: Int,
    val fromNickname: String? = null,
    val toNickname: String? = null,
)

/** 채팅방 정보: 지금 공지, 대화상대, 내 알림 끄기 여부 */
@Serializable
data class ChatRoomInfo(val pinnedMessage: ChatMessage? = null, val members: List<TripMember>? = null, val muted: Boolean? = null)

/** 공지 이력 한 줄 */
@Serializable
data class ChatNotice(
    val id: String,
    val pinnedAt: String,
    val unpinnedAt: String? = null,
    val pinnedBy: Pinner? = null,
    val message: ChatMessage? = null,
) {
    @Serializable
    data class Pinner(val id: String, val nickname: String)
}

/** 채팅 탭 목록의 한 줄: 여행별 채팅방 */
@Serializable
data class ChatRoomSummary(
    val tripId: String,
    val title: String,
    val destination: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val memberCount: Int = 0,
    val lastMessage: LastMessage? = null,
    val unreadCount: Int = 0,
    /** 이 방 알림을 껐는지 (안 읽은 수 배지에서 뺀다) */
    val muted: Boolean? = null,
    /** "trip" 또는 "direct"(예전 1:1, 목록에서 뺀다) */
    val kind: String? = null,
    val peer: ChatSender? = null,
    val pinned: Boolean? = null,
    val hidden: Boolean? = null,
    /** 방장이 고른 여행 표지 (없으면 여행지 대표 사진) */
    val cover: TripCover? = null,
    val createdAt: String? = null,
) {
    @Serializable
    data class LastMessage(
        val id: String,
        val body: String,
        val kind: String? = null,
        val createdAt: String,
        val senderId: String? = null,
        val senderNickname: String? = null,
    )

    val id: String get() = tripId
    val isDirect: Boolean get() = kind == "direct"
    val isPinned: Boolean get() = pinned == true
    val isHidden: Boolean get() = hidden == true
    val isMuted: Boolean get() = muted == true
    val displayTitle: String get() = if (isDirect) peer?.nickname ?: "알 수 없음" else title

    /** '지난·숨긴 채팅방'으로 접을지: 고정하지 않았고, 숨겼거나 여행이 끝나고 7일이 지났다. */
    fun isArchived(today: LocalDate = LocalDate.now()): Boolean {
        if (isHidden && !isPinned) return true
        if (isDirect || isPinned) return false
        val end = runCatching { LocalDate.parse(endDate) }.getOrNull() ?: return false
        return today.isAfter(end.plusDays(ARCHIVE_AFTER_DAYS))
    }

    companion object {
        /** 여행이 끝나고 이만큼 지나면 '지난 여행 채팅방'으로 접는다 */
        const val ARCHIVE_AFTER_DAYS = 7L
    }
}

/** 멤버 한 명이 어디까지 읽었는지 */
@Serializable
data class ChatReadPosition(val userId: String, val lastReadMessageId: String)

/** 여행 그룹콜(음성) 상태 */
@Serializable
data class TripCall(
    /** 서버에 통화 서비스가 준비돼 있는지 (없으면 통화 버튼을 숨긴다) */
    val available: Boolean = false,
    val startedAt: String? = null,
    /** 통화 중인 사람 (들어온 순서) */
    val participants: List<ChatSender> = emptyList(),
) {
    val isActive: Boolean get() = participants.isNotEmpty()
}

/** 그룹콜에 들어갈 때 받는 LiveKit 접속 주소·입장권 */
@Serializable
data class CallJoinInfo(val url: String, val token: String, val call: TripCall)
