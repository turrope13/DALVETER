package ru.dikora.app.data.map

import java.io.IOException
import java.io.InputStream

internal const val MAPSFORGE_PREFIX_BYTES = 24
internal const val MAPSFORGE_MAGIC = "mapsforge binary OSM"

/** Reads only the 20-byte signature and four following bytes; does not validate the full header. */
internal fun readMapsforgePrefix(input: InputStream, checkCancellation: () -> Unit = {}): ByteArray {
    val prefix = ByteArray(MAPSFORGE_PREFIX_BYTES)
    var offset = 0
    while (offset < prefix.size) {
        checkCancellation()
        val count = input.read(prefix, offset, prefix.size - offset)
        checkCancellation()
        if (count <= 0 || count > prefix.size - offset) throw IOException("Файл карты слишком короткий или чтение остановилось.")
        offset += count
    }
    checkCancellation()
    if (!prefix.copyOfRange(0, 20).contentEquals(MAPSFORGE_MAGIC.toByteArray(Charsets.US_ASCII)))
        throw IOException("Нет сигнатуры Mapsforge binary OSM. Файл не импортирован.")
    return prefix
}
