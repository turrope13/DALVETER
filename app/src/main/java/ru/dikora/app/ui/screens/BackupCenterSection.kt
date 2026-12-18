package ru.dikora.app.ui.screens

import ru.dikora.app.R
import androidx.compose.ui.res.painterResource
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ru.dikora.app.data.backup.BackupArchiveManager
import ru.dikora.app.data.backup.BackupPlan
import ru.dikora.app.data.backup.BackupRestoreMode
import ru.dikora.app.data.backup.BackupValidationReport
import ru.dikora.app.data.backup.BackupValidationStatus
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DikoraTokens
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun BackupCenterScreen(onBack: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = DikoraTokens.pageGutter, vertical = DikoraTokens.spaceSmall),
            verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)
        ) {
            DikoraModuleHeader(
                title = "Резервное копирование",
                subtitle = "Создание и проверка архива данных",
                icon = Icons.Rounded.CloudUpload,
                onBack = onBack
            )
            BackupCenterSection()
        }
    }
}

/** Current product surface: local archive creation and full validation; unsafe restore/merge remain disabled. */
@Composable
internal fun BackupCenterSection() {
    val context = LocalContext.current.applicationContext
    val manager = remember(context) { BackupArchiveManager(context) }
    val scope = rememberCoroutineScope()
    var plan by remember { mutableStateOf<BackupPlan?>(null) }
    var showPreview by remember { mutableStateOf(false) }
    var previewNotice by remember { mutableStateOf<String?>(null) }
    // Never persist reviewed archive data or carry permission to use a result across recreation.
    var armedExportPlan by remember { mutableStateOf<BackupPlan?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Резервная копия создаётся локально и сохраняется только в выбранное вами место.") }
    var latestReport by remember { mutableStateOf<BackupValidationReport?>(null) }
    var diagnosticLimit by remember { mutableStateOf(20) }
    val sessionHistory = remember { mutableStateListOf<String>() }

    fun addHistory(message: String) {
        sessionHistory.add(0, message)
        while (sessionHistory.size > 5) sessionHistory.removeAt(sessionHistory.lastIndex)
    }

    fun writeArchive(uri: Uri?) {
        val armed = armedExportPlan
        armedExportPlan = null
        val destination = backupExportDestination(plan, uri, armed)
        when (destination) {
            is BackupExportDestination.Retry -> {
                busy = false
                plan = destination.plan
                status = "Создание отменено. Локальные записи не изменены. Можно вернуться к просмотренному составу копии."
                previewNotice = null
                showPreview = false
                addHistory("${Date()} · создание отменено")
                return
            }
            BackupExportDestination.Cancelled -> {
                busy = false
                status = "Выбор места отменён. Локальные записи не изменены."
                return
            }
            BackupExportDestination.SnapshotUnavailable -> {
                busy = false
                status = "Место было выбрано, но экспорт не начался: состав архива больше недоступен. " +
                    "Выбранный документ может остаться пустым. Нажмите «Создать копию» и заново выберите место."
                addHistory("${Date()} · экспорт не начался")
                return
            }
            is BackupExportDestination.Write -> Unit
        }
        val selected = destination.plan
        busy = true
        latestReport = null
        status = "Создаём и проверяем временный архив, затем сверяем запись в выбранном хранилище…"
        scope.launch {
            try {
                manager.writeTo(destination.uri, selected)
                status = "Архив проверен до записи, затем подтверждено совпадение всех байтов (SHA-256). Полнота и согласованность данных не гарантированы; восстановление остаётся заблокированным."
                addHistory("${Date()} · контрольное чтение пройдено (${selected.preview.modules.sumOf { it.recordCount }} записей, ${selected.preview.photoCount} фото)")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                status = "Экспорт не подтверждён: ${error.message ?: "ошибка записи"}. Проверьте выбранное хранилище; частичный документ может остаться."
                addHistory("${Date()} · ошибка экспорта")
            } finally {
                busy = false
                plan = null
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri -> writeArchive(uri) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var selectedRestoreMode by remember { mutableStateOf(BackupRestoreMode.MERGE_ADD_NEW) }

    fun executeRestore(uri: Uri, mode: BackupRestoreMode) {
        busy = true
        status = "Проверяем архив и шлюз безопасности…"
        scope.launch {
            try {
                val result = manager.restore(uri, mode)
                if (result.isSuccess) {
                    val outcome = result.getOrThrow()
                    val backupNotice = outcome.preRestoreBackupPath?.let { "Автокопия: ${File(it).name}. " } ?: ""
                    status = when (outcome.status) {
                        ru.dikora.app.data.backup.BackupRestoreExecutionStatus.SUCCESS -> {
                            "Восстановление успешно завершено: ${outcome.journalOutingsRestored} выездов, " +
                            "${outcome.placesRestored} мест, ${outcome.gearItemsRestored} предметов снаряжения, " +
                            "${outcome.plannerPlansRestored} планов, погода (${outcome.weatherLocationsRestored}/${outcome.weatherObservationsRestored}), " +
                            "безопасность (${outcome.safetyPlansRestored}/${outcome.safetyContactsRestored}), " +
                            "${outcome.communityDraftsRestored} черновиков, ${outcome.aiConversationsRestored} диалогов AI, " +
                            "${outcome.knowledgeRecordsRestored} заметок знаний, ${outcome.photosRestored} фото. $backupNotice"
                        }
                        ru.dikora.app.data.backup.BackupRestoreExecutionStatus.PARTIAL -> {
                            "Восстановление завершено частично (есть предупреждения/пропущенные данные): ${outcome.warnings.joinToString("; ")}. $backupNotice"
                        }
                        ru.dikora.app.data.backup.BackupRestoreExecutionStatus.FAILED -> {
                            "Восстановление не удалось: ${outcome.errorMessage ?: outcome.warnings.joinToString("; ")}. $backupNotice"
                        }
                    }
                    addHistory("${Date()} · восстановление ${outcome.status} (${mode.name})")
                } else {
                    val err = result.exceptionOrNull()?.message ?: "неизвестная ошибка"
                    status = "Восстановление отклонено: $err"
                    addHistory("${Date()} · отказ восстановления")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                status = "Ошибка при восстановлении: ${error.message ?: "сбой операции"}. Состояние данных требует проверки."
                addHistory("${Date()} · сбой восстановления")
            } finally {
                busy = false
                showRestoreDialog = false
                pendingRestoreUri = null
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            status = "Выбор архива для восстановления отменён."
            addHistory("${Date()} · восстановление отменено")
        } else {
            pendingRestoreUri = uri
            showRestoreDialog = true
        }
    }

    fun withPreviousVerification(message: String): String =
        if (latestReport == null) message else "$message Ниже показан предыдущий результат."

    val verifyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            busy = false
            status = withPreviousVerification("Выбор архива отменён.")
            addHistory("${Date()} · проверка отменена")
        } else {
            busy = true
            latestReport = null
            diagnosticLimit = 20
            status = "Проверяем структуру, SHA-256, JSON и фотографии…"
            scope.launch {
                try {
                    val report = manager.validate(uri)
                    latestReport = report
                    status = when (report.status) {
                        BackupValidationStatus.VALID -> "Архив проверен: VALID (все модули и связи подтверждены)."
                        BackupValidationStatus.VALID_WITH_WARNINGS -> "Архив читается, но содержит ограничения (${report.archiveCompleteness ?: "PARTIAL"}) и не даёт гарантии полного восстановления."
                        BackupValidationStatus.INVALID -> "Архив повреждён или не соответствует формату. Данные приложения не изменены."
                        BackupValidationStatus.UNSUPPORTED_VERSION -> "Версия архива не поддерживается. Данные приложения не изменены."
                    }
                    addHistory("${Date()} · проверка ${report.status} (${report.archiveCompleteness ?: "PARTIAL"})")
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    latestReport = null
                    status = "Не удалось прочитать архив: ${error.message ?: "ошибка чтения"}. Данные приложения не изменены."
                    addHistory("${Date()} · ошибка проверки")
                } finally {
                    busy = false
                }
            }
        }
    }

    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Перенос данных и резервная копия", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Архив частичный. Содержимое можно проверить перед сохранением. Встроенный каталог и внешний прогноз погоды в архив не входят.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Храните архив в защищённом месте. В нём могут быть координаты, контакты, заметки и фотографии. Место сохранения выбираете вы.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight), modifier = Modifier.fillMaxWidth()) {
                Button(enabled = !busy, onClick = {
                    busy = true
                    status = "Собираем состав и оцениваем размер…"
                    scope.launch {
                        try {
                            plan = manager.prepare()
                            previewNotice = null
                            showPreview = true
                            status = "Проверьте состав перед сохранением."
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            plan = null
                            status = "Экспорт недоступен: ${error.message ?: "не удалось прочитать хранилища"}. Исходные данные не изменены."
                            addHistory("${Date()} · экспорт недоступен")
                        } finally {
                            busy = false
                        }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Создать копию") }
                if (plan != null && !showPreview && !busy) {
                    OutlinedButton(onClick = { showPreview = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Вернуться к составу копии")
                    }
                }
                OutlinedButton(enabled = !busy, onClick = {
                    busy = true
                    status = withPreviousVerification("Выберите архив для проверки.")
                    try {
                        verifyLauncher.launch(arrayOf("*/*"))
                    } catch (_: ActivityNotFoundException) {
                        busy = false
                        status = withPreviousVerification("Не удалось открыть выбор архива. Проверьте доступность системного выбора файлов и повторите.")
                        addHistory("${Date()} · выбор архива недоступен")
                    } catch (_: SecurityException) {
                        busy = false
                        status = withPreviousVerification("Система не разрешила выбрать архив. Проверьте ограничения доступа и повторите.")
                        addHistory("${Date()} · доступ к выбору архива отклонён")
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Проверить архив") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    enabled = false,
                    onClick = { restoreLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                ) {
                    Icon(painterResource(R.drawable.dv_action_refresh), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Восстановить из архива (временно отключено)")
                }
            }
            Text("Восстановление временно недоступно. Даже успешно проверенный архив не означает, что восстановление данных уже поддерживается.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            latestReport?.let { report ->
                BackupValidationResultCard(report, diagnosticLimit) { diagnosticLimit += 20 }
            }
            if (sessionHistory.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text("Операции в этой сессии", fontWeight = FontWeight.SemiBold)
                sessionHistory.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }

    if (showPreview && plan != null) {
        val preview = plan!!.preview
        AlertDialog(
            onDismissRequest = { showPreview = false; plan = null },
            title = { Text("Состав локального архива") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    previewNotice?.let { Text(it, color = MaterialTheme.colorScheme.tertiary) }
                    Text("Снимок: ${preview.createdAt}")
                    val completeCount = preview.modules.count { it.exportStatus == ru.dikora.app.data.backup.PortableDataStatus.COMPLETE }
                    val partialCount = preview.modules.count { it.exportStatus == ru.dikora.app.data.backup.PortableDataStatus.PARTIAL }
                    val unsupportedCount = preview.modules.count { it.exportStatus == ru.dikora.app.data.backup.PortableDataStatus.UNSUPPORTED }
                    Text("Статус архива: ${preview.exportStatus} (модули: COMPLETE $completeCount · PARTIAL $partialCount · UNSUPPORTED $unsupportedCount)")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Полнота: ${preview.coverage}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text("Согласованность: ${preview.consistency}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text("Целостность: ${preview.integrity}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                    Text("Portable-записей: ${preview.portableRecordCount} · связей: ${preview.relationshipCount}")
                    Text("Оценка размера источников: ${formatBytes(preview.estimatedBytes)} · фотографий: ${preview.photoCount} · offline-карт: ${preview.offlineMapCount}")
                    preview.modules.forEach { module ->
                        Text("${module.id}: исходных ${module.recordCount} · portable ${module.portableRecordCount ?: "н/д"} · ${module.exportStatus ?: "PARTIAL"}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Для создания проверенной копии требуется свободное место во внутреннем хранилище. Архивы больше 512 МиБ выходят за текущий лимит подготовки восстановления. Восстановление отключено.", style = MaterialTheme.typography.bodySmall)
                    Text("Внимание к приватности: архив не зашифрован и может содержать ваши точные координаты, личные контакты, фотографии и черновики сообщений.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    preview.warnings.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary) }
                    Text("Это best-effort экспорт, не гарантированный согласованный snapshot. Продолжить?", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    armedExportPlan = plan ?: return@TextButton
                    showPreview = false
                    busy = true
                    val timestamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
                    val failure = launchBackupExportDestination { saveLauncher.launch("DALVETER-$timestamp.dikora-backup") }
                    if (failure != null) {
                        armedExportPlan = null
                        busy = false
                        previewNotice = failure
                        showPreview = true
                    }
                }) { Text("Выбрать место") }
            },
            dismissButton = { TextButton(onClick = { showPreview = false; plan = null }) { Text("Отмена") } }
        )
    }

    if (showRestoreDialog && pendingRestoreUri != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) { showRestoreDialog = false; pendingRestoreUri = null } },
            title = { Text("Восстановление данных", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Архив будет проверен на целостность перед изменением хранилищ. Перед применением автоматически создаётся страховочная копия текущего состояния.", style = MaterialTheme.typography.bodySmall)
                    Text("Выберите режим восстановления:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedRestoreMode == BackupRestoreMode.MERGE_ADD_NEW,
                            onClick = { selectedRestoreMode = BackupRestoreMode.MERGE_ADD_NEW }
                        )
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text("Объединить записи", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            Text("Добавить только новые записи по стабильным ID, сохранив текущие", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedRestoreMode == BackupRestoreMode.FULL_REPLACE,
                            onClick = { selectedRestoreMode = BackupRestoreMode.FULL_REPLACE }
                        )
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text("Полное замещение", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            Text("Заменить данные содержимым архива (с автокопией текущих)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = { pendingRestoreUri?.let { executeRestore(it, selectedRestoreMode) } }
                ) {
                    Text(if (busy) "Восстановление…" else "Применить")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !busy,
                    onClick = { showRestoreDialog = false; pendingRestoreUri = null }
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}

private fun formatBytes(value: Long): String = when {
    value >= 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.2f GiB", value / (1024.0 * 1024.0 * 1024.0))
    value >= 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MiB", value / (1024.0 * 1024.0))
    value >= 1024L -> String.format(Locale.ROOT, "%.1f KiB", value / 1024.0)
    else -> "$value B"
}

@Composable
internal fun BackupValidationResultCard(report: BackupValidationReport, diagnosticLimit: Int, onShowMore: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Результат проверки архива", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(when (report.status) {
                BackupValidationStatus.VALID -> "Проверка пройдена"
                BackupValidationStatus.VALID_WITH_WARNINGS -> "Есть ограничения"
                BackupValidationStatus.INVALID -> "Архив не прошёл проверку"
                BackupValidationStatus.UNSUPPORTED_VERSION -> "Версия не поддерживается"
            }, style = MaterialTheme.typography.titleSmall, color = if (report.status == BackupValidationStatus.VALID) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            Text("Архив: ${report.archiveCompleteness ?: "v1/не указан"} · ${report.status}", style = MaterialTheme.typography.bodySmall)
            val unsupported = report.status == BackupValidationStatus.UNSUPPORTED_VERSION
            val rejected = report.status == BackupValidationStatus.INVALID
            if (!rejected) {
                val dateLabel = if (unsupported) "Дата по манифесту" else "Создан"
                Text("$dateLabel: ${report.createdAt ?: "не указан"}", style = MaterialTheme.typography.bodySmall)
            }
            if (rejected) {
                // Rejected archives may return before observed counts and verification stages are available.
                Text("Состав и полная целостность архива не подтверждены.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Восстановление из этого архива заблокировано.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            } else if (unsupported) {
                // The version gate can return before any detailed checks or counts are available.
                Text("Полная проверка не завершена. Контрольные суммы, медиа, связи и состав архива не подтверждены.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Формат: ${report.formatCompatibility}", style = MaterialTheme.typography.bodySmall)
                Text("Готовность: ${report.restoreReadiness}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Полнота: ${report.coverage}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text("Согласованность: ${report.consistency}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text("Целостность: ${report.integrity}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Формат: ${report.formatCompatibility}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Text("Связи: ${report.relationshipIntegrity}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Text("Готовность: ${report.restoreReadiness}", style = MaterialTheme.typography.bodySmall, color = if (report.restoreReadiness == ru.dikora.app.data.backup.BackupRestoreReadiness.BLOCKED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary)
                }
                Text("Проверки целостности и безопасности", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Структура ZIP: ${report.archiveStructure}", style = MaterialTheme.typography.bodySmall)
                    Text("CRC-32: ${report.crcIntegrity}", style = MaterialTheme.typography.bodySmall)
                    Text("SHA-256: ${report.sha256Integrity}", style = MaterialTheme.typography.bodySmall)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Медиа: ${report.mediaValidation}", style = MaterialTheme.typography.bodySmall)
                    Text("Контракт: ${report.dataContract}", style = MaterialTheme.typography.bodySmall)
                    Text("Связи: ${report.relationshipValidation}", style = MaterialTheme.typography.bodySmall)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Лимиты ресурсов: ${report.resourceLimits}", style = MaterialTheme.typography.bodySmall)
                    Text("Общий итог: ${report.overallVerification}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = if (report.overallVerification == ru.dikora.app.data.backup.BackupVerificationStatus.VALID) MaterialTheme.colorScheme.primary else if (report.overallVerification == ru.dikora.app.data.backup.BackupVerificationStatus.INVALID) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary)
                }
                val completeCount = report.modules.count { it.exportStatus == ru.dikora.app.data.backup.PortableDataStatus.COMPLETE }
                val partialCount = report.modules.count { it.exportStatus == ru.dikora.app.data.backup.PortableDataStatus.PARTIAL }
                val unsupportedCount = report.modules.count { it.exportStatus == ru.dikora.app.data.backup.PortableDataStatus.UNSUPPORTED }
                val invalidCount = report.modules.count { it.exportStatus == ru.dikora.app.data.backup.PortableDataStatus.INVALID }
                Text("Статусы модулей: COMPLETE $completeCount · PARTIAL $partialCount · UNSUPPORTED $unsupportedCount · INVALID $invalidCount", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                Text("${report.entryCount} файлов · ${formatBytes(report.totalBytes)} · ${report.photoCount} фото · portable-записей ${report.portableRecordCount ?: "н/д"} · связей ${report.relationshipCount ?: "н/д"}", style = MaterialTheme.typography.bodySmall)
                report.modules.forEach { Text("${it.id}: исходных ${it.recordCount} · portable ${it.portableRecordCount ?: "н/д"} · ${it.exportStatus ?: "статус не указан"} · схема ${it.schemaVersion}", style = MaterialTheme.typography.bodySmall) }
            }
            report.portableLimitations.take(8).forEach { Text("Ограничение контракта: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary) }
            report.warnings.take(diagnosticLimit).forEach { Text("Предупреждение: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary) }
            report.errors.take(diagnosticLimit).forEach { err ->
                val category = when {
                    err.contains("ZIP") || err.contains("Central Directory") || err.contains("заголовок") || err.contains("сигнатур") || err.contains("путь") -> "Повреждённая структура ZIP: "
                    err.contains("лимит") || err.contains("превыша") || err.contains("overflow") || err.contains("бомб") || err.contains("много записей") -> "Превышение лимитов ресурсов: "
                    err.contains("зашифрован") || err.contains("AES") || err.contains("шифрован") -> "Неподдерживаемое шифрование: "
                    err.contains("версия") || err.contains("схема") || err.contains("version") -> "Неподдерживаемая версия: "
                    err.contains("Фото") || err.contains("Изображен") || err.contains("Медиа") || err.contains("MIME") || err.contains("pixel flood") -> "Повреждённый медиафайл: "
                    err.contains("JSON") || err.contains("манифест") || err.contains("manifest") || err.contains("контракт") || err.contains("stable ID") -> "Неизвестная структура данных: "
                    else -> "Непроверенная целостность: "
                }
                Text("$category$err", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (report.warnings.size > diagnosticLimit || report.errors.size > diagnosticLimit) {
                Text("Показано предупреждений ${minOf(report.warnings.size, diagnosticLimit)}/${report.warnings.size}, ошибок ${minOf(report.errors.size, diagnosticLimit)}/${report.errors.size}.", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onShowMore) { Text("Показать ещё") }
            }
            Text("Предварительная проверка не изменяет данные устройства.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
