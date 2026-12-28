package ru.dikora.app.data.ai

import java.time.LocalDate
import ru.dikora.app.data.knowledge.KnowledgeEvidence
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus

/** Local-only projection; no article body, personal records, endpoint or transport. */
internal class TaxonomyPublicSelection(
    val request: TaxonomyConfirmationRequest,
    val title: String,
    val scientificName: String,
    val status: KnowledgeSourceStatus,
    val sourceTitle: String,
    val taxonomy: KnowledgeEvidence,
)

/** Unused typed public-catalog selector. Ordinary assistant construction is unchanged. */
internal object TaxonomyPublicCatalogSelector {
    fun select(repository: KnowledgeRepository, cardId: String, asOf: LocalDate): TaxonomyPublicSelection? {
        TaxonomyConfirmationRequest.create(59, cardId) ?: return null
        repository.loadPublicCatalog()
        return null
    }
}
