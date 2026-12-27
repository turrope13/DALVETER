package ru.dikora.app.data.ai

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Positive scalar control only, independent of the app's arithmetic-only routing. */
class AiPilotProtocolUnicodePositiveTest {
    @Test fun validSupplementaryScalarSurvivesUtf8RequestAndRawOrEscapedResponse()=runBlocking {
        val authority="example.invalid"
        val target="https://example.invalid/v1/ask"
        val scalar=String(Character.toChars(0x1F642))
        val question="Синтетический вопрос $scalar"
        val answer="Синтетический ответ $scalar"
        val raw="""{"answer":"$answer","confirmed":true}"""
        val escaped="""{"answer":"Синтетический ответ \uD83D\uDE42","confirmed":true}"""
        var calls=0;var closes=0
        for(body in listOf(raw,escaped)){
            val activeLease=PilotCredentialLease(authority,120_000L,1L,"a".repeat(64))
            val supplier=object:PilotCredentialSupplier {
                override fun acquire()=activeLease
                override fun isCurrent(lease:PilotCredentialLease)=lease===activeLease
            }
            val exchange=object:PilotExchange {
                override suspend fun execute(request:PilotRequest):PilotExchangeResult {
                    calls++
                    assertTrue(String(request.body,Charsets.UTF_8)=="{\"question\":\"$question\"}")
                    return PilotExchangeResult.Response(PilotResponse(200,"application/json",body.toByteArray(Charsets.UTF_8)))
                }
                override fun close(){closes++}
            }
            val client=AiPilotProtocolClient(PilotTargetApproval(target,authority),supplier,PilotExchangeFactory{exchange},PilotMonotonicClock{1000L})
            val result=client.ask(question)
            assertTrue(result is PilotProtocolOutcome.Answer&&result.text==answer)
        }
        assertEquals(2,calls);assertEquals(2,closes)
        println("AI_PROTOCOL_EDGE_CONTROL case=validSupplementary accepted=2 calls=2 closes=2")
    }
}
