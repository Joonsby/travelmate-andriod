package com.joonsby.travelmate.core.model

import kotlinx.serialization.Serializable
import java.util.Locale

/** 정산 받을 계좌. 같은 여행 멤버에게만 보인다. tossId·kakaoPayLink 는 입력 칸이 없지만 지우지 않도록 그대로 주고받는다. */
@Serializable
data class PayoutMethod(
    val userId: String,
    val tossId: String? = null,
    val kakaoPayLink: String? = null,
    val bankName: String? = null,
    val accountNumber: String? = null,
    val accountHolder: String? = null,
) {
    /** 은행과 계좌번호를 모두 등록했는지 */
    val hasAccount: Boolean
        get() = !bankName.isNullOrBlank() && !accountNumber.isNullOrBlank()

    /** 보낼 때 쓸 계좌가 없으면 true */
    val isEmpty: Boolean get() = !hasAccount

    /** 은행 앱에 붙여 넣기 좋은 글: "카카오뱅크 3333-01-1234567 (홍길동) 32,000원" */
    fun accountText(amount: Int): String? {
        val bank = bankName ?: return null
        val number = accountNumber ?: return null
        val holder = accountHolder?.let { " ($it)" }.orEmpty()
        return "$bank $number$holder ${String.format(Locale.KOREA, "%,d", amount)}원"
    }
}

/** 받을 방법 저장 (빈 값은 서버가 지움) */
@Serializable
data class PayoutDraft(
    val tossId: String,
    val kakaoPayLink: String,
    val bankName: String,
    val accountNumber: String,
    val accountHolder: String,
) {
    companion object {
        val Empty = PayoutDraft("", "", "", "", "")
    }
}
