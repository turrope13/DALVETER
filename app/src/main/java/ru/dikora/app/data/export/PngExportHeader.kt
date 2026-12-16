package ru.dikora.app.data.export

import java.io.BufferedInputStream
import java.io.InputStream
import java.util.zip.CRC32

internal object PngExportHeader {
    private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
    private const val PNG_IHDR_LENGTH = 13L
    private const val PNG_IHDR_HEIGHT = 4
    private const val PNG_IHDR_DEPTH = 8
    private const val PNG_IHDR_COLOR = 9
    private const val PNG_IHDR_COMPRESSION = 10
    private const val PNG_IHDR_FILTER = 11
    private const val PNG_IHDR_INTERLACE = 12
    private const val PNG_TYPE_OFFSET = 4
    private const val PNG_TYPE_LENGTH = 4
    private const val PNG_CRC_LENGTH = 4
    private val PNG_DEPTHS_BY_COLOR = mapOf(0 to setOf(1, 2, 4, 8, 16), 2 to setOf(8, 16), 3 to setOf(1, 2, 4, 8), 4 to setOf(8, 16), 6 to setOf(8, 16))
    private fun validPngDepth(color: Int, depth: Int): Boolean = PNG_DEPTHS_BY_COLOR[color]?.contains(depth) == true
    private val PNG_INTERLACE = setOf(0, 1)
    private const val CHUNK_OVERHEAD = 12L
    private const val MIN_PNG_BYTES = 33L
    private const val CHUNK_HEADER_BYTES = 8
    private const val CRC_BUFFER_BYTES = 8192
    private const val MAX_SOURCE_EDGE = 100_000
    private const val MAX_SOURCE_PIXELS = 100_000_000L
    private const val BYTE_MASK = 0xff
    private const val BYTE_BITS = 8

    fun matches(header: ByteArray): Boolean =
        header.size >= PNG_SIGNATURE.size && PNG_SIGNATURE.indices.all { header[it] == PNG_SIGNATURE[it] }

    private fun validFirst(type: String, length: Long) = type == "IHDR" && length == PNG_IHDR_LENGTH
    private fun duplicateHeader(type: String, first: Boolean) = type == "IHDR" && !first
    private fun requireContiguous(ended: Boolean) {
        if (ended) unsupported("PNG содержит несмежные IDAT блоки.")
    }
    private fun validateEnd(length: Long, sawIdat: Boolean) {
        if (length != 0L) unsupported("PNG IEND chunk имеет неверную длину.")
        if (!sawIdat) unsupported("PNG IEND расположен до IDAT.")
    }
    fun verify(input: BufferedInputStream, fileLength: Long?) {
        if (fileLength == null || fileLength < MIN_PNG_BYTES) unsupported("PNG файл слишком короткий.")
        readExactly(input, PNG_SIGNATURE.size)
        var offset = PNG_SIGNATURE.size.toLong()
        var firstChunk = true
        var sawIdat = false
        var idatEnded = false
        var sawIend = false
        val crcBuffer = ByteArray(CRC_BUFFER_BYTES)
        while (offset < fileLength) {
            if (fileLength - offset < CHUNK_OVERHEAD) unsupported("PNG chunk заголовок или CRC усечён.")
            val chunkHeader = readExactly(input, CHUNK_HEADER_BYTES)
            val chunkLength = u32be(chunkHeader, 0)
            val type = ascii(chunkHeader, PNG_TYPE_OFFSET, PNG_TYPE_LENGTH)
            if (chunkLength > fileLength - offset - CHUNK_OVERHEAD) unsupported("PNG chunk выходит за границы файла.")
            if (firstChunk && !validFirst(type, chunkLength)) unsupported("PNG должен начинаться с полного IHDR chunk.")
            if (type in setOf("acTL", "fcTL", "fdAT")) unsupported("Анимированный PNG не поддерживается.")
            if (duplicateHeader(type, firstChunk)) unsupported("PNG содержит повторный IHDR chunk.")
            
            if (type == "IDAT") {
                requireContiguous(idatEnded)
                sawIdat = true
            } else if (sawIdat) {
                idatEnded = true
            }
            if (type == "IHDR") {
                verifyPngIhdr(input, chunkHeader)
                offset += CHUNK_OVERHEAD + chunkLength
                firstChunk = false
                continue
            }
            if (type == "IEND") {
                validateEnd(chunkLength, sawIdat)
                verifyPngChunkCrc(input, chunkHeader, chunkLength, crcBuffer)
                offset += CHUNK_OVERHEAD
                sawIend = true
                if (offset != fileLength) unsupported("PNG содержит данные за пределами IEND.")
                break
            }
            verifyPngChunkCrc(input, chunkHeader, chunkLength, crcBuffer)
            offset += CHUNK_OVERHEAD + chunkLength
            firstChunk = false
        }
        if (!sawIdat || !sawIend) unsupported("PNG не содержит полный IDAT/IEND блок.")
    }


    private fun verifyPngIhdr(input: InputStream, header: ByteArray) {
        val ihdr = readExactly(input, PNG_IHDR_LENGTH.toInt())
        val width = u32be(ihdr, 0)
        val height = u32be(ihdr, PNG_IHDR_HEIGHT)
        if (width !in 1L..MAX_SOURCE_EDGE || height !in 1L..MAX_SOURCE_EDGE || width * height > MAX_SOURCE_PIXELS) {
            unsupported("Размер или геометрия PNG превышают лимит проверки.")
        }
        if (!validPngDepth(u8(ihdr[PNG_IHDR_COLOR]), u8(ihdr[PNG_IHDR_DEPTH])) ||
            u8(ihdr[PNG_IHDR_COMPRESSION]) != 0 || u8(ihdr[PNG_IHDR_FILTER]) != 0 ||
            u8(ihdr[PNG_IHDR_INTERLACE]) !in PNG_INTERLACE) {
            unsupported("PNG IHDR использует неподдерживаемые параметры изображения.")
        }
        val crc = CRC32()
        crc.update(header, PNG_TYPE_OFFSET, PNG_TYPE_LENGTH)
        crc.update(ihdr)
        val declared = u32be(readExactly(input, PNG_CRC_LENGTH), 0)
        if (crc.value != declared) unsupported("Контрольная сумма PNG chunk не совпадает.")
    }

    /** PNG CRC covers the four type bytes followed by the chunk data, not its length. */
    private fun verifyPngChunkCrc(input: InputStream, header: ByteArray, length: Long, buffer: ByteArray) {
        val crc = CRC32()
        crc.update(header, PNG_TYPE_OFFSET, PNG_TYPE_LENGTH)
        var remaining = length
        while (remaining > 0) {
            val requested = minOf(buffer.size.toLong(), remaining).toInt()
            val count = input.read(buffer, 0, requested)
            if (count !in 1..requested) unsupported("PNG chunk усечён или не читается.")
            crc.update(buffer, 0, count)
            remaining -= count
        }
        val declared = u32be(readExactly(input, PNG_CRC_LENGTH), 0)
        if (crc.value != declared) unsupported("Контрольная сумма PNG chunk не совпадает.")
    }


    private fun u8(value: Byte): Int = value.toInt() and BYTE_MASK
    private fun u32be(bytes: ByteArray, offset: Int): Long {
        var result = 0L
        repeat(PNG_CRC_LENGTH) { result = (result shl BYTE_BITS) or u8(bytes[offset + it]).toLong() }
        return result
    }
    private fun ascii(bytes: ByteArray, offset: Int, length: Int): String =
        String(bytes, offset, length, Charsets.US_ASCII)
    private fun readExactly(input: InputStream, size: Int): ByteArray {
        val bytes = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val count = input.read(bytes, offset, size - offset)
            if (count !in 1..(size - offset)) unsupported("PNG усечён.")
            offset += count
        }
        return bytes
    }
    private fun unsupported(message: String): Nothing = throw UnsupportedExportImageException(message)
}
