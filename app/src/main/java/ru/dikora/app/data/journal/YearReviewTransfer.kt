package ru.dikora.app.data.journal

import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

internal sealed interface YearReviewTransfer {
    data object Transferred : YearReviewTransfer
    data object Verified : YearReviewTransfer
    data object ContentMismatch : YearReviewTransfer
    data class Failed(val incompleteDocumentDeleted: Boolean) : YearReviewTransfer
}

/** Transfer a confirmed, aggregate-only report. The caller supplies the SAF and IO boundaries. */
internal suspend fun transferYearReview(
    report: String,
    writeOnIo: suspend (() -> Unit) -> Unit,
    openDestination: () -> OutputStream,
    removeIncompleteDocument: suspend () -> Boolean,
    reopenDestination: (() -> InputStream?)? = null,
): YearReviewTransfer {
    val closed = AtomicBoolean(false)
    try {
        writeOnIo {
            openDestination().use { it.write(report.toByteArray(Charsets.UTF_8)) }
            // The IO result can be discarded by prompt cancellation on its return dispatch.
            closed.set(true)
        }
        return YearReviewTransfer.Transferred
    } catch (cancelled: CancellationException) {
        if (!closed.get()) removeIncompleteDocument()
        throw cancelled
    } catch (_: Exception) {
        return if (closed.get()) YearReviewTransfer.Transferred
        else YearReviewTransfer.Failed(removeIncompleteDocument())
    }
}
