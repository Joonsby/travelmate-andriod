package com.joonsby.travelmate.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripInviteCodeTest {
    @Test fun normalizesUserInput() {
        assertEquals("AB2CD3", TripInviteCode.normalized(" ab2-cd3 "))
        assertNull(TripInviteCode.normalized("AB0CD3")) // 0 은 쓰지 않는 글자
        assertNull(TripInviteCode.normalized("AB2CD"))
    }

    @Test fun keepsOnlyAllowedCharactersWhileTyping() {
        assertEquals("AB2CD3", TripInviteCode.typed("aO1b2cd3xyz"))
    }

    @Test fun extractsCodeFromLinks() {
        assertEquals("AB2CD3", TripInviteCode.fromLink("https://api-travelmate.fit-plate.com/trip-invite/ab2cd3"))
        assertEquals("AB2CD3", TripInviteCode.fromLink("travelmate://trip-invite/AB2CD3"))
        assertNull(TripInviteCode.fromLink("https://example.com/trip-invite/AB2CD3"))
        assertEquals("AB2CD3", TripInviteCode.pasted("https://api-travelmate.fit-plate.com/trip-invite/AB2CD3"))
    }
}
