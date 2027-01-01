package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.net.URL
import java.security.cert.Certificate
import javax.net.ssl.HttpsURLConnection

class V284GfsTransportBoundaryTest {
    private class StubConnection(
        url: URL, private val code: Int, private val body: String, private val headers: Map<String,String>,
    ) : HttpsURLConnection(url) {
        var reads=0
        var closed=false
        private val bytes=body.toByteArray(Charsets.UTF_8)
        override fun getResponseCode()=code
        override fun getHeaderField(name: String?)=name?.let(headers::get)
        override fun getContentLengthLong()=bytes.size.toLong()
        override fun getInputStream(): ByteArrayInputStream { reads++; return ByteArrayInputStream(bytes) }
        override fun disconnect() { closed=true }
        override fun usingProxy()=false
        override fun connect() {}
        override fun getCipherSuite()="test"
        override fun getLocalCertificates(): Array<Certificate>?=null
        override fun getServerCertificates(): Array<Certificate> = emptyArray()
    }

    @Test fun explicitGfsRouteOnlyUsesPinnedHttpsAndFixedRegionQuery() {
        var conn: StubConnection?=null
        val body="{\"publicModel\":true}"
        val transport=runCatching {
            WeatherGatewayTransport.forGfs("https://gw.example/v3/weather/gfs","gw.example",open={url ->
                StubConnection(url,200,body,mapOf("Content-Type" to "application/json")).also { conn=it }
            })
        }.getOrNull()
        assertNotNull("V284_GFS_PINNED_ROUTE",transport)
        assertEquals(WeatherGatewayHttpResult.Ok(body),transport!!.get("RU-KIR",{}))
        assertEquals("https://gw.example/v3/weather/gfs?regionId=RU-KIR",conn!!.url.toString())
        assertFalse(conn!!.instanceFollowRedirects)
        assertEquals("GET",conn!!.requestMethod)
        assertTrue(conn!!.closed)
        assertEquals(1,conn!!.reads)
    }

    @Test fun gfsRouteCannotBeUsedAsMetOrSendGpsOrDirectSource() {
        assertTrue(runCatching { WeatherGatewayTransport("https://gw.example/v3/weather/gfs","gw.example") }.isFailure)
        assertTrue("V284_GFS_MET_ROUTE_REJECTED",runCatching {
            WeatherGatewayTransport.forGfs("https://gw.example/v1/weather","gw.example")
        }.isFailure)
        for (host in listOf("api.met.no","api.dynamical.org","stac.dynamical.org","dynamical-noaa-gfs.s3.amazonaws.com")) {
            assertTrue(runCatching { WeatherGatewayTransport.forGfs("https://$host/v3/weather/gfs",host) }.isFailure)
        }
        for (bad in listOf("http://gw.example/v3/weather/gfs","https://gw.example:8443/v3/weather/gfs",
            "https://gw.example/v3/weather/gfs?regionId=RU-KIR","https://other.example/v3/weather/gfs")) {
            assertTrue(runCatching { WeatherGatewayTransport.forGfs(bad,"gw.example") }.isFailure)
        }
        var dispatched=0
        val transport=WeatherGatewayTransport.forGfs("https://gw.example/v3/weather/gfs","gw.example",open={
            dispatched++;error("invalid request must never dispatch")
        })
        val cell=requireNotNull(WeatherGpsCell.fromCoordinates(58.5,49.75))
        assertTrue(runCatching { transport.getGpsCell(cell,{}) }.isFailure)
        assertTrue(runCatching { transport.get("APP-CRIMEA",{}) }.isFailure)
        assertEquals(0,dispatched)
    }

    @Test fun gfsHttp202KeepsRetryAfterAndNeverReadsFakeForecast() {
        var conn:StubConnection?=null
        val transport=runCatching {
            WeatherGatewayTransport.forGfs("https://gw.example/v3/weather/gfs","gw.example",open={url ->
                StubConnection(url,202,"not a forecast",mapOf("Retry-After" to "15")).also {conn=it}
            })
        }.getOrNull()
        assertNotNull("V284_GFS_202_ROUTE",transport)
        val result=transport!!.get("RU-PRI",{})
        assertEquals(WeatherGatewayHttpResult.Unavailable(202,"15"),result)
        assertEquals(0,conn!!.reads)
        assertTrue(conn!!.closed)
    }
}
