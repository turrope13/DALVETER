package ru.dikora.app.data.weather

import java.net.URL
import java.nio.file.Files
import java.security.cert.Certificate
import javax.net.ssl.HttpsURLConnection

private const val NOW = 1_797_007_200_000L
private const val THREE_HOURS = 3 * 60 * 60 * 1000L

private class NoNetworkConnection(url: URL, private val status: Int) : HttpsURLConnection(url) {
    override fun disconnect() = Unit
    override fun usingProxy() = false
    override fun connect(): Nothing = error("Live network is not a test operation")
    override fun getResponseCode() = status
    override fun getHeaderField(name: String): String? = null
    override fun getCipherSuite() = "fake"
    override fun getLocalCertificates(): Array<Certificate>? = null
    override fun getServerCertificates(): Array<Certificate> = emptyArray()
}

fun main() {
    val temporary = Files.createTempDirectory("met-fake-only").toFile()
    val location = WeatherLocation(id = "synthetic", name = "Synthetic", latitude = 55.123456, longitude = 37.987654)
    val contact = "synthetic@example.invalid"
    try {
        var opens = 0
        val store = MetRetryStore(temporary.resolve("retry"))
        val session = MetRequestSession(MetRequestCoordinator(store), MetHttpsTransport(open = { url ->
            opens++
            NoNetworkConnection(url, 403)
        }))
        val refused = session.dispatch(location, { NOW }, { true }, { false }, contact)
        check(refused is MetRequestSession.Result.Blocked && opens == 0 && store.retryUntil() == 0L)
        println("PASS no consent: zero transport opens and no cooldown record")
        val first = session.dispatch(location, { NOW }, { true }, { true }, contact)
        check(first is MetRequestSession.Result.Received && first.response.status == 403 && opens == 1)
        val premature = session.dispatch(location, { NOW + 61_000 }, { true }, { true }, contact)
        check(premature is MetRequestSession.Result.Blocked && opens == 1 && store.retryUntil() >= NOW + THREE_HOURS) {
            "failed identical request reopened before non-Nordic interval: opens=$opens"
        }
        println("PASS failed request still reserves the whole conservative non-Nordic window")
        val later = session.dispatch(location, { NOW + THREE_HOURS }, { true }, { true }, contact)
        check(later is MetRequestSession.Result.Received && opens == 2)
        println("PASS exact three-hour synthetic boundary allows fresh decision")
    } finally {
        temporary.deleteRecursively()
    }
}
