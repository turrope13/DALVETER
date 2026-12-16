package ru.dikora.app.data.export

import java.io.InputStream

private const val EXPORT_BYTE_MASK = 0xff

internal fun exportUnsignedByte(value: Byte): Int = value.toInt() and EXPORT_BYTE_MASK

internal fun rejectExportHeader(message: String): Nothing = throw UnsupportedExportImageException(message)

internal fun readExportHeaderExactly(input: InputStream, size: Int): ByteArray {
    val bytes = ByteArray(size)
    var offset = 0
    while (offset < size) {
        val requested = size - offset
        val count = input.read(bytes, offset, requested)
        if (count !in 1..requested) rejectExportHeader("Заголовок изображения усечён или не читается.")
        offset += count
    }
    return bytes
}
