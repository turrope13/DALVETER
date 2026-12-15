package ru.dikora.app.data.journal

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.util.Locale

private val journalPhotoExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif")

/** Read-only path validation; does not initialize photo storage or trigger cleanup. */
internal fun isSafeJournalPhotoPath(directory: File, name: String): Boolean {
    if (!ru.dikora.app.data.isSafeLocalPhotoName(name) || name.contains("..") ||
        name.substringAfterLast('.', "").lowercase(Locale.ROOT) !in journalPhotoExtensions) return false
    return try {
        val target = File(directory, name)
        !Files.isSymbolicLink(directory.toPath()) && !Files.isSymbolicLink(target.toPath()) &&
            target.canonicalFile.parentFile == directory.canonicalFile
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

/** Caller owns streams and cleanup. Refuse stalled input and bytes beyond the budget. */
internal fun copyJournalPhotoBytes(
    source: InputStream,
    output: OutputStream,
    maxBytes: Long,
    checkCancellation: () -> Unit = {},
    beforeWrite: () -> Unit = {}
): Long {
    require(maxBytes > 0)
    val buffer = ByteArray(16 * 1024)
    var copied = 0L
    while (true) {
        checkCancellation()
        val remaining = maxBytes - copied
        val requested = if (remaining >= buffer.size) buffer.size else remaining.toInt() + 1
        val count = source.read(buffer, 0, requested)
        checkCancellation()
        if (count == -1) return copied
        if (count <= 0 || count > requested) throw IOException("Чтение фотографии остановилось или вернуло неверный размер.")
        if (count.toLong() > maxBytes - copied)
            throw IOException("Фотография превышает допустимый размер 20 МБ.")
        beforeWrite()
        checkCancellation()
        output.write(buffer, 0, count)
        copied += count
    }
}

/** Match the bounded image policy used by gear photos; use Long before multiplying. */
internal fun isJournalPhotoSizeAllowed(width: Int, height: Int): Boolean =
    width > 0 && height > 0 && width.toLong() * height <= 32_000_000L
