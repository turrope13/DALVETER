package ru.dikora.app.data.ai

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URL
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.Certificate
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** No sockets, endpoint access, real key store or device data. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class AiPcHttpsTransportTest {
    private val now=1_798_000_000L
    private val directory="https://directory.example.invalid/signed?poll=1"
    private val origin="https://unit.preview.invalid"
    private val probe="ab".repeat(16)
    private val challenge="cd".repeat(16)
    private val nonce="ef".repeat(16)
    private val question="Синтетическое приветствие."
    private val answer="Синтетический ответ."
    private fun keys()=KeyPairGenerator.getInstance("EC").apply {initialize(ECGenParameterSpec("secp256r1"))}.generateKeyPair()
    private fun encoded(pair:KeyPair)=Base64.getEncoder().encodeToString(pair.public.encoded)
    private fun sign(pair:KeyPair,text:ByteArray)=Base64.getEncoder().encodeToString(Signature.getInstance("SHA256withECDSA").run{
        initSign(pair.private);update(text);sign()
    })
    private fun hash(text:String)=MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString(""){"%02x".format(it.toInt() and 255)}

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

    private inner class Wire(private val routeDirectory:String=directory):PcHttpsIo,PcV2Identity {
        val device=keys()
        val server=keys()
        val calls=mutableListOf<PcHttpsCall>()
        var route=origin
        var expires=now+1200
        var badDirectory=false
        var badProbe=false
        var directoryStatus=200
        var askStatus=200
        var afterDirectory:()->Unit={}
        var afterProbe:()->Unit={}
        var afterAsk:()->Unit={}
        override fun publicKey()=encoded(device)
        override fun sign(message:ByteArray)=sign(device,message)
        fun cfg()=PcHttpsRouteConfig(routeDirectory,"directory.example.invalid","preview.invalid",encoded(server))
        fun transport()=AiPcHttpsTransport(cfg(),this,this,{now},{nonce},{probe})
        override suspend fun execute(call:PcHttpsCall):PcV2WireResponse {
            calls.add(call)
            fun response(status:Int,body:String)=PcV2WireResponse(status,body.toByteArray())
            return when(call.url) {
                routeDirectory->{
                    check(call.method=="GET"&&call.body==null&&call.authorization==null)
                    val proof=sign(server,"$route|$expires".toByteArray())
                    afterDirectory()
                    response(directoryStatus,"{\"message\":\"$route|$expires|${if(badDirectory) "bad" else proof}\"}")
                }
                origin+"/v1/probe/"+probe->{
                    check(call.method=="GET"&&call.body==null&&call.authorization==null)
                    val proof=sign(server,"$origin|/v1/probe/$probe".toByteArray())
                    afterProbe()
                    response(200,"{\"proof\":\"${if(badProbe) "bad" else proof}\"}")
                }
                origin+"/v2/challenge"->{
                    check(call.method=="POST"&&call.authorization==null&&call.body?.toString(Charsets.UTF_8)=="{\"device\":\"${encoded(device)}\"}")
                    val until=now+40
                    val proof=sign(server,"DALVETER/v2/challenge\n${encoded(device)}\n$challenge\n$until".toByteArray())
                    response(200,"{\"challenge\":\"$challenge\",\"expiresAt\":$until,\"proof\":\"$proof\"}")
                }
                origin+"/v2/ask"->{
                    check(call.method=="POST"&&call.body?.toString(Charsets.UTF_8)=="{\"question\":\"$question\",\"consent\":true,\"challenge\":\"$challenge\"}")
                    val auth=requireNotNull(call.authorization)
                    val parts=auth.removePrefix("Dalveter ").split('.')
                    check(parts.size==4&&parts[0]==encoded(device)&&parts[1]==now.toString()&&parts[2]==nonce)
                    check(Signature.getInstance("SHA256withECDSA").run{
                        initVerify(device.public);update("DALVETER/v2/ask\n$now\n$nonce\n".toByteArray()+requireNotNull(call.body))
                        verify(Base64.getDecoder().decode(parts[3]))
                    })
                    afterAsk()
                    val proof=sign(server,"DALVETER/v2/reply\n$challenge\n$nonce\nremote_unverified\n${hash(answer)}".toByteArray())
                    response(askStatus,"{\"version\":2,\"kind\":\"remote_unverified\",\"answer\":\"$answer\",\"proof\":\"$proof\"}")
                }
                else->error("unexpected synthetic route")
            }
        }
    }

    @Test fun signedDirectoryProbeAndExactV2RequestsOnly()=runBlocking {
        val wire=Wire()
        val result=wire.transport().ask(question,permit(Storage()))
        assertTrue("signed route answer",result is PcServerOutcome.Answer)
        assertEquals(answer,(result as PcServerOutcome.Answer).text)
        assertEquals(listOf(directory,origin+"/v1/probe/"+probe,origin+"/v2/challenge",origin+"/v2/ask"),wire.calls.map{it.url})
        assertTrue(wire.calls.take(3).all{it.authorization==null})
    }

    @Test fun malformedForeignExpiredAndRedirectDiscoveryNeverPosts()=runBlocking {
        val mutations=listOf<(Wire)->Unit>({it.badDirectory=true},{it.route="https://other.invalid"},{it.expires=now},
            {it.directoryStatus=302},{it.badProbe=true})
        for((i,change)in mutations.withIndex()){
            val wire=Wire();change(wire)
            assertFalse(wire.transport().ask(question,permit(Storage())) is PcServerOutcome.Answer)
            assertEquals("exact discovery calls case $i",if(i==4)2 else 1,wire.calls.size)
            assertTrue(wire.calls.all{it.method=="GET"})
        }
    }

    @Test fun revokeDuringDirectoryOrProbeNeverTransmitsDeviceOrQuestion()=runBlocking {
        for(probePhase in listOf(false,true)){
            val storage=Storage();val wire=Wire()
            if(probePhase)wire.afterProbe={storage.revoke()} else wire.afterDirectory={storage.revoke()}
            assertFalse(wire.transport().ask(question,permit(storage)) is PcServerOutcome.Answer)
            assertEquals("revoked discovery calls",if(probePhase)2 else 1,wire.calls.size)
            assertTrue(wire.calls.all{it.method=="GET"})
        }
    }

    @Test fun rateLimitAndCancellationDoNotRetry()=runBlocking {
        val rate=Wire();rate.askStatus=429
        assertTrue("typed busy",rate.transport().ask(question,permit(Storage()))===PcServerOutcome.Busy)
        assertEquals(4,rate.calls.size)
        val cancel=Wire();cancel.afterAsk={throw CancellationException("synthetic")}
        assertTrue(runCatching{cancel.transport().ask(question,permit(Storage()))}.exceptionOrNull() is CancellationException)
        assertEquals(4,cancel.calls.size)
    }

    private class MockConnection(url:URL,private val code:Int,private val response:ByteArray):HttpsURLConnection(url) {
        val output=ByteArrayOutputStream()
        var reads=0
        val closes=AtomicInteger()
        override fun connect(){}
        override fun disconnect(){closes.incrementAndGet()}
        override fun usingProxy()=false
        override fun getCipherSuite()="synthetic"
        override fun getLocalCertificates():Array<Certificate>?=null
        override fun getServerCertificates():Array<Certificate> = emptyArray()
        override fun getResponseCode()=code
        override fun getHeaderField(name:String?)=if(name=="Content-Type")"application/json" else null
        override fun getContentLengthLong()=-1L
        override fun getInputStream():ByteArrayInputStream { reads++;return ByteArrayInputStream(response) }
        override fun getOutputStream()=output
    }

    @Test fun platformHttpsDescriptorNoRedirectAndBoundedClose()=runBlocking {
        val target=origin+"/v2/ask"
        val conn=MockConnection(URL(target),302,byteArrayOf())
        var opens=0
        val io=AndroidPcHttpsIo{opens++;conn}
        val body="{}".toByteArray()
        val denied=io.execute(PcHttpsCall(target,"POST",body,"Dalveter synthetic",8192,4000))
        assertEquals("one HTTPS open",1,opens)
        assertEquals(302,denied.status);assertFalse(conn.instanceFollowRedirects);assertFalse(conn.useCaches);assertFalse(conn.allowUserInteraction)
        assertEquals("POST",conn.requestMethod);assertEquals("Dalveter synthetic",conn.getRequestProperty("Authorization"))
        assertEquals("identity",conn.getRequestProperty("Accept-Encoding"));assertArrayEquals(body,conn.output.toByteArray())
        assertEquals(0,conn.reads);assertEquals(1,conn.closes.get())
        val huge=MockConnection(URL(target),200,ByteArray(20))
        val bounded=AndroidPcHttpsIo{huge}.execute(PcHttpsCall(target,"GET",responseLimit=8))
        assertEquals(413,bounded.status);assertEquals(1,huge.closes.get())
    }

    @Test fun disconnectedDefaultAndUnsafeUrlsNeverOpen()=runBlocking {
        val wire=Wire()
        assertTrue(AiPcHttpsTransport(null,wire,wire).ask(question,permit(Storage()))===PcServerOutcome.Unavailable)
        assertEquals(0,wire.calls.size)
        var opens=0
        val io=AndroidPcHttpsIo{opens++;error("must not open")}
        io.execute(PcHttpsCall("http://unit.preview.invalid","GET"))
        io.execute(PcHttpsCall("https://a@unit.preview.invalid","GET"))
        assertEquals(0,opens)
    }

    private val releaseDirectory="https://directory.example.invalid/signed"
    private fun releasePolicy(wire:Wire):PcReleaseRequestPolicy {
        val owner=keys(); val serverKey=encoded(wire.server)
        val start=now-10; val end=now+100
        val canonical="DALVETER-PC-RELEASE/v1|ru.dikora.app|7|$start|$end|$releaseDirectory|directory.example.invalid|preview.invalid|$serverKey"
        return PcReleaseRequestPolicy(PcReleaseTrust(7,encoded(owner)),
            PcReleaseEnvelope(7,start,end,releaseDirectory,"directory.example.invalid","preview.invalid",serverKey,sign(owner,canonical.toByteArray())),true,1)
    }
    private fun releaseTransport(wire:Wire, current:()->PcReleaseRequestPolicy?, clock:()->Long):AiPcReleaseTransport =
        AiPcReleaseTransport(PcReleaseRequestGate("ru.dikora.app",false,current,clock),wire,wire,clock,{nonce},{probe})

    @Test fun releaseUsesExistingSignedWireAndPermitTracksPolicyAfterAnswer()=runBlocking {
        val wire=Wire(releaseDirectory)
        var live=releasePolicy(wire)
        val request=permit(Storage())
        val transport=releaseTransport(wire,{live},{now})
        val result=transport.ask(question,request)
        assertTrue("actual signed v2 mock answer",result is PcServerOutcome.Answer)
        assertEquals(answer,(result as PcServerOutcome.Answer).text)
        assertEquals(listOf(releaseDirectory,origin+"/v1/probe/"+probe,origin+"/v2/challenge",origin+"/v2/ask"),wire.calls.map{it.url})
        assertTrue(request.stillCurrent())
        val old=live
        live=PcReleaseRequestPolicy(old.trust,old.envelope,true,2)
        assertFalse("old request cannot pass repository precommit check",request.stillCurrent())
        live=old
        assertFalse(request.stillCurrent())
    }

    @Test fun releaseRevokedDuringDirectoryOrProbeNeverPosts()=runBlocking {
        for (probePhase in listOf(false,true)) {
            val wire=Wire(releaseDirectory)
            var live=releasePolicy(wire)
            val revoke={live=PcReleaseRequestPolicy(live.trust,live.envelope,false,2); Unit}
            if(probePhase)wire.afterProbe=revoke else wire.afterDirectory=revoke
            val request=permit(Storage())
            val result=releaseTransport(wire,{live},{now}).ask(question,request)
            assertFalse(result is PcServerOutcome.Answer)
            assertEquals(if(probePhase)2 else 1,wire.calls.size)
            assertTrue(wire.calls.all{it.method=="GET"})
            assertFalse(request.stillCurrent())
        }
    }

    @Test fun releaseExpiryAfterAskReadRejectsEvenSignedAnswer()=runBlocking {
        val wire=Wire(releaseDirectory)
        val live=releasePolicy(wire)
        var time=now
        wire.afterAsk={time=now+100}
        val request=permit(Storage())
        val result=releaseTransport(wire,{live},{time}).ask(question,request)
        assertEquals(4,wire.calls.size)
        assertFalse(result is PcServerOutcome.Answer)
        assertFalse(request.stillCurrent())
        time=now
        assertFalse(request.stillCurrent())
    }

    @Test fun releaseInvalidInitialPolicyMakesNoWireCall()=runBlocking {
        val wire=Wire(releaseDirectory)
        val result=releaseTransport(wire,{null},{now}).ask(question,permit(Storage()))
        assertFalse(result is PcServerOutcome.Answer)
        assertTrue(wire.calls.isEmpty())
    }
}
