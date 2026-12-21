package ru.dikora.app.ui

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.location.LocationManager.GPS_PROVIDER
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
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
class WeatherGpsForegroundUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Suppress("DEPRECATION") // The listener count is a readiness/cleanup barrier; the result comes from simulateLocation.
    fun stoppedActivityDiscardsDelayedFixAndRequiresExplicitRetry() {
        val app = compose.activity.application
        val gps = shadowOf(app.getSystemService(Context.LOCATION_SERVICE) as LocationManager)
        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION)
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(GPS_PROVIDER, true)
        val state = AtomicReference(WeatherSnapshot())
        val writes = AtomicInteger()
        val storage = object : WeatherStorage {
            override fun load() = state.get().let { WeatherLoadResult.Success(it.locations, it.observations, it.forecasts) }
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult {
                val updated = state.updateAndGet { transform(it) }
                writes.incrementAndGet()
                return WeatherWriteResult.Updated(updated)
            }
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(app))
        val scenario = compose.activityRule.scenario
        val gpsLabel = "Определить место по GPS один раз"
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(),
                    onOpenMapPlace = {}, onBack = {})
            }
        }
        compose.waitUntil(10_000L) { compose.onAllNodesWithText(gpsLabel).fetchSemanticsNodes().isNotEmpty() }

        fun request() = compose.onNodeWithText(gpsLabel).assertIsEnabled().performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        fun syntheticFix(lat: Double, lon: Double) = Location(GPS_PROVIDER).apply {
            latitude = lat
            longitude = lon
            accuracy = 8f
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            time = System.currentTimeMillis()
        }

        request()
        compose.waitUntil(10_000L) { gps.getLocationUpdateListeners(GPS_PROVIDER).size == 1 }
        scenario.moveToState(Lifecycle.State.CREATED)
        assertEquals(Lifecycle.State.CREATED, scenario.state)
        gps.simulateLocation(syntheticFix(0.0, -30.0))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Stopped Activity released the GPS subscription", gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
        assertEquals(0, writes.get())
        assertEquals(WeatherSnapshot(), state.get())

        scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText(gpsLabel).assertIsEnabled()
        assertTrue("Resume must not restart GPS", gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
        assertEquals(0, writes.get())

        request()
        compose.waitUntil(10_000L) { gps.getLocationUpdateListeners(GPS_PROVIDER).size == 1 }
        gps.simulateLocation(syntheticFix(0.0, -31.0))
        compose.waitUntil(10_000L) { writes.get() >= 1 }
        compose.onNodeWithText(gpsLabel).assertIsEnabled()
        assertEquals(1, writes.get())
        val saved = state.get().locations.single()
        assertEquals(0.0, requireNotNull(saved.latitude), 0.0)
        assertEquals(-31.0, requireNotNull(saved.longitude), 0.0)
        assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
    }

    @Test
    @Suppress("DEPRECATION")
    fun delayedPermissionGrantAfterStopDoesNotStartGps() {
        val activity = compose.activity
        val app = activity.application
        val gps = shadowOf(app.getSystemService(Context.LOCATION_SERVICE) as LocationManager)
        shadowOf(app).denyPermissions(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(GPS_PROVIDER, true)
        val writes = AtomicInteger()
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(emptyList(), emptyList(), emptyList())
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult {
                writes.incrementAndGet()
                return WeatherWriteResult.Updated(transform(WeatherSnapshot()))
            }
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(app))
        val label = "Определить место по GPS один раз"
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(),
                    onOpenMapPlace = {}, onBack = {})
            }
        }
        val button = compose.onNodeWithText(label)
        compose.waitUntil(10_000L) { compose.onAllNodesWithText(label).fetchSemanticsNodes().size == 1 }
        button.assertIsEnabled().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        button.assertIsNotEnabled()
        val request = compose.runOnIdle { checkNotNull(shadowOf(activity).lastRequestedPermission) }
        assertEquals(setOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION), request.requestedPermissions.toSet())
        assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())

        val scenario = compose.activityRule.scenario
        scenario.moveToState(Lifecycle.State.CREATED)
        assertEquals(Lifecycle.State.CREATED, scenario.state)
        scenario.moveToState(Lifecycle.State.RESUMED)
        button.assertIsNotEnabled() // The obsolete platform request still owns the callback slot.
        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)
        compose.runOnIdle {
            activity.onRequestPermissionsResult(request.requestCode, request.requestedPermissions,
                IntArray(request.requestedPermissions.size) { PackageManager.PERMISSION_GRANTED })
            assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
        }
        button.assertIsEnabled() // Proves the callback was delivered and the slot was drained.
        assertEquals(0, writes.get())

        button.performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10_000L) { gps.getLocationUpdateListeners(GPS_PROVIDER).size == 1 }
        scenario.moveToState(Lifecycle.State.CREATED)
        assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
        assertEquals(0, writes.get())
    }
}
