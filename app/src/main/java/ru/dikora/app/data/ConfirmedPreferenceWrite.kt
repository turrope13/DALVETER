package ru.dikora.app.data

import java.util.concurrent.CancellationException
import ru.dikora.app.data.backup.withRestoreDocumentWrite

internal enum class PreferenceWriteResult {
    CONFIRMED, BLOCKED, UNCERTAIN
}

/** Worker-thread only. Admission spans commit and readback. A false commit or
 * failed readback is uncertain, not a rollback; do not retry automatically. */
internal object ConfirmedPreferenceWrite {
    private val lock = Any()

    fun <T> save(value: T, commit: (T) -> Boolean, read: () -> T): PreferenceWriteResult =
        withRestoreDocumentWrite({ PreferenceWriteResult.BLOCKED }) {
            synchronized(lock) {
                try {
                    if (commit(value) && read() == value) {
                        PreferenceWriteResult.CONFIRMED
                    } else {
                        PreferenceWriteResult.UNCERTAIN
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: RuntimeException) {
                    PreferenceWriteResult.UNCERTAIN
                }
            }
        }
}
