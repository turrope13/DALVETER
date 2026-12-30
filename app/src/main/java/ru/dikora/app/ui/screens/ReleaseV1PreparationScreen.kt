package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.gear.ReleaseV1PreparationItem
import ru.dikora.app.data.gear.ReleaseV1PreparationStore
import ru.dikora.app.data.gear.ReleaseV1PreparationTemplates
import ru.dikora.app.ui.theme.DalveterEditorialCard
import ru.dikora.app.ui.theme.DalveterElevation
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterSpacing
import ru.dikora.app.ui.theme.DalveterStatusChip
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.rememberDalveterSurfaces

@Composable
fun ReleaseV1PreparationScreen(modifier: Modifier = Modifier, onOpenGear: (() -> Unit)? = null,
    onOpenJournal: (() -> Unit)? = null) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { ReleaseV1PreparationStore(context) }
    val scope = rememberCoroutineScope()
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    var checklist by remember { mutableStateOf(emptyList<ReleaseV1PreparationItem>()) }
    var draft by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var ready by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var templatesExpanded by rememberSaveable { mutableStateOf(false) }
    var statusNote by remember { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingOriginal by rememberSaveable { mutableStateOf("") }
    var editingDraft by rememberSaveable { mutableStateOf("") }

    suspend fun refresh() {
        busy = true
        problem = null
        statusNote = null
        val result = withContext(Dispatchers.IO) { store.load() }
        result.onSuccess { checklist = it; ready = true }
            .onFailure { ready = false; problem = "Не удалось прочитать список. Исходные данные не изменены." }
        busy = false
    }

    fun change(action: () -> Result<List<ReleaseV1PreparationItem>>, afterSuccess: () -> Unit = {}) {
        if (busy || !ready) return
        busy = true
        problem = null
        statusNote = null
        scope.launch {
            val result = withContext(Dispatchers.IO) { action() }
            result.onSuccess { checklist = it; afterSuccess() }
                .onFailure { ready = false; problem = "Изменение не подтверждено. Обновите список перед повтором." }
            busy = false
        }
    }

    LaunchedEffect(store) { refresh() }
    val invalid = draft.length > ReleaseV1PreparationStore.MAX_TITLE || draft.any { it.isISOControl() }
    val takenCount = checklist.count { it.taken }
    val progress = if (checklist.isEmpty()) 0f else takenCount.toFloat() / checklist.size.toFloat()

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("v1-preparation-scroll"),
        contentPadding = PaddingValues(horizontal = DalveterSpacing.screenHorizontal, vertical = DalveterSpacing.md),
        verticalArrangement = Arrangement.spacedBy(DalveterSpacing.md),
    ) {
        item {
            DalveterEditorialCard(elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (LocalDensity.current.fontScale <= 1.4f) {
                        Surface(
                            modifier = Modifier.size(46.dp),
                            shape = RoundedCornerShape(13.dp),
                            color = surfaces.cardSubtle,
                            border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                ReleaseV104RenderedIcon("preparation", Modifier.size(40.dp))
                            }
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Подготовка",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = tokens.ink,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (ready) {
                            Text(
                                text = "Взято $takenCount из ${checklist.size}",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.accentText,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (ready && checklist.isNotEmpty()) {
                        DalveterStatusChip(
                            text = "${(progress * 100).toInt()}%",
                            accent = takenCount == checklist.size,
                        )
                    }
                }
                if (ready && checklist.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = tokens.accent,
                        trackColor = surfaces.cardSubtle,
                    )
                }
                if (ready && takenCount > 0) {
                    OutlinedButton(
                        onClick = { change({ store.resetTaken() }) { statusNote = "Отметки сброшены. Вещи сохранены." } },
                        enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .testTag("v1-preparation-reset-taken"),
                    ) { Text("Сбросить отметки") }
                }
            }
        }
        onOpenGear?.let { openGear ->
            item {
                OutlinedButton(
                    onClick = { if (!busy) openGear() },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v110-gear-open"),
                ) { Text("Снаряжение") }
            }
        }
        onOpenJournal?.let { openJournal ->
            item {
                OutlinedButton(onClick = { if (!busy) openJournal() }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v111-journal-open")) {
                    Text("Личный дневник")
                }
            }
        }
        if (busy) item { CircularProgressIndicator() }
        problem?.let { message ->
            item {
                DalveterEditorialCard {
                    Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = { scope.launch { refresh() } },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Обновить список") }
                }
            }
        }
        statusNote?.let { note ->
            item {
                Text(note, style = MaterialTheme.typography.bodyMedium, color = tokens.accentText,
                    modifier = Modifier.testTag("v1-preparation-status-note"))
            }
        }
        if (ready) {
            item {
                DalveterEditorialCard(elevated = true) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(ReleaseV1PreparationStore.MAX_TITLE + 1) },
                        modifier = Modifier.fillMaxWidth().testTag("v1-preparation-title-input"),
                        label = { Text("Что взять?") },
                        singleLine = true,
                        shape = RoundedCornerShape(DalveterRadius.control),
                        enabled = !busy && checklist.size < ReleaseV1PreparationStore.MAX_ITEMS,
                        isError = invalid,
                    )
                    if (invalid) Text("До 100 символов, одна строка", color = MaterialTheme.colorScheme.error)
                    ReleaseV103PrimaryAction(
                        label = "Добавить",
                        onClick = {
                            val title = draft
                            change({ store.add(title) }) { draft = "" }
                        },
                        enabled = !busy && !invalid && draft.isNotBlank() && checklist.size < ReleaseV1PreparationStore.MAX_ITEMS,
                    )
                    if (checklist.size >= ReleaseV1PreparationStore.MAX_ITEMS) {
                        Text("В списке уже 100 вещей.", style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
                    }
                }
            }
            if (checklist.isEmpty()) {
                item {
                    DalveterEditorialCard {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (LocalDensity.current.fontScale <= 1.4f) {
                                ReleaseV104RenderedIcon("preparation", Modifier.size(64.dp))
                            }
                            Text(
                                text = "Добавьте первую вещь для выезда.",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.ink,
                            )
                            Text(
                                text = "Список сохраняется локально на устройстве и работает без сети.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.mutedInk,
                            )
                        }
                    }
                }
            }
            items(checklist, key = { it.id }) { item ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(DalveterRadius.control),
                    color = if (item.taken) surfaces.cardSubtle else surfaces.cardElevated,
                    shadowElevation = if (item.taken) DalveterElevation.flat else surfaces.cardShadow,
                    border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp),
                    ) {
                        Row(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .toggleable(
                                    value = item.taken,
                                    enabled = !busy,
                                    role = Role.Checkbox,
                                    onValueChange = { taken -> change({ store.setTaken(item.id, taken) }) },
                                )
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = item.taken, onCheckedChange = null, enabled = !busy)
                            Text(
                                text = item.title,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (item.taken) tokens.mutedInk else tokens.ink,
                                textDecoration = if (item.taken) TextDecoration.LineThrough else TextDecoration.None,
                            )
                        }
                        IconButton(
                            onClick = { editingId = item.id; editingOriginal = item.title; editingDraft = item.title },
                            enabled = !busy,
                            modifier = Modifier.size(48.dp).testTag("v129-preparation-rename-${item.id}"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Переименовать ${item.title}", tint = tokens.mutedInk)
                        }
                        IconButton(
                            onClick = { change({ store.delete(item.id) }) },
                            enabled = !busy,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Удалить ${item.title}",
                                tint = tokens.mutedInk,
                            )
                        }
                    }
                }
            }
            item {
                DalveterEditorialCard {
                    OutlinedButton(
                        onClick = { templatesExpanded = !templatesExpanded },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v1-preparation-templates"),
                    ) { Text(if (templatesExpanded) "Скрыть шаблоны" else "Шаблоны сборов") }
                    if (templatesExpanded) {
                        ReleaseV1PreparationTemplates.presets.forEach { preset ->
                            OutlinedButton(
                                onClick = {
                                    change({ store.applyTemplate(preset.items) }) {
                                        statusNote = "Все пункты шаблона есть в списке."
                                    }
                                },
                                enabled = !busy && checklist.size < ReleaseV1PreparationStore.MAX_ITEMS,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .testTag("v1-preparation-template-${preset.id}"),
                            ) { Text(preset.label) }
                        }
                    }
                }
            }
        }
    }
    editingId?.let { id ->
        val current = checklist.singleOrNull { it.id == id }
        val conflict = ready && current?.title != editingOriginal
        val invalidEdit = editingDraft.length > ReleaseV1PreparationStore.MAX_TITLE ||
            editingDraft.any { it.isISOControl() }
        AlertDialog(
            onDismissRequest = { if (!busy) editingId = null },
            title = { Text("Переименовать") },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editingDraft,
                        onValueChange = { editingDraft = it.take(ReleaseV1PreparationStore.MAX_TITLE + 1) },
                        modifier = Modifier.fillMaxWidth().testTag("v129-preparation-rename-input"),
                        label = { Text("Название") }, singleLine = true,
                        enabled = !busy, isError = invalidEdit,
                    )
                    if (invalidEdit) Text("До 100 символов, одна строка", color = MaterialTheme.colorScheme.error)
                    if (!ready && !busy) {
                        Text(problem ?: "Обновите список перед повтором.", color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = { if (!busy) scope.launch { refresh() } },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v129-preparation-rename-refresh")) {
                            Text("Обновить список")
                        }
                    }
                    if (conflict) Text("Название изменилось или вещь удалена. Закройте окно и откройте нужную вещь заново.",
                        color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val original = editingOriginal
                    val title = editingDraft
                    change({ store.rename(id, original, title) }) { editingId = null; statusNote = "Название сохранено." }
                }, enabled = ready && !busy && !conflict && !invalidEdit && editingDraft.isNotBlank() && editingDraft.trim() != editingOriginal,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("v129-preparation-rename-save")) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { if (!busy) editingId = null }, enabled = !busy,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("v129-preparation-rename-cancel")) { Text("Отмена") }
            },
        )
    }
}
