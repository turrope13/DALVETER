package ru.dikora.app.data.core

import java.util.concurrent.CancellationException
import ru.dikora.app.data.backup.withRestoreDocumentWrite

/** Same stable ID sidecar contract for every workspace. No implicit repair or deletion. */
internal class FavoriteIdStore(
    private val lock: Any,
    private val read: () -> List<Any?>,
    private val commit: (List<String>) -> Boolean
) {
    // Ordinary read/write failures retain the Result contract; cancellation and fatal errors do not.
    private inline fun <T> captureStorageFailure(block: () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }

    fun load(): Result<Set<String>> = synchronized(lock) {
        captureStorageFailure {
            buildSet {
                for (value in read()) {
                    val id = (value as? String)?.takeIf(String::isNotBlank)
                        ?: error("В избранном найден некорректный ID.")
                    require(add(id)) { "В избранном повторяются ID." }
                }
            }
        }
    }

    /** Compare only the target membership; concurrent edits to other IDs are preserved. */
    fun setFavorite(id: String, favorite: Boolean, expected: Boolean? = null): Result<Set<String>> =
        withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
            synchronized(lock) {
                if (id.isBlank()) return@synchronized Result.failure(IllegalArgumentException("ID указан неверно."))
                val current = load().getOrElse { return@synchronized Result.failure(it) }
                if (expected != null && (id in current) != expected) {
                    return@synchronized Result.failure(IllegalStateException("Избранное уже изменилось. Обнови данные перед повтором."))
                }
                val updated = if (favorite) current + id else current - id
                // A failed commit can update SharedPreferences memory without persisting to disk.
                // Even a no-op must commit again before reporting a confirmed write.
                val saved = captureStorageFailure { commit(updated.sorted()) }.getOrDefault(false)
                val observed = load().getOrNull()
                if (saved && observed == updated) Result.success(updated)
                else Result.failure(IllegalStateException("Запись избранного на диск не подтверждена. Проверь данные перед повтором."))
            }
        }
}

/** A missing target is different from an unreadable source or conflicting records. */
internal data class FavoriteReferenceReview(val linked: Int, val missing: Int, val ambiguous: Int)

internal fun <T> reviewFavoriteReferences(ids: Set<String>?, rows: List<T>?, id: (T) -> String): FavoriteReferenceReview? {
    if (ids == null || rows == null) return null
    val review = reviewOfflineRecords(rows, id)
    val resolved = review.records.mapTo(hashSetOf(), id)
    val existing = rows.mapTo(hashSetOf(), id)
    var linked = 0
    var missing = 0
    var ambiguous = 0
    for (key in ids) when {
        key.isBlank() -> ambiguous++
        key in resolved -> linked++
        key in existing -> ambiguous++
        else -> missing++
    }
    return FavoriteReferenceReview(linked, missing, ambiguous)
}
