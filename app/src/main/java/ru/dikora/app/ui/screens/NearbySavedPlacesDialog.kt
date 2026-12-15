package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.map.OfflineGeodesy
import ru.dikora.app.data.map.nearbySavedPlaces
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import ru.dikora.app.data.map.NearbySavedPlaces

@Composable
internal fun NearbySavedPlacesDialog(origin: PlaceCoordinates, originLabel: String, places: List<PlaceEntry>,
    onDismiss: () -> Unit, onOpen: (PlaceEntry) -> Unit) {
    var radius by remember { mutableStateOf(100.0) }
    var category by remember { mutableStateOf<PlaceCategory?>(null) }
    var query by remember { mutableStateOf("") }
    var favorites by remember { mutableStateOf(false) }
    var categoriesOpen by remember { mutableStateOf(false) }
    // Key the state as well as the coroutine so obsolete results cannot flash
    // under newly selected filters.
    var result by remember(origin, places, radius, category, favorites, query) {
        mutableStateOf<Pair<Boolean, NearbySavedPlaces?>>(false to null)
    }
    LaunchedEffect(origin, places, radius, category, favorites, query) {
        val calculated = withContext(Dispatchers.Default) {
            val context = currentCoroutineContext()
            nearbySavedPlaces(origin, places, category, favorites, radius, query = query,
                checkCancellation = { context.ensureActive() })
        }
        result = true to calculated
    }
    val report = result.second
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Ближайшие сохранённые места") }, text = {
        Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Отсчёт: $originLabel", style = MaterialTheme.typography.titleSmall)
            Text("Расстояние по прямой. Последняя позиция может устареть; расчёт не обновляет GPS и не учитывает дороги или препятствия.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = query, onValueChange = { query = it.take(80) },
                label = { Text("Название, описание, категория") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Радиус: ${radius.toInt()} км")
            Slider(value = radius.toFloat(), onValueChange = { radius = it.toDouble() }, valueRange = 1f..500f)
            FilterChip(selected = favorites, onClick = { favorites = !favorites }, label = { Text("Только избранное") }, leadingIcon = { DalveterAssetIcon(R.drawable.dv_action_star, Modifier.size(18.dp), tint = LocalContentColor.current) })
            TextButton(onClick = { categoriesOpen = !categoriesOpen }) { DalveterAssetIcon(R.drawable.dv_action_filter, Modifier.size(18.dp), tint = LocalContentColor.current); Spacer(Modifier.width(6.dp)); Text(category?.label ?: "Все категории") }
            if (categoriesOpen) {
                TextButton(onClick = { category = null; categoriesOpen = false }) { Text("Все категории") }
                PlaceCategory.entries.forEach { option ->
                    TextButton(onClick = { category = option; categoriesOpen = false }) { Text(option.label) }
                }
            }
            if (!result.first) Text("Расчёт ближайших мест…")
            else if (report == null) Text("Некорректная точка отсчёта.")
            else {
                Text("Найдено: ${report.totalMatches}; исключено некорректных или неоднозначных записей: ${report.excluded}")
                if (report.matches.isEmpty()) Text("В выбранном радиусе нет подходящих сохранённых мест.")
                report.matches.forEach { row ->
                    TextButton(onClick = { onOpen(row.place) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(row.place.name, style = MaterialTheme.typography.titleSmall)
                            val direction = row.leg.bearingDegrees?.let { OfflineGeodesy.cardinalDirection(it) }
                            val distance = String.format(Locale.getDefault(), "%.2f км", row.leg.meters / 1000)
                            Text(if (direction == null) distance else "$distance · $direction")
                        }
                    }
                }
                if (report.totalMatches > report.matches.size) Text("Показано ${report.matches.size} ближайших. Уточните фильтр.")
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } })
}
