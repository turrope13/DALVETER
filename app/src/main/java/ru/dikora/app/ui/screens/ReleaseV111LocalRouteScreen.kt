package ru.dikora.app.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.CoordinateValidator
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.data.map.RouteStop
import ru.dikora.app.data.map.SavedRoute
import ru.dikora.app.ui.theme.DalveterEditorialCard
import ru.dikora.app.ui.theme.DalveterSpacing
import java.util.UUID
import java.util.WeakHashMap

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
// Keep the exact pre-edit revision for saveIfUnchanged. Never restore a submitted request.
private class RouteFields {
    var draft by mutableStateOf<LocalRouteDraft?>(null)
    var submitted by mutableStateOf<LocalRouteDraft?>(null)
    var title by mutableStateOf("")
    var stopName by mutableStateOf("")
    var latitude by mutableStateOf("")
    var longitude by mutableStateOf("")
    var stops by mutableStateOf<List<RouteStop>>(emptyList())

    companion object {
        val saver = listSaver<RouteFields, String>(
            save = { fields ->
                val owner = fields.draft
                if (owner == null || fields.submitted != null) emptyList() else {
                    val original = owner.baseline
                    val values = mutableListOf(owner.id, fields.title, fields.stopName, fields.latitude,
                        fields.longitude, original?.title.orEmpty(), original?.returnToStart.toString(),
                        (original?.stops?.size ?: -1).toString())
                    // The local editor only appends. Its original stops are an unchanged prefix.
                    fields.stops.forEach { point ->
                        values.add(point.id)
                        values.add(point.title)
                        values.add(point.coordinates?.latitude?.toString().orEmpty())
                        values.add(point.coordinates?.longitude?.toString().orEmpty())
                    }
                    // Bound the saved instance state. Never trim a route to make it fit.
                    if (values.sumOf { it.length.toLong() } <= 100_000L) values else emptyList()
                }
            },
            restore = { values ->
                RouteFields().apply {
                    title = values[1]
                    stopName = values[2]
                    latitude = values[3]
                    longitude = values[4]
                    stops = values.drop(8).chunked(4).map { point ->
                        RouteStop(point[0], point[1], if (point[2].isEmpty()) null
                            else PlaceCoordinates(point[2].toDouble(), point[3].toDouble()))
                    }
                    val count = values[7].toInt()
                    draft = LocalRouteDraft(values[0], if (count < 0) null
                        else SavedRoute(values[0], values[5], stops.take(count), values[6].toBoolean()))
                }
            },
        )
    }
}

private fun validRouteText(value: String) = value.isNotBlank() && value.length <= 120 && value.none { it.isISOControl() }
// An append must not normalize/truncate an unchanged legacy title.
private fun validRouteTitle(value: String, baseline: SavedRoute?) = value == baseline?.title || validRouteText(value)

private fun routeActivity(context: Context): Activity? {
    var current = context
    while (current is ContextWrapper) {
        if (current is Activity) return current
        val base = current.baseContext ?: return null
        if (base === current) return null
        current = base
    }
    return current as? Activity
}

/** Shared scoped policy for the two local editors, on Compose's UI dispatcher.
 * A transition may briefly overlap effects; only the last owner restores the original mode. */
private class LocalEditorResizeLease(val previousMode: Int, var owners: Int = 1)
private val localEditorResizeLeases = WeakHashMap<Window, LocalEditorResizeLease>()

private fun acquireLocalEditorResize(window: Window): () -> Unit {
    val mask = WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST
    val resize = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
    val existing = localEditorResizeLeases[window]
    val lease = if (existing != null) {
        existing.owners++
        existing
    } else {
        val previous = window.attributes.softInputMode
        LocalEditorResizeLease(previous).also {
            localEditorResizeLeases[window] = it
            if (previous and mask != resize) {
                window.setSoftInputMode((previous and mask.inv()) or resize)
            }
        }
    }
    var released = false
    return {
        if (!released) {
            released = true
            lease.owners--
            if (lease.owners == 0) {
                localEditorResizeLeases.remove(window)
                val previous = lease.previousMode
                val current = window.attributes.softInputMode
                if (previous and mask != resize && current and mask == resize) {
                    val restored = (current and mask.inv()) or (previous and mask)
                    window.setSoftInputMode(restored)
                    // Window.setSoftInputMode(nonzero) assigns the exact bitfield.
                    // Only UNSPECIFIED (zero) clears the explicit flag without assigning it.
                    // Restore that exceptional attribute using the named API constant.
                    if (restored == WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED &&
                        window.attributes.softInputMode != WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED) {
                        window.attributes = window.attributes.apply {
                            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LocalEditorWindowResize() {
    val context = LocalContext.current
    val window = remember(context) { routeActivity(context)?.window }
    DisposableEffect(window) {
        val release = window?.let(::acquireLocalEditorResize)
        onDispose { release?.invoke() }
    }
}

@Composable
internal fun ReleaseV111LocalRouteScreen(
    store: RouteStore,
    writer: LocalRouteWriter,
    navigationLock: State<Boolean>,
    onBack: () -> Unit,
    onDraftDirtyChanged: (Boolean) -> Unit = {},
    imeInsetsOverride: WindowInsets? = null,
) {
    LocalEditorWindowResize()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val imeInsets = imeInsetsOverride ?: WindowInsets.ime
    val imeVisible = imeInsets.getBottom(LocalDensity.current) > 0
    var snapshot by remember { mutableStateOf<List<SavedRoute>?>(null) }
    var reading by remember { mutableStateOf(true) }
    var readFailed by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    val fields = rememberSaveable(saver = RouteFields.saver) { RouteFields() }
    var discardConfirm by remember { mutableStateOf(false) }
    var alphabetical by rememberSaveable { mutableStateOf(false) }
    val busy = writer.busy.value
    val locked = navigationLock.value

    fun hasCoordinateInput() = fields.latitude.isNotBlank() || fields.longitude.isNotBlank()
    fun dirty(): Boolean {
        val original = fields.draft?.baseline
        return fields.draft != null && (fields.title != original?.title.orEmpty() ||
            fields.stops != original?.stops.orEmpty() || fields.stopName.isNotEmpty() || hasCoordinateInput())
    }
    fun notifyDirty() { onDraftDirtyChanged(dirty()) }
    fun hideKeyboard() {
        focusManager.clearFocus()
        keyboard?.hide()
    }
    fun closeDraft() {
        hideKeyboard()
        discardConfirm = false
        fields.draft = null
        fields.title = ""
        fields.latitude = ""
        fields.longitude = ""
        fields.stopName = ""
        fields.stops = emptyList()
        notifyDirty()
    }
    val currentDirtyCallback by rememberUpdatedState(onDraftDirtyChanged)
    DisposableEffect(Unit) { notifyDirty(); onDispose { currentDirtyCallback(false) } }

    // Re-enter/recreate -> actual data only. No cached empty library on parse failure.
    LaunchedEffect(store, busy, writer.generation.value, refresh) {
        if (!busy) {
            reading = true
            val loaded = withContext(Dispatchers.IO) { store.load() }
            snapshot = loaded.getOrNull()
            readFailed = loaded.isFailure
            reading = false
            if (fields.submitted != null) {
                fields.submitted = null
                closeDraft()
            }
        }
    }

    fun open(item: SavedRoute?) {
        if (navigationLock.value || reading || snapshot == null || fields.draft != null) return
        if (item != null && snapshot?.singleOrNull { it.id == item.id } != item) return
        fields.draft = LocalRouteDraft(item?.id ?: UUID.randomUUID().toString(), item)
        fields.title = item?.title.orEmpty()
        fields.latitude = ""
        fields.longitude = ""
        fields.stopName = ""
        fields.stops = item?.stops.orEmpty().toList()
        notifyDirty()
    }
    fun back(system: Boolean = false) {
        if (navigationLock.value || fields.submitted != null) return
        if (fields.draft == null) { onBack(); return }
        // Some platform Back dispatches reach Compose while the IME is still visible.
        // Consume them by clearing focus, never by dropping the unsaved route.
        if (system && imeVisible) { hideKeyboard(); return }
        if (dirty()) {
            hideKeyboard()
            discardConfirm = true
        } else closeDraft()
    }
    BackHandler { if (discardConfirm) discardConfirm = false else back(system = true) }

    fun append(owner: LocalRouteDraft) {
        if (navigationLock.value || fields.submitted != null || fields.draft !== owner || !validRouteText(fields.stopName) || fields.stops.size >= 500) return
        val parsed = CoordinateValidator.parse(fields.latitude, fields.longitude) as? CoordinateInputResult.Valid ?: return
        fields.stops = fields.stops + RouteStop(UUID.randomUUID().toString(), fields.stopName.trim(), parsed.coordinates)
        fields.latitude = ""
        fields.longitude = ""
        fields.stopName = ""
        notifyDirty()
        // The real Add action has accepted the point. Collapse the IME without Back.
        hideKeyboard()
    }
    fun save(owner: LocalRouteDraft) {
        if (navigationLock.value || fields.submitted != null || fields.draft !== owner || reading || snapshot == null ||
            !validRouteTitle(fields.title, owner.baseline) || (owner.baseline == null && fields.stops.isEmpty()) ||
            (fields.stopName.isNotBlank() || hasCoordinateInput())) return
        val candidateTitle = if (fields.title == owner.baseline?.title) fields.title else fields.title.trim()
        val candidate = SavedRoute(owner.id, candidateTitle, fields.stops.toList(), owner.baseline?.returnToStart ?: false)
        if (writer.start(store, candidate, owner.baseline)) {
            // Do not retain/replay even an uncertain request. Reload observed data first.
            fields.submitted = owner
            reading = true
            hideKeyboard()
        }
    }

    val editing = fields.draft
    val editorLocked = locked || fields.submitted != null
    if (editing != null) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(imeInsets)
                .verticalScroll(rememberScrollState()).padding(DalveterSpacing.screenHorizontal)
                .testTag("v111-route-editor"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (editing.baseline == null) "Новый маршрут" else "Изменить маршрут",
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() })
            Text(ROUTE_GUIDANCE)
            if (fields.submitted != null) Text("Сохранение…", modifier = Modifier.testTag("v111-route-busy"))
            OutlinedTextField(fields.title, { if (!navigationLock.value && fields.submitted == null && fields.draft === editing) {
                fields.title = it; notifyDirty()
            } },
                enabled = !editorLocked, singleLine = true, label = { Text("Название маршрута") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { hideKeyboard() }),
                modifier = Modifier.fillMaxWidth().testTag("v111-route-title"))
            if (fields.stops.size >= 2) {
                val preview = SavedRoute(editing.id, fields.title, fields.stops, editing.baseline?.returnToStart ?: false)
                val meters = remember(fields.stops, preview.returnToStart) { preview.geometry().completeMeters }
                Text(meters?.let { "По прямой: ${it.toLong()} м. Тропы и проходимость не проверены." }
                    ?: "Для полной длины нужны координаты каждой точки.")
                RoutePreview(preview)
            }
            fields.stops.forEach { point ->
                key(point.id) {
                    Text(point.title, style = MaterialTheme.typography.titleMedium)
                    Text(point.coordinates?.let { "Координаты сохранены: ${it.latitude}, ${it.longitude}" }
                        ?: "Без координат", style = MaterialTheme.typography.bodyMedium)
                }
            }
            OutlinedTextField(fields.stopName, { if (!navigationLock.value && fields.submitted == null && fields.draft === editing) {
                fields.stopName = it; notifyDirty()
            } },
                enabled = !editorLocked && fields.stops.size < 500, singleLine = true, label = { Text("Название точки") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { hideKeyboard() }),
                modifier = Modifier.fillMaxWidth().testTag("v111-route-stop-name"))
            val parsed = CoordinateValidator.parse(fields.latitude, fields.longitude)
            OutlinedTextField(fields.latitude, { fields.latitude = CoordinateValidator.boundedEditorInput(it); notifyDirty() },
                enabled = !editorLocked, singleLine = true, label = { Text("Широта (необязательно)") },
                modifier = Modifier.fillMaxWidth().testTag("m001-latitude"))
            OutlinedTextField(fields.longitude, { fields.longitude = CoordinateValidator.boundedEditorInput(it); notifyDirty() },
                enabled = !editorLocked, singleLine = true, label = { Text("Долгота (необязательно)") },
                modifier = Modifier.fillMaxWidth().testTag("m001-longitude"))
            if (parsed is CoordinateInputResult.Invalid) Text(parsed.message, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = { append(editing) }, enabled = parsed is CoordinateInputResult.Valid && !editorLocked && validRouteText(fields.stopName) && fields.stops.size < 500,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v111-route-add-stop")) { Text("Добавить точку") }
            if (fields.stops.size >= 500) Text("Достигнут предел: 500 точек.")
            if (fields.stopName.isNotBlank() || hasCoordinateInput()) Text("Добавьте введённую точку перед сохранением.")
            Button(onClick = { save(editing) }, enabled = !editorLocked && validRouteTitle(fields.title, editing.baseline) &&
                (editing.baseline != null || fields.stops.isNotEmpty()) && fields.stopName.isBlank() && !hasCoordinateInput(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v111-route-save")) { Text("Сохранить") }
            OutlinedButton(onClick = { back() }, enabled = !editorLocked,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v111-route-editor-back")) { Text("К списку") }
        }
    } else {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = DalveterSpacing.screenHorizontal).testTag("v111-route-list"),
            contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedButton(onClick = { back() }, enabled = !locked,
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
                if (snapshot.orEmpty().size > 1) item {
                    TextButton(onClick = { alphabetical = !alphabetical }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(if (alphabetical) "Вернуть порядок списка" else "По названию")
                    }
                }
                items(if (alphabetical) snapshot.orEmpty().sortedBy { it.title.lowercase() } else snapshot.orEmpty(), key = { it.id }) { route ->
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
    if (discardConfirm && fields.draft != null && !editorLocked) {
        AlertDialog(
            onDismissRequest = { discardConfirm = false },
            modifier = Modifier.testTag("v112-route-discard-dialog"),
            title = { Text("Закрыть черновик?") },
            text = { Text("Изменения не сохранены. Можно продолжить редактирование.") },
            confirmButton = {
                TextButton(onClick = {
                    if (!navigationLock.value && fields.submitted == null && discardConfirm) closeDraft()
                }, modifier = Modifier.heightIn(min = 48.dp).testTag("v112-route-discard-confirm")) {
                    Text("Не сохранять")
                }
            },
            dismissButton = {
                TextButton(onClick = { discardConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("v112-route-discard-cancel")) {
                    Text("Продолжить")
                }
            },
        )
    }
}
