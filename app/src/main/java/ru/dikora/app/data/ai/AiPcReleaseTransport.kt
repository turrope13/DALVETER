package ru.dikora.app.data.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex

/** Separate signed release admission, not wired to the application or pilot factory. */
internal class AiPcReleaseTransport(private val gate: PcReleaseRequestGate,
    private val io: PcHttpsIo, private val identity: PcV2Identity,
    private val now: () -> Long, private val nonce: () -> String,
    private val probeNonce: () -> String) : AiPcServerTransport {
    private val mutex=Mutex()

    override suspend fun ask(question: String, permit: PcServerPermit): PcServerOutcome {
        if (!PcV2Codec.validQuestion(question) || !permit.stillCurrent()) return PcServerOutcome.Denied
        if (!mutex.tryLock()) return PcServerOutcome.Busy
        try {
            currentCoroutineContext().ensureActive()
            val lease=gate.begin() ?: run { permit.denyRelease(); return PcServerOutcome.Denied }
            val route=lease.routeForRequest() ?: run { permit.denyRelease(); return PcServerOutcome.Denied }
            if (!permit.bindReleaseLease(lease)) return PcServerOutcome.Denied
            val guardedIo=object:PcHttpsIo {
                override suspend fun execute(call:PcHttpsCall):PcV2WireResponse = PcV2WireResponse(403,byteArrayOf())
                override suspend fun executeAuthorized(call:PcHttpsCall, supplied:PcServerPermit):PcV2WireResponse {
                    currentCoroutineContext().ensureActive()
                    if (supplied !== permit || !lease.beforeNetwork() || !permit.stillCurrent()) return PcV2WireResponse(403,byteArrayOf())
                    val response=io.executeAuthorized(call,permit)
                    currentCoroutineContext().ensureActive()
                    return if (permit.stillCurrent()) response else PcV2WireResponse(403,byteArrayOf())
                }
            }
            val result=AiPcHttpsTransport(route,guardedIo,identity,now,nonce,probeNonce).ask(question,permit)
            currentCoroutineContext().ensureActive()
            return if (permit.stillCurrent()) result else PcServerOutcome.Denied
        } catch (cancelled:CancellationException) { permit.denyRelease(); throw cancelled }
        catch (_:Exception) { permit.denyRelease(); return PcServerOutcome.Unavailable }
        finally { mutex.unlock() }
    }
}
