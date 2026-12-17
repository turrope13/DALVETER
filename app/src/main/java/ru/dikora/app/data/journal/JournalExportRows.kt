package ru.dikora.app.data.journal

/** Room rows only; independent gear data and media files are not part of this snapshot. */
internal data class JournalExportRows(val outing: OutingWithEvents, val photos: List<JournalPhotoEntity>)

internal suspend fun readJournalExportRows(
    outingId: String,
    readTogether: suspend (suspend () -> JournalExportRows?) -> JournalExportRows?,
    loadOuting: suspend (String) -> OutingWithEvents?,
    loadPhotos: suspend (String) -> List<JournalPhotoEntity>
): JournalExportRows? {
    val outing = loadOuting(outingId) ?: return null
    return JournalExportRows(outing, loadPhotos(outingId))
}
