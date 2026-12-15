package ru.dikora.app.data.core

import ru.dikora.app.data.backup.withRestoreDocumentWrite
import android.content.Context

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
        withRestoreDocumentWrite({ false }) {
            synchronized(LOCK) {
                if (!workspaceSettingsEditAllowed(expected, readWorkspaceSettings(prefs.all), values)) false
                else prefs.edit().putString("shortcuts", values.joinToString(",") { it.name }).putString("density", density.name).commit()
            }
        }

    private companion object { val LOCK = Any() }
}
