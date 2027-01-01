package ru.dikora.app.ui.map

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ru.dikora.app.data.map.*
import ru.dikora.app.ui.theme.DalveterEditorialCard
import ru.dikora.app.ui.theme.DalveterSpacing

private data class LocalMapPreview(val entry: OfflineMapCatalogEntry, val file: File)
private val openedMapStates = setOf(OfflineMapState.RENDERER_OPENED, OfflineMapState.RENDER_VERIFIED)

/** Explicit local catalogue only; no provider selection or network preference is read. */
@Composable
internal fun V1OfflineMapScreen(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val catalog = remember(context) { OfflineMapCatalog(context) }
    val scope = rememberCoroutineScope()
    var snapshot by remember(catalog) { mutableStateOf<OfflineMapCatalogSnapshot?>(null) }
    var reading by remember(catalog) { mutableStateOf(true) }
    var busy by remember(catalog) { mutableStateOf(false) }
    var pickerOpen by remember(catalog) { mutableStateOf(false) }
    var message by remember(catalog) { mutableStateOf<String?>(null) }
    var preview by remember(catalog) { mutableStateOf<LocalMapPreview?>(null) }
    var rendererFailed by remember(catalog) { mutableStateOf(false) }
    fun locked() = reading || busy || pickerOpen

    suspend fun reload(): Boolean {
        reading = true
        try { snapshot = catalog.snapshot(); return true }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { snapshot = null; message = "Не удалось прочитать каталог. Изменения заблокированы."; return false }
        finally { reading = false }
    }
    fun start(task: suspend () -> Unit) {
        if (locked()) return
        busy = true
        scope.launch {
            try { task() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { reload(); message = "Операция не подтверждена. Проверьте актуальное состояние каталога." }
            finally { busy = false }
        }
    }
    LaunchedEffect(catalog) { reload() }
    fun back() {
        if (!locked()) {
            if (preview != null) { preview = null; rendererFailed = false } else onBack()
        }
    }
    BackHandler { back() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pickerOpen = false
        if (uri == null) message = "Выбор файла отменён."
        else if (snapshot != null && !locked()) start {
            when (val result = catalog.import(uri)) {
                is OfflineMapImportResult.Rejected -> {
                    if (reload()) message = result.reason
                }
                is OfflineMapImportResult.Imported -> {
                    message = "Проверяем локальный файл…"
                    val checked = catalog.verify(result.entry.id)
                    if (reload()) {
                        val entry = snapshot?.entries?.singleOrNull { it.id == result.entry.id }
                        message = when {
                            entry == null -> "Импорт не подтверждён повторным чтением."
                            checked is OfflineMapVerificationResult.Opened && entry.state in openedMapStates ->
                                "Файл сохранён. Заголовок прочитан; выберите его для просмотра."
                            checked is OfflineMapVerificationResult.Failed -> checked.reason
                            else -> "Файл сохранён, но проверка не подтверждена."
                        }
                    }
                }
            }
        } else message = "Каталог ещё недоступен. Повторите выбор файла после загрузки."
    }

    val visiblePreview = preview
    if (visiblePreview != null) {
        Column(Modifier.fillMaxSize().padding(DalveterSpacing.screenHorizontal), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { back() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v1-offline-preview-back")) {
                Text("К каталогу")
            }
            Text(visiblePreview.entry.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Локальный файл · не навигация")
            val provider = remember(visiblePreview) { MapsforgeBasemapProvider(visiblePreview.entry, visiblePreview.file) }
            val availability = provider.availability as? MapBasemapAvailability.Available
            if (availability?.offlineCapable == true) {
                key(visiblePreview.entry.id, visiblePreview.file.absolutePath) {
                    provider.Content(request = MapViewRequest(points = emptyList()),
                        modifier = Modifier.fillMaxWidth().weight(1f).testTag("v1-offline-renderer"),
                        onRendererError = { rendererFailed = true })
                }
                Text(availability.attribution, style = MaterialTheme.typography.labelSmall)
            } else Text("Карта недоступна.", color = MaterialTheme.colorScheme.error)
            if (rendererFailed) Text("Файл не удалось открыть полностью. Вернитесь в каталог и повторите проверку.",
                color = MaterialTheme.colorScheme.error)
        }
        return
    }

    val data = snapshot
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = DalveterSpacing.screenHorizontal).testTag("v1-offline-catalog"),
        contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedButton(onClick = { back() }, enabled = !locked(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v1-offline-back")) { Text("К карте") }
            Text("Офлайн-карты", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() })
            Text("Импорт локального Mapsforge .map. Заголовок и тестовый блок не гарантируют полную целостность карты.")
            if (locked()) Text(if (pickerOpen) "Выбор файла…" else if (busy) "Операция…" else "Чтение каталога…")
            message?.let { Text(it, modifier = Modifier.testTag("v1-offline-notice")) }
        }
        if (data == null) {
            if (!reading) item {
                OutlinedButton(onClick = { start { reload() } }, enabled = !locked(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Повторить чтение каталога") }
            }
        } else {
            item {
                OutlinedButton(onClick = {
                    if (!locked()) {
                        pickerOpen = true
                        try { picker.launch(arrayOf("*/*")) }
                        catch (_: ActivityNotFoundException) { pickerOpen = false; message = "Не удалось открыть выбор файла." }
                        catch (_: SecurityException) { pickerOpen = false; message = "Система не разрешила выбрать файл." }
                        catch (_: RuntimeException) { pickerOpen = false; message = "Не удалось открыть выбор файла." }
                    }
                }, enabled = !locked(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v1-offline-import")) { Text("Импорт .map") }
                if (data.entries.isEmpty()) Text("Нет импортированных карт.")
                if (data.requestedActiveMapId != null) {
                    if (data.activeMap == null) Text("Выбранная карта недоступна. Проверьте её или снимите выбор.",
                        color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = { start {
                        catalog.deactivate().getOrThrow()
                        if (reload()) message = if (snapshot?.requestedActiveMapId == null) "Выбор снят. Файл сохранён." else "Снятие выбора не подтверждено."
                    } }, enabled = !locked(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v1-offline-deactivate")) {
                        Text("Снять выбор карты")
                    }
                }
                if (data.activeMap != null) {
                    Button(onClick = { start {
                        if (!reload()) return@start
                        val active = snapshot?.activeMap
                        if (active == null) { message = "Выбранная карта недоступна."; return@start }
                        val file = catalog.fileFor(active.id)
                        val observed = reload()
                        if (file == null || !observed || snapshot?.activeMap != active) {
                            message = "Файл или выбор карты изменился. Повторите проверку."; return@start
                        }
                        rendererFailed = false; preview = LocalMapPreview(active, file)
                    } }, enabled = !locked(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v1-offline-preview")) {
                        Text("Открыть локальную карту")
                    }
                }
            }
            items(data.entries, key = { it.id }) { entry ->
                DalveterEditorialCard {
                    Text(entry.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${entry.byteCount} Б")
                    entry.stateMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    if (data.activeMap?.id == entry.id) Text("Выбрана", modifier = Modifier.testTag("v1-offline-active-${entry.id}"))
                    OutlinedButton(onClick = { start {
                        val result = catalog.verify(entry.id)
                        if (reload()) message = when (result) {
                            is OfflineMapVerificationResult.Opened -> if (snapshot?.entries?.singleOrNull { it.id == entry.id }?.state?.let { it in openedMapStates } == true)
                                "Заголовок прочитан. Полная целостность не гарантируется." else "Проверка не подтверждена."
                            is OfflineMapVerificationResult.Failed -> result.reason
                        }
                    } }, enabled = !locked() && entry.state != OfflineMapState.VERIFYING,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v1-offline-verify-${entry.id}")) { Text("Проверить") }
                    if (entry.state in openedMapStates && data.activeMap?.id != entry.id) {
                        OutlinedButton(onClick = { start {
                            catalog.activate(entry.id).getOrThrow()
                            if (reload()) message = if (snapshot?.activeMap?.id == entry.id) "Карта выбрана. Откройте локальный просмотр." else "Выбор не подтверждён."
                        } }, enabled = !locked(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v1-offline-activate-${entry.id}")) {
                            Text("Активировать")
                        }
                    }
                }
            }
        }
    }
}
