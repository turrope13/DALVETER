package ru.dikora.app.data.news

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.CookieHandler
import java.net.URL
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

internal const val MCHS_NEWS_MAX_BYTES = 1_048_576

internal sealed interface MchsNewsHttpResult {
    data class Ok(val body: ByteArray) : MchsNewsHttpResult
    data class RateLimited(val retryAfter: String?) : MchsNewsHttpResult
    data object Unavailable : MchsNewsHttpResult
}

/** Single fixed public GET. No user identifiers, authenticated API, redirect, or linked content fetch. */
internal class MchsNewsTransport(
    private val open: (URL) -> HttpsURLConnection = { it.openConnection() as HttpsURLConnection },
    private val maxBytes: Int = MCHS_NEWS_MAX_BYTES,
    private val source: MchsNewsSource = MchsNewsSource.FEDERAL,
) {
    init { require(maxBytes in 1..MCHS_NEWS_MAX_BYTES) }

    fun get(check: () -> Unit): MchsNewsHttpResult {
        val deadline = System.nanoTime() + 30_000_000_000L
        fun permitted() {
            check()
            if (System.nanoTime() - deadline >= 0L) throw IOException("Истекло время получения ленты.")
        }
        permitted()
        // The feed is anonymous. Never modify a shared handler or let it supply user cookies.
        if (CookieHandler.getDefault() != null) throw IOException("Анонимный запрос не подтверждён.")
        val conn = open(URL(source.feedUrl))
        try {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            conn.useCaches = false
            conn.requestMethod = "GET"
            conn.doInput = true
            conn.doOutput = false
            conn.setRequestProperty("Accept", "application/rss+xml, application/xml, text/xml")
            conn.setRequestProperty("Accept-Encoding", "identity")
            conn.setRequestProperty("Connection", "close")
            conn.setRequestProperty("User-Agent", "DALVETER-news/1.0")
            permitted()
            val code = conn.responseCode
            permitted()
            if (code == 429 || code == 503) {
                val retry = conn.getHeaderField("Retry-After")?.trim()
                    ?.takeIf { it.length in 1..80 && it.all { c -> c in ' '..'~' } }
                return MchsNewsHttpResult.RateLimited(retry)
            }
            if (code != 200) return MchsNewsHttpResult.Unavailable
            val type = conn.getHeaderField("Content-Type")?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
            if (type !in setOf("application/rss+xml", "application/xml", "text/xml"))
                throw IOException("Неподдерживаемый тип ленты.")
            val encoding = conn.getHeaderField("Content-Encoding")?.trim()?.lowercase(Locale.ROOT) ?: "identity"
            if (encoding != "identity") throw IOException("Неподдерживаемое кодирование ленты.")
            val expected = conn.contentLengthLong
            if (expected == 0L || expected > maxBytes) throw IOException("Недопустимый размер ленты.")
            val out = ByteArrayOutputStream(minOf(maxBytes,8192))
            conn.inputStream.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    permitted()
                    val limit = minOf(buffer.size, maxBytes - out.size() + 1)
                    val n = input.read(buffer,0,limit)
                    if (n == -1) break
                    if (n !in 1..limit || n > maxBytes - out.size()) throw IOException("Превышен размер ленты.")
                    out.write(buffer,0,n)
                }
            }
            permitted()
            if (out.size() == 0 || (expected >= 0 && expected != out.size().toLong()))
                throw IOException("Неполный ответ ленты.")
            return MchsNewsHttpResult.Ok(out.toByteArray())
        } finally {
            conn.disconnect()
        }
    }
}

