package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.map.SavedRoute
import ru.dikora.app.data.map.estimateRouteTiles
import java.text.NumberFormat

@Composable
internal fun RouteTileEstimatePanel(route: SavedRoute) {
    var expanded by rememberSaveable(route.id) { mutableStateOf(false) }
    var maxZoom by rememberSaveable(route.id) { mutableIntStateOf(14) }
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Скрыть оценку тайлов" else "Оценить объём покрытия тайлами") }
    if (!expanded) return
    val estimate = remember(route.stops,maxZoom) { estimateRouteTiles(route.stops,8,maxZoom) }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text("Планирование офлайн-покрытия",style=MaterialTheme.typography.titleSmall)
            Text("Масштабы 8–$maxZoom")
            Slider(value=maxZoom.toFloat(),onValueChange={maxZoom=it.toInt().coerceIn(8,16)},valueRange=8f..16f,steps=7)
            if (estimate == null) Text("Оценка недоступна: проверьте координаты всех остановок. Поддерживаются до 500 остановок и широты Web Mercator.")
            else {
                val format = NumberFormat.getIntegerInstance()
                Text("${format.format(estimate.tileCount)} тайлов",style=MaterialTheme.typography.titleMedium)
                if (estimate.crossesAntimeridian) Text("Границы пересекают 180-й меридиан")
                estimate.tilesByZoom.forEach { (zoom,count) -> Text("z$zoom: ${format.format(count)}",style=MaterialTheme.typography.bodySmall) }
            }
            Text("Только прямоугольник вокруг остановок с запасом 0,02° на каждую сторону. Не подтверждает покрытие маршрута между ними, размер файлов, наличие или право скачивания тайлов. Ничего не загружается. Для Mapsforge объём рассчитывается иначе.",style=MaterialTheme.typography.bodySmall)
        }
    }
}
