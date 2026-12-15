package ru.dikora.app.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ru.dikora.app.data.core.FIELD_PRESSURE_TIMEOUT_MILLIS
import ru.dikora.app.data.core.isUsableFieldPressure
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class FieldPressureReading(val hpa: Double, val accuracy: Int)

/** A bounded, user-initiated sample; never starts continuous monitoring. */
class FieldPressureProvider(context: Context) {
    private val manager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    suspend fun readOnce(): FieldPressureReading = withContext(Dispatchers.Main.immediate) {
        val sm = manager ?: error("Служба датчиков недоступна.")
        val sensor = sm.getDefaultSensor(Sensor.TYPE_PRESSURE) ?: error("Барометр не обнаружен.")
        withTimeoutOrNull(FIELD_PRESSURE_TIMEOUT_MILLIS) {
            val startedAt = SystemClock.elapsedRealtimeNanos()
            suspendCancellableCoroutine<FieldPressureReading> { continuation ->
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        if (!continuation.isActive || event.sensor != sensor) return
                        val value = event.values.firstOrNull()?.toDouble() ?: return
                        if (!isUsableFieldPressure(value, event.accuracy, event.timestamp, startedAt,
                                SystemClock.elapsedRealtimeNanos())) return
                        runCatching { sm.unregisterListener(this) }
                        continuation.resume(FieldPressureReading(value, event.accuracy))
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                continuation.invokeOnCancellation { runCatching { sm.unregisterListener(listener) } }
                try {
                    if (!continuation.isActive) return@suspendCancellableCoroutine
                    if (!sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI, Handler(Looper.getMainLooper()))) {
                        error("Не удалось подключиться к барометру.")
                    }
                    if (!continuation.isActive) runCatching { sm.unregisterListener(listener) }
                } catch (e: Exception) {
                    runCatching { sm.unregisterListener(listener) }
                    if (continuation.isActive) continuation.resumeWithException(e)
                }
            }
        } ?: error("За 3 секунды не получено новое показание барометра с сообщённым качеством. Используйте ручной ввод.")
    }
}
