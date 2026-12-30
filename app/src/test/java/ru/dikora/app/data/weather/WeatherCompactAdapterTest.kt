package ru.dikora.app.data.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class WeatherCompactAdapterTest {
    private val now = compactInstant("2026-12-29T12:00:00Z")
    private val place = MetRegionCenters.find("RU-TA")!!.location()
    private val zone = WeatherRegionTimezones.resolve("RU-TA")

    private fun forecast(
        validUntil: Long = now + 3_600_000,
        location: WeatherLocation = place,
        hourly: List<WeatherForecastPoint> = listOf(
            WeatherForecastPoint(
                time = now,
                temperatureC = -1.0,
                windSpeedMps = 4.0,
                windDirectionDegrees = 270,
                humidityPercent = 80,
                pressureHpa = 1013.0,
                precipitationMm = 0.2,
            ),
            WeatherForecastPoint(
                time = now + 3_600_000,
                temperatureC = -0.5,
                humidityPercent = 70,
                pressureHpa = 1012.0,
            ),
            WeatherForecastPoint(
                time = now + 86_400_000,
                temperatureC = 1.0,
                precipitationNext6hMm = 1.5,
            ),
        ),
    ): WeatherForecast {
        val key = requireNotNull(location.metCoordinates())
        return WeatherForecast(
            locationId = location.id,
            fetchedAt = now - 60_000,
            validUntil = validUntil,
            sourceName = MET_SOURCE_NAME,
            attribution = MetForecastAdapter.CREDIT,
            hourly = hourly,
            metCache = MetCacheMetadata(key.first, key.second, null),
        )
    }

    @Test fun freshViewKeepsOnlyProvidedMetricsAndBuildsHourlyAndWeek() {
        val view = adaptCompactWeather(forecast(), place, now, zone)
        assertEquals(WeatherReadFault.NONE, view.fault)
        assertFalse(view.stale)
        assertEquals(MET_SOURCE_NAME, view.sourceName)
        assertTrue(view.attribution!!.contains("CC BY 4.0"))
        val current = requireNotNull(view.current)
        assertTrue(view.currentIsForecastStep)
        assertEquals(-1.0, current.temperatureC!!, 0.0001)
        assertEquals(0.2, current.precipitationMm!!, 0.0001)
        assertEquals(80, current.humidityPercent)
        assertEquals(1013.0, current.pressureHpa!!, 0.0001)
        assertEquals("4 м/с · откуда 270° (З)", current.windText)
        assertNull(view.hourly[1].precipitationMm)
        assertNull(view.hourly[1].windText)
        assertEquals(1012.0, view.hourly[1].pressureHpa!!, 0.0001)
        assertNull(view.hourly[2].humidityPercent)
        assertNull(view.hourly[2].pressureHpa)
        assertEquals(1.5, view.hourly[2].precipitationNext6hMm!!, 0.0001)
        assertEquals(7, view.days.size)
        val today = view.days.first()
        assertEquals(-1.0, today.lowC!!, 0.0001)
        assertEquals(-0.5, today.highC!!, 0.0001)
        assertEquals(4.0, today.peakWindMps!!, 0.0001)
        assertEquals(70, today.humidityMin)
        assertEquals(80, today.humidityMax)
        assertEquals(1012.0, today.pressureMinHpa!!, 0.0001)
        assertEquals(1013.0, today.pressureMaxHpa!!, 0.0001)
        assertTrue(today.incomplete)
        assertTrue(current.timeLabel.contains("29.12.2026"))
        assertFalse(view.warnings.joinToString().contains("оруж"))
    }

    @Test fun staleTimeoutOfflineEmptyAndForeignPlaceDoNotInventNumbers() {
        val stale = adaptCompactWeather(forecast(validUntil = now - 1), place, now, zone, WeatherReadFault.TIMEOUT)
        assertTrue(stale.stale)
        assertEquals(WeatherReadFault.TIMEOUT, stale.fault)
        assertEquals(-1.0, stale.current!!.temperatureC!!, 0.0001)
        assertTrue(stale.warnings.any { it.contains("не текущая погода") })
        assertTrue(stale.warnings.any { it.contains("времени ожидания") })

        val offline = adaptCompactWeather(null, place, now, zone, WeatherReadFault.OFFLINE)
        assertEquals(WeatherReadFault.OFFLINE, offline.fault)
        assertNull(offline.current)
        assertTrue(offline.hourly.isEmpty())
        assertTrue(offline.warnings.single().contains("Сеть отключена"))

        val empty = adaptCompactWeather(null, place, now, zone, WeatherReadFault.EMPTY)
        assertEquals(WeatherReadFault.EMPTY, empty.fault)
        assertNull(empty.sourceName)
        assertTrue(empty.warnings.single().contains("нет"))

        val error = adaptCompactWeather(null, place, now, zone, WeatherReadFault.ERROR)
        assertEquals(WeatherReadFault.ERROR, error.fault)
        assertNull(error.current)
        assertTrue(error.warnings.single().contains("Ошибка"))

        val foreign = adaptCompactWeather(forecast(location = MetRegionCenters.find("RU-MOW")!!.location()), place, now, zone)
        assertEquals(WeatherReadFault.ERROR, foreign.fault)
        assertNull(foreign.current)
        assertTrue(foreign.hourly.isEmpty())
        assertTrue(foreign.warnings.single().contains("не относится"))
    }

    @Test fun windOmitsMissingPartsAndTransportTimeoutIsDistinct() {
        assertEquals("С", cardinalFromDegrees(0))
        assertEquals("СВ", cardinalFromDegrees(45))
        assertEquals("З", cardinalFromDegrees(270))
        assertEquals("2 м/с", formatWindFrom(2.0, null, null))
        assertNull(formatWindFrom(null, null, null))
        assertEquals("Превышено время ожидания ответа.", weatherTransportFailureDetail(IOException("Превышено время ожидания ответа")))
        assertEquals("Не удалось подключиться к погодному сервису.", weatherTransportFailureDetail(IOException("network down")))
    }
}
