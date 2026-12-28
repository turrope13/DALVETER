package ru.dikora.app.data.community

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.UUID

internal data class CommunityPublicationConsent(val revision: Long, val epoch: Long, val payloadDigest: String)

internal data class CommunityTextSubmission(val requestId: String, val type: CommunityPostType, val title: String, val body: String, val payloadDigest: String) {
    override fun toString() = "CommunityTextSubmission(redacted)"
}

internal enum class CommunityModerationState { PENDING, APPROVED, REJECTED, REMOVED }

internal data class CommunityPublicationReceipt(val principal: String, val requestId: String, val payloadDigest: String, val postId: String, val state: CommunityModerationState, val expiresAt: Long, val signature: ByteArray) {
    override fun toString() = "CommunityPublicationReceipt(redacted)"
}

/**
 * Pure admission only, not a transport or a durable publication operation.
 * Consent must be provided from the current explicit editor action; principal and pinnedKey
 * must come from independently trusted enrollment, not the receipt. Replay tracking and
 * synchronizing consent revocation with eventual storage are separate caller obligations.
 */
internal object CommunityPublicationAdmission {
    private val requestPattern = Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")
    private val identifierPattern = Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,127}")
    private val digestPattern = Regex("[a-f0-9]{64}")
    private const val MAX_RECEIPT_TTL_SECONDS = 300L

    fun prepare(draft: CommunityDraft, consent: CommunityPublicationConsent, currentEpoch: Long, requestId: String): CommunityTextSubmission? {
        if (draft.status != CommunityDraftStatus.READY_FOR_PUBLICATION ||
            draft.visibility != CommunityVisibility.PREPARED || draft.serverPostId != null ||
            draft.photoFileNames.isNotEmpty() || draft.type == CommunityPostType.PHOTO_STORY ||
            !requestPattern.matches(requestId) || requestId == draft.id ||
            UUID.fromString(requestId).toString() != requestId ||
            consent.revision <= 0L || consent.revision != draft.updatedAt ||
            currentEpoch <= 0L || consent.epoch != currentEpoch ||
            !digestPattern.matches(consent.payloadDigest)) return null
        if (!validText(draft.title, 120, 480) || !validText(draft.body, 12_000, 48_000)) return null
        // Heuristic only: absence of warnings is not proof that the text is anonymous.
        if (communityShareWarnings(draft.title + "\n" + draft.body).isNotEmpty()) return null
        val digest = sha256(framed("DALVETER_COMMUNITY_TEXT_V1", draft.type.name, draft.title, draft.body))
        if (digest != consent.payloadDigest) return null
        return CommunityTextSubmission(requestId, draft.type, draft.title, draft.body, digest)
    }

    fun confirm(draft: CommunityDraft, consent: CommunityPublicationConsent, currentEpoch: Long, submission: CommunityTextSubmission, principal: String, receipt: CommunityPublicationReceipt, pinnedKey: PublicKey, now: Long): Boolean {
        if (prepare(draft, consent, currentEpoch, submission.requestId) != submission ||
            !identifierPattern.matches(principal) || receipt.principal != principal ||
            receipt.requestId != submission.requestId || receipt.payloadDigest != submission.payloadDigest ||
            !identifierPattern.matches(receipt.postId) || receipt.state != CommunityModerationState.APPROVED ||
            now < 0L || receipt.expiresAt <= now || receipt.expiresAt - now > MAX_RECEIPT_TTL_SECONDS ||
            receipt.signature.size !in 8..80) return false
        return try {
            val trusted = canonicalP256(pinnedKey) ?: return false
            val signed = framed("DALVETER_COMMUNITY_RECEIPT_V1", receipt.principal,
                receipt.requestId, receipt.payloadDigest, receipt.postId, receipt.state.name, receipt.expiresAt.toString())
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(trusted); update(signed); verify(receipt.signature.copyOf())
            }
        } catch (_: Exception) { false }
    }

    private fun validText(text: String, maxChars: Int, maxBytes: Int): Boolean {
        if (text.isBlank() || text.length > maxChars) return false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch.isLowSurrogate() || ch.isHighSurrogate() &&
                (i + 1 >= text.length || !text[i + 1].isLowSurrogate())) return false
            val cp = Character.codePointAt(text, i)
            if (Character.getType(cp) == Character.FORMAT.toInt() ||
                Character.isISOControl(cp) && cp != 10 && cp != 9) return false
            i += Character.charCount(cp)
        }
        return text.toByteArray(Charsets.UTF_8).size <= maxBytes
    }

    private fun framed(vararg fields: String): ByteArray = ByteArrayOutputStream().also { out ->
        DataOutputStream(out).use { d ->
            fields.forEach { field ->
                val bytes = field.toByteArray(Charsets.UTF_8)
                d.writeInt(bytes.size)
                d.write(bytes)
            }
        }
    }.toByteArray()

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(java.util.Locale.ROOT, it.toInt() and 255) }

    private fun canonicalP256(pin: PublicKey): ECPublicKey? {
        val bytes = pin.encoded?.takeIf { it.size in 1..128 } ?: return null
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes)) as? ECPublicKey ?: return null
        val wanted = AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec("secp256r1")) }.getParameterSpec(ECParameterSpec::class.java)
        return key.takeIf { it.encoded.contentEquals(bytes) && it.params.curve == wanted.curve &&
            it.params.generator == wanted.generator && it.params.order == wanted.order && it.params.cofactor == wanted.cofactor }
    }
}
