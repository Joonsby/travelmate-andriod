package com.joonsby.travelmate.core.model

/** 여행 초대 코드 (영문·숫자 6자리, 헷갈리는 0·O·1·I 는 없다). iOS TripInviteLinkParser */
object TripInviteCode {
    const val LENGTH = 6
    const val ALLOWED = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val HOST = "api-travelmate.fit-plate.com"
    private val pattern = Regex("^[A-HJ-NP-Z2-9]{6}$")

    /** 입력한 코드(공백·소문자·하이픈 허용) → 대문자 6자리, 형식이 아니면 null */
    fun normalized(text: String): String? =
        text.uppercase().filter { !it.isWhitespace() && it != '-' }.takeIf { pattern.matches(it) }

    /** 입력칸에 넣을 글자만 남긴다 (허용 글자, 최대 6자) */
    fun typed(text: String): String = text.uppercase().filter { it in ALLOWED }.take(LENGTH)

    /** 초대 링크(https://…/trip-invite/<코드>, travelmate://trip-invite/<코드>)면 코드, 아니면 null */
    fun fromLink(text: String): String? {
        val link = text.trim()
        val raw = Regex("^https://$HOST/trip-invite/([^/?#]+)/?$", RegexOption.IGNORE_CASE).find(link)?.groupValues?.get(1)
            ?: Regex("^travelmate://trip-invite/([^/?#]+)/?$", RegexOption.IGNORE_CASE).find(link)?.groupValues?.get(1)
        return raw?.let(::normalized)
    }

    /** 붙여넣은 글: 링크면 코드만 꺼내고, 아니면 입력칸 규칙대로 */
    fun pasted(text: String): String = fromLink(text) ?: typed(text)
}
