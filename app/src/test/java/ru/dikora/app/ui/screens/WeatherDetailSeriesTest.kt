package ru.dikora.app.ui.screens

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class WeatherDetailSeriesTest {
    @Test fun centersUseAllSlotsIncludingMissingEndpoints() {
        assertEquals(listOf(.125f, .375f, .625f, .875f), (0..3).map { slotCenter(it, 4) })
        assertEquals(.5f, slotCenter(0, 1))
    }

    @Test fun sparsePointsDoNotExtendTheSelectedPeriod() {
        val times = listOf(0, 1, 23, 24, 48, 80).map { it * HOUR_MS }
        assertEquals(listOf(24, 48, 72), horizons(times))
        assertEquals(times.take(3), times.filter { inHorizon(it, 0, 24) })
        assertEquals(listOf(2), horizons(times.take(2)))
        assertTrue(horizons(emptyList()).isEmpty())
    }

    @Test fun noBridgeAcrossAMissingHourOrValue() {
        assertTrue(joinSamples(1, HOUR_MS))
        assertFalse(joinSamples(2, HOUR_MS))
        assertFalse(joinSamples(1, 2 * HOUR_MS))
    }

    @Test fun daylightSavingAndRegionalMidnight() {
        val zone = ZoneId.of("Europe/Berlin")
        for ((date, length) in listOf("2026-03-29" to 23, "2026-10-25" to 25)) {
            val day = LocalDate.parse(date)
            val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val times = List(length) { start + it * HOUR_MS }
            assertTrue(fullDay(times, day, zone))
            assertFalse(fullDay(times.drop(1) + times.last(), day, zone))
            assertFalse(fullDay(times, day, ZoneId.of("Asia/Vladivostok")))
        }
    }

    @Test fun narrowReferenceAxisLabelsAreDistinctAndEncloseSamples() {
        val scale = requireNotNull(referenceTemperatureAxis(1.1, 1.3))
        assertEquals(listOf("1,4", "1,3", "1,2", "1,1"), scale.ticksDescending.map(::weatherNumber))
        assertTrue(scale.minimum <= 1.1 && scale.maximum >= 1.3)
    }

    @Test fun broadReferenceAxisMatchesTwoDegreeGrid() {
        val scale = requireNotNull(referenceTemperatureAxis(-12.0, -6.0))
        assertEquals(listOf("-6", "-8", "-10", "-12"), scale.ticksDescending.map(::weatherNumber))
    }

    @Test fun constantTemperatureIsInsideReadableAxis() {
        val scale = requireNotNull(referenceTemperatureAxis(-8.0, -8.0))
        assertTrue(scale.minimum < -8.0 && scale.maximum > -8.0)
        assertEquals(4, scale.ticksDescending.map(::weatherNumber).toSet().size)
    }

    @Test fun fractionalNegativeAxisEnclosesSamplesWithoutDuplicateLabels() {
        val scale = requireNotNull(referenceTemperatureAxis(-1.3, -1.1))
        assertTrue(scale.minimum <= -1.3 && scale.maximum >= -1.1)
        assertEquals(4, scale.ticksDescending.map(::weatherNumber).toSet().size)
    }

    @Test fun RussianNumbers() {
        assertEquals("-12,5", weatherNumber(-12.5))
        assertEquals("0", weatherNumber(-0.0))
        assertEquals("1050", weatherNumber(1050.0))
    }
}
