package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.core.*

@Composable
fun WorkspaceShortcutPanel(onOpen: (WorkspaceShortcut) -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { WorkspaceShortcutStore(context) }
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(defaultWorkspaceShortcuts) }
    var draftNames by rememberSaveable { mutableStateOf<String?>(null) }
    val draft = draftNames?.let { raw -> raw.split(",").mapNotNull { name -> WorkspaceShortcut.entries.firstOrNull { it.name == name } }.distinct().take(6) }
    fun updateDraft(values: List<WorkspaceShortcut>?) { draftNames = values?.joinToString(",") { it.name } }
    var density by remember { mutableStateOf(WorkspaceDensity.STANDARD) }
    var draftDensityName by rememberSaveable { mutableStateOf(WorkspaceDensity.STANDARD.name) }
    val draftDensity = decodeWorkspaceDensity(draftDensityName)
    var loadedSnapshot by remember(store) { mutableStateOf<WorkspaceSettingsSnapshot?>(null) }
    var baselineCaptured by rememberSaveable { mutableStateOf(false) }
    var baselineShortcuts by rememberSaveable { mutableStateOf<String?>(null) }
    var baselineDensity by rememberSaveable { mutableStateOf<String?>(null) }
    val baseline = if (baselineCaptured) WorkspaceSettingsSnapshot(baselineShortcuts, baselineDensity) else null
    var revision by remember { mutableIntStateOf(0) }
    val ready = loadedSnapshot != null
    var saving by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf(false) }
    var writeNotConfirmed by rememberSaveable { mutableStateOf(false) }
    fun adoptSnapshot(snapshot: WorkspaceSettingsSnapshot) {
        selected = snapshot.shortcuts
        density = snapshot.density
        loadedSnapshot = snapshot
    }
    fun captureBaseline(snapshot: WorkspaceSettingsSnapshot) {
        baselineShortcuts = snapshot.shortcutsRaw
        baselineDensity = snapshot.densityRaw
        baselineCaptured = true
    }
    fun closeEditor() {
        updateDraft(null)
        baselineCaptured = false
        writeNotConfirmed = false
    }
    LaunchedEffect(store, revision) {
        loadedSnapshot = null
        loadError = false
        try {
            adoptSnapshot(withContext(Dispatchers.IO) { store.loadSnapshot() })
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { loadError = true }
    }
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
      val columns = workspaceShortcutColumns(maxWidth.value, fontScale, density)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        selected.chunked(columns).forEach { group ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            group.forEach { shortcut ->
                OutlinedButton(onClick = { onOpen(shortcut) }, modifier = Modifier.weight(1f).heightIn(min = workspaceShortcutMinimumHeight(density, fontScale).dp)) { Text(shortcut.label) }
            }
            repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
          }
        }
      }
    }
    TextButton(onClick = {
        loadedSnapshot?.let { current ->
            captureBaseline(current)
            updateDraft(selected); draftDensityName = density.name; writeNotConfirmed = false
        }
    }, enabled = ready && !saving) { Text("Настроить инструменты") }
    if (!ready) Text(if (loadError) "Настройки не прочитаны; показаны временные инструменты." else "Чтение настроек…", style = MaterialTheme.typography.bodySmall)
    if (loadError && draft == null) {
        Text("Не удалось прочитать настройки.", color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        TextButton(onClick = { revision++ }, enabled = !saving) { Text("Обновить настройки") }
    }
    draft?.let { values ->
        val conflict = loadedSnapshot?.takeIf { it != baseline }
        AlertDialog(onDismissRequest = { if (!saving) closeEditor() }, title = { Text("Мои инструменты") },
            text = {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = workspaceShortcutEditorStacked(maxWidth.value, fontScale)
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    if (conflict != null) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Настройки изменились. Ваш черновик сохранён.",
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite })
                            Text("Сохранённый порядок: ${conflict.shortcuts.joinToString(" → ") { it.label }}")
                            Text("Сохранённый размер кнопок: ${conflict.density.label}")
                            Text("Можно оставить черновик и затем подтвердить его кнопкой «Сохранить».")
                            TextButton(onClick = { captureBaseline(conflict); writeNotConfirmed = false },
                                enabled = !saving, modifier = Modifier.fillMaxWidth()) { Text("Оставить мой черновик") }
                            TextButton(onClick = { closeEditor(); revision++ },
                                enabled = !saving, modifier = Modifier.fillMaxWidth()) { Text("Отменить правки и обновить") }
                        }
                        HorizontalDivider()
                    } else if (loadError) {
                        Text("Не удалось прочитать настройки. Черновик сохранён; повторите чтение.",
                            color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        TextButton(onClick = { revision++ }, enabled = !saving) { Text("Повторить чтение") }
                    } else if (writeNotConfirmed) {
                        Text("Не удалось подтвердить сохранение. Черновик сохранён; можно повторить попытку.",
                            color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    Text("Размер кнопок", style = MaterialTheme.typography.titleSmall)
                    Column(Modifier.selectableGroup()) {
                        WorkspaceDensity.entries.forEach { option ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .selectable(selected = draftDensity == option, enabled = !saving,
                                        role = Role.RadioButton, onClick = { draftDensityName = option.name })
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = draftDensity == option, onClick = null, enabled = !saving)
                                Text(option.label, modifier = Modifier.padding(start = 12.dp).weight(1f))
                            }
                        }
                    }
                    HorizontalDivider()
                    Text("Готовые профили", style = MaterialTheme.typography.titleSmall)
                    WorkspacePreset.entries.forEach { preset ->
                        TextButton(onClick = { updateDraft(preset.shortcuts) }, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
                            Text(preset.label + if (values == preset.shortcuts) " ✓" else "")
                        }
                    }
                    HorizontalDivider()
                    Text("Порядок на главной", style = MaterialTheme.typography.titleSmall)
                    if (values.isEmpty()) Text("Выберите хотя бы один инструмент, чтобы сохранить.",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    values.forEachIndexed { index, shortcut ->
                        if (stacked) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Text("${index + 1}. ${shortcut.label}")
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { updateDraft(moveWorkspaceShortcut(values, index, -1)) }, enabled = !saving && index > 0, modifier = Modifier.weight(1f)) { Text("Выше") }
                                    TextButton(onClick = { updateDraft(moveWorkspaceShortcut(values, index, 1)) }, enabled = !saving && index < values.lastIndex, modifier = Modifier.weight(1f)) { Text("Ниже") }
                                }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("${index + 1}. ${shortcut.label}", modifier = Modifier.weight(1f))
                                TextButton(onClick = { updateDraft(moveWorkspaceShortcut(values, index, -1)) }, enabled = !saving && index > 0) { Text("Выше") }
                                TextButton(onClick = { updateDraft(moveWorkspaceShortcut(values, index, 1)) }, enabled = !saving && index < values.lastIndex) { Text("Ниже") }
                            }
                        }
                    }
                    HorizontalDivider()
                    Text("Выберите от 1 до 6 инструментов")
                    WorkspaceShortcut.entries.forEach { shortcut ->
                        val checked = shortcut in values
                        val enabled = !saving && (checked || values.size < 6)
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .toggleable(value = checked, enabled = enabled, role = Role.Checkbox,
                                    onValueChange = { selected -> updateDraft(if (selected) values + shortcut else values - shortcut) })
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, enabled = enabled, onCheckedChange = null)
                            Text(shortcut.label, modifier = Modifier.padding(start = 12.dp).weight(1f))
                        }
                    }
                }
                }
            },
            confirmButton = {
                TextButton(enabled = ready && baseline != null && values.isNotEmpty() && !saving && baseline == loadedSnapshot, onClick = {
                    val expected = baseline ?: return@TextButton
                    val densityToSave = draftDensity
                    saving = true
                    scope.launch {
                        try {
                            when (val result = withContext(Dispatchers.IO) { store.saveForEditor(expected, values, densityToSave) }) {
                                WorkspaceSettingsSaveResult.Saved -> {
                                    adoptSnapshot(WorkspaceSettingsSnapshot(values.joinToString(",") { it.name }, densityToSave.name))
                                    closeEditor(); revision++
                                }
                                is WorkspaceSettingsSaveResult.Conflict -> {
                                    adoptSnapshot(result.current)
                                    writeNotConfirmed = false
                                }
                                WorkspaceSettingsSaveResult.NotConfirmed -> writeNotConfirmed = true
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (_: Exception) { writeNotConfirmed = true }
                        finally { saving = false }
                    }
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(enabled = !saving, onClick = ::closeEditor) { Text("Отмена") } }
        )
    }
}
