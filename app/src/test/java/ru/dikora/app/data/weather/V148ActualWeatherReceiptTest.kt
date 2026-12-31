package ru.dikora.app.data.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual MET Norway response through the existing gateway at 09:40 UTC 31 Dec 2026.
 * Public Kolomna region center, not user GPS. Frozen clock; no network calls in CI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V148ActualWeatherReceiptTest {
    private val now = 1798710054975L
    private val recorded = requireNotNull(javaClass.getResourceAsStream("/v148/gateway-kolomna-envelope.json")).bufferedReader(Charsets.UTF_8).use { it.readText() }
    private fun cleanStorage(): Pair<Context, SharedPreferencesWeatherStorage> {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        return ctx to SharedPreferencesWeatherStorage(ctx)
    }

    @Test fun realGatewayPayloadDecodesAndPersistsWithoutInventedMetrics() {
        val (ctx, storage) = cleanStorage()
        var calls = 0
        val bridge = WeatherGatewayRepositoryBridge(storage, { region, check ->
            check()
            assertEquals("RU-MOS", region)
            calls++
            WeatherGatewayHttpResult.Ok(recorded)
        }, { now })
        val fresh = bridge.refreshRegion("RU-MOS", { true }, { true })
        assertTrue(fresh.toString(), fresh is WeatherUiState.FreshOnline)
        val forecast = (fresh as WeatherUiState.FreshOnline).forecast
        assertEquals(1798710053975L, forecast.fetchedAt)
        assertEquals(1798711932000L, forecast.validUntil)
        assertTrue(forecast.attribution.contains("MET Norway"))
        assertEquals(90, forecast.hourly.size)
        val first = forecast.hourly.first()
        assertEquals(1.1, first.temperatureC!!, 0.000001)
        assertEquals(4.2, first.windSpeedMps!!, 0.000001)
        assertEquals(0.0, first.precipitationMm!!, 0.000001)
        assertEquals(0.0, first.precipitationNext6hMm!!, 0.000001)
        assertEquals(1, calls)
        val reopened = SharedPreferencesWeatherStorage(ctx)
        val reread = reopened.load() as WeatherLoadResult.Success
        assertEquals(forecast, reread.forecasts.single())
        val offline = WeatherGatewayRepositoryBridge(reopened, { _, _ -> error("Valid cache must not fetch") }, { now })
        assertTrue(offline.refreshRegion("RU-MOS", { false }, { true }) is WeatherUiState.ValidCache)
        assertTrue(readOfflineWeatherRegion(reopened, "RU-MOS", 1798711932001L) is WeatherUiState.StaleOffline)
        assertFalse(readOfflineWeatherRegion(reopened, "RU-MOW", now) is WeatherUiState.ValidCache)
    }

    @Test fun realPayloadForDifferentRegionIsNotPersisted() {
        val (ctx, storage) = cleanStorage()
        val bridge = WeatherGatewayRepositoryBridge(storage, { _, _ -> WeatherGatewayHttpResult.Ok(recorded) }, { now })
        assertTrue(bridge.refreshRegion("RU-MOW", { true }, { true }) is WeatherUiState.InvalidSchema)
        val reopened = SharedPreferencesWeatherStorage(ctx).load() as WeatherLoadResult.Success
        assertTrue(reopened.forecasts.isEmpty())
    }
}
