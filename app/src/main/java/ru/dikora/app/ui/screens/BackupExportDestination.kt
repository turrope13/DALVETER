package ru.dikora.app.ui.screens

import android.net.Uri
import ru.dikora.app.data.backup.BackupPlan

internal sealed interface BackupExportDestination {
    data class Retry(val plan: BackupPlan) : BackupExportDestination
    data class Write(val plan: BackupPlan, val uri: Uri) : BackupExportDestination
    data object Cancelled : BackupExportDestination
    data object SnapshotUnavailable : BackupExportDestination
}

internal fun backupExportDestination(plan: BackupPlan?, uri: Uri?, armed: BackupPlan? = plan): BackupExportDestination = when {
    uri == null -> BackupExportDestination.Cancelled
    plan == null -> BackupExportDestination.SnapshotUnavailable
    else -> BackupExportDestination.Write(plan, uri)
}

internal fun launchBackupExportDestination(launch: () -> Unit): String? {
    launch()
    return null
}
