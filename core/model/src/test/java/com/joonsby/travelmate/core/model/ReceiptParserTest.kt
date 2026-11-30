package com.joonsby.travelmate.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReceiptParserTest {
    @Test
    fun readsTotalMerchantAndDate() {
        val reading = ReceiptParser.parse(
            listOf(
                "자매국수 본점",
                "사업자번호 123-45-67890",
                "TEL 064-746-2222",
                "2026.12.06 13:05",
                "고기국수 2 18,000",
                "합계 18,000",
                "결제금액",
                "18,000",
                "카드번호 1234-****-****-5678",
            ),
        )
        assertEquals(18000.0, reading.amount!!, 0.0)
        assertEquals("자매국수 본점", reading.merchant)
        assertEquals("2026-12-06", reading.date)
        assertEquals(ExpenseCategory.Food, ExpenseCategory.guess("자매국수 본점"))
    }

    @Test
    fun usesLabeledMerchantAndLargestGroupedAmountFallback() {
        val reading = ReceiptParser.parse(listOf("영수증", "상호: 스타벅스 제주점", "아메리카노 4,500", "라떼 5,000"))
        assertEquals("스타벅스 제주점", reading.merchant)
        assertEquals(5000.0, reading.amount!!, 0.0)
        assertNull(reading.date)
    }
}
