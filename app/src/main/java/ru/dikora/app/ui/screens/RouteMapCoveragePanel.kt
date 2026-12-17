package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import ru.dikora.app.data.map.*
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DalveterAssetIcon

/** Reads the app-owned catalog only when the user requests it; never downloads tiles. */
@Composable
internal fun RouteMapCoveragePanel(route: SavedRoute) {
    val context = LocalContext.current.applicationContext
    val catalog = remember(context) { OfflineMapCatalog(context) }
    var expanded by rememberSaveable(route.id) { mutableStateOf(false) }
    var revision by remember(route.id) { mutableStateOf(0) }
    var snapshot by remember(route.id, revision, expanded) { mutableStateOf<OfflineMapCatalogSnapshot?>(null) }
    var error by remember(route.id, revision, expanded) { mutableStateOf(false) }
    var loading by remember(route.id, revision, expanded) { mutableStateOf(expanded) }
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Скрыть покрытие карты" else "Проверить локальную карту") }
    LaunchedEffect(catalog, expanded, revision, route.id) {
        if (expanded) {
            loading = true; snapshot = null; error = false
            try { snapshot = catalog.snapshot() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = true }
            finally { loading = false }
        }
    }
    if (!expanded) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val data = snapshot
        val active = data?.activeMap
        when {
            loading -> Text("Читаем локальный каталог…")
            error -> Text("Локальный каталог недоступен. Проверьте раздел карт.", color = MaterialTheme.colorScheme.error)
            data == null -> Text("Проверка ещё не выполнена")
            active == null && data.requestedActiveMapId != null -> {
                val requested = data.entries.singleOrNull { it.id == data.requestedActiveMapId }
                Text("Карта выбрана, но недоступна", color = MaterialTheme.colorScheme.error)
                requested?.let { Text(it.displayName, style = MaterialTheme.typography.titleSmall) }
                requested?.stateMessage?.takeIf { it.isNotBlank() }?.let { Text(it) }
                Text("Проверьте файл или выберите другую карту в разделе карт.")
            }
            active == null -> Text("Нет активной карты Mapsforge. Выберите её в разделе карт.")
            else -> {
                Text(active.displayName, style = MaterialTheme.typography.titleSmall)
                val coverage = active.coverage
                // Use the same snapshot for the effect key, calculation and rendered labels.
                val stops = route.stops.toList()
                var assessment by remember(stops, route.returnToStart, active.id, coverage) {
                    mutableStateOf<RouteCoverageReport?>(null)
                }
                LaunchedEffect(stops, route.returnToStart, active.id, coverage) {
                    assessment = withContext(Dispatchers.Default) {
                        val ctx = coroutineContext
                        routeCoverageReport(route.copy(stops = stops), coverage) { ctx.ensureActive() }
                    }
                }
                val result = assessment?.stops
                val legs = assessment?.legs
                if (result == null || legs == null) {
                    Text("Вычисляем границы плановой линии…")
                } else {
                    Text("Остановок: ${result.total} · внутри границ: ${result.inside} · вне: ${result.outside} · неизвестно: ${result.unknown}",
                        color = if (result.outside > 0 || result.unknown > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    if (coverage?.valid != true) Text("Нет корректных границ карты в заголовке.")
                    if (legs.total > 0) {
                        HorizontalDivider()
                        Text("Промежуточные точки плановой линии", style = MaterialTheme.typography.titleSmall)
                        Text("Участков: ${legs.total} · выборка внутри: ${legs.sampledInside} · выход за границы: ${legs.sampledOutside} · неизвестно: ${legs.unknown}",
                            color = if (legs.sampledOutside > 0 || legs.unknown > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        val examples = assessment?.examples.orEmpty()
                        if (examples.isNotEmpty()) {
                            Text("Участки, которые стоит проверить", style = MaterialTheme.typography.titleSmall)
                            examples.forEach { issue ->
                                val from = stops[issue.from].title.ifBlank { "Без названия" }
                                val to = stops[issue.to].title.ifBlank { "Без названия" }
                                val reason = when (issue.issue) {
                                    LegIssue.OUTSIDE -> "выходит за границы карты"
                                    LegIssue.MISSING -> "проверь координаты и повторяющиеся точки"
                                    LegIssue.UNCERTAIN -> "недостаточно данных для расчёта"
                                }
                                Text("${issue.from + 1}. $from → ${issue.to + 1}. $to · $reason",
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                            val more = legs.sampledOutside + legs.unknown - examples.size
                            if (more > 0) Text("Осталось проверить участков: $more")
                        }
                        if (stops.size > 500) Text("Расчёт участков доступен для маршрутов до 500 остановок.")
                        if (legs.maxSampleGapMeters > 0) Text("Максимальный шаг выборки: ${String.format(java.util.Locale.getDefault(), "%.1f", legs.maxSampleGapMeters / 1000)} км", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Text("Проверяются остановки и выборочные точки геометрической линии относительно границ из заголовка. Между точками возможны пропуски. Это не проверка наличия тайлов или проходимости.", style = MaterialTheme.typography.bodySmall)
        TextButton(enabled = !loading, onClick = { revision++ }) { DalveterAssetIcon(R.drawable.dv_action_refresh, Modifier.size(18.dp), tint = LocalContentColor.current); Spacer(Modifier.width(4.dp)); Text("Обновить проверку") }
    }
}
