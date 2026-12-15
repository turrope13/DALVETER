package dalveter.intelligence

/** Explicit provenance. A source label or a recent date is not a credibility guarantee. */
data class CatalogRecord(val article: Article, val source: String?, val reviewedEpochSeconds: Long?, val revision: Long) {
    init {
        require(article.id.isNotBlank() && article.id.length <= 128 && article.title.isNotBlank() && article.title.length <= 500 && article.excerpt.isNotBlank() && article.excerpt.length <= 8192)
        require(article.tags.size <= 64 && article.tags.all { it.length <= 128 })
        require(source == null || source.isNotBlank() && source.length <= 1024)
        require(reviewedEpochSeconds == null || reviewedEpochSeconds >= 0)
        require(revision >= 0)
    }
}
data class CatalogHit(val record: CatalogRecord, val score: Int, val freshness: Freshness)
interface EncyclopediaSource { fun snapshot(): List<CatalogRecord> }
class EncyclopediaCatalog(records: List<CatalogRecord>) {
    init { require(records.size <= 50000 && records.map { it.article.id }.distinct().size == records.size) }
    private val byId = records.associate { it.article.id to it.copy(article = it.article.copy(tags = java.util.Collections.unmodifiableSet(it.article.tags.toSet()))) }
    private val index = LocalIndex(byId.values.map { it.article })
    private val discovery = Discovery(index)
    val size: Int get() = byId.size
    fun article(id: String): CatalogRecord? = byId[id]
    fun search(query: String, now: Long, maxAgeSeconds: Long, limit: Int = 5, expand: Boolean = true): List<CatalogHit> {
        require(now >= 0 && maxAgeSeconds >= 0 && limit in 1..50)
        if (query.length > 8192) return emptyList()
        val hits = if (expand) discovery.search(query, limit) else index.search(query, limit)
        return references(hits,now,maxAgeSeconds)
    }
    internal fun references(hits: List<Hit>, now: Long, maxAgeSeconds: Long): List<CatalogHit> = hits.map { h ->
            val r = byId.getValue(h.article.id)
            val freshness = if (r.source == null || r.reviewedEpochSeconds == null) Freshness.UNKNOWN else Observation(Unit, "catalog", r.reviewedEpochSeconds).freshness(now,maxAgeSeconds)
            CatalogHit(r,h.score,freshness)
        }
    /** Revision changes create a new snapshot; rollback and equal-version conflicts are rejected. */
    fun update(records: List<CatalogRecord>, removedIds: Set<String> = emptySet()): EncyclopediaCatalog {
        require(records.size <= 50000 && records.map { it.article.id }.distinct().size == records.size)
        require(removedIds.size <= 50000 && removedIds.all { it in byId })
        require(records.none { it.article.id in removedIds })
        records.forEach { r -> byId[r.article.id]?.let { old -> require(r.revision > old.revision || r == old) } }
        return EncyclopediaCatalog((byId.filterKeys { it !in removedIds } + records.associateBy { it.article.id }).values.toList())
    }
    fun assistant(): Assistant = Assistant(index, expandSearch = true)
    companion object { fun load(source: EncyclopediaSource): EncyclopediaCatalog = EncyclopediaCatalog(source.snapshot()) }
}

/** Route emergency and sensitive queries through the existing guard before expanded retrieval. */
data class CatalogReply(val reply: Reply, val references: List<CatalogHit>)
class CatalogAssistant(private val catalog: EncyclopediaCatalog) {
    private val assistant = catalog.assistant()
    fun answer(query: String, now: Long, maxAgeSeconds: Long, limit: Int = 5): CatalogReply {
        require(now >= 0 && maxAgeSeconds >= 0 && limit in 1..50)
        val reply = assistant.answer(query,limit)
        // Never expand unknown requests that were rejected by a safety or length guard.
        if (reply.intent != Intent.KNOWLEDGE && reply.intent != Intent.ROUTE) return CatalogReply(reply,emptyList())
        val hits = catalog.references(reply.sources,now,maxAgeSeconds)
        return CatalogReply(reply.copy(sources = hits.map { Hit(it.record.article,it.score) }),hits)
    }
}
