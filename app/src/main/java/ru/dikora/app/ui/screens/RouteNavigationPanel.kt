package ru.dikora.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import ru.dikora.app.data.GpsFixPolicy
import ru.dikora.app.data.GpsLocationProvider
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.map.*
import java.util.Locale

private data class RouteManualInput(val latitude: String = "", val longitude: String = "")

private fun routeManualInputSaver(routeId: String) = listSaver<RouteManualInput, String>(
    save = { listOf(routeId, it.latitude, it.longitude) },
    restore = { values ->
        if (values.size == 3 && values[0] == routeId && values[1].length <= 32 && values[2].length <= 32)
            RouteManualInput(values[1], values[2]) else null
    }
)

private data class NavigationCalculation(val projection: RouteProjection?, val reference: RoutePositionReference?)

@Composable
internal fun RouteNavigationPanel(route: SavedRoute) {
    var expanded by rememberSaveable(route.id) { mutableStateOf(false) }
    val manualSaver = remember(route.id) { routeManualInputSaver(route.id) }
    var manualInput by rememberSaveable(route.id, stateSaver = manualSaver) { mutableStateOf(RouteManualInput()) }
    // GPS values are display-only and never enter the manual saved-state bundle.
    var gpsInput by remember(route.id) { mutableStateOf<RouteManualInput?>(null) }
    val latitude = (gpsInput ?: manualInput).latitude
    val longitude = (gpsInput ?: manualInput).longitude
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gps = remember(context) { GpsLocationProvider(context) }
    var gpsBusy by remember { mutableStateOf(false) }
    var gpsInfo by remember(route.id) { mutableStateOf<String?>(null) }
    var gpsUncertainty by remember(route.id) { mutableStateOf<Double?>(null) }
    var fixElapsed by remember(route.id) { mutableStateOf<Long?>(null) }
    var fixExpired by remember(route.id) { mutableStateOf(false) }
    LaunchedEffect(expanded, fixElapsed) {
        val elapsed = fixElapsed
        if (!expanded || elapsed == null) return@LaunchedEffect
        // Monotonic time, unaffected by a changed wall clock. Recheck after reopening.
        while (GpsFixPolicy.isFreshRouteFix(elapsed, SystemClock.elapsedRealtimeNanos())) {
            fixExpired = false
            delay(1000L)
        }
        fixExpired = true
    }
    fun clearFix() { gpsInput = null; fixElapsed = null; fixExpired = false; gpsUncertainty = null; gpsInfo = null }
    fun requestFix() {
        if (gpsBusy || !expanded) return
        gpsBusy = true; gpsInfo = "Получение свежего GPS-фикса…"
        // A previous GPS fix is not a fallback for a failed request. Manual coordinates are.
        gpsInput = null
        gpsUncertainty = null; fixElapsed = null; fixExpired = false
        scope.launch {
            try {
                val fix = gps.requestSingleFix()
                gpsInput = RouteManualInput(
                    BigDecimal.valueOf(fix.latitude).toPlainString(),
                    BigDecimal.valueOf(fix.longitude).toPlainString(),
                )
                manualInput = RouteManualInput()
                gpsUncertainty = fix.accuracy.toDouble().takeIf { it.isFinite() && it >= 0.0 }
                fixElapsed = fix.elapsedRealtimeNanos
                gpsInfo = "Разовый GPS-фикс · ${SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(fix.time))} · заявленная точность ±${fix.accuracy.toInt()} м"
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { gpsInfo = e.message ?: "GPS недоступен" }
            finally { gpsBusy = false }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) requestFix()
        else gpsInfo = "Нет разрешения на точную геолокацию; используйте ручной ввод."
    }
    TextButton(enabled = !gpsBusy, onClick = { expanded = !expanded }) { Text(if (expanded) "Скрыть расчёт отклонения" else "Отклонение от маршрута") }
    if (!expanded) return
    val staleFix = fixElapsed?.let { fixExpired || !GpsFixPolicy.isFreshRouteFix(it, SystemClock.elapsedRealtimeNanos()) } == true
    val point = if (staleFix) null else (CoordinateValidator.parse(latitude, longitude) as? CoordinateInputResult.Valid)?.coordinates
    val uncertainty = (gpsUncertainty ?: 5.0).coerceAtMost(1000.0)
    val preciseEnough = (gpsUncertainty ?: 0.0) <= 1000.0
    val routeReference = remember(route.stops, route.returnToStart) {
        RouteReferenceSession(route.stops, route.returnToStart)
    }
    var calculation by remember(point, route.stops, route.returnToStart, uncertainty, preciseEnough) {
        mutableStateOf<NavigationCalculation?>(null)
    }
    LaunchedEffect(point, route.stops, route.returnToStart, uncertainty, preciseEnough) {
        val position = point ?: return@LaunchedEffect
        calculation = withContext(Dispatchers.Default) {
            val checkActive = { ensureActive() }
            val projected = routeProjection(position, route.stops, route.returnToStart, uncertainty, checkActive)
            val reference = if (preciseEnough && projected != null) {
                routeReference.reference(projected, uncertainty, checkActive)
            } else null
            checkActive()
            NavigationCalculation(projected, reference)
        }
    }
    val projection = calculation?.projection
    val deviation = projection?.deviation
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Расстояние до плановой линии", style = MaterialTheme.typography.titleSmall)
        Text("Введите координаты вручную или запросите разовый GPS-фикс. Непрерывного контроля нет.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(enabled = !gpsBusy, onClick = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) requestFix()
            else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }, modifier = Modifier.fillMaxWidth()) { Text(if (gpsBusy) "Получаем координаты…" else "Получить координаты GPS") }
        gpsInfo?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (staleFix) Text("GPS-фикс старше минуты или его время некорректно. Получите новый фикс либо введите обе координаты вручную.", color = MaterialTheme.colorScheme.error)
        if (fixElapsed == null && latitude.isNotBlank() && longitude.isNotBlank()) Text("Ручные координаты · точность не подтверждена.", style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(latitude, { if (it.length <= 32) { manualInput = if (gpsInput != null) RouteManualInput(latitude = it) else manualInput.copy(latitude = it); clearFix() } }, enabled = !gpsBusy, label = { Text("Широта, °") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(longitude, { if (it.length <= 32) { manualInput = if (gpsInput != null) RouteManualInput(longitude = it) else manualInput.copy(longitude = it); clearFix() } }, enabled = !gpsBusy, label = { Text("Долгота, °") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (deviation != null) {
            Text(String.format(Locale.ROOT,"Отклонение: %.0f м · участок %d", deviation.meters, deviation.segmentIndex + 1), style = MaterialTheme.typography.titleMedium)
            Text(String.format(Locale.ROOT,"Ближайшая точка: %.6f, %.6f", deviation.closest.latitude, deviation.closest.longitude))
            val along = projection?.alongMeters
            val remaining = projection?.remainingMeters
            if (along != null && remaining != null && preciseEnough) {
                Text(String.format(Locale.ROOT, "По плановой линии от старта: %.2f км", along / 1000))
                Text(String.format(Locale.ROOT, "По плановой линии до финиша: %.2f км", remaining / 1000))
                calculation?.reference?.let { ref ->
                    LinearProgressIndicator(progress = { ref.fraction.toFloat() }, modifier = Modifier.fillMaxWidth())
                    Text("Положение на плановой линии: ${(ref.fraction * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                    val marker = ref.nextStop
                    val meters = ref.nextStopMeters
                    if (marker != null && meters != null) {
                        Text("Следующая отметка за проекцией: ${marker.title.ifBlank { "Без названия" }}")
                        Text(String.format(Locale.ROOT, "По линии от проекции: %.2f км", meters / 1000))
                    } else Text("За проекцией нет отметок вне полосы неопределённости.", style = MaterialTheme.typography.bodySmall)
                }
            } else Text("Положение по маршруту неоднозначно или точность недостаточна. Уточните координаты.", style = MaterialTheme.typography.bodySmall)
            Text("Проекция на плановую линию не показывает реально пройденный путь.", style = MaterialTheme.typography.bodySmall)
        } else if (point != null && calculation == null) {
            Text("Рассчитываем положение на маршруте…")
        } else if (!staleFix) Text("Для расчёта нужны корректные координаты и полный маршрут.")
        Text("Не учитывает дороги, рельеф и водоёмы. Заявленная точность GPS используется только для оценки неоднозначности; реальная ошибка может быть больше. Не является указанием безопасного пути.", style = MaterialTheme.typography.bodySmall)
    }
}
