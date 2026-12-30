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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherGatewayCommitBoundaryTest {
    private val now = Instant.parse("2026-12-29T10:00:00Z").toEpochMilli()

    private val validMow = """
    {"schemaVersion":2,"regionId":"RU-MOW","locationId":"met_region_RU-MOW","locationLabel":"Москва",
     "timezone":"Europe/Moscow","sourceName":"MET Norway Locationforecast 2.0","attribution":"MET Norway / CC BY 4.0 · https://api.met.no/ · https://creativecommons.org/licenses/by/4.0/ · преобразованные данные прогноза",
     "sourceTime":${now - 300_000},"receivedAt":${now - 10_000},"expiresAt":${now + 3_600_000},
     "fetchedAt":${now - 10_000},"validUntil":${now + 3_600_000},"freshness":"CURRENT",
     "forecast":{"type":"Feature","geometry":{"type":"Point","coordinates":[37.6135,55.7541]},
     "properties":{"meta":{"units":{"air_temperature":"celsius","wind_speed":"m/s"}},
     "timeseries":[{"time":"2026-12-29T11:00:00Z","data":{"instant":{"details":{"air_temperature":-3.0,"wind_speed":2.5}}}},{"time":"2026-12-29T12:00:00Z","data":{"instant":{"details":{"air_temperature":-2.0,"wind_speed":2.0}}}}]}}}
    """.trimIndent()

    @Test fun consentRevocationMidFlightPreventsDurableCommit() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val storage = SharedPreferencesWeatherStorage(ctx)
        val consent = AtomicBoolean(true)
        val bridge = WeatherGatewayRepositoryBridge(
            storage = storage,
            fetch = { _, _ ->
                consent.set(false)
                WeatherGatewayHttpResult.Ok(validMow)
            },
            clock = { now },
        )
        val result = bridge.refreshRegion("RU-MOW", consent::get, { true })
        assertTrue(result is WeatherUiState.NoConsent)
        val after = storage.load() as WeatherLoadResult.Success
        assertTrue("Revoked response must never persist", after.forecasts.isEmpty())
    }

    @Test fun regionSwitchABAPreventsStaleCommitAndPreservesFavorites() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val storage = SharedPreferencesWeatherStorage(ctx)
        val repo = WeatherRepository(storage, WeatherPhotoStore(ctx))
        assertTrue(repo.saveNamedPlace("Избранная точка") is WeatherWriteResult.Updated)
        val favId = (storage.load() as WeatherLoadResult.Success).locations.single().id
        assertTrue(repo.setLocationFavorite(favId, true) is WeatherWriteResult.Updated)

        val stillCurrent = AtomicBoolean(true)
        val bridge = WeatherGatewayRepositoryBridge(
            storage = storage,
            fetch = { _, _ ->
                stillCurrent.set(false) // Simulates A -> B -> A superseding token
                WeatherGatewayHttpResult.Ok(validMow)
            },
            clock = { now },
        )
        val result = bridge.refreshRegion("RU-MOW", { true }, stillCurrent::get)
        assertTrue(result is WeatherUiState.ChangedLocationPending)
        val after = storage.load() as WeatherLoadResult.Success
        assertTrue(after.forecasts.isEmpty())
        assertTrue(after.locations.single { it.id == favId }.isFavorite)
    }

    @Test fun rateLimitedFallsBackToStaleCacheWithoutOverwriting() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val storage = SharedPreferencesWeatherStorage(ctx)
        val bridgeOk = WeatherGatewayRepositoryBridge(storage, { _, _ -> WeatherGatewayHttpResult.Ok(validMow) }, { now })
        assertTrue(bridgeOk.refreshRegion("RU-MOW", { true }, { true }) is WeatherUiState.FreshOnline)

        val afterExpiry = now + 4_000_000L
        val bridge429 = WeatherGatewayRepositoryBridge(
            storage,
            { _, _ -> WeatherGatewayHttpResult.RateLimited("3600") },
            { afterExpiry },
        )
        val stale = bridge429.refreshRegion("RU-MOW", { true }, { true })
        assertTrue(stale is WeatherUiState.StaleOffline)
    }

    @Test fun revalidationExtendsOnlyExpiryWithoutReplacingReceiptOrData() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val storage = SharedPreferencesWeatherStorage(ctx)
        val original = WeatherGatewayRepositoryBridge(storage, { _, _ -> WeatherGatewayHttpResult.Ok(validMow) }, { now })
        assertTrue(original.refreshRegion("RU-MOW", { true }, { true }) is WeatherUiState.FreshOnline)
        val before = (storage.load() as WeatherLoadResult.Success).forecasts.single()
        val later = now + 4_000_000L
        val extendedExpiry = now + 8_000_000L
        val extendedBody = validMow.replace((now + 3_600_000L).toString(), extendedExpiry.toString())
        val bridge = WeatherGatewayRepositoryBridge(storage, { _, _ -> WeatherGatewayHttpResult.Ok(extendedBody) }, { later })
        assertTrue(bridge.refreshRegion("RU-MOW", { true }, { true }) is WeatherUiState.FreshOnline)
        val after = (storage.load() as WeatherLoadResult.Success).forecasts.single()
        assertEquals(before.copy(validUntil = extendedExpiry), after)
    }

    @Test fun revoked429ResponseDoesNotReturnOldSelection() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val storage = SharedPreferencesWeatherStorage(ctx)
        val current = AtomicBoolean(true)
        val bridge = WeatherGatewayRepositoryBridge(storage, { _, _ ->
            current.set(false)
            WeatherGatewayHttpResult.RateLimited("3600")
        }, { now })
        assertTrue(bridge.refreshRegion("RU-MOW", { true }, current::get) is WeatherUiState.ChangedLocationPending)
        assertTrue((storage.load() as WeatherLoadResult.Success).forecasts.isEmpty())
    }

    @Test fun timeoutErrorOfflineAndEmptyCacheDoNotInventForecast() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val storage = SharedPreferencesWeatherStorage(ctx)
        val calls = AtomicInteger()
        val timeout = WeatherGatewayRepositoryBridge(storage, { _, _ ->
            calls.incrementAndGet()
            throw IOException("Превышено время ожидания ответа")
        }, { now })
        val timedOut = timeout.refreshRegion("RU-MOW", { true }, { true })
        assertTrue(timedOut is WeatherUiState.ProviderUnavailable)
        assertEquals("Превышено время ожидания ответа.", (timedOut as WeatherUiState.ProviderUnavailable).detail)
        assertEquals(1, calls.get())
        assertTrue((storage.load() as WeatherLoadResult.Success).forecasts.isEmpty())

        val failed = WeatherGatewayRepositoryBridge(storage, { _, _ ->
            throw IOException("connection reset")
        }, { now }).refreshRegion("RU-MOW", { true }, { true })
        assertEquals(
            "Не удалось подключиться к погодному сервису.",
            (failed as WeatherUiState.ProviderUnavailable).detail,
        )

        calls.set(0)
        val offline = timeout.refreshRegion("RU-MOW", { true }, { true }, networkAvailable = { false })
        assertTrue(offline is WeatherUiState.OfflineWithoutData)
        assertEquals(0, calls.get())

        val seeded = WeatherGatewayRepositoryBridge(storage, { _, _ -> WeatherGatewayHttpResult.Ok(validMow) }, { now })
        assertTrue(seeded.refreshRegion("RU-MOW", { true }, { true }) is WeatherUiState.FreshOnline)
        val expired = now + 4_000_000L
        calls.set(0)
        val staleOffline = WeatherGatewayRepositoryBridge(storage, { _, _ ->
            calls.incrementAndGet()
            throw IOException("Превышено время ожидания ответа")
        }, { expired }).refreshRegion("RU-MOW", { true }, { true }, networkAvailable = { false })
        assertTrue(staleOffline is WeatherUiState.StaleOffline)
        assertEquals(0, calls.get())
        assertEquals(1, (storage.load() as WeatherLoadResult.Success).forecasts.size)
    }
}
