package ru.dikora.app.ui.screens

import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.dikora.app.data.ai.AiLaunchContext
import ru.dikora.app.data.ai.AiWriteResult

internal data class AiReplyOwner(val launchContext: AiLaunchContext, val conversationId: String?) {
    fun matches(context: AiLaunchContext, selectedId: String?): Boolean =
        launchContext == context && conversationId == selectedId
}

/**
 * Cancellation still reaches generation and persistence. Only reconcile an already confirmed
 * Saved result if the caller was cancelled before IO could hand it back.
 */
internal suspend fun deliverAiReply(
    perform: suspend () -> AiWriteResult,
    onSaved: (AiWriteResult.Saved, cancelledHandoff: Boolean) -> Unit,
): AiWriteResult {
    val confirmed = AtomicReference<AiWriteResult.Saved?>(null)
    val result = try {
        withContext(Dispatchers.IO) {
            perform().also { if (it is AiWriteResult.Saved) confirmed.set(it) }
        }
    } catch (cancelled: CancellationException) {
        confirmed.get()?.let { onSaved(it, true) }
        throw cancelled
    }
    if (result is AiWriteResult.Saved) onSaved(result, false)
    return result
}
