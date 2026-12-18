package ru.dikora.app.data.journal

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

internal sealed interface YearReviewTransfer {
    /** Output closed; provider did not supply a reliable readback. */
    data object Transferred : YearReviewTransfer
    data object Verified : YearReviewTransfer
    data object ContentMismatch : YearReviewTransfer
    data class Failed(val incompleteDocumentDeleted: Boolean) : YearReviewTransfer
}

/** Transfer a confirmed, aggregate-only report. Closure and verification are distinct: no
 * readback failure can authorize deleting a successfully closed document. */
internal suspend fun transferYearReview(
    report: String,
    writeOnIo: suspend (() -> Unit) -> Unit,
    openDestination: () -> OutputStream,
    removeIncompleteDocument: suspend () -> Boolean,
    reopenDestination: (() -> InputStream?)? = null,
): YearReviewTransfer {
    val closed = AtomicBoolean(false)
    val outcome = AtomicReference<YearReviewTransfer>(YearReviewTransfer.Transferred)
    try {
        writeOnIo {
            val expected = report.toByteArray(Charsets.UTF_8)
            openDestination().use { it.write(expected) }
            // The IO result can be discarded by prompt cancellation on its return dispatch.
            closed.set(true)
            reopenDestination?.invoke()?.use { input ->
                outcome.set(if (input.matchesExactly(expected)) YearReviewTransfer.Verified
                    else YearReviewTransfer.ContentMismatch)
            }
        }
        return outcome.get()
    } catch (cancelled: CancellationException) {
        if (!closed.get()) removeIncompleteDocument()
        throw cancelled
    } catch (_: Exception) {
        // Permission, provider and read errors leave a closed document intact and unverified.
        return if (closed.get()) {
            if (outcome.get() == YearReviewTransfer.ContentMismatch) YearReviewTransfer.ContentMismatch
            else YearReviewTransfer.Transferred
        } else YearReviewTransfer.Failed(removeIncompleteDocument())
    }
}

/** Compare raw UTF-8; read at most the exact expected size and one trailing byte. */
private fun InputStream.matchesExactly(expected: ByteArray): Boolean {
    val buffer = ByteArray(4096)
    var offset = 0
    while (offset < expected.size) {
        val requested = minOf(buffer.size, expected.size - offset)
        val count = read(buffer, 0, requested)
        if (count == -1) return false
        if (count !in 1..requested) throw IOException("TXT readback stalled or returned an invalid byte count.")
        for (i in 0 until count) {
            if (buffer[i] != expected[offset + i]) return false
        }
        offset += count
    }
    return when (read()) {
        -1 -> true
        in 0..255 -> false
        else -> throw IOException("TXT readback returned an invalid byte.")
    }
}
