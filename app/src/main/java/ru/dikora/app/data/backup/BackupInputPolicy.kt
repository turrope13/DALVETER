package ru.dikora.app.data.backup

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.channels.FileChannel
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption
import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

private val archiveSegment = Regex("[A-Za-z0-9._-]+")
private val archiveTimestamp = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?(?:Z|[+-]\\d{2}:?\\d{2})?$")
private val compactOffset = Regex("([+-]\\d{2})(\\d{2})$")
private val explicitOffset = Regex("[+-]\\d{2}:\\d{2}$")

internal fun safeBackupPath(path: String, maxLength: Int, maxDepth: Int): Boolean {
    if (path.isBlank() || path.length > maxLength || maxDepth <= 0) return false
    val parts = path.split('/')
    return parts.size <= maxDepth && parts.all { it != "." && it != ".." && archiveSegment.matches(it) }
}

internal fun validBackupTimestamp(timestamp: String): Boolean {
    if (timestamp.length !in 19..35 || !archiveTimestamp.matches(timestamp)) return false
    if ((timestamp.substring(0, 4).toIntOrNull() ?: return false) !in 1970..2100) return false
    return try {
        val normalized = timestamp.replace(compactOffset, "$1:$2")
        if (normalized.endsWith("Z") || explicitOffset.containsMatchIn(normalized)) {
            OffsetDateTime.parse(normalized, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        } else {
            LocalDateTime.parse(normalized, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        }
        true
    } catch (_: DateTimeException) { false }
}

/** Destination must be a new file under a private staging directory. Never claim an existing path. */
internal fun spoolBackupSnapshot(
    input: InputStream, destination: File, maxBytes: Long, checkCancellation: () -> Unit = {}
): Long {
    require(maxBytes > 0L) { "Некорректный лимит размера архива." }
    var total = 0L
    var created = false
    val buffer = ByteArray(32 * 1024)
    val bytes = ByteBuffer.wrap(buffer)
    try {
        checkCancellation()
        val parent = destination.parentFile ?: File(".")
        Files.createDirectories(parent.toPath())
        if (!Files.isDirectory(parent.toPath(), LinkOption.NOFOLLOW_LINKS)) throw IOException("Каталог архива недоступен.")
        val stream = FileChannel.open(destination.toPath(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
        created = true
        stream.use { out ->
            while (true) {
                checkCancellation()
                // Read at most one byte past the limit to detect oversize inputs early.
                val remaining = maxBytes - total
                val requested = if (remaining >= buffer.size) buffer.size else remaining.toInt() + 1
                val count = input.read(buffer, 0, requested)
                // A provider can return after the coroutine was cancelled.
                checkCancellation()
                if (count == -1) break
                if (count <= 0 || count > requested) throw IOException("Чтение архива остановилось или вернуло неверный размер.")
                if (count.toLong() > remaining) throw IllegalStateException("Размер архива превышает допустимый лимит ($maxBytes байт).")
                bytes.clear()
                bytes.limit(count)
                while (bytes.hasRemaining()) {
                    checkCancellation()
                    if (out.write(bytes) <= 0) throw IOException("Запись архива остановилась.")
                }
                total += count.toLong()
            }
            checkCancellation()
            out.force(true)
        }
        checkCancellation()
        return total
    } catch (error: Throwable) {
        if (created) {
            try { Files.deleteIfExists(destination.toPath()) }
            catch (cleanup: Exception) { error.addSuppressed(cleanup) }
        }
        throw error
    } finally { buffer.fill(0) }
}

/** Reject malformed UTF-8 rather than silently replacing bytes with U+FFFD. */
internal fun decodeBackupUtf8(bytes: ByteArray): String = Charsets.UTF_8.newDecoder()
    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
    .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
