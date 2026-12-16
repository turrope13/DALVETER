package ru.dikora.app.data.map

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

internal const val MAX_ROUTE_DOCUMENT_BYTES = 4 * 1024 * 1024

/** Bounded document read. A zero-byte read is a provider failure, not progress. */
internal fun readRouteDocument(
    input: InputStream,
    checkCancellation: () -> Unit = {},
): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        checkCancellation()
        // Request at most one byte beyond the limit; never over-read an oversized provider.
        val requested = minOf(buffer.size, MAX_ROUTE_DOCUMENT_BYTES - out.size() + 1)
        val count = input.read(buffer, 0, requested)
        checkCancellation()
        if (count == -1) break
        if (count !in 1..requested) throw IOException("Источник вернул недопустимое число байтов")
        if (count > MAX_ROUTE_DOCUMENT_BYTES - out.size()) throw IOException("Файл слишком большой")
        out.write(buffer, 0, count)
    }
    checkCancellation()
    return out.toByteArray()
}
