package ru.dikora.app.data.knowledge

import kotlin.math.abs

data class KnowledgeCandidate(
    val entry: KnowledgeEntry,
    val matchedTraits: List<String>,
    val unconfirmedTraits: List<String>,
    val regionRecorded: Boolean
) {
    val matchConfidencePercent: Int
        get() {
            val total = matchedTraits.size + unconfirmedTraits.size
            return if (total <= 0) 0 else (matchedTraits.size * 100) / total
        }
}

private fun stemTokenMatch(fieldToken: String, queryToken: String): Boolean {
    if (fieldToken == queryToken) return true
    if (queryToken.length < 5 || fieldToken.length < 5) return false
    if (abs(fieldToken.length - queryToken.length) > 3) return false
    val minLen = minOf(fieldToken.length, queryToken.length)
    // Short adjective stems need an explicit ending pair, not a broad prefix match.
    if (minLen == 5 && queryToken.take(3) == fieldToken.take(3) &&
        queryToken.drop(3) in setOf("ый", "ий", "ой") &&
        fieldToken.drop(3) in setOf("ым", "им", "ого", "его", "ому", "ему")
    ) return true
    val prefixLen = maxOf(5, minLen - 2)
    return fieldToken.regionMatches(0, queryToken, 0, prefixLen)
}

private fun matchesFieldByStem(fieldTokens: List<String>, queryTokens: List<String>): Boolean {
    if (queryTokens.isEmpty() || fieldTokens.size < queryTokens.size) return false
    if (queryTokens.all { it.length < 5 }) return false
    val limit = fieldTokens.size - queryTokens.size
    for (start in 0..limit) {
        var allMatch = true
        for (offset in queryTokens.indices) {
            if (!stemTokenMatch(fieldTokens[start + offset], queryTokens[offset])) {
                allMatch = false
                break
            }
        }
        if (allMatch) return true
    }
    return false
}

fun identifyKnowledgeCandidates(
    entries: List<KnowledgeEntry>,
    observations: String,
    category: KnowledgeCategory?,
    region: KnowledgeRegion?,
    checkCancellation: () -> Unit = {}
): List<KnowledgeCandidate> {
    // Compare complete lexical tokens, not substrings (e.g. «сом» inside «сомнение»).
    checkCancellation()
    if (observations.length > 240) return emptyList()
    fun normalize(text: String) = normalizeKnowledgeSearchText(text)
    val traits = observations.split(',', ';', '\n').asSequence().map(String::trim)
        .map { it to normalize(it) }.filter { it.second.isNotEmpty() }
        .distinctBy { it.second }.take(12)
        .map { (raw, normalized) -> Triple(raw, " $normalized ", normalized.split(' ').filter(String::isNotBlank)) }
        .toList()
    if (traits.isEmpty()) return emptyList()
    val candidateOrdering = compareByDescending<KnowledgeCandidate> { it.matchedTraits.size }
        .thenByDescending { it.regionRecorded }.thenBy { it.entry.article.id }
    // Reject conflicting records rather than presenting ambiguous species identities.
    val unique = entries.asSequence().onEach { checkCancellation() }.distinct()
        .groupBy { it.article.id }.values.asSequence().mapNotNull { it.singleOrNull() }
    // Keep only the best 30 candidates rather than sorting and retaining all matches.
    val best = java.util.PriorityQueue<KnowledgeCandidate>(31, candidateOrdering.reversed())
    unique
        .onEach { checkCancellation() }
        .filter { it.article.id.isNotBlank() && it.article.id == it.personal.articleId }
        .filter { !it.article.isArchived && it.article.sourceStatus !in setOf(
            KnowledgeSourceStatus.WITHDRAWN, KnowledgeSourceStatus.OUTDATED) }
        .filter { it.article.category.materialType() == KnowledgeMaterialType.SPECIES_PROFILE }
        .filter { category == null || it.article.category == category }
        .mapNotNull { entry ->
            val article = entry.article
            val normalizedFields = listOf(article.summary, article.body, article.seasonalNotes).map { normalize(it) }
            val paddedFields = normalizedFields.map { " $it " }
            val tokenizedFields = normalizedFields.map { it.split(' ').filter(String::isNotBlank) }
            val (matches, unknown) = traits.partition { (_, phrase, queryTokens) ->
                paddedFields.any { phrase in it } ||
                    tokenizedFields.any { tokens -> matchesFieldByStem(tokens, queryTokens) }
            }
            if (matches.isEmpty()) null else KnowledgeCandidate(
                entry,
                matches.map { it.first },
                unknown.map { it.first },
                region != null && region in article.regions
            )
        }
        .forEach { candidate ->
            checkCancellation()
            if (best.size < 30) best.add(candidate)
            else if (candidateOrdering.compare(candidate, best.peek()) < 0) {
                best.poll()
                best.add(candidate)
            }
        }
    checkCancellation()
    return best.sortedWith(candidateOrdering)
}
