package ru.dikora.app.data.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Actual in-process protocol through synthetic exchange; mapping only, no repository or network. */
class AiProtocolPilotTransportMappingTest {
    private val authority="example.invalid"
    private val target="https://example.invalid/v1/ask"
    private val question="Сколько будет 7 плюс 8?"
    private val answer="Синтетический ответ"
    private class Exchange(val result:PilotExchangeResult):PilotExchangeFactory,PilotExchange {
        var opens=0;var calls=0;var closes=0
        var onExecute:(()->Unit)?=null
        var request: PilotRequest?=null
        override fun open():PilotExchange {opens++;return this}
        override suspend fun execute(request:PilotRequest):PilotExchangeResult {
            calls++;this.request=request;onExecute?.invoke();return result
        }
        override fun close(){closes++}
    }
    private class Fixture(val adapter:AiOnlinePilotTransport,val exchange:Exchange)
    private fun response(status:Int=200,body:String="""{"answer":"$answer","confirmed":true}""",contentType:String="application/json")=
        PilotExchangeResult.Response(PilotResponse(status,contentType,body.toByteArray(Charsets.UTF_8)))
    private fun fixture(result:PilotExchangeResult=response(),approved:Boolean=true,credential:Boolean=true):Fixture {
        val activeLease=if(credential)PilotCredentialLease(authority,120_000L,1L,"a".repeat(64))else null
        val supplier=object:PilotCredentialSupplier {
            override fun acquire()=activeLease
            override fun isCurrent(lease:PilotCredentialLease)=lease===activeLease
        }
        val exchange=Exchange(result)
        val protocol=AiPilotProtocolClient(if(approved)PilotTargetApproval(target,authority)else null,supplier,exchange,PilotMonotonicClock{1000L})
        return Fixture(AiProtocolPilotTransport(protocol),exchange)
    }
    private fun once(f:Fixture)=f.exchange.opens==1&&f.exchange.calls==1&&f.exchange.closes==1
    private fun noOpen(f:Fixture)=f.exchange.opens==0&&f.exchange.calls==0&&f.exchange.closes==0

    @Test fun confirmedProtocolAnswerMapsOnlySanitizedUnverifiedText()=runBlocking {
        val rawQuestion="$question пароль: syntheticInputSecret"
        val expectedQuestion="$question пароль: [скрыто]"
        val expectedAnswer="$answer пароль: [скрыто]"
        val f=fixture(response(body="""{"answer":"$answer пароль: syntheticOutputSecret","confirmed":true,"ref":"synthetic-unverified-reference"}"""))
        val result=f.adapter.ask(rawQuestion)
        val accepted=if(result is AiOnlinePilotOutcome.Answer&&result.text==expectedAnswer&&once(f)&&
            String(requireNotNull(f.exchange.request).body,Charsets.UTF_8)=="{\"question\":\"$expectedQuestion\"}")1 else 0
        val marker="AI_ADAPTER_REQUIRED case=answer accepted=$accepted calls=${f.exchange.calls} closes=${f.exchange.closes}"
        println("$marker expected=1");assertTrue(marker,accepted==1)
    }

    @Test fun typedProtocolTimeoutRemainsTimeout()=runBlocking {
        var mapped=0;var calls=0;var closes=0
        for(result in listOf(PilotExchangeResult.TimedOut,response(504))){
            val f=fixture(result);if(f.adapter.ask(question)==AiOnlinePilotOutcome.TimedOut&&once(f))mapped++
            calls+=f.exchange.calls;closes+=f.exchange.closes
        }
        val marker="AI_ADAPTER_REQUIRED case=timeout mapped=$mapped calls=$calls closes=$closes"
        println("$marker expected=2");assertTrue(marker,mapped==2&&calls==2&&closes==2)
    }

    @Test fun allOtherProtocolOutcomesMapUnavailableWithoutServerEvidenceOrRetries()=runBlocking {
        val wires=listOf(response(401),response(429),response(503),
            response(422,body="""{"confirmed":false,"offlineEvidence":{"fact":"synthetic-only"}}"""),
            response(body="""{"answer":"$answer","confirmed":false}"""),response(body="""{"answer":"$answer"}"""),
            response(contentType="text/plain"),response(307),PilotExchangeResult.Unavailable)
        var mapped=0;var calls=0;var closes=0
        for(wire in wires){val f=fixture(wire);if(f.adapter.ask(question)==AiOnlinePilotOutcome.Unavailable&&once(f))mapped++
            assertTrue(f.exchange.calls<=1);calls+=f.exchange.calls;closes+=f.exchange.closes}
        val marker="AI_ADAPTER_REQUIRED case=unavailable mapped=$mapped calls=$calls closes=$closes"
        println("$marker expected=9");assertTrue(marker,mapped==9&&calls==9&&closes==9)
    }

    @Test fun cancellationPropagatesWithoutAnswerOrRetry()=runBlocking {
        val f=fixture();f.exchange.onExecute={throw CancellationException("synthetic cancellation")}
        val result=runCatching{f.adapter.ask(question)}
        val accepted=if(result.exceptionOrNull() is CancellationException&&once(f))1 else 0
        val marker="AI_ADAPTER_REQUIRED case=cancel accepted=$accepted calls=${f.exchange.calls} closes=${f.exchange.closes}"
        println("$marker expected=1");assertTrue(marker,accepted==1)
    }

    @Test fun disconnectedAndDeniedProtocolDoNotOpenExchange()=runBlocking {
        assertTrue(AiProtocolPilotTransport().ask(question)==AiOnlinePilotOutcome.Unavailable)
        assertTrue(AiProtocolPilotTransport(AiPilotProtocolClient()).ask(question)==AiOnlinePilotOutcome.Unavailable)
        for(f in listOf(fixture(approved=false),fixture(credential=false))){
            assertTrue(f.adapter.ask(question)==AiOnlinePilotOutcome.Unavailable);assertTrue(noOpen(f))
        }
        println("AI_ADAPTER_CONTROL case=disabled cases=4 calls=0 closes=0")
    }
}
