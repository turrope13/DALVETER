package ru.dikora.app.data

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Application
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.LocationManager.GPS_PROVIDER
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLocationManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35])
@Suppress("DEPRECATION") // Shadow listener list is a registration and cleanup barrier.
class GpsLocationProviderPermissionTest {
    private lateinit var app: Application
    private lateinit var gps: ShadowLocationManager
    private lateinit var scope: CoroutineScope
    private var answer: Result<Location>? = null

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        gps = shadowOf(app.getSystemService(Context.LOCATION_SERVICE) as LocationManager)
        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION)
        gps.setLocationEnabled(true)
        gps.setProviderEnabled(GPS_PROVIDER, true)
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }

    @After
    fun tearDown() {
        scope.cancel()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun validCallbackWithFinePermissionDeliversLocationAndRemovesRegistration() {
        beginRequest()
        val point = freshFix()
        gps.getLocationUpdateListeners(GPS_PROVIDER).single().onLocationChanged(point)
        drain()
        assertSame(point, completed().getOrThrow())
        assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
    }

    @Test
    fun deniedFinePermissionDoesNotRegisterAListener() {
        shadowOf(app).denyPermissions(ACCESS_FINE_LOCATION)
        beginRequest()
        assertPermissionDenied(completed())
        assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
    }

    @Test
    fun alreadyQueuedLocationAfterPermissionRevocationIsNeverReturned() {
        beginRequest()
        val queuedListener = gps.getLocationUpdateListeners(GPS_PROVIDER).single()
        val point = freshFix()
        shadowOf(app).denyPermissions(ACCESS_FINE_LOCATION)

        // Direct delivery simulates a callback that was queued before the revocation.
        // Using simulateLocation after denial could suppress the callback in the shadow
        // entirely, which would not exercise the application's admission check.
        queuedListener.onLocationChanged(point)
        drain()
        val failure = assertPermissionDenied(completed())
        assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())

        // An older event may not complete this already-rejected request again.
        queuedListener.onLocationChanged(point)
        drain()
        assertSame(failure, completed().exceptionOrNull())
    }

    @Test
    fun cancellationBeforeQueuedLocationRemovesListenerWithoutDelivery() {
        val request = beginRequest()
        val queuedListener = gps.getLocationUpdateListeners(GPS_PROVIDER).single()
        request.cancel()
        drain()
        assertTrue(request.isCancelled)
        assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())

        queuedListener.onLocationChanged(freshFix())
        drain()
        assertTrue(completed().exceptionOrNull() is CancellationException)
        assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
    }

    @Test
    fun providerDisabledErrorIsNotReportedAsPermissionDenial() {
        beginRequest()
        gps.getLocationUpdateListeners(GPS_PROVIDER).single().onProviderDisabled(GPS_PROVIDER)
        drain()
        val failure = completed().exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertEquals("GPS отключён во время определения координат.", failure?.message)
        assertTrue(gps.getLocationUpdateListeners(GPS_PROVIDER).isEmpty())
    }

    private fun beginRequest(): Job =
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            answer = runCatching { GpsLocationProvider(app).requestSingleFix() }
        }.also { drain() }

    private fun drain() = shadowOf(Looper.getMainLooper()).idle()

    private fun completed(): Result<Location> {
        assertNotNull("GPS request did not complete", answer)
        return checkNotNull(answer)
    }

    private fun assertPermissionDenied(result: Result<Location>): Throwable {
        val failure = result.exceptionOrNull()
        assertTrue("A GPS point escaped after permission denial", failure is SecurityException)
        assertEquals("Нет разрешения на точную геолокацию.", failure?.message)
        return checkNotNull(failure)
    }

    private fun freshFix() = Location(GPS_PROVIDER).apply {
        latitude = 11.0
        longitude = 21.0
        accuracy = 8f
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        time = System.currentTimeMillis()
    }
}
