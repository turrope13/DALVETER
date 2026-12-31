package ru.dikora.app.data.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class WeatherGpsStorageTest {
    private val now = 1798710054975L
    private val a = WeatherGpsCell.fromCoordinates(55.071,38.781)!!
    private val b = WeatherGpsCell.fromCoordinates(55.081,38.781)!!
    private fun body(cell: WeatherGpsCell, at: Long = now): String = """
      {"schemaVersion":3,"targetKind":"GPS_CELL","locationId":"${cell.id}","locationLabel":"Приблизительная геопозиция","timezone":null,
       "latitude":"${cell.latitudeKey}","longitude":"${cell.longitudeKey}","sourceName":"MET Norway Locationforecast 2.0",
       "attribution":"MET Norway / CC BY 4.0 · https://api.met.no/ · https://creativecommons.org/licenses/by/4.0/ · преобразованные данные прогноза",
       "sourceTime":${at - 10000},"receivedAt":${at - 1000},"expiresAt":${at + 3600000},"fetchedAt":${at - 1000},"validUntil":${at + 3600000},"freshness":"CURRENT",
       "forecast":{"type":"Feature","geometry":{"type":"Point","coordinates":[${cell.longitudeKey},${cell.latitudeKey}]},"properties":{"meta":{"units":{"air_temperature":"celsius","wind_speed":"m/s","precipitation_amount":"mm"}},"timeseries":[{"time":"${Instant.ofEpochMilli(at + 600000)}","data":{"instant":{"details":{"air_temperature":2.0,"wind_speed":3.0}},"next_6_hours":{"details":{"precipitation_amount":1.2}}}}]}}}
    """.trimIndent()
    private fun context(): Context = ApplicationProvider.getApplicationContext<Context>()
    private fun clean(): SharedPreferencesWeatherStorage {
        val ctx=context()
        assertTrue(ctx.getSharedPreferences(SharedPreferencesWeatherStorage.GPS_FORECAST_PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        return SharedPreferencesWeatherStorage.gpsForecastCache(ctx)
    }
    @Test fun gpsTransportUsesOnlyCanonicalCellAndPinnedOwnerHost() {
        var opened = ""
        val transport = WeatherGatewayTransport("https://weather.example.test/v1/weather","weather.example.test",open={url -> opened=url.toExternalForm(); throw IOException("test only")})
        assertTrue(runCatching { transport.getGpsCell(a){} }.isFailure)
        assertEquals("https://weather.example.test/v2/weather/gps?lat=55.07&lon=38.78",opened)
        opened=""
        assertTrue(runCatching { transport.getGpsCell(a){error("revoked")} }.isFailure)
        assertEquals("",opened)
    }
    @Test fun gpsOneSlotCacheReopensAndDoesNotMutateRegionOrPersonalWeather() {
        val gps=clean(); val normal=SharedPreferencesWeatherStorage(context())
        val before=WeatherSnapshot(locations=listOf(WeatherLocation(id="personal-place",name="Личное место",lastUsedAt=now)))
        assertTrue(normal.update{before} is WeatherWriteResult.Updated)
        val wrongStore=WeatherGpsGatewayBridge(normal,{_,_->error("personal store must not be used")},{now})
        assertTrue(wrongStore.refresh(a,{true},{true}) is GpsWeatherResult.Unavailable)
        var calls=0
        val bridge=WeatherGpsGatewayBridge(gps,{cell,check-> check(); calls++; WeatherGatewayHttpResult.Ok(body(cell))},{now})
        assertTrue(bridge.refresh(a,{false},{true}) is GpsWeatherResult.Unavailable)
        assertEquals(0,calls)
        val fresh=bridge.refresh(a,{true},{true}) as GpsWeatherResult.Available
        assertEquals(a,fresh.cell); assertEquals(1,calls); assertFalse(fresh.savedOnly)
        val reopened=WeatherGpsGatewayBridge(SharedPreferencesWeatherStorage.gpsForecastCache(context()),{_,_->error("valid cache must not fetch")},{now})
        val saved=reopened.lastSaved() as GpsWeatherResult.Available
        assertEquals(a,saved.cell); assertTrue(saved.savedOnly); assertEquals(fresh.forecast,saved.forecast)
        assertTrue(reopened.refresh(a,{true},{true}) is GpsWeatherResult.Available)
        assertEquals(1,calls)
        assertTrue(bridge.refresh(b,{true},{true}) is GpsWeatherResult.Available)
        assertEquals(2,calls)
        val after=SharedPreferencesWeatherStorage.gpsForecastCache(context()).load() as WeatherLoadResult.Success
        assertEquals(listOf(b.id),after.locations.map{it.id}); assertEquals(listOf(b.id),after.forecasts.map{it.locationId})
        val unchanged=normal.load() as WeatherLoadResult.Success
        assertEquals(before.locations,unchanged.locations); assertTrue(unchanged.forecasts.isEmpty())
    }
    @Test fun revokedOrWrongCellResponseDoesNotReplaceLastSaved() {
        val gps=clean(); val seed=WeatherGpsGatewayBridge(gps,{cell,_->WeatherGatewayHttpResult.Ok(body(cell))},{now})
        assertTrue(seed.refresh(a,{true},{true}) is GpsWeatherResult.Available)
        val before=gps.load()
        var granted=true
        val revoked=WeatherGpsGatewayBridge(gps,{_,_->granted=false; WeatherGatewayHttpResult.Ok(body(b))},{now})
        assertTrue(revoked.refresh(b,{granted},{true}) is GpsWeatherResult.Unavailable)
        assertEquals(before,gps.load())
        val foreign=WeatherGpsGatewayBridge(gps,{_,_->WeatherGatewayHttpResult.Ok(body(a))},{now})
        assertTrue(foreign.refresh(b,{true},{true}) is GpsWeatherResult.Unavailable)
        assertEquals(before,gps.load())
        assertEquals(a,(foreign.lastSaved() as GpsWeatherResult.Available).cell)
    }
}
