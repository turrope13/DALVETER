package ru.dikora.app.data.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Pure in-process test contract; no socket, listener, DNS, HTTP implementation, or real credential. */
class AiPilotProtocolContractTest {
    private val authority="example.invalid"
    private val target="https://example.invalid/v1/ask"
    private val question="Сколько будет 7 плюс 8?"
    private val secret="a".repeat(64) // synthetic fixture only; never printed
    private val answer="Синтетический ответ"
    private val now=1_000L
    private fun lease(audience:String=authority,expiresAt:Long=now+120_000L,value:String=secret)=
        PilotCredentialLease(audience,expiresAt,1L,value)
    private class Clock(var value:Long):PilotMonotonicClock { override fun nowMillis()=value }
    private class Supplier(var lease:PilotCredentialLease?,var current:Boolean=true):PilotCredentialSupplier {
        override fun acquire()=lease
        override fun isCurrent(lease:PilotCredentialLease)=current&&this.lease===lease
    }
    private class FakeExchange(var result:PilotExchangeResult):PilotExchangeFactory,PilotExchange {
        val requests=mutableListOf<PilotRequest>()
        var opens=0;var closes=0
        var onExecute:(()->Unit)?=null
        override fun open():PilotExchange { opens++;return this }
        override suspend fun execute(request:PilotRequest):PilotExchangeResult {
            requests+=request;onExecute?.invoke();return result
        }
        override fun close(){closes++}
    }
    private data class Fixture(val client:AiPilotProtocolClient,val supplier:Supplier,val exchange:FakeExchange,val clock:Clock)
    private fun response(status:Int=200,body:String="""{"answer":"$answer","confirmed":true}""",contentType:String?="application/json; charset=utf-8",location:String?=null)=
        PilotExchangeResult.Response(PilotResponse(status,contentType,body.toByteArray(Charsets.UTF_8),location))
    private fun fixture(approval:PilotTargetApproval?=PilotTargetApproval(target,authority),credential:PilotCredentialLease?=lease(),current:Boolean=true,
        result:PilotExchangeResult=response()):Fixture {
        val clock=Clock(now);val supplier=Supplier(credential,current);val exchange=FakeExchange(result)
        return Fixture(AiPilotProtocolClient(approval,supplier,exchange,clock),supplier,exchange,clock)
    }
    private fun noExchange(f:Fixture){assertEquals(0,f.exchange.opens);assertTrue(f.exchange.requests.isEmpty());assertEquals(0,f.exchange.closes)}
    private fun exactlyOne(f:Fixture){assertEquals(1,f.exchange.opens);assertEquals(1,f.exchange.requests.size);assertEquals(1,f.exchange.closes)}
    private fun correctRequest(request:PilotRequest,expectedQuestion:String):Boolean {
        val headers=request.headers
        val body=String(request.body,Charsets.UTF_8)
        return request.target==target&&request.method=="POST"&&!request.followRedirects&&!request.allowProxy&&
            request.connectTimeoutMillis==5_000L&&request.readTimeoutMillis==30_000L&&request.totalDeadlineMillis==now+35_000L&&
            headers.keys==setOf("Content-Type","Accept","Authorization","Cache-Control")&&
            headers["Content-Type"]=="application/json; charset=utf-8"&&headers["Accept"]=="application/json"&&
            headers["Authorization"]=="Bearer $secret"&&headers["Cache-Control"]=="no-store"&&
            body=="{\"question\":\"$expectedQuestion\"}"&&
            request.body.size<=4096&&!String(request.body,Charsets.UTF_8).contains(secret)
    }

    @Test fun defaultDisconnectedAndNoCredentialNeverCallsExchange()=runBlocking {
        assertTrue(AiPilotProtocolClient().ask(question) is PilotProtocolOutcome.Denied)
        val cases=listOf(fixture(approval=null),fixture(credential=null),fixture(credential=lease(expiresAt=now)),
            fixture(credential=lease(audience="other.invalid")),fixture(credential=lease(value="")),
            fixture(credential=lease(value="synthetic\nmalformed")),fixture(current=false))
        for(f in cases){assertTrue(f.client.ask(question) is PilotProtocolOutcome.Denied);noExchange(f)}
        println("AI_PROTOCOL_CONTROL case=credentialDenied cases=8 calls=0 closes=0")
    }

    @Test fun onlyExactApprovedHttpsAuthorityAndFixedPathAccepted()=runBlocking {
        // Negative controls only; the valid target is independently required by the positive exchange.
        val targets=listOf("http://example.invalid/v1/ask","https://other.invalid/v1/ask","https://example.invalid:444/v1/ask",
            "https://example.invalid/v1/other","https://example.invalid/v1/ask?x=1","https://example.invalid/v1/ask#part",
            "https://synthetic@example.invalid/v1/ask","https://example.invalid/v1/ask/","https://example.invalid./v1/ask",
            "https://example.invalid/v1/../v1/ask")
        for(candidate in targets){val f=fixture(approval=PilotTargetApproval(candidate,authority));assertTrue(f.client.ask(question) is PilotProtocolOutcome.Denied);noExchange(f)}
        println("AI_PROTOCOL_CONTROL case=targetDenied cases=10 calls=0 closes=0")
    }

    @Test fun singlePostContainsOnlySanitizedCurrentQuestionAndEphemeralAuth()=runBlocking {
        val bound="а".repeat(500)
        val cases=listOf("$question пароль: syntheticInputSecret" to "$question пароль: [скрыто]",bound to bound)
        var accepted=0;var calls=0;var closes=0
        for((raw,expected)in cases){val f=fixture();val result=f.client.ask(raw)
            if(result is PilotProtocolOutcome.Answer&&result.text==answer&&f.exchange.requests.size==1&&correctRequest(f.exchange.requests.single(),expected)&&
                !String(f.exchange.requests.single().body,Charsets.UTF_8).contains("syntheticInputSecret")&&f.exchange.opens==1&&f.exchange.closes==1)accepted++
            calls+=f.exchange.requests.size;closes+=f.exchange.closes}
        println("AI_PROTOCOL_REQUIRED case=positive accepted=$accepted calls=$calls closes=$closes expected=2")
        assertTrue("AI_PROTOCOL_REQUIRED case=positive accepted=$accepted calls=$calls closes=$closes",accepted==2&&calls==2&&closes==2)
    }

    @Test fun malformedOrOversizedQuestionFailsWithoutExchange()=runBlocking {
        val cases=listOf("", "   ","x".repeat(501),"$question\u0000","$question\n","$question\uD800","$question\u200B")
        for(q in cases){val f=fixture();assertTrue(f.client.ask(q) is PilotProtocolOutcome.Denied);noExchange(f)}
        println("AI_PROTOCOL_CONTROL case=inputDenied cases=7 calls=0 closes=0")
    }

    @Test fun redirectAndUnexpectedStatusNeverFollowOrRetry()=runBlocking {
        val cases=listOf(301,302,307,308,400,404,413,418)
        var mapped=0;var calls=0;var closes=0
        for(status in cases){val f=fixture(result=response(status,location="https://other.invalid/v1/ask"));val result=f.client.ask(question)
            if(result==(if(status in 300..399)PilotProtocolOutcome.RedirectRejected else PilotProtocolOutcome.InvalidResponse)){exactlyOne(f);mapped++}
            assertTrue(f.exchange.requests.size<=1);calls+=f.exchange.requests.size;closes+=f.exchange.closes}
        println("AI_PROTOCOL_REQUIRED case=redirect mapped=$mapped calls=$calls closes=$closes expected=8")
        assertTrue("AI_PROTOCOL_REQUIRED case=redirect mapped=$mapped calls=$calls closes=$closes",mapped==8&&calls==8&&closes==8)
    }

    @Test fun authRateAndUnavailableStatusMapToDistinctTypedOutcomes()=runBlocking {
        val cases=listOf(401 to PilotProtocolOutcome.AuthDenied,403 to PilotProtocolOutcome.AuthDenied,429 to PilotProtocolOutcome.RateLimited,
            503 to PilotProtocolOutcome.Unavailable,408 to PilotProtocolOutcome.TimedOut,504 to PilotProtocolOutcome.TimedOut)
        var mapped=0;var calls=0;var closes=0
        for((status,expected)in cases){val f=fixture(result=response(status));val result=f.client.ask(question)
            if(result==expected){exactlyOne(f);mapped++};calls+=f.exchange.requests.size;closes+=f.exchange.closes}
        val unavailable=fixture(result=PilotExchangeResult.Unavailable)
        if(unavailable.client.ask(question)==PilotProtocolOutcome.Unavailable){exactlyOne(unavailable);mapped++}
        calls+=unavailable.exchange.requests.size;closes+=unavailable.exchange.closes
        println("AI_PROTOCOL_REQUIRED case=status mapped=$mapped calls=$calls closes=$closes expected=7")
        assertTrue("AI_PROTOCOL_REQUIRED case=status mapped=$mapped calls=$calls closes=$closes",mapped==7&&calls==7&&closes==7)
    }

    @Test fun strictConfirmedSuccessAndUncertainNeverInventEvidence()=runBlocking {
        val cases=listOf(response(body="""{"answer":"$answer","confirmed":true,"ref":"synthetic-only"}""") to true,
            response(body="""{"answer":"$answer"}""") to false,
            response(body="""{"answer":"$answer","confirmed":false}""") to false,
            response(422,body="""{"code":"EVIDENCE_UNCONFIRMED","confirmed":false,"offlineEvidence":{"fact":"synthetic-fact"}}""") to false)
        var mapped=0;var calls=0;var closes=0
        for((wire,confirmed)in cases){val f=fixture(result=wire);val result=f.client.ask(question)
            if(if(confirmed)result is PilotProtocolOutcome.Answer&&result.text==answer else result==PilotProtocolOutcome.EvidenceUnconfirmed){exactlyOne(f);mapped++}
            calls+=f.exchange.requests.size;closes+=f.exchange.closes}
        val boundary="x".repeat(1500);val f=fixture(result=response(body="""{"answer":"$boundary","confirmed":true}"""))
        val result=f.client.ask(question);if(result is PilotProtocolOutcome.Answer&&result.text==boundary){exactlyOne(f);mapped++}
        calls+=f.exchange.requests.size;closes+=f.exchange.closes
        println("AI_PROTOCOL_REQUIRED case=evidence mapped=$mapped calls=$calls closes=$closes expected=5")
        assertTrue("AI_PROTOCOL_REQUIRED case=evidence mapped=$mapped calls=$calls closes=$closes",mapped==5&&calls==5&&closes==5)
    }

    @Test fun invalidUtf8JsonTypeOrBodyLimitFailsClosed()=runBlocking {
        val invalid=listOf(response(contentType="text/plain"),response(body="""{"answer":"$answer","confirmed":"true"}"""),
            response(body="""{"answer":"$answer","confirmed":false,"confirmed":true}"""),response(body="""{"answer":42,"confirmed":true}"""),
            response(body="""{"answer":" ","confirmed":true}"""),response(body="""{"answer":"${"x".repeat(1501)}","confirmed":true}"""),
            response(body="""{"answer":"synthetic\u0000","confirmed":true}"""),response(body="""{"answer":"synthetic\uD800","confirmed":true}"""),
            response(body="""{"answer":"synthetic\u200B","confirmed":true}"""),
            PilotExchangeResult.Response(PilotResponse(200,"application/json",ByteArray(16385){32})),
            PilotExchangeResult.Response(PilotResponse(200,"application/json",byteArrayOf(0xC3.toByte(),0x28))))
        var mapped=0;var calls=0;var closes=0
        for(wire in invalid){val f=fixture(result=wire);if(f.client.ask(question)==PilotProtocolOutcome.InvalidResponse){exactlyOne(f);mapped++};calls+=f.exchange.requests.size;closes+=f.exchange.closes}
        println("AI_PROTOCOL_REQUIRED case=invalidResponse mapped=$mapped calls=$calls closes=$closes expected=11")
        assertTrue("AI_PROTOCOL_REQUIRED case=invalidResponse mapped=$mapped calls=$calls closes=$closes",mapped==11&&calls==11&&closes==11)
    }

    @Test fun totalTimeoutClosesAndReturnsTypedTimeoutWithoutRetry()=runBlocking {
        val f=fixture();f.exchange.onExecute={f.clock.value=now+35_001L}
        val late=f.client.ask(question);val typed=fixture(result=PilotExchangeResult.TimedOut);val timeout=typed.client.ask(question)
        var mapped=0
        if(late==PilotProtocolOutcome.TimedOut){exactlyOne(f);mapped++};if(timeout==PilotProtocolOutcome.TimedOut){exactlyOne(typed);mapped++}
        val calls=f.exchange.requests.size+typed.exchange.requests.size;val closes=f.exchange.closes+typed.exchange.closes
        println("AI_PROTOCOL_REQUIRED case=timeout mapped=$mapped calls=$calls closes=$closes expected=2")
        assertTrue("AI_PROTOCOL_REQUIRED case=timeout mapped=$mapped calls=$calls closes=$closes",mapped==2&&calls==2&&closes==2)
    }

    @Test fun cancellationClosesAndPropagatesWithoutFallbackOrHistory()=runBlocking {
        val f=fixture();f.exchange.onExecute={throw CancellationException("synthetic cancellation")}
        val result=runCatching{f.client.ask(question)}
        val cancelled=if(result.exceptionOrNull() is CancellationException){exactlyOne(f);1}else 0
        println("AI_PROTOCOL_REQUIRED case=cancel accepted=$cancelled calls=${f.exchange.requests.size} closes=${f.exchange.closes} expected=1")
        assertTrue("AI_PROTOCOL_REQUIRED case=cancel accepted=$cancelled calls=${f.exchange.requests.size} closes=${f.exchange.closes}",cancelled==1)
    }

    @Test fun credentialRevokedBeforeOrDuringExchangeCannotAcceptRemote()=runBlocking {
        val before=fixture(current=false);assertTrue(before.client.ask(question) is PilotProtocolOutcome.Denied);noExchange(before)
        val during=fixture();during.exchange.onExecute={during.supplier.current=false}
        val result=during.client.ask(question)
        var rejected=if(result==PilotProtocolOutcome.AuthDenied){exactlyOne(during);1}else 0
        val expired=fixture(credential=lease(expiresAt=now+2000));expired.exchange.onExecute={expired.clock.value=now+2001}
        if(expired.client.ask(question)==PilotProtocolOutcome.AuthDenied){exactlyOne(expired);rejected++}
        val calls=during.exchange.requests.size+expired.exchange.requests.size;val closes=during.exchange.closes+expired.exchange.closes
        println("AI_PROTOCOL_REQUIRED case=revoke before=1 during=$rejected calls=$calls closes=$closes expected=2")
        assertTrue("AI_PROTOCOL_REQUIRED case=revoke before=1 during=$rejected calls=$calls closes=$closes",rejected==2&&calls==2&&closes==2)
    }

    @Test fun ordinarySourcesAndDenyDefaultRemainUnchanged()=runBlocking {
        val synthetic=lease();val request=PilotRequest(target,"POST",mapOf("Authorization" to "Bearer $secret"),question.toByteArray(),5000,30000,36000,false,false)
        val reply=PilotResponse(200,"application/json",answer.toByteArray())
        // Descriptor and result toString never include credentials, URL, question, or answer.
        for(value in listOf(synthetic,PilotTargetApproval(target,authority),request,reply,PilotExchangeResult.Response(reply),PilotProtocolOutcome.Answer(answer))){
            val repr=value.toString();assertFalse(repr.contains(secret));assertFalse(repr.contains(target));assertFalse(repr.contains(question));assertFalse(repr.contains(answer))
        }
        assertTrue(AiPilotProtocolClient().ask(question) is PilotProtocolOutcome.Denied)
        println("AI_PROTOCOL_CONTROL case=defaultRedacted descriptors=6 calls=0")
    }
}
