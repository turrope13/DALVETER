package ru.dikora.app.ui.screens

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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import ru.dikora.app.data.journal.*
import ru.dikora.app.ui.theme.DalveterSpacing
import java.util.UUID

internal data class OrdinaryDiaryDraft(val id: UUID, val title: String, val note: String?, val startedAt: Long)
internal interface OrdinaryDiaryStore {
    suspend fun load(): List<OutingEntity>
    suspend fun create(draft: OrdinaryDiaryDraft): OutingEntity
    suspend fun finish(expected: OutingEntity): OutingEntity
}
/** The ordinary pilot never instantiates InternalJournalPhotoStore (its init cleans temp files). */
internal object NoDiaryPhotoAccess : JournalPhotoStore {
    override suspend fun copyIntoPrivateStorage(uri: android.net.Uri): StoredJournalPhoto = error("Фото недоступны в личном дневнике.")
    override fun delete(localFileName: String): Unit = error("Фото недоступны в личном дневнике.")
    override fun file(localFileName: String): java.io.File = error("Фото недоступны в личном дневнике.")
}
internal class RoomOrdinaryDiaryStore(private val repository: JournalRepository) : OrdinaryDiaryStore {
    override suspend fun load() = repository.loadOrdinaryDiaryRows()
    override suspend fun create(draft: OrdinaryDiaryDraft) = repository.startOuting(
        OutingKind.REST, draft.title, draft.startedAt, null, draft.note, null, draft.id)
    override suspend fun finish(expected: OutingEntity) = repository.finishOrdinaryDiaryOuting(expected)
}
internal fun diaryValidTitle(title: String) = title.isNotBlank() && title.length <= 120 && title.none { it.isISOControl() }
internal fun diaryValidNote(note: String) = note.length <= 2000 && note.none { it.isISOControl() && it != '\n' }
internal fun diaryRowsUsable(rows: List<OutingEntity>) = rows.all { it.id.isNotBlank() } &&
    rows.map { it.id }.toSet().size == rows.size && rows.count { it.status != OutingStatus.COMPLETED } <= 1
internal fun diaryMayCreate(rows: List<OutingEntity>) = diaryRowsUsable(rows) &&
    rows.none { it.status != OutingStatus.COMPLETED || it.openSlot != null }
internal fun diaryMayFinish(rows: List<OutingEntity>, row: OutingEntity) = diaryRowsUsable(rows) &&
    rows.singleOrNull { it.id == row.id } == row && row.kind == OutingKind.REST &&
    row.status != OutingStatus.COMPLETED && row.openSlot == "OPEN" && row.place == null
internal sealed interface DiaryOperation {
    data class Create(val draft: OrdinaryDiaryDraft) : DiaryOperation
    data class Finish(val expected: OutingEntity) : DiaryOperation
}
internal data class DiaryReceipt(val confirmedId: String?)

/** Confirm a returned transaction result with a fresh independent read; never retry the write. */
internal suspend fun runOrdinaryDiaryOperation(store: OrdinaryDiaryStore, operation: DiaryOperation): DiaryReceipt {
    val before = store.load()
    val result = when (operation) {
        is DiaryOperation.Create -> {
            val d = operation.draft
            if (!diaryMayCreate(before) || before.any { it.id == d.id.toString() } ||
                !diaryValidTitle(d.title) || !diaryValidNote(d.note.orEmpty()) || d.startedAt <= 0L) return DiaryReceipt(null)
            store.create(d).takeIf { it.id == d.id.toString() && it.kind == OutingKind.REST &&
                it.title == d.title && it.note == d.note && it.startedAt == d.startedAt &&
                it.status == OutingStatus.ACTIVE && it.openSlot == "OPEN" && it.place == null }
        }
        is DiaryOperation.Finish -> {
            val row = operation.expected
            if (!diaryMayFinish(before, row)) return DiaryReceipt(null)
            store.finish(row).takeIf { finished -> finished.status == OutingStatus.COMPLETED &&
                finished.completedAt != null && finished.completedAt >= row.startedAt && finished.openSlot == null &&
                finished.copy(status = row.status, completedAt = row.completedAt, updatedAt = row.updatedAt,
                    openSlot = row.openSlot) == row }
        }
    } ?: return DiaryReceipt(null)
    val observed = store.load()
    return DiaryReceipt(result.id.takeIf { diaryRowsUsable(observed) && observed.singleOrNull { row -> row.id == it } == result })
}

/** Lives across Activity recreation. Holds no draft after a completed operation. */
internal class LocalJournalWriter {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val writing = mutableStateOf(false)
    val busy: State<Boolean> get() = writing
    private val pendingCheck = mutableStateOf(false)
    val uncertain: State<Boolean> get() = pendingCheck
    private val receipt = mutableStateOf<String?>(null)
    val confirmedId: State<String?> get() = receipt
    private val revision = mutableLongStateOf(0L)
    val generation: State<Long> get() = revision
    fun acknowledgeRead() { if (!writing.value) pendingCheck.value = false }
    fun start(store: OrdinaryDiaryStore, operation: DiaryOperation): Boolean {
        if (writing.value || pendingCheck.value) return false
        writing.value = true
        pendingCheck.value = true
        receipt.value = null
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { runOrdinaryDiaryOperation(store, operation) }
                receipt.value = result.confirmedId
                if (result.confirmedId != null) pendingCheck.value = false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // No replay or inferred success. Explicit verified refresh required.
            } finally {
                revision.longValue++
                writing.value = false
            }
        }
        return true
    }
}
internal val processLocalJournalWriter = LocalJournalWriter()

@Composable
internal fun ReleaseV111LocalJournalScreen(repository: JournalRepository, writer: LocalJournalWriter,
    navigationLock: State<Boolean>, onDraftDirtyChanged: (Boolean) -> Unit = {},
    imeInsetsOverride: WindowInsets? = null, onBack: () -> Unit) {
    LocalEditorWindowResize()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val imeInsets = imeInsetsOverride ?: WindowInsets.ime
    val imeVisible = imeInsets.getBottom(LocalDensity.current) > 0
    val store = remember(repository) { RoomOrdinaryDiaryStore(repository) }
    var rows by remember { mutableStateOf<List<OutingEntity>?>(null) }
    var readFailed by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(true) }
    var refresh by remember { mutableIntStateOf(0) }
    var explicitRefresh by remember { mutableStateOf(false) }
    var seenGeneration by remember { mutableLongStateOf(writer.generation.value) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var draftId by remember { mutableStateOf<UUID?>(null) }
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var confirmFinish by remember { mutableStateOf<OutingEntity?>(null) }
    var discardConfirm by remember { mutableStateOf(false) }
    val busy = navigationLock.value
    fun dirty() = draftId != null && (title.isNotEmpty() || note.isNotEmpty())
    fun notifyDirty() { onDraftDirtyChanged(dirty()) }
    fun hideKeyboard() {
        focusManager.clearFocus()
        keyboard?.hide()
    }
    fun closeDraft() {
        hideKeyboard()
        discardConfirm = false
        draftId = null
        title = ""
        note = ""
        notifyDirty()
    }
    val currentDirtyCallback by rememberUpdatedState(onDraftDirtyChanged)
    DisposableEffect(Unit) { onDispose { currentDirtyCallback(false) } }
    LaunchedEffect(store, writer.busy.value, writer.generation.value, refresh) {
        if (writer.busy.value) return@LaunchedEffect
        reading = true
        val result = try { withContext(Dispatchers.IO) { store.load() } }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { null }
        rows = result
        readFailed = result == null
        if (explicitRefresh && result != null && diaryRowsUsable(result)) writer.acknowledgeRead()
        explicitRefresh = false
        if (seenGeneration != writer.generation.value) {
            seenGeneration = writer.generation.value
            writer.confirmedId.value?.takeIf { id -> result?.any { it.id == id } == true }?.let { selected = it }
        }
        reading = false
    }
    fun back(system: Boolean = false) {
        if (navigationLock.value) return
        when {
            discardConfirm -> discardConfirm = false
            confirmFinish != null -> confirmFinish = null
            draftId != null -> {
                if (system && imeVisible) { hideKeyboard(); return }
                if (dirty()) {
                    hideKeyboard()
                    discardConfirm = true
                } else closeDraft()
            }
            selected != null -> selected = null
            else -> onBack()
        }
    }
    BackHandler { back(system = true) }
    val locked = busy || reading || writer.uncertain.value
    val current = rows
    val item = current?.singleOrNull { it.id == selected }
    val control = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    val page = Modifier.fillMaxSize().padding(horizontal = DalveterSpacing.screenHorizontal)
    @Composable fun Status() {
        if (busy || reading) CircularProgressIndicator()
        if (readFailed) Text("Не удалось прочитать дневник. Исходные данные не изменены.", color = MaterialTheme.colorScheme.error)
        if (writer.uncertain.value) Text("Изменение не подтверждено. Запись могла сохраниться. Проверьте список перед новой записью.",
            color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("v111-journal-uncertain"))
        if (current != null && !diaryRowsUsable(current)) Text("В дневнике неоднозначные записи. Изменения отключены.", color = MaterialTheme.colorScheme.error)
        if (!busy && !reading && (readFailed || writer.uncertain.value)) {
            OutlinedButton(onClick = { if (!navigationLock.value) { explicitRefresh = true; refresh++ } }, modifier = control) {
                Text("Обновить список")
            }
        }
    }
    if (draftId != null) {
        val owner = draftId
        Column(Modifier.fillMaxSize().windowInsetsPadding(imeInsets)
            .verticalScroll(rememberScrollState()).padding(horizontal = DalveterSpacing.screenHorizontal)
            .testTag("v111-journal-editor"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ReferenceHeading("Новая прогулка")
            ReferenceNotice("Личные записи хранятся на устройстве.")
            OutlinedTextField(title, { if (!navigationLock.value && draftId == owner) {
                title = it; notifyDirty()
            } },
                enabled = !locked, label = { Text("Название") }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { hideKeyboard() }),
                modifier = control.testTag("v111-journal-title"))
            // Keep the multiline IME's normal Enter/newline behavior. Save remains physically
            // reachable above the keyboard; system Back dismisses focus without discarding.
            OutlinedTextField(note, { if (!navigationLock.value && draftId == owner) {
                note = it; notifyDirty()
            } },
                enabled = !locked, label = { Text("Заметка") }, minLines = 2, modifier = control.testTag("v111-journal-new-note"))
            Button(onClick = {
                if (!navigationLock.value && !reading && !writer.uncertain.value && draftId == owner && owner != null &&
                    diaryValidTitle(title) && diaryValidNote(note) && current?.let(::diaryMayCreate) == true) {
                    val request = OrdinaryDiaryDraft(owner, title.trim(), note.trim().ifBlank { null }, System.currentTimeMillis())
                    // Only an accepted operation may close the editor. Existing independent
                    // write confirmation/uncertain-state handling remains unchanged.
                    if (writer.start(store, DiaryOperation.Create(request))) closeDraft()
                }
            }, enabled = !locked && diaryValidTitle(title) && diaryValidNote(note) && current?.let(::diaryMayCreate) == true,
                modifier = control.testTag("v111-journal-save")) { Text("Сохранить") }
            OutlinedButton(onClick = { back() }, enabled = !busy, modifier = control) { Text("Отмена") }
        }
    } else if (item != null) {
        Column(page.verticalScroll(rememberScrollState()).testTag("v111-journal-detail"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { back() }, enabled = !busy, modifier = control) { Text("К дневнику") }
            Status()
            ReferenceCard {
                Text(item.title, style = MaterialTheme.typography.headlineSmall)
                Text("${item.kind.label} · ${item.status.label}")
                Text("Начало: ${java.text.SimpleDateFormat("dd.MM.yyyy, HH:mm", java.util.Locale("ru", "RU")).format(java.util.Date(item.startedAt))}")
                Text(item.note.orEmpty().ifBlank { "Без заметки" }, modifier = Modifier.testTag("v111-journal-note"))
            }
            if (diaryMayFinish(current.orEmpty(), item)) {
                Button(onClick = { if (!navigationLock.value && !reading && !writer.uncertain.value) confirmFinish = item },
                    enabled = !locked, modifier = control.testTag("v111-journal-finish")) { Text("Завершить прогулку") }
            }
        }
    } else {
        LazyColumn(page.testTag("v111-journal-list"), verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)) {
            item {
                OutlinedButton(onClick = { back() }, enabled = !busy, modifier = control) { Text("К подготовке") }
                ru.dikora.app.ui.theme.DalveterSectionHeader(
                    "Личный дневник",
                    modifier = Modifier.padding(vertical = 8.dp),
                    subtitle = "Только на устройстве. Новый выезд — обычная прогулка.",
                )
                Status()
            }
            if (current != null) {
                item {
                    Button(onClick = { if (!navigationLock.value && !reading && !writer.uncertain.value && diaryMayCreate(current)) {
                        draftId = UUID.randomUUID(); title = ""; note = ""; notifyDirty()
                    } }, enabled = !locked && diaryMayCreate(current), modifier = control.testTag("v111-journal-add")) {
                        Text("Новая прогулка")
                    }
                    if (!diaryMayCreate(current)) Text("Новый выезд недоступен, пока есть открытая или неоднозначная запись.")
                    if (!reading && current.isEmpty()) ReferenceEmpty("Дневник пока пуст.")
                }
                items(current.filter { row -> row.id.isNotBlank() }.groupBy { it.id }.values.mapNotNull { it.singleOrNull() }, key = { it.id }) { row ->
                    OutlinedButton(onClick = { if (!navigationLock.value && !reading) selected = row.id }, enabled = !busy && !reading,
                        modifier = control.testTag("v111-journal-item-${row.id}")) {
                        Column(Modifier.weight(1f)) {
                            Text(row.title, style = MaterialTheme.typography.titleMedium)
                            Text(row.status.label, style = MaterialTheme.typography.bodySmall)
                        }
                        ReferenceArrow()
                    }
                }
            }
        }
    }
    if (discardConfirm && draftId != null && !busy) {
        ReferenceDialog(
            onDismissRequest = { discardConfirm = false },
            modifier = Modifier.testTag("v114-journal-discard-dialog"),
            title = { Text("Закрыть черновик?") },
            text = { Text("Изменения не сохранены. Можно продолжить редактирование.") },
            confirmButton = {
                TextButton(onClick = {
                    if (!navigationLock.value && discardConfirm) closeDraft()
                }, modifier = Modifier.heightIn(min = 48.dp).testTag("v114-journal-discard-confirm")) {
                    Text("Не сохранять")
                }
            },
            dismissButton = {
                TextButton(onClick = { discardConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("v114-journal-discard-cancel")) {
                    Text("Продолжить")
                }
            },
        )
    }
    confirmFinish?.let { expected ->
        ReferenceDialog(onDismissRequest = { if (!navigationLock.value) confirmFinish = null }, title = { Text("Завершить прогулку?") },
            text = { Text("Запись останется в личном дневнике.") }, confirmButton = {
                TextButton(onClick = {
                    if (!navigationLock.value && !reading && !writer.uncertain.value && current?.let { diaryMayFinish(it, expected) } == true &&
                        writer.start(store, DiaryOperation.Finish(expected))) confirmFinish = null
                }, enabled = !locked, modifier = Modifier.heightIn(min = 48.dp).testTag("v111-journal-finish-confirm")) { Text("Завершить") }
            }, dismissButton = { TextButton(onClick = { if (!navigationLock.value) confirmFinish = null },
                enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text("Отмена") } })
    }
}
