package ru.dikora.app.data.ai

import java.time.LocalDate
import ru.dikora.app.data.knowledge.KnowledgeEvidence
import ru.dikora.app.data.knowledge.KnowledgeEvidenceKind
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeMaterialType
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.isSafeKnowledgeSource
import ru.dikora.app.data.knowledge.materialType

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
        val request = TaxonomyConfirmationRequest.create(59, cardId) ?: return null
        val catalog = repository.loadPublicCatalog() as? KnowledgeLoadResult.Success ?: return null
        if (catalog.catalogRevision != request.revision || catalog.catalogWarning != null ||
            catalog.personalWarning != null || catalog.personalRecords.isNotEmpty()
        ) return null
        val article = catalog.entries.singleOrNull { it.article.id == request.cardId }?.article ?: return null
        if (article.isArchived || !article.isOfflineAvailable ||
            article.catalogRevision !in 1..catalog.catalogRevision ||
            article.category.materialType() != KnowledgeMaterialType.SPECIES_PROFILE ||
            article.sourceStatus !in setOf(KnowledgeSourceStatus.PARTIALLY_VERIFIED, KnowledgeSourceStatus.VERIFIED)
        ) return null
        if (article.sourceStatus == KnowledgeSourceStatus.VERIFIED &&
            (!isSafeKnowledgeSource(article.sourceUrl) || (article.verifiedAt ?: 0L) <= 0L)
        ) return null
        val scientificName = article.scientificName ?: return null
        if (!validLabel(article.title) || !validLabel(scientificName) || !validLabel(article.sourceTitle)) return null
        val evidence = article.evidence.singleOrNull { it.kind == KnowledgeEvidenceKind.TAXONOMY } ?: return null
        val checkedOn = runCatching { LocalDate.parse(evidence.checkedOn) }.getOrNull() ?: return null
        if (!isSafeKnowledgeSource(evidence.sourceUrl) || checkedOn > asOf) return null
        return TaxonomyPublicSelection(request, article.title, scientificName, article.sourceStatus, article.sourceTitle, evidence)
    }

    private fun validLabel(value: String): Boolean {
        if (value.isBlank() || value.length > 160 || value != value.trim()) return false
        var at = 0
        while (at < value.length) {
            val cp = value.codePointAt(at)
            if (cp in 0xD800..0xDFFF || Character.isISOControl(cp) ||
                Character.getType(cp) == Character.FORMAT.toInt()
            ) return false
            at += Character.charCount(cp)
        }
        return true
    }
}
