package ru.dikora.app.data.news

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.security.cert.Certificate
import java.util.concurrent.CancellationException
import javax.net.ssl.HttpsURLConnection

class V409MchsNewsTransportTest {
    private class Connection(url: URL) : HttpsURLConnection(url) {
        var code = 200
        var type = "application/rss+xml; charset=UTF-8"
        var encoding = "identity"
        var length: Long = -1L
        var payload = "<rss/>".toByteArray()
        var retry: String? = null
        var inputCount = 0
        var disconnected = false
        override fun connect() {}
        override fun disconnect() { disconnected=true }
        override fun usingProxy()=false
        override fun getCipherSuite()="synthetic"
        override fun getLocalCertificates(): Array<Certificate>?=null
        override fun getServerCertificates(): Array<Certificate>?=null
        override fun getResponseCode()=code
        override fun getContentLengthLong()=length
        override fun getHeaderField(name: String?): String? = when(name) {
            "Content-Type" -> type
            "Content-Encoding" -> encoding
            "Retry-After" -> retry
            "Location" -> "https://evil.example/redirect"
            else -> null
        }
        override fun getInputStream(): InputStream { inputCount++;return ByteArrayInputStream(payload) }
        override fun getErrorStream(): InputStream = throw AssertionError("error body cannot be opened")
    }

    private fun connection()=Connection(URL(MCHS_PUBLIC_NEWS_FEED))
    private fun get(c: Connection, max: Int=32) = MchsNewsTransport(open={ c },maxBytes=max).get {}
    private fun rejects(block: () -> Unit) {
        try { block(); fail("expected IOException") } catch (_: IOException) {}
    }

    @Test fun exactPublicEndpointAndAnonymousBoundedGet() {
        val c=connection()
        c.length=c.payload.size.toLong()
        val r=MchsNewsTransport(open={url ->
            assertEquals("https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/rss",url.toExternalForm())
            c
        }).get {} as MchsNewsHttpResult.Ok
        assertArrayEquals(c.payload,r.body)
        assertEquals("GET",c.requestMethod)
        assertFalse(c.instanceFollowRedirects)
        assertFalse(c.doOutput)
        assertFalse(c.useCaches)
        assertNull(c.getRequestProperty("Authorization"))
        assertNull(c.getRequestProperty("Cookie"))
        assertEquals("identity",c.getRequestProperty("Accept-Encoding"))
        assertTrue(c.disconnected)
    }

    @Test fun redirectsAndErrorsNeverOpenResponseBody() {
        val c=connection().apply {code=302}
        assertEquals(MchsNewsHttpResult.Unavailable,get(c))
        assertEquals(0,c.inputCount)
        val r=connection().apply {code=429;retry="90000"}
        assertEquals(MchsNewsHttpResult.RateLimited("90000"),get(r))
        assertEquals(0,r.inputCount)
        val service=connection().apply {code=503;retry="a".repeat(81)}
        assertEquals(MchsNewsHttpResult.RateLimited(null),get(service))
        assertEquals(0,service.inputCount)
        assertTrue(service.disconnected)
    }

    @Test fun malformedFormatCompressionAndSizeFailClosed() {
        rejects { get(connection().apply {type="text/html"}) }
        rejects { get(connection().apply {encoding="gzip"}) }
        rejects { get(connection().apply {length=100L}) }
        rejects { get(connection().apply {length=payload.size.toLong()+1}) }
        rejects { get(connection().apply {payload=ByteArray(33)}) }
        rejects { get(connection().apply {payload=ByteArray(0)}) }
    }

    @Test fun cancellationBeforeOpenDoesNotCreateConnection() {
        var opened=false
        try {
            MchsNewsTransport(open={opened=true;connection()}).get { throw CancellationException() }
            fail("expected cancellation")
        } catch (_: CancellationException) {}
        assertFalse(opened)
    }
}
