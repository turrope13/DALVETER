package com.example.newapp

import com.example.newapp.core.AppLogic
import com.example.newapp.core.TripDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class AppLogicTest {

    @Test
    fun averageSpeedIsComputed() {
        val speed = AppLogic.averageSpeedKmh(TripDraft("t", 12.5, 90))
        assertEquals(8.333333333333334, speed!!, 1e-9)
    }

    @Test
    fun parseDistanceAcceptsCommaAndSpaces() {
        assertEquals(12.5, AppLogic.parseDistanceKm(" 12,5 ")!!, 1e-9)
        assertEquals(0.0, AppLogic.parseDistanceKm("0")!!, 1e-9)
        assertNull(AppLogic.parseDistanceKm("-1"))
        assertNull(AppLogic.parseDistanceKm("abc"))
    }

    @Test
    fun blankNameIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            TripDraft("  ", 1.0, 1)
        }
    }

    @Test
    fun summaryContainsDistanceAndDuration() {
        val text = AppLogic.summary(TripDraft("t", 12.5, 90))
        assertEquals("Trip (12.5 km, 90 min, 8.3 km/h)", text)
    }
}
