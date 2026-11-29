package com.joonsby.travelmate.core.model

/**
 * 토스 송금 화면을 여는 딥링크 (iOS TossTransferLink).
 * supertoss://send?bank=국민은행&accountNo=123456789012&amount=35000&message=모임정산
 * 토스가 공개한 형식이 아니라 값이 채워진다는 보장이 없다. 링크를 열어도 정산 상태는 바꾸지 않는다.
 */
data class TossTransferLink(
    /** 은행 이름 (예: "국민은행", "카카오뱅크") */
    val bank: String,
    /** 숫자만 남긴 계좌번호 */
    val accountNumber: String,
    /** 원 단위 금액 */
    val amount: Int,
    val message: String?,
) {
    enum class Problem(val message: String) {
        MissingBank("받는 분이 은행을 등록하지 않았어요. 받는 분에게 계좌를 확인해 주세요."),
        MissingAccount("받는 분이 계좌번호를 등록하지 않았어요. 받는 분에게 계좌를 확인해 주세요."),
        InvalidAccount("받는 분 계좌번호가 올바르지 않아요. 받는 분에게 계좌를 다시 확인해 주세요."),
        InvalidAmount("보낼 금액이 올바르지 않아요."),
        InvalidUrl("토스로 보낼 정보를 만들지 못했어요. 계좌번호와 금액을 복사해 보내 주세요."),
    }

    /** make 의 결과: 링크 또는 만들지 못한 이유 */
    sealed interface Made {
        data class Ok(val link: TossTransferLink) : Made
        data class Failed(val problem: Problem) : Made
    }

    /** supertoss://send?bank=…&accountNo=…&amount=…&message=… (한글·공백·+ 는 퍼센트 인코딩) */
    fun url(): String {
        val items = buildList {
            add("bank" to bank)
            add("accountNo" to accountNumber)
            add("amount" to amount.toString())
            message?.let { add("message" to it) }
        }
        return "$SCHEME://send?" + items.joinToString("&") { (name, value) -> "${encode(name)}=${encode(value)}" }
    }

    companion object {
        const val SCHEME = "supertoss"
        /** 계좌번호 자릿수 (하이픈 제외) */
        val accountDigits = 8..16
        const val MAX_AMOUNT = 1_000_000_000
        /** 송금 메모 최대 글자 수 */
        const val MAX_MESSAGE_LENGTH = 10

        /** 정산 데이터로 링크를 만든다. 값이 빠졌거나 올바르지 않으면 이유를 돌려준다. */
        fun make(bank: String?, accountNumber: String?, amount: Int, message: String? = null): Made {
            val trimmedBank = bank?.trim().orEmpty()
            if (trimmedBank.isEmpty()) return Made.Failed(Problem.MissingBank)
            val raw = accountNumber?.trim().orEmpty()
            if (raw.isEmpty()) return Made.Failed(Problem.MissingAccount)
            // 하이픈·공백만 빼고, 그 밖의 글자가 있으면 잘못된 계좌로 본다.
            val stripped = raw.filter { it != '-' && it != ' ' }
            if (!stripped.all { it in '0'..'9' } || stripped.length !in accountDigits) return Made.Failed(Problem.InvalidAccount)
            if (amount <= 0 || amount > MAX_AMOUNT) return Made.Failed(Problem.InvalidAmount)
            val memo = message?.trim()?.let { takeCharacters(it, MAX_MESSAGE_LENGTH) }?.takeIf { it.isNotEmpty() }
            return Made.Ok(TossTransferLink(normalizedBank(trimmedBank), stripped, amount, memo))
        }

        /** "국민" 처럼 줄여 저장한 은행 이름을 "국민은행" 으로 맞춘다. */
        fun normalizedBank(bank: String): String {
            val short = listOf("국민", "신한", "우리", "하나", "농협", "기업", "부산", "대구", "경남", "광주", "전북", "제주", "산업", "수협", "씨티", "SC제일")
            return if (bank in short) bank + "은행" else bank
        }

        /** 글자(코드 포인트) 단위로 앞에서 count 개 */
        private fun takeCharacters(text: String, count: Int): String {
            if (text.codePointCount(0, text.length) <= count) return text
            return text.substring(0, text.offsetByCodePoints(0, count))
        }

        // iOS URLQueryAllowed 에서 & = + 를 뺀 것 (URLComponents 와 같게, + 는 %2B)
        private const val ALLOWED = "-._~!$'()*,;:@/?"

        private fun encode(value: String): String = buildString {
            for (byte in value.toByteArray(Charsets.UTF_8)) {
                val c = (byte.toInt() and 0xFF).toChar()
                if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c in ALLOWED) append(c)
                else append('%').append("%02X".format(byte.toInt() and 0xFF))
            }
        }
    }
}
