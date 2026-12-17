package ru.dikora.app.data.knowledge

import ru.dikora.app.data.core.LocalTextQuery

enum class CollectionBrowseFilter(val label: String) {
    ALL("Все"), UNOPENED("Не открывали"), VERIFIED("Проверенные"), ATTENTION("Требуют внимания")
}

data class CollectionBrowseRow(val index: Int, val articleId: String, val entry: KnowledgeEntry?)
data class CollectionBrowseOverview(val rows: List<CollectionBrowseRow>, val available: Int, val unopened: Int, val attention: Int)

/** Read-only view preserves original positions. Missing or conflicting identities are never silently resolved. */
fun browseCollection(collection: KnowledgeCollection, entries: List<KnowledgeEntry>, query: String = "",
    filter: CollectionBrowseFilter = CollectionBrowseFilter.ALL): CollectionBrowseOverview =
    CollectionBrowseSnapshot(collection.articleIds, entries).browse(query, filter)

/** Snapshot for one ordered collection and catalogue; interactive changes need only its own rows. */
internal class CollectionBrowseSnapshot(
    articleIds: List<String>,
    entries: List<KnowledgeEntry>,
    private val fieldNormalizer: (String) -> String = LocalTextQuery.Companion::normalize
) {
    private val all: List<CollectionBrowseRow> = run {
        val index = unambiguousKnowledgeEntries(entries).associateBy { it.article.id }
        articleIds.mapIndexed { position, id -> CollectionBrowseRow(position, id, index[id]) }
    }
    private val available = all.count(::active)
    private val unopened = all.count(::unopened)
    private val attention = all.count { !verified(it) }
    val missingCount = all.count { it.entry == null }

    private fun active(row: CollectionBrowseRow) = row.entry?.article?.let {
        !it.isArchived && it.isOfflineAvailable && it.sourceStatus != KnowledgeSourceStatus.WITHDRAWN
    } == true

    private fun verified(row: CollectionBrowseRow) = active(row) && row.entry?.article?.let {
        it.sourceStatus == KnowledgeSourceStatus.VERIFIED && (it.verifiedAt ?: 0L) > 0L
    } == true

    private fun unopened(row: CollectionBrowseRow) = active(row) &&
        row.entry?.article?.sourceStatus != KnowledgeSourceStatus.OUTDATED &&
        (row.entry?.personal?.lastViewedAt ?: 0L) <= 0L

    fun browse(query: String, filter: CollectionBrowseFilter): CollectionBrowseOverview {
        val textQuery = LocalTextQuery(query)
        val shown = when {
            !textQuery.valid -> emptyList()
            textQuery.matchesAll && filter == CollectionBrowseFilter.ALL -> all
            else -> all.filter { row ->
                val matchesFilter = when (filter) {
                    CollectionBrowseFilter.ALL -> true
                    CollectionBrowseFilter.UNOPENED -> unopened(row)
                    CollectionBrowseFilter.VERIFIED -> verified(row)
                    CollectionBrowseFilter.ATTENTION -> !verified(row)
                }
                matchesFilter && (textQuery.matchesAll || textQuery.matchesNormalized(sequence {
                    // An unresolved entry remains searchable only by its saved ID.
                    yield(row.articleId)
                    val article = row.entry?.article
                    if (article != null) {
                        yield(article.title)
                        yield(article.scientificName.orEmpty())
                        yield(article.category.label)
                        yieldAll(article.subjects)
                    }
                }.map(fieldNormalizer)))
            }
        }
        return CollectionBrowseOverview(shown, available, unopened, attention)
    }
}
