package ru.dikora.app.data.map

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CancellationException

private inline fun <reified T : Throwable> rejects(block: () -> Unit) {
    val result = runCatching(block).exceptionOrNull()
    check(result is T) { "Expected ${T::class.java.name}, got $result" }
}

fun main() {
    val sizes = listOf(0, 1, 8191, 8192, 8193, MAX_ROUTE_DOCUMENT_BYTES - 1, MAX_ROUTE_DOCUMENT_BYTES)
    for (size in sizes) {
        val expected = ByteArray(size) { (it % 251).toByte() }
        check(readRouteDocument(ByteArrayInputStream(expected)).contentEquals(expected))
    }
    val tooLarge = ByteArrayInputStream(ByteArray(MAX_ROUTE_DOCUMENT_BYTES + 2))
    rejects<IOException> { readRouteDocument(tooLarge) }
    check(tooLarge.available() == 1) { "Oversized provider over-read" }
    for (badCount in listOf(0, -2, 8193)) {
        val bad = object : InputStream() {
            override fun read(): Int = error("Unexpected single-byte read")
            override fun read(b: ByteArray, off: Int, len: Int): Int = badCount
        }
        rejects<IOException> { readRouteDocument(bad) }
    }
    val broken = object : InputStream() {
        override fun read(): Int = throw IOException("test provider failure")
        override fun read(b: ByteArray, off: Int, len: Int): Int = throw IOException("test provider failure")
    }
    rejects<IOException> { readRouteDocument(broken) }
    for (cancelAt in 1..3) {
        var calls = 0
        rejects<CancellationException> {
            readRouteDocument(ByteArrayInputStream(byteArrayOf(42))) {
                if (++calls == cancelAt) throw CancellationException("test cancellation")
            }
        }
        check(calls == cancelAt)
    }
    println("PASS: 15 route document cases (bounds, invalid reads, provider failure, cancellation)")
}
