package com.joonsby.travelmate.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 계좌 등록의 은행 목록 (iOS BankDirectoryTests) */
class BankDirectoryTest {
    @Test fun namesFitTheServerAndAreUnique() {
        val names = BankDirectory.allNames
        assertEquals(names.size, names.toSet().size)
        // 서버는 은행 이름을 20자까지 받는다.
        assertTrue(names.all { it.length <= 20 })
        assertTrue("카카오뱅크" in names)
        assertTrue("새마을금고" in names)
        assertEquals(names.size, BankDirectory.banks.size + BankDirectory.securities.size)
    }

    @Test fun oldShortNamesMapToTheList() {
        assertEquals("KB국민은행", BankDirectory.canonicalName("국민"))
        assertEquals("NH농협은행", BankDirectory.canonicalName("농협은행"))
        assertEquals("아이엠뱅크", BankDirectory.canonicalName(" 대구은행 "))
        assertEquals("카카오뱅크", BankDirectory.canonicalName("카카오뱅크"))
        assertNull(BankDirectory.canonicalName("없는은행"))
    }

    @Test fun banksAreSuggestedFromTheAccountNumber() {
        // 앞자리로 알 수 있는 은행이 맨 앞
        assertEquals("카카오뱅크", BankDirectory.suggestedBanks("3333011234567").first())
        assertEquals("토스뱅크", BankDirectory.suggestedBanks("1000").first())
        assertEquals("우리은행", BankDirectory.suggestedBanks("1002123").first())
        assertEquals("NH농협은행", BankDirectory.suggestedBanks("3021234").first())
        // 앞자리로 모르면 자릿수가 맞는 은행을 많이 쓰는 순서로
        assertEquals(listOf("KB국민은행", "하나은행", "NH농협은행"), BankDirectory.suggestedBanks("55566677788899"))
        // 너무 짧거나 어느 은행보다 길면 추천하지 않는다
        assertTrue(BankDirectory.suggestedBanks("123").isEmpty())
        assertTrue(BankDirectory.suggestedBanks("123456789012345").isEmpty())
        assertEquals("KB국민", BankDirectory.shortName("KB국민은행"))
        assertEquals("카카오뱅크", BankDirectory.shortName("카카오뱅크"))
    }

    @Test fun accountNumbersAreGroupedLikeBankApps() {
        assertEquals("123456-01-234567", BankDirectory.displayNumber("12345601234567", "KB국민은행"))
        // 하이픈이 섞인 번호도 같은 모양으로
        assertEquals("3333-01-1234567", BankDirectory.displayNumber("3333-01-1234567", "카카오뱅크"))
        assertEquals("1000-1234-5678", BankDirectory.displayNumber("100012345678", "토스뱅크"))
        // 모르는 자릿수·은행은 받은 그대로
        assertEquals("123456789", BankDirectory.displayNumber("123456789", "KB국민은행"))
        assertEquals("12345678901", BankDirectory.displayNumber("12345678901", "새로운은행"))
        // 입력 중에는 앞에서부터 나눠 보인다
        assertEquals("123456-7", BankDirectory.displayNumber("1234567", "KB국민은행", partial = true))
        assertEquals("12", BankDirectory.displayNumber("12", "KB국민은행", partial = true))
    }

    @Test fun pastedTextFillsBankAndNumber() {
        val kb = BankDirectory.parsePasted("국민 123456-01-234567 홍길동")
        assertEquals("KB국민은행", kb.bank)
        assertEquals("12345601234567", kb.number)
        // 정산 메시지처럼 금액이 뒤에 붙어도 계좌번호만
        val kakao = BankDirectory.parsePasted("카카오뱅크 3333-01-1234567 (홍길동) 32,000원")
        assertEquals("카카오뱅크", kakao.bank)
        assertEquals("3333011234567", kakao.number)
        // 빈칸으로 나눈 번호, 긴 이름 먼저
        val toss = BankDirectory.parsePasted("토스뱅크 1000 1234 5678 32000")
        assertEquals("토스뱅크", toss.bank)
        assertEquals("100012345678", toss.number)
        assertNull(BankDirectory.parsePasted("안녕하세요 123").number)
    }

    @Test fun everyBankHasABadge() {
        assertEquals("KB", BankDirectory.brand("국민").short)
        assertTrue(BankDirectory.allNames.all { BankDirectory.brand(it).short.isNotEmpty() })
        assertEquals("미래", BankDirectory.brand("미래에셋증권").short)
    }

    @Test fun fallbackInitialsHandleUnusualNames() {
        assertEquals("미래", BankDirectory.fallbackText("미래에셋증권"))
        assertEquals("NH", BankDirectory.fallbackText(" NH농협은행 "))
        assertEquals("가", BankDirectory.fallbackText(" (가) "))
        assertEquals("가", BankDirectory.fallbackText("가"))
        assertEquals("?", BankDirectory.fallbackText("   "))
        assertEquals("🏦", BankDirectory.fallbackText("🏦"))
        assertTrue(BankDirectory.allNames.all {
            val text = BankDirectory.fallbackText(it)
            text.isNotEmpty() && text.codePointCount(0, text.length) <= 2
        })
    }

    @Test fun searchMatchesNamesAndAliases() {
        assertEquals(listOf("KB국민은행"), BankDirectory.search("국민"))
        assertTrue("아이엠뱅크" in BankDirectory.search("대구"))
        assertTrue(BankDirectory.search("없는").isEmpty())
    }

    @Test fun payoutAccountText() {
        val payout = PayoutMethod("1", bankName = "카카오뱅크", accountNumber = "3333-01-1234567", accountHolder = "홍길동")
        assertTrue(payout.hasAccount)
        assertEquals("카카오뱅크 3333-01-1234567 (홍길동) 32,000원", payout.accountText(32_000))
        assertTrue(PayoutMethod("1", bankName = " ").isEmpty)
    }
}
