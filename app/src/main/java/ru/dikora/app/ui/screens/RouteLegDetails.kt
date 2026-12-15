package ru.dikora.app.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import ru.dikora.app.data.core.estimateFieldRouteBudget
import ru.dikora.app.data.core.compareTripToPlan
import ru.dikora.app.data.core.parseFieldDecimal
import ru.dikora.app.data.map.OfflineGeodesy
import ru.dikora.app.data.map.SavedRoute
import ru.dikora.app.data.map.routeLegSummary
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun RouteLegDetails(route: SavedRoute, planMinutes: Int? = null) {
    val summary = remember(route) { routeLegSummary(route) }
    if (summary.legs.isEmpty()) return
    var visible by remember(route.id) { mutableStateOf(0) }
    Text("Участки: ${summary.legs.size} · без координат: ${summary.unknownLegCount}", style = MaterialTheme.typography.bodySmall)
    if (summary.completeMeters == null && summary.knownMeters > 0) {
        Text(String.format(Locale.ROOT, "Известные участки: %.2f км", summary.knownMeters / 1000), style = MaterialTheme.typography.bodySmall)
    }
    TextButton(onClick = { visible = if (visible == 0) 20 else 0 }) {
        Text(if (visible == 0) "Расстояния и азимуты" else "Скрыть участки")
    }
    if (visible > 0) {
        Text("Прямые расстояния и начальный азимут от истинного севера. Не учитываются рельеф, дороги, препятствия и магнитное склонение.", style = MaterialTheme.typography.bodySmall)
        summary.legs.take(visible).forEachIndexed { index, leg ->
            val direct = leg.direct
            val distance = direct?.let { String.format(Locale.ROOT, "%.2f км", it.meters / 1000) } ?: "Расстояние неизвестно"
            val bearing = direct?.bearingDegrees?.let { degrees ->
                "${degrees.roundToInt() % 360}° ${OfflineGeodesy.cardinalDirection(degrees).orEmpty()}"
            } ?: "Азимут неизвестен"
            Text("${index + 1}. ${leg.fromTitle} → ${leg.toTitle}", style = MaterialTheme.typography.labelLarge)
            Text("$distance · $bearing", style = MaterialTheme.typography.bodySmall)
        }
        if (visible < summary.legs.size) TextButton(onClick = { visible += 20 }) { Text("Показать ещё участки") }
    }
    RouteBudgetFields(route.id, summary.completeMeters, planMinutes)
}

@Composable
private fun RouteBudgetFields(routeId: String, meters: Double?, planMinutes: Int?) {
    if (meters == null) {
        Text("Расчёт времени и топлива недоступен: не все точки маршрута подтверждены.", style = MaterialTheme.typography.bodySmall)
        return
    }
    var expanded by rememberSaveable(routeId) { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Скрыть расчёт поездки" else "Расчёт времени и топлива") }
    if (!expanded) return
    var multiplier by rememberSaveable(routeId) { mutableStateOf("1") }
    var speed by rememberSaveable(routeId) { mutableStateOf("") }
    var breaks by rememberSaveable(routeId) { mutableStateOf("0") }
    var consumption by rememberSaveable(routeId) { mutableStateOf("") }
    var reserve by rememberSaveable(routeId) { mutableStateOf("0") }
    FieldNumericInput(multiplier, { multiplier = it }, "Множитель длины (1–10)")
    FieldNumericInput(speed, { speed = it }, "Средняя скорость движения, км/ч")
    FieldNumericInput(breaks, { breaks = it }, "Остановки, мин")
    FieldNumericInput(consumption, { consumption = it }, "Расход, л/100 км (необязательно)")
    FieldNumericInput(reserve, { reserve = it }, "Запас топлива, %")
    val m = parseFieldDecimal(multiplier); val v = parseFieldDecimal(speed); val b = breaks.toIntOrNull()
    val c = parseFieldDecimal(consumption); val r = reserve.toIntOrNull()
    val result = if (m != null && v != null && b != null && r != null && (consumption.isBlank() || c != null))
        estimateFieldRouteBudget(meters, m, v, b, c, r) else null
    if (result != null) {
        Text("Расчётный путь: ${result.estimatedKm.toPlainString()} км", style = MaterialTheme.typography.titleSmall)
        Text("Время со стоянками: ${result.travel.totalMinutes / 60} ч ${result.travel.totalMinutes % 60} мин")
        compareTripToPlan(result.travel, planMinutes)?.let { comparison ->
            val label = when {
                comparison.overrunMinutes > 0 -> "Расчёт превышает длительность плана на ${comparison.overrunMinutes} мин"
                comparison.remainingMinutes > 0 -> "До длительности плана остаётся ${comparison.remainingMinutes} мин"
                else -> "Расчёт совпадает с длительностью плана"
            }
            Text(label, color = if (comparison.overrunMinutes > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        }
        result.fuel?.let { Text("Топливо с резервом: ${it.withReserveLiters.toPlainString()} л") }
    } else Text("Проверьте значения: расчётный путь до 10 000 км, скорость 0,01–300 км/ч, резерв 0–100%.", style = MaterialTheme.typography.bodySmall)
    Text("Множитель задаёте вы. Длина не является измеренной дорожной дистанцией, расчёт не прогнозирует время прибытия и не изменяет маршрут.", style = MaterialTheme.typography.bodySmall)
}
