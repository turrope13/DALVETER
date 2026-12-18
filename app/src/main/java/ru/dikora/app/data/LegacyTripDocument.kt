package ru.dikora.app.data

import ru.dikora.app.data.backup.guardBackupJson
import ru.dikora.app.data.backup.withRestoreDocumentWrite

/** Legacy array append, independent of the Android preference adapter.
 * Preserve all old JSON text (including unknown fields and entries); no migration.
 */
internal object LegacyTripDocument {
    private val lock = Any()

    fun append(
        read: () -> String,
        commit: (String) -> Boolean,
        encodedRow: String,
        validate: (String) -> Unit = {}
    ): String = withRestoreDocumentWrite({ error("Запись временно заблокирована.") }) {
        synchronized(lock) {
            val before = read()
            val updated = prepend(before, encodedRow)
            // The production adapter also verifies compatibility with Android's parser.
            validate(before)
            validate(updated)
            try {
                check(commit(updated) && read() == updated)
            } catch (failure: Exception) {
                // Commit failure may still change SharedPreferences memory. Never claim
                // rollback or retry automatically. Do not include raw user data in errors.
                throw IllegalStateException("Запись поездки не подтверждена. Проверь историю перед повтором.", failure)
            }
            updated
        }
    }

    internal fun prepend(raw: String, row: String): String {
        guardBackupJson(raw, '[')
        guardBackupJson(row, '{')
        val opening = raw.indexOf('[')
        val closing = raw.lastIndexOf(']')
        val empty = raw.substring(opening + 1, closing).all { it in " \t\r\n" }
        val added = row.length.toLong() + if (empty) 0 else 1
        require(raw.length.toLong() + added <= 32L * 1024 * 1024) { "История поездок превышает допустимый размер." }
        val updated = buildString((raw.length + added).toInt()) {
            append(raw, 0, opening + 1)
            append(row)
            if (!empty) append(',')
            append(raw, opening + 1, raw.length)
        }
        guardBackupJson(updated, '[')
        return updated
    }
}
