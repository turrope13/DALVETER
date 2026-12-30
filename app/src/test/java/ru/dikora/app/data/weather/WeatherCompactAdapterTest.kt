package ru.dikora.app.data.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
        assertEquals(0.2, today.peakPrecipitationMm!!, 0.0001)
        assertNull(today.peakPrecipitationNext6hMm)
        assertEquals(1.5, view.days[1].peakPrecipitationNext6hMm!!, 0.0001)
        assertNull(view.days[1].peakPrecipitationMm)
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

    @Test fun metDocumentKeepsGapsSeparateAccumulationsAndRejectsForeignCoordinates() {
        val place = MetRegionCenters.find("RU-MOW")!!.location()
        val body = """
        {"type":"Feature","geometry":{"type":"Point","coordinates":[37.6135,55.7541]},
         "properties":{"meta":{"units":{
           "air_temperature":"celsius","precipitation_amount":"mm","relative_humidity":"%","air_pressure_at_sea_level":"hPa"}},
         "timeseries":[
           {"time":"2026-12-29T12:00:00Z","data":{"instant":{"details":{"air_temperature":1.0,"relative_humidity":0}},
             "next_1_hours":{"details":{"precipitation_amount":0.4}},
             "next_6_hours":{"details":{"precipitation_amount":1.5}}}},
           {"time":"2026-12-29T15:00:00Z","data":{"instant":{"details":{"air_temperature":2.0}},
             "next_1_hours":{"details":{"precipitation_amount":0.0004}}}}
         ]}}
        """.trimIndent()
        val decoded = MetForecastAdapter.decode(place, now - 60_000, now + 3_600_000, MetJsonDocument.parse(body))
        assertNull(decoded.current)
        assertTrue(decoded.daily.isEmpty())
        assertEquals(2, decoded.hourly.size)
        assertEquals(compactInstant("2026-12-29T15:00:00Z"), decoded.hourly[1].time)
        val first = decoded.hourly[0]
        assertEquals(0.4, first.precipitationMm!!, 0.0001)
        assertEquals(1.5, first.precipitationNext6hMm!!, 0.0001)
        assertNotEquals(first.precipitationMm, first.precipitationNext6hMm)
        assertTrue(decoded.daily.isEmpty())
        assertEquals(0, first.humidityPercent)
        assertNull(first.pressureHpa)
        assertNull(first.windSpeedMps)
        assertNull(decoded.hourly[1].humidityPercent)
        assertEquals(0.0004, decoded.hourly[1].precipitationMm!!, 0.0000001)
        assertNull(decoded.hourly[1].precipitationNext6hMm)
        val shifted = body.replace("37.6135", "37.7000")
        assertTrue(runCatching { MetForecastAdapter.decode(place, now - 60_000, now + 3_600_000, MetJsonDocument.parse(shifted)) }.isFailure)
    }

    @Test fun localMidnightSplitsDaysAndStaleCacheIsNotFresh() {
        val instant = compactInstant("2026-12-29T21:30:00Z")
        val moscowNow = compactInstant("2026-12-29T20:30:00Z")
        val moscow = MetRegionCenters.find("RU-MOW")!!.location()
        val vladivostok = MetRegionCenters.find("RU-PRI")!!.location()
        val evening = compactInstant("2026-12-29T20:00:00Z")
        val afterMidnight = compactInstant("2026-12-29T21:30:00Z")
        val moscowView = adaptCompactWeather(
            series(moscow, moscowNow, evening to -3.0, afterMidnight to -1.0),
            moscow,
            moscowNow,
            WeatherRegionTimezones.resolve("RU-MOW"),
        )
        assertEquals(java.time.LocalDate.parse("2026-12-29"), moscowView.days[0].date)
        assertEquals(1, moscowView.days[0].sampleCount)
        assertEquals(-3.0, moscowView.days[0].lowC!!, 0.0001)
        assertEquals(java.time.LocalDate.parse("2026-12-30"), moscowView.days[1].date)
        assertEquals(1, moscowView.days[1].sampleCount)
        assertEquals(-1.0, moscowView.days[1].lowC!!, 0.0001)

        val east = adaptCompactWeather(
            series(
                vladivostok,
                instant,
                compactInstant("2026-12-29T13:30:00Z") to 4.0,
                compactInstant("2026-12-29T14:00:00Z") to 5.0,
                evening to 6.0,
            ),
            vladivostok,
            instant,
            WeatherRegionTimezones.resolve("RU-PRI"),
        )
        assertEquals(java.time.LocalDate.parse("2026-12-30"), east.days[0].date)
        assertEquals(2, east.days[0].sampleCount)
        assertEquals(5.0, east.days[0].lowC!!, 0.0001)
        assertEquals(6.0, east.days[0].highC!!, 0.0001)
        assertTrue(east.days.none { it.date == java.time.LocalDate.parse("2026-12-29") })
        assertEquals(2, east.days.sumOf { it.sampleCount })

        val fresh = series(moscow, instant, afterMidnight to -1.0)
        assertTrue(forecastMayServeWithoutRequest(fresh, instant))
        assertFalse(fresh.status(instant) == WeatherDataStatus.STALE)
        val expired = fresh.copy(validUntil = instant - 1)
        assertFalse(forecastMayServeWithoutRequest(expired, instant))
        val staleView = adaptCompactWeather(expired, moscow, instant, WeatherRegionTimezones.resolve("RU-MOW"))
        assertTrue(staleView.stale)
        assertEquals(-1.0, staleView.current!!.temperatureC!!, 0.0001)
        assertTrue(staleView.warnings.any { it.contains("не текущая погода") })
        assertEquals(MET_SOURCE_NAME, staleView.sourceName)
        assertTrue(forecastLineShouldBreak(-1, 0, Long.MIN_VALUE, 1L, 3_600_000))
        assertFalse(forecastLineShouldBreak(0, 1, 0L, 3_600_000, 3_600_000))
        assertTrue(forecastLineShouldBreak(0, 2, 0L, 3_600_000, 3_600_000))
        assertTrue(forecastLineShouldBreak(0, 1, 0L, 3_600_000 * 4, 3_600_000))
    }

    @Test fun precipitationSeriesKeepsOnePeriodAndTableModeMatches320dpAnd200Percent() {
        val mixed = listOf(
            WeatherForecastPoint(time = 0L, precipitationMm = 0.0004, precipitationNext6hMm = 9.0),
            WeatherForecastPoint(time = 3_600_000L),
            WeatherForecastPoint(time = 7_200_000L, precipitationMm = 0.2, precipitationNext6hMm = 8.0),
        )
        val hour = requireNotNull(precipitationChartSeries(mixed))
        assertEquals(PrecipitationSeriesKind.HOUR, hour.kind)
        assertEquals(listOf(0, 2), hour.points.map { it.index })
        assertEquals(0.0004, hour.points.first().amountMm, 0.0000001)
        assertEquals(0.2, hour.maxMm, 0.0001)
        assertTrue(hour.points.none { it.amountMm == 9.0 || it.amountMm == 8.0 })

        val six = requireNotNull(precipitationChartSeries(listOf(
            WeatherForecastPoint(time = 0L, precipitationMm = 0.4, precipitationNext6hMm = 1.0),
            WeatherForecastPoint(time = 21_600_000L, precipitationNext6hMm = 2.0),
            WeatherForecastPoint(time = 43_200_000L),
        )))
        assertEquals(PrecipitationSeriesKind.SIX_HOUR, six.kind)
        assertEquals(listOf(1.0, 2.0), six.points.map { it.amountMm })
        assertEquals(2.0, six.maxMm, 0.0001)

        assertNull(precipitationChartSeries(listOf(WeatherForecastPoint(time = 0L, precipitationMm = 1.0))))
        assertNull(precipitationChartSeries(emptyList()))
        assertNull(precipitationChartSeries(listOf(
            WeatherForecastPoint(time = 0L, precipitationMm = Double.NaN),
            WeatherForecastPoint(time = 1L, precipitationMm = -1.0),
        )))
        val zeros = requireNotNull(precipitationChartSeries(listOf(
            WeatherForecastPoint(time = 0L, precipitationMm = 0.0),
            WeatherForecastPoint(time = 1L, precipitationMm = 0.0),
        )))
        assertEquals(0.0, zeros.maxMm, 0.0)

        assertTrue(weatherHourlyPrefersTable(320f, 1f))
        assertTrue(weatherHourlyPrefersTable(320f, 2f))
        assertTrue(weatherHourlyPrefersTable(1080f, 2f))
        assertTrue(weatherHourlyPrefersTable(400f, 1.5f))
        assertTrue(weatherHourlyPrefersTable(Float.NaN, 1f))
        assertTrue(weatherHourlyPrefersTable(400f, Float.NaN))
        assertFalse(weatherHourlyPrefersTable(340f, 1f))
        assertFalse(weatherHourlyPrefersTable(480f, 1.49f))
    }

    private fun series(place: WeatherLocation, now: Long, vararg points: Pair<Long, Double>): WeatherForecast {
        val key = requireNotNull(place.metCoordinates())
        return WeatherForecast(
            locationId = place.id,
            fetchedAt = now - 60_000,
            validUntil = now + 3_600_000,
            sourceName = MET_SOURCE_NAME,
            attribution = MetForecastAdapter.CREDIT,
            hourly = points.map { (time, temp) -> WeatherForecastPoint(time, temperatureC = temp) },
            metCache = MetCacheMetadata(key.first, key.second, null),
        )
    }
}
