package ru.dikora.app.data.weather

import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Fixed public point-source transport boundary; no production call site. */
internal class DynamicalPointTransport(
    private val open: (URL) -> HttpsURLConnection = { it.openConnection() as HttpsURLConnection },
    private val maxBytes: Int = 2 * 1024 * 1024,
) {
    fun get(regionId: String, now: Long, check: () -> Unit): WeatherGatewayHttpResult {
        check()
        return WeatherGatewayHttpResult.Unavailable(503)
    }
}
