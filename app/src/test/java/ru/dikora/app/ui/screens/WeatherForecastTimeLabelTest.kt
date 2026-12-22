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

    @Test fun forecastInstantCrossesMidnightInVladivostokButNotMoscow() {
        val moscow = ZoneId.of("Europe/Moscow")
        val vladivostok = ZoneId.of("Asia/Vladivostok")
        val beforeMidnightInVladivostok = "2026-02-01T13:59:00Z"
        val midnightInVladivostok = "2026-02-01T14:00:00Z"

        assertEquals("01.02.2026 · 16:59", label(beforeMidnightInVladivostok, moscow))
        assertEquals("01.02.2026 · 17:00", label(midnightInVladivostok, moscow))
        assertEquals("01.02.2026 · 23:59", label(beforeMidnightInVladivostok, vladivostok))
        assertEquals("02.02.2026 · 00:00", label(midnightInVladivostok, vladivostok))
    }

    private fun label(iso: String, zone: ZoneId): String =
        formatWeatherForecastTime(Instant.parse(iso).toEpochMilli(), zone)
}
