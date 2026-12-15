package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import ru.dikora.app.data.map.*
import java.util.Locale

@Composable
internal fun RouteAreaPanel(route: SavedRoute) {
    val explicitClosure = remember(route.stops) { hasExplicitRouteClosure(route.stops) }
    if (!route.returnToStart && !explicitClosure) return
    var result by remember(route.stops, route.returnToStart) { mutableStateOf<RouteAreaResult?>(null) }
    LaunchedEffect(route.stops, route.returnToStart) {
        result = withContext(Dispatchers.Default) { measureRouteArea(route.stops, true) { coroutineContext.ensureActive() } }
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Площадь замкнутого контура", style = MaterialTheme.typography.titleSmall)
            when (val r = result) {
                null -> Text("Расчёт…")
                is RouteAreaResult.Measured -> {
                    Text(String.format(Locale.getDefault(), "%,.0f м² · %,.3f га", r.squareMeters, r.squareMeters / 10_000), style = MaterialTheme.typography.titleMedium)
                    Text(String.format(Locale.getDefault(), "Периметр: %,.2f км", r.perimeterMeters / 1000))
                }
                is RouteAreaResult.Unavailable -> Text(when(r.reason) {
                    RouteAreaResult.Reason.OPEN -> "Контур не замкнут."
                    RouteAreaResult.Reason.POINT_COUNT -> "Нужно 3–500 вершин."
                    RouteAreaResult.Reason.INVALID_POINT -> "Проверьте координаты и идентификаторы остановок."
                    RouteAreaResult.Reason.TOO_LARGE -> "Расстояние между любыми двумя вершинами должно быть не больше 100 км."
                    RouteAreaResult.Reason.DUPLICATE -> "Удалите повторяющиеся вершины."
                    RouteAreaResult.Reason.SELF_INTERSECTION -> "Контур пересекает или перекрывает себя. Измените порядок точек."
                    RouteAreaResult.Reason.DEGENERATE -> "Площадь слишком мала или вершины лежат на одной линии."
                }, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Геометрическая оценка на сфере. Не учитывает рельеф и не определяет юридические границы.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
