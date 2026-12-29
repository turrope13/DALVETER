package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.gear.ReleaseV1PreparationItem
import ru.dikora.app.data.gear.ReleaseV1PreparationStore

@Composable
fun ReleaseV1PreparationScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { ReleaseV1PreparationStore(context) }
    val scope = rememberCoroutineScope()
    var checklist by remember { mutableStateOf(emptyList<ReleaseV1PreparationItem>()) }
    var draft by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var ready by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    suspend fun refresh() {
        busy = true
        problem = null
        val result = withContext(Dispatchers.IO) { store.load() }
        result.onSuccess { checklist = it; ready = true }
            .onFailure { ready = false; problem = "Не удалось прочитать список. Исходные данные не изменены." }
        busy = false
    }

    fun change(action: () -> Result<List<ReleaseV1PreparationItem>>, afterSuccess: () -> Unit = {}) {
        if (busy || !ready) return
        busy = true
        problem = null
        scope.launch {
            val result = withContext(Dispatchers.IO) { action() }
            result.onSuccess { checklist = it; afterSuccess() }
                .onFailure { ready = false; problem = "Изменение не подтверждено. Обновите список перед повтором." }
            busy = false
        }
    }

    LaunchedEffect(store) { refresh() }
    val invalid = draft.length > ReleaseV1PreparationStore.MAX_TITLE || draft.any { it.isISOControl() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Подготовка", style = MaterialTheme.typography.headlineSmall)
                if (ready) Text("Взято ${checklist.count { it.taken }} из ${checklist.size}", style = MaterialTheme.typography.titleMedium)
            }
        }
        if (busy) item { CircularProgressIndicator() }
        problem?.let { message ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(message, color = MaterialTheme.colorScheme.error)
                    Button(onClick = { scope.launch { refresh() } }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Обновить список")
                    }
                }
            }
        }
        if (ready) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(ReleaseV1PreparationStore.MAX_TITLE + 1) },
                        modifier = Modifier.fillMaxWidth().testTag("v1-preparation-title-input"),
                        label = { Text("Что взять?") },
                        singleLine = true,
                        enabled = !busy && checklist.size < ReleaseV1PreparationStore.MAX_ITEMS,
                        isError = invalid
                    )
                    if (invalid) Text("До 100 символов, одна строка", color = MaterialTheme.colorScheme.error)
                    Button(
                        onClick = {
                            val title = draft
                            change({ store.add(title) }) { draft = "" }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        enabled = !busy && !invalid && draft.isNotBlank() && checklist.size < ReleaseV1PreparationStore.MAX_ITEMS
                    ) { Text("Добавить") }
                    if (checklist.size >= ReleaseV1PreparationStore.MAX_ITEMS) Text("В списке уже 100 вещей.")
                    if (checklist.isEmpty()) Text("Добавьте первую вещь для выезда.")
                }
            }
            items(checklist, key = { it.id }) { item ->
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.weight(1f).heightIn(min = 48.dp).toggleable(
                                value = item.taken, enabled = !busy, role = Role.Checkbox,
                                onValueChange = { taken -> change({ store.setTaken(item.id, taken) }) }
                            ).padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = item.taken, onCheckedChange = null, enabled = !busy)
                            Text(item.title, modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                                textDecoration = if (item.taken) TextDecoration.LineThrough else TextDecoration.None)
                        }
                        IconButton(onClick = { change({ store.delete(item.id) }) }, enabled = !busy) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить ${item.title}")
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
