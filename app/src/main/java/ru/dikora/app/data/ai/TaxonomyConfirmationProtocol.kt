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
    fun encode(request: TaxonomyConfirmationRequest): ByteArray = byteArrayOf()
    fun decodeRequest(body: ByteArray): TaxonomyConfirmationRequest? = null
    fun decodeResponse(
        expected: TaxonomyConfirmationRequest, status: Int, contentType: String?, body: ByteArray,
    ): TaxonomyConfirmationOutcome = TaxonomyConfirmationOutcome.INVALID_RESPONSE
}
