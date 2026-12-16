package ru.dikora.app.data.backup

import java.io.InputStream
import java.io.IOException

/** Physical input budget counts only newly read bytes, not inflater pushback. */
internal class ZipStreamReader(private val input: InputStream, private val maxPhysicalBytes: Long = Long.MAX_VALUE) {
    init { require(maxPhysicalBytes > 0) }
    private var physicalBytes = 0L
    private var failed = false

    private fun ensureReadable() { if (failed) throw IOException("ZIP stream previously failed") }
    private fun fail(message: String): Nothing { failed = true; throw IOException(message) }
    var position: Long = 0L
        private set
    private val pushback = ByteArray(131072)
    // Right-aligned pending bytes in stream order: bulk copy, no per-byte reversal.
    private var pushbackStart = pushback.size
    private val fieldBuffer = ByteArray(8)

    fun read(): Int {
        ensureReadable()
        if (pushbackStart < pushback.size) {
            position++
            return pushback[pushbackStart++].toInt() and 0xFF
        }
        val b = try { input.read() } catch (e: IOException) { failed = true; throw e }
        if (b !in -1..255) fail("Invalid ZIP byte")
        if (b != -1) { account(1); position++ }
        return b
    }

    fun read(b: ByteArray, off: Int, len: Int): Int {
        require(off >= 0 && len >= 0 && off <= b.size - len)
        ensureReadable()
        if (len == 0) return 0
        val copied = minOf(pushback.size - pushbackStart, len)
        if (copied > 0) {
            pushback.copyInto(b, off, pushbackStart, pushbackStart + copied)
            pushbackStart += copied
            position += copied
        }
        if (copied == len) return copied
        val remaining = maxPhysicalBytes - physicalBytes
        val requested = minOf((len - copied).toLong(), if (remaining == Long.MAX_VALUE) remaining else remaining + 1).toInt()
        val n = try { input.read(b, off + copied, requested) } catch (e: IOException) { failed = true; throw e }
        if (n < -1 || n == 0 || n > requested) fail("Invalid or stalled ZIP stream")
        if (n > 0) {
            account(n)
            position += n
            return copied + n
        }
        return if (copied > 0) copied else -1
    }

    private fun account(count: Int) {
        if (count.toLong() > maxPhysicalBytes - physicalBytes) fail("ZIP exceeds physical byte limit")
        physicalBytes += count
    }

    fun readExact(b: ByteArray, off: Int = 0, len: Int = b.size): Boolean {
        require(off >= 0 && len >= 0 && off <= b.size - len)
        var total = 0
        while (total < len) {
            val n = read(b, off + total, len - total)
            if (n < 0) return false
            total += n
        }
        return true
    }

    fun unread(bytes: ByteArray, off: Int, len: Int) {
        ensureReadable()
        require(off >= 0 && len >= 0 && off <= bytes.size - len && len.toLong() <= position)
        if (len == 0) return
        require(len <= pushbackStart) { "Pushback buffer overflow" }
        val start = pushbackStart - len
        bytes.copyInto(pushback, start, off, off + len)
        pushbackStart = start
        position -= len
    }

    fun readU16(): Int {
        val b0 = read()
        val b1 = read()
        if (b0 < 0 || b1 < 0) fail("Unexpected EOF while reading U16")
        return (b0 and 0xFF) or ((b1 and 0xFF) shl 8)
    }

    fun readU32(): Long {
        val b = fieldBuffer
        if (!readExact(b, 0, 4)) fail("Unexpected EOF while reading U32")
        return (b[0].toLong() and 0xFF) or
            ((b[1].toLong() and 0xFF) shl 8) or
            ((b[2].toLong() and 0xFF) shl 16) or
            ((b[3].toLong() and 0xFF) shl 24)
    }

    fun readU64(): Long {
        val b = fieldBuffer
        if (!readExact(b, 0, 8)) fail("Unexpected EOF while reading U64")
        var value = 0L
        for (i in 0 until 8) {
            value = value or ((b[i].toLong() and 0xFF) shl (i * 8))
        }
        return value
    }

    fun peekU32(): Long? {
        val b = fieldBuffer
        var count = 0
        while (count < 4) {
            val n = read(b, count, 4 - count)
            if (n < 0) break
            count += n
        }
        unread(b, 0, count)
        if (count != 4) return null
        return (b[0].toLong() and 0xFF) or
            ((b[1].toLong() and 0xFF) shl 8) or
            ((b[2].toLong() and 0xFF) shl 16) or
            ((b[3].toLong() and 0xFF) shl 24)
    }
}

/** Limit ZIP header metadata independently of the payload size. */
internal class ZipMetadataBudget(private val maximum: Long) {
    init { require(maximum > 0) }
    private var used = 0L
    fun consume(vararg lengths: Int): Boolean {
        if (lengths.any { it < 0 }) return false
        val amount = lengths.sumOf { it.toLong() }
        if (amount > maximum - used) return false
        used += amount
        return true
    }
}

internal class ZipDirectoryLimitException(message: String) : IOException(message)

private const val ZIP_U32_MAX = 0xFFFFFFFFL
private const val ZIP_U16_MAX = 0xFFFFL

/** Resolve the ZIP64 offset when the 32-bit central header uses a sentinel.
 * Individual entry sizes are already limited below 4 GiB by the backup policy.
 * Do not interpret unsupported ZIP64 size or multidisk entries as valid offsets.
 */
internal fun resolveZipLocalOffset(offset: Long, uncompressed: Long, compressed: Long, extra: ByteArray): Long {
    if (uncompressed == ZIP_U32_MAX || compressed == ZIP_U32_MAX)
        throw IOException("ZIP64 entry sizes are unsupported")
    if (offset != ZIP_U32_MAX) return offset
    var cursor = 0
    var resolved: Long? = null
    while (cursor < extra.size) {
        val field = readZipExtraField(extra, cursor)
        if (field.tag == 1) {
            if (resolved != null) throw IOException("Invalid ZIP64 offset field")
            resolved = readZip64Offset(extra, field)
        }
        cursor = field.end
    }
    return resolved ?: throw IOException("Missing ZIP64 offset field")
}

private data class ZipExtraField(val tag: Int, val start: Int, val end: Int)

private fun readZipExtraField(extra: ByteArray, cursor: Int): ZipExtraField {
    if (extra.size - cursor < 4) throw IOException("Truncated ZIP extra header")
    fun u16(at: Int) = (extra[at].toInt() and 255) or ((extra[at + 1].toInt() and 255) shl 8)
    val start = cursor + 4
    val length = u16(cursor + 2)
    if (length > extra.size - start) throw IOException("Truncated ZIP extra field")
    return ZipExtraField(u16(cursor), start, start + length)
}

private fun readZip64Offset(extra: ByteArray, field: ZipExtraField): Long {
    if (field.end - field.start != 8) throw IOException("Invalid ZIP64 offset field")
    var value = 0L
    for (i in 0 until 8) value = value or ((extra[field.start + i].toLong() and 255) shl (8 * i))
    if (value < 0) throw IOException("ZIP64 offset out of range")
    return value
}

private fun validObservedDirectory(entries: Long, size: Long, offset: Long, end: Long): Boolean =
    entries >= 0 && offset in 0..end && size == end - offset

/** Validate a single-disk archive footer against measured counts, size and offset.
 * ZIP64 and legacy records must agree with the measured directory. No sentinel
 * may bypass verification. The stream is positioned at the end of the directory.
 */
internal fun readZipDirectoryEnd(reader: ZipStreamReader, entries: Long, size: Long, offset: Long) {
    val directoryEnd = reader.position
    if (!validObservedDirectory(entries, size, offset, directoryEnd))
        throw IOException("Invalid observed ZIP directory")
    val hasZip64 = reader.peekU32() == 0x06064b50L
    if (hasZip64) readZip64DirectoryEnd(reader, entries, size, offset, directoryEnd)
    readClassicDirectoryEnd(reader, entries, size, offset, hasZip64)
    // Exact classic maximum values remain legal; larger measured values require ZIP64.
    if (!reader.readExact(ByteArray(reader.readU16()))) throw IOException("Truncated ZIP comment")
    if (reader.read() != -1) throw IOException("Trailing ZIP data")
}

private fun readZip64DirectoryEnd(
    reader: ZipStreamReader, entries: Long, size: Long, offset: Long, directoryEnd: Long
) {
    reader.readU32()
    val recordSize = reader.readU64()
    if (recordSize !in 44L..65536L) throw ZipDirectoryLimitException("Недопустимый размер Zip64 EOCD")
    reader.readU16() // version made by
    reader.readU16() // version needed
    val disk = reader.readU32()
    val startDisk = reader.readU32()
    val diskEntries = reader.readU64()
    val totalEntries = reader.readU64()
    val declaredSize = reader.readU64()
    val declaredOffset = reader.readU64()
    val singleDisk = disk == 0L && startDisk == 0L
    val matchingEntries = diskEntries == entries && totalEntries == entries
    if (!singleDisk || !matchingEntries || declaredSize != size || declaredOffset != offset)
        throw IOException("ZIP64 directory evidence mismatch")
    if (!reader.readExact(ByteArray((recordSize - 44).toInt())))
        throw IOException("Truncated ZIP64 end record")
    readZip64Locator(reader, directoryEnd)
}

private fun readZip64Locator(reader: ZipStreamReader, directoryEnd: Long) {
    if (reader.readU32() != 0x07064b50L || reader.readU32() != 0L ||
        reader.readU64() != directoryEnd || reader.readU32() != 1L)
        throw IOException("Invalid ZIP64 locator")
}

private fun readClassicDirectoryEnd(
    reader: ZipStreamReader, entries: Long, size: Long, offset: Long, hasZip64: Boolean
) {
    if (reader.readU32() != 0x06054b50L) throw IOException("Missing ZIP end record")
    val disk = reader.readU16()
    val startDisk = reader.readU16()
    val diskEntries = reader.readU16().toLong()
    val totalEntries = reader.readU16().toLong()
    val declaredSize = reader.readU32()
    val declaredOffset = reader.readU32()
    fun matches(value: Long, observed: Long, sentinel: Long): Boolean =
        if (value == sentinel && hasZip64) true else value == observed
    val singleDisk = disk == 0 && startDisk == 0
    val matchingEntries = diskEntries == totalEntries && matches(diskEntries, entries, ZIP_U16_MAX)
    val matchingGeometry = matches(declaredSize, size, ZIP_U32_MAX) &&
        matches(declaredOffset, offset, ZIP_U32_MAX)
    if (!singleDisk || !matchingEntries || !matchingGeometry)
        throw IOException("ZIP end directory evidence mismatch")
}
