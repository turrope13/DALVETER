package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.font.FontWeight
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.R
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.map.*
import ru.dikora.app.data.search.filterSavedRoutes
import ru.dikora.app.data.search.resolveSavedRoute
import ru.dikora.app.data.search.GLOBAL_SEARCH_QUERY_LIMIT
import java.util.UUID
import java.util.Locale

@Composable
fun RouteStudioDialog(places: List<PlaceEntry>, startNew: Boolean = false,
    initialRouteId: String? = null, placesWarning: String? = null, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { RouteStore(context) }
    val scope = rememberCoroutineScope()
    var routes by remember { mutableStateOf<List<SavedRoute>?>(null) }
    var draft by remember { mutableStateOf<SavedRoute?>(null) }
    var editBaseline by remember { mutableStateOf<SavedRoute?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SavedRoute?>(null) }
    var placeQuery by remember { mutableStateOf("") }
    var routeQuery by remember { mutableStateOf("") }
    var routeFileActions by rememberSaveable { mutableStateOf(false) }
    var routePage by remember { mutableIntStateOf(0) }
    val pageSize = 30
    val filteredRoutes = remember(routes, routeQuery) { filterSavedRoutes(routes.orEmpty(), routeQuery) }
    val lastPage = ((filteredRoutes.size - 1).coerceAtLeast(0)) / pageSize
    val page = routePage.coerceIn(0, lastPage)
    LaunchedEffect(lastPage) { routePage = routePage.coerceIn(0, lastPage) }
    val visibleRoutes = remember(filteredRoutes, page) { filteredRoutes.drop(page * pageSize).take(pageSize) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    var pendingLinkedJson by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val exportPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val linked = pendingLinkedJson
        pendingLinkedJson = null
        if (uri != null && linked != null) {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val snapshot = if (linked) store.exportSnapshot() else store.exportRouteTransferSnapshot()
                        val bytes = snapshot.getOrThrow().toString().toByteArray(Charsets.UTF_8)
                        require(bytes.size <= 4 * 1024 * 1024) { "Снимок превышает лимит импорта 4 МБ" }
                        val output = context.contentResolver.openOutputStream(uri, "wt")
                            ?: throw IllegalStateException("Не удалось открыть файл для записи")
                        output.use { it.write(bytes); it.flush() }
                        val operationContext = currentCoroutineContext()
                        val observed = context.contentResolver.openInputStream(uri)?.use {
                            readRouteDocument(it) { operationContext.ensureActive() }
                        } ?: error("Не удалось открыть записанный файл для проверки")
                        check(observed.contentEquals(bytes)) { "Контрольное чтение не подтвердило экспорт." }
                    }
                    exportMessage = if (linked) "Диагностический JSON записан и проверен. Связи экспедиций не импортируются."
                    else "JSON для переноса записан и проверен. Связи экспедиций в файл не включены."
                    error = null
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { error = e.message ?: "Ошибка экспорта"; exportMessage = null }
                finally { busy = false }
            }
        } else {
            busy = false
            if (uri != null) error = "Тип экспорта не удалось восстановить. Повторите выбор файла."
        }
    }
    fun launchRouteJsonExport(includePlanLinks: Boolean) {
        exportMessage = null
        error = null
        pendingLinkedJson = includePlanLinks
        busy = true
        try {
            exportPicker.launch(if (includePlanLinks) "dalveter-routes-diagnostics.json" else "dalveter-routes.json")
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            pendingLinkedJson = null; busy = false; throw cancelled
        } catch (_: Exception) {
            pendingLinkedJson = null; busy = false; error = "Не удалось открыть выбор файла JSON"
        }
    }
    // Export only an explicitly selected saved route; never modify the local library.
    var pendingGpx by remember { mutableStateOf<ByteArray?>(null) }
    val gpxPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/gpx+xml")
    ) { uri ->
        val bytes = pendingGpx
        pendingGpx = null
        if (uri != null && bytes != null) {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri, "wt") ?: error("Не удалось открыть GPX для записи")
                        output.use { it.write(bytes); it.flush() }
                        val operationContext = currentCoroutineContext()
                        val observed = context.contentResolver.openInputStream(uri)?.use {
                            readRouteDocument(it) { operationContext.ensureActive() }
                        } ?: error("Не удалось открыть GPX для контрольного чтения")
                        check(observed.contentEquals(bytes)) { "Контрольное чтение GPX не подтвердило экспорт" }
                    }
                    exportMessage = "GPX сохранён и проверен контрольным чтением"
                    error = null
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { error = e.message ?: "Ошибка экспорта GPX"; exportMessage = null }
                finally { busy = false }
            }
        } else {
            busy = false
            if (uri != null) error = "Данные экспорта потеряны. Повторите экспорт маршрута."
        }
    }
    var importSnapshot by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var importPreview by remember { mutableStateOf<RouteImportPreview?>(null) }
    val importPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val snapshot = withContext(Dispatchers.IO) {
                        val operationContext = currentCoroutineContext()
                        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                            readRouteDocument(input) { operationContext.ensureActive() }
                        } ?: throw IllegalStateException("Не удалось открыть файл")
                        decodeRouteImportSnapshot(bytes) { operationContext.ensureActive() }
                    }
                    importPreview = withContext(Dispatchers.IO) { store.previewImport(snapshot).getOrThrow() }
                    importSnapshot = snapshot
                    error = null
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { error = e.message ?: "Ошибка импорта" }
                finally { busy = false }
            }
        }
    }
    var routeDocumentNotice by remember { mutableStateOf<String?>(null) }
    val gpxImportPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val imported = withContext(Dispatchers.IO) {
                        val operationContext = currentCoroutineContext()
                        val bytes = context.contentResolver.openInputStream(uri)?.use {
                            readRouteDocument(it) { operationContext.ensureActive() }
                        } ?: error("Не удалось открыть GPX")
                        decodeRouteGpx(bytes) { operationContext.ensureActive() }
                    }
                    editBaseline = null
                    draft = SavedRoute(UUID.randomUUID().toString(), imported.title,
                        imported.points.map { RouteStop(UUID.randomUUID().toString(), it.title, it.coordinates) }, imported.returnToStart)
                    routeDocumentNotice = if (imported.fromTrack) "Трек преобразован в плановые точки. Время, высота и другие метаданные не перенесены."
                        else "Импортированы названия и координаты. Прочие метаданные GPX не перенесены."
                    error = null; exportMessage = null
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { error = e.message ?: "Ошибка чтения GPX" }
                finally { busy = false }
            }
        }
    }
    val kmlImportPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val imported = withContext(Dispatchers.IO) {
                        val operationContext = currentCoroutineContext()
                        val bytes = context.contentResolver.openInputStream(uri)?.use {
                            readRouteDocument(it) { operationContext.ensureActive() }
                        } ?: error("Не удалось открыть KML")
                        decodeRouteKml(bytes) { operationContext.ensureActive() }
                    }
                    editBaseline = null
                    draft = SavedRoute(UUID.randomUUID().toString(), imported.title,
                        imported.points.mapIndexed { index, point ->
                            RouteStop(UUID.randomUUID().toString(), "Точка ${index + 1}", point)
                        }, false)
                    routeDocumentNotice = "Из линии KML перенесены координаты в исходном порядке, без высот и иных метаданных."
                    error = null; exportMessage = null
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { error = e.message ?: "Ошибка чтения KML" }
                finally { busy = false }
            }
        }
    }
    LaunchedEffect(store, initialRouteId) {
        withContext(Dispatchers.IO) { store.load() }.fold({ loaded ->
            routes = loaded
            if (initialRouteId != null) {
                val selected = resolveSavedRoute(loaded, initialRouteId)
                editBaseline = selected
                draft = selected
                if (selected == null) error = "Маршрут больше не найден или его ID неоднозначен. Выбери актуальную запись."
            } else if (startNew) {
                editBaseline = null
                draft = SavedRoute(UUID.randomUUID().toString(), "", emptyList())
            }
        }, { error = it.message ?: "Ошибка чтения" })
    }
    AlertDialog(onDismissRequest = { if (!busy) onDismiss() }, title = { Column { Text("DALVETER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary); RouteDialogTitle(if (draft == null) "Маршруты" else "Редактор маршрута", bold = true) } }, text = {
        Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            error?.let { RouteDialogFeedback(it, isError = true) }
            exportMessage?.let { Text(it) }
            val current = draft
            if (current != null) placesWarning?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            if (current == null) {
                if (routes == null && error == null) CircularProgressIndicator()
                routes?.let { saved ->
                    Text("Сохранённые маршруты · ${saved.size}", style = MaterialTheme.typography.labelLarge)
                    if (saved.isEmpty()) Text("Создайте первый маршрут из сохранённых или ручных точек.", style = MaterialTheme.typography.bodyMedium)
                }
                Button(onClick = { editBaseline = null; draft = SavedRoute(UUID.randomUUID().toString(), "", emptyList()); error = null }, enabled = routes != null && !busy, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)) { DalveterAssetIcon(R.drawable.dv_action_add, Modifier.size(18.dp), tint = LocalContentColor.current); Spacer(Modifier.width(4.dp)); Text("Новый маршрут") }
                if (routes != null && routes.orEmpty().isNotEmpty()) {
                    OutlinedTextField(value = routeQuery,
                        onValueChange = { routeQuery = it.take(GLOBAL_SEARCH_QUERY_LIMIT); routePage = 0 },
                        label = { Text("Поиск по маршрутам и остановкам") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Text("Найдено: ${filteredRoutes.size} из ${routes.orEmpty().size}", style = MaterialTheme.typography.bodySmall)
                    if (filteredRoutes.isEmpty()) Text("Совпадений нет. Измени запрос.")
                    if (lastPage > 0) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { routePage = page - 1 }, enabled = page > 0) { Text("Назад") }
                        Text("${page + 1} / ${lastPage + 1}", modifier = Modifier.padding(top = 12.dp))
                        TextButton(onClick = { routePage = page + 1 }, enabled = page < lastPage) { Text("Далее") }
                    }
                }
                visibleRoutes.forEach { route ->
                    val completeMeters = remember(route) { route.geometry().completeMeters }
                    Card(modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.cardRadius,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(route.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${route.stops.size} остановок · " + (completeMeters?.let {
                                String.format(Locale.ROOT, "%.2f км по прямой", it / 1000)
                            } ?: "Длина не подтверждена"), style = MaterialTheme.typography.bodySmall)
                            Row {
                                TextButton(onClick = { editBaseline = route; draft = route; error = null }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Открыть") }
                                TextButton(onClick = { pendingDelete = route }, enabled = !busy) { Text("Удалить") }
                            }
                            OutlinedButton(enabled = !busy && completeMeters != null, onClick = {
                                exportMessage = null
                                busy = true
                                scope.launch {
                                    try {
                                        pendingGpx = withContext(Dispatchers.Default) { encodeRouteGpx(route.title, route.stops, route.returnToStart) }
                                        gpxPicker.launch("dalveter-route.gpx")
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        pendingGpx = null; busy = false; throw e
                                    } catch (e: Exception) {
                                        pendingGpx = null; busy = false; error = e.message ?: "Не удалось подготовить GPX"
                                    }
                                }
                            }, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)) { Text("Экспорт GPX") }
                            Text("GPX содержит плановые точки и их координаты, не запись трека.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                TextButton(onClick = { routeFileActions = !routeFileActions },
                    modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)) {
                    Text(if (routeFileActions) "Скрыть действия с файлами" else "Действия с файлами")
                }
                if (routeFileActions) {
                    OutlinedButton(onClick = { launchRouteJsonExport(false) }, enabled = !busy && routes != null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)) {
                        DalveterAssetIcon(R.drawable.dv_action_download, Modifier.size(18.dp), tint = LocalContentColor.current)
                        Spacer(Modifier.width(4.dp))
                        Text("Экспорт JSON для переноса")
                    }
                    Text("Маршруты и остановки без связей с экспедициями. Связи на этом устройстве сохраняются.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { launchRouteJsonExport(true) }, enabled = !busy && routes != null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)) { Text("Диагностический JSON со связями") }
                    OutlinedButton(onClick = { importPicker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, enabled = !busy && routes != null) { DalveterAssetIcon(R.drawable.dv_action_upload, Modifier.size(18.dp), tint = LocalContentColor.current); Spacer(Modifier.width(4.dp)); Text("Проверить JSON маршрутов") }
                    OutlinedButton(onClick = { routeDocumentNotice = null; gpxImportPicker.launch(arrayOf("application/gpx+xml", "application/xml", "text/xml", "application/octet-stream", "text/plain")) }, enabled = !busy && routes != null, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)) { DalveterAssetIcon(R.drawable.dv_action_upload, Modifier.size(18.dp), tint = LocalContentColor.current); Spacer(Modifier.width(4.dp)); Text("Импорт GPX") }
                    Text("Один маршрут или трек с одним сегментом, GPX 1.1. Сначала просмотр, затем сохранение.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = {
                        routeDocumentNotice = null
                        kmlImportPicker.launch(arrayOf("application/vnd.google-earth.kml+xml", "application/xml", "text/xml", "application/octet-stream", "text/plain"))
                    }, enabled = !busy && routes != null, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)) {
                        DalveterAssetIcon(R.drawable.dv_action_upload, Modifier.size(18.dp), tint = LocalContentColor.current)
                        Spacer(Modifier.width(4.dp))
                        Text("Импорт KML")
                    }
                    Text("KML 2.2: одна линия без других объектов и внешних ресурсов. KMZ не поддерживается.", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                OutlinedTextField(current.title, { draft = current.copy(title = it) }, label = { Text("Название") }, enabled = !busy, modifier = Modifier.fillMaxWidth())
                Row { Checkbox(current.returnToStart, { draft = current.copy(returnToStart = it) }, enabled = !busy); Text("Вернуться к старту", Modifier.padding(top = 12.dp)) }
                routeDocumentNotice?.let { RouteDialogFeedback(it + " Данные не сохранены до нажатия «Сохранить».") }
                RoutePreview(current)
                val geometry = current.geometry()
                Surface(shape = DikoraTokens.cardRadius, color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Геометрия маршрута", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(geometry.completeMeters?.let { String.format(Locale.ROOT, "%.2f км по прямой", it / 1000) } ?: "Полная длина пока неизвестна", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("${current.stops.size} остановок · приближённая длина по сфере, без оценки времени или проходимости", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                RouteAreaPanel(current)
                RouteLegDetails(current)
                key(current.id) {
                    RouteMapCoveragePanel(current)
                    RouteTileEstimatePanel(current)
                    RouteNavigationPanel(current)
                }
                if (editBaseline != null) {
                    TextButton(enabled = !busy, onClick = {
                        editBaseline = null
                        draft = current.copy(id = UUID.randomUUID().toString())
                        error = null
                    }) { Text("Сохранить как отдельный маршрут") }
                }
                TextButton(enabled = !busy && current.stops.size >= 2, onClick = { draft = reverseRoute(current) }) { Text("Развернуть маршрут") }
                current.stops.forEachIndexed { index, stop ->
                    Text("${index + 1}. ${stop.title}")
                    Row {
                        TextButton(enabled = !busy && index > 0, onClick = { draft = current.copy(stops = current.stops.toMutableList().apply { add(index-1, removeAt(index)) }) }) { DalveterAssetIcon(R.drawable.dv_action_chevron_up, Modifier.size(18.dp), tint = LocalContentColor.current); Spacer(Modifier.width(4.dp)); Text("Выше") }
                        TextButton(enabled = !busy && index < current.stops.lastIndex, onClick = { draft = current.copy(stops = current.stops.toMutableList().apply { add(index+1, removeAt(index)) }) }) { DalveterAssetIcon(R.drawable.dv_action_chevron_down, Modifier.size(18.dp), tint = LocalContentColor.current); Spacer(Modifier.width(4.dp)); Text("Ниже") }
                        TextButton(enabled = !busy, onClick = { draft = current.copy(stops = current.stops.filterNot { it.id == stop.id }) }) { DalveterAssetIcon(R.drawable.dv_action_trash, Modifier.size(18.dp), tint = LocalContentColor.current); Spacer(Modifier.width(4.dp)); Text("Убрать") }
                    }
                }
                HorizontalDivider()
                Text("Добавить точку вручную", style = MaterialTheme.typography.titleSmall)
                ManualRouteStopEditor(enabled = !busy && current.stops.size < 500) { title, coordinates ->
                    draft = current.copy(stops = current.stops + RouteStop(UUID.randomUUID().toString(), title, coordinates))
                }
                Text("Добавить сохранённое место")
                OutlinedTextField(placeQuery, { placeQuery = it }, label = { Text("Поиск места") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                places.filter { it.name.contains(placeQuery.trim(), ignoreCase = true) }.take(50).forEach { place ->
                    TextButton(enabled = !busy && current.stops.size < 500, onClick = {
                        val lat = place.latitude
                        val lon = place.longitude
                        val point = if (lat != null && lon != null) PlaceCoordinates(lat,lon) else null
                        draft = current.copy(stops = current.stops + RouteStop(UUID.randomUUID().toString(), place.name, point))
                    }) { Text(place.name) }
                }
            }
        }
    }, confirmButton = {
        val current = draft
        if (current != null) Button(enabled = !busy && current.title.isNotBlank() && current.stops.size >= 2, onClick = {
            val baseline = editBaseline
            busy = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) { store.saveIfUnchanged(current, baseline).getOrThrow(); store.load().getOrThrow() }
                    routes = result; draft = null; editBaseline = null; routeDocumentNotice = null; error = null
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { error = e.message ?: "Ошибка сохранения" }
                finally { busy = false }
            }
        }) { Text("Сохранить") }
    }, dismissButton = { TextButton(enabled = !busy, onClick = { if (draft != null) { draft = null; editBaseline = null; routeDocumentNotice = null; error = null; scope.launch {
        withContext(Dispatchers.IO) { store.load() }.fold({ routes = it }, { error = it.message ?: "Ошибка чтения" })
    } } else onDismiss() }) { Text(if (draft != null) "Отмена" else "Закрыть") } })
    importPreview?.let { preview ->
        AlertDialog(onDismissRequest = { if (!busy) { importPreview = null; importSnapshot = null } },
            title = { RouteDialogTitle("Предварительный анализ") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Новые: ${preview.newRoutes}")
                Text("Идентичные: ${preview.identicalRoutes}")
                Text("Конфликты маршрутов: ${preview.conflictingRouteIds.size}")
                Text("Отсутствующие маршруты связей: ${preview.danglingPlanIds.size}")
                Text("Конфликты связей: ${preview.conflictingPlanIds.size}")
                Text("До подтверждения локальные данные не изменены.")
                if ((importSnapshot?.getJSONObject("planLinks")?.length() ?: 0) > 0) Text("Импорт связей экспедиций пока недоступен. Этот файл можно только проверить.")
            } },
            confirmButton = {
                val snapshot = importSnapshot
                val canImport = snapshot != null && snapshot.getJSONObject("planLinks").length() == 0 &&
                    preview.conflictingRouteIds.isEmpty() && preview.danglingPlanIds.isEmpty() &&
                    preview.conflictingPlanIds.isEmpty() && preview.newRoutes > 0
                Button(enabled = !busy && canImport, onClick = {
                    val selected = snapshot ?: return@Button
                    busy = true
                    scope.launch {
                        try {
                            routes = withContext(Dispatchers.IO) {
                                store.mergeImport(selected, emptySet()).getOrThrow()
                                store.load().getOrThrow()
                            }
                            importPreview = null; importSnapshot = null; error = null
                            exportMessage = "Маршруты импортированы"
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { error = e.message ?: "Ошибка импорта"; importPreview = null; importSnapshot = null }
                        finally { busy = false }
                    }
                }) { Text("Добавить маршруты") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { importPreview = null; importSnapshot = null }) { Text("Закрыть") } })
    }
    pendingDelete?.let { route ->
        AlertDialog(onDismissRequest = { if (!busy) pendingDelete = null }, title = { Text("Удалить маршрут?") },
            text = { Text(route.title + " · сохранённые места MAP не удаляются. Если маршрут связан с планами, сначала убери связи в планировщике.") },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        routes = withContext(Dispatchers.IO) { store.deleteIfUnchanged(route).getOrThrow(); store.load().getOrThrow() }
                        pendingDelete = null; error = null
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) {
                        error = e.message ?: "Ошибка удаления"; pendingDelete = null
                        withContext(Dispatchers.IO) { store.load() }.onSuccess { routes = it }
                    }
                    finally { busy = false }
                }
            }) { Text("Удалить") } },
            dismissButton = { TextButton(enabled = !busy, onClick = { pendingDelete = null }) { Text("Отмена") } })
    }
}

@Composable
private fun ManualRouteStopEditor(enabled: Boolean, onAdd: (String, PlaceCoordinates) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf("") }
    var longitude by remember { mutableStateOf("") }
    val parsed = remember(latitude, longitude) { CoordinateValidator.parse(latitude, longitude) }
    val point = (parsed as? CoordinateInputResult.Valid)?.coordinates
    TextButton(onClick = { expanded = !expanded }, enabled = enabled) {
        Text(if (expanded) "Скрыть ввод координат" else "Ввести координаты")
    }
    if (expanded) {
        OutlinedTextField(title, { title = it.take(200) }, label = { Text("Название точки") }, enabled = enabled, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(latitude, { latitude = it.take(40) }, label = { Text("Широта") }, singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(longitude, { longitude = it.take(40) }, label = { Text("Долгота") }, singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth())
        if (parsed is CoordinateInputResult.Invalid) Text(parsed.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        OutlinedButton(enabled = enabled && title.isNotBlank() && point != null, onClick = {
            if (point != null) {
                onAdd(title.trim(), point)
                title = ""; latitude = ""; longitude = ""; expanded = false
            }
        }) { Text("Добавить точку") }
    }
}

@Composable
internal fun RouteDialogTitle(text: String, bold: Boolean = false) {
    Text(text, modifier = Modifier.semantics { heading() }, fontWeight = if (bold) FontWeight.Bold else null)
}

@Composable
internal fun RouteDialogFeedback(text: String, isError: Boolean = false) {
    val status = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    if (isError) {
        Text(text, modifier = status, color = MaterialTheme.colorScheme.error)
    } else {
        Text(text, modifier = status, style = MaterialTheme.typography.bodySmall)
    }
}
