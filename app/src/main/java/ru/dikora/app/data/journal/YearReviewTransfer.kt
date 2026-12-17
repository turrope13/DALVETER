package ru.dikora.app.data.journal

import java.io.OutputStream
import java.util.concurrent.CancellationException

internal sealed interface YearReviewTransfer {
    data object Transferred : YearReviewTransfer
    data class Failed(val incompleteDocumentDeleted: Boolean) : YearReviewTransfer
}

/** Transfer a confirmed, aggregate-only report. The caller supplies the SAF and IO boundaries. */
internal suspend fun transferYearReview(
    report: String,
    writeOnIo: suspend (() -> Unit) -> Unit,
    openDestination: () -> OutputStream,
    removeIncompleteDocument: suspend () -> Boolean,
): YearReviewTransfer {
    try {
        writeOnIo {
            openDestination().use { it.write(report.toByteArray(Charsets.UTF_8)) }
        }
        return YearReviewTransfer.Transferred
    } catch (cancelled: CancellationException) {
        removeIncompleteDocument()
        throw cancelled
    } catch (_: Exception) {
        return YearReviewTransfer.Failed(removeIncompleteDocument())
    }
}
