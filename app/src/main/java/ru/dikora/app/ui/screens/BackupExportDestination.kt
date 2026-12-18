package ru.dikora.app.ui.screens

import android.content.ActivityNotFoundException
import android.net.Uri
import ru.dikora.app.data.backup.BackupPlan

internal sealed interface BackupExportDestination {
    data class Retry(val plan: BackupPlan) : BackupExportDestination
    data class Write(val plan: BackupPlan, val uri: Uri) : BackupExportDestination
    data object Cancelled : BackupExportDestination
    data object SnapshotUnavailable : BackupExportDestination
}

internal fun backupExportDestination(plan: BackupPlan?, uri: Uri?, armed: BackupPlan? = plan): BackupExportDestination = when {
    uri == null -> if (plan != null && plan === armed) BackupExportDestination.Retry(plan) else BackupExportDestination.Cancelled
    plan == null || plan !== armed -> BackupExportDestination.SnapshotUnavailable
    else -> BackupExportDestination.Write(plan, uri)
}

internal fun launchBackupExportDestination(launch: () -> Unit): String? = try {
    launch()
    null
} catch (_: ActivityNotFoundException) {
    "Не удалось открыть выбор места. Повторите выбор после проверки системного приложения «Файлы»."
} catch (_: SecurityException) {
    "Система запретила выбор места. Проверьте ограничения доступа. Повторите выбор при доступном хранилище."
}
