package ru.dikora.app.data.knowledge

import ru.dikora.app.data.profile.HomeRegionCatalog

/**
 * Availability of a bundled regional reference, NOT a decision on hunt eligibility.
 * A published or historical notice never proves current permission, even in its date window.
 */
internal enum class RegionalHuntingReferenceState(val label: String) {
    NO_REGION("Регион не выбран"),
    NO_NOTICE("Нет региональных сведений"),
    HAS_NOTICE("Есть региональные сведения · не разрешение на охоту")
}

internal fun regionalHuntingReferenceState(
    articleId: String,
    profileRegionId: String?,
): RegionalHuntingReferenceState {
    val region = HomeRegionCatalog.find(profileRegionId)
        ?: return RegionalHuntingReferenceState.NO_REGION
    // huntingRuleNotices(..., null) means all regions: never pass a null here.
    val hasReference = huntingRuleNotices(articleId, region.id).any {
        it.articleId == articleId && it.regionId == region.id &&
            it.scope.isNotBlank() && it.authority.isNotBlank() &&
            isSafeKnowledgeSource(it.sourceUrl)
    }
    return if (hasReference) RegionalHuntingReferenceState.HAS_NOTICE
        else RegionalHuntingReferenceState.NO_NOTICE
}

/**
 * Stable partition of already-filtered animal search results. Does not remove species,
 * infer from taxonomy/range, evaluate calendar dates as permission, or use other regions.
 */
internal fun prioritizeRegionalHuntingReferences(
    entries: List<KnowledgeEntry>,
    profileRegionId: String?,
    checkCancellation: () -> Unit = {},
): List<KnowledgeEntry> {
    checkCancellation()
    val region = HomeRegionCatalog.find(profileRegionId) ?: return entries
    val documented = mutableListOf<KnowledgeEntry>()
    val remaining = mutableListOf<KnowledgeEntry>()
    for (entry in entries) {
        checkCancellation()
        if (regionalHuntingReferenceState(entry.article.id, region.id) == RegionalHuntingReferenceState.HAS_NOTICE) {
            documented += entry
        } else {
            remaining += entry
        }
    }
    checkCancellation()
    return documented + remaining
}
