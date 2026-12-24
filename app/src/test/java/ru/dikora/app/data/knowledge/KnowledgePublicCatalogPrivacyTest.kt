package ru.dikora.app.data.knowledge

import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class KnowledgePublicCatalogPrivacyTest {
    private val marker = "синтетическая-заметка"
    private val article = KnowledgeArticle(
        id = "public-fixture", title = "Лес", category = KnowledgeCategory.GUIDES,
        summary = "Справочный материал", body = "Описание леса.",
        imageAssetPath = null, regionalNotes = "", seasonalNotes = "",
        sourceTitle = "Синтетический источник", sourceUrl = null,
        sourceStatus = KnowledgeSourceStatus.REFERENCE, verifiedAt = null,
        isOfflineAvailable = true, catalogRevision = 1,
    )
    private val bundled = KnowledgeCatalog(1, listOf(article))
    private val personal = KnowledgePersonalRecord(article.id, isFavorite = true, note = marker,
        isSavedOffline = true, lastViewedAt = 123L)

    private class CatalogStore(var state: KnowledgeCatalogLoadResult) : KnowledgeCatalogStorage {
        var writes = 0
        override fun load() = state
        override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult {
            writes++
            state = KnowledgeCatalogLoadResult.Success(catalog)
            return KnowledgeWriteResult.Updated
        }
    }

    private class PersonalStore(var records: List<KnowledgePersonalRecord>, val fail: Boolean = false) : KnowledgePersonalStorage {
        var reads = 0
        var writes = 0
        override fun load(): KnowledgePersonalLoadResult {
            reads++
            if (fail) error("synthetic private store is unavailable")
            return KnowledgePersonalLoadResult.Success(records)
        }
        override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult {
            writes++
            records = transform(records)
            return KnowledgeWriteResult.Updated
        }
    }

    private fun publicRead(repository: KnowledgeRepository): KnowledgeLoadResult =
        repository.loadPublicCatalog()

    @Test fun publicCatalogNeverReadsOrIncludesPersonalNotesAndFlags() {
        val privateStore = PersonalStore(listOf(personal))
        val repository = KnowledgeRepository(CatalogStore(KnowledgeCatalogLoadResult.Success(bundled)),
            privateStore, KnowledgeCatalogProvider { Result.success(bundled) })

        val result = publicRead(repository) as KnowledgeLoadResult.Success
        assertEquals("public read must not open the personal store", 0, privateStore.reads)
        assertEquals(0, privateStore.writes)
        assertTrue(result.personalRecords.isEmpty())
        assertNull(result.personalWarning)
        assertEquals(KnowledgeEntry(article, KnowledgePersonalRecord(article.id)), result.entries.single())
        assertTrue(searchKnowledge(result.entries, marker).isEmpty())
        assertEquals(article.id, searchKnowledge(result.entries, "лес").first().article.id)

        // Ordinary encyclopedia still deliberately reads the user's notes and history.
        val ordinary = repository.load() as KnowledgeLoadResult.Success
        assertEquals(1, privateStore.reads)
        assertEquals(listOf(personal), ordinary.personalRecords)
        assertEquals(personal, ordinary.entries.single().personal)
        assertEquals(article.id, searchKnowledge(ordinary.entries, marker).single().article.id)
        assertEquals(listOf(personal), privateStore.records)
    }

    @Test fun privateStoreFailureCannotPreventPublicCatalogRead() {
        val privateStore = PersonalStore(listOf(personal), fail = true)
        val repository = KnowledgeRepository(CatalogStore(KnowledgeCatalogLoadResult.Success(bundled)),
            privateStore, KnowledgeCatalogProvider { Result.success(bundled) })

        val result = publicRead(repository)
        assertTrue("public information is independent of private storage", result is KnowledgeLoadResult.Success)
        assertEquals(0, privateStore.reads)
        assertEquals(listOf(article), (result as KnowledgeLoadResult.Success).entries.map { it.article })
        assertNull(result.personalWarning)
        assertTrue(repository.load() is KnowledgeLoadResult.Failure)
        assertEquals(1, privateStore.reads)
        assertEquals(0, privateStore.writes)
    }

    @Test fun publicOfflineFallbackRetainsCatalogWarningsWithoutPersonalAccess() {
        val privateStore = PersonalStore(listOf(personal))
        val catalogStore = CatalogStore(KnowledgeCatalogLoadResult.Failure("synthetic catalog warning"))
        val repository = KnowledgeRepository(catalogStore, privateStore, KnowledgeCatalogProvider { Result.success(bundled) })
        val result = publicRead(repository) as KnowledgeLoadResult.Success
        assertEquals("synthetic catalog warning", result.catalogWarning)
        assertEquals(listOf(article), result.entries.map { it.article })
        assertEquals(0, privateStore.reads)
        assertEquals(0, privateStore.writes)
        assertEquals(0, catalogStore.writes)
    }

    @Test fun publicUpgradePreservesRetiredArticlesWithoutReadingTheirPersonalHistory() {
        val newArticle = article.copy(id = "new-fixture", title = "Озеро", catalogRevision = 2)
        val newCatalog = KnowledgeCatalog(2, listOf(newArticle))
        val privateStore = PersonalStore(listOf(personal))
        val catalogStore = CatalogStore(KnowledgeCatalogLoadResult.Success(bundled))
        val repository = KnowledgeRepository(catalogStore, privateStore, KnowledgeCatalogProvider { Result.success(newCatalog) })
        val result = publicRead(repository) as KnowledgeLoadResult.Success
        assertEquals(2, result.catalogRevision)
        assertTrue(result.entries.single { it.article.id == article.id }.article.isArchived)
        assertEquals(listOf(newArticle.id), knowledgeBrowseScope(result.entries).map { it.article.id })
        assertEquals(1, catalogStore.writes)
        assertEquals(0, privateStore.reads)
        assertEquals(0, privateStore.writes)
        assertEquals(listOf(personal), privateStore.records)
        assertEquals(listOf(personal), repository.loadPersonalRecords().getOrThrow())
        assertEquals(1, privateStore.reads)
    }

    @Test fun cancellationOfPublicCatalogReadNeverOpensPersonalStore() {
        val privateStore = PersonalStore(listOf(personal))
        val repository = KnowledgeRepository(CatalogStore(KnowledgeCatalogLoadResult.Success(null)),
            privateStore, KnowledgeCatalogProvider { throw CancellationException("synthetic cancellation") })
        assertThrows(CancellationException::class.java) { publicRead(repository) }
        assertEquals(0, privateStore.reads)
        assertEquals(0, privateStore.writes)
    }
}
