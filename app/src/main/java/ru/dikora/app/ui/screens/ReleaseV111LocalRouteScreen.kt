package ru.dikora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.data.map.RouteStop
import ru.dikora.app.data.map.SavedRoute
import ru.dikora.app.ui.theme.DalveterEditorialCard
import ru.dikora.app.ui.theme.DalveterSpacing
import java.util.UUID

private const val UNCERTAIN_ROUTE = "Сохранение не подтверждено. Запись могла измениться. Проверьте список перед новой записью."
private const val ROUTE_NOT_STARTED = "Не сохранено. Запись не начата. Проверьте список и повторите вручную."
private const val ROUTE_CONFIRMED = "Сохранено."
private const val ROUTE_GUIDANCE = "Список точек для подготовки. Не для навигации."

/** A single local write survives screen/Activity recreation in this process. No draft replay.
 * No document/provider handles and no route data retained after the write finishes.
 * A process restart can only re-read stored routes, not certify an earlier write. */
internal class LocalRouteWriter {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val writing = mutableStateOf(false)
    val busy: State<Boolean> get() = writing
    private val message = mutableStateOf<String?>(null)
    val notice: State<String?> get() = message
    private val completed = mutableLongStateOf(0L)
    val generation: State<Long> get() = completed

    // Called only on the UI thread, before launch. The store serializes other writers.
    fun start(store: RouteStore, candidate: SavedRoute, baseline: SavedRoute?): Boolean {
        if (writing.value) return false
        writing.value = true
        message.value = UNCERTAIN_ROUTE
        scope.launch {
            try {
                val receipt = withContext(Dispatchers.IO) {
                    var claimed = false
                    val operation = RouteOperation()
                    val saved = store.saveIfUnchanged(candidate, baseline) {
                        operation.claimWrite()
                        claimed = true
                    }
                    val observed = store.load()
                    when {
                        saved.isSuccess && observed.getOrNull()?.singleOrNull { it.id == candidate.id } == candidate -> ROUTE_CONFIRMED
                        claimed -> UNCERTAIN_ROUTE
                        else -> ROUTE_NOT_STARTED
                    }
                }
                message.value = receipt
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Unexpected interruption never becomes a success.
                message.value = UNCERTAIN_ROUTE
            } finally {
                completed.longValue++
                writing.value = false
            }
        }
        return true
    }
}

internal val processLocalRouteWriter = LocalRouteWriter()
private data class LocalRouteDraft(val id: String, val baseline: SavedRoute?)
private fun validRouteText(value: String) = value.isNotBlank() && value.length <= 120 && value.none { it.isISOControl() }
// An append must not normalize/truncate an unchanged legacy title.
private fun validRouteTitle(value: String, baseline: SavedRoute?) = value == baseline?.title || validRouteText(value)

@Composable
internal fun ReleaseV111LocalRouteScreen(
    store: RouteStore,
    writer: LocalRouteWriter,
    navigationLock: State<Boolean>,
    onBack: () -> Unit,
) {
    var snapshot by remember { mutableStateOf<List<SavedRoute>?>(null) }
    var reading by remember { mutableStateOf(true) }
    var readFailed by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf<LocalRouteDraft?>(null) }
    var submitted by remember { mutableStateOf<LocalRouteDraft?>(null) }
    var title by remember { mutableStateOf("") }
    var stopName by remember { mutableStateOf("") }
    var stops by remember { mutableStateOf<List<RouteStop>>(emptyList()) }
    val busy = writer.busy.value
    val locked = navigationLock.value

    // Re-enter/recreate -> actual data only. No cached empty library on parse failure.
    LaunchedEffect(store, busy, writer.generation.value, refresh) {
        if (!busy) {
            reading = true
            val loaded = withContext(Dispatchers.IO) { store.load() }
            snapshot = loaded.getOrNull()
            readFailed = loaded.isFailure
            reading = false
            if (submitted != null) {
                draft = null
                submitted = null
            }
        }
    }

    fun open(item: SavedRoute?) {
        if (navigationLock.value || reading || snapshot == null || draft != null) return
        if (item != null && snapshot?.singleOrNull { it.id == item.id } != item) return
        draft = LocalRouteDraft(item?.id ?: UUID.randomUUID().toString(), item)
        title = item?.title.orEmpty()
        stopName = ""
        stops = item?.stops.orEmpty().toList()
    }
    fun back() {
        if (navigationLock.value || submitted != null) return
        if (draft != null) draft = null else onBack()
    }
    BackHandler { back() }

    fun append(owner: LocalRouteDraft) {
        if (navigationLock.value || submitted != null || draft !== owner || !validRouteText(stopName) || stops.size >= 500) return
        stops = stops + RouteStop(UUID.randomUUID().toString(), stopName.trim(), null)
        stopName = ""
    }
    fun save(owner: LocalRouteDraft) {
        if (navigationLock.value || submitted != null || draft !== owner || reading || snapshot == null ||
            !validRouteTitle(title, owner.baseline) || (owner.baseline == null && stops.isEmpty()) ||
            stopName.isNotBlank()) return
        val candidateTitle = if (title == owner.baseline?.title) title else title.trim()
        val candidate = SavedRoute(owner.id, candidateTitle, stops.toList(), owner.baseline?.returnToStart ?: false)
        if (writer.start(store, candidate, owner.baseline)) {
            // Do not retain/replay even an uncertain request. Reload observed data first.
            submitted = owner
            reading = true
        }
    }

    val editing = draft
    val editorLocked = locked || submitted != null
    if (editing != null) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(DalveterSpacing.screenHorizontal)
                .testTag("v111-route-editor"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (editing.baseline == null) "Новый маршрут" else "Изменить маршрут",
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() })
            Text(ROUTE_GUIDANCE)
            if (submitted != null) Text("Сохранение…", modifier = Modifier.testTag("v111-route-busy"))
            OutlinedTextField(title, { if (!navigationLock.value && submitted == null && draft === editing) title = it },
                enabled = !editorLocked, singleLine = true, label = { Text("Название маршрута") },
                modifier = Modifier.fillMaxWidth().testTag("v111-route-title"))
            stops.forEach { point ->
                key(point.id) {
                    Text(point.title, style = MaterialTheme.typography.titleMedium)
                    Text(point.coordinates?.let { "Координаты сохранены: ${it.latitude}, ${it.longitude}" }
                        ?: "Без координат", style = MaterialTheme.typography.bodyMedium)
                }
            }
            OutlinedTextField(stopName, { if (!navigationLock.value && submitted == null && draft === editing) stopName = it },
                enabled = !editorLocked && stops.size < 500, singleLine = true, label = { Text("Название точки") },
                modifier = Modifier.fillMaxWidth().testTag("v111-route-stop-name"))
            OutlinedButton(onClick = { append(editing) }, enabled = !editorLocked && validRouteText(stopName) && stops.size < 500,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v111-route-add-stop")) { Text("Добавить точку") }
            if (stops.size >= 500) Text("Достигнут предел: 500 точек.")
            if (stopName.isNotBlank()) Text("Добавьте введённую точку перед сохранением.")
            Button(onClick = { save(editing) }, enabled = !editorLocked && validRouteTitle(title, editing.baseline) &&
                (editing.baseline != null || stops.isNotEmpty()) && stopName.isBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v111-route-save")) { Text("Сохранить") }
            OutlinedButton(onClick = ::back, enabled = !editorLocked,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v111-route-editor-back")) { Text("К списку") }
        }
    } else {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = DalveterSpacing.screenHorizontal).testTag("v111-route-list"),
            contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedButton(onClick = ::back, enabled = !locked,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v111-route-back")) { Text("К карте") }
                Text("Маршруты", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() })
                Text(ROUTE_GUIDANCE)
            }
            if (busy) item { Text("Сохранение…", modifier = Modifier.testTag("v111-route-busy")) }
            if (!busy) writer.notice.value?.let { notice ->
                item { Text(notice, modifier = Modifier.testTag("v111-route-notice")) }
            }
            if (!busy && reading) item { CircularProgressIndicator() }
            if (!busy && readFailed) item {
                Text("Не удалось прочитать маршруты. Изменения заблокированы.",
                    modifier = Modifier.testTag("v111-route-read-failed"))
                OutlinedButton(onClick = {
                    if (!navigationLock.value && !reading) { reading = true; refresh++ }
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Обновить список") }
            }
            if (!busy && !reading && snapshot != null) {
                item {
                    Button(onClick = { open(null) }, enabled = !locked,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v111-route-add")) { Text("Новый маршрут") }
                }
                if (snapshot?.isEmpty() == true) item { Text("Пока нет сохранённых маршрутов.") }
                items(snapshot.orEmpty(), key = { it.id }) { route ->
                    DalveterEditorialCard {
                        Text(route.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Точек: ${route.stops.size} · Без координат: ${route.stops.count { it.coordinates == null }}")
                        OutlinedButton(onClick = { open(route) }, enabled = !locked,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v111-route-item-${route.id}")) {
                            Text("Открыть")
                        }
                    }
                }
            }
        }
    }
}
