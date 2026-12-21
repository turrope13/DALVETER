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
import androidx.lifecycle.Lifecycle
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import ru.dikora.app.data.GpsFixPolicy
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
@LooperMode(LooperMode.Mode.PAUSED)
class WeatherGpsFavoriteSelectionUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Suppress("DEPRECATION") // Shadow listener count is a readiness/cleanup barrier.
    fun lateValidFixDoesNotReplaceNewerExplicitFavoriteAndItsCachedForecast() {
        val diagnostic = WeatherGpsMilestones()
        val (activity, app) = diagnostic.at(WeatherGpsStage.ACTIVITY) { compose.activity.let { it to it.application } }
        val gps = diagnostic.at(WeatherGpsStage.GPS_SETUP) {
            val manager = shadowOf(app.getSystemService(Context.LOCATION_SERVICE) as LocationManager)
            shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION)
            manager.setLocationEnabled(true)
            manager.setProviderEnabled(GPS_PROVIDER, true)
            manager
        }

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
        val repository = diagnostic.at(WeatherGpsStage.REPOSITORY) {
            WeatherRepository(storage, WeatherPhotoStore(app), forecastClock = { now })
        }
        diagnostic.at(WeatherGpsStage.CONTENT) {
            compose.setContent {
                DikoraTheme(darkTheme = false) {
                    WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(), onOpenMapPlace = {}, onBack = {})
                }
            }
        }

        val request = hasText("Определить место по GPS один раз") and hasClickAction()
        val previousPlace = hasText(previous.name) and hasClickAction()
        val favoritePlace = hasText(favorite.name) and hasClickAction()
        val previousCache = hasText("fixture-cache-previous", substring = true)
        val favoriteCache = hasText("fixture-cache-favorite", substring = true)

        diagnostic.at(WeatherGpsStage.PREVIOUS_CACHE) { await(previousCache) }
        val requestNotBefore = diagnostic.at(WeatherGpsStage.REQUEST_CLICK) {
            val button = compose.onNode(request).assertIsEnabled().performScrollTo()
            val before = SystemClock.elapsedRealtimeNanos()
            button.performSemanticsAction(SemanticsActions.OnClick)
            before
        }
        val originalListener = diagnostic.at(WeatherGpsStage.LISTENER_READY) {
            compose.waitUntil(10_000L) { gps.getLocationUpdateListeners(GPS_PROVIDER).size == 1 }
            gps.getLocationUpdateListeners(GPS_PROVIDER).single()
        }
        val listenerReadyAt = SystemClock.elapsedRealtimeNanos()
        diagnostic.at(WeatherGpsStage.MENU_OPEN) {
            compose.onNode(previousPlace).assertIsEnabled().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        }
        // With one selected-place button (A), B exists only in its open menu.
        diagnostic.at(WeatherGpsStage.MENU_B_PRESENT) { await(favoritePlace) }
        diagnostic.at(WeatherGpsStage.MENU_B_CLICK) {
            compose.onNode(favoritePlace).assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        }
        diagnostic.at(WeatherGpsStage.PRE_B_CACHE) { await(favoriteCache) }
        diagnostic.at(WeatherGpsStage.PRE_A_CACHE_ABSENT) { compose.onNode(previousCache).assertDoesNotExist() }
        val selected = diagnostic.at(WeatherGpsStage.PRE_B_ROW) { state.get().locations.single { it.id == favorite.id } }
        diagnostic.at(WeatherGpsStage.PRE_B_FAVORITE) { assertTrue(selected.isFavorite) }
        diagnostic.at(WeatherGpsStage.PRE_B_RECENCY) { assertTrue(selected.lastUsedAt > previous.lastUsedAt) }
        diagnostic.at(WeatherGpsStage.PRE_LOCATION_COUNT) { assertEquals(2, state.get().locations.size) }
        diagnostic.at(WeatherGpsStage.PRE_FIX_STARTED) {
            assertTrue(activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        }
        val listenerBeforeFix = diagnostic.at(WeatherGpsStage.PRE_LISTENER_COUNT) {
            val listeners = gps.getLocationUpdateListeners(GPS_PROVIDER)
            assertEquals(1, listeners.size)
            listeners.single()
        }
        diagnostic.at(WeatherGpsStage.PRE_LISTENER_IDENTITY) { assertSame(originalListener, listenerBeforeFix) }

        val fixElapsedNanos = diagnostic.at(WeatherGpsStage.FIX_DELIVER) {
            val elapsed = SystemClock.elapsedRealtimeNanos()
            gps.simulateLocation(Location(GPS_PROVIDER).apply {
                latitude = 0.0
                longitude = -31.0
                accuracy = 8f
                elapsedRealtimeNanos = elapsed
                time = System.currentTimeMillis()
            })
            elapsed
        }
        diagnostic.at(WeatherGpsStage.MAIN_DUE_DRAIN) {
            // Run messages due now without advancing Android time to a future GPS timeout.
            shadowOf(Looper.getMainLooper()).idle()
        }
        diagnostic.at(WeatherGpsStage.MAIN_DUE_WINDOW) {
            // Bound the timing of the injection and drain, not whether a listener received the fix.
            val drainedAt = SystemClock.elapsedRealtimeNanos()
            assertTrue(
                requestNotBefore >= 0L && requestNotBefore <= listenerReadyAt &&
                    listenerReadyAt <= fixElapsedNanos && fixElapsedNanos <= drainedAt &&
                    drainedAt - requestNotBefore < GpsFixPolicy.REQUEST_TIMEOUT_MILLIS * 1_000_000L
            )
        }
        // Requiring the actual stored fix prevents a false green from permission loss, timeout or a rejected sample.
        diagnostic.at(WeatherGpsStage.C_STORED) {
            compose.waitUntil(10_000L) {
                state.get().locations.any { it.mapPlaceId == null && it.latitude == 0.0 && it.longitude == -31.0 }
            }
        }
        diagnostic.at(WeatherGpsStage.POST_REQUEST_PRESENT) { await(request) }
        diagnostic.at(WeatherGpsStage.POST_REQUEST_ENABLED) { compose.onNode(request).assertIsEnabled() }
        diagnostic.at(WeatherGpsStage.POST_LISTENER_CLEARED) {
            assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
        }
        diagnostic.at(WeatherGpsStage.POST_CACHES_UNCHANGED) { assertEquals(caches, state.get().forecasts) }
        diagnostic.at(WeatherGpsStage.POST_B_ROW_UNCHANGED) {
            assertEquals(selected, state.get().locations.single { it.id == favorite.id })
        }
        // Same exactly-one contract and matcher as onNode(favoritePlace).assertExists().
        // One merged-tree read; a missing Compose root/lookup error is NOT zero matches.
        diagnostic.finalB { compose.onAllNodes(favoritePlace).fetchSemanticsNodes(atLeastOneRootRequired = true).size }
        diagnostic.at(WeatherGpsStage.FINAL_B_CACHE) { compose.onNode(favoriteCache).assertExists() }
        diagnostic.at(WeatherGpsStage.FINAL_A_CACHE_ABSENT) { compose.onNode(previousCache).assertDoesNotExist() }
        diagnostic.at(WeatherGpsStage.FINAL_CURRENT_ABSENT) {
            compose.onNodeWithText("Текущая точка").assertDoesNotExist()
        }
    }

    private fun await(matcher: SemanticsMatcher) {
        compose.waitUntil(10_000L) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }
}

// Stable diagnostic wire: only enum names leave the test; no original messages, causes or fixture values.
private enum class WeatherGpsStage {
    START, ACTIVITY, GPS_SETUP, REPOSITORY, CONTENT, PREVIOUS_CACHE, REQUEST_CLICK, LISTENER_READY,
    MENU_OPEN, MENU_B_PRESENT, MENU_B_CLICK, PRE_B_CACHE, PRE_A_CACHE_ABSENT, PRE_B_ROW,
    PRE_B_FAVORITE, PRE_B_RECENCY, PRE_LOCATION_COUNT, PRE_FIX_STARTED, PRE_LISTENER_COUNT,
    PRE_LISTENER_IDENTITY, FIX_DELIVER, MAIN_DUE_DRAIN, MAIN_DUE_WINDOW, C_STORED,
    POST_REQUEST_PRESENT, POST_REQUEST_ENABLED, POST_LISTENER_CLEARED, POST_CACHES_UNCHANGED,
    POST_B_ROW_UNCHANGED, FINAL_B_QUERY, FINAL_B_MISSING, FINAL_B_MULTIPLE, FINAL_B_UNIQUE,
    FINAL_B_CACHE, FINAL_A_CACHE_ABSENT, FINAL_CURRENT_ABSENT
}

private class WeatherGpsMilestoneFailure(stage: WeatherGpsStage, lastCompleted: WeatherGpsStage) :
    AssertionError("DALVETER_WEATHER_GPS_V1:${stage.name}:${lastCompleted.name}")

private class WeatherGpsMilestones {
    private var lastCompleted = WeatherGpsStage.START

    fun <T> at(stage: WeatherGpsStage, block: () -> T): T =
        guarded(stage, block).also { lastCompleted = stage }

    fun finalB(matchCount: () -> Int) {
        // Do not advance the previous checkpoint on lookup or cardinality failure.
        when (guarded(WeatherGpsStage.FINAL_B_QUERY, matchCount)) {
            0 -> throw WeatherGpsMilestoneFailure(WeatherGpsStage.FINAL_B_MISSING, lastCompleted)
            1 -> lastCompleted = WeatherGpsStage.FINAL_B_UNIQUE
            in 2..Int.MAX_VALUE -> throw WeatherGpsMilestoneFailure(WeatherGpsStage.FINAL_B_MULTIPLE, lastCompleted)
            else -> throw WeatherGpsMilestoneFailure(WeatherGpsStage.FINAL_B_QUERY, lastCompleted)
        }
    }

    private fun <T> guarded(stage: WeatherGpsStage, block: () -> T): T = try {
        block()
    } catch (failure: Throwable) {
        // Assumptions stay skips; infrastructure/VM termination is not a scenario observation.
        when (failure) {
            is org.junit.internal.AssumptionViolatedException, is InterruptedException,
            is java.util.concurrent.CancellationException, is ThreadDeath, is VirtualMachineError,
            is LinkageError -> throw failure
            else -> throw WeatherGpsMilestoneFailure(stage, lastCompleted)
        }
    }
}
