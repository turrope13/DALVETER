package ru.dikora.app.data.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** In-memory store with the same transform-then-permit order as the durable weather store. */
private class HostWeatherStorage : WeatherStorage {
    var snapshot = WeatherSnapshot()
    override fun load(): WeatherLoadResult =
        WeatherLoadResult.Success(snapshot.locations, snapshot.observations, snapshot.forecasts)

    override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
        updateGuarded({ true }, transform)

    override fun updateGuarded(
        beforeCommit: () -> Boolean,
        transform: (WeatherSnapshot) -> WeatherSnapshot,
    ): WeatherWriteResult {
        val updated = try {
            transform(snapshot)
        } catch (error: Exception) {
            return WeatherWriteResult.Failure(error.message ?: "rejected")
        }
        if (!beforeCommit()) return WeatherWriteResult.Failure("Нет разрешения на обновление MET")
        snapshot = updated
        return WeatherWriteResult.Updated(snapshot)
    }
}

class WeatherGatewayHostContractTest {
    private val now = compactInstant("2026-12-29T10:00:00Z")
    private val body = """
    {"schemaVersion":2,"regionId":"RU-MOW","locationId":"met_region_RU-MOW","locationLabel":"Москва",
     "timezone":"Europe/Moscow","sourceName":"MET Norway Locationforecast 2.0",
     "attribution":"MET Norway / CC BY 4.0 · https://api.met.no/ · https://creativecommons.org/licenses/by/4.0/ · преобразованные данные прогноза",
     "sourceTime":${now - 300_000},"receivedAt":${now - 10_000},"expiresAt":${now + 3_600_000},
     "fetchedAt":${now - 10_000},"validUntil":${now + 3_600_000},"freshness":"CURRENT",
     "forecast":{"type":"Feature","geometry":{"type":"Point","coordinates":[37.6135,55.7541]},
     "properties":{"meta":{"units":{"air_temperature":"celsius","wind_speed":"m/s"}},
     "timeseries":[{"time":"2026-12-29T11:00:00Z","data":{"instant":{"details":{"air_temperature":-3.0,"wind_speed":2.5}}}}]}}}
    """.trimIndent()

    @Test fun revokedConsentRegionSwitchAndCancelDoNotPersistOrMixPlaces() {
        val storage = HostWeatherStorage()
        val calls = AtomicInteger()
        val consent = AtomicBoolean(false)
        val bridge = WeatherGatewayRepositoryBridge(storage, { _, _ ->
            calls.incrementAndGet()
            WeatherGatewayHttpResult.Ok(body)
        }, { now })
        assertTrue(bridge.refreshRegion("RU-MOW", consent::get, { true }) is WeatherUiState.NoConsent)
        assertEquals(0, calls.get())
        assertTrue(storage.snapshot.forecasts.isEmpty())

        consent.set(true)
        val selected = AtomicBoolean(true)
        val switched = WeatherGatewayRepositoryBridge(storage, { _, _ ->
            calls.incrementAndGet()
            selected.set(false)
            WeatherGatewayHttpResult.Ok(body)
        }, { now })
        assertTrue(switched.refreshRegion("RU-MOW", consent::get, selected::get) is WeatherUiState.ChangedLocationPending)
        assertTrue(storage.snapshot.forecasts.isEmpty())

        val cancelled = WeatherGatewayRepositoryBridge(storage, { _, check ->
            calls.incrementAndGet()
            check()
            throw CancellationException("отмена")
        }, { now })
        val thrown = runCatching { cancelled.refreshRegion("RU-MOW", { true }, { true }) }
        assertTrue(thrown.exceptionOrNull() is CancellationException)
        assertTrue(storage.snapshot.forecasts.isEmpty())

        val mismatched = body.replace("37.6135", "30.3140")
        val foreign = WeatherGatewayRepositoryBridge(storage, { _, _ -> WeatherGatewayHttpResult.Ok(mismatched) }, { now })
        assertTrue(foreign.refreshRegion("RU-MOW", { true }, { true }) is WeatherUiState.InvalidSchema)
        assertTrue(storage.snapshot.forecasts.isEmpty())
    }

    @Test fun offlineTimeoutAndFreshCacheDoNotInventOrRefetch() {
        val storage = HostWeatherStorage()
        val calls = AtomicInteger()
        val offline = WeatherGatewayRepositoryBridge(storage, { _, _ ->
            calls.incrementAndGet()
            throw IOException("network down")
        }, { now })
        assertTrue(offline.refreshRegion("RU-MOW", { true }, { true }, networkAvailable = { false }) is WeatherUiState.OfflineWithoutData)
        assertEquals(0, calls.get())

        val timedOut = WeatherGatewayRepositoryBridge(storage, { _, _ ->
            calls.incrementAndGet()
            throw IOException("Превышено время ожидания ответа")
        }, { now }).refreshRegion("RU-MOW", { true }, { true })
        assertEquals("Превышено время ожидания ответа.", (timedOut as WeatherUiState.ProviderUnavailable).detail)
        assertEquals(1, calls.get())
        assertTrue(storage.snapshot.forecasts.isEmpty())

        val seeded = WeatherGatewayRepositoryBridge(storage, { _, _ -> WeatherGatewayHttpResult.Ok(body) }, { now })
        assertTrue(seeded.refreshRegion("RU-MOW", { true }, { true }) is WeatherUiState.FreshOnline)
        val saved = storage.snapshot.forecasts.single()
        assertEquals("met_region_RU-MOW", saved.locationId)
        assertEquals(-3.0, saved.hourly.single().temperatureC!!, 0.0001)
        assertNullPressureAndHumidity(saved)
        calls.set(0)
        val reused = WeatherGatewayRepositoryBridge(storage, { _, _ ->
            calls.incrementAndGet()
            error("кэш ещё свежий")
        }, { now }).refreshRegion("RU-MOW", { true }, { true }, networkAvailable = { false })
        assertTrue(reused is WeatherUiState.ValidCache)
        assertEquals(0, calls.get())
        assertEquals(1, storage.snapshot.forecasts.size)
    }

    private fun assertNullPressureAndHumidity(saved: WeatherForecast) {
        assertTrue(saved.hourly.single().pressureHpa == null)
        assertTrue(saved.hourly.single().humidityPercent == null)
        assertTrue(saved.hourly.single().precipitationMm == null)
        assertTrue(saved.daily.isEmpty())
        assertTrue(saved.current == null)
    }
}
