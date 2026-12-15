package ru.dikora.app.data.map

/** Persist removal from the index before unlinking the map. A failed unlink attempts to
 * restore the original index. A process crash between operations can leave an orphan file,
 * never an intentionally deleted file still advertised as successfully indexed. */
internal object MapRemovalTransaction {
    fun remove(commitIndex: () -> Unit, deleteFile: () -> Boolean, rollbackIndex: () -> Unit) {
        commitIndex() // no destructive I/O if the index update fails
        try {
            check(deleteFile()) { "Не удалось удалить локальный файл карты." }
        } catch (failure: Exception) {
            try {
                rollbackIndex()
            } catch (rollback: Exception) {
                failure.addSuppressed(rollback)
                throw IllegalStateException("Удаление карты не подтверждено; индекс не удалось восстановить. Локальный файл требует проверки.", failure)
            }
            throw failure
        }
    }
}
