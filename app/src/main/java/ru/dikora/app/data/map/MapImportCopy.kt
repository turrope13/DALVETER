package ru.dikora.app.data.map

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

internal data class MapImportCopyResult(val bytes: Long, val sha256: String)

/** Copies only a bounded candidate, without owning or closing either stream.
 * Caller must sync/close the temporary destination before committing it. */
internal fun copyMapCandidate(
    source: InputStream, target: OutputStream, maxBytes: Long,
    availableBytes: Long, declaredBytes: Long?,
    checkCancellation: () -> Unit = {}
): MapImportCopyResult = copyMapCandidateWithProgress(
    source, target, maxBytes, availableBytes, declaredBytes, {}, checkCancellation,
)

internal fun copyMapCandidateWithProgress(
    source: InputStream, target: OutputStream, maxBytes: Long,
    availableBytes: Long, declaredBytes: Long?, onProgress: (Long) -> Unit,
    checkCancellation: () -> Unit,
): MapImportCopyResult {
    require(maxBytes > 0 && availableBytes >= 0)
    if (declaredBytes != null && declaredBytes !in 1..maxBytes) throw IOException("Недопустимый размер источника карты.")
    val limit = minOf(maxBytes, availableBytes, declaredBytes ?: Long.MAX_VALUE)
    // Do not ask a potentially remote provider for prefix bytes we cannot admit.
    if (limit < MAPSFORGE_PREFIX_BYTES) throw IOException("Недостаточно байтов для заголовка Mapsforge.")
    val digest = MessageDigest.getInstance("SHA-256")
    var copied = 0L
    var reported = 0L
    fun append(buffer: ByteArray, count: Int) {
        checkCancellation()
        if (count.toLong() > limit - copied) throw IOException("Размер карты превышает допустимый или заявленный объём.")
        target.write(buffer, 0, count)
        digest.update(buffer, 0, count)
        copied += count
        if (copied - reported >= 1024 * 1024) {
            reported = copied
            onProgress(copied)
        }
    }
    val prefix = readMapsforgePrefix(source, checkCancellation)
    append(prefix, prefix.size)
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        checkCancellation()
        val remaining = limit - copied
        val requested = if (remaining >= buffer.size) buffer.size else remaining.toInt() + 1
        val count = source.read(buffer, 0, requested)
        if (count == -1) break
        if (count !in 1..requested) throw IOException("Недопустимое чтение карты.")
        append(buffer, count)
    }
    checkCancellation()
    if (declaredBytes != null && copied != declaredBytes) throw IOException("Размер источника изменился или файл прочитан не полностью.")
    if (copied != reported) onProgress(copied)
    checkCancellation()
    return MapImportCopyResult(copied, digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) })
}
