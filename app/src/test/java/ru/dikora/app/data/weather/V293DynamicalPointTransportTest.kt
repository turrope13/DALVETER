package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import java.security.cert.Certificate
import javax.net.ssl.HttpsURLConnection

class V293DynamicalPointTransportTest {
    private val now = 1798769430143L
    private class StubConnection(
        url: URL, private val code: Int, private val response: String, private val headers: Map<String,String>,
    ) : HttpsURLConnection(url) {
        val sent = ByteArrayOutputStream()
        var reads=0
        var closed=false
        private val bytes=response.toByteArray(Charsets.UTF_8)
        override fun getResponseCode()=code
        override fun getHeaderField(name: String?)=name?.let(headers::get)
        override fun getContentLengthLong()=bytes.size.toLong()
        override fun getOutputStream()=sent
        override fun getInputStream(): ByteArrayInputStream { reads++; return ByteArrayInputStream(bytes) }
        override fun disconnect() { closed=true }
        override fun usingProxy()=false
        override fun connect() {}
        override fun getCipherSuite()="test"
        override fun getLocalCertificates(): Array<Certificate>?=null
        override fun getServerCertificates(): Array<Certificate> = emptyArray()
    }

    @Suppress("UNCHECKED_CAST")
    private fun obj(v: Any?)=v as Map<String,Any?>

    @Test fun directRequestUsesFixedPublicRegionAndBoundedForecastWindow() {
        var conn:StubConnection?=null
        val response="{\"results\":[]}"
        val transport=DynamicalPointTransport(open={url ->
            StubConnection(url,200,response,mapOf("Content-Type" to "application/json")).also { conn=it }
        })
        val result=transport.get("RU-KIR",now,{})
        assertEquals("V293_DIRECT_PUBLIC_POST",WeatherGatewayHttpResult.Ok(response),result)
        val c=conn!!
        assertEquals("https://api.dynamical.org/v1/forecasts",c.url.toString())
        assertEquals("POST",c.requestMethod)
        assertFalse(c.instanceFollowRedirects)
        assertEquals("application/json",c.getRequestProperty("Content-Type"))
        assertEquals("application/json",c.getRequestProperty("Accept"))
        assertEquals("identity",c.getRequestProperty("Accept-Encoding"))
        assertEquals("close",c.getRequestProperty("Connection"))
        assertNull(c.getRequestProperty("Authorization"))
        assertNull(c.getRequestProperty("Cookie"))
        val root=MetJsonDocument.parse(c.sent.toString("UTF-8")) {}
        assertEquals(setOf("queries"),root.keys)
        val query=obj((root["queries"] as List<*>).single())
        assertEquals(setOf("dataProductId","location","queryId","initTime","validTimeStart","validTimeEnd","variables"),query.keys)
        assertEquals("noaa-gfs-forecast",query["dataProductId"])
        assertEquals("latest",query["initTime"])
        assertEquals("DALVETER_REGION_RU-KIR",query["queryId"])
        assertEquals("2027-01-01T02:00:00Z",query["validTimeStart"])
        assertEquals("2027-01-08T03:00:00Z",query["validTimeEnd"])
        val loc=obj(query["location"])
        assertEquals(setOf("latitude","longitude"),loc.keys)
        assertEquals(58.59,(loc["latitude"] as Number).toDouble(),1e-6)
        assertEquals(49.6699,(loc["longitude"] as Number).toDouble(),1e-6)
        assertEquals(setOf("temperature_2m","pressure_reduced_to_mean_sea_level","relative_humidity_2m",
            "wind_u_10m","wind_v_10m","precipitation_surface","total_cloud_cover_atmosphere"),
            (query["variables"] as List<*>).toSet())
        assertEquals(1,c.reads)
        assertTrue(c.closed)
    }

    @Test fun unsupportedRegionNeverDispatchesLocation() {
        var calls=0
        val transport=DynamicalPointTransport(open={ calls++; error("out of allowlist") })
        assertTrue("V293_REGION_ALLOWLIST",runCatching { transport.get("APP-CRIMEA",now,{}) }.isFailure)
        assertEquals(0,calls)
    }

    @Test fun directRateLimitPreservesRetryAfterWithoutReadingBody() {
        var conn:StubConnection?=null
        val transport=DynamicalPointTransport(open={url ->
            StubConnection(url,429,"not forecast",mapOf("Retry-After" to "30")).also { conn=it }
        })
        assertEquals("V293_DIRECT_RETRY_AFTER",WeatherGatewayHttpResult.RateLimited("30"),transport.get("RU-KIR",now,{}))
        assertEquals(0,conn!!.reads)
        assertTrue(conn!!.closed)
    }

    @Test fun oversizedResponseIsRejectedBeforeBodyRead() {
        var conn:StubConnection?=null
        val transport=DynamicalPointTransport(open={url ->
            StubConnection(url,200,"x".repeat(33),mapOf("Content-Type" to "application/json")).also { conn=it }
        },maxBytes=32)
        assertTrue("V293_BODY_BOUND",runCatching {transport.get("RU-KIR",now,{})}.exceptionOrNull() is IOException)
        assertEquals(0,conn!!.reads)
        assertTrue(conn!!.closed)
    }

    @Test fun redirectNeverFollowsUntrustedLocation() {
        var conn:StubConnection?=null
        val transport=DynamicalPointTransport(open={url ->
            StubConnection(url,302,"redirect",mapOf("Location" to "https://other.example/")).also { conn=it }
        })
        assertEquals("V293_NO_REDIRECT",WeatherGatewayHttpResult.Unavailable(302),transport.get("RU-KIR",now,{}))
        assertFalse(conn!!.instanceFollowRedirects)
        assertEquals(0,conn!!.reads)
        assertTrue(conn!!.closed)
    }
}
