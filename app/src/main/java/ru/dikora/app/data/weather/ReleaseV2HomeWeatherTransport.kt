package ru.dikora.app.data.weather

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.net.URL
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import javax.net.ssl.HttpsURLConnection

internal class ReleaseV2HomeWeatherTransport(
    endpoint: String,
    expectedHost: String,
    private val open: (URL) -> HttpsURLConnection = { it.openConnection() as HttpsURLConnection },
    private val maxBytes: Int = 2 * 1024 * 1024,
) {
    private val base = URI(endpoint)
    init {
        require(maxBytes in 1..2 * 1024 * 1024)
        require(expectedHost.isNotBlank() && expectedHost != "api.met.no")
        require(base.scheme == "https" && base.host == expectedHost && base.port in setOf(-1, 443) &&
            base.rawPath == "/v1/weather" && base.rawQuery == null && base.rawFragment == null && base.rawUserInfo == null)
    }
    fun get(regionId: String, check: () -> Unit): String {
        check()
        require(ReleaseV2HomeWeatherDecoder.city(regionId) != null)
        val target = URI(base.scheme, null, base.host, base.port, base.path, "regionId=$regionId", null)
        val deadline = System.nanoTime() + 15_000_000_000L
        fun permitted() {
            check()
            if (System.nanoTime() - deadline >= 0L) throw IOException("Превышено время запроса")
        }
        permitted()
        val c = open(target.toURL())
        try {
            c.instanceFollowRedirects = false
            c.connectTimeout = 5_000
            c.readTimeout = 8_000
            c.useCaches = false
            c.requestMethod = "GET"
            c.doInput = true
            c.doOutput = false
            c.setRequestProperty("Accept", "application/json")
            c.setRequestProperty("Accept-Encoding", "identity")
            permitted()
            if (c.responseCode != 200) throw IOException("Сервис прогноза недоступен")
            permitted()
            val type = c.getHeaderField("Content-Type")?.substringBefore(';')?.trim()?.lowercase(java.util.Locale.ROOT)
            if (type != "application/json") throw IOException("Неверный формат прогноза")
            val enc = c.getHeaderField("Content-Encoding")?.trim()?.lowercase(java.util.Locale.ROOT) ?: "identity"
            if (enc != "identity") throw IOException("Неверное кодирование прогноза")
            val size = c.contentLengthLong
            if (size == 0L || size > maxBytes) throw IOException("Недопустимый размер ответа")
            val out = ByteArrayOutputStream(minOf(maxBytes, 8192))
            c.inputStream.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    permitted()
                    val requested = minOf(buffer.size, maxBytes - out.size() + 1)
                    val n = input.read(buffer, 0, requested)
                    if (n == -1) break
                    if (n !in 1..requested || n > maxBytes - out.size()) throw IOException("Недопустимый размер ответа")
                    out.write(buffer, 0, n)
                }
            }
            permitted()
            if (out.size() == 0 || size >= 0 && size != out.size().toLong()) throw IOException("Неполный ответ")
            return Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(out.toByteArray())).toString()
        } finally { c.disconnect() }
    }
}
