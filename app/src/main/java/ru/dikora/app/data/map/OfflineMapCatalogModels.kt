package ru.dikora.app.data.map

enum class OfflineMapState {
    CANDIDATE,
    VERIFYING,
    HEADER_VALID,
    RENDERER_OPENED,
    RENDER_VERIFIED,
    OPEN_FAILED
}

/** An app-owned map file. RENDERER_OPENED means the Mapsforge reader parsed its header, not full-file integrity. */
data class OfflineMapCatalogEntry(
    val id: String,
    val displayName: String,
    val byteCount: Long,
    val sha256: String,
    val importedAtEpochMillis: Long,
    val state: OfflineMapState = OfflineMapState.CANDIDATE,
    val stateMessage: String? = null,
    val formatVersion: Int? = null,
    val coverage: OfflineMapCoverage? = null,
    val mapDateEpochMillis: Long? = null,
    val createdBy: String? = null,
    val sourceComment: String? = null,
    val attribution: String? = null
)

data class OfflineMapCatalogSnapshot(
    val entries: List<OfflineMapCatalogEntry>,
    val activeMapId: String?,
    val totalBytes: Long,
    /** Preserve an unavailable selection so the UI never silently switches it to a network source. */
    val requestedActiveMapId: String? = activeMapId
) {
    val activeMap: OfflineMapCatalogEntry? get() = entries.firstOrNull {
        it.id == activeMapId && (it.state == OfflineMapState.RENDERER_OPENED || it.state == OfflineMapState.RENDER_VERIFIED)
    }
}

