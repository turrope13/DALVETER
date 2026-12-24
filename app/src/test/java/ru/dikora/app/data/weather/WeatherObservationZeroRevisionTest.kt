package ru.dikora.app.data.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherObservationZeroRevisionTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private fun repository() = WeatherRepository(
        SharedPreferencesWeatherStorage(context), WeatherPhotoStore(context), forecastClock = { 10_000L }
    )

    @Before fun clearSyntheticFixture() {
        assertTrue(context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,
            Context.MODE_PRIVATE).edit().clear().commit())
    }

    @Test fun changingOnlyZeroNotationKeepsRevisionAndOtherEditorsValid() {
        WeatherObservationZeroRevisionCases.checkNoOp(::repository)
    }

    @Test fun newNegativeZeroObservationIsCanonicalWithoutChangingStoredForecast() {
        WeatherObservationZeroRevisionCases.checkSeparateForecast(::repository)
    }

    @Test fun missingMeasurementAndNonzeroChangesStillAdvanceRevision() {
        WeatherObservationZeroRevisionCases.checkMeaningfulChanges(::repository)
    }
}

/** Shared assertions; the Android test uses the real local store and a fresh repository on each read. */
internal object WeatherObservationZeroRevisionCases {
    private fun save(repo: WeatherRepository, row: WeatherObservation, revision: Long? = null): WeatherObservation =
        (repo.saveObservation(row, revision) as WeatherWriteResult.Updated).snapshot.observations.single()

    private fun read(repo: WeatherRepository): WeatherObservation =
        (repo.load() as WeatherLoadResult.Success).observations.single()

    fun checkNoOp(open: () -> WeatherRepository) {
        val repo = open()
        val initial = save(repo, WeatherObservation(id = "zero-revision", observedAt = 1_000L,
            temperatureC = 0.0, feelsLikeC = 0.0, windSpeedMps = 0.0,
            precipitationMm = 0.0, visibilityKm = 0.0, pressureHpa = 1013.0,
            comment = "Синтетическое наблюдение", isFavorite = true))
        val unchanged = save(repo, initial.copy(temperatureC = -0.0, feelsLikeC = -0.0,
            windSpeedMps = -0.0, precipitationMm = -0.0, visibilityKm = -0.0), initial.updatedAt)

        assertEquals("Only zero notation changed; canonical persisted row and revision must stay equal",
            initial, unchanged)
        assertEquals(initial, read(open()))

        // An already open editor with the previous revision is still valid after a semantic no-op.
        val changed = save(open(), initial.copy(comment = "Изменённая заметка"), initial.updatedAt)
        assertTrue(changed.updatedAt > initial.updatedAt)
        assertEquals(changed, read(repo))
        assertTrue(repo.saveObservation(initial, initial.updatedAt) is WeatherWriteResult.Failure)
        assertEquals(changed, read(open()))
    }

    fun checkSeparateForecast(open: () -> WeatherRepository) {
        val repo = open()
        assertTrue(repo.saveNamedPlace("Синтетическое место") is WeatherWriteResult.Updated)
        val place = (repo.load() as WeatherLoadResult.Success).locations.single()
        val forecast = WeatherForecast(place.id, 9_000L, 20_000L, "synthetic fixture", "fixture only",
            current = WeatherForecastPoint(9_000L, temperatureC = 2.5))
        assertTrue(repo.saveForecast(forecast) is WeatherWriteResult.Updated)
        val created = save(repo, WeatherObservation(id = "separate-observation", observedAt = 1_000L,
            temperatureC = -0.0, feelsLikeC = -0.5))
        assertEquals(0.0, created.temperatureC)
        assertEquals(-0.5, created.feelsLikeC)
        val reopened = open()
        assertEquals(created, read(reopened))
        assertEquals(forecast, reopened.cachedForecast(place.id))
        val cached = reopened.readStoredForecast(place) as WeatherForecastResult.Available
        assertTrue(cached.fromCache)
        assertNull(cached.fallback)
        assertEquals(forecast, cached.forecast)
        assertEquals(WeatherDataStatus.CURRENT, cached.forecast.status(10_000L))
        assertEquals(WeatherDataStatus.STALE, cached.forecast.status(20_000L))
        assertEquals(1_000L, created.observedAt)
    }

    fun checkMeaningfulChanges(open: () -> WeatherRepository) {
        val repo = open()
        val initial = save(repo, WeatherObservation(id = "meaningful-zero", observedAt = 1_000L,
            temperatureC = null, feelsLikeC = -0.5))
        val measured = save(repo, initial.copy(temperatureC = -0.0), initial.updatedAt)
        assertTrue("Missing temperature is not measured zero", measured.updatedAt > initial.updatedAt)
        assertEquals(0.0, measured.temperatureC)
        val colder = save(open(), measured.copy(feelsLikeC = -1.0), measured.updatedAt)
        assertTrue(colder.updatedAt > measured.updatedAt)
        assertEquals(-1.0, colder.feelsLikeC)
        assertEquals(colder, read(repo))
    }
}
