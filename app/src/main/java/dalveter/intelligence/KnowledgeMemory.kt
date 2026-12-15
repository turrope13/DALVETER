package dalveter.intelligence

/** Tracks deletions across revisions within a snapshot. Persist the ledger with the catalog if needed. */
class RevisionLedger private constructor(val catalog: EncyclopediaCatalog, revisions: Map<String, Long>) {
    val revisions: Map<String, Long> = java.util.Collections.unmodifiableMap(revisions.toMap())
    init { require(revisions.size <= 100000) }
    fun apply(upserts: List<CatalogRecord>, deletions: Map<String, Long> = emptyMap()): RevisionLedger {
        require(upserts.size <= 50000 && deletions.size <= 50000)
        require(upserts.map { it.article.id }.distinct().size == upserts.size && upserts.none { it.article.id in deletions })
        upserts.forEach { r ->
            val previous = revisions[r.article.id]
            require(previous == null || r.revision > previous || (r.revision == previous && catalog.article(r.article.id) == r))
        }
        deletions.forEach { (id, rev) -> require(catalog.article(id) != null && rev > revisions.getValue(id)) }
        val next = revisions + upserts.associate { it.article.id to it.revision } + deletions
        require(next.size <= 100000)
        return RevisionLedger(catalog.update(upserts, deletions.keys), next)
    }
    companion object {
        fun from(records: List<CatalogRecord>) = RevisionLedger(EncyclopediaCatalog(records), records.associate { it.article.id to it.revision })
    }
}

data class BookmarkView(val records: List<CatalogRecord>, val missingIds: List<String>)
class PersonalKnowledge(private val catalog: EncyclopediaCatalog) {
    fun bookmarks(memory: MemorySnapshot): BookmarkView {
        val ids = if (memory.settings.enabled) memory.bookmarks.sorted() else emptyList()
        return BookmarkView(ids.mapNotNull(catalog::article), ids.filter { catalog.article(it) == null })
    }
    /** Preferences affect result count and tie-breaking only, never safety text or the intent guard. */
    fun answer(query: String, memory: MemorySnapshot, now: Long, maxAgeSeconds: Long): CatalogReply {
        val prefs = memory.settings.preferences
        val limit = if (prefs.compact) minOf(2,prefs.resultLimit) else prefs.resultLimit
        val response = CatalogAssistant(catalog).answer(query, now, maxAgeSeconds, 50)
        val ids = if (memory.settings.enabled) memory.bookmarks else emptySet()
        val hits = response.references.sortedWith(compareByDescending<CatalogHit> { it.score }.thenByDescending { it.record.article.id in ids }.thenBy { it.record.article.id }).take(limit)
        return CatalogReply(response.reply.copy(sources = hits.map { Hit(it.record.article,it.score) }),hits)
    }
}
