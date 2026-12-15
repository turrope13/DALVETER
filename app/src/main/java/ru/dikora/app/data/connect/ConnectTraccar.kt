package ru.dikora.app.data.connect

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URI
import java.time.Instant
import javax.net.ssl.HttpsURLConnection

/** Read-only latest positions endpoint. No default server, no cleartext, no redirects. */
class TraccarEndpoint(origin: String, private val token: String) {
    private val base = traccarOrigin(origin)
    init { require(token.length in 1..4096 && token.all { it.code in 33..126 }) }
    val positionsUri: URI = URI("https", null, base.host, base.port, "/api/positions", null, null)
    fun fetch(check: () -> Unit = {}): ByteArray {
        check()
        val c = positionsUri.toURL().openConnection() as HttpsURLConnection
        try {
            c.instanceFollowRedirects = false; c.connectTimeout = 8000; c.readTimeout = 8000
            c.useCaches = false; c.requestMethod = "GET"
            c.setRequestProperty("Accept", "application/json")
            c.setRequestProperty("Authorization", "Bearer $token")
            val code=c.responseCode; check()
            if (code != 200) throw ConnectHttpFailure(code,c.getHeaderField("Retry-After"))
            if (c.contentType?.substringBefore(';')?.trim()?.equals("application/json", true) != true) throw ConnectFormatFailure()
            if (c.contentLengthLong > MAX_TRACCAR_BYTES) throw ConnectFormatFailure()
            return c.inputStream.use { readTraccarResponse(it,check) }
        } finally { c.disconnect() }
    }
}
const val MAX_TRACCAR_BYTES = 1024 * 1024
fun readTraccarResponse(input: InputStream, check: () -> Unit = {}): ByteArray =
    readTraccarResponseBounded(input, System::nanoTime, check)

internal fun readTraccarResponseBounded(input: InputStream, nanoTime: () -> Long, check: () -> Unit = {}): ByteArray {
    val out = ByteArrayOutputStream(); val buffer = ByteArray(8192)
    val started = nanoTime()
    fun deadline() { if(nanoTime() - started >= 16_000_000_000L) throw java.net.SocketTimeoutException("Response deadline") }
    while (true) {
        check()
        deadline()
        val count = input.read(buffer); check(); deadline(); if (count < 0) break
        if (count == 0) throw java.io.IOException("Response stream returned no data")
        if(out.size() + count > MAX_TRACCAR_BYTES) throw ConnectFormatFailure()
        out.write(buffer, 0, count)
    }
    return out.toByteArray()
}

data class TraccarFix(val fix: DogFix, val accuracyMeters: Double?)
/** Unknown IDs, invalid and outdated fixes never enter telemetry. */
class TraccarDecoder(bindings: Map<Long, String>) {
    private val bindings = bindings.toMap()
    init { require(bindings.size in 1..50 && bindings.keys.all { it > 0 } && bindings.values.toSet().size == bindings.size && bindings.values.all { it.matches(Regex("[A-Za-z0-9-]{1,64}")) }) }
    fun decode(row: Map<*, *>): TraccarFix? = runCatching {
        val dog = requireNotNull(bindings[row["deviceId"].exactLong()])
        require(row["valid"] == true && (row["outdated"] == null || row["outdated"] == false))
        val point = ConnectPoint(requireNotNull(row["latitude"] as? Number).toDouble(), requireNotNull(row["longitude"] as? Number).toDouble(), Instant.parse(row["fixTime"] as String))
        val attributes = row["attributes"] as? Map<*, *>
        val accuracy = (row["accuracy"] as? Number)?.toDouble()?.takeIf { it.isFinite() && it > 0 }
        TraccarFix(DogFix(dog, point, FeedKind.LIVE, batteryValue(attributes?.get("batteryLevel"))), accuracy)
    }.getOrNull()
}
