package ru.dikora.app.data.export

import java.io.BufferedInputStream
import java.io.IOException

internal object BmpExportHeader {
    private const val MAX_BMP_HEADER_BYTES = 4096
    private const val BMP_FILE_HEADER = 14
    private const val BMP_MIN_BYTES = 26L
    private const val BMP_DIB_OS2 = 12L
    private const val BMP_DIB_INFO = 40L
    private const val BMP_DIB_SIZE_BYTES = 4
    private const val BMP_WIDTH_OFFSET = 4
    private const val BMP_OS2_HEIGHT_OFFSET = 6
    private const val BMP_HEIGHT_OFFSET = 8
    private const val BMP_PLANES_OFFSET = 12
    private const val BMP_BITCOUNT_OFFSET = 14
    private const val BMP_COMPRESSION_OFFSET = 16
    private const val BMP_PLANES_REQUIRED = 1
    private val BMP_BIT_COUNTS = setOf(1, 4, 8, 16, 24, 32)
    private val BMP_ALLOWED_COMPRESSION = setOf(0L, 3L)
    private const val MAX_SOURCE_EDGE = 100_000
    private const val MAX_SOURCE_PIXELS = 100_000_000L
    private const val WORD_OFFSET = 2
    private const val HIGH_BYTE_OFFSET = 3
    private const val BYTE_BITS = 8
    private const val WORD_BITS = 16
    private const val HIGH_BYTE_BITS = 24
    private const val BYTE_MASK = 0xff
    private const val BMP_SIZE_OFFSET = 2
    private const val BMP_PIXEL_OFFSET = 10

    private fun supportedDibSize(size: Long): Boolean =
        size == BMP_DIB_OS2 || size in BMP_DIB_INFO..MAX_BMP_HEADER_BYTES.toLong()

    private fun validPixelOffset(dibSize: Long, offset: Long, length: Long): Boolean =
        offset in (BMP_FILE_HEADER + dibSize) until length

    fun verify(input: BufferedInputStream, fileLength: Long?) {
        if (fileLength == null || fileLength < BMP_MIN_BYTES) unsupported("BMP файл слишком короткий для заголовка.")
        input.mark(MAX_BMP_HEADER_BYTES + BMP_FILE_HEADER)
        val prefix = readExactly(input, BMP_FILE_HEADER + BMP_DIB_SIZE_BYTES)
        val declaredSize = u32le(prefix, BMP_SIZE_OFFSET)
        val pixelOffset = u32le(prefix, BMP_PIXEL_OFFSET)
        val dibSize = u32le(prefix, BMP_FILE_HEADER)
        if (declaredSize != fileLength || !supportedDibSize(dibSize) || !validPixelOffset(dibSize, pixelOffset, fileLength)) {
            unsupported("BMP заголовок или заявленная длина файла некорректны.")
        }
        val dibRest = readExactly(input, (dibSize - BMP_DIB_SIZE_BYTES).toInt())
        val dib = prefix.copyOfRange(BMP_FILE_HEADER, BMP_FILE_HEADER + BMP_DIB_SIZE_BYTES) + dibRest
        val width = bmpWidth(dib, dibSize)
        val height = bmpHeight(dib, dibSize)
        if (width <= 0L || height <= 0L || width > MAX_SOURCE_EDGE || height > MAX_SOURCE_EDGE ||
            width * height > MAX_SOURCE_PIXELS) {
            unsupported("Размер или геометрия BMP превышают лимит проверки.")
        }
        if (dibSize >= BMP_DIB_INFO && !bmpEncodingSupported(dib)) {
            unsupported("BMP использует неподдерживаемое сжатие или глубину цвета.")
        }
        input.reset()
    }

    private fun bmpWidth(dib: ByteArray, dibSize: Long): Long =
        if (dibSize == BMP_DIB_OS2) u16le(dib, BMP_WIDTH_OFFSET).toLong() else i32le(dib, BMP_WIDTH_OFFSET).toLong()

    private fun bmpHeight(dib: ByteArray, dibSize: Long): Long {
        val raw = if (dibSize == BMP_DIB_OS2) u16le(dib, BMP_OS2_HEIGHT_OFFSET).toLong() else i32le(dib, BMP_HEIGHT_OFFSET).toLong()
        return kotlin.math.abs(raw)
    }

    private fun bmpEncodingSupported(dib: ByteArray): Boolean {
        val planes = u16le(dib, BMP_PLANES_OFFSET)
        val bitCount = u16le(dib, BMP_BITCOUNT_OFFSET)
        val compression = u32le(dib, BMP_COMPRESSION_OFFSET)
        return planes == BMP_PLANES_REQUIRED && bitCount in BMP_BIT_COUNTS && compression in BMP_ALLOWED_COMPRESSION
    }


    private fun u16le(bytes: ByteArray, offset: Int): Int =
        u8(bytes[offset]) or (u8(bytes[offset + 1]) shl BYTE_BITS)
    private fun i32le(bytes: ByteArray, offset: Int): Int =
        (u8(bytes[offset]) or (u8(bytes[offset + 1]) shl BYTE_BITS) or
            (u8(bytes[offset + WORD_OFFSET]) shl WORD_BITS) or (u8(bytes[offset + HIGH_BYTE_OFFSET]) shl HIGH_BYTE_BITS))

    private fun u8(value: Byte): Int = value.toInt() and BYTE_MASK
    private fun u32le(bytes: ByteArray, offset: Int): Long = i32le(bytes, offset).toLong() and 0xffffffffL
    private fun readExactly(input: BufferedInputStream, size: Int): ByteArray {
        val bytes = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val count = input.read(bytes, offset, size - offset)
            if (count < 0) unsupported("BMP усечён.")
            if (count == 0) throw IOException("Чтение BMP остановилось.")
            offset += count
        }
        return bytes
    }
    private fun unsupported(message: String): Nothing = throw UnsupportedExportImageException(message)
}
