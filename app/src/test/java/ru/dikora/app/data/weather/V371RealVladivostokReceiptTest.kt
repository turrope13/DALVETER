package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

/** Actual V350 public Vladivostok model receipt obtained once from PC after 3h gate; no user GPS. */
class V371RealVladivostokReceiptTest {
    private val now=1798788108209L
    private val query="DALVETER_REGION_RU-PRI"
    private fun body()=requireNotNull(javaClass.getResourceAsStream("/v371/gfs-point-vladivostok-v350.json"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() }

    @Test fun exactPublicFarEastModelDecodesFullHorizonWithoutInventingMissingMetrics() {
        val forecast=DynamicalPointDecoder.decode("RU-PRI",query,body(),now)
        val location=requireNotNull(MetRegionCenters.find("RU-PRI")).location()
        assertTrue(forecast.belongsTo(location))
        assertEquals(GFS_SOURCE_NAME,forecast.sourceName)
        assertEquals(now,forecast.fetchedAt)
        assertEquals(now+3*3_600_000L,forecast.validUntil)
        assertNull(forecast.metCache)
        assertNull(forecast.current)
        val meta=forecast.gfsCache!!
        assertEquals(1798761600000L,meta.modelRunAt)
        assertEquals(43.25,meta.gridLatitude,0.0)
        assertEquals(132.0,meta.gridLongitude,0.0)
        val points=forecast.hourly
        assertEquals(132,points.size)
        assertEquals(Instant.parse("2027-01-01T07:00:00Z").toEpochMilli(),points.first().time)
        assertEquals(Instant.parse("2027-01-08T06:00:00Z").toEpochMilli(),points.last().time)
        assertEquals(-14.125,points.first().temperatureC!!,0.0)
        assertEquals(1013.76,points.first().pressureHpa!!,0.00001)
        assertEquals(58,points.first().humidityPercent)
        assertEquals(6.3125,points.first().cloudCoverPreviousIntervalPercent!!,0.0)
        assertEquals(-8.125,points.last().temperatureC!!,0.0)
        assertTrue(points.all { it.temperatureC!=null && it.pressureHpa!=null && it.humidityPercent!=null &&
            it.windSpeedMps!=null && it.cloudCoverPreviousIntervalPercent!=null })
        assertTrue(points.all { it.windGustMps==null && it.feelsLikeC==null &&
            it.precipitationProbabilityPercent==null && it.visibilityKm==null })
        assertTrue(points.zipWithNext().all { (a,b)-> b.time-a.time in setOf(3_600_000L,10_800_000L) })
        assertNull(points.last().precipitationMm)
    }

    @Test fun rejectsWrongPublicRegionQueryAndExpiredModel() {
        val receipt=body()
        assertTrue(runCatching { DynamicalPointDecoder.decode("RU-KIR",query,receipt,now) }.isFailure)
        assertTrue(runCatching { DynamicalPointDecoder.decode("RU-PRI","OTHER",receipt,now) }.isFailure)
        assertTrue(runCatching { DynamicalPointDecoder.decode("RU-PRI",query,receipt,now+24*3_600_000L) }.isFailure)
    }
}
