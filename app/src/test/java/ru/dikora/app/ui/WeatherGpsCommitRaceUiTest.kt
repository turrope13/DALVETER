package ru.dikora.app.ui

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.LocationManager.GPS_PROVIDER
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.Lifecycle
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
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
@Suppress("DEPRECATION") // Shadow listener counts are barriers, not UI acceptance.
class WeatherGpsCommitRaceUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    // The GPS write has committed and released the data-store lock, but its caller
    // has not yet received that snapshot. All waits are bounded and event driven.
    private class HeldReceiptStorage : WeatherStorage {
        val state = AtomicReference(WeatherSnapshot(locations = listOf(
            WeatherLocation(id = "manual", name = "Полевой лагерь", lastUsedAt = 1L)
        )))
        val committed = CountDownLatch(1)
        val deliver = CountDownLatch(1)
        val writes = AtomicInteger()

        override fun load() = state.get().let { WeatherLoadResult.Success(it.locations, it.observations, it.forecasts) }

        override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult {
            val result = state.updateAndGet { transform(it) }
            if (writes.incrementAndGet() == 1) {
                committed.countDown()
                check(deliver.await(30, TimeUnit.SECONDS)) { "GPS receipt was not released by the test" }
            }
            return WeatherWriteResult.Updated(result)
        }
    }

    private val request = "Определить место по GPS один раз"
    private val gpsRow = "Одноразовая GPS-точка · координаты только в WEATHER"
    private fun tap(text: String) = compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
    private fun awaitText(text: String) = compose.waitUntil(10_000L) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun withGpsReceiptHeld(body: (HeldReceiptStorage) -> Unit) {
        val store = HeldReceiptStorage()
        val app = compose.activity.application
        val gps = shadowOf(app.getSystemService(Context.LOCATION_SERVICE) as LocationManager)
        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION)
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(GPS_PROVIDER, true)
        val repo = WeatherRepository(store, WeatherPhotoStore(app))
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repo, emptyList(), null, emptyList(), emptyList(), onOpenMapPlace = {}, onBack = {})
            }
        }
        try {
            awaitText(request)
            tap(request)
            compose.waitUntil(10_000L) { gps.getLocationUpdateListeners(GPS_PROVIDER).size == 1 }
            gps.simulateLocation(Location(GPS_PROVIDER).apply {
                latitude = 0.0
                longitude = -31.0
                accuracy = 8f
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                time = System.currentTimeMillis()
            })
            compose.waitUntil(10_000L) { store.committed.count == 0L }
            assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
            body(store)
            assertTrue("No automatic GPS restart", gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
        } finally {
            store.deliver.countDown()
        }
    }

    @Test
    fun committedBeforeStopIsVisibleAfterResumeWithoutAnotherFix() = withGpsReceiptHeld { store ->
        val scenario = compose.activityRule.scenario
        scenario.moveToState(Lifecycle.State.CREATED)
        assertEquals(Lifecycle.State.CREATED, scenario.state)
        store.deliver.countDown()
        scenario.moveToState(Lifecycle.State.RESUMED)
        awaitText(request)
        compose.onNodeWithText(request).assertIsEnabled()
        tap("Места")
        awaitText(gpsRow)
        assertEquals(1, store.state.get().locations.count { it.longitude == -31.0 })
        assertEquals(1, store.writes.get())
    }

    @Test
    fun olderGpsReceiptDoesNotRevertNewerFavoriteInVisibleList() = withGpsReceiptHeld { store ->
        tap("Места")
        tap("В избранное") // Only the initial manual place was in the UI when GPS started.
        assertTrue(store.state.get().locations.single { it.id == "manual" }.isFavorite)
        assertEquals(2, store.writes.get())
        store.deliver.countDown()
        tap("Сейчас")
        awaitText(request) // Wait for GPS completion before inspecting the final UI.
        tap("Места")
        awaitText("Убрать из избранного")
        awaitText(gpsRow)
        assertTrue(store.state.get().locations.single { it.id == "manual" }.isFavorite)
        assertEquals(2, store.writes.get())
    }
}
