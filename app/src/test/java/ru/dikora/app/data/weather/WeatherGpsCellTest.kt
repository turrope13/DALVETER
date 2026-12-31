package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

/** Pure local tests only; coordinates and values are synthetic weather fixtures. */
class WeatherGpsCellTest {
    private val now = 1798710054975L
    private val cell = requireNotNull(WeatherGpsCell.fromCoordinates(55.0799, 38.7849))
    private fun response(latitude: String = cell.latitudeKey, longitude: String = cell.longitudeKey, id: String = cell.id,
                         geometryLat: String = latitude, expiry: Long = now + 3600000): String = """
      {"schemaVersion":3,"targetKind":"GPS_CELL","locationId":"$id","locationLabel":"Приблизительная геопозиция","timezone":null,
       "latitude":"$latitude","longitude":"$longitude","sourceName":"MET Norway Locationforecast 2.0",
       "attribution":"MET Norway / CC BY 4.0 · https://api.met.no/ · https://creativecommons.org/licenses/by/4.0/ · преобразованные данные прогноза",
       "sourceTime":${now - 10000},"receivedAt":${now - 1000},"expiresAt":$expiry,"fetchedAt":${now - 1000},"validUntil":$expiry,"freshness":"CURRENT",
       "forecast":{"type":"Feature","geometry":{"type":"Point","coordinates":[$longitude,$geometryLat]},"properties":{"meta":{"units":{"air_temperature":"celsius","wind_speed":"m/s","precipitation_amount":"mm"}},"timeseries":[{"time":"${Instant.ofEpochMilli(now + 600000)}","data":{"instant":{"details":{"air_temperature":2.0,"wind_speed":3.0}},"next_6_hours":{"details":{"precipitation_amount":1.2}}}}]}}}
    """.trimIndent()
    @Test fun canonicalCellsNeverIncludeRawGps() {
        assertEquals("55.07", cell.latitudeKey); assertEquals("38.78", cell.longitudeKey)
        assertEquals("met_gps_cell_55.07_38.78", cell.id)
        assertEquals(cell, WeatherGpsCell.fromCoordinates(55.071, 38.781))
        assertEquals("0.00", WeatherGpsCell.fromCoordinates(-0.001, 0.001)!!.latitudeKey)
        assertEquals("-180.00", WeatherGpsCell.fromCoordinates(90.0, 180.0)!!.longitudeKey)
        assertNull(WeatherGpsCell.fromCoordinates(Double.NaN, 0.0)); assertNull(WeatherGpsCell.fromCoordinates(91.0, 0.0)); assertNull(WeatherGpsCell.fromCoordinates(0.0, 181.0))
    }
    @Test fun v3CellIsBoundToCoordinatesAndSourceWithMissingMetricsPreserved() {
        val decoded=WeatherGpsCellDecoder.decode(cell,response(),now)
        assertEquals(cell.id,decoded.forecast.locationId)
        assertEquals(2.0,decoded.forecast.hourly.single().temperatureC!!,0.00001)
        assertNull(decoded.forecast.hourly.single().precipitationMm)
        assertEquals(1.2,decoded.forecast.hourly.single().precipitationNext6hMm!!,0.00001)
        assertFalse(decoded.forecast.belongsTo(MetRegionCenters.find("RU-MOS")!!.location()))
        for (invalid in listOf(response(latitude="55.08"),response(id="met_region_RU-MOS"),response(geometryLat="55.08"),response(expiry=now),response().replace("\"GPS_CELL\"","\"REGION\""),response().replace("\"timezone\":null","\"timezone\":\"Europe/Moscow\""))) {
            assertTrue(runCatching { WeatherGpsCellDecoder.decode(cell,invalid,now) }.isFailure)
        }
    }
    @Test fun gpsSelectionRequiresAllPermissionsAndFreshCellOtherwiseSelectedRegion() {
        assertEquals(WeatherLocationChoice.Gps(cell),chooseWeatherLocation(true,true,true,cell,"RU-MOS",null))
        for ((enabled,permission,consent) in listOf(Triple(false,true,true),Triple(true,false,true),Triple(true,true,false)))
            assertEquals(WeatherLocationChoice.Region("RU-MOS"),chooseWeatherLocation(enabled,permission,consent,cell,"RU-MOS",cell.id))
        assertEquals(WeatherLocationChoice.Region("RU-MOS"),chooseWeatherLocation(true,true,true,null,"RU-MOS",cell.id))
        assertEquals(WeatherLocationChoice.SavedOnly(cell.id),chooseWeatherLocation(false,false,false,cell,null,cell.id))
        assertEquals(WeatherLocationChoice.UnsupportedRegion("RU-UNKNOWN"),chooseWeatherLocation(false,false,false,null,"RU-UNKNOWN",cell.id))
        assertEquals(WeatherLocationChoice.NoLocation,chooseWeatherLocation(false,false,false,null,null,null))
    }
}
