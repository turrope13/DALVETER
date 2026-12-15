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
        if (b0 < 0 || b1 < 0) throw IOException("Unexpected EOF while reading U16")
        return (b0 and 0xFF) or ((b1 and 0xFF) shl 8)
    }

    fun readU32(): Long {
        val b = fieldBuffer
        if (!readExact(b, 0, 4)) throw IOException("Unexpected EOF while reading U32")
        return (b[0].toLong() and 0xFF) or
            ((b[1].toLong() and 0xFF) shl 8) or
            ((b[2].toLong() and 0xFF) shl 16) or
            ((b[3].toLong() and 0xFF) shl 24)
    }

    fun readU64(): Long {
        val b = fieldBuffer
        if (!readExact(b, 0, 8)) throw IOException("Unexpected EOF while reading U64")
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
