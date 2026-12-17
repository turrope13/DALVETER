package ru.dikora.app.ui.screens

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.Surface
import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import ru.dikora.app.data.connect.*
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.ui.map.*
import java.time.Instant
import java.util.Locale
import kotlin.math.*

private data class CompassReading(val magnetic: Double, val elapsedMs: Long)

/** Only registers while the opt-in panel is composed and the activity is resumed. */
@Composable
private fun rememberSearchHeading(enabled: Boolean): CompassReading? {
    val context = LocalContext.current
    val owner = remember(context) { context.connectLifecycleOwner() }
    var reading by remember { mutableStateOf<CompassReading?>(null) }
    DisposableEffect(context, owner, enabled) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val window = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        var registered = false
        val r = FloatArray(9); val remapped = FloatArray(9); val orientation = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                if (accuracy < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) reading = null
            }
            @Suppress("DEPRECATION")
            override fun onSensorChanged(event: SensorEvent) {
                if (!registered || event.accuracy < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM || event.values.size < 3) { reading = null; return }
                SensorManager.getRotationMatrixFromVector(r,event.values)
                // Keep the screen roughly horizontal and facing upward; vertical bearings are unreliable.
                if (!r[8].isFinite() || r[8] < 0.707f) { reading = null; return }
                val (x,y) = when(window?.defaultDisplay?.rotation ?: Surface.ROTATION_0) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                if (!SensorManager.remapCoordinateSystem(r,x,y,remapped)) { reading = null; return }
                SensorManager.getOrientation(remapped,orientation)
                val heading = Math.toDegrees(orientation[0].toDouble())
                val elapsed = event.timestamp / 1_000_000L
                reading = if (heading.isFinite() && searchHeadingMillisUntilHidden(elapsed, SystemClock.elapsedRealtime()) != null) CompassReading(normalizeHeading(heading),elapsed) else null
            }
        }
        fun stop() { if (registered) manager?.unregisterListener(listener); registered = false; reading = null }
        fun start() { if (enabled && !registered && sensor != null) registered = manager.registerListener(listener,sensor,SensorManager.SENSOR_DELAY_UI) }
        val observer = LifecycleEventObserver { _, event ->
            when(event) {
                Lifecycle.Event.ON_RESUME -> start()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> stop()
                else -> Unit
            }
        }
        owner?.lifecycle?.addObserver(observer)
        if (owner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true) start()
        onDispose { owner?.lifecycle?.removeObserver(observer); stop() }
    }
    // One expiry coroutine per active reading session, not per sensor frame.
    LaunchedEffect(reading != null) {
        while (true) {
            val current = reading ?: break
            val remaining = searchHeadingMillisUntilHidden(current.elapsedMs, SystemClock.elapsedRealtime())
            if (remaining == null) {
                reading = null
                break
            }
            delay(remaining)
        }
    }
    return reading
}

@Composable
internal fun ConnectSearchPanel(dogId: String, sample: TelemetrySnapshot?, historical: ConnectPoint?, user: MapUserPosition?, provider: MapBasemapProvider, onRefreshGps: () -> Unit, gpsBusy: Boolean, gpsMessage: String? = null) {
    var expanded by remember(dogId) { mutableStateOf(false) }
    OutlinedButton(onClick={expanded=!expanded}) { Text(if(expanded) "Закрыть поиск" else "Поиск собаки · компас") }
    if (!expanded) return
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while(true) { now=Instant.now(); delay(1000) } }
    val target = selectSearchTarget(dogId,sample,historical,now)
    val origin = user?.let { ConnectPoint(it.coordinates.latitude,it.coordinates.longitude,Instant.ofEpochMilli(it.capturedAtEpochMillis)) }
    OutlinedButton(onClick=onRefreshGps,enabled=!gpsBusy) { Text(if(gpsBusy) "Получение GPS…" else "Обновить мою GPS-позицию") }
    gpsMessage?.let { Text(it,style=MaterialTheme.typography.bodySmall) }
    if(target==null) { Text("Нет допустимой последней позиции собаки."); return }
    val guidance = searchGuidance(origin,user?.accuracyMeters?.toDouble(),target,now)
    val reading = rememberSearchHeading(guidance.trueBearing!=null)
    val bearing = guidance.trueBearing
    val declination = remember(origin) { origin?.let { GeomagneticField(it.latitude.toFloat(),it.longitude.toFloat(),0f,requireNotNull(it.time).toEpochMilli()).declination.toDouble() } }
    val angle = if(bearing!=null && declination!=null && declination.isFinite() && reading!=null && searchHeadingMillisUntilHidden(reading.elapsedMs, SystemClock.elapsedRealtime()) != null) relativeSearchHeading(bearing,reading.magnetic,declination) else null
    Text(when(target.kind) { SearchTargetKind.FRESH -> "Свежая позиция по данным источника"; SearchTargetKind.LAST_KNOWN -> "Последняя известная позиция · не текущая"; SearchTargetKind.HISTORICAL -> "Историческая точка GPX · не текущая" },style=MaterialTheme.typography.titleMedium)
    Text(searchCoordinateText(target.point))
    Text("Возраст координаты: ${guidance.targetAgeSeconds?.let { "$it с" } ?: "неизвестен"}")
    Text(when(guidance.state) { SearchOriginState.MISSING -> "Нет позиции телефона"; SearchOriginState.STALE -> "GPS телефона устарел — обновите позицию"; SearchOriginState.INACCURATE -> "Недостаточная точность GPS телефона"; SearchOriginState.READY -> "GPS телефона: ±${user?.accuracyMeters?.toInt()} м" })
    guidance.distanceMeters?.let { Text(String.format(Locale.getDefault(),"%.0f м по прямой",it),style=MaterialTheme.typography.headlineSmall) }
    if(bearing!=null) Text(String.format(Locale.getDefault(),"Азимут от истинного севера: %.0f°",round(bearing)%360))
    if(angle!=null) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.Navigation,contentDescription="Направление к записанной точке относительно телефона",modifier=Modifier.size(80.dp).rotate(angle.toFloat()))
            Text("Держите телефон горизонтально. Стрелка к координате, не маршрут.",modifier=Modifier.weight(1f))
        }
    } else Text(if(bearing==null) "Стрелка скрыта: нет надёжного направления." else "Компас недоступен или нет точных показаний. Держите телефон горизонтально вдали от металла.")
    Text("Погрешность ошейника может быть неизвестна. Не подтверждает, что собака находится в этой точке; учитывайте препятствия и рельеф.",style=MaterialTheme.typography.bodySmall)
    var showMap by remember(dogId) { mutableStateOf(false) }
    if((provider.availability as? MapBasemapAvailability.Available)?.offlineCapable==true) {
        TextButton(onClick={showMap=!showMap}) { Text(if(showMap) "Скрыть карту поиска" else "Показать цель на офлайн-карте") }
        if(showMap) {
            val coords=PlaceCoordinates(target.point.latitude,target.point.longitude)
            val initial=remember(dogId) { coords }
            var rendererError by remember(dogId) { mutableStateOf(false) }
            provider.Content(MapViewRequest(points=emptyList(),initialCenter=initial,userPosition=user.takeIf { guidance.state==SearchOriginState.READY },historicalDogs=if(target.kind==SearchTargetKind.HISTORICAL) listOf(MapHistoricalDogPoint(dogId,1,coords)) else emptyList(),liveDogs=if(target.kind!=SearchTargetKind.HISTORICAL) listOf(MapLiveDogPoint(dogId,coords,target.kind==SearchTargetKind.FRESH)) else emptyList()),Modifier.fillMaxWidth().height(240.dp),onRendererError={rendererError=true})
            if(rendererError) Text("Офлайн-карта недоступна",color=MaterialTheme.colorScheme.error)
        }
    }
}
