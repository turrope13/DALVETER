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
        val granted = MetForegroundAccess(inUse = true, online = true, locationPermissionGranted = true)
        val refused = session.dispatch(location, { NOW }, { true }, { false }, contact, access = { granted })
        check(refused is MetRequestSession.Result.Blocked && opens == 0 && store.retryUntil() == 0L)
        println("PASS no consent: zero transport opens and no cooldown record")
        val denied = listOf(granted.copy(inUse = false), granted.copy(online = false),
            granted.copy(locationPermissionGranted = false))
        check(session.dispatch(location, { NOW }, { true }, { true }, contact) is MetRequestSession.Result.Blocked)
        for (access in denied) {
            check(session.dispatch(location, { NOW }, { true }, { true }, contact, access = { access }) is MetRequestSession.Result.Blocked)
        }
        check(opens == 0 && store.retryUntil() == 0L)
        println("PASS default, background, offline and denied location permission: no open or persistence")
        val first = session.dispatch(location, { NOW }, { true }, { true }, contact, access = { granted })
        check(first is MetRequestSession.Result.Received && first.response.status == 403 && opens == 1)
        val premature = session.dispatch(location, { NOW + 61_000 }, { true }, { true }, contact, access = { granted })
        check(premature is MetRequestSession.Result.Blocked && opens == 1 && store.retryUntil() >= NOW + THREE_HOURS) {
            "failed identical request reopened before non-Nordic interval: opens=$opens"
        }
        println("PASS failed request still reserves the whole conservative non-Nordic window")
        val later = session.dispatch(location, { NOW + THREE_HOURS }, { true }, { true }, contact, access = { granted })
        check(later is MetRequestSession.Result.Received && opens == 2)
        println("PASS exact three-hour synthetic boundary allows fresh decision")

        val revokedStore = MetRetryStore(temporary.resolve("revoked"))
        val revokedSession = MetRequestSession(MetRequestCoordinator(revokedStore), MetHttpsTransport(open = {
            error("Access was revoked before the connection could be opened")
        }))
        var accessChecks = 0
        val raced = runCatching {
            revokedSession.dispatch(location, { NOW }, { true }, { true }, contact, access = {
                if (++accessChecks < 3) granted else granted.copy(online = false)
            })
        }.exceptionOrNull()
        check(raced is java.io.IOException && accessChecks == 3)
        check(revokedStore.retryUntil() == NOW + THREE_HOURS)
        println("PASS access loss at transport boundary: zero opens and retained reservation")

        val key = MetForecastAdapter.coordinateKey(location)!!
        val valid = WeatherForecast(location.id, NOW - 1000, NOW + 2000, MetForecastAdapter.SOURCE,
            MetForecastAdapter.CREDIT,
            hourly = listOf(WeatherForecastPoint(NOW + 1000, temperatureC = 8.0)),
            metCache = MetCacheMetadata(key.latitude, key.longitude, null))
        val snapshot = WeatherSnapshot(locations = listOf(location), forecasts = listOf(valid))
        val readOnly = MetRefreshPipeline(revokedSession,
            { WeatherLoadResult.Success(snapshot.locations, snapshot.observations, snapshot.forecasts) },
            { _, _ -> error("Offline candidate must not write shared local forecasts") })
        val offline = { granted.copy(online = false) }
        val reused = readOnly.refresh(location, { NOW }, { true }, { true }, contact, access = offline)
        check(reused is WeatherForecastResult.Available && reused.fromCache && reused.forecast == valid)
        val stale = readOnly.refresh(location, { NOW + 3000 }, { true }, { true }, contact, access = offline)
        check(stale is WeatherForecastResult.Unavailable && snapshot.forecasts.single() == valid)
        println("PASS offline: fresh forecast may be reused; stale bytes stay untouched")

        var cityOpens = 0
        val publicCity = MetPilotCity.MOSCOW.location()
        val citySession = MetRequestSession(MetRequestCoordinator(MetRetryStore(temporary.resolve("city"))),
            MetHttpsTransport(open = { url ->
                cityOpens++
                check(url.toExternalForm() == "https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=55.75&lon=37.62")
                NoNetworkConnection(url, 403)
            }))
        val cityAccess = { MetForegroundAccess(inUse = true, online = true, publicCityConsent = true) }
        check(citySession.dispatch(publicCity, { NOW }, { false }, { true }, contact, access = cityAccess) is MetRequestSession.Result.Blocked)
        check(citySession.dispatch(publicCity, { NOW }, { true }, { false }, contact, access = cityAccess) is MetRequestSession.Result.Blocked)
        check(citySession.dispatch(publicCity.copy(latitude = 55.11), { NOW }, { true }, { true }, contact, access = cityAccess) is MetRequestSession.Result.Blocked)
        check(cityOpens == 0)
        check(citySession.dispatch(publicCity, { NOW }, { true }, { true }, contact, access = cityAccess) is MetRequestSession.Result.Received)
        check(cityOpens == 1)
        println("PASS explicit public city pilot: terms/consent gates, rejects arbitrary coordinates, one request")
    } finally {
        temporary.deleteRecursively()
    }
}
