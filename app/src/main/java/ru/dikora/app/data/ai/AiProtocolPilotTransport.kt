package ru.dikora.app.data.ai

/** Internal mapping only. No application construction or concrete exchange. */
internal class AiProtocolPilotTransport(
    private val protocol: AiPilotProtocolClient? = null,
) : AiOnlinePilotTransport {
    override suspend fun ask(question: String): AiOnlinePilotOutcome {
        val client = protocol ?: return AiOnlinePilotOutcome.Unavailable
        // The protocol performs validation; only its sanitized, unverified text crosses this seam.
        // Cancellation is not caught; no retry or other provider is attempted here.
        return when (val result = client.ask(question)) {
            is PilotProtocolOutcome.Answer -> AiOnlinePilotOutcome.Answer(result.text)
            PilotProtocolOutcome.TimedOut -> AiOnlinePilotOutcome.TimedOut
            else -> AiOnlinePilotOutcome.Unavailable
        }
    }
}
