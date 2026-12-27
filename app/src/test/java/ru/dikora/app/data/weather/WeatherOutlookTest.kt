package ru.dikora.app.data.weather

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class WeatherOutlookTest {
    private val now = Instant.parse("2026-03-20T14:30:00Z").toEpochMilli()
    private val place = WeatherLocation("a", "А", latitude = 12.125, longitude = 179.9999)
    private val step = WeatherForecastPoint(now + 3_600_000, temperatureC = 0.0, windGustMps = 8.0,
        precipitationMm = 0.0, humidityPercent = 63, pressureHpa = 999.0)
    private val source = WeatherForecast("a", now - 60_000, now + 60_000, "fixture", "fixture",
        hourly = listOf(step, step.copy(time = now + 7_200_000, temperatureC = -2.0, visibilityKm = 0.0)))

    @Test fun changingZoneRegroupsSamplesAcrossMidnightWithoutInventingCoverage() {
        val utc = source.outlook(place, now, ZoneOffset.UTC)!!
        val east = source.outlook(place, now, ZoneId.of("Asia/Vladivostok"))!!
        assertEquals(7, utc.days.size)
        assertEquals(2, utc.days.first().samples.size)
        assertEquals(utc.days[1].date, east.days.first().date)
        assertNull(utc.days.last().lowC)
        assertEquals(-2.0, utc.days.first().lowC)
        assertEquals(0.0, utc.days.first().minVisibilityKm)
        assertEquals(8.0, utc.days.first().peakGustMps)
        assertNull(utc.days.first().peakWindMps)
        assertEquals(0.0, utc.days.first().peakSamplePrecipitationMm)
        assertTrue(utc.nearTerm!!.upcoming)
        assertEquals(60_000L, utc.ageMillis)
        val split = source.outlook(place, now, ZoneOffset.ofHours(8))!!
        assertEquals(listOf(1, 1), split.days.take(2).map { it.samples.size })
    }

    @Test fun staleIsHistoryAndFutureReceiptOrOtherRegionIsRejected() {
        assertNull(source.outlook(place.copy(id = "b"), now, ZoneOffset.UTC))
        assertNull(source.outlook(place, now - 60_001, ZoneOffset.UTC))
        val old = source.outlook(place, now + 60_000, ZoneOffset.UTC)!!
        assertEquals(WeatherDataStatus.STALE, old.status)
        assertNull(old.nearTerm)
    }

    @Test fun solarEventsRespectCivilDateAcrossAntimeridianAndMissingPolarSupport() {
        val zone = ZoneId.of("Asia/Anadyr")
        for (lon in listOf(-179.9999, 179.9999)) {
            val day = source.outlook(place.copy(longitude = lon), now, zone)!!.days.first()
            assertEquals(day.date, day.daylight!!.sunrise!!.atZone(zone).toLocalDate())
            assertEquals(day.date, day.daylight.sunset!!.atZone(zone).toLocalDate())
        }
        for (lat in listOf(-90.0, 90.0)) assertNull(source.outlook(place.copy(latitude = lat), now, zone)!!.days.first().daylight)
    }

    @Test fun invalidMetricOrWrongRegionCannotEnterMetCache() {
        val json = """{"type":"Feature","geometry":{"type":"Point","coordinates":[179.9999,12.125]},
          "properties":{"meta":{"units":{"air_temperature":"celsius","relative_humidity":"%","precipitation_amount":"mm"}},
          "timeseries":[{"time":"2026-03-20T15:00:00Z","data":{"next_6_hours":{"details":{"precipitation_amount":4.5}},"instant":{"details":{
          "air_temperature":0,"relative_humidity":65}}}}]}}"""
        fun decode(raw: String) = MetForecastAdapter.decode(place, now, now + 1000, MetJsonDocument.parse(raw))
        val point = decode(json).hourly.single()
        assertNull(point.windGustMps)
        assertNull(point.precipitationMm)
        assertEquals(4.5, point.precipitationNext6hMm)
        for (invalid in listOf(json.replace("65", "120"), json.replace("12.125", "11.125"),
            json.replace("celsius", "kelvin"), json.replace("4.5", "-1"), json.dropLast(1))) assertTrue(runCatching { decode(invalid) }.isFailure)
    }
}
