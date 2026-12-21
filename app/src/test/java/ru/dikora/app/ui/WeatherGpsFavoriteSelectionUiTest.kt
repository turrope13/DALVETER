package ru.dikora.app.ui

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.LocationManager.GPS_PROVIDER
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.WeatherForecastPoint
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherLocation
import ru.dikora.app.data.weather.WeatherPhotoStore
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.weather.WeatherSnapshot
import ru.dikora.app.data.weather.WeatherStorage
import ru.dikora.app.data.weather.WeatherWriteResult
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherGpsFavoriteSelectionUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Suppress("DEPRECATION") // Shadow listener count is a readiness/cleanup barrier.
    fun lateValidFixDoesNotReplaceNewerExplicitFavoriteAndItsCachedForecast() {
        val app = compose.activity.application
        val gps = shadowOf(app.getSystemService(Context.LOCATION_SERVICE) as LocationManager)
        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION)
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(GPS_PROVIDER, true)

        val previous = WeatherLocation(id = "previous-town", name = "Тестовый посёлок А", lastUsedAt = 2L)
        val favorite = WeatherLocation(id = "favorite-town", name = "Тестовый посёлок Б", isFavorite = true, lastUsedAt = 1L)
        val now = 1_700_000_000_000L
        fun cached(place: WeatherLocation, source: String, degrees: Double) = WeatherForecast(
            locationId = place.id,
            fetchedAt = now - 60_000L,
            validUntil = now + 60_000L,
            sourceName = source,
            attribution = "Синтетический тестовый источник",
            current = WeatherForecastPoint(time = now - 30_000L, temperatureC = degrees)
        )
        val caches = listOf(cached(previous, "fixture-cache-previous", 7.0), cached(favorite, "fixture-cache-favorite", 12.0))
        val state = AtomicReference(WeatherSnapshot(locations = listOf(previous, favorite), forecasts = caches))
        val storage = object : WeatherStorage {
            override fun load() = state.get().let { WeatherLoadResult.Success(it.locations, it.observations, it.forecasts) }
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                WeatherWriteResult.Updated(state.updateAndGet { transform(it) })
        }
        // Default NotConfiguredWeatherProvider guarantees no network requests.
        val repository = WeatherRepository(storage, WeatherPhotoStore(app), forecastClock = { now })
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(), onOpenMapPlace = {}, onBack = {})
            }
        }

        val request = hasText("Определить место по GPS один раз") and hasClickAction()
        val previousPlace = hasText(previous.name) and hasClickAction()
        val favoritePlace = hasText(favorite.name) and hasClickAction()
        val previousCache = hasText("fixture-cache-previous", substring = true)
        val favoriteCache = hasText("fixture-cache-favorite", substring = true)

        await(previousCache)
        compose.onNode(request).assertIsEnabled().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10_000L) { gps.getLocationUpdateListeners(GPS_PROVIDER).size == 1 }
        compose.onNode(previousPlace).assertIsEnabled().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        await(favoritePlace) // With one selected-place button (A), B exists only in its open menu.
        compose.onNode(favoritePlace).assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        await(favoriteCache) // Proves the menu click actually selected B before any fix is delivered.
        compose.onNode(previousCache).assertDoesNotExist()
        val selected = state.get().locations.single { it.id == favorite.id }
        assertTrue(selected.isFavorite)
        assertTrue(selected.lastUsedAt > previous.lastUsedAt)
        assertEquals(2, state.get().locations.size)
        assertEquals(1, gps.getLocationUpdateListeners(GPS_PROVIDER).size)

        gps.simulateLocation(Location(GPS_PROVIDER).apply {
            latitude = 0.0
            longitude = -31.0
            accuracy = 8f
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            time = System.currentTimeMillis()
        })
        shadowOf(Looper.getMainLooper()).idle()
        // Requiring the actual stored fix prevents a false green from permission loss, timeout or a rejected sample.
        compose.waitUntil(10_000L) {
            state.get().locations.any { it.mapPlaceId == null && it.latitude == 0.0 && it.longitude == -31.0 }
        }
        await(request)
        compose.onNode(request).assertIsEnabled()
        assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
        assertEquals(caches, state.get().forecasts)
        assertEquals(selected, state.get().locations.single { it.id == favorite.id })
        compose.onNode(favoritePlace).assertExists()
        compose.onNode(favoriteCache).assertExists()
        compose.onNode(previousCache).assertDoesNotExist()
        compose.onNodeWithText("Текущая точка").assertDoesNotExist()
    }

    private fun await(matcher: SemanticsMatcher) {
        compose.waitUntil(10_000L) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }
}
