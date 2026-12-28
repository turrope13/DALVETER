package ru.dikora.app.data.ai

/** Separate signed release admission, not wired to the application or pilot factory. */
internal class AiPcReleaseTransport(private val gate: PcReleaseRequestGate,
    private val io: PcHttpsIo, private val identity: PcV2Identity,
    private val now: () -> Long, private val nonce: () -> String,
    private val probeNonce: () -> String) : AiPcServerTransport {
    override suspend fun ask(question: String, permit: PcServerPermit): PcServerOutcome = PcServerOutcome.Unavailable
}
