package ru.dikora.app.data.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayInputStream
import java.net.URL
import java.security.cert.Certificate
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.HttpsURLConnection
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MetCityConsentCommitBoundaryTest {
    private enum class Revoke { NEVER, BEFORE_TRANSFORM, AFTER_TRANSFORM, OFFLINE_AFTER_TRANSFORM }
    private val now = Instant.parse("2026-12-11T12:00:00Z").toEpochMilli()

    @Test fun noRevocationCommitsValidSyntheticMet() = exercise(Revoke.NEVER)
    @Test fun revokeBeforeTransformCannotPersist() = exercise(Revoke.BEFORE_TRANSFORM)
    @Test fun revokeAfterTransformCannotPersist() = exercise(Revoke.AFTER_TRANSFORM)
    @Test fun networkLossAfterTransformCannotPersist() = exercise(Revoke.OFFLINE_AFTER_TRANSFORM)

    private fun exercise(revoke: Revoke) {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("dalveter_met_city_pilot", Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val backing = SharedPreferencesWeatherStorage.cityPilot(ctx)
        val location = MetPilotCity.MOSCOW.location()
        assertTrue(backing.update { it.copy(locations = listOf(location)) } is WeatherWriteResult.Updated)
        val before = backing.load() as WeatherLoadResult.Success
        val beforeBytes = requireNotNull(prefs.getString("weather_v1", null))
        assertTrue(before.forecasts.isEmpty())
        val allowed = AtomicBoolean(true)
        val online = AtomicBoolean(true)
        var opens = 0
        var entries = 0
        var transformed = false
        val json = """{"type":"Feature","geometry":{"type":"Point","coordinates":[37.62,55.75,100]},"properties":{"meta":{"units":{"air_temperature":"celsius"}},"timeseries":[{"time":"2026-12-11T13:00:00Z","data":{"instant":{"details":{"air_temperature":8.0}}}}]}}"""
        val temp = java.nio.file.Files.createTempDirectory("met-consent-no-network").toFile()
        try {
            val session = MetRequestSession(MetRequestCoordinator(MetRetryStore(temp.resolve("retry"))),
                MetHttpsTransport(open = { url ->
                    assertEquals("https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=55.75&lon=37.62", url.toExternalForm())
                    opens++
                    FakeMet200(url, json.toByteArray(Charsets.UTF_8))
                }))
            val pipeline = MetRefreshPipeline(session, backing::load, { beforeCommit, transform ->
                backing.updateGuarded(beforeCommit) { snapshot ->
                    entries++
                    assertEquals(before.forecasts, snapshot.forecasts)
                    assertTrue(allowed.get())
                    if (revoke == Revoke.BEFORE_TRANSFORM) allowed.set(false)
                    val candidate = transform(snapshot)
                    transformed = true
                    if (revoke == Revoke.AFTER_TRANSFORM) allowed.set(false)
                    if (revoke == Revoke.OFFLINE_AFTER_TRANSFORM) online.set(false)
                    candidate
                }
            })
            val result = pipeline.refresh(location, { now }, { true }, { allowed.get() },
                "fixture@example.invalid", access = ru.dikora.app.ui.screens.metCityLiveAccess({ true }, allowed::get, online::get))
            assertEquals(1, opens)
            assertEquals(1, entries)
            val after = backing.load() as WeatherLoadResult.Success
            val reopened = SharedPreferencesWeatherStorage.cityPilot(ctx).load() as WeatherLoadResult.Success
            val afterBytes = requireNotNull(prefs.getString("weather_v1", null))
            if (revoke == Revoke.NEVER) {
                assertTrue(transformed)
                assertTrue(result is WeatherForecastResult.Available)
                assertEquals(8.0, requireNotNull(after.forecasts.single().hourly.single().temperatureC), 0.0)
                assertEquals(after, reopened)
                assertNotEquals(beforeBytes, afterBytes)
                println("MET_CITY_BOUNDARY_CONTROL_OK opens=1 entries=1 available=1 persisted=1")
            } else {
                val unchanged = beforeBytes == afterBytes && before == after && before == reopened
                println("MET_CITY_BOUNDARY_REVOKED phase=$revoke opens=$opens entries=$entries transformed=$transformed unchanged=$unchanged available=${result is WeatherForecastResult.Available}")
                assertFalse(result is WeatherForecastResult.Available)
                assertEquals(revoke == Revoke.AFTER_TRANSFORM || revoke == Revoke.OFFLINE_AFTER_TRANSFORM, transformed)
                assertTrue("MET_REVOKED_BEFORE_COMMIT_PERSISTED", unchanged)
            }
        } finally {
            temp.deleteRecursively()
        }
    }

    private class FakeMet200(url: URL, private val body: ByteArray) : HttpsURLConnection(url) {
        override fun disconnect() = Unit
        override fun usingProxy() = false
        override fun connect(): Nothing = error("No live network in fixture")
        override fun getResponseCode() = 200
        override fun getHeaderField(name: String): String? = when (name) {
            "Content-Type" -> "application/json"
            "Expires" -> "Fri, 11 Dec 2026 14:00:00 GMT"
            "Last-Modified" -> "Fri, 11 Dec 2026 10:00:00 GMT"
            else -> null
        }
        override fun getContentLengthLong() = body.size.toLong()
        override fun getInputStream() = ByteArrayInputStream(body)
        override fun getCipherSuite() = "fake"
        override fun getLocalCertificates(): Array<Certificate>? = null
        override fun getServerCertificates(): Array<Certificate> = emptyArray()
    }
}
