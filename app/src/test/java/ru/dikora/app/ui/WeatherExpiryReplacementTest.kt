package ru.dikora.app.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.weather.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherExpiryReplacementTest {
    private val now = 5_000L
    private val place = WeatherLocation(id = "synthetic-place", name = "Тестовое место", lastUsedAt = 1L)

    private fun forecast(received: Long, expires: Long?, temp: Double) = WeatherForecast(
        place.id, received, expires, "Синтетический источник", "Тест",
        current = WeatherForecastPoint(received, temperatureC = temp)
    )

    @Test fun impossibleNewExpiryDoesNotOverwriteReadableExpiredCache() = runBlocking {
        val prior = forecast(1_000L, 2_000L, 7.0)
        for (expiry in listOf(2_999L, 3_000L)) {
            val refreshed = forecast(3_000L, expiry, 12.0)
            val storage = FixtureStorage(prior)
            val repository = repository(storage, refreshed)
            val result = repository.fetchForecast(place, explicitRecheck = true) as WeatherForecastResult.Available
            assertEquals(prior, result.forecast)
            assertTrue(result.fromCache)
            assertEquals(WeatherForecastFallback.ERROR, result.fallback)
            assertEquals(WeatherDataStatus.STALE, result.forecast.status(now))
            assertEquals(listOf(prior), storage.snapshot.forecasts)
        }
    }

    @Test fun legacyAndFirstMalformedPayloadStayReadableOnlyAsStale() = runBlocking {
        val incoming = forecast(3_000L, 2_999L, 12.0)
        val storage = FixtureStorage(null)
        val repository = repository(storage, incoming)
        val result = repository.fetchForecast(place, explicitRecheck = true) as WeatherForecastResult.Available
        assertEquals(incoming, result.forecast)
        assertFalse(result.fromCache)
        assertEquals(WeatherDataStatus.STALE, result.forecast.status(now))
        assertEquals(incoming, repository.cachedForecast(place.id))
        assertTrue(repository.saveForecast(incoming) is WeatherWriteResult.Updated)
        assertEquals(incoming, repository.cachedForecast(place.id))
    }

    @Test fun knownGoodOrUnspecifiedExpiryCanReplaceAnOlderExpiredPayload() = runBlocking {
        val prior = forecast(1_000L, 2_000L, 7.0)
        for (expiry in listOf(6_000L, null)) {
            val incoming = forecast(3_000L, expiry, 12.0)
            val storage = FixtureStorage(prior)
            val repository = repository(storage, incoming)
            val result = repository.fetchForecast(place, explicitRecheck = true) as WeatherForecastResult.Available
            assertEquals(incoming, result.forecast)
            assertFalse(result.fromCache)
            assertEquals(if (expiry == null) WeatherDataStatus.STALE else WeatherDataStatus.CURRENT, result.forecast.status(now))
            assertEquals(listOf(incoming), storage.snapshot.forecasts)
        }
    }

    private fun repository(storage: FixtureStorage, incoming: WeatherForecast): WeatherRepository {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return WeatherRepository(storage, WeatherPhotoStore(context), object : WeatherForecastProvider {
            override suspend fun fetch(location: WeatherLocation): WeatherForecastResult {
                assertEquals(place.id, location.id)
                return WeatherForecastResult.Available(incoming, fromCache = false)
            }
        }) { now }
    }

    private inner class FixtureStorage(previous: WeatherForecast?) : WeatherStorage {
        var snapshot = WeatherSnapshot(locations = listOf(place), forecasts = listOfNotNull(previous))
        override fun load(): WeatherLoadResult = WeatherLoadResult.Success(snapshot.locations, snapshot.observations, snapshot.forecasts)
        override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult = try {
            snapshot = transform(snapshot)
            WeatherWriteResult.Updated(snapshot)
        } catch (error: IllegalStateException) {
            WeatherWriteResult.Failure(error.message ?: "fixture write rejected")
        }
    }
}
