package ru.dikora.app.data.knowledge

import android.content.Context

data class KnowledgeIntegrityReport(
    val articles: Int,
    val personalRecordsWithoutArticle: Int?,
    val collectionReferencesWithoutArticle: Long?,
    val catalogFromBundle: Boolean,
    val personalReferencesNeedingReview: Long? = null,
    val collectionReferencesNeedingReview: Long? = null
)

fun inspectKnowledgeIntegrity(context: Context): Result<KnowledgeIntegrityReport> = runCatching {
    val stored = SharedPreferencesKnowledgeCatalogStorage(context).load()
    val (catalog, fromBundle) = resolveIntegrityCatalog(stored, AssetKnowledgeCatalogProvider(context))
    val ids = catalog.articles.mapTo(hashSetOf()) { it.id }
    val personal = SharedPreferencesKnowledgePersonalStorage(context).load()
    val collections = KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context)).getAllCollections()
    val index = KnowledgeReferenceIndex(catalog.articles)
    val personalAudit = (personal as? KnowledgePersonalLoadResult.Success)?.let { index.inspect(it.records.asSequence().map { row -> row.articleId }) }
    val collectionAudit = when (collections) {
        is CollectionOperationResult.Success -> index.inspect(collections.value.asSequence().flatMap { row -> row.articleIds.asSequence() })
        else -> null
    }
    KnowledgeIntegrityReport(
        ids.size,
        personalAudit?.missing?.toInt(),
        collectionAudit?.missing,
        fromBundle,
        personalAudit?.let { it.ambiguous + it.retired + it.offlineUnavailable },
        collectionAudit?.let { it.ambiguous + it.retired + it.offlineUnavailable }
    )
}

/** An absent catalog may use bundled data; an unreadable catalog must stay visibly unavailable. */
internal fun resolveIntegrityCatalog(stored: KnowledgeCatalogLoadResult,
    bundle: KnowledgeCatalogProvider): Pair<KnowledgeCatalog, Boolean> = when (stored) {
    is KnowledgeCatalogLoadResult.Success -> stored.catalog?.let { it to false }
        ?: (bundle.load().getOrThrow() to true)
    is KnowledgeCatalogLoadResult.Failure -> throw IllegalStateException(stored.message)
}
