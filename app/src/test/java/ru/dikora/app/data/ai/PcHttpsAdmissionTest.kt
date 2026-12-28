package ru.dikora.app.data.ai

import java.io.ByteArrayOutputStream
import java.net.URL
import java.security.cert.Certificate
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Real HTTPS adapter with injected in-memory connection: revoke at the worker open boundary. */
class PcHttpsAdmissionTest {
    private class Storage:AiStorage {
        var snap=AiSnapshot(listOf(AiConversation()),AiPreferences(isCloudConsentGranted=true))
        override fun load()=AiLoadResult.Success(snap)
        override fun update(transform:(AiSnapshot)->AiSnapshot):AiWriteResult {
            snap=transform(snap);return AiWriteResult.Saved(snap)
        }
        override fun clearHistory()=update{it.copy(conversations=emptyList())}
        fun revoke(){snap=snap.copy(preferences=snap.preferences.copy(isCloudConsentGranted=false))}
    }
    private fun permit(storage:Storage):PcServerPermit {
        val owner=Any()
        val p=AiPilotRequestPermit.capture(storage,storage.snap,storage.snap.conversations.single())
        check(p.begin())
        return PcServerPermit(PcServerSessionGrant.create(owner),owner,p)
    }
    private class Connection(url:URL):HttpsURLConnection(url) {
        val body=ByteArrayOutputStream()
        val outputs=AtomicInteger()
        val responses=AtomicInteger()
        val closes=AtomicInteger()
        override fun connect(){}
        override fun disconnect(){closes.incrementAndGet()}
        override fun usingProxy()=false
        override fun getCipherSuite()="synthetic"
        override fun getLocalCertificates():Array<Certificate>?=null
        override fun getServerCertificates():Array<Certificate> = emptyArray()
        override fun getResponseCode():Int {responses.incrementAndGet();return 302}
        override fun getOutputStream():ByteArrayOutputStream {outputs.incrementAndGet();return body}
    }

    @Test fun revokeWhileOpeningConnectionBlocksOutputAndClosesExactlyOnce()=runBlocking {
        val target="https://synthetic.preview.invalid/v2/ask"
        val body="{}".toByteArray()
        val storage=Storage()
        val revoked=permit(storage)
        val blocked=Connection(URL(target))
        val denied=AndroidPcHttpsIo{storage.revoke();blocked}.executeAuthorized(
            PcHttpsCall(target,"POST",body,"Dalveter synthetic"),revoked)
        assertEquals("no request after observed revoke",0,blocked.outputs.get())
        assertEquals(0,blocked.body.size())
        assertEquals(0,blocked.responses.get())
        assertEquals(403,denied.status)
        assertEquals(1,blocked.closes.get())
        assertFalse(revoked.stillCurrent())

        val current=permit(Storage())
        val allowed=Connection(URL(target))
        val result=AndroidPcHttpsIo{allowed}.executeAuthorized(PcHttpsCall(target,"POST",body,"Dalveter synthetic"),current)
        assertEquals(302,result.status)
        assertEquals(1,allowed.outputs.get());assertArrayEquals(body,allowed.body.toByteArray())
        assertEquals(1,allowed.responses.get());assertEquals(1,allowed.closes.get())
        assertFalse(allowed.instanceFollowRedirects)
        assertTrue(current.stillCurrent())
    }
}
