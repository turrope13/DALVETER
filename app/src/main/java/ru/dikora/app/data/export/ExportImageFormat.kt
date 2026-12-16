package ru.dikora.app.data.export

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.CancellationException
import java.util.zip.CRC32

/** Formats admitted by DIKORA only after structural probing and a successful platform decode. */
enum class ExportImageFormat(
    val mimeType: String,
    val extension: String,
    private val aliases: Set<String> = setOf(mimeType),
    private val extensions: Set<String> = setOf(extension)
) {
    JPEG("image/jpeg", "jpg", setOf("image/jpeg", "image/jpg"), setOf("jpg", "jpeg")),
    PNG("image/png", "png"),
    GIF("image/gif", "gif"),
    WEBP("image/webp", "webp"),
    BMP("image/bmp", "bmp", setOf("image/bmp", "image/x-ms-bmp", "image/x-bmp")),
    TIFF("image/tiff", "tif", setOf("image/tiff", "image/tif"), setOf("tif", "tiff")),
    HEIC("image/heic", "heic", setOf("image/heic", "image/heif"), setOf("heic")),
    HEIF("image/heif", "heif", setOf("image/heif", "image/heic"), setOf("heif")),
    AVIF("image/avif", "avif");

    fun acceptsMime(value: String): Boolean = value.trim().lowercase() in aliases
    fun acceptsExtension(value: String): Boolean = value.trim().removePrefix(".").lowercase() in extensions
    fun isHeifFamilyWith(other: ExportImageFormat): Boolean =
        this in setOf(HEIC, HEIF) && other in setOf(HEIC, HEIF)

    companion object {
        fun forMetadata(mime: String, extension: String): ExportImageFormat? =
            values().singleOrNull { it.acceptsMime(mime) && it.acceptsExtension(extension) }
    }
}

data class ValidatedExportImage(val format: ExportImageFormat, val sha256: ByteArray, val byteCount: Long)

/** Bounded format probing plus an Android ImageDecoder pass; it never re-encodes source pixels. */
object ExportImageVerifier {
    internal const val MAX_ENCODED_IMAGE_BYTES = 16L * 1024 * 1024
    private const val MAX_FTYP_BOX_BYTES = 4096
    private const val BMFF_BOX_HEADER = 8
    private const val BMFF_EXTENDED_SIZE = 8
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
    private const val WEBP_VP8X_LENGTH = 10
    private const val WEBP_VP8X_ANIMATION = 0x02
    private const val WEBP_VP8X_RESERVED = 0xc1
    private const val WEBP_CANVAS_WIDTH = 4
    private const val WEBP_CANVAS_HEIGHT = 7
    private const val MAX_DECODED_EDGE = 1024
    private const val MAX_SOURCE_EDGE = 100_000
    private const val MAX_SOURCE_PIXELS = 100_000_000L

    @Throws(IOException::class)
    fun validate(source: DikoraExportSource, declaredMime: String, archivePath: String,
        checkCancellation: () -> Unit = {}): ValidatedExportImage {
        checkCancellation()
        if (!source.isAvailable()) throw MissingExportFileException("Фотография отсутствует или недоступна для чтения.")
        val extension = archivePath.substringAfterLast('.', "")
        val metadataFormat = ExportImageFormat.forMetadata(declaredMime, extension)
            ?: unsupported("MIME-тип и расширение фотографии не совпадают или не поддерживаются.")
        requireImageDecoderApi()
        val fileLength = source.lengthBytes()
        checkEncodedLength(fileLength)
        if (fileLength == 0L) throw EmptyExportPhotoException("Фотография пуста.")
        val bytes = readSnapshot(source, checkCancellation)
        if (fileLength != null && bytes.size.toLong() != fileLength) {
            unsupported("Фотография усечена или изменилась во время проверки.")
        }
        val detected = bytes.inputStream().buffered(MAX_FTYP_BOX_BYTES).use {
            detectFormat(it, bytes.size.toLong())
        }
        checkCancellation()
        if (detected != metadataFormat && !detected.isHeifFamilyWith(metadataFormat)) {
            unsupported("Фактический формат фотографии не совпадает с MIME и расширением.")
        }
        ensureDecoderCanValidate(detected)
        decodeWithAndroid(bytes).recycle()
        checkCancellation()
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
        checkCancellation()
        return ValidatedExportImage(detected, hash, bytes.size.toLong())
    }

    private fun readSnapshot(source: DikoraExportSource, checkCancellation: () -> Unit): ByteArray =
        try {
            BoundedExportImageInput(source.open(), MAX_ENCODED_IMAGE_BYTES, checkCancellation).use { it.readBytes() }
        } catch (error: IOException) {
            throw ExportSourceReadException("Не удалось прочитать фотографию для проверки.", error)
        }

    /** Signature/container probe exposed for focused format tests; it is not sufficient by itself to export. */
    @Throws(IOException::class)
    fun probe(source: DikoraExportSource, checkCancellation: () -> Unit = {}): ExportImageFormat {
        checkCancellation()
        if (!source.isAvailable()) throw MissingExportFileException("Фотография отсутствует или недоступна для чтения.")
        val length = source.lengthBytes()
        checkEncodedLength(length)
        if (length == 0L) throw EmptyExportPhotoException("Фотография пуста.")
        return try {
            BoundedExportImageInput(source.open(), MAX_ENCODED_IMAGE_BYTES, checkCancellation).buffered(MAX_FTYP_BOX_BYTES).use { detectFormat(it, length) }
        } catch (error: UnsupportedExportImageException) {
            throw error
        } catch (error: EmptyExportPhotoException) {
            throw error
        } catch (error: MissingExportFileException) {
            throw error
        } catch (error: IOException) {
            throw ExportSourceReadException("Не удалось прочитать структуру фотографии.", error)
        }
    }

    /** Copies bytes only after the identical source bytes have been validated by preflight. */
    @Throws(IOException::class)
    fun copyIfUnchanged(source: DikoraExportSource, validation: ValidatedExportImage, output: java.io.OutputStream,
        checkCancellation: () -> Unit = {}) {
        checkCancellation()
        checkEncodedLength(validation.byteCount)
        if (!source.isAvailable()) throw MissingExportFileException("Фотография исчезла до записи в ZIP.")
        val currentLength = source.lengthBytes()
        if (currentLength != null && currentLength != validation.byteCount)
            throw ExportSourceReadException("Размер фотографии изменился после проверки.", IOException("Размер источника изменился."))
        val hash = MessageDigest.getInstance("SHA-256")
        val input = try {
            BoundedExportImageInput(source.open(), validation.byteCount, checkCancellation).buffered(16 * 1024)
        } catch (error: IOException) {
            throw ExportSourceReadException("Не удалось открыть фотографию для записи.", error)
        }
        input.use { stream ->
            val buffer = ByteArray(16 * 1024)
            var countTotal = 0L
            while (true) {
                checkCancellation()
                val count = try { stream.read(buffer) } catch (error: IOException) {
                    throw ExportSourceReadException("Не удалось прочитать фотографию при записи.", error)
                }
                checkCancellation()
                if (count < 0) break
                if (count == 0) throw IOException("Чтение фотографии остановилось.")
                if (count.toLong() > validation.byteCount - countTotal) throw IOException("Фотография увеличилась после проверки.")
                countTotal += count
                hash.update(buffer, 0, count)
                output.write(buffer, 0, count)
            }
            checkCancellation()
            if (countTotal != validation.byteCount || !MessageDigest.isEqual(hash.digest(), validation.sha256)) {
                throw ExportSourceReadException("Фотография изменилась после проверки; архив отклонён.", IOException("SHA-256 или размер источника изменился."))
            }
        }
    }

    private fun checkEncodedLength(length: Long?) {
        if (length != null && length !in 0L..MAX_ENCODED_IMAGE_BYTES)
            unsupported("Размер файла фотографии превышает лимит 16 МиБ или некорректен.")
    }

    private fun requireImageDecoderApi() {
        if (Build.VERSION.SDK_INT < 28) {
            unsupported("Экспорт фотографий недоступен на Android 8.0/8.1 (API 26-27): для безопасной проверки требуется Android 9 (API 28) или новее. Фото не включено в архив.")
        }
    }

    private fun ensureDecoderCanValidate(format: ExportImageFormat) {
        requireImageDecoderApi()
        when (format) {
            ExportImageFormat.GIF -> unsupported("GIF-анимация не поддерживается: проверка только первого кадра недостаточна.")
            ExportImageFormat.TIFF -> unsupported("TIFF не поддерживается системным валидатором DALVETER.")
            ExportImageFormat.AVIF -> if (Build.VERSION.SDK_INT < 31) {
                unsupported("AVIF требует Android 12 (API 31) или новее и доступного системного декодера.")
            }
            else -> Unit
        }
    }

    private fun decodeWithAndroid(bytes: ByteArray): Bitmap {
        try {
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val buffer = java.nio.ByteBuffer.wrap(bytes)
                try {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(buffer)) { decoder, info, _ ->
                        val width = info.size.width
                        val height = info.size.height
                        if (width <= 0 || height <= 0 || width > MAX_SOURCE_EDGE || height > MAX_SOURCE_EDGE ||
                            width.toLong() * height.toLong() > MAX_SOURCE_PIXELS) {
                            unsupported("Размер или геометрия фотографии превышают лимит проверки.")
                        }
                        val sampleX = (width + MAX_DECODED_EDGE - 1) / MAX_DECODED_EDGE
                        val sampleY = (height + MAX_DECODED_EDGE - 1) / MAX_DECODED_EDGE
                        decoder.setTargetSampleSize(maxOf(1, maxOf(sampleX, sampleY)))
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE)
                        decoder.setOnPartialImageListener { false }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (decoderError: Exception) {
                    if (decoderError is UnsupportedExportImageException) throw decoderError
                    decodeWithBitmapFactory(bytes, decoderError)
                }
            } else {
                decodeWithBitmapFactory(bytes, null)
            }
            if (bitmap.width <= 0 || bitmap.height <= 0 || bitmap.width > MAX_DECODED_EDGE || bitmap.height > MAX_DECODED_EDGE) {
                bitmap.recycle()
                unsupported("Системный декодер вернул некорректный результат.")
            }
            return bitmap
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: UnsupportedExportImageException) {
            throw error
        } catch (error: Exception) {
            unsupported("Системный декодер отклонил повреждённое или неподдерживаемое изображение.", error)
        }
    }

    private fun decodeWithBitmapFactory(bytes: ByteArray, decoderError: Throwable?): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0 || width > MAX_SOURCE_EDGE || height > MAX_SOURCE_EDGE ||
            width.toLong() * height.toLong() > MAX_SOURCE_PIXELS)
            unsupported("Размер или геометрия фотографии превышают лимит проверки.", decoderError)
        var sample = 1
        while ((maxOf(width, height) + sample - 1) / sample > MAX_DECODED_EDGE) sample *= 2
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: unsupported("Системный декодер отклонил повреждённое или неподдерживаемое изображение.", decoderError)
        if (bmp.width <= 0 || bmp.height <= 0 || bmp.width > MAX_SOURCE_EDGE || bmp.height > MAX_SOURCE_EDGE ||
            bmp.width.toLong() * bmp.height.toLong() > MAX_SOURCE_PIXELS) {
            bmp.recycle()
            unsupported("Размер или геометрия фотографии превышают лимит проверки.")
        }
        return bmp
    }

    private fun detectFormat(input: BufferedInputStream, fileLength: Long?): ExportImageFormat {
        input.mark(MAX_FTYP_BOX_BYTES + 32)
        val header = readAtMost(input, 64)
        input.reset()
        if (header.isEmpty()) throw EmptyExportPhotoException("Фотография пуста.")
        if (header.size >= 3 && u8(header[0]) == JPEG_PREFIX && u8(header[1]) == JPEG_SOI && u8(header[2]) == JPEG_PREFIX) {
            if (header.size < 4 || u8(header[3]) == JPEG_STUFFED || u8(header[3]) == JPEG_PREFIX) unsupported("Заголовок JPEG усечён или некорректен.")
            verifyJpegMarkers(input, fileLength)
            return ExportImageFormat.JPEG
        }
        if (header.size >= PNG_SIGNATURE.size && PNG_SIGNATURE.indices.all { header[it] == PNG_SIGNATURE[it] }) {
            verifyPngChunks(input, fileLength)
            return ExportImageFormat.PNG
        }
        if (header.size >= 6 && (ascii(header, 0, 6) == "GIF87a" || ascii(header, 0, 6) == "GIF89a")) return ExportImageFormat.GIF
        if (header.size >= 4 && ascii(header, 0, 4) == "RIFF" && header.size >= 12 && ascii(header, 8, 4) == "WEBP") {
            verifyWebpChunks(input, header, fileLength)
            return ExportImageFormat.WEBP
        }
        if (header.size >= 2 && ascii(header, 0, 2) == "BM") {
            verifyBmpHeader(input, fileLength)
            return ExportImageFormat.BMP
        }
        if (header.size >= 4 && isTiffSignature(header)) return ExportImageFormat.TIFF
        if (header.size >= 8 && ascii(header, 4, 4) == "ftyp") return detectIsoBmff(input, fileLength)
        unsupported("Формат фотографии не распознан или не поддерживается.")
    }

    private fun verifyJpegMarkers(input: BufferedInputStream, fileLength: Long?) {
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
            if (marker == JPEG_SOI || marker == JPEG_STUFFED) unsupported("Вложенный или пустой маркер JPEG.")
            if (marker in JPEG_FRAMES) {
                if (sawFrame) unsupported("JPEG содержит повторный кадр.")
                verifyJpegFrame(reader)
                sawFrame = true
            } else if (marker !in JPEG_RST_FIRST..JPEG_RST_LAST && marker != JPEG_TEM) {
                val length = (reader.byte() shl 8) or reader.byte()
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
        if (!sawScan || !sawFrame || reader.remaining != 0L || input.read() != -1) {
            unsupported("JPEG конец изображения расположен неверно.")
        }
    }


    private fun verifyJpegFrame(reader: JpegReader) {
        val length = (reader.byte() shl 8) or reader.byte()
        if (length < JPEG_FRAME_MIN) unsupported("Заголовок кадра JPEG усечён.")
        val frame = reader.read(length - 2)
        val height = (u8(frame[JPEG_FRAME_HEIGHT]) shl 8) or u8(frame[JPEG_FRAME_HEIGHT + 1])
        val width = (u8(frame[JPEG_FRAME_WIDTH]) shl 8) or u8(frame[JPEG_FRAME_WIDTH + 1])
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
            while (code == JPEG_PREFIX) code = byte()
            return code
        }

        fun marker(): Int {
            if (byte() != JPEG_PREFIX) unsupported("Маркер JPEG нарушен.")
            return markerCode()
        }

        fun segment(length: Int) {
            val payload = length - 2L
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
                if (byte() != JPEG_PREFIX) continue
                val code = markerCode()
                if (code != JPEG_STUFFED && code !in JPEG_RST_FIRST..JPEG_RST_LAST) return code
            }
        }
    }

    private fun verifyPngChunks(input: BufferedInputStream, fileLength: Long?) {
        if (fileLength == null || fileLength < 8L + 25L) unsupported("PNG файл слишком короткий.")
        readExactly(input, PNG_SIGNATURE.size)
        var offset = PNG_SIGNATURE.size.toLong()
        var firstChunk = true
        var sawIdat = false
        var idatEnded = false
        var sawIend = false
        val crcBuffer = ByteArray(8192)
        while (offset < fileLength) {
            if (fileLength - offset < 12L) unsupported("PNG chunk заголовок или CRC усечён.")
            val chunkHeader = readExactly(input, 8)
            val chunkLength = u32be(chunkHeader, 0)
            val type = ascii(chunkHeader, 4, 4)
            if (chunkLength > fileLength - offset - 12L) unsupported("PNG chunk выходит за границы файла.")
            if (firstChunk && (type != "IHDR" || chunkLength != PNG_IHDR_LENGTH)) unsupported("PNG должен начинаться с полного IHDR chunk.")
            if (type in setOf("acTL", "fcTL", "fdAT")) unsupported("Анимированный PNG не поддерживается.")
            if (type == "IHDR" && !firstChunk) unsupported("PNG содержит повторный IHDR chunk.")
            if (type == "IHDR") verifyPngIhdr(input, chunkHeader)
            if (type == "IDAT") {
                if (idatEnded) unsupported("PNG содержит несмежные IDAT блоки.")
                sawIdat = true
            } else if (sawIdat) {
                idatEnded = true
            }
            if (type == "IHDR") {
                offset += 12L + chunkLength
                firstChunk = false
                continue
            }
            if (type == "IEND") {
                if (chunkLength != 0L) unsupported("PNG IEND chunk имеет неверную длину.")
                if (!sawIdat) unsupported("PNG IEND расположен до IDAT.")
                verifyPngChunkCrc(input, chunkHeader, chunkLength, crcBuffer)
                offset += 12L
                sawIend = true
                if (offset != fileLength) unsupported("PNG содержит данные за пределами IEND.")
                break
            }
            verifyPngChunkCrc(input, chunkHeader, chunkLength, crcBuffer)
            offset += 12L + chunkLength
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
        if (u8(ihdr[PNG_IHDR_DEPTH]) !in PNG_BIT_DEPTHS || u8(ihdr[PNG_IHDR_COLOR]) !in PNG_COLOR_TYPES ||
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
        crc.update(header, 4, 4)
        var remaining = length
        while (remaining > 0) {
            val requested = minOf(buffer.size.toLong(), remaining).toInt()
            val count = input.read(buffer, 0, requested)
            if (count !in 1..requested) unsupported("PNG chunk усечён или не читается.")
            crc.update(buffer, 0, count)
            remaining -= count
        }
        val declared = u32be(readExactly(input, 4), 0)
        if (crc.value != declared) unsupported("Контрольная сумма PNG chunk не совпадает.")
    }

    private fun verifyWebpChunks(input: BufferedInputStream, header: ByteArray, fileLength: Long?) {
        if (fileLength == null) unsupported("Невозможно проверить длину контейнера WebP.")
        val riffLength = u32le(header, 4) + 8L
        if (riffLength != fileLength || riffLength < 20L) unsupported("Длина RIFF/WebP контейнера некорректна.")
        readExactly(input, 12)
        var offset = 12L
        var imageChunks = 0
        var chunkCount = 0
        var hasExtendedHeader = false
        while (offset < riffLength) {
            if (riffLength - offset < 8L) unsupported("Усечён заголовок WebP chunk.")
            val chunkHeader = readExactly(input, 8)
            val type = ascii(chunkHeader, 0, 4)
            val chunkLength = u32le(chunkHeader, 4)
            val paddedLength = chunkLength + (chunkLength and 1L)
            if (paddedLength > riffLength - offset - 8L) unsupported("Длина WebP chunk выходит за границы RIFF.")
            if (type == "VP8X") {
                if (chunkCount != 0 || hasExtendedHeader) {
                    unsupported("VP8X должен быть первым и единственным расширенным заголовком WebP.")
                }
                if (chunkLength != WEBP_VP8X_LENGTH.toLong()) unsupported("Заголовок VP8X имеет неверную длину.")
                val extended = readExactly(input, WEBP_VP8X_LENGTH)
                if (u8(extended[0]) and WEBP_VP8X_RESERVED != 0) unsupported("Заголовок VP8X содержит запрещённые флаги.")
                if (u8(extended[0]) and WEBP_VP8X_ANIMATION != 0) unsupported("Анимированный WebP не поддерживается.")
                val width = webp24(extended, WEBP_CANVAS_WIDTH) + 1
                val height = webp24(extended, WEBP_CANVAS_HEIGHT) + 1
                if (width > MAX_SOURCE_EDGE || height > MAX_SOURCE_EDGE || width.toLong() * height > MAX_SOURCE_PIXELS) {
                    unsupported("Размер холста WebP превышает лимит проверки.")
                }
                hasExtendedHeader = true
                val pad = (chunkLength and 1L).toInt()
                if (pad != 0) readExactly(input, pad)
                offset += 8L + chunkLength + pad
            } else {
                if (type == "VP8 " || type == "VP8L") imageChunks++
                if (type == "ANIM" || type == "ANMF") unsupported("Анимированный WebP не поддерживается.")
                skipExactly(input, paddedLength)
                offset += 8L + paddedLength
            }
            chunkCount++
        }
        if (offset != riffLength || imageChunks != 1 || (hasExtendedHeader && imageChunks != 1)) {
            unsupported("WebP контейнер не содержит ровно одно полное статическое изображение.")
        }
    }

    private fun verifyBmpHeader(input: BufferedInputStream, fileLength: Long?) {
        if (fileLength == null || fileLength < BMP_MIN_BYTES) unsupported("BMP файл слишком короткий для заголовка.")
        input.mark(MAX_BMP_HEADER_BYTES)
        val prefix = readExactly(input, BMP_FILE_HEADER + BMP_DIB_SIZE_BYTES)
        val declaredSize = u32le(prefix, 2)
        val pixelOffset = u32le(prefix, 10)
        val dibSize = u32le(prefix, 14)
        if (declaredSize != fileLength || dibSize < BMP_DIB_OS2 || dibSize > MAX_BMP_HEADER_BYTES ||
            BMP_FILE_HEADER + dibSize > fileLength || pixelOffset < BMP_FILE_HEADER + dibSize || pixelOffset >= fileLength) {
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
        if (raw == Long.MIN_VALUE) unsupported("Высота BMP некорректна.")
        return kotlin.math.abs(raw)
    }

    private fun bmpEncodingSupported(dib: ByteArray): Boolean {
        val planes = u16le(dib, BMP_PLANES_OFFSET)
        val bitCount = u16le(dib, BMP_BITCOUNT_OFFSET)
        val compression = u32le(dib, BMP_COMPRESSION_OFFSET)
        return planes == BMP_PLANES_REQUIRED && bitCount in BMP_BIT_COUNTS && compression in BMP_ALLOWED_COMPRESSION
    }

    private fun detectIsoBmff(input: BufferedInputStream, fileLength: Long?): ExportImageFormat {
        if (fileLength == null) unsupported("Невозможно подтвердить длину ISO BMFF файла.")
        input.mark(MAX_FTYP_BOX_BYTES + 32)
        val first = readExactly(input, 8)
        val size32 = u32be(first, 0)
        val type = ascii(first, 4, 4)
        if (type != "ftyp") unsupported("Отсутствует ISO BMFF ftyp box.")
        val boxSize: Long
        val headerSize: Int
        if (size32 == 1L) {
            val extended = readExactly(input, 8)
            boxSize = u64be(extended, 0)
            headerSize = 16
        } else {
            if (size32 == 0L) unsupported("ISO BMFF ftyp box с неопределённой длиной не поддерживается.")
            boxSize = size32
            headerSize = 8
        }
        if (boxSize < headerSize + 8L || boxSize > MAX_FTYP_BOX_BYTES || boxSize > fileLength || (boxSize - headerSize - 8L) % 4L != 0L) {
            unsupported("ISO BMFF ftyp box имеет некорректную длину или выходит за границы файла.")
        }
        input.reset()
        val box = readExactly(input, boxSize.toInt())
        input.reset()
        val major = ascii(box, headerSize, 4)
        val brands = mutableListOf(major)
        var offset = headerSize + 8
        while (offset + 4 <= box.size) {
            brands += ascii(box, offset, 4)
            offset += 4
        }
        val hasAvif = brands.any { it in AVIF_BRANDS }
        val hasHeic = brands.any { it in HEIC_BRANDS }
        val majorGenericHeif = major in GENERIC_HEIF_BRANDS
        if (hasAvif && hasHeic || majorGenericHeif && hasAvif) {
            unsupported("ISO BMFF brands неоднозначны между HEIF и AVIF.")
        }
        if (brands.any { it == "avis" || it == "msf1" }) {
            unsupported("Последовательности AVIF/HEIF не поддерживаются.")
        }
        verifyStillImageBoxes(input, fileLength)
        return when {
            hasAvif -> ExportImageFormat.AVIF
            hasHeic -> ExportImageFormat.HEIC
            brands.any { it in GENERIC_HEIF_BRANDS } -> ExportImageFormat.HEIF
            else -> unsupported("ISO BMFF brand не определяет поддерживаемый HEIC/HEIF/AVIF формат.")
        }
    }

    private fun verifyStillImageBoxes(input: BufferedInputStream, fileLength: Long) {
        input.reset()
        var offset = 0L
        var metaCount = 0
        while (offset < fileLength) {
            if (fileLength - offset < BMFF_BOX_HEADER) unsupported("ISO BMFF box усечён.")
            val header = readExactly(input, BMFF_BOX_HEADER)
            val size32 = u32be(header, 0)
            val type = ascii(header, 4, 4)
            val boxSize: Long
            val consumed: Int
            if (size32 == 1L) {
                val extended = readExactly(input, BMFF_EXTENDED_SIZE)
                boxSize = u64be(extended, 0)
                consumed = BMFF_BOX_HEADER + BMFF_EXTENDED_SIZE
            } else {
                if (size32 == 0L) unsupported("ISO BMFF box с неопределённой длиной не поддерживается.")
                boxSize = size32
                consumed = BMFF_BOX_HEADER
            }
            if (boxSize < consumed || boxSize > fileLength - offset) unsupported("ISO BMFF box выходит за границы файла.")
            if (type == "moov") unsupported("Видео ISO BMFF не поддерживается.")
            if (type == "meta") metaCount++
            skipExactly(input, boxSize - consumed)
            offset += boxSize
        }
        if (offset != fileLength || metaCount != 1) unsupported("HEIF/AVIF должен содержать ровно один meta box.")
    }


    private fun webp24(bytes: ByteArray, offset: Int): Int =
        u8(bytes[offset]) or (u8(bytes[offset + 1]) shl 8) or (u8(bytes[offset + 2]) shl 16)

    private fun isTiffSignature(header: ByteArray): Boolean =
        header.size >= 4 && ((ascii(header, 0, 2) == "II" && u8(header[2]) == 42 && u8(header[3]) == 0) ||
            (ascii(header, 0, 2) == "MM" && u8(header[2]) == 0 && u8(header[3]) == 42))

    private fun readAtMost(input: InputStream, max: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream(max)
        val buffer = ByteArray(minOf(max, 1024))
        while (output.size() < max) {
            val count = input.read(buffer, 0, minOf(buffer.size, max - output.size()))
            if (count < 0) break
            if (count == 0) throw IOException("Чтение фотографии остановилось.")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun readExactly(input: InputStream, size: Int): ByteArray {
        val bytes = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val count = input.read(bytes, offset, size - offset)
            if (count < 0) unsupported("Контейнер изображения усечён.")
            if (count == 0) throw IOException("Чтение фотографии остановилось.")
            offset += count
        }
        return bytes
    }

    private fun skipExactly(input: InputStream, size: Long) {
        var remaining = size
        val buffer = ByteArray(8192)
        while (remaining > 0L) {
            val count = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (count < 0) unsupported("WebP chunk усечён.")
            if (count == 0) throw IOException("Чтение фотографии остановилось.")
            remaining -= count
        }
    }

    private fun u8(value: Byte): Int = value.toInt() and 0xff
    private fun u16le(bytes: ByteArray, offset: Int): Int =
        u8(bytes[offset]) or (u8(bytes[offset + 1]) shl 8)
    private fun i32le(bytes: ByteArray, offset: Int): Int =
        (u8(bytes[offset]) or (u8(bytes[offset + 1]) shl 8) or
            (u8(bytes[offset + 2]) shl 16) or (u8(bytes[offset + 3]) shl 24))
    private fun u32le(bytes: ByteArray, offset: Int): Long =
        u8(bytes[offset]).toLong() or (u8(bytes[offset + 1]).toLong() shl 8) or
            (u8(bytes[offset + 2]).toLong() shl 16) or (u8(bytes[offset + 3]).toLong() shl 24)
    private fun u32be(bytes: ByteArray, offset: Int): Long =
        (u8(bytes[offset]).toLong() shl 24) or (u8(bytes[offset + 1]).toLong() shl 16) or
            (u8(bytes[offset + 2]).toLong() shl 8) or u8(bytes[offset + 3]).toLong()
    private fun u64be(bytes: ByteArray, offset: Int): Long {
        var value = 0L
        repeat(8) { index ->
            val next = u8(bytes[offset + index]).toLong()
            if (value > (Long.MAX_VALUE - next) / 256L) unsupported("ISO BMFF box length overflows.")
            value = value * 256L + next
        }
        return value
    }
    private fun ascii(bytes: ByteArray, offset: Int, length: Int): String =
        String(bytes, offset, length, Charsets.US_ASCII)

    private fun unsupported(message: String, cause: Throwable? = null): Nothing =
        throw UnsupportedExportImageException(message, cause)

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
    private val PNG_BIT_DEPTHS = setOf(1, 2, 4, 8, 16)
    private val PNG_COLOR_TYPES = setOf(0, 2, 3, 4, 6)
    private val PNG_INTERLACE = setOf(0, 1)
    private const val JPEG_PREFIX = 0xff
    private const val JPEG_SOI = 0xd8
    private const val JPEG_EOI = 0xd9
    private const val JPEG_SOS = 0xda
    private const val JPEG_TEM = 0x01
    private const val JPEG_STUFFED = 0x00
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
    private val AVIF_BRANDS = setOf("avif", "avis")
    private val HEIC_BRANDS = setOf("heic", "heix", "hevc", "hevx", "heis", "hevm")
    private val GENERIC_HEIF_BRANDS = setOf("mif1", "msf1")
}

class EmptyExportPhotoException(message: String) : IOException(message)
class UnsupportedExportImageException(message: String, cause: Throwable? = null) : IOException(message, cause)
