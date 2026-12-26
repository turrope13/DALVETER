package ru.dikora.app.data.knowledge

/**
 * Stage 5: Sub-10ms in-memory inverted token & prefix search index for the DALVETER Encyclopedia.
 * Scales smoothly to 1,000+ offline articles without scanning full article bodies on every keystroke.
 */
data class KnowledgeIndexStats(
    val articleCount: Int,
    val uniqueTokenCount: Int,
    val prefixBucketCount: Int
)

class KnowledgeFastSearchIndex(entries: List<KnowledgeEntry>) {

    private val indexedEntries: List<KnowledgeEntry> = entries.filter { !it.article.isArchived }
    private val normalizedTitles: Array<String> = Array(indexedEntries.size) {
        normalizeKnowledgeSearchText(indexedEntries[it].article.title)
    }
    private val normalizedScientific: Array<String> = Array(indexedEntries.size) {
        normalizeKnowledgeSearchText(indexedEntries[it].article.scientificName.orEmpty())
    }
    private val tokenToIndices: Map<String, IntArray>
    private val prefixToIndices: Map<String, IntArray>

    init {
        val tokenMap = HashMap<String, MutableList<Int>>(indexedEntries.size * 6)
        val prefixMap = HashMap<String, MutableSet<Int>>(indexedEntries.size * 8)

        indexedEntries.forEachIndexed { idx, entry ->
            val a = entry.article
            val combined = normalizeKnowledgeSearchText(
                listOf(
                    a.title,
                    a.scientificName.orEmpty(),
                    a.category.label,
                    a.summary,
                    a.regionalNotes,
                    a.seasonalNotes
                ).joinToString(" ")
            )
            val tokens = combined.split(' ').filter { it.length >= 2 }.distinct()
            tokens.forEach { token ->
                tokenMap.getOrPut(token) { mutableListOf() }.add(idx)
                val maxPrefix = token.length.coerceAtMost(5)
                for (len in 2..maxPrefix) {
                    val prefix = token.substring(0, len)
                    prefixMap.getOrPut(prefix) { linkedSetOf() }.add(idx)
                }
            }
        }

        tokenToIndices = tokenMap.mapValues { it.value.toIntArray() }
        prefixToIndices = prefixMap.mapValues { it.value.toIntArray() }
    }

    fun stats(): KnowledgeIndexStats = KnowledgeIndexStats(
        articleCount = indexedEntries.size,
        uniqueTokenCount = tokenToIndices.size,
        prefixBucketCount = prefixToIndices.size
    )

    fun search(
        query: String,
        category: KnowledgeCategory? = null,
        region: KnowledgeRegion? = null,
        limit: Int = 50
    ): List<KnowledgeEntry> {
        if (limit <= 0) return emptyList()
        val normalizedQuery = normalizeKnowledgeSearchText(query)
        val queryTokens = normalizedQuery.split(' ').filter { it.length >= 2 }
        if (queryTokens.isEmpty()) {
            return indexedEntries.asSequence()
                .filter { category == null || it.article.category == category }
                .filter { region == null || it.article.regions.isEmpty() || region in it.article.regions }
                .take(limit)
                .toList()
        }

        val scoreByIndex = HashMap<Int, Int>(64)
        queryTokens.forEach { token ->
            val exactHits = tokenToIndices[token]
            if (exactHits != null) {
                for (idx in exactHits) {
                    scoreByIndex[idx] = (scoreByIndex[idx] ?: 0) + 40
                }
            }
            val prefixKey = token.take(5)
            val prefixHits = prefixToIndices[prefixKey]
            if (prefixHits != null) {
                for (idx in prefixHits) {
                    scoreByIndex[idx] = (scoreByIndex[idx] ?: 0) + 18
                }
            }
            // Russian inflectional stem fallback (e.g. "белого" -> "бел", "медведя" -> "медвед")
            if (token.length >= 5) {
                val stemPrefix = token.substring(0, (token.length - 2).coerceAtMost(5))
                val stemHits = prefixToIndices[stemPrefix]
                if (stemHits != null) {
                    for (idx in stemHits) {
                        scoreByIndex[idx] = (scoreByIndex[idx] ?: 0) + 10
                    }
                }
            }
        }

        val ranked = ArrayList<Pair<Int, Int>>(scoreByIndex.size)
        for ((idx, baseScore) in scoreByIndex) {
            val entry = indexedEntries[idx]
            if (category != null && entry.article.category != category) continue
            var total = baseScore
            val title = normalizedTitles[idx]
            val sci = normalizedScientific[idx]
            if (title == normalizedQuery) total += 120
            else if (title.startsWith(normalizedQuery)) total += 80
            else if (title.contains(normalizedQuery)) total += 50
            if (sci.isNotBlank() && sci.contains(normalizedQuery)) total += 45
            if (region != null && region in entry.article.regions) total += 15
            if (!entry.article.imageAssetPath.isNullOrBlank()) total += 5
            ranked.add(idx to total)
        }

        ranked.sortWith(
            compareByDescending<Pair<Int, Int>> { it.second }
                .thenBy { indexedEntries[it.first].article.title }
        )
        return ranked.take(limit).map { indexedEntries[it.first] }
    }
}
