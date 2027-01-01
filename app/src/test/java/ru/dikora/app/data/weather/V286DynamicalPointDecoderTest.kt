package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test

/** The fixture contains exact public model values from PC comparison V285, with no user GPS. */
class V286DynamicalPointDecoderTest {
    private val now=1798769430143L
    private val queryId="DALVETER_PUBLIC_KIROV_MODEL_COMPARISON"
    private fun fixture()=requireNotNull(javaClass.getResourceAsStream("/v286/gfs-point-kirov-v285.json")).bufferedReader(Charsets.UTF_8).use { it.readText() }

    @Test fun realPointApiDataNormalizesToSameModelWithoutInventedMetrics() {
        val forecast=runCatching { DynamicalPointDecoder.decode("RU-KIR",queryId,fixture(),now) }.getOrNull()
        assertNotNull("V286_ACTUAL_POINT_API_DECODE",forecast)
        val f=forecast!!
        val location=requireNotNull(MetRegionCenters.find("RU-KIR")).location()
        assertEquals("NOAA GFS · dynamical.org",f.sourceName)
        assertTrue(f.belongsTo(location))
        assertEquals(now,f.fetchedAt)
        assertEquals(now+3*3_600_000L,f.validUntil)
        assertEquals(1798740000000L,f.gfsCache!!.modelRunAt)
        assertEquals(58.5,f.gfsCache!!.gridLatitude,0.0)
        assertEquals(49.75,f.gfsCache!!.gridLongitude,0.0)
        assertNull(f.metCache)
        assertNull(f.current)
        assertEquals(4,f.hourly.size)
        val first=f.hourly.first()
        assertEquals(-8.25,first.temperatureC!!,0.0)
        assertEquals(1031.68,first.pressureHpa!!,0.001)
        assertEquals(93,first.humidityPercent)
        assertEquals(3.1376696293786255,first.windSpeedMps!!,0.00001)
        assertEquals(161,first.windDirectionDegrees)
        assertEquals(100.0,first.cloudCoverPreviousIntervalPercent!!,0.0)
        assertNull(first.cloudCoverPercent)
        assertEquals(0.0,first.precipitationMm!!,0.0)
        assertNull(f.hourly.last().precipitationMm)
        assertTrue(f.hourly.all { it.precipitationNext6hMm==null && it.windGustMps==null && it.feelsLikeC==null })
    }

    @Test fun rejectsWrongIdentityUnitsGridOrTimeAndUnknownReceipt() {
        val valid=fixture()
        val invalid=listOf(
            valid.replace("noaa-gfs-forecast","noaa-gfs-forecast-virtual"),
            valid.replace("0.2.7","9.9.9"),
            valid.replace("degree_Celsius","kelvin"),
            valid.replace("58.59","60.59"),
            valid.replace("49.75","50.75"),
            valid.replace("TA3CAJYYJSFDH0V1DZMG","?"),
            valid.replace("2027-01-01T04:00:00Z","2027-01-01T05:00:00Z"),
            valid.replace("            10\n          ]","            11\n          ]"),
            valid.dropLast(10),
        )
        invalid.forEach { bad ->
            assertNotEquals("Invalid fixture must change",valid,bad)
            assertTrue(runCatching { DynamicalPointDecoder.decode("RU-KIR",queryId,bad,now) }.isFailure)
        }
        assertTrue(runCatching { DynamicalPointDecoder.decode("RU-PRI",queryId,valid,now) }.isFailure)
        assertTrue(runCatching { DynamicalPointDecoder.decode("RU-KIR","OTHER_QUERY",valid,now) }.isFailure)
        assertTrue(runCatching { DynamicalPointDecoder.decode("RU-KIR",queryId,valid,now+24*3_600_000L) }.isFailure)
    }
}
