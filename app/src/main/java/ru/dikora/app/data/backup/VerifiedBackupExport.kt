package ru.dikora.app.data.backup

import java.io.Closeable
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.concurrent.CancellationException

internal data class BackupByteEvidence(val size: Long, val sha256: String)
private fun ByteArray.hex() = joinToString("") { "%02x".format(it.toInt() and 255) }

/** Counts actual compressed bytes, not estimates of source sizes. */
private const val EXPORT_WRITE_CHUNK = 64 * 1024

private class LimitedBackupOutput(
    private val delegate: OutputStream,
    private val limit: Long,
    private val checkCancellation: () -> Unit
) : OutputStream() {
    private var written = 0L
    private var closed = false
    private var failed = false
    private var cancelled: CancellationException? = null
    private val digest = MessageDigest.getInstance("SHA-256")
    private inline fun guardedWrite(block: () -> Unit) {
        cancelled?.let { throw it }
        if (closed || failed) {
            failed = true
            throw IOException("Поток экспорта закрыт или ранее завершился ошибкой.")
        }
        try {
            checkCancellation()
            block()
            checkCancellation()
        } catch (error: CancellationException) {
            cancelled = error
            failed = true
            throw error
        } catch (error: Throwable) {
            failed = true
            throw error
        }
    }
    private fun reserve(count: Int) {
        if (count.toLong() > limit - written) throw IOException("Архив превышает лимит временного экспорта.")
    }
    override fun write(b: Int) = guardedWrite {
        reserve(1); delegate.write(b); digest.update(b.toByte()); written++
    }
    override fun write(b: ByteArray, off: Int, len: Int) = guardedWrite {
        require(off >= 0 && len >= 0 && off <= b.size - len)
        reserve(len)
        var position = off
        val end = off + len
        while (position < end) {
            checkCancellation()
            val count = minOf(EXPORT_WRITE_CHUNK, end - position)
            delegate.write(b, position, count)
            digest.update(b, position, count)
            written += count
            position += count
        }
    }
    override fun flush() = guardedWrite { delegate.flush() }
    override fun close() {
        if (!closed) {
            closed = true
            try { delegate.close() } catch (error: Throwable) { failed = true; throw error }
        }
    }
    fun evidence(): BackupByteEvidence {
        cancelled?.let { throw it }
        if (!closed || failed) throw IOException("Создание временного архива завершилось ошибкой.")
        return BackupByteEvidence(written, digest.digest().hex())
    }
}

/** Read no more than one byte beyond the limit. Reject invalid or stalled streams. */
internal fun backupByteEvidence(input: InputStream, limit: Long, output: OutputStream? = null,
                                checkCancellation: () -> Unit = {}): BackupByteEvidence {
    require(limit >= 0)
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    try {
        while (true) {
            checkCancellation()
            val remaining = limit - total
            val requested = if (remaining >= buffer.size) buffer.size else remaining.toInt() + 1
            val count = input.read(buffer, 0, requested)
            checkCancellation()
            if (count == -1) break
            if (count !in 1..requested || count.toLong() > remaining) throw IOException("Неверный размер или остановка чтения архива.")
            output?.write(buffer, 0, count)
            digest.update(buffer, 0, count)
            total += count
        }
        return BackupByteEvidence(total, digest.digest().hex())
    } finally { buffer.fill(0) }
}

/** Cancellation is sticky even if a validator catches an interrupted read.
 * Preserve the exact cancellation/error instead of accepting a partially validated file. */
private class CheckedValidationInput(
    input: InputStream,
    private val checkCancellation: () -> Unit
) : FilterInputStream(input) {
    private var failure: Exception? = null
    private var interrupted = false

    private inline fun <T> guardedRead(block: () -> T): T {
        requireHealthy()
        var completed = false
        return try {
            checkCancellation()
            val result = block()
            checkCancellation()
            completed = true
            result
        } catch (error: IOException) {
            failure = error
            throw error
        } catch (error: RuntimeException) {
            failure = error
            throw error
        } finally {
            // Even an unexpected Error caught by the validator must poison this stream.
            if (!completed) interrupted = true
        }
    }

    override fun read(): Int = guardedRead { super.read() }
    override fun read(b: ByteArray, off: Int, len: Int): Int =
        guardedRead { super.read(b, off, len) }
    override fun skip(n: Long): Long = guardedRead { super.skip(n) }
    override fun reset() = guardedRead { super.reset() }

    fun requireHealthy() {
        failure?.let { throw it }
        if (interrupted) throw IOException("Проверка временного архива была прервана.")
    }
}

private fun createStagedBackup(
    staged: Path, maxBytes: Long, create: (OutputStream) -> Unit, checkCancellation: () -> Unit
): BackupByteEvidence =
    Files.newOutputStream(staged, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use { output ->
        val bounded = LimitedBackupOutput(output, maxBytes, checkCancellation)
        bounded.use(create)
        bounded.evidence()
    }

private fun validateStagedBackup(staged: Path, validate: (InputStream) -> Unit, checkCancellation: () -> Unit) {
    Files.newInputStream(staged, LinkOption.NOFOLLOW_LINKS).use { input ->
        val checked = CheckedValidationInput(input, checkCancellation)
        validate(checked)
        checked.requireHealthy()
    }
    checkCancellation()
}

/** Stage and validate before touching the destination. The destination may still be partial
 * if the provider fails during transfer. A matching readback proves bytes, not durable remote
 * storage or restore readiness. Root must be the application's private cache. */
internal fun verifiedBackupExport(
    cacheRoot: File, maxBytes: Long,
    create: (OutputStream) -> Unit, validate: (InputStream) -> Unit,
    openDestination: () -> OutputStream, reopenDestination: () -> InputStream,
    checkCancellation: () -> Unit = {}
): BackupByteEvidence {
    require(maxBytes > 0)
    checkCancellation()
    val directory = Files.createTempDirectory(checkedRestoreRoot(cacheRoot), "backup-export-")
    val staged = directory.resolve("archive.zip")
    fun evidence(limit: Long, output: OutputStream? = null) =
        Files.newInputStream(staged, LinkOption.NOFOLLOW_LINKS).use {
            backupByteEvidence(it, limit, output, checkCancellation)
        }
    // use() preserves a primary failure (including cancellation) and suppresses a
    // secondary cleanup failure. On success a cleanup error still fails the export.
    val cleanup = Closeable {
        try {
            Files.deleteIfExists(staged)
            Files.deleteIfExists(directory)
        } catch (error: Exception) {
            throw IOException("Не удалось удалить временный архив.", error)
        }
    }
    return cleanup.use {
        // Hash while creating the compressed stream; avoid a separate full-file read before validation.
        val expected = createStagedBackup(staged, maxBytes, create, checkCancellation)
        if (expected.size == 0L) throw IOException("Временный архив пуст.")
        validateStagedBackup(staged, validate, checkCancellation)
        if (evidence(expected.size) != expected) throw IOException("Временный архив изменился при проверке.")
        checkCancellation()
        openDestination().use { output ->
            if (evidence(expected.size, output) != expected) throw IOException("Временный архив изменился при копировании.")
            output.flush()
        }
        checkCancellation()
        val actual = reopenDestination().use { backupByteEvidence(it, expected.size, checkCancellation = checkCancellation) }
        if (actual != expected) throw IOException("Записанный архив отличается от проверенного временного файла.")
        checkCancellation()
        actual
    }
}
