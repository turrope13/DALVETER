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

private const val EXPORT_WORD_BYTES = 4
private const val EXPORT_BYTE_BITS = 8

internal fun exportHeaderU32be(bytes: ByteArray, offset: Int): Long {
    var result = 0L
    repeat(EXPORT_WORD_BYTES) { result = (result shl EXPORT_BYTE_BITS) or exportUnsignedByte(bytes[offset + it]).toLong() }
    return result
}

internal fun exportHeaderAscii(bytes: ByteArray, offset: Int, length: Int): String =
    String(bytes, offset, length, Charsets.US_ASCII)
