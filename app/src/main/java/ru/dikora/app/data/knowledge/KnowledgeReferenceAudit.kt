package ru.dikora.app.data.knowledge

/** Counts references, not unique IDs. Retired entries remain in personal storage. */
internal data class KnowledgeReferenceAudit(val missing: Long, val ambiguous: Long, val retired: Long, val offlineUnavailable: Long)

internal class KnowledgeReferenceIndex(articles: List<KnowledgeArticle>) {
    private val byId = articles.groupBy { it.id }
    fun inspect(ids: Sequence<String>): KnowledgeReferenceAudit {
        var missing = 0L
        var ambiguous = 0L
        var retired = 0L
        var offlineUnavailable = 0L
        for (id in ids) {
            val candidates = byId[id]
            when {
                id.isBlank() || candidates == null -> missing++
                candidates.size != 1 -> ambiguous++
                else -> {
                    val article = candidates.single()
                    if (article.isArchived || article.sourceStatus == KnowledgeSourceStatus.WITHDRAWN || article.sourceStatus == KnowledgeSourceStatus.OUTDATED) retired++
                    else if (!article.isOfflineAvailable) offlineUnavailable++
                }
            }
        }
        return KnowledgeReferenceAudit(missing, ambiguous, retired, offlineUnavailable)
    }
}
