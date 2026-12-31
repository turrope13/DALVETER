package ru.dikora.app.data.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V228WeatherStaleGatewayTest {
    private val now = Instant.parse("2026-12-29T10:00:00Z").toEpochMilli()
    private val hour = 3_600_000L
    private fun body(
        received: Long = now - 2*hour,
        expires: Long = now - hour,
        status: String = "STALE",
        region: String = "RU-MOW",
        lon: String = "37.6135",
    ) = """
        {"schemaVersion":2,"regionId":"$region","locationId":"met_region_$region","locationLabel":"Москва",
        "timezone":"Europe/Moscow","sourceName":"MET Norway Locationforecast 2.0",
        "attribution":"MET Norway / CC BY 4.0 · https://api.met.no/ · https://creativecommons.org/licenses/by/4.0/ · преобразованные данные прогноза",
        "sourceTime":${received-300_000},"receivedAt":$received,"expiresAt":$expires,
        "fetchedAt":$received,"validUntil":$expires,"freshness":"$status",
        "forecast":{"type":"Feature","geometry":{"type":"Point","coordinates":[$lon,55.7541]},
        "properties":{"meta":{"units":{"air_temperature":"celsius","wind_speed":"m/s"}},
        "timeseries":[{"time":"2026-12-29T09:00:00Z","data":{"instant":{"details":{"air_temperature":-3.0,"wind_speed":2.5}}}},
        {"time":"2026-12-29T11:00:00Z","data":{"instant":{"details":{"air_temperature":-2.0,"wind_speed":2.0}}}}]}}}
    """.trimIndent()

    private fun emptyStorage(): SharedPreferencesWeatherStorage {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(ctx.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit())
        return SharedPreferencesWeatherStorage(ctx)
    }

    @Test fun explicitExpiredReceiptIsStoredAsHistoryOnEmptyInstall() {
        val storage = emptyStorage()
        val bridge = WeatherGatewayRepositoryBridge(storage, { _, _ -> WeatherGatewayHttpResult.Ok(body()) }, { now })
        val result = bridge.refreshRegion("RU-MOW", { true }, { true })
        assertTrue("V228_STALE_EMPTY_INSTALL: explicit historical receipt must be readable, never current", result is WeatherUiState.StaleOffline)
        val saved = (storage.load() as WeatherLoadResult.Success).forecasts.single()
        assertEquals(now-2*hour, saved.fetchedAt)
        assertEquals(now-hour, saved.validUntil)
        assertEquals(WeatherDataStatus.STALE, saved.status(now))
        assertNull(saved.nearbySample(now))
        val reopened = SharedPreferencesWeatherStorage(ApplicationProvider.getApplicationContext<Context>())
        assertEquals(saved,(reopened.load() as WeatherLoadResult.Success).forecasts.single())
    }

    @Test fun inconsistentFreshnessForeignLocationAndOldReceiptRejected() {
        val invalid = listOf(
            body(expires=now+hour, status="STALE"),
            body(status="CURRENT"),
            body(received=now-25*hour,expires=now-24*hour),
            body(received=now-hour,expires=now-hour),
            body(region="RU-TA"),
            body(lon="10.0000"),
        )
        invalid.forEach { assertTrue(runCatching { WeatherGatewayDecoder.decode("RU-MOW",it,now) }.isFailure) }
    }

    @Test fun revokedHistoricalResponseCannotPersist() {
        val storage = emptyStorage()
        val consent = AtomicBoolean(true)
        val bridge = WeatherGatewayRepositoryBridge(storage, { _, _ -> consent.set(false); WeatherGatewayHttpResult.Ok(body()) }, { now })
        assertTrue(bridge.refreshRegion("RU-MOW",consent::get,{true}) is WeatherUiState.NoConsent)
        assertTrue((storage.load() as WeatherLoadResult.Success).forecasts.isEmpty())
    }

    @Test fun usableCurrentCacheNeverFetchesHistoricalResponse() {
        val storage=emptyStorage()
        val current=body(received=now-60_000,expires=now+hour,status="CURRENT")
        val first=WeatherGatewayRepositoryBridge(storage,{_,_->WeatherGatewayHttpResult.Ok(current)},{now})
        assertTrue(first.refreshRegion("RU-MOW",{true},{true}) is WeatherUiState.FreshOnline)
        val old=(storage.load() as WeatherLoadResult.Success).forecasts.single()
        var calls=0
        val second=WeatherGatewayRepositoryBridge(storage,{_,_->calls++;WeatherGatewayHttpResult.Ok(body())},{now})
        assertTrue(second.refreshRegion("RU-MOW",{true},{true}) is WeatherUiState.ValidCache)
        assertEquals(0,calls)
        assertEquals(old,(storage.load() as WeatherLoadResult.Success).forecasts.single())
    }
}
