package ru.dikora.app.data.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Exact commit-boundary revocation, actual local storage, fake provider and connectivity. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherConsentCommitBoundaryTest {
    private val now = 2500L

    @Test fun revocationInsideStorageTransactionCannotPersistNewForecast() = runBlocking {
        exercise(revoke = true)
    }

    @Test fun unchangedConsentAllowsOtherwiseIdenticalNewForecast() = runBlocking {
        exercise(revoke = false)
    }

    private suspend fun exercise(revoke: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val backing = SharedPreferencesWeatherStorage(context)
        val photos = WeatherPhotoStore(context)
        val setup = WeatherRepository(backing, photos, NotConfiguredWeatherProvider()) { now }
        assertTrue(setup.saveNamedPlace("Синтетическое место") is WeatherWriteResult.Updated)
        val initial = setup.load() as WeatherLoadResult.Success
        val place = initial.locations.single()
        val previous = WeatherForecast(
            locationId = place.id, fetchedAt = 1000L, validUntil = 2000L,
            sourceName = "fixture", attribution = "synthetic",
            current = WeatherForecastPoint(1100L, temperatureC = 3.0),
        )
        val incoming = previous.copy(
            fetchedAt = 2200L, validUntil = 4000L,
            current = WeatherForecastPoint(2300L, temperatureC = 8.0),
        )
        assertEquals(WeatherDataStatus.STALE, previous.status(now))
        assertEquals(WeatherDataStatus.CURRENT, incoming.status(now))
        assertNull(forecastReplacementProblem(previous, incoming, now))
        assertTrue(setup.saveForecast(previous) is WeatherWriteResult.Updated)
        val before = backing.load() as WeatherLoadResult.Success
        assertEquals(listOf(previous), before.forecasts)
        assertEquals(previous, setup.cachedForecast(place.id))
        val beforeBytes = requireNotNull(prefs.getString("weather_v1", null))

        val authorized = AtomicBoolean(true)
        val armed = AtomicBoolean(false)
        val providerCalls = AtomicInteger()
        val transactionEntries = AtomicInteger()
        val wrapper = object : WeatherStorage {
            override fun load() = backing.load()

            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                backing.update { snapshot ->
                    // This callback runs inside the real SharedPreferences storage transaction.
                    // It is armed by the completed fake provider, not an earlier setup change.
                    check(armed.compareAndSet(true, false))
                    transactionEntries.incrementAndGet()
                    check(snapshot.forecasts == listOf(previous))
                    check(authorized.get())
                    if (revoke) authorized.set(false)
                    transform(snapshot)
                }
        }
        val provider = object : WeatherForecastProvider {
            override suspend fun fetch(location: WeatherLocation): WeatherForecastResult {
                check(location == place)
                check(authorized.get())
                check(providerCalls.incrementAndGet() == 1)
                check(armed.compareAndSet(false, true))
                return WeatherForecastResult.Available(incoming)
            }
        }
        val subject = WeatherRepository(wrapper, photos, provider) { now }
        val result = subject.refreshWhenOnline(place, flowOf(false, true, true)) { authorized.get() }
        assertEquals(1, providerCalls.get())
        assertEquals(1, transactionEntries.get())
        assertFalse(armed.get())
        assertEquals(!revoke, authorized.get())
        val after = backing.load() as WeatherLoadResult.Success
        val reopened = WeatherRepository(SharedPreferencesWeatherStorage(context), photos, NotConfiguredWeatherProvider()) { now }
        val afterBytes = requireNotNull(prefs.getString("weather_v1", null))
        assertEquals(before.locations, after.locations)
        assertEquals(before.observations, after.observations)
        if (!revoke) {
            assertTrue(result is WeatherForecastResult.Available)
            result as WeatherForecastResult.Available
            assertFalse(result.fromCache)
            assertEquals(incoming, result.forecast)
            assertEquals(listOf(incoming), after.forecasts)
            assertEquals(incoming, reopened.cachedForecast(place.id))
            assertTrue(beforeBytes != afterBytes)
            println("WEATHER_CONSENT_BOUNDARY_CONTROL_OK provider=1 transaction=1 authorized=true persistedNew=true")
        } else {
            assertTrue(result is WeatherForecastResult.Unavailable)
            val snapshotUnchanged = before == after
            val bytesUnchanged = beforeBytes == afterBytes
            val reopenedOld = reopened.cachedForecast(place.id) == previous
            println("WEATHER_CONSENT_BOUNDARY_REVOKED provider=1 transaction=1 denied=true snapshotUnchanged=$snapshotUnchanged bytesUnchanged=$bytesUnchanged reopenedOld=$reopenedOld")
            assertTrue("WEATHER_CONSENT_COMMIT_BOUNDARY_DENIED_BUT_PERSISTED", snapshotUnchanged && bytesUnchanged && reopenedOld)
        }
    }
}
