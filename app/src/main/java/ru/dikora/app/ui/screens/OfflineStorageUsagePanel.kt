package ru.dikora.app.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import ru.dikora.app.data.core.LocalStorageUsage
import ru.dikora.app.data.core.inspectOptionalStorageBatch
import ru.dikora.app.data.core.summarizeStorageUsage
import java.io.File
import java.util.Locale

private data class StorageSnapshot(val availableBytes: Long?, val volumes: List<Pair<String, LocalStorageUsage>>)

@Composable
internal fun OfflineStorageUsagePanel(context: Context) {
    var revision by remember { mutableIntStateOf(0) }
    var snapshot by remember { mutableStateOf<StorageSnapshot?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(context, revision) {
        snapshot = null
        failed = false
        try { snapshot = withContext(Dispatchers.IO) {
            val job = currentCoroutineContext()
            val roots = listOf("Локальные файлы" to context.filesDir, "Кэш" to context.cacheDir,
                "Файлы без автобэкапа" to context.noBackupFilesDir,
                "Базы данных" to File(context.applicationInfo.dataDir, "databases"),
                "Локальные настройки" to File(context.applicationInfo.dataDir, "shared_prefs"))
            val available = context.filesDir.usableSpace.takeIf { it > 0L }
            StorageSnapshot(available, inspectOptionalStorageBatch(roots, checkCancellation = { job.ensureActive() }))
        } } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    fun displayBytes(bytes: Long): String = String.format(Locale.getDefault(), "%.2f МиБ", bytes / 1048576.0)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Память и локальные ресурсы", style = MaterialTheme.typography.titleMedium)
            val data = snapshot
            if (failed) Text("Не удалось прочитать локальные ресурсы. Повторите проверку.", color = MaterialTheme.colorScheme.error)
            else if (data == null) Text("Проверка…")
            else {
                Text("Доступно на разделе приложения: ${data.availableBytes?.let(::displayBytes) ?: "не определено"}")
                val summary = summarizeStorageUsage(data.volumes.map { it.second })
                Text("${if (summary.complete) "Всего в проверенных папках" else "Учтённый минимум"}: ${displayBytes(summary.observedBytes)}", style = MaterialTheme.typography.titleSmall)
                if (summary.incompleteRoots > 0) Text("Неполностью проверенных папок: ${summary.incompleteRoots}", color = MaterialTheme.colorScheme.error)
                data.volumes.forEach { (label, usage) ->
                    if (usage.rootUnavailable) {
                        Text("$label: недоступно", color = MaterialTheme.colorScheme.error)
                    } else {
                        Text("$label: ${if (usage.complete) "" else "учтено "}${displayBytes(usage.observedBytes)} · ${usage.regularFiles} файлов")
                    }
                    if (!usage.complete) {
                        val reasons = buildList {
                            if (usage.overlappingRoot) add("пересекающаяся папка: повторно не учитывается")
                            if (usage.entryLimitReached) add("лимит записей")
                            if (usage.depthLimitReached) add("лимит глубины")
                            if (usage.skippedEntries > 0) add("пропущено: ${usage.skippedEntries}")
                        }
                        Text("Неполный обход: ${reasons.joinToString("; ").ifBlank { "причина не определена" }}.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text("Учтены логические размеры файлов в пяти отдельных папках, включая базы и настройки; это не полный размер приложения. APK, системные и внешние папки не измеряются. Общий лимит обхода — 20 000 записей. Снимок может измениться при записи файлов.", style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = { revision++ }, enabled = data != null || failed, modifier = Modifier.fillMaxWidth()) { Text("Обновить сведения о памяти") }
            Text("Только чтение. Ничего не удаляется.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
