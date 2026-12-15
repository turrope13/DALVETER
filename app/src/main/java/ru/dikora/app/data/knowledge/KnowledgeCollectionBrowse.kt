package ru.dikora.app.data.knowledge

enum class CollectionBrowseFilter(val label: String) {
    ALL("Все"), UNOPENED("Не открывали"), VERIFIED("Проверенные"), ATTENTION("Требуют внимания")
}

data class CollectionBrowseRow(val index: Int, val articleId: String, val entry: KnowledgeEntry?)
data class CollectionBrowseOverview(val rows: List<CollectionBrowseRow>, val available: Int, val unopened: Int, val attention: Int)

/** Read-only view preserves original positions. Missing or conflicting identities are never silently resolved. */
fun browseCollection(collection: KnowledgeCollection, entries: List<KnowledgeEntry>, query: String = "",
    filter: CollectionBrowseFilter = CollectionBrowseFilter.ALL): CollectionBrowseOverview {
    val index = unambiguousKnowledgeEntries(entries).associateBy { it.article.id }
    val all = collection.articleIds.mapIndexed { position, id -> CollectionBrowseRow(position, id, index[id]) }
    fun active(row: CollectionBrowseRow) = row.entry?.article?.let {
        !it.isArchived && it.isOfflineAvailable && it.sourceStatus != KnowledgeSourceStatus.WITHDRAWN
    } == true
    fun verified(row: CollectionBrowseRow) = active(row) && row.entry?.article?.let {
        it.sourceStatus == KnowledgeSourceStatus.VERIFIED && (it.verifiedAt ?: 0L) > 0L
    } == true
    fun unopened(row: CollectionBrowseRow) = active(row) &&
        row.entry?.article?.sourceStatus != KnowledgeSourceStatus.OUTDATED &&
        (row.entry?.personal?.lastViewedAt ?: 0L) <= 0L
    fun attention(row: CollectionBrowseRow) = !verified(row)
    val terms = normalizeKnowledgeSearchText(query).split(' ').filter { it.isNotBlank() }.distinct()
    val invalidQuery = query.isNotBlank() && terms.isEmpty()
    val shown = all.filter { row ->
        val matchesFilter = when (filter) {
            CollectionBrowseFilter.ALL -> true
            CollectionBrowseFilter.UNOPENED -> unopened(row)
            CollectionBrowseFilter.VERIFIED -> verified(row)
            CollectionBrowseFilter.ATTENTION -> attention(row)
        }
        if (!matchesFilter || invalidQuery) false else if (terms.isEmpty()) true else {
            val fields = listOf(row.articleId, row.entry?.article?.title.orEmpty(),
                row.entry?.article?.scientificName.orEmpty(), row.entry?.article?.category?.label.orEmpty()).map(::normalizeKnowledgeSearchText)
            terms.all { term -> fields.any { term in it } }
        }
    }
    return CollectionBrowseOverview(shown, all.count(::active), all.count(::unopened), all.count(::attention))
}
