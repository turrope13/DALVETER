package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test

/** Actual public Kirov point receipt from V311: 130 model times, seven variables, no user GPS. */
class V321DynamicalFullPointReceiptTest {
    private val now = 1798777290863L
    private val query = "DALVETER_REGION_RU-KIR"
    private fun fixture() = requireNotNull(javaClass.getResourceAsStream("/v321/gfs-point-kirov-v311.json"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() }

    @Test fun exactPublicFullHorizonDecodesWithIdentityAndTimeResolution() {
        val forecast = DynamicalPointDecoder.decode("RU-KIR", query, fixture(), now)
        val location = requireNotNull(MetRegionCenters.find("RU-KIR")).location()
        assertTrue(forecast.belongsTo(location))
        assertEquals("NOAA GFS · dynamical.org", forecast.sourceName)
        assertEquals(now, forecast.fetchedAt)
        assertEquals(now + 3 * 3_600_000L, forecast.validUntil)
        assertEquals(1798740000000L, forecast.gfsCache!!.modelRunAt)
        assertEquals(58.5, forecast.gfsCache!!.gridLatitude, 0.0)
        assertEquals(49.75, forecast.gfsCache!!.gridLongitude, 0.0)
        assertNull(forecast.current)
        assertNull(forecast.metCache)
        val points = forecast.hourly
        assertEquals(130, points.size)
        assertEquals(1798776000000L, points.first().time)
        assertEquals(1799377200000L, points.last().time)
        assertTrue(points.zipWithNext().take(110).all { (a,b) -> b.time-a.time==3_600_000L })
        assertTrue(points.zipWithNext().drop(110).all { (a,b) -> b.time-a.time==10_800_000L })
        val first = points.first()
        assertEquals(-7.78125, first.temperatureC!!, 0.0)
        assertEquals(1032.32, first.pressureHpa!!, 0.00001)
        assertEquals(93, first.humidityPercent)
        assertEquals(3.286639918385493, first.windSpeedMps!!, 0.00001)
        assertEquals(160, first.windDirectionDegrees)
        assertEquals(100.0, first.cloudCoverPreviousIntervalPercent!!, 0.0)
        assertEquals(-8.875, points.last().temperatureC!!, 0.0)
        assertTrue(points.all { it.temperatureC != null && it.pressureHpa != null && it.humidityPercent != null &&
            it.windSpeedMps != null && it.cloudCoverPreviousIntervalPercent != null })
    }

    @Test fun exactPrecipitationIntervalsAndUnsupportedFieldsRemainHonest() {
        val points = DynamicalPointDecoder.decode("RU-KIR", query, fixture(), now).hourly
        assertEquals(0.0, points.first().precipitationMm!!, 0.0)
        assertEquals(0.0, points.first().precipitationNext6hMm!!, 0.0)
        assertEquals(0.3124237060546875, points[78].precipitationMm!!, 0.000001)
        assertEquals(0.56304931640625, points[78].precipitationNext6hMm!!, 0.000001)
        assertNull(points[111].precipitationMm)
        assertEquals(0.0, points[111].precipitationNext6hMm!!, 0.0)
        assertNull(points.last().precipitationMm)
        assertNull(points.last().precipitationNext6hMm)
        assertTrue(points.all { it.windGustMps == null && it.feelsLikeC == null &&
            it.precipitationProbabilityPercent == null && it.visibilityKm == null && it.cloudCoverPercent == null })
    }

    @Test fun actualFullReceiptFailsClosedOnWrongRegionQueryOrExpiredModel() {
        val body = fixture()
        assertTrue(runCatching { DynamicalPointDecoder.decode("RU-PRI", query, body, now) }.isFailure)
        assertTrue(runCatching { DynamicalPointDecoder.decode("RU-KIR", "OTHER_QUERY", body, now) }.isFailure)
        assertTrue(runCatching { DynamicalPointDecoder.decode("RU-KIR", query, body, now+24*3_600_000L) }.isFailure)
    }
}
