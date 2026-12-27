package ru.dikora.app.data.ai

/** Internal pilot contract. No implementation or production wiring is supplied here. */
internal fun interface AiOnlinePilotTransport {
    suspend fun ask(question: String): AiOnlinePilotOutcome
}

/** Explicit remote outcome; cancellation is propagated as CancellationException, not a result. */
internal sealed interface AiOnlinePilotOutcome {
    data class Answer(val text: String) : AiOnlinePilotOutcome
    data object Unavailable : AiOnlinePilotOutcome
    data object TimedOut : AiOnlinePilotOutcome
}
