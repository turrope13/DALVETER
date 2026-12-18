package ru.dikora.app.data.weather

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherDiaryQueryTest {
    private val zone = ZoneOffset.UTC
    private val row = WeatherObservation(id = "a", observedAt = 1_700_000_000_000L, locationName = "Озеро", comment = "штиль")

    @Test fun invertedRangeAndInvalidQueryYieldNothing() {
        val from = LocalDate.of(2026, 2, 2)
        val to = LocalDate.of(2026, 2, 1)
        assertTrue(filterWeatherDiary(listOf(row), emptyList(), "штиль", null, from, to, false, zone).isEmpty())
        assertTrue(filterWeatherDiary(listOf(row), emptyList(), "x".repeat(257), null, null, null, false, zone).isEmpty())
    }

    @Test fun duplicateObservationIdsAreDropped() {
        val copy = row.copy(comment = "другой")
        val kept = filterWeatherDiary(listOf(row, copy), emptyList(), "", null, null, null, false, zone)
        assertEquals(emptyList<WeatherObservation>(), kept)
    }
}
