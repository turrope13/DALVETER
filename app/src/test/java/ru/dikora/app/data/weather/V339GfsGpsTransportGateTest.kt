package ru.dikora.app.data.weather

import android.app.Application
import android.content.Context
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URL
import java.security.cert.Certificate
import javax.net.ssl.HttpsURLConnection

/** Synthetic public grid points and fake HTTPS transport; zero live calls. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
class V339GfsGpsTransportGateTest {
    private val now = 1798777290863L
    private val cell = requireNotNull(WeatherGpsCell.fromGfsCoordinates(58.512345, 49.741234))
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = context.getSharedPreferences(DynamicalRequestGate.PREFERENCES_NAME, Context.MODE_PRIVATE)

    @Before fun clearGate() { assertTrue(prefs.edit().clear().commit()) }

    private class FakeConnection(url: URL) : HttpsURLConnection(url) {
        val sent = ByteArrayOutputStream()
        var disconnected = false
        override fun connect() {}
        override fun disconnect() { disconnected = true }
        override fun usingProxy() = false
        override fun getCipherSuite() = "FAKE_TEST_ONLY"
        override fun getLocalCertificates(): Array<Certificate>? = null
        override fun getServerCertificates(): Array<Certificate>? = null
        override fun getOutputStream() = sent
        override fun getInputStream() = ByteArrayInputStream("{}".toByteArray())
        override fun getResponseCode() = 200
        override fun getContentLengthLong() = 2L
        override fun getHeaderField(name: String?) = when (name) {
            "Content-Type" -> "application/json"
            "Content-Encoding" -> "identity"
            else -> null
        }
    }

    @Test fun exactFixedEndpointAndQueryContainsOnlyCoarseCell() {
        var connection: FakeConnection? = null
        val transport = DynamicalPointTransport(open={ url -> FakeConnection(url).also { connection=it } })
        assertEquals(WeatherGatewayHttpResult.Ok("{}"), transport.getGps(cell, now) {})
        val c = requireNotNull(connection)
        assertEquals("https://api.dynamical.org/v1/forecasts", c.url.toString())
        assertEquals("POST", c.requestMethod)
        assertFalse(c.instanceFollowRedirects)
        assertTrue(c.disconnected)
        val root = MetJsonDocument.parse(c.sent.toString("UTF-8")) {}
        val queries = root["queries"] as List<*>
        assertEquals(1, queries.size)
        val q = queries.single() as Map<*,*>
        assertEquals("DALVETER_GPS_GRID", q["queryId"])
        assertEquals("noaa-gfs-forecast", q["dataProductId"])
        assertEquals(7, (q["variables"] as List<*>).size)
        val point = q["location"] as Map<*,*>
        assertEquals(58.5, (point["latitude"] as Number).toDouble(), 0.0)
        assertEquals(49.75, (point["longitude"] as Number).toDouble(), 0.0)
        assertFalse(c.sent.toString("UTF-8").contains("58.512345"))
        assertFalse(c.sent.toString("UTF-8").contains("49.741234"))
        assertFalse(c.sent.toString("UTF-8").contains(cell.id))
    }

    @Test fun rejectsMetCellBeforeOpeningConnection() {
        var calls = 0
        val transport = DynamicalPointTransport(open={ url -> calls++; FakeConnection(url) })
        val met = requireNotNull(WeatherGpsCell.fromCoordinates(58.5,49.75))
        assertTrue(runCatching { transport.getGps(met, now) {} }.isFailure)
        assertEquals(0,calls)
    }

    @Test fun durableGpsAdmissionNeverPersistsCoordinatesAndSharesGlobalGate() {
        val gate = DynamicalRequestGate(context)
        assertEquals(DynamicalAdmission.Allowed, gate.reserveGps(now) {})
        assertEquals(DynamicalAdmission.Wait(10_740), DynamicalRequestGate(context).reserveGps(now+60_000) {})
        assertEquals(DynamicalAdmission.Wait(14), gate.reserve("RU-KIR",now+1_000) {})
        assertEquals(setOf("globalNextAllowedAt","gpsNextAllowedAt"),prefs.all.keys)
        assertEquals(now+3*3_600_000L,prefs.getLong("gpsNextAllowedAt",0))
        assertEquals(DynamicalAdmission.Allowed, DynamicalRequestGate(context).reserveGps(now+3*3_600_000L) {})
    }

    @Test fun providerGpsBackoffAlsoStopsRegionAdmissionAndNeverShortens() {
        val gate = DynamicalRequestGate(context)
        assertEquals(DynamicalAdmission.Allowed, gate.reserveGps(now) {})
        assertTrue(gate.deferGps(now+1_000,"14400"))
        assertTrue(gate.deferGps(now+2_000,"1"))
        assertEquals(DynamicalAdmission.Wait(14_399), DynamicalRequestGate(context).reserveGps(now+2_000) {})
        assertEquals(DynamicalAdmission.Wait(14_399), gate.reserve("RU-KIR",now+2_000) {})
    }

    @Test fun cancellationBeforeGpsReservationDoesNotWrite() {
        val gate = DynamicalRequestGate(context)
        assertTrue(runCatching { gate.reserveGps(now) { throw IllegalStateException("cancelled") } }.isFailure)
        assertTrue(prefs.all.isEmpty())
    }
}
