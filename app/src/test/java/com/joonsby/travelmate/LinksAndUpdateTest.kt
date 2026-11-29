package com.joonsby.travelmate

import com.joonsby.travelmate.core.network.AppConfig
import com.joonsby.travelmate.deeplink.DeepLink
import com.joonsby.travelmate.push.PushRoute
import com.joonsby.travelmate.update.AppUpdateRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinksAndUpdateTest {
    @Test fun friendInviteLinks() {
        assertEquals(DeepLink.FriendInvite("ABCDEF123456"), DeepLink.parse("https://api-travelmate.fit-plate.com/invite/abcdef123456"))
        assertEquals(DeepLink.FriendInvite("ABCDEF123456"), DeepLink.parse("travelmate://invite/ABCDEF123456"))
        assertNull(DeepLink.parse("https://api-travelmate.fit-plate.com/invite/XYZ"))
        assertNull(DeepLink.parse("https://example.com/invite/ABCDEF123456"))
        assertNull(DeepLink.parse("https://api-travelmate.fit-plate.com/api/invite/ABCDEF123456"))
    }

    @Test fun tripInviteLinks() {
        assertEquals(DeepLink.TripInvite("AB2CD3"), DeepLink.parse("https://api-travelmate.fit-plate.com/trip-invite/ab2cd3"))
        assertEquals(DeepLink.TripInvite("AB2CD3"), DeepLink.parse("travelmate://trip-invite/AB2CD3"))
        assertNull("친구 초대와 구분한다", DeepLink.parse("https://api-travelmate.fit-plate.com/invite/AB2CD3"))
        assertNull(DeepLink.parse("https://example.com/trip-invite/AB2CD3"))
    }

    @Test fun versionCompare() {
        assertTrue(AppUpdateRule.isVersion("0.1.0", "0.1.1"))
        assertTrue(AppUpdateRule.isVersion("1.0.9", "1.0.10"))
        assertFalse(AppUpdateRule.isVersion("1.0", "1.0.0"))
        assertFalse(AppUpdateRule.isVersion("1.2.0", "1.1.9"))
    }

    @Test fun updateDecision() {
        val config = AppConfig.Platform(minimumVersion = "0.2.0", latestVersion = "0.3.0")
        assertEquals(AppUpdateRule.Decision.Required("0.3.0"), AppUpdateRule.decide("0.1.0", config, null))
        assertEquals(AppUpdateRule.Decision.Optional("0.3.0"), AppUpdateRule.decide("0.2.5", config, null))
        assertEquals(AppUpdateRule.Decision.None, AppUpdateRule.decide("0.2.5", config, "0.3.0"))
        assertEquals(AppUpdateRule.Decision.None, AppUpdateRule.decide("0.3.0", config, null))
    }

    @Test fun pushRoutes() {
        assertEquals(PushRoute.Chat("t1"), PushRoute.from("call", "t1"))
        assertEquals(PushRoute.Trip("t1"), PushRoute.from("tripReminder", "t1"))
        assertEquals(PushRoute.Friends, PushRoute.from("friendAccepted", null))
        assertEquals(PushRoute.Settlement("t1"), PushRoute.from("settlement", "t1"))
        assertNull(PushRoute.from("chat", null))
        assertNull(PushRoute.from("unknown", "t1"))
    }
}
