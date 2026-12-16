package ru.dikora.app.data.export

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

/** Enforces the actual byte budget before buffering or allocating decoded data.
 * A one-byte EOF probe distinguishes an exact-size file from a growing source.
 */
internal class BoundedExportImageInput(input: InputStream, private val maxBytes: Long,
    private val checkCancellation: () -> Unit = {}) : FilterInputStream(input) {
    init { require(maxBytes >= 0L) }
    private var consumed = 0L
    private var failed = false
    private var closed = false

    private fun ensureReadable() {
        if (closed || failed) throw IOException("Поток фотографии закрыт или ранее завершился ошибкой.")
    }
    private fun fail(message: String): Nothing {
        failed = true
        throw IOException(message)
    }
    private inline fun <T> readSource(block: () -> T): T = try { block() }
        catch (error: IOException) { failed = true; throw error }


    override fun read(): Int {
        ensureReadable()
        checkCancellation()
        val value = readSource { super.read() }
        checkCancellation()
        if (value !in -1..255) fail("Источник фотографии вернул неверный байт.")
        if (value >= 0) {
            if (consumed == maxBytes) fail("Фотография превышает лимит чтения.")
            consumed++
        }
        return value
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (offset < 0 || length < 0 || offset > buffer.size - length) throw IndexOutOfBoundsException()
        ensureReadable()
        if (length == 0) return 0
        if (consumed == maxBytes) return if (read() == -1) -1 else error("Unreachable")
        val allowed = minOf(length.toLong(), maxBytes - consumed).toInt()
        checkCancellation()
        val count = readSource { super.read(buffer, offset, allowed) }
        checkCancellation()
        if (count < -1 || count == 0 || count > allowed) fail("Чтение фотографии остановилось или вернуло неверный размер.")
        if (count > 0) consumed += count
        return count
    }

    override fun skip(n: Long): Long {
        ensureReadable()
        if (n <= 0L) return 0L
        val buffer = ByteArray(minOf(8192L, n).toInt())
        var skipped = 0L
        while (skipped < n) {
            val count = read(buffer, 0, minOf(buffer.size.toLong(), n - skipped).toInt())
            if (count < 0) break
            skipped += count
        }
        return skipped
    }

    override fun available(): Int {
        ensureReadable()
        val remaining = maxBytes - consumed
        if (remaining == 0L) return 0
        val reported = readSource { super.available() }
        if (reported < 0) fail("Источник фотографии вернул неверный доступный размер.")
        return minOf(reported.toLong(), remaining).toInt()
    }

    override fun close() {
        if (closed) return
        closed = true
        super.close()
    }

    override fun markSupported() = false
    override fun mark(readlimit: Int) = Unit
    override fun reset() { throw IOException("Сброс ограниченного потока не поддерживается.") }
}
