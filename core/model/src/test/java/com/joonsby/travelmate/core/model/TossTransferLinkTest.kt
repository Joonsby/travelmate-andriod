package com.joonsby.travelmate.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 토스 송금 딥링크 (iOS TossTransferLinkTests) */
class TossTransferLinkTest {
    private fun ok(made: TossTransferLink.Made) = (made as TossTransferLink.Made.Ok).link
    private fun problem(made: TossTransferLink.Made) = (made as TossTransferLink.Made.Failed).problem

    @Test fun buildsEncodedUrl() {
        val link = ok(TossTransferLink.make("국민", "123-456-789012", 35_000, "모임 정산"))
        assertEquals("국민은행", link.bank)
        assertEquals("123456789012", link.accountNumber)
        assertEquals(
            "supertoss://send?bank=%EA%B5%AD%EB%AF%BC%EC%9D%80%ED%96%89&accountNo=123456789012&amount=35000" +
                "&message=%EB%AA%A8%EC%9E%84%20%EC%A0%95%EC%82%B0",
            link.url(),
        )
    }

    @Test fun encodesPlusAndAmpersand() {
        val link = ok(TossTransferLink.make("카카오뱅크", "3333011234567", 1000, "a+b&c=d"))
        assertEquals("supertoss://send?bank=%EC%B9%B4%EC%B9%B4%EC%98%A4%EB%B1%85%ED%81%AC&accountNo=3333011234567&amount=1000&message=a%2Bb%26c%3Dd", link.url())
    }

    @Test fun messageIsTrimmedAndCut() {
        assertEquals("1234567890", ok(TossTransferLink.make("신한", "12345678", 1, " 12345678901 ")).message)
        assertNull(ok(TossTransferLink.make("신한", "12345678", 1, "   ")).message)
        assertEquals("supertoss://send?bank=%EC%8B%A0%ED%95%9C%EC%9D%80%ED%96%89&accountNo=12345678&amount=1", ok(TossTransferLink.make("신한", "12345678", 1)).url())
    }

    @Test fun reportsProblems() {
        assertEquals(TossTransferLink.Problem.MissingBank, problem(TossTransferLink.make(" ", "12345678", 1000)))
        assertEquals(TossTransferLink.Problem.MissingAccount, problem(TossTransferLink.make("국민", null, 1000)))
        assertEquals(TossTransferLink.Problem.InvalidAccount, problem(TossTransferLink.make("국민", "1234567", 1000)))
        assertEquals(TossTransferLink.Problem.InvalidAccount, problem(TossTransferLink.make("국민", "12345678a", 1000)))
        assertEquals(TossTransferLink.Problem.InvalidAccount, problem(TossTransferLink.make("국민", "１２３４５６７８", 1000)))
        assertEquals(TossTransferLink.Problem.InvalidAmount, problem(TossTransferLink.make("국민", "12345678", 0)))
        assertEquals(TossTransferLink.Problem.InvalidAmount, problem(TossTransferLink.make("국민", "12345678", 1_000_000_001)))
    }

    @Test fun keepsFullBankNames() {
        assertEquals("카카오뱅크", TossTransferLink.normalizedBank("카카오뱅크"))
        assertEquals("SC제일은행", TossTransferLink.normalizedBank("SC제일"))
    }
}
