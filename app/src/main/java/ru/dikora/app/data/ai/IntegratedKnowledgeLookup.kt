package ru.dikora.app.data.ai

import dalveter.ai.engine.RussianTerms
import dalveter.intelligence.Article
import dalveter.intelligence.LocalIndex

/** Conservative morphology fallback, never an independent verification or generated answer.
 * Only eligible local article records can be returned. No source/status metadata participates.
 * Existing direct hits remain authoritative; the fallback is deliberately bounded. */
internal object IntegratedKnowledgeLookup {
    private const val MAX_ARTICLES = 2000
    private const val MAX_BODY = 4096
    private const val MAX_METADATA = 1024
    fun search(query: String, records: List<AiLocalRecord>, limit: Int = 4): List<AiLocalRecord> {
        require(limit in 1..16)
        if (query.length > 4096) return emptyList()
        val terms = RussianTerms.tokens(query).distinct()
        if (terms.isEmpty() || terms.size > 12 || terms.any { it.length < 4 }) return emptyList()
        val stems = terms.map(RussianTerms::stem).toSet()
        val eligible = AiKnowledgeEvidence.eligible(records).filter {
            it.module == AiModule.KNOWLEDGE && it.kind == "article" && it.title.isNotBlank() && it.body.isNotBlank()
        }
        if (eligible.size > MAX_ARTICLES) return emptyList()
        val candidates = eligible.mapNotNull { row ->
            val title = row.title.take(500)
            val body = row.body.take(MAX_BODY)
            val metadata = AiKnowledgeEvidence.topicalMetadata(row).values.joinToString(" ").take(MAX_METADATA)
            val words = RussianTerms.tokens("$title $body $metadata").mapTo(hashSetOf(), RussianTerms::stem)
            if (!words.containsAll(stems)) null else Article(row.id, title, body, setOf(metadata))
        }
        if (candidates.isEmpty()) return emptyList()
        val byId = eligible.associateBy { it.id }
        return LocalIndex(candidates).search(terms.joinToString(" "), limit).mapNotNull { byId[it.article.id] }
    }
}
