package ru.dikora.app.data.ai

/** Unused taxonomy confirmation envelope. A public record ID is not a verified fact. */
internal class TaxonomyConfirmationRequest private constructor(val revision: Int, val cardId: String) {
    companion object {
        fun create(revision: Int, cardId: String): TaxonomyConfirmationRequest? =
            if (revision == 59 && cardId.length in 1..96 &&
                cardId.matches(Regex("[a-z0-9]+(?:-[a-z0-9]+)*"))
            ) TaxonomyConfirmationRequest(revision, cardId) else null
    }
    override fun toString(): String = "TaxonomyConfirmationRequest(redacted)"
}

internal enum class TaxonomyConfirmationOutcome {
    CONFIRMED, UNCONFIRMED, INVALID_RESPONSE, AUTH_DENIED, RATE_LIMITED,
    TIMED_OUT, UNAVAILABLE, REDIRECT_REJECTED,
}

/** Pure codec only. No transport, identity, authorization, catalog lookup or evidence rendering. */
internal object TaxonomyConfirmationProtocol {
    private const val MAX_BYTES = 512
    // ASCII only. Escapes, nested objects, numbers other than decimal integers and arbitrary text are not in this contract.
    private val item = Regex("\"([a-zA-Z]+)\"[ \\t\\r\\n]*:[ \\t\\r\\n]*(\"[a-z0-9-]+\"|[0-9]+|true|false)")
    private val ws = Regex("[ \\t\\r\\n]*")

    fun encode(request: TaxonomyConfirmationRequest): ByteArray =
        "{\"revision\":${request.revision},\"cardId\":\"${request.cardId}\"}".toByteArray(Charsets.US_ASCII)

    fun decodeRequest(body: ByteArray): TaxonomyConfirmationRequest? {
        val fields = fields(body) ?: return null
        if (fields.keys != setOf("revision", "cardId") || fields["revision"] != "59") return null
        val id = quoted(fields["cardId"]) ?: return null
        return TaxonomyConfirmationRequest.create(59, id)
    }

    fun decodeResponse(
        expected: TaxonomyConfirmationRequest, status: Int, contentType: String?, body: ByteArray,
    ): TaxonomyConfirmationOutcome {
        when (status) {
            401, 403 -> return TaxonomyConfirmationOutcome.AUTH_DENIED
            408, 504 -> return TaxonomyConfirmationOutcome.TIMED_OUT
            429 -> return TaxonomyConfirmationOutcome.RATE_LIMITED
            in 300..399 -> return TaxonomyConfirmationOutcome.REDIRECT_REJECTED
            200, 422 -> Unit
            else -> return TaxonomyConfirmationOutcome.UNAVAILABLE
        }
        if (contentType != "application/json" && contentType != "application/json; charset=utf-8") {
            return TaxonomyConfirmationOutcome.INVALID_RESPONSE
        }
        val fields = fields(body) ?: return TaxonomyConfirmationOutcome.INVALID_RESPONSE
        if (fields.keys != setOf("revision", "ref", "confirmed") ||
            fields["revision"] != expected.revision.toString() ||
            quoted(fields["ref"]) != expected.cardId
        ) return TaxonomyConfirmationOutcome.INVALID_RESPONSE
        return when (fields["confirmed"]) {
            "true" -> if (status == 200) TaxonomyConfirmationOutcome.CONFIRMED else TaxonomyConfirmationOutcome.INVALID_RESPONSE
            "false" -> TaxonomyConfirmationOutcome.UNCONFIRMED
            else -> TaxonomyConfirmationOutcome.INVALID_RESPONSE
        }
    }

    private fun quoted(value: String?): String? =
        value?.takeIf { it.length >= 2 && it.first() == '"' && it.last() == '"' }?.let { it.substring(1, it.length - 1) }

    private fun fields(body: ByteArray): Map<String, String>? {
        if (body.isEmpty() || body.size > MAX_BYTES || body.any { (it.toInt() and 255) !in 0..127 }) return null
        val text = body.toString(Charsets.US_ASCII)
        var at = 0
        fun spaces() { at = ws.matchAt(text, at)?.range?.last?.plus(1) ?: at }
        fun consume(char: Char): Boolean {
            spaces()
            if (at >= text.length || text[at] != char) return false
            at++
            return true
        }
        if (!consume('{')) return null
        val result = linkedMapOf<String, String>()
        do {
            spaces()
            val m = item.matchAt(text, at) ?: return null
            val (key, value) = m.destructured
            if (result.put(key, value) != null || result.size > 3) return null
            at = m.range.last + 1
        } while (consume(','))
        if (!consume('}')) return null
        spaces()
        return result.takeIf { at == text.length }
    }
}
