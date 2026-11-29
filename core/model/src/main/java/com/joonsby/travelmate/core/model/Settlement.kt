package com.joonsby.travelmate.core.model

import kotlinx.serialization.Serializable

/**
 * 정산 계산 결과 (iOS Settlement). 실제 송금 여부가 아니라, 지금 경비로 계산한 "누가 누구에게 얼마를 보내면 되는지"다.
 * 보냈어요/받았어요는 사람이 표시한 기록이다.
 */
@Serializable
data class Settlement(
    /** 여행 전체 지출 (원화) */
    val total: Int = 0,
    val balances: List<Balance> = emptyList(),
    /** 송금 횟수가 적도록 묶은 보낼 돈 목록 */
    val transfers: List<Transfer> = emptyList(),
    val currency: String? = null,
) {
    @Serializable
    data class Balance(
        val userId: String,
        /** 총 결제 금액 */
        val paid: Int,
        /** 총 부담 금액 */
        val owed: Int,
        /** 결제 - 부담. 받을 돈(+) / 보낼 돈(-) */
        val balance: Int,
    )

    @Serializable
    data class Transfer(val from: String, val to: String, val amount: Int, val payment: Payment? = null) {
        /** 지금 금액 기준의 상태. 표시한 뒤 경비가 바뀌어 금액이 달라졌으면 아직 안 보낸 것으로 본다. */
        val state: PaymentState
            get() {
                val p = payment ?: return PaymentState.Pending
                if (p.amountChanged == true) return PaymentState.Pending
                return when (p.status) {
                    "sent" -> PaymentState.Sent
                    "confirmed" -> PaymentState.Confirmed
                    "disputed" -> PaymentState.Disputed
                    else -> PaymentState.Pending
                }
            }

        /** 정산이 끝난 것으로 보는지 (보냈다고 했거나 받았다고 확인함) */
        val isDone: Boolean get() = state == PaymentState.Sent || state == PaymentState.Confirmed
        val id: String get() = "$from>$to"
    }

    /** 송금 한 건의 기록 (사람이 표시한 것) */
    @Serializable
    data class Payment(
        /** "sent" | "confirmed" | "disputed" */
        val status: String,
        val amount: Double = 0.0,
        val sentAt: String? = null,
        val confirmedAt: String? = null,
        /** 표시한 뒤 경비가 바뀌어 지금 계산한 금액과 다른지 */
        val amountChanged: Boolean? = null,
        /** "못 받았어요"를 받은 횟수 */
        val disputeCount: Int? = null,
        /** 보낸 사람이 "보낸 게 맞아요"라고 다시 말한 때 */
        val reaffirmedAt: String? = null,
        /** "못 받았어요"가 여러 번 오가 두 사람이 직접 확인해야 하는지 */
        val needsTalk: Boolean? = null,
        /** 누가 언제 무엇을 눌렀는지 (오래된 것부터) */
        val history: List<Event>? = null,
    ) {
        /** 한 번 더 "못 받았어요"를 하면 더 주고받지 않게 되는지 (서버 DISPUTE_LIMIT 2) */
        val isLastDispute: Boolean get() = (disputeCount ?: 0) >= 1

        @Serializable
        data class Event(
            /** sent | cancelled | confirmed | disputed | reaffirmed */
            val kind: String,
            val actorId: String,
            val amount: Double? = null,
            val at: String,
        )
    }

    enum class PaymentState { Pending, Sent, Confirmed, Disputed }

    /** 끝난 송금 수 (진행 막대) */
    val doneCount: Int get() = transfers.count { it.isDone }

    fun balance(userId: String) = balances.firstOrNull { it.userId == userId } ?: Balance(userId, 0, 0, 0)
    fun outgoing(userId: String) = transfers.filter { it.from == userId }
    fun incoming(userId: String) = transfers.filter { it.to == userId }

    /**
     * 이 정산에서 내가 할 일. 서버가 여행 목록에 붙이는 settlementTodo 와 같은 규칙이다.
     * 보낼 돈: 아직 안 보냈거나, 못 받았다는 답을 받은 것. 확인할 돈: 나에게 보냈다고 했는데 내가 아직 확인하지 않은 것.
     */
    fun todo(userId: String?): SettlementTodo? {
        if (userId.isNullOrEmpty()) return null
        val toSend = transfers.count { it.from == userId && (it.state == PaymentState.Pending || it.state == PaymentState.Disputed) }
        // 직접 확인할 차례(못 받았어요가 두 번 오감)면 받는 사람에게도 할 일
        val toConfirm = transfers.count {
            it.to == userId && (it.state == PaymentState.Sent || (it.state == PaymentState.Disputed && it.payment?.needsTalk == true))
        }
        return if (toSend + toConfirm > 0) SettlementTodo(toSend, toConfirm) else null
    }

    companion object {
        val Empty = Settlement()
    }
}

/** 정산에서 내가 할 일 수. 홈 여행 카드와 경비 탭의 "미완료" 표시에 쓴다. */
@Serializable
data class SettlementTodo(
    /** 내가 보내야 하는(아직 "보냈어요"를 안 누른) 송금 수 */
    val toSend: Int = 0,
    /** 내가 받았는지 확인해야 하는 송금 수 */
    val toConfirm: Int = 0,
) {
    val total: Int get() = toSend + toConfirm
    /** 여행 카드 오른쪽 위 배지 ("송금 1", "입금 확인 2") */
    val badgeText: String get() = if (toSend > 0) "송금 $toSend" else "입금 확인 $toConfirm"
    val label: String get() = if (toSend > 0) "송금 미완료" else "입금 확인 필요"
}

/** 보냈어요 표시 요청 (받는 사람·금액). 받았어요 확인은 금액만 */
@Serializable
data class TransferMarkBody(val to: String? = null, val amount: Int)

