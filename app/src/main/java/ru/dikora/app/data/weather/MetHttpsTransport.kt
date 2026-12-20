package ru.dikora.app.data.weather

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.InflaterInputStream
import java.net.URL
import java.net.URI
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import javax.net.ssl.HttpsURLConnection

/** Blocking, bounded HTTPS transport. Not wired to the provider until terms/contact,
 * consent lifecycle and retry/cache coordination are available. Call on an IO worker. */
internal class MetHttpsTransport(
    private val open: (URL) -> HttpsURLConnection = { it.openConnection() as HttpsURLConnection },
    private val maxBytes: Int = 2 * 1024 * 1024
) {
    init { require(maxBytes in 1..2 * 1024 * 1024) }
    data class Response(val status: Int, val expires: String?, val lastModified: String?,
                        val retryAfter: String?, val json: String?) {
        fun document(checkCancellation: () -> Unit = {}): Map<String, Any?>? =
            json?.let { MetJsonDocument.parse(it, checkCancellation) }
    }

    fun execute(location: WeatherLocation, request: MetForecastAdapter.RequestPlan.Request,
                permissionStillGranted: () -> Boolean, checkCancellation: () -> Unit = {}): Response {
        fun permitted() {
            checkCancellation()
            if (!permissionStillGranted()) throw IOException("Передача координат не разрешена")
        }
        permitted()
        val key = requireNotNull(MetForecastAdapter.coordinateKey(location))
        require(key == request.key)
        val endpoint = "https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=${key.latitude}&lon=${key.longitude}"
        require(request.url == endpoint) { "Недопустимый адрес MET" }
        val ua = request.headers["User-Agent"] ?: error("Нет идентификатора MET")
        val agentPrefix = if (MetPilotCity.contains(location)) MetPilotCity.USER_AGENT_PREFIX else "DALVETER ("
        require(ua.startsWith(agentPrefix) && ua.endsWith(")") && ua.length in 16..211 && ua.all { it.code in 32..126 })
        require(request.headers["Accept"] == "application/json")
        require(request.headers.keys.all { it in setOf("User-Agent", "Accept", "If-Modified-Since") })
        request.headers["If-Modified-Since"]?.let { require(MetForecastAdapter.parseHttpDate(it) != null) }
        val deadline = System.nanoTime() + 30_000_000_000L
        var target = URI(endpoint)
        val seen = mutableSetOf(target)
        repeat(3) { hop ->
        if (hop > 0) permitted()
        if (System.nanoTime() - deadline >= 0L) throw IOException("Превышено время запроса MET")
        val connection = open(target.toURL())
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.useCaches = false
            connection.requestMethod = "GET"
            connection.doInput = true
            connection.doOutput = false
            for ((name, value) in request.headers) connection.setRequestProperty(name, value)
            connection.setRequestProperty("Accept-Encoding", "gzip, deflate")
            permitted()
            val status = connection.responseCode
            // Preserve a known server throttle even if permission was revoked during I/O.
            // No body is read and no further network request is made in this branch.
            if (status != 429 && status != 503) permitted()
            require(status in 100..599) { "Неверный HTTP-статус MET" }
            fun header(name: String): String? = connection.getHeaderField(name)?.takeIf { it.length <= 256 && it.all { c -> c.code in 32..126 } }
            val expiry = header("Expires")
            val modified = header("Last-Modified")
            val retry = header("Retry-After")
            if (status in setOf(301, 302, 303, 307, 308)) {
                val next = header("Location")?.let { safeRedirect(target, it, URI(endpoint)) }
                if (next != null && hop < 2 && seen.add(next)) {
                    target = next
                    return@repeat
                }
            }
            if (status != 200) return Response(status, expiry, modified, retry, null)
            val type = header("Content-Type")?.substringBefore(';')?.trim()?.lowercase(java.util.Locale.ROOT)
            if (type !in setOf("application/json", "application/geo+json")) throw IOException("Ответ MET не JSON")
            val encoding = connection.getHeaderField("Content-Encoding")
            val compression = encoding?.trim()?.lowercase(java.util.Locale.ROOT) ?: "identity"
            if (compression !in setOf("identity", "gzip", "deflate")) throw IOException("Неподдерживаемое кодирование MET")
            val size = connection.contentLengthLong
            if (size > maxBytes || size == 0L) throw IOException("Недопустимый размер ответа MET")
            val output = ByteArrayOutputStream(minOf(maxBytes, 8192))
            var wireBytes = 0L
            connection.inputStream.use { raw ->
                // Bound compressed bytes too, independently of decompressed bytes.
                val wire = object : FilterInputStream(raw) {
                    override fun read(): Int {
                        permitted()
                        if (System.nanoTime() - deadline >= 0L) throw IOException("Превышено время чтения MET")
                        val n = super.read()
                        if (n >= 0 && ++wireBytes > maxBytes) throw IOException("Слишком большой сетевой ответ MET")
                        return n
                    }
                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        if (len == 0) return 0
                        permitted()
                        if (System.nanoTime() - deadline >= 0L) throw IOException("Превышено время чтения MET")
                        val requested = minOf(len.toLong(), maxBytes - wireBytes + 1).toInt()
                        val n = super.read(b, off, requested)
                        if (n != -1) {
                            if (n !in 1..requested || n > maxBytes - wireBytes) throw IOException("Слишком большой или повреждённый сетевой ответ MET")
                            wireBytes += n
                        }
                        return n
                    }
                }
                val decoded: InputStream = when (compression) {
                    "gzip" -> GZIPInputStream(wire)
                    "deflate" -> InflaterInputStream(wire)
                    else -> wire
                }
                decoded.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    permitted()
                    if (System.nanoTime() - deadline >= 0L) throw IOException("Превышено время чтения MET")
                    val requested = minOf(buffer.size, maxBytes - output.size() + 1)
                    val n = input.read(buffer, 0, requested)
                    if (n == -1) break
                    if (n !in 1..requested || n > maxBytes - output.size()) throw IOException("Недопустимый размер ответа MET")
                    output.write(buffer, 0, n)
                }
                }
            }
            permitted()
            if (output.size() == 0 || size >= 0 && size != wireBytes) throw IOException("Неполный ответ MET")
            val json = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(output.toByteArray())).toString()
            return Response(status, expiry, modified, retry, json)
        } finally { connection.disconnect() }
        }
        throw IOException("Превышен лимит перенаправлений MET")
    }

    /** Allow only the same HTTPS endpoint/coordinate query (including a trailing slash).
     * Other destinations require explicit provider review; never forward coordinates cross-origin. */
    private fun safeRedirect(from: URI, location: String, original: URI): URI? {
        val next = try { from.resolve(URI(location)) } catch (_: IllegalArgumentException) { return null }
            catch (_: java.net.URISyntaxException) { return null }
        if (next.scheme != "https" || next.host != "api.met.no" || next.port !in setOf(-1, 443) ||
            next.rawUserInfo != null || next.rawFragment != null || next.rawQuery != original.rawQuery ||
            next.rawPath !in setOf(original.rawPath, original.rawPath + "/")) return null
        return next
    }
}
