package ru.dikora.app.data.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class AiStreamingIntegrityTest {
    @Test fun directDeliveryPreservesAllTokensBeyondReplayCapacity() = runBlocking {
        val received = mutableListOf<String>()
        val stream = AiResponseStream { token -> yield(); received.add(token); Unit }
        val expected = (0..199).map(Int::toString)
        expected.forEach { stream.emitToken(it) }
        assertEquals(expected, received)
    }

    @Test fun cancelledStreamNeverDeliversAdditionalTokens() = runBlocking {
        val received = mutableListOf<String>()
        val stream = AiResponseStream { received.add(it); Unit }
        stream.emitToken("first")
        stream.cancel()
        val failure = runCatching { stream.emitToken("second") }.exceptionOrNull()
        assertTrue(failure is CancellationException)
        assertEquals(listOf("first"), received)
    }

    @Test fun streamCancelDuringFirstCallbackStopsBeforeNextStepAndReplay() = runBlocking {
        val preview = mutableListOf<String>()
        lateinit var stream: AiResponseStream
        stream = AiResponseStream { piece ->
            preview.add(piece)
            stream.cancel()
        }
        var stops = 0
        stream.onCancelListener = { stops++ }
        var nextStep = false
        val outcome = runCatching {
            stream.emitToken("fixture")
            nextStep = true
        }.exceptionOrNull()
        assertEquals(listOf("fixture"), preview)
        assertEquals(1, stops)
        assertTrue("Cancellation must leave the emitter before the next caller step", outcome is CancellationException)
        assertFalse(nextStep)
        val replay = mutableListOf<String>()
        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            stream.tokens.collect { replay.add(it) }
        }
        collector.cancelAndJoin()
        assertTrue("Canceled emission must not populate replay after the callback", replay.isEmpty())
    }

    @Test fun requestJobCancelDuringFirstCallbackStopsBeforeNextStep() = runBlocking {
        var nextStep = false
        var boundarySawCancellation = false
        val request = launch(start = CoroutineStart.UNDISPATCHED) {
            val stream = AiResponseStream { currentCoroutineContext().cancel() }
            val outcome = runCatching {
                stream.emitToken("fixture")
                nextStep = true
            }.exceptionOrNull()
            boundarySawCancellation = outcome is CancellationException
        }
        request.join()
        assertTrue(request.isCancelled)
        assertTrue("The emitter must propagate request-job cancellation", boundarySawCancellation)
        assertFalse(nextStep)
    }

    @Test fun ordinaryCallbackRemainsVisibleAndReplaysExactlyOnce() = runBlocking {
        val preview = mutableListOf<String>()
        val stream = AiResponseStream { preview.add(it); Unit }
        stream.emitToken("fixture")
        val replay = mutableListOf<String>()
        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            stream.tokens.collect { replay.add(it) }
        }
        collector.cancelAndJoin()
        assertEquals(listOf("fixture"), preview)
        assertEquals(listOf("fixture"), replay)
    }

    @Test fun resetOrPrivacyChangeRejectsStaleResult() {
        val original = AiConversation()
        val before = AiSnapshot(conversations = listOf(original))
        requireAiRequestUnchanged(before, original, before, original)
        val reset = original.copy(contextResetAt = original.createdAt + 1)
        assertTrue(runCatching { requireAiRequestUnchanged(before, original, before.copy(conversations = listOf(reset)), reset) }.isFailure)
        val disabled = before.copy(preferences = before.preferences.copy(providerMode = AiProviderMode.DISABLED))
        assertTrue(runCatching { requireAiRequestUnchanged(before, original, disabled, original) }.isFailure)
        val permission = before.copy(preferences = before.preferences.copy(usePersonalData = true))
        assertTrue(runCatching { requireAiRequestUnchanged(before, original, permission, original) }.isFailure)
    }
}
