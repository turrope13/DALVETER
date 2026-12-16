package ru.dikora.app.data.export

import java.io.BufferedInputStream
import java.io.InputStream

internal object JpegExportHeader {
    const val PREFIX = 0xff
    const val SOI = 0xd8
    private const val JPEG_EOI = 0xd9
    private const val JPEG_SOS = 0xda
    private const val JPEG_TEM = 0x01
    const val STUFFED = 0x00
    private const val JPEG_RST_FIRST = 0xd0
    private const val JPEG_RST_LAST = 0xd7
    private const val JPEG_MAX_SEGMENTS = 1024
    private const val JPEG_MIN_BYTES = 4L
    private const val JPEG_FRAME_MIN = 8
    private const val JPEG_FRAME_HEIGHT = 1
    private const val JPEG_FRAME_WIDTH = 3
    private const val JPEG_SOF0 = 0xc0
    private const val JPEG_SOF1 = 0xc1
    private const val JPEG_SOF2 = 0xc2
    private const val JPEG_SOF3 = 0xc3
    private const val JPEG_SOF5 = 0xc5
    private const val JPEG_SOF6 = 0xc6
    private const val JPEG_SOF7 = 0xc7
    private const val JPEG_SOF9 = 0xc9
    private const val JPEG_SOF10 = 0xca
    private const val JPEG_SOF11 = 0xcb
    private const val JPEG_SOF13 = 0xcd
    private const val JPEG_SOF14 = 0xce
    private const val JPEG_SOF15 = 0xcf
    private val JPEG_FRAMES = setOf(JPEG_SOF0, JPEG_SOF1, JPEG_SOF2, JPEG_SOF3, JPEG_SOF5, JPEG_SOF6, JPEG_SOF7, JPEG_SOF9, JPEG_SOF10, JPEG_SOF11, JPEG_SOF13, JPEG_SOF14, JPEG_SOF15)
    private const val BYTE_BITS = 8
    private const val LENGTH_BYTES = 2
    private const val BUFFER_BYTES = 8192
    private const val BYTE_MASK = 0xff
    private const val MAX_SOURCE_EDGE = 100_000
    private const val MAX_SOURCE_PIXELS = 100_000_000L
    private const val MAX_ENCODED_IMAGE_BYTES = ExportImageVerifier.MAX_ENCODED_IMAGE_BYTES

    private fun invalidMarker(marker: Int) = marker == SOI || marker == STUFFED
    private fun hasPayload(marker: Int) = marker !in JPEG_RST_FIRST..JPEG_RST_LAST && marker != JPEG_TEM
    private fun complete(scan: Boolean, frame: Boolean, reader: JpegReader, input: InputStream) =
        scan && frame && reader.remaining == 0L && input.read() == -1

    fun verify(input: BufferedInputStream, fileLength: Long?) {
        if (fileLength == null || fileLength !in JPEG_MIN_BYTES..MAX_ENCODED_IMAGE_BYTES) {
            unsupported("JPEG файл слишком короткий или превышает лимит.")
        }
        val reader = JpegReader(input, fileLength)
        reader.byte()
        reader.byte()
        var marker = reader.marker()
        var sawScan = false
        var sawFrame = false
        var segments = 0
        while (marker != JPEG_EOI) {
            if (++segments > JPEG_MAX_SEGMENTS) unsupported("Слишком много сегментов JPEG.")
            if (invalidMarker(marker)) unsupported("Вложенный или пустой маркер JPEG.")
            if (marker in JPEG_FRAMES) {
                if (sawFrame) unsupported("JPEG содержит повторный кадр.")
                verifyJpegFrame(reader)
                sawFrame = true
            } else if (hasPayload(marker)) {
                val length = (reader.byte() shl BYTE_BITS) or reader.byte()
                reader.segment(length)
            }
            if (marker == JPEG_SOS) {
                if (!sawFrame) unsupported("JPEG скан расположен до кадра.")
                sawScan = true
                marker = reader.scanEnd()
            } else {
                marker = reader.marker()
            }
        }
        if (!complete(sawScan, sawFrame, reader, input)) {
            unsupported("JPEG конец изображения расположен неверно.")
        }
    }


    private fun verifyJpegFrame(reader: JpegReader) {
        val length = (reader.byte() shl BYTE_BITS) or reader.byte()
        if (length < JPEG_FRAME_MIN) unsupported("Заголовок кадра JPEG усечён.")
        val frame = reader.read(length - LENGTH_BYTES)
        val height = (u8(frame[JPEG_FRAME_HEIGHT]) shl BYTE_BITS) or u8(frame[JPEG_FRAME_HEIGHT + 1])
        val width = (u8(frame[JPEG_FRAME_WIDTH]) shl BYTE_BITS) or u8(frame[JPEG_FRAME_WIDTH + 1])
        if (width !in 1..MAX_SOURCE_EDGE || height !in 1..MAX_SOURCE_EDGE || width.toLong() * height > MAX_SOURCE_PIXELS) {
            unsupported("Размер или геометрия JPEG превышают лимит проверки.")
        }
    }

    private class JpegReader(private val input: InputStream, var remaining: Long) {
        fun byte(): Int {
            if (remaining <= 0) unsupported("JPEG усечён.")
            val value = input.read()
            if (value < 0) unsupported("JPEG усечён.")
            remaining--
            return value
        }

        private fun markerCode(): Int {
            var code = byte()
            while (code == PREFIX) code = byte()
            return code
        }

        fun marker(): Int {
            if (byte() != PREFIX) unsupported("Маркер JPEG нарушен.")
            return markerCode()
        }

        fun segment(length: Int) {
            val payload = length - LENGTH_BYTES.toLong()
            if (payload !in 0L..remaining) unsupported("Сегмент JPEG выходит за границы файла.")
            skipExactly(input, payload)
            remaining -= payload
        }

        fun read(size: Int): ByteArray {
            if (size < 0 || size.toLong() > remaining) unsupported("Сегмент JPEG выходит за границы файла.")
            val bytes = readExactly(input, size)
            remaining -= size
            return bytes
        }

        fun scanEnd(): Int {
            while (true) {
                if (byte() != PREFIX) continue
                val code = markerCode()
                if (code != STUFFED && code !in JPEG_RST_FIRST..JPEG_RST_LAST) return code
            }
        }
    }


    private fun u8(value: Byte): Int = value.toInt() and BYTE_MASK
    private fun readExactly(input: InputStream, size: Int): ByteArray {
        val bytes = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val count = input.read(bytes, offset, size - offset)
            if (count !in 1..(size - offset)) unsupported("JPEG усечён.")
            offset += count
        }
        return bytes
    }
    private fun skipExactly(input: InputStream, size: Long) {
        var remaining = size
        val buffer = ByteArray(BUFFER_BYTES)
        while (remaining > 0) {
            val requested = minOf(buffer.size.toLong(), remaining).toInt()
            val count = input.read(buffer, 0, requested)
            if (count !in 1..requested) unsupported("JPEG усечён.")
            remaining -= count
        }
    }
    private fun unsupported(message: String): Nothing = throw UnsupportedExportImageException(message)
}
