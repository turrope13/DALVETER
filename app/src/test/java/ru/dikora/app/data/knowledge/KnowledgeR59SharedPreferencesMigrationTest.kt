package ru.dikora.app.data.knowledge

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgeR59SharedPreferencesMigrationTest {
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    @Test fun exactR58ToR59UpgradePreservesAllFourSyntheticDocumentsAndRejectsRollback() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cat = context.getSharedPreferences("dikora_knowledge_catalog", Context.MODE_PRIVATE)
        val personal = context.getSharedPreferences("dikora_knowledge_personal", Context.MODE_PRIVATE)
        val historyPrefs = context.getSharedPreferences("dikora_knowledge_search", Context.MODE_PRIVATE)
        val collectionsPrefs = context.getSharedPreferences("dikora_knowledge_collections", Context.MODE_PRIVATE)
        val stores = listOf(cat, personal, historyPrefs, collectionsPrefs)
        // Do not touch a nonempty store; this case requires a fresh synthetic Robolectric sandbox.
        assertTrue(stores.all { it.all.isEmpty() })
        try {
            val rawR58 = requireNotNull(javaClass.getResourceAsStream("/knowledge-r58-pinned.json"))
                .use { it.readBytes() }
            assertEquals(2_073_673, rawR58.size)
            assertEquals("54bad6cb2a879648d4d81584fa5c14e499c42fff8e877007900f0c84ee81c19f", sha(rawR58))
            assertTrue(cat.edit().putString("catalog_v1", rawR58.toString(Charsets.UTF_8)).commit())
            val before = (SharedPreferencesKnowledgeCatalogStorage(context).load() as KnowledgeCatalogLoadResult.Success).catalog!!
            assertEquals(58, before.revision)
            val oldIds = before.articles.map { it.id }.toSet()
            assertEquals(1000, oldIds.size)
            val archiveId = "amphibians-alpine-newt"
            val ruleId = "rules-fishing-basin-baikal"
            val marker = "петрофикстурар59уникальнаязаметка"
            val records = listOf(
                KnowledgePersonalRecord(ruleId, true, marker, true, 123L),
                KnowledgePersonalRecord(archiveId, isFavorite = true),
                KnowledgePersonalRecord("fish-bream", isSavedOffline = true)
            )
            assertEquals(KnowledgeWriteResult.Updated, SharedPreferencesKnowledgePersonalStorage(context).update { records })
            val history = KnowledgeSearchHistoryStore(context)
            assertTrue(history.remember("Cortinarius").isSuccess)
            assertTrue(history.remember("Байкальский").isSuccess)
            val expectedHistory = history.load().getOrThrow()
            assertEquals(2, expectedHistory.size)
            var clock = 1000L
            val collection = KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context), clock = { ++clock })
            val collectionId = "6a2a4b39-9d8c-4c12-8f25-d1a62759184c"
            assertTrue(collection.createCollectionWithId(collectionId, "Synthetic R59 collection", "Synthetic only") is CollectionOperationResult.Success)
            val links = listOf("fish-bream", ruleId, archiveId)
            val collectionResult = collection.addArticles(collectionId, links) as CollectionOperationResult.Success
            assertEquals(links, collectionResult.value.articleIds)
            val expectedCollections = (collection.getAllCollections() as CollectionOperationResult.Success).value

            val privateStores = listOf(personal, historyPrefs, collectionsPrefs)
            val rawPrivate = privateStores.map { it.all.toMap() }
            assertTrue(rawPrivate.all { it.isNotEmpty() })
            fun repo() = KnowledgeRepository(
                SharedPreferencesKnowledgeCatalogStorage(context),
                SharedPreferencesKnowledgePersonalStorage(context),
                AssetKnowledgeCatalogProvider(context)
            )
            fun assertR59(r: KnowledgeLoadResult.Success) {
                assertEquals(59, r.catalogRevision)
                assertNull(r.catalogWarning)
                assertNull(r.personalWarning)
                assertEquals(1000, r.entries.size)
                assertEquals(oldIds, r.entries.map { it.article.id }.toSet())
                assertEquals(999, knowledgeBrowseScope(r.entries).size)
                assertEquals(archiveId, knowledgeBrowseScope(r.entries, archiveOnly = true).single().article.id)
                val oldRule = before.articles.single { it.id == ruleId }
                val newRule = r.entries.single { it.article.id == ruleId }.article
                assertEquals(59, newRule.catalogRevision)
                assertNotEquals(oldRule.body, newRule.body)
                assertEquals(records.sortedBy { it.articleId }, r.personalRecords.sortedBy { it.articleId })
                assertEquals(records.sortedBy { it.articleId },
                    r.entries.filter { e -> records.any { it.articleId == e.article.id } }
                        .map { it.personal }.sortedBy { it.articleId })
                assertEquals(setOf(ruleId), searchKnowledge(r.entries, marker).map { it.article.id }.toSet())
                assertEquals(rawPrivate, privateStores.map { it.all.toMap() })
                assertEquals(expectedHistory, KnowledgeSearchHistoryStore(context).load().getOrThrow())
                assertEquals(expectedCollections,
                    (KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context))
                        .getAllCollections() as CollectionOperationResult.Success).value)
            }
            assertR59(repo().load() as KnowledgeLoadResult.Success)
            val stored = (SharedPreferencesKnowledgeCatalogStorage(context).load() as KnowledgeCatalogLoadResult.Success).catalog!!
            assertEquals(AssetKnowledgeCatalogProvider(context).load().getOrThrow(), stored)
            val rawR59 = cat.getString("catalog_v1", null)
            assertNotNull(rawR59)
            assertTrue(repo().updateCatalog(before).isFailure)
            assertEquals(rawR59, cat.getString("catalog_v1", null))
            assertR59(repo().load() as KnowledgeLoadResult.Success)
            assertEquals(rawR59, cat.getString("catalog_v1", null))
            println("R59_SHARED_PREFS_MIGRATION_OK catalogue=1000 active=999 preservedPrivateDocs=3 stableIds=1000 rollbackRejected=true syntheticOnly=true")
        } finally {
            stores.forEach { assertTrue(it.edit().clear().commit()) }
        }
    }
}
