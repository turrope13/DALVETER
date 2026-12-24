package ru.dikora.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** One-shot, fresh GPS-only request. Caller must first obtain fine location permission. */
class GpsLocationProvider(context: Context) {
    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private fun hasFineLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun requireFineLocationPermission() {
        if (!hasFineLocationPermission()) throw SecurityException("Нет разрешения на точную геолокацию.")
    }

    suspend fun requestSingleFix(): Location {
        val fix = withTimeoutOrNull(GpsFixPolicy.REQUEST_TIMEOUT_MILLIS) {
            requestFixInternal()
        } ?: error("Не удалось получить свежий GPS-фикс с точностью до 100 м за 30 секунд. Повтори попытку на открытом месте.")
        // Permission may also change while a callback is being cleaned up or dispatched.
        requireFineLocationPermission()
        return fix
    }

    private suspend fun requestFixInternal(): Location = withContext(Dispatchers.Main.immediate) {
        requireFineLocationPermission()
        val manager = locationManager ?: error("Сервис геолокации недоступен на устройстве.")
        val gpsEnabled = manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        check(gpsEnabled) { "Включи GPS в настройках устройства и повтори попытку." }
        val requestStartedAt = SystemClock.elapsedRealtimeNanos()

        suspendCancellableCoroutine { continuation ->
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (location.provider != LocationManager.GPS_PROVIDER || !continuation.isActive) return
                    // A location may already be queued when the permission is revoked.
                    if (!hasFineLocationPermission()) {
                        runCatching { manager.removeUpdates(this) }
                        continuation.resumeWithException(SecurityException("Нет разрешения на точную геолокацию."))
                        return
                    }
                    // Ignore stale cached callbacks and never fall back to network/coarse providers.
                    if (!GpsFixPolicy.isUsableFix(location.latitude, location.longitude,
                            location.accuracy.takeIf { location.hasAccuracy() },
                            location.elapsedRealtimeNanos, requestStartedAt, SystemClock.elapsedRealtimeNanos())
                    ) return
                    runCatching { manager.removeUpdates(this) }
                    continuation.resume(location)
                }

                @Deprecated("Required for the API 26 LocationListener contract")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) {
                    if (provider != LocationManager.GPS_PROVIDER || !continuation.isActive) return
                    runCatching { manager.removeUpdates(this) }
                    continuation.resumeWithException(IllegalStateException("GPS отключён во время определения координат."))
                }
            }
            continuation.invokeOnCancellation { runCatching { manager.removeUpdates(listener) } }
            try {
                if (!continuation.isActive) return@suspendCancellableCoroutine
                manager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    0L,
                    0f,
                    listener,
                    Looper.getMainLooper()
                )
                // Cancellation can race with registration; remove again after registration.
                if (!continuation.isActive) runCatching { manager.removeUpdates(listener) }
            } catch (error: SecurityException) {
                runCatching { manager.removeUpdates(listener) }
                if (continuation.isActive) continuation.resumeWithException(error)
            } catch (error: Exception) {
                runCatching { manager.removeUpdates(listener) }
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        }
    }
}
