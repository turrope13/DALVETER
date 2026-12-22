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
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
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

        val requestNanos = SystemClock.elapsedRealtimeNanos()
        request()
        compose.waitUntil(10_000L) { gps.getLocationUpdateListeners(GPS_PROVIDER).size == 1 }
        val fixNanos = SystemClock.elapsedRealtimeNanos()
        gps.simulateLocation(syntheticFix(0.0, -31.0))
        val deliveredNanos = SystemClock.elapsedRealtimeNanos()
        // Mirror cycle 1: shadow delivery posts through an executor; drain the main looper
        // before waiting on the write, exactly as the stopped-activity cycle does.
        shadowOf(Looper.getMainLooper()).idle()
        try {
            compose.waitUntil(10_000L) { writes.get() >= 1 }
        } catch (original: androidx.compose.ui.test.ComposeTimeoutException) {
            runCatching {
                println("GPS-PROBE writes=${writes.get()} locations=${state.get().locations.size} " +
                    "listeners=${gps.getLocationUpdateListeners(GPS_PROVIDER).size} lifecycle=${scenario.state} " +
                    "requestNanos=$requestNanos fixNanos=$fixNanos deliveredNanos=$deliveredNanos " +
                    "fixMinusRequest=${fixNanos - requestNanos} deliveredMinusFix=${deliveredNanos - fixNanos}")
                val controlReceived = AtomicInteger()
                val locationManager = compose.activity.application.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
                val controlListener = object : android.location.LocationListener {
                    override fun onLocationChanged(location: android.location.Location) { controlReceived.incrementAndGet() }
                    @Deprecated("Required for the API 26 LocationListener contract")
                    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit
                }
                locationManager.requestLocationUpdates(GPS_PROVIDER, 0L, 0f, controlListener, android.os.Looper.getMainLooper())
                gps.simulateLocation(syntheticFix(0.0, -32.0))
                shadowOf(android.os.Looper.getMainLooper()).idle()
                println("GPS-PROBE controlReceived=${controlReceived.get()} " +
                    "listenersAfterControl=${gps.getLocationUpdateListeners(GPS_PROVIDER).size} writesAfterControl=${writes.get()}")
                locationManager.removeUpdates(controlListener)
                println("GPS-PROBE tree: " + compose.onRoot().printToString(30))
            }.onFailure { original.addSuppressed(it) }
            throw original
        }
        compose.onNodeWithText(gpsLabel).assertIsEnabled()
        assertEquals(1, writes.get())
        val saved = state.get().locations.single()
        assertEquals(0.0, requireNotNull(saved.latitude), 0.0)
        assertEquals(-31.0, requireNotNull(saved.longitude), 0.0)
        assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
    }
}
