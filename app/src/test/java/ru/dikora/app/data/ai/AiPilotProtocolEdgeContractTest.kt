package ru.dikora.app.data.ai

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Synthetic in-process edge tests; no actual network, endpoint, credential, or wait. */
class AiPilotProtocolEdgeContractTest {
    private val authority="example.invalid"
    private val target="https://example.invalid/v1/ask"
    private val question="Сколько будет 7 плюс 8?"
    private val fixtureCredential="a".repeat(64)
    private val now=1000L
    private val answer="Синтетический ответ"
    private class Clock(var value:Long):PilotMonotonicClock {override fun nowMillis()=value}
    private class Supplier(val lease:PilotCredentialLease):PilotCredentialSupplier {
        var current=true
        var onAcquire:(()->Unit)?=null
        override fun acquire():PilotCredentialLease {onAcquire?.invoke();return lease}
        override fun isCurrent(lease:PilotCredentialLease)=current&&this.lease===lease
    }
    private class Exchange(val result:PilotExchangeResult):PilotExchangeFactory,PilotExchange {
        var opens=0;var calls=0;var closes=0
        var onOpen:(()->Unit)?=null;var onClose:(()->Unit)?=null
        override fun open():PilotExchange {opens++;onOpen?.invoke();return this}
        override suspend fun execute(request:PilotRequest):PilotExchangeResult {calls++;return result}
        override fun close(){closes++;onClose?.invoke()}
    }
    private class Fixture(val client:AiPilotProtocolClient,val supplier:Supplier,val exchange:Exchange,val clock:Clock)
    private fun response(body:String="""{"answer":"$answer","confirmed":true}""")=
        PilotExchangeResult.Response(PilotResponse(200,"application/json",body.toByteArray(Charsets.UTF_8)))
    private fun fixture(result:PilotExchangeResult=response()):Fixture {
        val clock=Clock(now);val supplier=Supplier(PilotCredentialLease(authority,now+120_000L,1L,fixtureCredential))
        val exchange=Exchange(result)
        return Fixture(AiPilotProtocolClient(PilotTargetApproval(target,authority),supplier,exchange,clock),supplier,exchange,clock)
    }
    private fun noOpen(f:Fixture)=f.exchange.opens==0&&f.exchange.calls==0&&f.exchange.closes==0
    private fun once(f:Fixture)=f.exchange.opens==1&&f.exchange.calls==1&&f.exchange.closes==1

    @Test fun supplementaryFormatCodePointsAreRejectedInQuestionAndAnswer()=runBlocking {
        // Construct by code point instead of embedding invisible text in source or diagnostics.
        val formats=listOf(0xE0001,0xE0020)
        var inputDenied=0;var responseDenied=0;var inputOpened=0;var inputCalls=0;var inputCloses=0;var responseCalls=0;var responseCloses=0
        for(cp in formats){
            assertEquals(Character.FORMAT.toInt(),Character.getType(cp));val invisible=String(Character.toChars(cp))
            val input=fixture();val inputResult=input.client.ask(question+invisible)
            if(inputResult==PilotProtocolOutcome.InvalidRequest&&noOpen(input))inputDenied++
            inputOpened+=input.exchange.opens;inputCalls+=input.exchange.calls;inputCloses+=input.exchange.closes
            val output=fixture(response("""{"answer":"$answer$invisible","confirmed":true}"""))
            if(output.client.ask(question)==PilotProtocolOutcome.InvalidResponse&&once(output))responseDenied++
            responseCalls+=output.exchange.calls;responseCloses+=output.exchange.closes
        }
        val marker="AI_PROTOCOL_EDGE_REQUIRED case=supplementaryFormat inputDenied=$inputDenied responseDenied=$responseDenied inputOpened=$inputOpened inputCalls=$inputCalls inputCloses=$inputCloses responseCalls=$responseCalls responseCloses=$responseCloses"
        println("$marker expected=4")
        assertTrue(marker,inputDenied==2&&responseDenied==2&&inputOpened==0&&inputCalls==0&&inputCloses==0&&responseCalls==2&&responseCloses==2)
    }

    @Test fun preFactoryDeadlineOrClockRollbackCannotOpenExchange()=runBlocking {
        var denied=0;var timedOut=0;var opens=0;var calls=0;var closes=0
        for(advance in listOf(35_001L,-1L)){
            val f=fixture();f.supplier.onAcquire={f.clock.value=now+advance}
            val result=f.client.ask(question)
            if(result==PilotProtocolOutcome.TimedOut){timedOut++;if(noOpen(f))denied++}
            opens+=f.exchange.opens;calls+=f.exchange.calls;closes+=f.exchange.closes
        }
        val marker="AI_PROTOCOL_EDGE_REQUIRED case=preFactoryDeadline denied=$denied timedOut=$timedOut opens=$opens calls=$calls closes=$closes"
        println("$marker expected=2")
        assertTrue(marker,denied==2&&timedOut==2&&opens==0&&calls==0&&closes==0)
    }

    @Test fun unknownResponseFieldAndCredentialEchoAreNotAccepted()=runBlocking {
        val encodedCredential="\\u0061".repeat(64)
        val bodies=listOf("""{"answer":"$answer","confirmed":true,"unknown":"synthetic-only"}""",
            """{"answer":"$fixtureCredential","confirmed":true}""",
            """{"answer":"$encodedCredential","confirmed":true}""")
        var rejected=0;var calls=0;var closes=0
        for(body in bodies){val f=fixture(response(body));assertTrue(f.client.ask(question)==PilotProtocolOutcome.InvalidResponse);assertTrue(once(f));rejected++;calls+=f.exchange.calls;closes+=f.exchange.closes}
        val input=fixture();assertTrue(input.client.ask("$question $fixtureCredential")==PilotProtocolOutcome.InvalidRequest);assertTrue(noOpen(input))
        println("AI_PROTOCOL_EDGE_CONTROL case=unknownAndCredential responseDenied=$rejected calls=$calls closes=$closes inputDenied=1 inputCalls=0")
    }

    @Test fun openTimeRevocationAndCloseFailureOrDeadlineCannotAcceptAnswer()=runBlocking {
        val open=fixture();open.exchange.onOpen={open.supplier.current=false}
        assertTrue(open.client.ask(question)==PilotProtocolOutcome.AuthDenied)
        assertEquals(1,open.exchange.opens);assertEquals(0,open.exchange.calls);assertEquals(1,open.exchange.closes)
        val close=fixture();close.exchange.onClose={throw IllegalStateException("synthetic close failure")}
        assertTrue(close.client.ask(question)==PilotProtocolOutcome.Unavailable);assertTrue(once(close))
        val deadline=fixture();deadline.exchange.onClose={deadline.clock.value=now+35_001L}
        assertTrue(deadline.client.ask(question)==PilotProtocolOutcome.TimedOut);assertTrue(once(deadline))
        val both=fixture();both.exchange.onClose={both.clock.value=now+35_001L;both.supplier.current=false}
        assertTrue(both.client.ask(question)==PilotProtocolOutcome.AuthDenied);assertTrue(once(both))
        println("AI_PROTOCOL_EDGE_CONTROL case=lifecycle openRevoked=1 openCalls=0 openCloses=1 closeFailed=1 closeTimedOut=1 closeRevoked=1 calls=3 closes=3")
    }
}
