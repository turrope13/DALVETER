package ru.dikora.app.data.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class OfflineAstronomyMoonTest {
    @Test fun newMoonIsDarkAndFullMoonIsBright() {
        assertEquals(0.0, estimateMoonIlluminatedFraction(Instant.parse("2000-01-06T18:14:00Z")))
        assertEquals(ApproxMoonPhase.NEW, estimateMoonPhase(Instant.parse("2000-01-06T18:14:00Z")))
        assertTrue(estimateMoonIlluminatedFraction(Instant.parse("2000-01-21T04:40:00Z"))!! >= 0.95)
        assertEquals(ApproxMoonPhase.FULL, estimateMoonPhase(Instant.parse("2000-01-21T04:40:00Z")))
    }

    @Test fun illuminationUsesTheSameYearGateAsPhase() {
        assertNull(estimateMoonIlluminatedFraction(Instant.parse("2101-01-01T00:00:00Z")))
        assertNull(estimateMoonPhase(Instant.parse("2101-01-01T00:00:00Z")))
    }

    @Test fun oppositeDatelineLongitudesAreNotTheSameSolarDate() {
        val noon = Instant.parse("2026-06-21T12:00:00Z")
        val east = localMeanSolarDate(noon, 180.0)
        val west = localMeanSolarDate(noon, -180.0)
        assertEquals(java.time.LocalDate.parse("2026-06-22"), east)
        assertEquals(java.time.LocalDate.parse("2026-06-21"), west)
        assertNull(localMeanSolarDate(noon, 181.0))
    }
}
