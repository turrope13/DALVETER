package ru.dikora.app.data.community

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.*
import org.junit.Test

class CommunityPublicationAdmissionTest {
    private val requestId = "1ab6504e-d0c1-4cb0-9518-3df99e531f35"
    private val draft = CommunityDraft(id = "private-draft", title = "Лес", body = "Дорожка среди деревьев", type = CommunityPostType.USEFUL_NOTE, outingId = "private-outing", mapPlaceId = "private-map", region = "private-region", status = CommunityDraftStatus.READY_FOR_PUBLICATION, visibility = CommunityVisibility.PREPARED, createdAt = 1234L, happenedAt = 1234L, updatedAt = 1234L)
    private fun framed(vararg values: String): ByteArray = ByteArrayOutputStream().also { out -> DataOutputStream(out).use { d -> values.forEach { v -> val b = v.toByteArray(Charsets.UTF_8); d.writeInt(b.size); d.write(b) } } }.toByteArray()
    private fun digest(d: CommunityDraft): String = MessageDigest.getInstance("SHA-256").digest(framed("DALVETER_COMMUNITY_TEXT_V1", d.type.name, d.title, d.body)).joinToString("") { "%02x".format(it) }
    private fun consent(d: CommunityDraft = draft) = CommunityPublicationConsent(d.updatedAt, 8L, digest(d))
    private fun valid() = CommunityTextSubmission(requestId, draft.type, draft.title, draft.body, digest(draft))
    private fun keyPair() = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
    private fun signed(key: java.security.PrivateKey, request: CommunityTextSubmission = valid(), principal: String = "account-1", state: CommunityModerationState = CommunityModerationState.APPROVED, expires: Long = 1100L): CommunityPublicationReceipt {
        val row = CommunityPublicationReceipt(principal, request.requestId, request.payloadDigest, "post-1", state, expires, byteArrayOf())
        val sig = Signature.getInstance("SHA256withECDSA").apply { initSign(key); update(framed("DALVETER_COMMUNITY_RECEIPT_V1", row.principal, row.requestId, row.payloadDigest, row.postId, row.state.name, row.expiresAt.toString())) }.sign()
        return row.copy(signature = sig)
    }
    @Test fun preparedTextOnlyEmitsExactExplicitPayload() {
        assertEquals(valid(), CommunityPublicationAdmission.prepare(draft, consent(), 8L, requestId))
    }
    @Test fun privateStaleRevokedAndChangedTextCannotSubmit() {
        assertNull(CommunityPublicationAdmission.prepare(draft.copy(status = CommunityDraftStatus.DRAFT, visibility = CommunityVisibility.PERSONAL), consent(), 8L, requestId))
        assertNull(CommunityPublicationAdmission.prepare(draft.copy(updatedAt = 1235L), consent(), 8L, requestId))
        assertNull(CommunityPublicationAdmission.prepare(draft, consent(), 9L, requestId))
        assertNull(CommunityPublicationAdmission.prepare(draft.copy(body = "Другой текст"), consent(), 8L, requestId))
        assertNull(CommunityPublicationAdmission.prepare(draft, consent(), 8L, draft.id))
    }
    @Test fun photosSensitiveTextAndOversizeFailClosed() {
        val rows = listOf(draft.copy(photoFileNames = listOf("sample.img"), photoPrivacyConfirmed = true), draft.copy(body = "https://example.invalid"), draft.copy(body = "55.7558, 37.6176", coordinateDisclosureConfirmed = true), draft.copy(body = "а".repeat(12001)))
        rows.forEach { assertNull(CommunityPublicationAdmission.prepare(it, consent(it), 8L, requestId)) }
    }
    @Test fun onlyExactSignedApprovedReceiptCanClaimPublic() {
        val pair = keyPair()
        assertTrue(CommunityPublicationAdmission.confirm(draft, consent(), 8L, valid(), "account-1", signed(pair.private), pair.public, 1000L))
    }
    @Test fun wrongKeyPrincipalDigestRequestStateAndExpiryNeverPublic() {
        val pair = keyPair(); val other = keyPair()
        val rejects = listOf(signed(other.private), signed(pair.private, principal = "account-2"), signed(pair.private, request = valid().copy(payloadDigest = "0".repeat(64))), signed(pair.private, request = valid().copy(requestId = "9ab6504e-d0c1-4cb0-9518-3df99e531f35")), signed(pair.private, state = CommunityModerationState.PENDING), signed(pair.private, expires = 999L))
        rejects.forEach { assertFalse(CommunityPublicationAdmission.confirm(draft, consent(), 8L, valid(), "account-1", it, pair.public, 1000L)) }
    }
    @Test fun revokedOrEditedAfterDispatchCannotCommitReceipt() {
        val pair = keyPair(); val receipt = signed(pair.private)
        assertFalse(CommunityPublicationAdmission.confirm(draft, consent(), 9L, valid(), "account-1", receipt, pair.public, 1000L))
        assertFalse(CommunityPublicationAdmission.confirm(draft.copy(body = "Изменено"), consent(), 8L, valid(), "account-1", receipt, pair.public, 1000L))
    }

    @Test fun receiptTimeRequiresExclusiveExpiryAndBoundedLifetime() {
        val pair = keyPair()
        fun confirm(expires: Long, now: Long) = CommunityPublicationAdmission.confirm(
            draft, consent(), 8L, valid(), "account-1", signed(pair.private, expires = expires), pair.public, now)
        assertTrue(confirm(1001L, 1000L))
        assertTrue(confirm(1300L, 1000L))
        assertFalse(confirm(1000L, 1000L))
        assertFalse(confirm(1301L, 1000L))
        assertFalse(confirm(100L, -1L))
        assertFalse(confirm(Long.MAX_VALUE, 1000L))
    }

    @Test fun nonP256KeysMalformedAndTamperedReceiptsNeverConfirm() {
        val pair = keyPair()
        val p384 = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp384r1")) }.generateKeyPair()
        val receipt = signed(pair.private)
        assertFalse(CommunityPublicationAdmission.confirm(draft, consent(), 8L, valid(), "account-1", signed(p384.private), p384.public, 1000L))
        assertFalse(CommunityPublicationAdmission.confirm(draft, consent(), 8L, valid(), "account-1", receipt, p384.public, 1000L))
        listOf(receipt.copy(signature = byteArrayOf()), receipt.copy(signature = ByteArray(72) { 0x7f }),
            receipt.copy(signature = ByteArray(81)), receipt.copy(postId = "post-2")).forEach {
            assertFalse(CommunityPublicationAdmission.confirm(draft, consent(), 8L, valid(), "account-1", it, pair.public, 1000L))
        }
    }

    @Test fun onlyCanonicalUuidV4DistinctFromLocalDraftAccepted() {
        val invalid = listOf(requestId.uppercase(java.util.Locale.ROOT), "1ab6504e-d0c1-1cb0-9518-3df99e531f35",
            "1ab6504e-d0c1-4cb0-7518-3df99e531f35", "1ab6504e-d0c1-4cb0-9518-3df99e531f3", " " + requestId)
        invalid.forEach { assertNull(CommunityPublicationAdmission.prepare(draft, consent(), 8L, it)) }
        val sameId = draft.copy(id = requestId)
        assertNull(CommunityPublicationAdmission.prepare(sameId, consent(sameId), 8L, requestId))
        assertNotNull(CommunityPublicationAdmission.prepare(draft, consent(), 8L, requestId))
    }

    @Test fun photoOnlyLegacyServerIdAndZeroEpochOrRevisionCannotSubmit() {
        val rows = listOf(draft.copy(type = CommunityPostType.PHOTO_STORY), draft.copy(serverPostId = "legacy-post"),
            draft.copy(updatedAt = 0L))
        rows.forEach { assertNull(CommunityPublicationAdmission.prepare(it, consent(it), 8L, requestId)) }
        assertNull(CommunityPublicationAdmission.prepare(draft, consent().copy(epoch = 0L), 0L, requestId))
        assertNull(CommunityPublicationAdmission.prepare(draft, consent().copy(epoch = -1L), -1L, requestId))
    }

    @Test fun invalidUnicodeControlsAndFormatCannotSubmit() {
        val invalid = listOf("Text\uD800", "Text\uDC00", "Text\u0000", "Text\u001B", "Text\u202E", "Text\u200B")
        invalid.forEach { text ->
            val bad = draft.copy(body = text)
            assertNull(CommunityPublicationAdmission.prepare(bad, consent(bad), 8L, requestId))
        }
        val allowed = draft.copy(body = "First line\nSecond line\t\uD83C\uDF33")
        assertNotNull(CommunityPublicationAdmission.prepare(allowed, consent(allowed), 8L, requestId))
    }

    @Test fun publicationPayloadAndReceiptToStringAreRedacted() {
        val row = valid()
        val receipt = signed(keyPair().private)
        assertEquals("CommunityTextSubmission(redacted)", row.toString())
        assertEquals("CommunityPublicationReceipt(redacted)", receipt.toString())
    }

    @Test fun exactNodeCoreSignedReceiptVerifiesOnAndroidJvmContract() {
        // Generated by separate-file Node 24.24.0 synthetic core, no private key persisted.
        val expected = "6cb2715c2f975fa9a07f85e4fc938676d8bafc7fa834798be7aade07ae03e4fa"
        assertEquals(expected, digest(draft))
        val encoded = java.util.Base64.getDecoder().decode("MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEevFz6jDEovj+yj2p3vVFvEB+JFlW40FCWz4fjauzumoSgecD1UZWpWi3TZHWDHIwRN9az5kw8bDyy8X02H6+Jw==")
        val key = java.security.KeyFactory.getInstance("EC").generatePublic(java.security.spec.X509EncodedKeySpec(encoded))
        val proof = java.util.Base64.getDecoder().decode("MEYCIQC18+UN1JfgfJ72TkrobsFvP/kCwhe33zUOcr9cbnT3HwIhANTDMAzWnJtakCNp6N7sfg5M2aCIA43Al1ttZFdisxia")
        val row = CommunityPublicationReceipt("account-1", requestId, expected, "ca4e8131-2623-4c10-b7f7-c5dc90008bee", CommunityModerationState.APPROVED, 1120L, proof)
        assertTrue(CommunityPublicationAdmission.confirm(draft, consent(), 8L, valid(), "account-1", row, key, 1000L))
        assertFalse(CommunityPublicationAdmission.confirm(draft, consent(), 8L, valid(), "account-1", row.copy(postId = "tampered"), key, 1000L))
        assertFalse(CommunityPublicationAdmission.confirm(draft, consent(), 8L, valid(), "account-1", row, key, 1120L))
        println("COMMUNITY_NODE_JVM_RECEIPT_OK signedNode1 androidJvmVerify1 tamperDenied1 expiredDenied1 synthetic1")
    }
}
