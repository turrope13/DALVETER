package ru.dikora.app.ui.screens

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.ai.AiConversation
import ru.dikora.app.data.ai.AiMessage
import ru.dikora.app.data.ai.AiMessageRole
import ru.dikora.app.data.ai.AiSnapshot
import ru.dikora.app.data.ai.AiWriteResult

class AiReplyDeliveryTest {
    @Test fun alreadyCommittedResponseResolvesCancelledHandoffAndClearsOnlyItsDraft() = runBlocking {
        // Deliberately cancel the UI parent after a fake provider and commit finish inside IO,
        // before the enclosing dispatcher is allowed to resume. No timing or native model.
        val request = Job()
        val storageWrites = AtomicInteger()
        val committed = committedAnswer()
        val drafts = mutableMapOf("own" to "Вопрос", "other" to "Другой черновик")
        var visible = AiSnapshot()
        var wasCancelled = false
        launch(request) {
            try {
                deliver({
                    storageWrites.incrementAndGet()
                    request.cancel()
                    committed
                }) { saved, _ ->
                    visible = saved.snapshot
                    if (drafts["own"] == "Вопрос") drafts.remove("own")
                }
            } catch (e: CancellationException) {
                wasCancelled = true
                throw e
            }
        }.join()
        assertEquals(1, storageWrites.get())
        assertTrue(wasCancelled)
        assertEquals("Готовый ответ", visible.conversations.single().messages.last().text)
        assertNull(drafts["own"])
        assertEquals("Другой черновик", drafts["other"])
    }

    @Test fun cancellationBeforeCommitDoesNotCallSaveOrDeliverPreviewAsComplete() = runBlocking {
        val request = Job()
        val storageWrites = AtomicInteger()
        var completed = false
        launch(request) {
            deliver({
                request.cancel()
                if (currentCoroutineContext()[Job]?.isActive != true) throw CancellationException()
                storageWrites.incrementAndGet()
                committedAnswer()
            }) { _, _ -> completed = true }
        }.join()
        assertEquals(0, storageWrites.get())
        assertFalse(completed)
    }

    @Test fun ordinaryResponseIsDeliveredAndNotTreatedAsCancelled() = runBlocking {
        val committed = committedAnswer()
        var deliveries = 0
        val result = deliver({ committed }) { saved, cancelled ->
            assertSame(committed, saved)
            assertFalse(cancelled)
            deliveries++
        }
        assertSame(committed, result)
        assertEquals(1, deliveries)
    }

    private fun committedAnswer(): AiWriteResult.Saved {
        return AiWriteResult.Saved(AiSnapshot(conversations = listOf(AiConversation(id = "own", title = "Диалог",
            createdAt = 1L, messages = listOf(
                AiMessage(role = AiMessageRole.USER, text = "Вопрос", createdAt = 1L),
                AiMessage(role = AiMessageRole.ASSISTANT, text = "Готовый ответ", createdAt = 2L)
            )))))
    }

    // This is the exact pre-change dispatcher handoff shape in AiAssistantScreen:
    // the Saved result is acted on only after withContext(IO) returns to the caller.
    private suspend fun deliver(
        perform: suspend () -> AiWriteResult,
        onSaved: (AiWriteResult.Saved, Boolean) -> Unit,
    ): AiWriteResult {
        val result = withContext(Dispatchers.IO) { perform() }
        if (result is AiWriteResult.Saved) onSaved(result, false)
        return result
    }
}
