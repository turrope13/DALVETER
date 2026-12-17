package ru.dikora.app.ui.screens

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherForecastTimeLabelTest {
    @Test fun repeatedForecastHourShowsWhichOffsetAppliesAtEachInstant() {
        val zone = ZoneId.of("Europe/Berlin")
        assertEquals("26.10.2025 · 02:30 UTC+02:00", label("2025-10-26T00:30:00Z", zone))
        assertEquals("26.10.2025 · 02:30 UTC+01:00", label("2025-10-26T01:30:00Z", zone))
    }

    @Test fun repeatedHourAtZeroOffsetUsesAnExplicitNumericOffset() {
        val zone = ZoneId.of("Europe/London")
        assertEquals("26.10.2025 · 01:30 UTC+01:00", label("2025-10-26T00:30:00Z", zone))
        assertEquals("26.10.2025 · 01:30 UTC+00:00", label("2025-10-26T01:30:00Z", zone))
    }

    @Test fun ordinaryForecastInstantKeepsThePriorCompactLabel() {
        val zone = ZoneId.of("Europe/Moscow")
        assertEquals("26.10.2025 · 03:30", label("2025-10-26T00:30:00Z", zone))
    }

    private fun label(iso: String, zone: ZoneId): String =
        formatWeatherForecastTime(Instant.parse(iso).toEpochMilli(), zone)
}
