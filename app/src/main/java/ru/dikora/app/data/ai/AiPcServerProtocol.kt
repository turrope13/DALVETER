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
internal class PcServerSessionGrant private constructor(private val owner: Any, private val standalone: Boolean) {
    private val active = AtomicBoolean(true)
    internal fun isCurrent(expected: Any): Boolean = owner === expected && active.get()
    internal fun requiresCloudConsent(): Boolean = !standalone
    fun revoke() { active.set(false) }
    override fun toString() = "PcServerSessionGrant(redacted)"
    companion object {
        internal fun create(owner: Any) = PcServerSessionGrant(owner,false)
        internal fun afterDisclosure(owner: Any) = PcServerSessionGrant(owner,true)
    }
}

/** Existing real storage snapshot + explicit PC session; observed denial stays sticky. */
internal class PcServerPermit private constructor(
    private val session: PcServerSessionGrant,
    private val owner: Any,
    private val requestCurrent: () -> Boolean,
) {
    internal constructor(session: PcServerSessionGrant, owner: Any, request: AiPilotRequestPermit) :
        this(session,owner,request::stillCurrent)
    @Volatile private var denied = false
    @Volatile private var releaseLease: PcReleaseRequestLease? = null
    internal fun releaseLeaseForCommit(): PcReleaseRequestLease? = releaseLease
    internal fun releaseDenialObserved(): Boolean = denied
    @Synchronized internal fun stillCurrent(): Boolean {
        if (denied) return false
        if (!session.isCurrent(owner) || !requestCurrent() || releaseLease?.checkCurrent() == false) denied = true
        return !denied
    }
    @Synchronized internal fun bindReleaseLease(lease: PcReleaseRequestLease): Boolean {
        if (releaseLease != null || !stillCurrent()) { denied = true; return false }
        releaseLease = lease
        return stillCurrent()
    }
    @Synchronized internal fun denyRelease() { denied = true }
    override fun toString() = "PcServerPermit(redacted)"
    companion object {
        internal fun capture(storage: AiStorage, before: AiSnapshot, conversation: AiConversation,
            session: PcServerSessionGrant, owner: Any): PcServerPermit = PcServerPermit(session,owner) {
            try {
                val latest=(storage.load() as? AiLoadResult.Success)?.snapshot
                val current=latest?.conversations?.singleOrNull { it.id==conversation.id }
                if(latest==null||current==null) false else {
                    requireAiRequestUnchanged(before,conversation,latest,current)
                    latest.preferences.providerMode==AiProviderMode.AUTO &&
                        (!session.requiresCloudConsent() || latest.preferences.isCloudConsentGranted)
                }
            } catch(cancelled: CancellationException) { throw cancelled }
            catch(_: Exception) { false }
        }
    }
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

internal object PcV2Codec {
    private val hex32 = Regex("[a-f0-9]{32}")
    private val encoder = Base64.getEncoder()
    private val decoder = Base64.getDecoder()

    fun validQuestion(q: String): Boolean = q.isNotBlank() && q.length <= 500 &&
        wellFormed(q, false) && q.toByteArray(Charsets.UTF_8).size <= 2048
    fun validAnswer(a: String): Boolean = a.isNotBlank() && a.length <= 1500 &&
        wellFormed(a, false) && a.toByteArray(Charsets.UTF_8).size <= 6000

    private fun wellFormed(text: String, multiline: Boolean): Boolean {
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch.isLowSurrogate() || ch.isHighSurrogate() &&
                (i + 1 >= text.length || !text[i + 1].isLowSurrogate())) return false
            val cp = Character.codePointAt(text, i)
            if (Character.getType(cp) == Character.FORMAT.toInt() ||
                Character.isISOControl(cp) && !(multiline && (cp == 10 || cp == 9))) return false
            i += Character.charCount(cp)
        }
        return true
    }

    private fun quote(text: String): String = buildString {
        append('"')
        for (c in text) when(c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\t' -> append("\\t")
            else -> append(c)
        }
        append('"')
    }

    private fun canonicalBase64(value: String, max: Int): ByteArray? = try {
        if (value.length > max * 2) null else decoder.decode(value).takeIf { it.size <= max && encoder.encodeToString(it) == value }
    } catch (_: IllegalArgumentException) { null }

    fun publicKey(encoded: String): ECPublicKey? {
        return try {
        val bytes = canonicalBase64(encoded, 128) ?: return null
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes)) as? ECPublicKey ?: return null
        val wanted = AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec("secp256r1")) }.getParameterSpec(ECParameterSpec::class.java)
        key.takeIf { it.encoded.contentEquals(bytes) && it.params.curve == wanted.curve &&
            it.params.generator == wanted.generator && it.params.order == wanted.order && it.params.cofactor == wanted.cofactor }
        } catch (_: Exception) { null }
    }

    fun verify(key: ECPublicKey, message: ByteArray, proof: String): Boolean {
        return try {
        val bytes = canonicalBase64(proof, 80) ?: return false
        Signature.getInstance("SHA256withECDSA").run { initVerify(key); update(message); verify(bytes) }
        } catch (_: Exception) { false }
    }

    fun challengeBody(device: String): ByteArray? = if (publicKey(device) == null) null
        else ("{\"device\":" + quote(device) + "}").toByteArray(Charsets.UTF_8)

    fun askBody(question: String, challenge: String): ByteArray? =
        if (!validQuestion(question) || !hex32.matches(challenge)) null
        else ("{\"question\":" + quote(question) + ",\"consent\":true,\"challenge\":" + quote(challenge) + "}").toByteArray(Charsets.UTF_8)

    fun challengeProofBytes(device: String, challenge: String, expiresAt: Long) =
        "DALVETER/v2/challenge\n$device\n$challenge\n$expiresAt".toByteArray(Charsets.UTF_8)

    fun requestProofBytes(time: Long, nonce: String, body: ByteArray) =
        "DALVETER/v2/ask\n$time\n$nonce\n".toByteArray(Charsets.UTF_8) + body

    private fun hash(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(java.util.Locale.ROOT, it.toInt() and 255) }

    fun replyProofBytes(challenge: String, nonce: String, answer: String) =
        "DALVETER/v2/reply\n$challenge\n$nonce\nremote_unverified\n".toByteArray(Charsets.UTF_8) + hash(answer).toByteArray(Charsets.UTF_8)

    private fun decode(body: ByteArray): String? = try {
        if (body.isEmpty() || body.size > 16384) null else Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(body)).toString()
    } catch (_: Exception) { null }

    class Challenge(val challenge: String, val expiresAt: Long) { override fun toString() = "Challenge(redacted)" }

    fun readChallenge(response: PcV2WireResponse, key: ECPublicKey, device: String, now: Long): Challenge? {
        return try {
        if (response.status != 200) return null
        val raw = decode(response.body) ?: return null
        val obj = JSONObject(raw)
        val challenge = obj.get("challenge") as? String ?: return null
        val value = obj.get("expiresAt")
        val expires = when (value) { is Int -> value.toLong(); is Long -> value; else -> return null }
        val proof = obj.get("proof") as? String ?: return null
        val canonical = "{\"challenge\":" + quote(challenge) + ",\"expiresAt\":" + expires + ",\"proof\":" + quote(proof) + "}"
        if (obj.length() != 3 || raw != canonical || !hex32.matches(challenge) || now < 0 ||
            expires <= now || expires - now > 45 || !verify(key, challengeProofBytes(device, challenge, expires), proof)) null
        else Challenge(challenge, expires)
        } catch (_: Exception) { null }
    }

    fun authorization(device: String, time: Long, nonce: String, signature: String): String? =
        if (publicKey(device) == null || time !in 1_000_000_000L..9_999_999_999L || !hex32.matches(nonce) ||
            canonicalBase64(signature, 80) == null) null else "Dalveter $device.$time.$nonce.$signature"

    fun readAnswer(response: PcV2WireResponse, key: ECPublicKey, challenge: String, nonce: String): PcServerOutcome {
        if (response.body.size > 16384) return PcServerOutcome.Invalid
        if (response.status != 200) return status(response.status)
        return try {
            val raw = decode(response.body) ?: return PcServerOutcome.Invalid
            val obj = JSONObject(raw)
            val answer = obj.get("answer") as? String ?: return PcServerOutcome.Invalid
            val proof = obj.get("proof") as? String ?: return PcServerOutcome.Invalid
            val canonical = "{\"version\":2,\"kind\":\"remote_unverified\",\"answer\":" + quote(answer) + ",\"proof\":" + quote(proof) + "}"
            if (obj.length() != 4 || raw != canonical || !validAnswer(answer) ||
                !verify(key, replyProofBytes(challenge, nonce, answer), proof)) PcServerOutcome.Invalid
            else PcServerOutcome.Answer(answer)
        } catch (_: Exception) { PcServerOutcome.Invalid }
    }

    fun status(code: Int): PcServerOutcome = when(code) {
        401,403 -> PcServerOutcome.Denied
        429 -> PcServerOutcome.Busy
        408,504 -> PcServerOutcome.TimedOut
        400,413 -> PcServerOutcome.Invalid
        else -> PcServerOutcome.Unavailable
    }
}

/** Unwired by default; only the injected in-process descriptors can execute. */
internal class AiPcV2Client(
    private val factory: PcV2ExchangeFactory? = null,
    private val identity: PcV2Identity? = null,
    private val serverPublicKey: String? = null,
    private val nowSeconds: () -> Long = { System.currentTimeMillis() / 1000 },
    private val nonce: () -> String = { java.util.UUID.randomUUID().toString().replace("-", "") },
) : AiPcServerTransport {
    override suspend fun ask(question: String, permit: PcServerPermit): PcServerOutcome {
        val f = factory ?: return PcServerOutcome.Unavailable
        val id = identity ?: return PcServerOutcome.Unavailable
        val key = serverPublicKey?.let(PcV2Codec::publicKey) ?: return PcServerOutcome.Unavailable
        if (!PcV2Codec.validQuestion(question) || !permit.stillCurrent()) return PcServerOutcome.Denied
        return try {
            withTimeoutOrNull(35_000L) {
                val device = id.publicKey()
                val challengeBody = PcV2Codec.challengeBody(device) ?: return@withTimeoutOrNull PcServerOutcome.Invalid
                currentCoroutineContext().ensureActive()
                if (!permit.stillCurrent()) return@withTimeoutOrNull PcServerOutcome.Denied
                val exchange = f.open()
                var primary: Throwable? = null
                val outcome = try {
                    exchangeOnce(exchange, id, key, device, challengeBody, question, permit)
                } catch (failure: Throwable) {
                    primary = failure
                    throw failure
                } finally {
                    try { exchange.close() }
                    catch (closeFailure: Exception) { if (primary == null) throw closeFailure }
                }
                currentCoroutineContext().ensureActive()
                if (!permit.stillCurrent()) PcServerOutcome.Denied else outcome
            } ?: PcServerOutcome.TimedOut
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { PcServerOutcome.Unavailable }
    }

    private suspend fun exchangeOnce(
        exchange: PcV2Exchange, id: PcV2Identity, key: ECPublicKey, device: String,
        challengeBody: ByteArray, question: String, permit: PcServerPermit,
    ): PcServerOutcome {
        currentCoroutineContext().ensureActive()
        if (!permit.stillCurrent()) return PcServerOutcome.Denied
        val raw = exchange.challenge(challengeBody)
        currentCoroutineContext().ensureActive()
        if (!permit.stillCurrent()) return PcServerOutcome.Denied
        if (raw.status != 200) return PcV2Codec.status(raw.status)
        val grant = PcV2Codec.readChallenge(raw, key, device, nowSeconds()) ?: return PcServerOutcome.Invalid
        val body = PcV2Codec.askBody(question, grant.challenge) ?: return PcServerOutcome.Invalid
        val time = nowSeconds()
        val n = nonce()
        val requestBytes = PcV2Codec.requestProofBytes(time, n, body)
        val sig = id.sign(requestBytes)
        val deviceKey = PcV2Codec.publicKey(device) ?: return PcServerOutcome.Invalid
        if (!PcV2Codec.verify(deviceKey, requestBytes, sig)) return PcServerOutcome.Invalid
        val auth = PcV2Codec.authorization(device, time, n, sig) ?: return PcServerOutcome.Invalid
        currentCoroutineContext().ensureActive()
        if (!permit.stillCurrent()) return PcServerOutcome.Denied
        val sendTime = nowSeconds()
        if (sendTime < time || sendTime >= grant.expiresAt || sendTime - time > 45) return PcServerOutcome.TimedOut
        val response = exchange.ask(body, auth)
        currentCoroutineContext().ensureActive()
        return if (!permit.stillCurrent()) PcServerOutcome.Denied else PcV2Codec.readAnswer(response, key, grant.challenge, n)
    }
}
