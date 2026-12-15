package ru.dikora.app.data.knowledge

/** Editorial metadata only; does not establish independent verification or current applicability. */
internal fun hasKnowledgeVerificationMetadata(markedVerified: Boolean, verifiedAt: Long?,
    sourceTitle: String?, safeSource: Boolean, bodyPresent: Boolean, nowMillis: Long): Boolean =
    markedVerified && (verifiedAt ?: 0L) in 1L..nowMillis && !sourceTitle.isNullOrBlank() && safeSource && bodyPresent

/** The caller supplies one row per unambiguous article, not per personal reference. */
internal data class KnowledgeReviewRow(val retired: Boolean, val outdated: Boolean,
    val offlineAvailable: Boolean, val hasVerificationMetadata: Boolean)

internal data class KnowledgeCatalogueOverview(val published: Int, val retired: Int,
    val offlinePublished: Int, val outdated: Int, val withVerificationMetadata: Int,
    val needsReview: Int)

internal fun knowledgeCatalogueOverview(rows: Iterable<KnowledgeReviewRow>): KnowledgeCatalogueOverview {
    var published = 0
    var retired = 0
    var offline = 0
    var outdated = 0
    var metadata = 0
    for (row in rows) {
        if (row.retired) { retired++; continue }
        published++
        if (row.offlineAvailable) offline++
        if (row.outdated) outdated++
        else if (row.hasVerificationMetadata) metadata++
    }
    return KnowledgeCatalogueOverview(published, retired, offline, outdated, metadata, published - metadata)
}
