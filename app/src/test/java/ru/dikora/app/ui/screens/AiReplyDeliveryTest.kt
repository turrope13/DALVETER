package ru.dikora.app.ui.screens

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.ai.AiConversation
import ru.dikora.app.data.ai.AiMessage
import ru.dikora.app.data.ai.AiLaunchContext
import ru.dikora.app.data.ai.AiModule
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
        var reconciledAfterCancel = false
        launch(request) {
            try {
                deliverAiReply({
                    storageWrites.incrementAndGet()
                    request.cancel()
                    committed
                }) { saved, cancelled ->
                    reconciledAfterCancel = cancelled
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
        assertTrue(reconciledAfterCancel)
        assertEquals("Готовый ответ", visible.conversations.single().messages.last().text)
        assertNull(drafts["own"])
        assertEquals("Другой черновик", drafts["other"])
    }

    @Test fun cancellationBeforeCommitDoesNotCallSaveOrDeliverPreviewAsComplete() = runBlocking {
        val request = Job()
        val storageWrites = AtomicInteger()
        var completed = false
        launch(request) {
            deliverAiReply({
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
        val result = deliverAiReply({ committed }) { saved, cancelled ->
            assertSame(committed, saved)
            assertFalse(cancelled)
            deliveries++
        }
        assertSame(committed, result)
        assertEquals(1, deliveries)
    }

    @Test fun streamingOwnerRejectsAnotherContextSelectionOrUnsavedDraft() {
        val first = AiLaunchContext(module = AiModule.KNOWLEDGE, recordId = "one")
        val second = AiLaunchContext(module = AiModule.KNOWLEDGE, recordId = "two")
        val owner = AiReplyOwner(first, "own")
        assertTrue(owner.matches(first, "own"))
        assertFalse(owner.matches(first, "other"))
        assertFalse(owner.matches(first, null))
        assertFalse(owner.matches(second, "own"))
        assertFalse(AiReplyOwner(first, null).matches(first, "own"))
    }

    @Test fun cancelledUnconfirmedFailureDoesNotBecomeAReceipt() = runBlocking {
        val request = Job()
        var delivered = false
        launch(request) {
            deliverAiReply({
                request.cancel()
                AiWriteResult.Failure("Synthetic store failure")
            }) { _, _ -> delivered = true }
        }.join()
        assertFalse(delivered)
    }

    private fun committedAnswer(): AiWriteResult.Saved {
        return AiWriteResult.Saved(AiSnapshot(conversations = listOf(AiConversation(id = "own", title = "Диалог",
            createdAt = 1L, messages = listOf(
                AiMessage(role = AiMessageRole.USER, text = "Вопрос", createdAt = 1L),
                AiMessage(role = AiMessageRole.ASSISTANT, text = "Готовый ответ", createdAt = 2L)
            )))))
    }

}
