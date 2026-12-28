package ru.dikora.app.data.ai

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.knowledge.*

class TaxonomyPublicCatalogSelectorTest {
    private val taxonomy = KnowledgeEvidence(KnowledgeEvidenceKind.TAXONOMY, "2026-12-01", "https://example.invalid/taxonomy/birch")
    private val other = KnowledgeEvidence(KnowledgeEvidenceKind.RUSSIAN_OCCURRENCES, "2026-12-02", "https://example.invalid/region/birch")
    private val article = KnowledgeArticle(
        id = "synthetic-birch", title = "Синтетическая берёза", category = KnowledgeCategory.PLANTS,
        summary = "Синтетическое описание", body = "Синтетический текст не для передачи.",
        imageAssetPath = null, regionalNotes = "", seasonalNotes = "",
        sourceTitle = "Синтетический источник", sourceUrl = null,
        sourceStatus = KnowledgeSourceStatus.PARTIALLY_VERIFIED, verifiedAt = null,
        isOfflineAvailable = true, catalogRevision = 57, scientificName = "Betula pendula",
        evidence = listOf(other, taxonomy), synonyms = setOf("Берёза"),
    )

    private class CatalogStore(private val state: KnowledgeCatalogLoadResult) : KnowledgeCatalogStorage {
        var reads = 0
        var writes = 0
        override fun load(): KnowledgeCatalogLoadResult { reads++; return state }
        override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult { writes++; error("owned catalog must not write") }
    }

    private class PersonalStore : KnowledgePersonalStorage {
        var reads = 0
        var writes = 0
        override fun load(): KnowledgePersonalLoadResult { reads++; error("owned private store must not read") }
        override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult {
            writes++; error("owned private store must not write")
        }
    }

    private class Fixture(state: KnowledgeCatalogLoadResult, bundled: Result<KnowledgeCatalog>) {
        private val catalogStore = CatalogStore(state)
        private val personalStore = PersonalStore()
        private var providerReads = 0
        private val repository = KnowledgeRepository(catalogStore, personalStore, KnowledgeCatalogProvider { providerReads++; bundled })

        fun select(id: String = "synthetic-birch", expectedReads: Int = 1): TaxonomyPublicSelection? {
            try {
                return TaxonomyPublicCatalogSelector.select(repository, id, LocalDate.of(2026, 12, 28))
            } finally {
                assertEquals(expectedReads, catalogStore.reads)
                assertEquals(expectedReads, providerReads)
                assertEquals(0, catalogStore.writes)
                assertEquals(0, personalStore.reads)
                assertEquals(0, personalStore.writes)
            }
        }
    }

    private fun fixture(rows: List<KnowledgeArticle> = listOf(article), revision: Int = 59): Fixture {
        val catalog = KnowledgeCatalog(revision, rows)
        return Fixture(KnowledgeCatalogLoadResult.Success(catalog), Result.success(catalog))
    }

    @Test fun exactPublicPartialTaxonomyPreservesSourceAndOlderCardRevision() {
        val selected = fixture().select()
        assertNotNull("exact active public taxonomy must be selected", selected)
        val local = checkNotNull(selected)
        assertEquals(59, local.request.revision)
        assertEquals(article.id, local.request.cardId)
        assertEquals(article.title, local.title)
        assertEquals("Betula pendula", local.scientificName)
        assertEquals(KnowledgeSourceStatus.PARTIALLY_VERIFIED, local.status)
        assertEquals(article.sourceTitle, local.sourceTitle)
        assertEquals(taxonomy, local.taxonomy)
        assertNotEquals(other, local.taxonomy)
    }

    @Test fun verifiedStatusIsPreservedOnlyWithOriginalVerifiedSource() {
        val boundary = taxonomy.copy(checkedOn = "2026-12-28")
        val verified = article.copy(sourceStatus = KnowledgeSourceStatus.VERIFIED, sourceUrl = taxonomy.sourceUrl, verifiedAt = 123L, evidence = listOf(other, boundary))
        val selected = fixture(listOf(verified)).select()
        assertNotNull("existing verified status must remain unchanged", selected)
        val local = checkNotNull(selected)
        assertEquals(KnowledgeSourceStatus.VERIFIED, local.status)
        assertEquals(boundary, local.taxonomy)
    }

    @Test fun nonExactOrInvalidIdsDoNotSelect() {
        for (id in listOf("Synthetic-birch", "synthetic birch", " synthetic-birch ", "Берёза", "a".repeat(97)))
            assertNull(fixture().select(id, expectedReads = 0))
        assertNull(fixture().select("synthetic-fir"))
    }

    @Test fun inactiveOrNonSpeciesOrUnsupportedStatusCannotSelect() {
        for (row in listOf(
            article.copy(isArchived = true),
            article.copy(isOfflineAvailable = false),
            article.copy(category = KnowledgeCategory.GUIDES),
            article.copy(sourceStatus = KnowledgeSourceStatus.REFERENCE),
            article.copy(sourceStatus = KnowledgeSourceStatus.NEEDS_VERIFICATION),
            article.copy(sourceStatus = KnowledgeSourceStatus.OUTDATED),
            article.copy(sourceStatus = KnowledgeSourceStatus.WITHDRAWN),
            article.copy(sourceStatus = KnowledgeSourceStatus.VERIFIED),
        )) assertNull(fixture(listOf(row)).select())
    }

    @Test fun unsafeOrAbsentOrAmbiguousTaxonomyEvidenceCannotSelect() {
        for (row in listOf(
            article.copy(sourceTitle = ""),
            article.copy(sourceTitle = "Синтетический\nисточник"),
            article.copy(evidence = listOf(taxonomy.copy(checkedOn = "2026-12-29"))),
            article.copy(scientificName = null),
            article.copy(scientificName = " "),
            article.copy(scientificName = "Betula\npendula"),
            article.copy(scientificName = "Betula" + String(Character.toChars(0xE0001)) + "pendula"),
            article.copy(evidence = emptyList()),
            article.copy(evidence = listOf(other)),
            article.copy(evidence = listOf(taxonomy.copy(sourceUrl = "http://example.invalid/taxon"))),
            article.copy(evidence = listOf(taxonomy.copy(sourceUrl = "https://example.invalid:444/taxon"))),
            article.copy(evidence = listOf(taxonomy.copy(checkedOn = "2026-02-30"))),
            article.copy(evidence = listOf(taxonomy, taxonomy.copy(checkedOn = "2026-12-03"))),
        )) assertNull(fixture(listOf(row)).select())
    }

    @Test fun revisionMismatchOrOutOfRangeArticleCannotSelect() {
        assertNull(fixture(revision = 58).select())
        assertNull(fixture(revision = 60).select())
        assertNull(fixture(listOf(article.copy(catalogRevision = 0))).select())
        assertNull(fixture(listOf(article.copy(catalogRevision = 60))).select())
    }

    @Test fun catalogWarningOrDuplicateIdsCannotSelectEvenWithReadableFallback() {
        val valid = KnowledgeCatalog(59, listOf(article))
        val duplicate = KnowledgeCatalog(59, listOf(article, article.copy(title = "Другой синтетический заголовок")))
        assertNull(Fixture(KnowledgeCatalogLoadResult.Success(duplicate), Result.success(valid)).select())
        assertNull(Fixture(KnowledgeCatalogLoadResult.Failure("synthetic catalog warning"), Result.success(valid)).select())
        assertNull(Fixture(KnowledgeCatalogLoadResult.Success(valid), Result.failure(IllegalStateException("synthetic bundled warning"))).select())
    }
}
