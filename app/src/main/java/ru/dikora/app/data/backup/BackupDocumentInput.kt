package ru.dikora.app.data.backup

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

internal class BackupDocumentAccessException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * The archive parser may turn a read failure into a validation report. Remember the original
 * provider failure so the URI boundary can separate lost access from invalid archive bytes.
 */
internal class BackupDocumentInput(
    input: InputStream,
    private val checkCancellation: () -> Unit
) : FilterInputStream(input) {
    private var providerFailure: BackupDocumentAccessException? = null

    fun checkProviderAccess() {
        checkCancellation()
        providerFailure?.let { throw it }
    }

    private inline fun <T> readDocument(block: () -> T): T {
        checkProviderAccess()
        val result = try {
            block()
        } catch (error: IOException) {
            failRead(error)
        } catch (error: SecurityException) {
            failRead(error)
        }
        checkCancellation()
        return result
    }

    private fun failRead(error: Exception): Nothing {
        checkCancellation()
        val failure = BackupDocumentAccessException(
            "Не удалось прочитать выбранный архив. Проверьте доступ к файлу.", error
        )
        providerFailure = failure
        throw failure
    }

    override fun read(): Int = readDocument { super.read() }
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        readDocument { super.read(buffer, offset, length) }

    override fun available(): Int = readDocument { super.available() }
    override fun skip(count: Long): Long = readDocument { super.skip(count) }

    override fun close() {
        // Always close even if cancellation or a provider read error has already occurred.
        try {
            super.close()
        } catch (error: IOException) {
            throw BackupDocumentAccessException("Не удалось завершить чтение выбранного архива.", error)
        } catch (error: SecurityException) {
            throw BackupDocumentAccessException("Не удалось завершить чтение выбранного архива.", error)
        }
    }
}
