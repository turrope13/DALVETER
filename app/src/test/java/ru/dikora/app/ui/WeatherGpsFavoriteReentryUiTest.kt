package ru.dikora.app.ui

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.LocationManager.GPS_PROVIDER
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.WeatherForecastPoint
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherLocation
import ru.dikora.app.data.weather.WeatherPhotoStore
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.weather.WeatherSnapshot
import ru.dikora.app.data.weather.WeatherWriteResult
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherGpsFavoriteReentryUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @After fun clearSyntheticWeather() {
        compose.activity.application.deleteSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME)
    }

    @Test
    @Suppress("DEPRECATION") // The GPS listener count is a readiness and cleanup barrier.
    fun lateSavedGpsFixDoesNotReplaceNewerExplicitFavoriteOnIndependentEntry() {
        val app = compose.activity.application
        val preferencesName = SharedPreferencesWeatherStorage.PREFERENCES_NAME
        app.deleteSharedPreferences(preferencesName)
        val prefs = app.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        val gps = shadowOf(app.getSystemService(Context.LOCATION_SERVICE) as LocationManager)
        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION)
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(GPS_PROVIDER, true)

        val a = WeatherLocation(id = "reentry-a", name = "Тестовый город А", lastUsedAt = 10L)
        val b = WeatherLocation(id = "reentry-b", name = "Тестовый город Б", isFavorite = true, lastUsedAt = 5L)
        val now = 1_700_000_000_000L
        fun cache(place: WeatherLocation, source: String, degrees: Double) = WeatherForecast(
            locationId = place.id, fetchedAt = now - 60_000L, validUntil = now + 60_000L,
            sourceName = source, attribution = "Синтетический тестовый источник",
            current = WeatherForecastPoint(time = now - 30_000L, temperatureC = degrees)
        )
        val caches = listOf(cache(a, "reentry-cache-a", 7.0), cache(b, "reentry-cache-b", 12.0))
        val fixture = WeatherSnapshot(locations = listOf(a, b), forecasts = caches)
        assertTrue(SharedPreferencesWeatherStorage(app).update { fixture } is WeatherWriteResult.Updated)
        fun loadSaved() = SharedPreferencesWeatherStorage(app).load() as WeatherLoadResult.Success

        val entry = mutableIntStateOf(0)
        compose.setContent {
            key(entry.intValue) {
                val repository = remember {
                    WeatherRepository(SharedPreferencesWeatherStorage(app), WeatherPhotoStore(app), forecastClock = { now })
                }
                DikoraTheme(darkTheme = false) {
                    WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(), onOpenMapPlace = {}, onBack = {})
                }
            }
        }

        val request = hasText("Определить место по GPS один раз") and hasClickAction()
        val placeA = hasText(a.name) and hasClickAction()
        val placeB = hasText(b.name) and hasClickAction()
        val cacheA = hasText("reentry-cache-a", substring = true)
        val cacheB = hasText("reentry-cache-b", substring = true)
        await(cacheA)
        compose.onNode(request).assertIsEnabled().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10_000L) { gps.getLocationUpdateListeners(GPS_PROVIDER).size == 1 }
        compose.onNode(placeA).assertIsEnabled().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        await(placeB)
        compose.onNode(placeB).assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        await(cacheB)
        assertEquals(b.id, loadSaved().locations.first().id)
        assertEquals(1, gps.getLocationUpdateListeners(GPS_PROVIDER).size)

        fun isLateFix(row: WeatherLocation) =
            row.mapPlaceId == null && row.latitude == 12.5 && row.longitude == -31.25
        gps.simulateLocation(Location(GPS_PROVIDER).apply {
            latitude = 12.5
            longitude = -31.25
            accuracy = 8f
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            time = System.currentTimeMillis()
        })
        shadowOf(Looper.getMainLooper()).idle()
        compose.waitUntil(10_000L) { loadSaved().locations.any(::isLateFix) }
        await(request) // Wait for the save callback to finish; do not check the old screen's selection.
        compose.onNode(request).assertIsEnabled()
        assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
        val saved = loadSaved()
        val c = saved.locations.single(::isLateFix)
        val rawLocations = JSONObject(checkNotNull(prefs.getString("weather_v1", null))).getJSONArray("locations")
        assertTrue("The late fix must be in the actual preference snapshot", (0 until rawLocations.length()).any {
            val row = rawLocations.getJSONObject(it)
            row.getString("id") == c.id && row.getDouble("latitude") == 12.5 && row.getDouble("longitude") == -31.25
        })
        assertEquals(caches, saved.forecasts)

        compose.runOnIdle { entry.intValue++ }
        val placeC = hasText(c.name) and hasClickAction()
        val chosenPlace = placeA or placeB or placeC
        await(chosenPlace)
        compose.onNode(chosenPlace).assertTextEquals(b.name)
        await(cacheB)
        compose.onNode(cacheA).assertDoesNotExist()
        val reopened = loadSaved()
        assertEquals(c, reopened.locations.single(::isLateFix))
        assertEquals(caches, reopened.forecasts)
    }

    private fun await(matcher: SemanticsMatcher) {
        compose.waitUntil(10_000L) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }
}
