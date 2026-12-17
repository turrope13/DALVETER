package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Place
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import ru.dikora.app.ui.theme.DikoraTokens
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.data.map.SavedRoute
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.search.filterSavedRoutes
import ru.dikora.app.data.search.routePickerPage
import ru.dikora.app.data.search.GLOBAL_SEARCH_QUERY_LIMIT
import java.util.Locale

@Composable
fun PlanRoutePanel(planId: String, editable: Boolean = false, planMinutes: Int? = null) {
    key(planId) { PlanRoutePanelContent(planId, editable, planMinutes) }
}

@Composable
private fun PlanRoutePanelContent(planId: String, editable: Boolean, planMinutes: Int?) {
    val context = LocalContext.current
    val store = remember(context) { RouteStore(context) }
    val plannerStorage = remember(context) { SharedPreferencesPlannerStorage(context) }
    val scope = rememberCoroutineScope()
    var routes by remember(planId) { mutableStateOf<List<SavedRoute>?>(null) }
    var linkedId by remember(planId) { mutableStateOf<String?>(null) }
    var error by remember(planId) { mutableStateOf<String?>(null) }
    var busy by remember(planId) { mutableStateOf(false) }
    var choosing by remember(planId) { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var pageIndex by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(store, planId, refresh) {
        busy = true
        error = null
        try {
            val result = withContext(Dispatchers.IO) { store.loadForPlan(planId).getOrThrow() }
            routes = result.routes
            linkedId = result.linkedRouteId
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) {
            routes = null; linkedId = null
            error = e.message ?: "Ошибка чтения маршрутов"
        } finally { busy = false }
    }
    fun select(id: String?) {
        if (busy) return
        val expected = linkedId
        busy = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { store.changePlanLinkForExistingPlan(plannerStorage, planId, expected, id).getOrThrow() }
                routes = result.routes
                linkedId = result.linkedRouteId; choosing = false; error = null
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                val message = e.message ?: "Ошибка сохранения связи"
                val fresh = withContext(Dispatchers.IO) { store.loadForPlan(planId) }.getOrNull()
                routes = fresh?.routes
                linkedId = fresh?.linkedRouteId
                error = message
            }
            finally { busy = false }
        }
    }
    Card(Modifier.fillMaxWidth(), shape = DikoraTokens.cardRadiusLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Маршрут выезда", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            val route = remember(routes, linkedId) { routes?.singleOrNull { it.id == linkedId } }
            when {
                routes == null -> Text(if (error == null) "Загрузка…" else "Маршруты недоступны")
                linkedId == null -> Text("Маршрут не выбран")
                route == null -> Text("Связанный маршрут отсутствует", color = MaterialTheme.colorScheme.error)
                else -> {
                    Text(route.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    val meters = remember(route) { route.geometry().completeMeters }
                    Text("${route.stops.size} остановок · " + (meters?.let { String.format(Locale.ROOT,"%.2f км по прямой",it/1000) } ?: "Длина не подтверждена"))
                    RoutePreview(route)
                    RouteAreaPanel(route)
                    key(route.id) {
                        RouteLegDetails(route, planMinutes)
                        RouteMapCoveragePanel(route)
                        RouteTileEstimatePanel(route)
                        RouteNavigationPanel(route)
                        var shown by rememberSaveable(route.id) { mutableStateOf(10) }
                        route.stops.take(shown).forEachIndexed { index, stop -> Text("${index+1}. ${stop.title}") }
                        if (shown < route.stops.size) TextButton(onClick = { shown += 20 }) { Text("Показать ещё остановки (${route.stops.size - shown})") }
                        if (shown > 10) TextButton(onClick = { shown = 10 }) { Text("Свернуть список") }
                    }
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            TextButton(enabled = !busy, onClick = { refresh++ }) { Text("Обновить маршруты") }
            if (editable && routes != null) {
                OutlinedButton(enabled = !busy, onClick = { choosing = !choosing }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (choosing) "Скрыть маршруты" else if (linkedId == null) "Выбрать маршрут" else "Изменить маршрут")
                }
                if (choosing) {
                    if (routes.orEmpty().isEmpty()) Text("Сохранённых маршрутов пока нет", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = query, onValueChange = { query = it.take(GLOBAL_SEARCH_QUERY_LIMIT); pageIndex = 0 },
                        label = { Text("Название или остановка") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(), enabled = !busy)
                    val inputRoutes = routes.orEmpty()
                    var filtered by remember(inputRoutes, query) { mutableStateOf<List<SavedRoute>?>(null) }
                    LaunchedEffect(inputRoutes, query) {
                        val source = inputRoutes
                        val text = query
                        filtered = withContext(Dispatchers.Default) {
                            val active = currentCoroutineContext()
                            filterSavedRoutes(source, text) { active.ensureActive() }
                        }
                    }
                    if (filtered == null) Text("Поиск…", style = MaterialTheme.typography.bodySmall)
                    val page = remember(filtered, pageIndex) { routePickerPage(filtered.orEmpty(), pageIndex) }
                    if (filtered != null) Text("Найдено: ${page.total}", style = MaterialTheme.typography.bodySmall)
                    if (filtered?.isEmpty() == true && routes.orEmpty().isNotEmpty()) Text("Нет совпадений")
                    page.routes.forEach { item ->
                        val selected = item.id == linkedId
                        TextButton(enabled = !busy && !selected, onClick = { select(item.id) }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${item.stops.size} остановок" + (if (selected) " · выбран" else ""), style = MaterialTheme.typography.bodySmall)
                                }
                                if (selected) ru.dikora.app.ui.theme.DalveterAssetIcon(ru.dikora.app.R.drawable.dv_action_check)
                            }
                        }
                    }
                    if (page.pages > 1) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { pageIndex = page.index - 1 }, enabled = !busy && page.index > 0) { Text("Назад") }
                        Text("${page.index + 1} / ${page.pages}", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { pageIndex = page.index + 1 }, enabled = !busy && page.index + 1 < page.pages) { Text("Далее") }
                    }
                }
                if (linkedId != null) TextButton(enabled = !busy, onClick = { select(null) }) { Text("Убрать связь") }
            }
        }
    }
}
