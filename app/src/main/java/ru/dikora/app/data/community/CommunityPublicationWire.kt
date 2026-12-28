package ru.dikora.app.data.community

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.concurrent.CancellationException
import org.json.JSONObject

internal class CommunityWireContext(val draft: CommunityDraft, val consent: CommunityPublicationConsent, val epoch: Long)
internal class CommunityWireReply(val status: Int, val body: ByteArray) {
    override fun toString() = "CommunityWireReply(redacted)"
}
internal fun interface CommunityWireExchange {
    fun post(route: String, body: ByteArray): CommunityWireReply
}
internal sealed interface CommunityWireOutcome {
    data class Accepted(val receipt: CommunityPublicationReceipt) : CommunityWireOutcome
    data object Denied : CommunityWireOutcome
    data object Invalid : CommunityWireOutcome
    data object Busy : CommunityWireOutcome
    data object Unavailable : CommunityWireOutcome
}

/** Pure signed offer/submit protocol with injected exchange only; no URL, TLS, key enrollment,
 * network transport, state persistence or publication action. Approval is receipt evidence only.
 */
internal object CommunityPublicationWire {
    private const val OFFER = "/v1/community/offer"
    private const val SUBMIT = "/v1/community/submit"
    private const val MAX_REPLY = 4096
    private const val MAX_REQUEST = 65536
    private const val MAX_NOW = 9_007_199_254_740_691L
    private val id = Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,127}")
    private val uuid = Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")
    private val noncePattern = Regex("[0-9a-f]{32}")
    private val encoder = Base64.getEncoder()
    private val decoder = Base64.getDecoder()
    private data class Grant(val nonce: String, val expiresAt: Long)

    fun submitOnce(principal: String, requestId: String, offerId: String,
        pinnedKey: PublicKey, current: () -> CommunityWireContext?, clock: () -> Long,
        signer: (ByteArray) -> ByteArray, exchange: CommunityWireExchange): CommunityWireOutcome {
        try {
            if (!id.matches(principal) || !uuid.matches(requestId) || !uuid.matches(offerId) || requestId == offerId) return CommunityWireOutcome.Denied
            val trusted = canonicalP256(pinnedKey) ?: return CommunityWireOutcome.Denied
            val start = current() ?: return CommunityWireOutcome.Denied
            val submission = CommunityPublicationAdmission.prepare(start.draft, start.consent, start.epoch, requestId)
                ?: return CommunityWireOutcome.Denied
            if (offerId == start.draft.id) return CommunityWireOutcome.Denied
            fun same(): CommunityWireContext? {
                val next = current() ?: return null
                if (next.draft.id != start.draft.id || next.consent != start.consent ||
                    next.epoch != start.epoch ||
                    CommunityPublicationAdmission.prepare(next.draft, next.consent, next.epoch, requestId) != submission) return null
                return next
            }
            val time = clock()
            if (time !in 0L..MAX_NOW || same() == null) return CommunityWireOutcome.Denied
            val offerProof = proof(signer(framed("DALVETER_COMMUNITY_OFFER_V1", principal, requestId, offerId, time.toString())))
                ?: return CommunityWireOutcome.Invalid
            val offerBody = "{\"principal\":${q(principal)},\"requestId\":${q(requestId)},\"offerId\":${q(offerId)},\"time\":$time,\"proof\":${q(offerProof)}}"
            if (same() == null) return CommunityWireOutcome.Denied
            val beforeOffer = clock()
            if (beforeOffer !in time..(time + 29L)) return CommunityWireOutcome.Denied
            val first = exchange.post(OFFER, offerBody.toByteArray(Charsets.UTF_8))
            if (same() == null) return CommunityWireOutcome.Denied
            if (first.status != 200) return status(first.status)
            val afterOffer = clock()
            if (afterOffer !in beforeOffer..MAX_NOW) return CommunityWireOutcome.Denied
            val grant = readOffer(first.body, afterOffer) ?: return CommunityWireOutcome.Invalid
            if (same() == null) return CommunityWireOutcome.Denied
            val submitProof = proof(signer(framed("DALVETER_COMMUNITY_SUBMIT_V1", principal, requestId, offerId, grant.nonce, submission.payloadDigest, "true")))
                ?: return CommunityWireOutcome.Invalid
            val body = "{\"principal\":${q(principal)},\"requestId\":${q(requestId)},\"offerId\":${q(offerId)},\"nonce\":${q(grant.nonce)},\"consent\":true,\"type\":${q(submission.type.name)},\"title\":${q(submission.title)},\"body\":${q(submission.body)},\"proof\":${q(submitProof)}}"
                .toByteArray(Charsets.UTF_8)
            if (same() == null) return CommunityWireOutcome.Denied
            val beforeSubmit = clock()
            if (beforeSubmit !in afterOffer until grant.expiresAt || body.size > MAX_REQUEST) return CommunityWireOutcome.Denied
            val response = exchange.post(SUBMIT, body)
            val end = same() ?: return CommunityWireOutcome.Denied
            if (response.status != 200) return status(response.status)
            val now = clock()
            if (now !in beforeSubmit..MAX_NOW) return CommunityWireOutcome.Denied
            val receipt = readReceipt(response.body, principal, submission, now) ?: return CommunityWireOutcome.Invalid
            val verified = if (receipt.state == CommunityModerationState.APPROVED) {
                CommunityPublicationAdmission.confirm(end.draft, end.consent, end.epoch, submission, principal, receipt, trusted, now)
            } else verifyReceipt(receipt, trusted)
            if (!verified) return CommunityWireOutcome.Invalid
            if (same() == null || clock() !in now until receipt.expiresAt) return CommunityWireOutcome.Denied
            return CommunityWireOutcome.Accepted(receipt)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { return CommunityWireOutcome.Unavailable }
    }

    private fun status(code: Int): CommunityWireOutcome = when (code) {
        401,403,409 -> CommunityWireOutcome.Denied
        400,413 -> CommunityWireOutcome.Invalid
        429 -> CommunityWireOutcome.Busy
        else -> CommunityWireOutcome.Unavailable
    }

    private fun raw(bytes: ByteArray): String? = try {
        if (bytes.isEmpty() || bytes.size > MAX_REPLY) null else Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: Exception) { null }

    private fun number(value: Any?): Long? = when (value) { is Int -> value.toLong(); is Long -> value; else -> null }

    private fun readOffer(bytes: ByteArray, now: Long): Grant? {
        return try {
            val text = raw(bytes) ?: return null
            val obj = JSONObject(text)
            val nonce = obj.get("nonce") as? String ?: return null
            val expires = number(obj.get("expiresAt")) ?: return null
            val canonical = "{\"ok\":true,\"nonce\":${q(nonce)},\"expiresAt\":$expires}"
            if (obj.length() != 3 || text != canonical || !noncePattern.matches(nonce) ||
                expires <= now || expires - now > 30L) null else Grant(nonce, expires)
        } catch (_: Exception) { null }
    }

    private fun readReceipt(bytes: ByteArray, principal: String, submission: CommunityTextSubmission, now: Long): CommunityPublicationReceipt? {
        return try {
            val text = raw(bytes) ?: return null
            val obj = JSONObject(text)
            val r = obj.getJSONObject("receipt")
            val who = r.get("principal") as? String ?: return null
            val requestId = r.get("requestId") as? String ?: return null
            val digest = r.get("payloadDigest") as? String ?: return null
            val post = r.get("postId") as? String ?: return null
            val state = CommunityModerationState.valueOf(r.get("state") as? String ?: return null)
            val expires = number(r.get("expiresAt")) ?: return null
            val sig = r.get("signature") as? String ?: return null
            val proof = decodeProof(sig) ?: return null
            val canonical = "{\"ok\":true,\"receipt\":{\"principal\":${q(who)},\"requestId\":${q(requestId)},\"payloadDigest\":${q(digest)},\"postId\":${q(post)},\"state\":${q(state.name)},\"expiresAt\":$expires,\"signature\":${q(sig)}}}"
            if (obj.length() != 2 || r.length() != 7 || text != canonical || principal != who ||
                submission.requestId != requestId || submission.payloadDigest != digest || !uuid.matches(post) ||
                state == CommunityModerationState.REMOVED || expires <= now || expires - now > 120L) null
            else CommunityPublicationReceipt(who, requestId, digest, post, state, expires, proof)
        } catch (_: Exception) { null }
    }

    private fun proof(bytes: ByteArray): String? = if (bytes.size in 8..80) encoder.encodeToString(bytes) else null
    private fun decodeProof(value: String): ByteArray? = try {
        if (value.length > 108) null else decoder.decode(value).takeIf { it.size in 8..80 && encoder.encodeToString(it) == value }
    } catch (_: Exception) { null }

    private fun q(value: String): String = buildString {
        append('"')
        for (c in value) when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\t' -> append("\\t")
            else -> append(c)
        }
        append('"')
    }

    private fun framed(vararg fields: String): ByteArray = ByteArrayOutputStream().also { out ->
        DataOutputStream(out).use { d -> fields.forEach { field ->
            val bytes = field.toByteArray(Charsets.UTF_8); d.writeInt(bytes.size); d.write(bytes)
        } }
    }.toByteArray()

    private fun canonicalP256(pin: PublicKey): ECPublicKey? {
        val bytes = pin.encoded?.takeIf { it.size in 1..128 } ?: return null
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes)) as? ECPublicKey ?: return null
        val wanted = AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec("secp256r1")) }.getParameterSpec(ECParameterSpec::class.java)
        return key.takeIf { it.encoded.contentEquals(bytes) && it.params.curve == wanted.curve &&
            it.params.generator == wanted.generator && it.params.order == wanted.order && it.params.cofactor == wanted.cofactor }
    }

    private fun verifyReceipt(r: CommunityPublicationReceipt, key: ECPublicKey): Boolean = try {
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update(framed("DALVETER_COMMUNITY_RECEIPT_V1", r.principal, r.requestId, r.payloadDigest,
                r.postId, r.state.name, r.expiresAt.toString()))
            verify(r.signature.copyOf())
        }
    } catch (_: Exception) { false }
}
