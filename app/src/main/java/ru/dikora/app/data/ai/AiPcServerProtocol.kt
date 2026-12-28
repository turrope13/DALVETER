package ru.dikora.app.data.ai

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** A session-local explicit grant; never serialized or sent to a transport. */
internal class PcServerSessionGrant private constructor(private val owner: Any) {
    private val active = AtomicBoolean(true)
    internal fun isCurrent(expected: Any): Boolean = owner === expected && active.get()
    fun revoke() { active.set(false) }
    override fun toString() = "PcServerSessionGrant(redacted)"
    companion object { internal fun create(owner: Any) = PcServerSessionGrant(owner) }
}

/** Existing real storage snapshot + explicit PC session; observed denial stays sticky. */
internal class PcServerPermit(
    private val session: PcServerSessionGrant,
    private val owner: Any,
    private val request: AiPilotRequestPermit,
) {
    private var denied = false
    internal fun stillCurrent(): Boolean {
        if (denied) return false
        if (!session.isCurrent(owner) || !request.stillCurrent()) denied = true
        return !denied
    }
    override fun toString() = "PcServerPermit(redacted)"
}

internal sealed interface PcServerOutcome {
    class Answer(val text: String) : PcServerOutcome { override fun toString() = "Answer(unverified, redacted)" }
    object Denied : PcServerOutcome
    object Busy : PcServerOutcome
    object TimedOut : PcServerOutcome
    object Invalid : PcServerOutcome
    object Unavailable : PcServerOutcome
}

internal fun interface AiPcServerTransport {
    suspend fun ask(question: String, permit: PcServerPermit): PcServerOutcome
}

/** In-memory exchange seam only. There is deliberately no concrete HTTP, endpoint, or root wiring. */
internal class PcV2WireResponse(val status: Int, val body: ByteArray) {
    override fun toString() = "PcV2WireResponse(redacted)"
}
internal interface PcV2Exchange {
    suspend fun challenge(body: ByteArray): PcV2WireResponse
    suspend fun ask(body: ByteArray, authorization: String): PcV2WireResponse
    fun close()
}
internal fun interface PcV2ExchangeFactory { fun open(): PcV2Exchange }
internal interface PcV2Identity {
    fun publicKey(): String
    fun sign(message: ByteArray): String
}

/** Unwired by default; only the injected in-process descriptors can execute. */
internal class AiPcV2Client(
    private val factory: PcV2ExchangeFactory? = null,
    private val identity: PcV2Identity? = null,
    private val serverPublicKey: String? = null,
    private val nowSeconds: () -> Long = { System.currentTimeMillis() / 1000 },
    private val nonce: () -> String = { java.util.UUID.randomUUID().toString().replace("-", "") },
) : AiPcServerTransport {
    override suspend fun ask(question: String, permit: PcServerPermit): PcServerOutcome = PcServerOutcome.Unavailable
}
