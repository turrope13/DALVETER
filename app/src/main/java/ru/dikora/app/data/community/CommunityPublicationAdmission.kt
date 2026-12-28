package ru.dikora.app.data.community

import java.security.PublicKey

internal data class CommunityPublicationConsent(val revision: Long, val epoch: Long, val payloadDigest: String)
internal data class CommunityTextSubmission(val requestId: String, val type: CommunityPostType, val title: String, val body: String, val payloadDigest: String)
internal enum class CommunityModerationState { PENDING, APPROVED, REJECTED, REMOVED }
internal data class CommunityPublicationReceipt(val principal: String, val requestId: String, val payloadDigest: String, val postId: String, val state: CommunityModerationState, val expiresAt: Long, val signature: ByteArray)
internal object CommunityPublicationAdmission {
    fun prepare(draft: CommunityDraft, consent: CommunityPublicationConsent, currentEpoch: Long, requestId: String): CommunityTextSubmission? = null
    fun confirm(draft: CommunityDraft, consent: CommunityPublicationConsent, currentEpoch: Long, submission: CommunityTextSubmission, principal: String, receipt: CommunityPublicationReceipt, pinnedKey: PublicKey, now: Long): Boolean = false
}
