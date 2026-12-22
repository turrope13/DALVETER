package ru.dikora.app.data.core

import ru.dikora.app.data.backup.withRestoreDocumentWrite
import android.annotation.SuppressLint
import android.content.Context

internal sealed interface WorkspaceSettingsSaveResult {
    data object Saved : WorkspaceSettingsSaveResult
    data class Conflict(val current: WorkspaceSettingsSnapshot) : WorkspaceSettingsSaveResult
    data object NotConfirmed : WorkspaceSettingsSaveResult
}

class WorkspaceShortcutStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("dikora_workspace_v1", Context.MODE_PRIVATE)
    internal fun loadSnapshot(): WorkspaceSettingsSnapshot = synchronized(LOCK) { readWorkspaceSettings(prefs.all) }
    fun load(): List<WorkspaceShortcut> = loadSnapshot().shortcuts
    fun loadDensity(): WorkspaceDensity = loadSnapshot().density
    fun loadSettings(): Pair<List<WorkspaceShortcut>, WorkspaceDensity> = loadSnapshot().let { it.shortcuts to it.density }

    /** Keep old API for callers without an editor; still serialize within the process. */
    fun save(values: List<WorkspaceShortcut>, density: WorkspaceDensity? = null): Boolean {
        val snapshot = loadSnapshot()
        return saveIfUnchanged(snapshot, values, density ?: snapshot.density)
    }

    internal fun saveIfUnchanged(expected: WorkspaceSettingsSnapshot, values: List<WorkspaceShortcut>, density: WorkspaceDensity): Boolean =
        saveForEditor(expected, values, density) == WorkspaceSettingsSaveResult.Saved

    // commit() is intentional: the synchronous boolean result is required to
    // distinguish Saved vs NotConfirmed for the editor's save flow (apply() is fire-and-forget).
    @SuppressLint("ApplySharedPref")
    internal fun saveForEditor(
        expected: WorkspaceSettingsSnapshot, values: List<WorkspaceShortcut>, density: WorkspaceDensity
    ): WorkspaceSettingsSaveResult = withRestoreDocumentWrite({ WorkspaceSettingsSaveResult.NotConfirmed }) {
        synchronized(LOCK) {
            val current = readWorkspaceSettings(prefs.all)
            when {
                expected != current -> WorkspaceSettingsSaveResult.Conflict(current)
                !workspaceSettingsEditAllowed(expected, current, values) -> WorkspaceSettingsSaveResult.NotConfirmed
                prefs.edit().putString("shortcuts", values.joinToString(",") { it.name })
                    .putString("density", density.name).commit() -> WorkspaceSettingsSaveResult.Saved
                else -> WorkspaceSettingsSaveResult.NotConfirmed
            }
        }
    }

    private companion object { val LOCK = Any() }
}
