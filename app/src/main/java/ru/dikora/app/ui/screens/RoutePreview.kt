package ru.dikora.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.map.SavedRoute
import ru.dikora.app.data.map.routeSketch

@Composable
fun RoutePreview(route: SavedRoute) {
    val sketch = remember(route.stops, route.returnToStart) { routeSketch(route.stops, route.returnToStart) }
    if (sketch.points.isEmpty()) return
    val color = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.surfaceVariant
    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
        drawRect(background)
        val fitted = sketch.fit(size.width.toDouble(), size.height.toDouble(), 16.dp.toPx().toDouble())
        fun position(id: String): Offset? = fitted.points[id]?.let { Offset(it.x.toFloat(), it.y.toFloat()) }
        fitted.lines.forEach { (from, to) ->
            val a = position(from); val b = position(to)
            if (a != null && b != null) drawLine(color, a, b, strokeWidth = 3.dp.toPx())
        }
        fitted.points.keys.forEach { id -> position(id)?.let { drawCircle(color, 5.dp.toPx(), it) } }
    }
    Text("Схема остановок в общем масштабе · не карта и не навигация. Дальние сегменты могут не отображаться.", style = MaterialTheme.typography.bodySmall)
}
