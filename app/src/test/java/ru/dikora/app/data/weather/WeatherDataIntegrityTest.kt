package ru.dikora.app.data.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeatherDataIntegrityTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private lateinit var storage: SharedPreferencesWeatherStorage
    private lateinit var photos: WeatherPhotoStore
    private lateinit var repository: WeatherRepository

    @Before fun setup() {
        context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        storage = SharedPreferencesWeatherStorage(context)
        photos = WeatherPhotoStore(context)
        repository = WeatherRepository(storage, photos)
    }

    private fun photo(name: String) = photos.file(name).apply {
        parentFile?.mkdirs()
        writeText("fixture")
    }

    @Test fun malformedForecastArrayAndSchemaArePreserved() {
        repository.saveNamedPlace("Место")
        val prefs = context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val valid = requireNotNull(prefs.getString("weather_v1", null))
        for (raw in listOf(
            org.json.JSONObject(valid).put("forecasts", "broken").toString(),
            org.json.JSONObject(valid).put("schemaVersion", "1").toString(),
            org.json.JSONObject(valid).put("schemaVersion", 1.5).toString()
        )) {
            prefs.edit().putString("weather_v1", raw).commit()
            assertTrue(storage.load() is WeatherLoadResult.Failure)
            assertTrue(repository.saveNamedPlace("Новое") is WeatherWriteResult.Failure)
            assertEquals(raw, prefs.getString("weather_v1", null))
        }
    }

    @Test fun lateGpsCanBeSavedWithoutPromotingItAcrossReload() {
        val a = WeatherLocation(id = "a", name = "Место А", lastUsedAt = 1L)
        val b = WeatherLocation(id = "b", name = "Место Б", isFavorite = true, lastUsedAt = 1L)
        assertTrue(storage.update { it.copy(locations = listOf(a, b)) } is WeatherWriteResult.Updated)
        val selected = (repository.selectSavedLocation(b) as WeatherWriteResult.Updated).snapshot.locations.first()
        assertTrue(selected.id == b.id && selected.lastUsedAt > a.lastUsedAt)

        // Simulate the outstanding request seeing a newer durable selection and a clock rollback.
        val stale = repository.saveGpsPlace(15.23456, 20.34567, Long.MAX_VALUE, canSave = { true }) { head ->
            head?.let { it.id == a.id && it.lastUsedAt == a.lastUsedAt } == true
        }
        assertNull(stale.promotedLocationId)
        val late = (stale.result as WeatherWriteResult.Updated).snapshot
        val point = late.locations.single { it.latitude == 15.2346 && it.longitude == 20.3457 }
        assertEquals(listOf(selected, a, point), late.locations)
        assertTrue(point.lastUsedAt < selected.lastUsedAt)
        val reopened = SharedPreferencesWeatherStorage(context).load() as WeatherLoadResult.Success
        assertEquals(selected.id, ru.dikora.app.data.map.weatherStartId(reopened.locations, null, null, null))
        val repeated = repository.saveGpsPlace(15.23456, 20.34567, Long.MAX_VALUE, canSave = { true }) { false }
        assertNull(repeated.promotedLocationId)
        assertEquals(late.locations, (repeated.result as WeatherWriteResult.Updated).snapshot.locations)

        val normal = (repository.saveGpsPlace(15.23456, 20.34567) as WeatherWriteResult.Updated).snapshot
        assertEquals(point.id, normal.locations.first().id)
        assertTrue(normal.locations.first().lastUsedAt > selected.lastUsedAt)
    }

    @Test fun gpsAdmissionAndPromotionAreIndependentAtStorageCommit() {
        var promotionChecked = false
        val rejected = repository.saveGpsPlace(15.0, 20.0, 1L, canSave = { false }) {
            promotionChecked = true
            true
        }
        assertTrue(rejected.result is WeatherWriteResult.Failure)
        assertNull(rejected.promotedLocationId)
        assertFalse(promotionChecked)
        assertTrue((storage.load() as WeatherLoadResult.Success).locations.isEmpty())

        val storedOnly = repository.saveGpsPlace(15.0, 20.0, 1L, canSave = { true }) { false }
        assertTrue(storedOnly.result is WeatherWriteResult.Updated)
        assertNull(storedOnly.promotedLocationId) // The first row alone is not proof of promotion.
        val selected = repository.saveGpsPlace(15.0, 20.0, 1L, canSave = { true }) { true }
        val latest = (selected.result as WeatherWriteResult.Updated).snapshot.locations.single()
        assertEquals(latest.id, selected.promotedLocationId)
        assertEquals((storedOnly.result as WeatherWriteResult.Updated).snapshot.locations.single().id, latest.id)
    }

    @Test fun ambiguousMapLocationsCannotBeSaved() {
        val first = WeatherLocation(id = "a", name = "A", mapPlaceId = "map")
        val second = first.copy(id = "b")
        assertTrue(storage.update { it.copy(locations = listOf(first, second)) } is WeatherWriteResult.Failure)
        assertTrue((storage.load() as WeatherLoadResult.Success).locations.isEmpty())
    }

    @Test fun exhaustedWeatherVersionsNeverWrapOrDecrease() {
        val location = WeatherLocation(id = "loc", name = "Место", mapPlaceId = "map", lastUsedAt = Long.MAX_VALUE)
        val observation = WeatherObservation(id = "obs", updatedAt = Long.MAX_VALUE)
        assertTrue(storage.update { it.copy(locations = listOf(location), observations = listOf(observation)) } is WeatherWriteResult.Updated)
        assertTrue(repository.saveMapPlace("Место", "map", null, null) is WeatherWriteResult.Failure)
        assertTrue(repository.setObservationFavorite("obs", true) is WeatherWriteResult.Failure)
        assertEquals(listOf(observation), (storage.load() as WeatherLoadResult.Success).observations)
        assertEquals(listOf(location), (storage.load() as WeatherLoadResult.Success).locations)
    }

    @Test fun weatherPhotoDeletionRejectsDirectoriesAndInvalidNames() {
        val directory = photos.file("directory.jpg")
        directory.parentFile?.mkdirs()
        assertTrue(directory.mkdirs())
        assertFalse(photos.delete(directory.name))
        assertTrue(directory.isDirectory)
        assertFalse(photos.delete("bad\u0000.jpg"))
    }

    @Test fun sharedPhotoSurvivesReplacementAndLastReferenceControlsDeletion() {
        val old = photo("shared.jpg")
        val replacement = photo("replacement.jpg")
        val first = WeatherObservation(id = "first", photoFileName = old.name)
        val second = WeatherObservation(id = "second", photoFileName = old.name)
        assertTrue(repository.saveObservation(first) is WeatherWriteResult.Updated)
        assertTrue(repository.saveObservation(second) is WeatherWriteResult.Updated)
        assertTrue(repository.saveObservation(first.copy(photoFileName = replacement.name)) is WeatherWriteResult.Updated)
        assertTrue(old.exists())
        assertFalse(repository.discardPhoto(old.name))
        assertTrue(repository.deleteObservation(second.id) is WeatherWriteResult.Updated)
        assertFalse(old.exists())
        assertTrue(replacement.exists())
        assertTrue(repository.deleteObservation(first.id) is WeatherWriteResult.Updated)
        assertFalse(replacement.exists())
    }

    @Test fun corruptedMetadataNeverAuthorizesPhotoDeletion() {
        val file = photo("retained.jpg")
        val prefs = context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.edit().putString("weather_v1", "{broken").commit())
        assertFalse(repository.discardPhoto(file.name))
        assertTrue(repository.deleteObservation("missing") is WeatherWriteResult.Failure)
        assertTrue(file.exists())
        assertEquals("{broken", prefs.getString("weather_v1", null))
    }

    @Test fun forecastForAnotherLocationIsRejectedAndCacheIsIdentified() = runBlocking {
        repository.saveMapPlace("A", "a", 60.0, 30.0)
        repository.saveMapPlace("B", "b", 61.0, 31.0)
        val a = requireNotNull(repository.locationForMapPlace("a"))
        val b = requireNotNull(repository.locationForMapPlace("b"))
        val stored = WeatherForecast(a.id, 1000, 3000, "test", "test", current = WeatherForecastPoint(1000, temperatureC = 1.0))
        assertTrue(repository.saveForecast(stored) is WeatherWriteResult.Updated)
        val provider = object : WeatherForecastProvider {
            override suspend fun fetch(location: WeatherLocation) =
                WeatherForecastResult.Available(stored.copy(locationId = b.id))
        }
        val rejected = WeatherRepository(storage, photos, provider).fetchForecast(a)
        assertTrue("Invalid provider response must leave the last good forecast visible", rejected is WeatherForecastResult.Available)
        val rejectedFallback = rejected as WeatherForecastResult.Available
        assertEquals(stored, rejectedFallback.forecast)
        assertEquals(WeatherForecastFallback.ERROR, rejectedFallback.fallback)
        assertNull(repository.cachedForecast(b.id))
        val cached = repository.fetchForecast(a) as WeatherForecastResult.Available
        assertTrue(cached.fromCache)
        assertEquals(WeatherForecastFallback.NOT_CONFIGURED, cached.fallback)
        assertEquals(stored, cached.forecast)
        assertEquals(WeatherDataStatus.STALE, stored.status(999))
        assertEquals(WeatherDataStatus.STALE, stored.copy(validUntil = 900).status(1500))
        assertEquals(WeatherDataStatus.CURRENT, stored.status(1500))
    }


    private fun forecastFixture(
        now: () -> Long,
        request: suspend (WeatherLocation) -> WeatherForecastResult
    ): Pair<WeatherRepository, WeatherLocation> {
        val provider = object : WeatherForecastProvider {
            override suspend fun fetch(location: WeatherLocation): WeatherForecastResult = request(location)
        }
        val subject = WeatherRepository(storage, photos, provider, now)
        subject.saveMapPlace("Полевой лагерь", "field", 60.0, 30.0)
        return subject to requireNotNull(subject.locationForMapPlace("field"))
    }

    private fun storedWeather(location: WeatherLocation) =
        WeatherForecast(location.id, 1000L, 2000L, "fixture", "fixture",
            current = WeatherForecastPoint(1100L, temperatureC = 3.0))

    @Test fun freshCacheIsReusedUntilExactExpiryThenOfflineFallbackPreservesTimestamps() = runBlocking {
        var now = 1999L
        var calls = 0
        val (subject, location) = forecastFixture({ now }) {
            calls++
            WeatherForecastResult.Unavailable("offline fixture")
        }
        val stored = storedWeather(location)
        assertTrue(subject.saveForecast(stored) is WeatherWriteResult.Updated)

        val fresh = subject.fetchForecast(location) as WeatherForecastResult.Available
        assertTrue(fresh.fromCache)
        assertNull(fresh.fallback)
        assertEquals(0, calls)
        assertEquals(WeatherDataStatus.CURRENT, fresh.forecast.status(now))

        now = 2000L
        val fallback = subject.fetchForecast(location) as WeatherForecastResult.Available
        assertEquals(1, calls)
        assertTrue(fallback.fromCache)
        assertEquals(WeatherForecastFallback.UNAVAILABLE, fallback.fallback)
        assertEquals(stored, fallback.forecast)
        assertEquals(1000L, fallback.forecast.fetchedAt)
        assertEquals(1100L, fallback.forecast.current?.time)
        assertEquals(WeatherDataStatus.STALE, fallback.forecast.status(now))
        assertNull(fallback.forecast.nearbySample(now))
        assertEquals(stored, subject.cachedForecast(location.id))
    }

    @Test fun noCacheReturnsOriginalFailureAndDoesNotCreateForecast() = runBlocking {
        val failure = WeatherForecastResult.Failure("response fixture")
        val (subject, location) = forecastFixture({ 2000L }) { failure }
        assertEquals(failure, subject.fetchForecast(location))
        assertNull(subject.cachedForecast(location.id))
    }

    @Test fun rejectedSaveReturnsExplicitErrorWithUnchangedLastGoodForecast() = runBlocking {
        val (subject, location) = forecastFixture({ 2000L }) { loc ->
            WeatherForecastResult.Available(storedWeather(loc).copy(sourceName = "conflicting source"))
        }
        val stored = storedWeather(location)
        assertTrue(subject.saveForecast(stored) is WeatherWriteResult.Updated)
        val result = subject.fetchForecast(location) as WeatherForecastResult.Available
        assertEquals(WeatherForecastFallback.ERROR, result.fallback)
        assertEquals(stored, result.forecast)
        assertEquals(stored, subject.cachedForecast(location.id))
    }

    @Test fun cancellationDoesNotBecomeAnErrorFallbackOrSaveLateProviderData() = runBlocking {
        val (subject, location) = forecastFixture({ 2000L }) { loc ->
            currentCoroutineContext().cancel(CancellationException("cancel refresh fixture"))
            WeatherForecastResult.Available(storedWeather(loc).copy(fetchedAt = 1500L, validUntil = 2500L))
        }
        val stored = storedWeather(location)
        assertTrue(subject.saveForecast(stored) is WeatherWriteResult.Updated)
        val operation = async { subject.fetchForecast(location) }
        assertEquals("cancel refresh fixture", runCatching { operation.await() }.exceptionOrNull()?.message)
        assertEquals(stored, subject.cachedForecast(location.id))
    }

    @Test fun unchangedObservationKeepsRevisionAcrossRepositoryReopen() {
        val original = WeatherObservation(id = "obs", comment = "Наблюдение")
        val created = (repository.saveObservation(original) as WeatherWriteResult.Updated).snapshot.observations.single()
        assertTrue(repository.saveObservation(created.copy(comment = "  Наблюдение  "), created.updatedAt) is WeatherWriteResult.Updated)
        val reopened = WeatherRepository(SharedPreferencesWeatherStorage(context), WeatherPhotoStore(context))
        assertEquals(created, (reopened.load() as WeatherLoadResult.Success).observations.single())
        assertTrue(reopened.saveObservation(created.copy(comment = "Новая запись"), created.updatedAt) is WeatherWriteResult.Updated)
        assertTrue(repository.saveObservation(created, created.updatedAt) is WeatherWriteResult.Failure)
    }

    @Test fun staleObservationCannotOverwriteOrRecreateDeletedRecord() {
        val original = WeatherObservation(id = "obs", comment = "Первичная запись")
        val created = (repository.saveObservation(original) as WeatherWriteResult.Updated).snapshot.observations.single()
        val updated = (repository.saveObservation(created.copy(comment = "Новые данные"), created.updatedAt) as WeatherWriteResult.Updated).snapshot.observations.single()
        assertTrue(repository.saveObservation(created.copy(comment = "Старый черновик"), created.updatedAt) is WeatherWriteResult.Failure)
        assertEquals(updated, (repository.load() as WeatherLoadResult.Success).observations.single())
        repository.deleteObservation(updated.id)
        assertTrue(repository.saveObservation(created, created.updatedAt) is WeatherWriteResult.Failure)
        assertTrue((repository.load() as WeatherLoadResult.Success).observations.isEmpty())
    }

    @Test fun renamedMapPlaceWithoutCoordinatesInvalidatesOnlyItsOwnForecast() {
        repository.saveMapPlace("Старое название", "named", null, null)
        repository.saveMapPlace("Привязанное место", "coordinates", 60.0, 30.0)
        val named = requireNotNull(repository.locationForMapPlace("named"))
        val coordinates = requireNotNull(repository.locationForMapPlace("coordinates"))
        val forecast = WeatherForecast(named.id, 1000, 3000, "test", "test", current = WeatherForecastPoint(1000, temperatureC = 1.0))
        val unrelatedForecast = forecast.copy(locationId = coordinates.id)
        assertTrue(repository.saveForecast(forecast) is WeatherWriteResult.Updated)
        assertTrue(repository.saveForecast(unrelatedForecast) is WeatherWriteResult.Updated)

        assertTrue(repository.saveMapPlace("Новое название", "named", null, null) is WeatherWriteResult.Updated)
        assertEquals(named.id, repository.locationForMapPlace("named")?.id)
        assertNull(repository.cachedForecast(named.id))
        assertEquals(unrelatedForecast, repository.cachedForecast(coordinates.id))
    }

    @Test fun delayedForecastCannotOverwriteNewerCacheOrChangedLocation() = runBlocking {
        assertTrue(repository.saveMapPlace("Test", "place", 60.0, 30.0) is WeatherWriteResult.Updated)
        val location = requireNotNull(repository.locationForMapPlace("place"))
        val newer = WeatherForecast(location.id, 2000, 3000, "test", "test", current = WeatherForecastPoint(2000, temperatureC = 1.0))
        assertTrue(repository.saveForecast(newer) is WeatherWriteResult.Updated)
        assertTrue(repository.saveForecast(newer.copy(fetchedAt = 1000)) is WeatherWriteResult.Failure)
        assertEquals(newer, repository.cachedForecast(location.id))
        val provider = object : WeatherForecastProvider {
            override suspend fun fetch(location: WeatherLocation): WeatherForecastResult {
                repository.saveMapPlace("Test", "place", 61.0, 31.0)
                return WeatherForecastResult.Available(newer.copy(fetchedAt = 4000))
            }
        }
        val other = WeatherRepository(storage, photos, provider)
        assertTrue(other.fetchForecast(location) is WeatherForecastResult.Failure)
        assertNull(repository.cachedForecast(location.id))
    }

    @Test fun conflictingAndStaleForecastCannotReplaceCurrentCache() {
        assertTrue(repository.saveNamedPlace("Озеро") is WeatherWriteResult.Updated)
        val location = (repository.load() as WeatherLoadResult.Success).locations.single()
        val now = System.currentTimeMillis()
        val current = WeatherForecast(location.id, now - 60_000, now + 3_600_000, "source", "credit", current = WeatherForecastPoint(now - 60_000, temperatureC = 1.0))
        assertTrue(repository.saveForecast(current) is WeatherWriteResult.Updated)
        assertTrue(repository.saveForecast(current.copy(sourceName = "different")) is WeatherWriteResult.Failure)
        assertTrue(repository.saveForecast(current.copy(fetchedAt = now - 30_000, validUntil = now - 1)) is WeatherWriteResult.Failure)
        assertTrue(repository.saveForecast(current.copy(fetchedAt = now + 3_600_000)) is WeatherWriteResult.Failure)
        assertEquals(current, repository.cachedForecast(location.id))
        assertTrue(repository.saveForecast(current) is WeatherWriteResult.Updated)
    }

    @Test fun metValidatorPersistsWithForecastAndIsRemovedWithPlace() {
        repository.saveMapPlace("Место", "met", 60.0, 30.0)
        val loc = requireNotNull(repository.locationForMapPlace("met"))
        val now = System.currentTimeMillis()
        val forecast = WeatherForecast(loc.id, now - 1000, now + 60_000,
            MetForecastAdapter.SOURCE, MetForecastAdapter.CREDIT,
            hourly = listOf(WeatherForecastPoint(now + 1000, temperatureC = 1.0)),
            metCache = MetCacheMetadata("60", "30", null))
        assertTrue(storage.update { it.copy(forecasts = listOf(forecast)) } is WeatherWriteResult.Updated)
        val reopened = SharedPreferencesWeatherStorage(context).load() as WeatherLoadResult.Success
        assertEquals(forecast, reopened.forecasts.single())
        assertTrue(repository.saveMapPlace("Место", "met", 61.0, 31.0) is WeatherWriteResult.Updated)
        assertTrue((storage.load() as WeatherLoadResult.Success).forecasts.isEmpty())
    }

    @Test fun corruptedMetMetadataDoesNotOverwriteSnapshot() {
        repository.saveMapPlace("Место", "met", 60.0, 30.0)
        val loc = requireNotNull(repository.locationForMapPlace("met"))
        val now = System.currentTimeMillis()
        val forecast = WeatherForecast(loc.id, now - 1000, now + 60_000,
            MetForecastAdapter.SOURCE, MetForecastAdapter.CREDIT,
            hourly = listOf(WeatherForecastPoint(now + 1000, temperatureC = 1.0)),
            metCache = MetCacheMetadata("60", "30", null))
        assertTrue(storage.update { it.copy(forecasts = listOf(forecast)) } is WeatherWriteResult.Updated)
        val prefs = context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val root = org.json.JSONObject(requireNotNull(prefs.getString("weather_v1", null)))
        root.getJSONArray("forecasts").getJSONObject(0).getJSONObject("metCache").put("latitudeKey", "0")
        val damaged = root.toString()
        assertTrue(prefs.edit().putString("weather_v1", damaged).commit())
        assertTrue(storage.load() is WeatherLoadResult.Failure)
        assertTrue(repository.saveNamedPlace("Новое") is WeatherWriteResult.Failure)
        assertEquals(damaged, prefs.getString("weather_v1", null))
    }

}
