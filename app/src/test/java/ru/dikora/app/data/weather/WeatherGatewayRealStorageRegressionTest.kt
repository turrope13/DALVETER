package ru.dikora.app.data.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.ui.screens.weatherSixHourPrecipitationAmount
import java.time.Instant
import java.util.concurrent.CancellationException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherGatewayRealStorageRegressionTest {
    private val now = Instant.parse("2026-12-29T10:00:00Z").toEpochMilli()

    // Fixed public region center; the response is entirely synthetic.
    private fun forecastAt(clock: Long) = """
        {"schemaVersion":2,"regionId":"RU-MOW","locationId":"met_region_RU-MOW","locationLabel":"Москва",
         "timezone":"Europe/Moscow","sourceName":"MET Norway Locationforecast 2.0","attribution":"MET Norway / CC BY 4.0 · https://api.met.no/ · https://creativecommons.org/licenses/by/4.0/ · преобразованные данные прогноза",
         "sourceTime":${clock - 300_000},"receivedAt":${clock - 10_000},"expiresAt":${clock + 3_600_000},
         "fetchedAt":${clock - 10_000},"validUntil":${clock + 3_600_000},"freshness":"CURRENT",
         "forecast":{"type":"Feature","geometry":{"type":"Point","coordinates":[37.6135,55.7541]},
         "properties":{"meta":{"units":{"air_temperature":"celsius","wind_speed":"m/s","precipitation_amount":"mm"}},
         "timeseries":[{"time":"${Instant.ofEpochMilli(clock + 1_800_000L)}","data":{"instant":{"details":{"air_temperature":-3.0,"wind_speed":2.5}},"next_1_hours":{"details":{"precipitation_amount":0.0004}},"next_6_hours":{"details":{"precipitation_amount":1.2}}}}]}}}
    """.trimIndent()

    private fun cleanStorage(): Pair<Context, SharedPreferencesWeatherStorage> {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        return ctx to SharedPreferencesWeatherStorage(ctx)
    }

    private fun seed(storage: SharedPreferencesWeatherStorage): WeatherLoadResult.Success {
        val bridge = WeatherGatewayRepositoryBridge(storage, { _, _ ->
            WeatherGatewayHttpResult.Ok(forecastAt(now))
        }, { now })
        assertTrue(bridge.refreshRegion("RU-MOW", { true }, { true }) is WeatherUiState.FreshOnline)
        return storage.load() as WeatherLoadResult.Success
    }

    @Test fun gatewayCancellationAfterResponsePreservesReopenedSnapshot() {
        val (ctx, storage) = cleanStorage()
        val before = seed(storage)
        val later = now + 4_000_000L
        val reopened = SharedPreferencesWeatherStorage(ctx)
        assertEquals(before, reopened.load())
        val cancelled = CancellationException("Synthetic response cancelled")
        var responseArrived = false
        val bridge = WeatherGatewayRepositoryBridge(reopened, { _, _ ->
            responseArrived = true
            WeatherGatewayHttpResult.Ok(forecastAt(later))
        }, { later })

        val result = runCatching {
            bridge.refreshRegion("RU-MOW", { true }, { true }) {
                if (responseArrived) throw cancelled
            }
        }
        assertTrue(responseArrived)
        assertSame(cancelled, result.exceptionOrNull())
        assertEquals(before, SharedPreferencesWeatherStorage(ctx).load())
    }

    @Test fun gatewayRoundTripPreservesSimultaneousTraceAndSixHourAmountAndReusesCache() {
        val (ctx, storage) = cleanStorage()
        val before = seed(storage)
        val reopened = SharedPreferencesWeatherStorage(ctx)
        assertEquals(before, reopened.load())
        var calls = 0
        val bridge = WeatherGatewayRepositoryBridge(reopened, { _, _ ->
            calls++
            WeatherGatewayHttpResult.Unavailable(503)
        }, { now })
        assertTrue(bridge.refreshRegion("RU-MOW", { true }, { true }) is WeatherUiState.ValidCache)
        assertEquals(0, calls)
        val after = SharedPreferencesWeatherStorage(ctx).load() as WeatherLoadResult.Success
        assertEquals(before, after)
        val point = after.forecasts.single().hourly.single()
        assertEquals(0.0004, point.precipitationMm!!, 0.000001)
        assertEquals(1.2, point.precipitationNext6hMm!!, 0.000001)
        assertEquals("< 0,001", weatherSixHourPrecipitationAmount(point.precipitationMm!!))
        assertEquals("1,2", weatherSixHourPrecipitationAmount(point.precipitationNext6hMm!!))
    }
}
