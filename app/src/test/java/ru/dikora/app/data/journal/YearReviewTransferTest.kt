package ru.dikora.app.data.journal

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class YearReviewTransferTest {
    private val payload = "Синтетический отчёт\nВыездов: 2"

    @Test fun cancellationOnReturnFromIoDoesNotDeleteClosedReport() {
        val expected = CancellationException("Cancelled after close, before main dispatch")
        val output = ByteArrayOutputStream()
        var closeCount = 0
        var deletions = 0
        val cancelled = assertThrows(CancellationException::class.java) {
            runBlocking {
                transferYearReview(payload, { work ->
                    work()
                    assertEquals(1, closeCount)
                    throw expected
                }, {
                    object : ByteArrayOutputStream() {
                        override fun close() {
                            closeCount++
                            writeTo(output)
                        }
                    }
                }, { deletions++; true })
            }
        }
        assertSame(expected, cancelled)
        assertEquals(payload, output.toString(Charsets.UTF_8.name()))
        assertEquals("A completed report must not be deleted after closing", 0, deletions)
    }

    @Test fun closeFailureStillDeletesIncompleteReport() {
        var deletions = 0
        val outcome = runBlocking {
            transferYearReview(payload, { it() }, {
                object : ByteArrayOutputStream() {
                    override fun close() { throw IOException("Synthetic failed close") }
                }
            }, { deletions++; true })
        }
        assertEquals(YearReviewTransfer.Failed(true), outcome)
        assertEquals(1, deletions)
    }

    @Test fun cancellationBeforeCloseStillAttemptsCleanupAndPropagates() {
        val expected = CancellationException("Cancelled while writing")
        var deletions = 0
        val cancelled = assertThrows(CancellationException::class.java) {
            runBlocking {
                transferYearReview(payload, { it() }, {
                    object : ByteArrayOutputStream() {
                        override fun write(b: ByteArray, off: Int, len: Int) { throw expected }
                    }
                }, { deletions++; false })
            }
        }
        assertSame(expected, cancelled)
        assertEquals(1, deletions)
    }

    @Test fun successfulTransferWritesUtf8AndDoesNotDelete() {
        val output = ByteArrayOutputStream()
        val outcome = runBlocking {
            transferYearReview(payload, { it() }, { output }, { error("Unexpected deletion") })
        }
        assertEquals(YearReviewTransfer.Transferred, outcome)
        assertArrayEquals(payload.toByteArray(Charsets.UTF_8), output.toByteArray())
    }
}
