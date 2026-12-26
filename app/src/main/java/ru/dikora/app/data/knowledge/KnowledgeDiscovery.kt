package ru.dikora.app.data.knowledge

private fun activeDiscoveryEntries(entries: List<KnowledgeEntry>) = unambiguousKnowledgeEntries(entries)
    .filter { !it.article.isArchived && it.article.sourceStatus !in setOf(KnowledgeSourceStatus.WITHDRAWN, KnowledgeSourceStatus.OUTDATED) }

/** Banded optimal string alignment (restricted Damerau–Levenshtein).
 * Returns maxDistance + 1 when outside the accepted distance. UTF-16 semantics are unchanged.
 * Only cells within the maximum possible edit band are evaluated; three rows are reused.
 */
internal fun boundedKnowledgeTypoDistance(
    a: String, b: String, maxDistance: Int, checkCancellation: () -> Unit = {}
): Int {
    require(maxDistance in 0..2 && a.length <= 80 && b.length <= 80)
    checkCancellation()
    val outside = maxDistance + 1
    if (kotlin.math.abs(a.length - b.length) > maxDistance) return outside
    var older = IntArray(b.length + 1) { outside }
    var previous = IntArray(b.length + 1) { if (it <= maxDistance) it else outside }
    var current = IntArray(b.length + 1) { outside }
    for (i in 1..a.length) {
        checkCancellation()
        val first = maxOf(1, i - maxDistance)
        val last = minOf(b.length, i + maxDistance)
        current[0] = if (i <= maxDistance) i else outside
        if (first > 1) current[first - 1] = outside
        if (last < b.length) current[last + 1] = outside
        for (j in first..last) {
            var value = minOf(previous[j] + 1, current[j - 1] + 1,
                previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                value = minOf(value, older[j - 2] + 1)
            }
            current[j] = minOf(value, outside)
        }
        val reuse = older
        older = previous
        previous = current
        current = reuse
    }
    return previous[b.length]
}

/** Sorted top-K unique keys, at most ten candidates. No full candidate pool or final sort. */
internal class KnowledgeSuggestionCandidates(private val limit: Int) {
    init { require(limit in 1..10) }

    private data class Candidate(val display: String, val key: String, val distance: Int)
    private val ranking = compareBy<Candidate> { it.distance }.thenBy { it.key }.thenBy { it.display }
    private val candidates = ArrayList<Candidate>(limit)
    internal val retainedCount: Int get() = candidates.size

    fun offer(display: String, key: String, distance: Int) {
        val candidate = Candidate(display, key, distance)
        val sameKey = candidates.indexOfFirst { it.key == key }
        if (sameKey >= 0) {
            if (ranking.compare(candidate, candidates[sameKey]) >= 0) return
            candidates.removeAt(sameKey)
        }
        val position = candidates.binarySearch(candidate, ranking).let { if (it >= 0) it else -it - 1 }
        if (position == limit) return
        // Discard the tail first so even a replacement never grows the list above the limit.
        if (candidates.size == limit) candidates.removeAt(limit - 1)
        candidates.add(position, candidate)
    }

    fun displays(): List<String> = candidates.map { it.display }
}

/** Offers text-query alternatives, never silently substitutes a query or identifies a species. */
internal fun suggestKnowledgeQueries(entries: List<KnowledgeEntry>, query: String, limit: Int = 3, checkCancellation: () -> Unit = {}): List<String> {
    if (limit <= 0 || query.length > 160) return emptyList()
    val key = normalizeKnowledgeSearchText(query)
    if (key.length !in 4..80) return emptyList()
    val maxDistance = if (key.length < 8) 1 else 2
    val candidates = KnowledgeSuggestionCandidates(limit.coerceAtMost(10))
    for (entry in activeDiscoveryEntries(entries)) {
        checkCancellation()
        for (name in listOfNotNull(entry.article.title, entry.article.scientificName) + entry.article.synonyms) {
            if (name.length > 160) continue
            val normalized = normalizeKnowledgeSearchText(name)
            if (normalized == key) return emptyList()
            if (normalized.length !in 4..80 || kotlin.math.abs(normalized.length - key.length) > maxDistance) continue
            val distance = boundedKnowledgeTypoDistance(key, normalized, maxDistance, checkCancellation)
            if (distance in 1..maxDistance) candidates.offer(name, normalized, distance)
        }
    }
    return candidates.displays()
}

/** Textual topic proximity; not a claim about taxonomic relationships or source accuracy. */
internal fun relatedKnowledgeEntries(current: KnowledgeEntry, entries: List<KnowledgeEntry>, relatedCategories: Set<KnowledgeCategory>, limit: Int = 5): List<KnowledgeEntry> {
    if (limit <= 0) return emptyList()
    fun subjects(article: KnowledgeArticle) = article.subjects.map(::normalizeKnowledgeSearchText).filter { it.isNotBlank() }.toSet()
    fun titleWords(normalizedTitle: String) = normalizedTitle.split(' ').filter { it.length >= 4 }.toSet()
    val article = current.article
    val currentSubjects = subjects(article)
    val currentWords = titleWords(normalizeKnowledgeSearchText(article.title))
    data class Ranked(val entry: KnowledgeEntry, val score: Int, val normalizedTitle: String)
    return activeDiscoveryEntries(entries).asSequence().filter { it.article.id != article.id }.mapNotNull { entry ->
        val candidate = entry.article
        val sharedSubjects = (currentSubjects intersect subjects(candidate)).size
        val sameCategory = candidate.category == article.category
        val linked = candidate.id in article.relatedIds
        if (!linked && !sameCategory && candidate.category !in relatedCategories && sharedSubjects == 0) return@mapNotNull null
        val normalizedTitle = normalizeKnowledgeSearchText(candidate.title)
        val score = (if (linked) 1000 else 0) + sharedSubjects.coerceAtMost(5) * 100 + (if (sameCategory) 30 else 0) +
            (currentWords intersect titleWords(normalizedTitle)).size.coerceAtMost(5) * 8 +
            (article.regions intersect candidate.regions).size.coerceAtMost(5)
        Ranked(entry, score, normalizedTitle)
    }.sortedWith(compareByDescending<Ranked> { it.score }.thenBy { it.normalizedTitle }.thenBy { it.entry.article.id })
        .take(limit.coerceAtMost(50)).map { it.entry }.toList()
}
