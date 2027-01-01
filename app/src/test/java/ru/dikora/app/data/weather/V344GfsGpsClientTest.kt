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
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import java.security.cert.Certificate
import javax.net.ssl.HttpsURLConnection

/** Fake fixed HTTPS dispatch and real local gate; no actual GPS/network. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
class V344GfsGpsClientTest {
    private val now = 1798777290863L
    private val ctx: Context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = ctx.getSharedPreferences(DynamicalRequestGate.PREFERENCES_NAME,Context.MODE_PRIVATE)
    private val cell = requireNotNull(WeatherGpsCell.fromGfsCoordinates(58.5,49.75))
    @Before fun clearGate() { assertTrue(prefs.edit().clear().commit()) }

    private class Limited(url: URL) : HttpsURLConnection(url) {
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy() = false
        override fun getCipherSuite() = "FAKE"
        override fun getLocalCertificates(): Array<Certificate>? = null
        override fun getServerCertificates(): Array<Certificate>? = null
        override fun getOutputStream() = ByteArrayOutputStream()
        override fun getResponseCode() = 429
        override fun getHeaderField(name: String?) = if(name=="Retry-After") "14400" else null
    }

    @Test fun gpsAdmissionPrecedesSocketAndProviderBackoffStopsAllRequests() {
        var opens=0
        val gate=DynamicalRequestGate(ctx)
        val client=DynamicalPointClient(gate,DynamicalPointTransport(open={ url ->
            opens++
            assertEquals(now+3*3_600_000L,prefs.getLong("gpsNextAllowedAt",0))
            Limited(url)
        }),{now})
        val first=client.getGps(cell){}
        assertEquals(WeatherGatewayHttpResult.RateLimited("14400"),first)
        assertEquals(1,opens)
        assertEquals(WeatherGatewayHttpResult.RateLimited("14400"),client.getGps(cell){})
        assertEquals(WeatherGatewayHttpResult.RateLimited("14400"),client.get("RU-KIR"){})
        assertEquals(1,opens)
    }

    @Test fun failedTransportConsumesAdmissionWithoutRepeatedConnection() {
        var opens=0
        val gate=DynamicalRequestGate(ctx)
        val client=DynamicalPointClient(gate,DynamicalPointTransport(open={ _ ->
            opens++; throw IOException("fake failure")
        }),{now})
        assertTrue(runCatching{client.getGps(cell){}}.isFailure)
        assertEquals(1,opens)
        assertEquals(WeatherGatewayHttpResult.RateLimited("10800"),client.getGps(cell){})
        assertEquals(1,opens)
    }

    @Test fun metAndCancelledGpsDoNotReserveOrOpen() {
        var opens=0
        val client=DynamicalPointClient(DynamicalRequestGate(ctx),DynamicalPointTransport(open={url -> opens++; Limited(url) }),{now})
        val met=requireNotNull(WeatherGpsCell.fromCoordinates(58.5,49.75))
        assertTrue(runCatching{client.getGps(met){}}.isFailure)
        assertTrue(runCatching{client.getGps(cell){error("cancelled")}}.isFailure)
        assertTrue(prefs.all.isEmpty())
        assertEquals(0,opens)
    }
}
