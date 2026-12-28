package ru.dikora.app.data.community

import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CommunityPublicationWireTest {
    private val requestId = "1ab6504e-d0c1-4cb0-9518-3df99e531f35"
    private val principal = "account-1"
    private val author = key("MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEq5Mwk6MwfhIiToxVBFnOVn/aJaHudLKBR+2ThQR/ioNnAd1I/rSUjQ7mZ0wlajLQrhrJfAJQ3pXcB4qe4pkVAg==")
    private val pin = key("MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEkOY0dd2DCdwJwaGIHSLbbOshDoLcAcCXBqrxv1MD2kTEY7ud0wtXi+3vSUlMG4q07aPOFZi81p5tdt9lrgu82Q==")
    private val draft = CommunityDraft(id = "private-draft", title = "Лес", body = "Дорожка среди деревьев",
        type = CommunityPostType.USEFUL_NOTE, outingId = "private-outing", mapPlaceId = "private-map", region = "private-region",
        status = CommunityDraftStatus.READY_FOR_PUBLICATION, visibility = CommunityVisibility.PREPARED,
        createdAt = 1234L, happenedAt = 1234L, updatedAt = 1234L)
    private val consent = CommunityPublicationConsent(1234L, 8L, "6cb2715c2f975fa9a07f85e4fc938676d8bafc7fa834798be7aade07ae03e4fa")
    private val ctx = CommunityWireContext(draft, consent, 8L)

    private data class Vector(val offerId: String, val offer: String, val grant: String, val submit: String,
        val receipt: String, val offerProof: String, val submitProof: String)

    // Actual public keys and request/response bytes from the disposable Node24 loopback/SQLite
    // service; private keys were generated only in memory and discarded. No address or network here.
    private val pending = Vector(
        "9ab6504e-d0c1-4cb0-9518-3df99e531f35",
        """{"principal":"account-1","requestId":"1ab6504e-d0c1-4cb0-9518-3df99e531f35","offerId":"9ab6504e-d0c1-4cb0-9518-3df99e531f35","time":1000,"proof":"MEYCIQCU9y9SKm+QGRV3vNVaT53mEQZt8Jg6/IESUiXVmJ+VqAIhAIqZ/FjpUkzWZ8mhGdIHf/mitZejMv+KHcQZCh73F3IS"}""",
        """{"ok":true,"nonce":"4a873a2e7b135fdc0b7bc02e4587b830","expiresAt":1030}""",
        """{"principal":"account-1","requestId":"1ab6504e-d0c1-4cb0-9518-3df99e531f35","offerId":"9ab6504e-d0c1-4cb0-9518-3df99e531f35","nonce":"4a873a2e7b135fdc0b7bc02e4587b830","consent":true,"type":"USEFUL_NOTE","title":"Лес","body":"Дорожка среди деревьев","proof":"MEQCIFhzONDtUoawTyIvTLwYHWh0X82xHMozQbHogB8u0DK6AiA9Eq00dyK3dpTMdbi/nT/vFtm8hwKqROGn79P278mEQQ=="}""",
        """{"ok":true,"receipt":{"principal":"account-1","requestId":"1ab6504e-d0c1-4cb0-9518-3df99e531f35","payloadDigest":"6cb2715c2f975fa9a07f85e4fc938676d8bafc7fa834798be7aade07ae03e4fa","postId":"96eebc6f-32c3-493a-ac09-e9787a148e51","state":"PENDING","expiresAt":1120,"signature":"MEYCIQDfauvnZr8xgVvhuYfLNmGOTMDtHND3UJzo3A+rs0p0KQIhANlQ91Hsz5rgqde0fT9LSCMeYbYUW8Cu0nnuw2Tr248a"}}""",
        "MEYCIQCU9y9SKm+QGRV3vNVaT53mEQZt8Jg6/IESUiXVmJ+VqAIhAIqZ/FjpUkzWZ8mhGdIHf/mitZejMv+KHcQZCh73F3IS",
        "MEQCIFhzONDtUoawTyIvTLwYHWh0X82xHMozQbHogB8u0DK6AiA9Eq00dyK3dpTMdbi/nT/vFtm8hwKqROGn79P278mEQQ=="
    )
    private val approved = Vector(
        "8ab6504e-d0c1-4cb0-9518-3df99e531f35",
        """{"principal":"account-1","requestId":"1ab6504e-d0c1-4cb0-9518-3df99e531f35","offerId":"8ab6504e-d0c1-4cb0-9518-3df99e531f35","time":1000,"proof":"MEYCIQC4kolS3enbf1DezjHhLT5i7yLHxAyWdGdyN2RcEamcHgIhANmIzj0O09cR3Fno6+wCIItKBBTijVqITAXlLqRP4dj5"}""",
        """{"ok":true,"nonce":"9b7bd07acee756bb5eb3df2abb7c5448","expiresAt":1030}""",
        """{"principal":"account-1","requestId":"1ab6504e-d0c1-4cb0-9518-3df99e531f35","offerId":"8ab6504e-d0c1-4cb0-9518-3df99e531f35","nonce":"9b7bd07acee756bb5eb3df2abb7c5448","consent":true,"type":"USEFUL_NOTE","title":"Лес","body":"Дорожка среди деревьев","proof":"MEQCIGFaEWPoK5CS+CaZ+tEGqganDhXXykjIdWdRJd5q8Ih4AiA5ykvm4UNzqT+9KG+/tbLVkRJzgtt9dU3e3lQ9lAdt6Q=="}""",
        """{"ok":true,"receipt":{"principal":"account-1","requestId":"1ab6504e-d0c1-4cb0-9518-3df99e531f35","payloadDigest":"6cb2715c2f975fa9a07f85e4fc938676d8bafc7fa834798be7aade07ae03e4fa","postId":"96eebc6f-32c3-493a-ac09-e9787a148e51","state":"APPROVED","expiresAt":1120,"signature":"MEUCIA9qNydbXt5d6Km7jDEICpTz0zI6YBjewiZo7u4Aj2srAiEAp48cwkk9teAF9kvKA+sAzMlrlPhmJJkYAC6Kxr31iJQ="}}""",
        "MEYCIQC4kolS3enbf1DezjHhLT5i7yLHxAyWdGdyN2RcEamcHgIhANmIzj0O09cR3Fno6+wCIItKBBTijVqITAXlLqRP4dj5",
        "MEQCIGFaEWPoK5CS+CaZ+tEGqganDhXXykjIdWdRJd5q8Ih4AiA5ykvm4UNzqT+9KG+/tbLVkRJzgtt9dU3e3lQ9lAdt6Q=="
    )
    private fun key(value: String): PublicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(value)))

    private class Calls { var signs = 0; var posts = 0 }

    private fun run(v: Vector, calls: Calls, current: () -> CommunityWireContext? = { ctx }, clock: () -> Long = { 1000L },
        trusted: PublicKey = pin, beforeSign: (Int) -> Unit = {}, reply: (Int, String) -> CommunityWireReply = { _, value -> response(value) }): CommunityWireOutcome =
        CommunityPublicationWire.submitOnce(principal, requestId, v.offerId, trusted, current, clock,
            signer = { bytes ->
                calls.signs++
                beforeSign(calls.signs)
                val proof = Base64.getDecoder().decode(if (calls.signs == 1) v.offerProof else v.submitProof)
                assertTrue(Signature.getInstance("SHA256withECDSA").run { initVerify(author); update(bytes); verify(proof) })
                proof
            }, exchange = CommunityWireExchange { route, bytes ->
                calls.posts++
                if (calls.posts == 1) {
                    assertEquals("/v1/community/offer", route)
                    assertArrayEquals(v.offer.toByteArray(Charsets.UTF_8), bytes)
                    reply(1, v.grant)
                } else {
                    assertEquals("/v1/community/submit", route)
                    assertArrayEquals(v.submit.toByteArray(Charsets.UTF_8), bytes)
                    reply(2, v.receipt)
                }
            })

    private fun response(value: String) = CommunityWireReply(200, value.toByteArray(Charsets.UTF_8))

    @Test fun exactNodeLoopbackPendingAndApprovedVectorsVerify() {
        val first = Calls()
        val p = run(pending, first) as CommunityWireOutcome.Accepted
        assertEquals(CommunityModerationState.PENDING, p.receipt.state)
        assertEquals(2, first.posts)
        assertEquals(2, first.signs)
        val second = Calls()
        val a = run(approved, second) as CommunityWireOutcome.Accepted
        assertEquals(CommunityModerationState.APPROVED, a.receipt.state)
        assertEquals(p.receipt.postId, a.receipt.postId)
        assertEquals(1120L, a.receipt.expiresAt)
        assertEquals(2, second.posts)
        assertEquals(2, second.signs)
    }

    @Test fun badOfferRawEncodingExpiryAndBoundsNeverSubmit() {
        val bad = listOf(pending.grant + " ", pending.grant.replace("1030", "1000"),
            pending.grant.replace("1030", "1031"), pending.grant.replace("1030", "1030.0"),
            pending.grant.dropLast(1) + ",\"ok\":true}", pending.grant.replace("4a873a2e", "4A873a2e"))
        for (row in bad.map(::response) + listOf(CommunityWireReply(200, ByteArray(4097)), CommunityWireReply(200, byteArrayOf(0xff.toByte())))) {
            val calls = Calls()
            assertEquals(CommunityWireOutcome.Invalid, run(pending, calls, reply = { _, _ -> row }))
            assertEquals(1, calls.posts)
            assertEquals(1, calls.signs)
        }
    }

    @Test fun badReceiptRawEncodingFieldsProofAndPinNeverApprove() {
        val bad = listOf(approved.receipt + " ", approved.receipt.replace("1120", "1121"),
            approved.receipt.replace("1120", "1000"), approved.receipt.replace("APPROVED", "PENDING"),
            approved.receipt.replace("account-1", "account-2"),
            approved.receipt.replace(consent.payloadDigest, "0".repeat(64)),
            approved.receipt.replace("signature\":\"", "signature\":\"A"))
        for (row in bad.map(::response) + listOf(CommunityWireReply(200, ByteArray(4097)))) {
            val calls = Calls()
            assertEquals(CommunityWireOutcome.Invalid, run(approved, calls, reply = { phase, value -> if (phase == 2) row else response(value) }))
            assertEquals(2, calls.posts)
        }
        assertEquals(CommunityWireOutcome.Invalid, run(approved, Calls(), trusted = author))
    }

    @Test fun revokedConsentAfterOfferOrSubmitNeverReturnsAcceptance() {
        for (revokeAt in 1..2) {
            var active: CommunityWireContext? = ctx
            val calls = Calls()
            val out = run(approved, calls, current = { active }, reply = { phase, value ->
                if (phase == revokeAt) active = null
                response(value)
            })
            assertEquals(CommunityWireOutcome.Denied, out)
            assertEquals(revokeAt, calls.posts)
        }
    }

    @Test fun expiryAtSubmitAndPrivateDraftNeverReachTransport() {
        var time = 1000L
        val calls = Calls()
        assertEquals(CommunityWireOutcome.Denied, run(pending, calls, clock = { time }, beforeSign = { if (it == 2) time = 1030L }))
        assertEquals(1, calls.posts)
        for (row in listOf(
            CommunityWireContext(draft.copy(status = CommunityDraftStatus.DRAFT), consent, 8L),
            CommunityWireContext(draft.copy(body = "https://example.invalid"), consent, 8L),
            CommunityWireContext(draft.copy(photoFileNames = listOf("private.img")), consent, 8L),
            CommunityWireContext(draft, consent, 9L))) {
            val none = Calls()
            assertEquals(CommunityWireOutcome.Denied, run(pending, none, current = { row }))
            assertEquals(0, none.posts)
            assertEquals(0, none.signs)
        }
    }

    @Test fun transportFailuresAreBoundedAndNeverRetry() {
        for ((code, expected) in listOf(403 to CommunityWireOutcome.Denied, 429 to CommunityWireOutcome.Busy, 503 to CommunityWireOutcome.Unavailable)) {
            val calls = Calls()
            assertEquals(expected, run(pending, calls, reply = { _, _ -> CommunityWireReply(code, byteArrayOf()) }))
            assertEquals(1, calls.posts)
        }
    }
}
