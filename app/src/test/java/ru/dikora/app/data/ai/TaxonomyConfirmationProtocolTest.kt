package ru.dikora.app.data.ai

import org.junit.Assert.*
import org.junit.Test

class TaxonomyConfirmationProtocolTest {
    private val request = checkNotNull(TaxonomyConfirmationRequest.create(59, "synthetic-birch"))
    private fun bytes(s: String) = s.toByteArray(Charsets.UTF_8)
    private fun response(s: String, status: Int = 200, type: String? = "application/json") =
        TaxonomyConfirmationProtocol.decodeResponse(request, status, type, bytes(s))
    private fun valid(confirmed: Boolean = true) =
        """{"revision":59,"ref":"synthetic-birch","confirmed":$confirmed}"""

    @Test fun canonicalRequestOnlyCarriesPublicRevisionAndId() {
        assertEquals("""{"revision":59,"cardId":"synthetic-birch"}""", TaxonomyConfirmationProtocol.encode(request).toString(Charsets.US_ASCII))
        val decoded = checkNotNull(TaxonomyConfirmationProtocol.decodeRequest(bytes("""{ "cardId" : "synthetic-birch", "revision" : 59 }""")))
        assertEquals(59, decoded.revision)
        assertEquals(request.cardId, decoded.cardId)
    }

    @Test fun invalidRequestValuesAreRejected() {
        for (rev in listOf(0, 58, 60, Int.MAX_VALUE)) assertNull(TaxonomyConfirmationRequest.create(rev, "synthetic-birch"))
        for (id in listOf("", "synthetic birch", "Synthetic-birch", "synthetic--birch", "-birch", "birch-", "a".repeat(97), "берёза", "birch\n", "a\u0000b"))
            assertNull(TaxonomyConfirmationRequest.create(59, id))
        assertNotNull(TaxonomyConfirmationRequest.create(59, "a".repeat(96)))
    }

    @Test fun malformedOrAdditionalRequestFieldsAreRejected() {
        for (bad in listOf(
            """{"revision":59,"cardId":"synthetic-birch","question":"anything"}""",
            """{"revision":59,"revision":59,"cardId":"synthetic-birch"}""",
            """{"revision":59,"cardId":"synthetic-birch","cardId":"synthetic-birch"}""",
            """{"revision":059,"cardId":"synthetic-birch"}""",
            """{"revision":"59","cardId":"synthetic-birch"}""",
            """{"revision":59,"cardId":"synthetic-birch",}""",
            """{"revision":59,"cardId":"synthetic-birch"}{}""",
            """{"revision":59,"cardId":"synthetic-b\u0069rch"}""",
            """{"revision":59,"cardId":["synthetic-birch"]}""",
            """{"revision":59}""",
            "{}",
        )) assertNull(TaxonomyConfirmationProtocol.decodeRequest(bytes(bad)))
        assertNull(TaxonomyConfirmationProtocol.decodeRequest(ByteArray(513) { 32 }))
    }

    @Test fun exactConfirmationIsOnlyTheMatchingBoolean() {
        assertEquals(TaxonomyConfirmationOutcome.CONFIRMED, response(valid()))
        assertEquals(TaxonomyConfirmationOutcome.CONFIRMED, response("""{ "confirmed":true, "ref":"synthetic-birch", "revision":59 }""", type = "application/json; charset=utf-8"))
        assertEquals(TaxonomyConfirmationOutcome.UNCONFIRMED, response(valid(false)))
        assertEquals(TaxonomyConfirmationOutcome.UNCONFIRMED, response(valid(false), 422))
    }

    @Test fun wrongIdentityOrSchemaCannotConfirm() {
        for (bad in listOf(
            """{"revision":60,"ref":"synthetic-birch","confirmed":true}""",
            """{"revision":59,"ref":"synthetic-fir","confirmed":true}""",
            """{"revision":59,"ref":"synthetic-birch","confirmed":true,"answer":"untrusted"}""",
            """{"revision":59,"ref":"synthetic-birch","confirmed":true,"confirmed":false}""",
            """{"revision":59,"revision":59,"ref":"synthetic-birch","confirmed":true}""",
            """{"revision":59,"ref":"synthetic-birch","ref":"synthetic-birch","confirmed":true}""",
            """{"revision":59,"ref":"synthetic-birch","confirmed":"true"}""",
            """{"revision":59,"ref":"synthetic-birch"}""",
            """{"revision":59,"ref":"synthetic-birch","confirmed":true,}""",
            """{"revision":59,"ref":"synthetic-birch","confirmed":true}{}""",
            """{"revision":59,"ref":"synthetic-b\u0069rch","confirmed":true}""",
        )) assertEquals(TaxonomyConfirmationOutcome.INVALID_RESPONSE, response(bad))
        assertEquals(TaxonomyConfirmationOutcome.INVALID_RESPONSE, response(valid(), 422))
    }

    @Test fun malformedBytesAndMediaTypeCannotConfirm() {
        assertEquals(TaxonomyConfirmationOutcome.INVALID_RESPONSE, response(valid() + " ".repeat(512)))
        assertEquals(TaxonomyConfirmationOutcome.INVALID_RESPONSE, response(valid(), type = "text/plain"))
        assertEquals(TaxonomyConfirmationOutcome.INVALID_RESPONSE, response(valid(), type = null))
        assertEquals(TaxonomyConfirmationOutcome.INVALID_RESPONSE,
            TaxonomyConfirmationProtocol.decodeResponse(request, 200, "application/json", byteArrayOf(0xc0.toByte(), 0xaf.toByte())))
        assertEquals(TaxonomyConfirmationOutcome.INVALID_RESPONSE, response(valid() + "\u0000"))
    }

    @Test fun transportStatusesRemainDistinctWithoutReadingBody() {
        val mappings = mapOf(401 to TaxonomyConfirmationOutcome.AUTH_DENIED, 403 to TaxonomyConfirmationOutcome.AUTH_DENIED,
            408 to TaxonomyConfirmationOutcome.TIMED_OUT, 504 to TaxonomyConfirmationOutcome.TIMED_OUT,
            429 to TaxonomyConfirmationOutcome.RATE_LIMITED, 302 to TaxonomyConfirmationOutcome.REDIRECT_REJECTED,
            503 to TaxonomyConfirmationOutcome.UNAVAILABLE, 404 to TaxonomyConfirmationOutcome.UNAVAILABLE)
        for ((status, expected) in mappings) assertEquals(expected, response(valid(), status))
    }
}
