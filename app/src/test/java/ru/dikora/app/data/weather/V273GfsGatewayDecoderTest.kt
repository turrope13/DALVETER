package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test

/** Actual public Kirov GFS model receipt, not a current observation or an end-user location. */
class V273GfsGatewayDecoderTest {
    private val received=1798766464771L
    private val expiry=1798777264771L
    private val now=received+1000L
    private fun fixture()=requireNotNull(javaClass.getResourceAsStream("/v273/gfs-kirov-horizon-envelope-v3.json"))
        .bufferedReader(Charsets.UTF_8).use { it.readText() }

    @Test fun actualFullHorizonDecodesAsDistinctProviderWithoutInventingValues() {
        val result=runCatching { GfsGatewayDecoder.decode("RU-KIR",fixture(),now) }
        assertTrue("V273_DISTINCT_GFS_DECODE",result.isSuccess)
        val f=result.getOrThrow()
        val center=MetRegionCenters.find("RU-KIR")!!.location()
        assertTrue(f.belongsTo(center))
        assertEquals("NOAA GFS · dynamical.org",f.sourceName)
        assertFalse(f.sourceName==MET_SOURCE_NAME)
        assertNull(f.metCache)
        assertNull(f.current)
        assertTrue(f.daily.isEmpty())
        assertEquals(133,f.hourly.size)
        assertEquals(received,f.fetchedAt)
        assertEquals(expiry,f.validUntil)
        assertEquals(WeatherDataStatus.CURRENT,f.status(now))
        assertEquals(WeatherDataStatus.STALE,f.status(expiry))
        assertEquals(-8.25,f.hourly.first().temperatureC!!,0.0001)
        assertEquals(1031.68,f.hourly.first().pressureHpa!!,0.0001)
        assertEquals(93,f.hourly.first().humidityPercent)
        assertNull(f.hourly.first().cloudCoverPercent)
        assertNull(f.hourly.first().feelsLikeC)
        assertNull(f.hourly.first().windGustMps)
        val gaps=f.hourly.zipWithNext().filter { (a,b)->b.time-a.time==3*3_600_000L }
        assertTrue(gaps.isNotEmpty())
        gaps.forEach { (a,_)->assertNull(a.precipitationMm) }
    }
}
