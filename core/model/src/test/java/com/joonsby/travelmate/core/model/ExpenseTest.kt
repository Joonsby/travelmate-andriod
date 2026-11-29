package com.joonsby.travelmate.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 경비 등록 화면의 부담액 나누기 (iOS ExpenseSplitTests 와 같은 시나리오) */
class ExpenseSplitTest {
    private fun split(total: Long = 30_000) = ExpenseSplit(listOf("1", "2", "3"), total = total)

    @Test fun evenSplit() {
        val s = split()
        assertEquals(mapOf("1" to 10_000L, "2" to 10_000L, "3" to 10_000L), s.amounts)
        assertNull(s.issue)
    }

    @Test fun fixedAmountsRedistribute() {
        var s = split().setAmount(20_000, "1")
        assertEquals(mapOf("1" to 20_000L, "2" to 5_000L, "3" to 5_000L), s.amounts)
        assertTrue(s.isFixed("1") && !s.isFixed("2"))
        s = s.setAmount(3_000, "2")
        assertEquals(mapOf("1" to 20_000L, "2" to 3_000L, "3" to 7_000L), s.amounts)
    }

    @Test fun excludeMember() {
        val s = split().toggle("3")
        assertEquals(mapOf("1" to 15_000L, "2" to 15_000L), s.amounts)
        assertEquals(0L, s.amount("3"))
    }

    @Test fun noParticipantsBlocksSaving() {
        val s = split().toggle("1").toggle("2").toggle("3")
        assertEquals(ExpenseSplit.Issue.NoParticipants, s.issue)
    }

    @Test fun fixedOverTotalAndMismatch() {
        assertEquals(ExpenseSplit.Issue.FixedExceedsTotal(5_000), split().setAmount(20_000, "1").setAmount(15_000, "2").issue)
        val all = split().setAmount(10_000, "1").setAmount(10_000, "2").setAmount(9_000, "3")
        assertEquals(ExpenseSplit.Issue.TotalMismatch(1_000), all.issue)
        assertNull(all.setAmount(10_000, "3").issue)
    }

    @Test fun resetEvenly() {
        val s = split().setAmount(20_000, "1").resetEvenly()
        assertFalse(s.hasFixed)
        assertEquals(10_000L, s.amount("1"))
    }

    @Test fun remainderGoesToLowerIdsFirst() {
        // 10,000 / 3 → 3,334 / 3,333 / 3,333 (id 순으로 앞사람이 1 더)
        val s = ExpenseSplit(listOf("3", "1", "2"), total = 10_000)
        assertEquals(mapOf("1" to 3_334L, "2" to 3_333L, "3" to 3_333L), s.amounts)
    }

    @Test fun scaleChangeKeepsFixedValue() {
        // ¥500 고정 → 0.01 단위로 바꾸면 50000
        val s = ExpenseSplit(listOf("1", "2"), total = 1_000).setAmount(500, "1").update(100_000, 100)
        assertEquals(50_000L, s.amount("1"))
        assertEquals(50_000L, s.amount("2"))
    }
}

class AmountInputTest {
    @Test fun groupsDigits() {
        assertEquals("1,234,567", AmountInput.grouped("1234567"))
        assertEquals("7", AmountInput.grouped("007"))
        assertEquals("1,234.5", AmountInput.grouped("1234.5", allowsDecimal = true))
        assertEquals("0.5", AmountInput.grouped(".5", allowsDecimal = true))
        // 소수점을 받지 않으면 점은 무시되고 숫자는 이어 붙는다 (iOS 와 같음)
        assertEquals("12,345", AmountInput.grouped("1234.5"))
    }
}

class ExpenseGroupingTest {
    private fun e(id: String, day: String?) = Expense(id = id, title = id, amount = 1000, spentOn = day)

    @Test fun groupsByTripDaysThenOutsideThenUndated() {
        val days = listOf("2026-12-06", "2026-12-07")
        val groups = ExpenseDayGroup.group(listOf(e("a", "2026-12-07"), e("b", null), e("c", "2026-12-20"), e("d", "2026-12-06")), days)!!
        assertEquals(listOf("2026-12-06", "2026-12-07", "2026-12-20", null), groups.map { it.date })
        assertEquals(listOf(0, 1, null, null), groups.map { it.dayIndex })
    }

    @Test fun noDatesMeansSingleList() {
        assertNull(ExpenseDayGroup.group(listOf(e("a", null)), emptyList()))
    }

    @Test fun currencySuggestionAndFormat() {
        assertEquals("JPY", TMCurrency.suggested("일본 도쿄").code)
        assertEquals("KRW", TMCurrency.suggested("제주").code)
        assertEquals("¥3,200", TMCurrency.find("JPY").format(3200.0))
        assertEquals("$19.99", TMCurrency.find("USD").format(19.99))
        assertEquals("35,000원", 35_000.wonText)
    }
}
