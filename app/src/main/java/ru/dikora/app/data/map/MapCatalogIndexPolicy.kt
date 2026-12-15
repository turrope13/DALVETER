package ru.dikora.app.data.map

import java.io.InputStream
import java.io.IOException
import java.util.Properties

internal const val MAX_MAP_CATALOG_BYTES = 16 * 1024 * 1024

/** Reject overwritten keys and oversized indexes before a damaged index can be rewritten.
 * The caller owns the source stream; the limit also applies if the file grows during reading. */
internal fun readMapCatalogProperties(input: InputStream, maxBytes: Int = MAX_MAP_CATALOG_BYTES): Properties {
    require(maxBytes in 1..MAX_MAP_CATALOG_BYTES)
    val bounded = object : InputStream() {
        var remaining = maxBytes
        override fun read(): Int {
            val byte = input.read()
            if (byte == -1) return -1
            if (byte !in 0..255 || remaining == 0) throw IOException("Недопустимый размер или чтение индекса карт.")
            remaining--
            return byte
        }
        override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
            if (offset < 0 || length < 0 || offset > bytes.size - length) throw IndexOutOfBoundsException()
            if (length == 0) return 0
            if (remaining == 0) return read() // EOF or explicit overflow error.
            val requested = minOf(length, remaining)
            val count = input.read(bytes, offset, requested)
            if (count == -1) return -1
            if (count !in 1..requested) throw IOException("Недопустимое чтение индекса карт.")
            remaining -= count
            return count
        }
    }
    return object : Properties() {
        override fun put(key: Any, value: Any): Any? {
            check(!containsKey(key)) { "Повторяющийся ключ индекса карт." }
            return super.put(key, value)
        }
    }.apply { load(bounded) }
}

internal fun validMapCatalogOrdinals(properties: Properties, count: Int): Boolean =
    count in 0..100_000 && properties.stringPropertyNames().filter { it.startsWith("entry.") }.all { key ->
        val suffix = key.removePrefix("entry.")
        val raw = suffix.substringBefore('.')
        val index = raw.toIntOrNull()
        index != null && index in 0 until count && raw == index.toString() &&
            '.' in suffix && suffix.substringAfter('.').isNotBlank()
    }
