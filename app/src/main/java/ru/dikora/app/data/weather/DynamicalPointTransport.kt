package ru.dikora.app.data.weather

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.time.Instant
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

/**
 * Fixed public point-source endpoint. Accepts an allowlisted region or explicitly typed coarse model cell, never raw GPS.
 * The caller must enforce consent and durable admission before invoking it, and decode the returned model.
 */
internal class DynamicalPointTransport(
    private val open: (URL) -> HttpsURLConnection = { it.openConnection() as HttpsURLConnection },
    private val maxBytes: Int = 2 * 1024 * 1024,
) {
    companion object {
        private const val ENDPOINT = "https://api.dynamical.org/v1/forecasts"
        private const val HOUR = 3_600_000L
        private val VARIABLES = listOf("temperature_2m", "pressure_reduced_to_mean_sea_level",
            "relative_humidity_2m", "wind_u_10m", "wind_v_10m",
            "precipitation_surface", "total_cloud_cover_atmosphere")

        fun queryIdFor(regionId: String): String {
            require(WeatherGatewayDecoder.centerFor(regionId) != null)
            return "DALVETER_REGION_$regionId"
        }
    }

    init { require(maxBytes in 1..2 * 1024 * 1024) }

    fun get(regionId: String, now: Long, check: () -> Unit): WeatherGatewayHttpResult {
        check()
        val center = requireNotNull(WeatherGatewayDecoder.centerFor(regionId)) { "Регион вне списка опорных городов" }
        val point = center.location()
        return getPoint(requireNotNull(point.latitude), requireNotNull(point.longitude), queryIdFor(regionId), now, check)
    }

    /** Only the typed coarse model point. Local coverage, consent and admission remain caller checks. */
    fun getGps(cell: WeatherGpsCell, now: Long, check: () -> Unit): WeatherGatewayHttpResult {
        check()
        require(cell.kind == WeatherGpsCellKind.GFS)
        return getPoint(cell.latitudeKey.toDouble(), cell.longitudeKey.toDouble(), "DALVETER_GPS_GRID", now, check)
    }

    private fun getPoint(latitude: Double, longitude: Double, queryId: String, now: Long,
                         check: () -> Unit): WeatherGatewayHttpResult {
        check()
        require(now in 1..Long.MAX_VALUE - 170 * HOUR)
        require(latitude.isFinite() && longitude.isFinite() && latitude in -90.0..90.0 && longitude in -180.0..180.0)
        val start = now / HOUR * HOUR
        val from = Instant.ofEpochMilli(start).toString()
        val end = Instant.ofEpochMilli(start + 169 * HOUR).toString()
        val variableJson = VARIABLES.joinToString(",") { "\"$it\"" }
        // Every interpolated value is a fixed query ID, a finite public-reference or coarse cell coordinate,
        // a fixed variable name, or an ISO UTC timestamp. No external URL or user input is interpolated.
        val request = """{"queries":[{"dataProductId":"noaa-gfs-forecast","location":{"latitude":$latitude,"longitude":$longitude},"queryId":"$queryId","initTime":"latest","validTimeStart":"$from","validTimeEnd":"$end","variables":[$variableJson]}]}"""
            .toByteArray(Charsets.UTF_8)
        require(request.size <= 4096)

        val deadline = System.nanoTime() + 30_000_000_000L
        fun permitted() {
            check()
            if (System.nanoTime() - deadline >= 0L) throw IOException("Превышено время ожидания модели")
        }
        permitted()
        val conn = open(URL(ENDPOINT))
        try {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 8_000
            conn.readTimeout = 20_000
            conn.useCaches = false
            conn.requestMethod = "POST"
            conn.doInput = true
            conn.doOutput = true
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept-Encoding", "identity")
            conn.setRequestProperty("Connection", "close")
            conn.setRequestProperty("User-Agent", "DALVETER-weather/1.0")
            conn.setFixedLengthStreamingMode(request.size)
            permitted()
            conn.outputStream.use { output ->
                permitted()
                output.write(request)
                permitted()
            }
            permitted()
            val code = conn.responseCode
            permitted()
            if (code == 429 || code == 503) {
                val retry = conn.getHeaderField("Retry-After")?.trim()
                    ?.takeIf { it.length in 1..80 && it.all { ch -> ch in ' '..'~' } }
                return WeatherGatewayHttpResult.RateLimited(retry)
            }
            if (code != 200) return WeatherGatewayHttpResult.Unavailable(code)
            val type = conn.getHeaderField("Content-Type")?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
            if (type != "application/json") throw IOException("Неверный формат ответа модели")
            val encoding = conn.getHeaderField("Content-Encoding")?.trim()?.lowercase(Locale.ROOT) ?: "identity"
            if (encoding != "identity") throw IOException("Неподдерживаемое кодирование ответа модели")
            val expected = conn.contentLengthLong
            if (expected == 0L || expected > maxBytes) throw IOException("Недопустимый размер ответа модели")
            val out = ByteArrayOutputStream(minOf(maxBytes,8192))
            conn.inputStream.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    permitted()
                    val limit = minOf(buffer.size, maxBytes - out.size() + 1)
                    val n = input.read(buffer,0,limit)
                    if (n == -1) break
                    if (n !in 1..limit || n > maxBytes - out.size()) throw IOException("Превышен размер ответа модели")
                    out.write(buffer,0,n)
                }
            }
            permitted()
            if (out.size() == 0 || (expected >= 0 && expected != out.size().toLong())) throw IOException("Неполный ответ модели")
            val body = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(out.toByteArray())).toString()
            return WeatherGatewayHttpResult.Ok(body)
        } finally {
            conn.disconnect()
        }
    }
}
