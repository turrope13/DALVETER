package ru.dikora.app.data.ai

/** Internal, disconnected mapping scaffold. No application construction or concrete exchange. */
internal class AiProtocolPilotTransport(
    private val protocol: AiPilotProtocolClient? = null,
) : AiOnlinePilotTransport {
    // Deliberately deny by default until the independent mapping contract is proven.
    override suspend fun ask(question: String): AiOnlinePilotOutcome = AiOnlinePilotOutcome.Unavailable
}
