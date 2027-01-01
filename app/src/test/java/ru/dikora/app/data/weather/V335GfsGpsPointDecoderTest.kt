package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test

/** Historical public city model fixture, adapted only to test coarse-cell identity. No real GPS or network. */
class V335GfsGpsPointDecoderTest {
    private val now = 1798777290863L
    private val cell = requireNotNull(WeatherGpsCell.fromGfsCoordinates(58.5, 49.75))
    private fun original() = requireNotNull(javaClass.getResourceAsStream("/v321/gfs-point-kirov-v311.json"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() }
    private fun adapted() = original()
        .replace("\"requested\":{\"latitude\":58.59,\"longitude\":49.6699}", "\"requested\":{\"latitude\":58.5,\"longitude\":49.75}")
        .replace("DALVETER_REGION_RU-KIR", "DALVETER_GPS_GRID")
        .also { assertNotEquals(original(), it) }

    @Test fun coarseGpsCellOwnsExactModelAndNeverRegionalCache() {
        val forecast = runCatching { DynamicalPointDecoder.decodeGps(cell, adapted(), now) }.getOrNull()
        assertNotNull(forecast)
        val f = requireNotNull(forecast)
        assertTrue(f.belongsTo(cell.location(now)))
        assertFalse(f.belongsTo(requireNotNull(MetRegionCenters.find("RU-KIR")).location()))
        assertEquals(cell.id, f.locationId)
        assertEquals(130, f.hourly.size)
        assertEquals(-7.78125, f.hourly.first().temperatureC!!, 0.0)
        assertNull(f.metCache)
        assertNull(f.current)
        assertEquals(58.5, f.gfsCache!!.gridLatitude, 0.0)
        assertEquals(49.75, f.gfsCache!!.gridLongitude, 0.0)
        assertEquals(now + 3*3_600_000L, f.validUntil)
    }

    @Test fun checksCancellationAndPreservesModelIntervals() {
        var checks = 0
        val forecast = runCatching { DynamicalPointDecoder.decodeGps(cell, adapted(), now) { checks++ } }.getOrNull()
        assertNotNull(forecast)
        assertTrue(checks >= 130)
        val f = requireNotNull(forecast)
        assertNull(f.hourly[111].precipitationMm)
        assertEquals(0.56304931640625, f.hourly[78].precipitationNext6hMm!!, 0.000001)
        assertTrue(f.hourly.all { it.windGustMps == null && it.feelsLikeC == null })
    }

    @Test fun rejectsRegionWrongCellMetKindQueryAndExpiredModel() {
        val body = adapted()
        val other = requireNotNull(WeatherGpsCell.fromGfsCoordinates(58.75,49.75))
        val met = requireNotNull(WeatherGpsCell.fromCoordinates(58.5,49.75))
        assertTrue(runCatching { DynamicalPointDecoder.decodeGps(cell, original(), now) }.isFailure)
        assertTrue(runCatching { DynamicalPointDecoder.decodeGps(other, body, now) }.isFailure)
        assertTrue(runCatching { DynamicalPointDecoder.decodeGps(met, body, now) }.isFailure)
        assertTrue(runCatching { DynamicalPointDecoder.decodeGps(cell, body.replace("DALVETER_GPS_GRID", "OTHER_QUERY"), now) }.isFailure)
        assertTrue(runCatching { DynamicalPointDecoder.decodeGps(cell, body, now+24*3_600_000L) }.isFailure)
    }

    @Test fun rejectsIncorrectGridAndRegionalDecoderRejectsGpsIdentity() {
        val body = adapted()
        val wrongGrid = body.replace("\"latitudeIndex\":126", "\"latitudeIndex\":127")
        assertNotEquals(body, wrongGrid)
        assertTrue(runCatching { DynamicalPointDecoder.decodeGps(cell, wrongGrid, now) }.isFailure)
        assertTrue(runCatching { DynamicalPointDecoder.decode("RU-KIR", "DALVETER_GPS_GRID", body, now) }.isFailure)
        assertTrue(runCatching { DynamicalPointDecoder.decode(cell.id, "DALVETER_GPS_GRID", body, now) }.isFailure)
    }
}
