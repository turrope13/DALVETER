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

/** A typed GFS cell must never reach old owner-MET dispatch, decoder or cache. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class V343MetGpsProviderGuardTest {
    private val now = 1798710054975L
    private val cell = requireNotNull(WeatherGpsCell.fromGfsCoordinates(55.0,38.75))
    private fun body(): String = """
      {"schemaVersion":3,"targetKind":"GPS_CELL","locationId":"${cell.id}","locationLabel":"Приблизительная геопозиция","timezone":null,
       "latitude":"${cell.latitudeKey}","longitude":"${cell.longitudeKey}","sourceName":"MET Norway Locationforecast 2.0",
       "attribution":"MET Norway / CC BY 4.0 · https://api.met.no/ · https://creativecommons.org/licenses/by/4.0/ · преобразованные данные прогноза",
       "sourceTime":${now - 10000},"receivedAt":${now - 1000},"expiresAt":${now + 3600000},"fetchedAt":${now - 1000},"validUntil":${now + 3600000},"freshness":"CURRENT",
       "forecast":{"type":"Feature","geometry":{"type":"Point","coordinates":[${cell.longitudeKey},${cell.latitudeKey}]},"properties":{"meta":{"units":{"air_temperature":"celsius","wind_speed":"m/s","precipitation_amount":"mm"}},"timeseries":[{"time":"${Instant.ofEpochMilli(now + 600000)}","data":{"instant":{"details":{"air_temperature":2.0,"wind_speed":3.0}},"next_6_hours":{"details":{"precipitation_amount":1.2}}}}]}}}
    """.trimIndent()
    @Test fun metDecoderRejectsGfsKindEvenWhenSyntheticEnvelopeMatches() {
        assertTrue(runCatching { WeatherGpsCellDecoder.decode(cell,body(),now) }.isFailure)
    }
    @Test fun metTransportRejectsGfsKindBeforeOpeningConnection() {
        var opens=0
        val transport=WeatherGatewayTransport("https://weather.example.test/v1/weather","weather.example.test",
            open={ _ -> opens++; throw IOException("fake test only") })
        assertTrue(runCatching { transport.getGpsCell(cell){} }.isFailure)
        assertEquals(0,opens)
    }
    @Test fun metBridgeRejectsGfsKindBeforeFetchAndDoesNotMutateCache() {
        val ctx=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(ctx.getSharedPreferences(SharedPreferencesWeatherStorage.GPS_FORECAST_PREFERENCES_NAME,Context.MODE_PRIVATE).edit().clear().commit())
        val gps=SharedPreferencesWeatherStorage.gpsForecastCache(ctx)
        val before=gps.load()
        var calls=0
        val bridge=WeatherGpsGatewayBridge(gps,{_,_->calls++; WeatherGatewayHttpResult.Ok(body())},{now})
        val result=bridge.refresh(cell,{true},{true})
        assertEquals(0,calls)
        assertTrue(result is GpsWeatherResult.Unavailable)
        assertEquals(before,gps.load())
    }
}
