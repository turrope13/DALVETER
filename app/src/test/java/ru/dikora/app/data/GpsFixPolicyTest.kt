package ru.dikora.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsFixPolicyTest {
    @Test fun routeFixAgeIsExclusiveOfTheSixtySecondLimit() {
        assertTrue(GpsFixPolicy.isFreshRouteFix(0L, 0L))
        assertTrue(GpsFixPolicy.isFreshRouteFix(1L, GpsFixPolicy.ROUTE_FIX_MAX_AGE_NANOS))
        assertFalse(GpsFixPolicy.isFreshRouteFix(0L, GpsFixPolicy.ROUTE_FIX_MAX_AGE_NANOS))
        assertFalse(GpsFixPolicy.isFreshRouteFix(10L, 9L))
        assertFalse(GpsFixPolicy.isFreshRouteFix(-1L, 0L))
    }

    @Test fun usableFixRejectsNetworkLikeAccuracyAndTimeout() {
        val start = 1_000L
        assertTrue(GpsFixPolicy.isUsableFix(52.2, 21.0, 25f, start, start, start + 1))
        assertFalse(GpsFixPolicy.isUsableFix(52.2, 21.0, 100.01f, start, start, start + 1))
        assertFalse(GpsFixPolicy.isUsableFix(52.2, 21.0, null, start, start, start + 1))
        assertFalse(GpsFixPolicy.isUsableFix(91.0, 21.0, 10f, start, start, start + 1))
        val timeout = GpsFixPolicy.REQUEST_TIMEOUT_MILLIS * 1_000_000L
        assertFalse(GpsFixPolicy.isUsableFix(52.2, 21.0, 10f, start, start, start + timeout))
    }
}
