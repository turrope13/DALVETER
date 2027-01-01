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
        assertNotNull(f.gfsCache)
        assertEquals(1798740000000L,f.gfsCache!!.modelRunAt)
        assertEquals(58.5,f.gfsCache!!.gridLatitude,0.0)
        assertEquals(49.75,f.gfsCache!!.gridLongitude,0.0)
        assertFalse(f.belongsTo(center.copy(latitude=center.latitude!!+0.25)))
        assertFalse(f.copy(gfsCache=null).belongsTo(center))
        assertEquals(100.0,f.hourly.first().cloudCoverPreviousIntervalPercent!!,0.0)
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

    @Test fun wrongSourceRegionGridLicenseOrFreshnessFailsClosed() {
        val raw=fixture()
        val variants=listOf(
            raw.replace("\"providerId\":\"noaa_gfs_dynamical\"","\"providerId\":\"met\""),
            raw.replace("\"licenseUrl\":\"https://creativecommons.org/licenses/by/4.0/\"","\"licenseUrl\":\"https://other.invalid/\""),
            raw.replace("\"regionId\":\"RU-KIR\"","\"regionId\":\"RU-MOS\""),
            raw.replace("\"latitude\":58.5,","\"latitude\":59.0,"),
            raw.replace("\"sourceTime\":1798740000000","\"sourceTime\":1798766464772"),
            raw.replace("\"expiresAt\":1798777264771","\"expiresAt\":1798777264772"),
            raw.replace("\"freshness\":\"CURRENT\"","\"freshness\":\"STALE\""),
            raw.replaceFirst("\"windGustMps\":null","\"windGustMps\":9")
        )
        variants.forEachIndexed { index,body ->
            assertNotEquals("mutation $index",raw,body)
            assertTrue("invalid envelope $index",runCatching { GfsGatewayDecoder.decode("RU-KIR",body,now) }.isFailure)
        }
        assertTrue(runCatching { GfsGatewayDecoder.decode("RU-MOS",raw,now) }.isFailure)
        assertTrue(runCatching { GfsGatewayDecoder.decode("RU-KIR",raw,expiry) }.isFailure)
        val stale=GfsGatewayDecoder.decode("RU-KIR",raw.replace("\"freshness\":\"CURRENT\"","\"freshness\":\"STALE\""),expiry)
        assertEquals(WeatherDataStatus.STALE,stale.status(expiry))
        assertNull(stale.nearbySample(expiry))
    }
}
