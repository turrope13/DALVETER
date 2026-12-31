package ru.dikora.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ru.dikora.app.data.GpsLocationProvider
import ru.dikora.app.data.weather.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

internal data class V154GpsDevice(val permission: Boolean, val enabled: Boolean) {
    val ready: Boolean get() = permission && enabled
}

/** Controlled seams used only by tests; production uses Android's one-shot GPS provider and pinned transport. */
internal data class V154GpsTestHooks(
    val device: () -> V154GpsDevice,
    val acquireCell: suspend () -> WeatherGpsCell?,
    val fetchCell: (WeatherGpsCell, () -> Unit) -> WeatherGatewayHttpResult,
)

internal fun readV154GpsDevice(context: Context): V154GpsDevice = V154GpsDevice(
    permission = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED,
    enabled = runCatching { (context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager)
        ?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true }.getOrDefault(false),
)

/** In-memory coarse cell only; never store the raw Location. Main-thread access for memo. */
internal class V154GpsSession {
    val generation = AtomicLong(0L)
    val allowed = AtomicBoolean(false)
    data class Memo(val cell: WeatherGpsCell, val captured: Long, val generation: Long)
    var memo: Memo? = null
    fun invalidate() { generation.incrementAndGet(); memo = null }
    fun toggle(value: Boolean) { allowed.set(value); invalidate() }
}

internal data class V154GpsUi(
    val result: GpsWeatherResult.Available? = null,
    val currentCell: WeatherGpsCell? = null,
    val allowLastSaved: Boolean = false,
    val locating: Boolean = false,
    val deviceReady: Boolean = false,
) {
    val regionNetworkAllowed: Boolean get() = !locating && currentCell == null
    fun presentation(now: Long): GpsWeatherPresentation? = gpsWeatherPresentation(result, currentCell, allowLastSaved, now)
}

/** Mounted only on Home or WeatherHub. No background GPS, no raw-coordinate retention. */
@Composable
internal fun rememberV154GpsUi(
    app: Context,
    bridge: WeatherGpsGatewayBridge?,
    testHooks: V154GpsTestHooks?,
    session: V154GpsSession,
    consent: Boolean,
    region: String?,
    cancelled: Boolean,
    retry: Int,
    permissionTick: Int,
    invalidateRegionLease: () -> Unit,
): V154GpsUi {
    if (bridge == null) return V154GpsUi()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    fun readDevice() = testHooks?.device?.invoke() ?: readV154GpsDevice(app)
    var device by remember(bridge, testHooks, permissionTick) { mutableStateOf(readDevice()) }
    val latestConsent by rememberUpdatedState(consent)
    val latestInvalidateRegion by rememberUpdatedState(invalidateRegionLease)
    DisposableEffect(lifecycle, bridge, testHooks, permissionTick) {
        fun changeDevice() {
            val next = readDevice()
            if (next != device) {
                session.invalidate()
                if (latestConsent) latestInvalidateRegion()
                device = next
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) { changeDevice() }
        }
        val registered = testHooks == null && runCatching {
            ContextCompat.registerReceiver(app, receiver, IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
            true
        }.getOrDefault(false)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> session.invalidate()
                // repeatOnLifecycle already restarts on a genuine resume. An observer added
                // to an already-resumed owner receives ON_RESUME synchronously; re-keying
                // produceState there can cancel the first in-flight request and dispatch it twice.
                Lifecycle.Event.ON_RESUME -> changeDevice()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (registered) runCatching { app.unregisterReceiver(receiver) }
        }
    }
    val canLocate = consent && session.allowed.get() && device.ready && !cancelled
    return key(bridge, consent, device, cancelled, retry, region, permissionTick) {
        val mounted = remember { AtomicBoolean(true) }
        DisposableEffect(mounted) { onDispose { mounted.set(false) } }
        val initial = V154GpsUi(locating = canLocate, deviceReady = device.ready)
        val result by produceState(initial) {
            suspend fun lastSavedIfNoRegion(): V154GpsUi {
                if (region != null) return V154GpsUi(deviceReady = device.ready)
                val saved = withContext(Dispatchers.IO) { bridge.lastSaved() } as? GpsWeatherResult.Available
                return V154GpsUi(result = saved, allowLastSaved = saved != null, deviceReady = device.ready)
            }
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                if (!canLocate) {
                    value = lastSavedIfNoRegion()
                } else {
                    value = initial
                    val generation = session.generation.get()
                    fun valid(): Boolean = mounted.get() && session.allowed.get() && session.generation.get() == generation && readDevice().ready
                    val remembered = session.memo?.takeIf {
                        val age = SystemClock.elapsedRealtime() - it.captured
                        it.generation == generation && age in 0..120_000L
                    }?.cell
                    val cell = if (valid()) remembered ?: try {
                        withTimeoutOrNull(30_000L) {
                            if (testHooks != null) testHooks.acquireCell() else {
                                val fix = GpsLocationProvider(app).requestSingleFix()
                                WeatherGpsCell.fromCoordinates(fix.latitude, fix.longitude)
                            }
                        }
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) { null } else null
                    if (cell == null || !valid()) {
                        value = lastSavedIfNoRegion()
                    } else {
                        session.memo = V154GpsSession.Memo(cell, SystemClock.elapsedRealtime(), generation)
                        val output = withContext(Dispatchers.IO) {
                            val request = currentCoroutineContext()
                            fun current() = valid() && request.isActive
                            bridge.refresh(cell, isConsentGranted = ::current, isSelectionStillCurrent = ::current,
                                checkCancellation = { request.ensureActive(); check(current()) })
                        } as? GpsWeatherResult.Available
                        if (output != null && output.cell == cell && valid()) {
                            value = V154GpsUi(result = output, currentCell = cell, deviceReady = true)
                        } else value = lastSavedIfNoRegion()
                    }
                }
                awaitCancellation()
            }
        }
        // Synchronous revoke/off before any cached value is presented again.
        if (result.currentCell != null && (!canLocate || !session.allowed.get())) initial.copy(locating = false) else result
    }
}
