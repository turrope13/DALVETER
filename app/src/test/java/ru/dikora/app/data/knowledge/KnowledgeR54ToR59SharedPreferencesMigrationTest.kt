package ru.dikora.app.data.knowledge

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgeR54ToR59SharedPreferencesMigrationTest {
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    @Test fun exactR54ToR59UpgradePreservesSyntheticPrivateDocumentsAndRejectsRollback() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cat = context.getSharedPreferences("dikora_knowledge_catalog", Context.MODE_PRIVATE)
        val personal = context.getSharedPreferences("dikora_knowledge_personal", Context.MODE_PRIVATE)
        val historyPrefs = context.getSharedPreferences("dikora_knowledge_search", Context.MODE_PRIVATE)
        val collectionsPrefs = context.getSharedPreferences("dikora_knowledge_collections", Context.MODE_PRIVATE)
        val stores = listOf(cat, personal, historyPrefs, collectionsPrefs)
        // Do not touch a nonempty store; this case requires a fresh synthetic Robolectric sandbox.
        assertTrue(stores.all { it.all.isEmpty() })
        try {
            val rawR54 = requireNotNull(javaClass.getResourceAsStream("/knowledge-r54-pinned.json"))
                .use { it.readBytes() }
            assertEquals(1_140_039, rawR54.size)
            assertEquals("557017e11928e5e439ded0dae954d7911493a5649c5b584b820e60269985183a", sha(rawR54))
            assertTrue(cat.edit().putString("catalog_v1", rawR54.toString(Charsets.UTF_8)).commit())
            val before = (SharedPreferencesKnowledgeCatalogStorage(context).load() as KnowledgeCatalogLoadResult.Success).catalog!!
            assertEquals(54, before.revision)
            assertEquals(719, before.articles.count { !it.isArchived })
            val oldIds = before.articles.map { it.id }.toSet()
            assertEquals(720, oldIds.size)
            val archiveId = "amphibians-alpine-newt"
            val ruleId = "rules-fishing-basin-baikal"
            val marker = "петрофикстурапрямогообновленияуникальнаязаметка"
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
            var privateWriteCalls = 0
            fun repo(): KnowledgeRepository {
                val actualPersonal = SharedPreferencesKnowledgePersonalStorage(context)
                val countedPersonal = object : KnowledgePersonalStorage {
                    override fun load(): KnowledgePersonalLoadResult = actualPersonal.load()
                    override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult {
                        privateWriteCalls++
                        return actualPersonal.update(transform)
                    }
                }
                return KnowledgeRepository(
                    SharedPreferencesKnowledgeCatalogStorage(context),
                    countedPersonal,
                    AssetKnowledgeCatalogProvider(context)
                )
            }
            fun assertR59(r: KnowledgeLoadResult.Success) {
                assertEquals(59, r.catalogRevision)
                assertNull(r.catalogWarning)
                assertNull(r.personalWarning)
                assertEquals(1000, r.entries.size)
                val newIds = r.entries.map { it.article.id }.toSet()
                assertEquals(1000, newIds.size)
                assertTrue(newIds.containsAll(oldIds))
                assertEquals(280, (newIds - oldIds).size)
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
                assertEquals(0, privateWriteCalls)
                assertEquals(rawPrivate, privateStores.map { it.all.toMap() })
                assertEquals(expectedHistory, KnowledgeSearchHistoryStore(context).load().getOrThrow())
                assertEquals(expectedCollections,
                    (KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context))
                        .getAllCollections() as CollectionOperationResult.Success).value)
            }
            assertEquals("knowledge/photos/979ee8881550d30417e7186982bb16e6cc0b7adb733b8593ae7080417f932cb2.webp",
                before.articles.single { it.id == "fish-bream" }.imageAssetPath)
            assertNotNull(before.articles.single { it.id == "animal-snow-leopard" }.imageAssetPath)
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                val blocked = repo().load() as KnowledgeLoadResult.Success
                assertEquals(54, blocked.catalogRevision)
                assertNotNull(blocked.catalogWarning)
                assertEquals(rawR54.toString(Charsets.UTF_8), cat.getString("catalog_v1", null))
                assertEquals(rawPrivate, privateStores.map { it.all.toMap() })
                assertEquals(0, privateWriteCalls)
            }
            val upgraded = repo().load() as KnowledgeLoadResult.Success
            assertR59(upgraded)
            assertEquals("knowledge/photos/d6b405b350f4750e8cd7c1303c4f05e2afc30ace6d27355db1bc519245770d31.webp",
                upgraded.entries.single { it.article.id == "fish-bream" }.article.imageAssetPath)
            assertNull(upgraded.entries.single { it.article.id == "animal-snow-leopard" }.article.imageAssetPath)
            val stored = (SharedPreferencesKnowledgeCatalogStorage(context).load() as KnowledgeCatalogLoadResult.Success).catalog!!
            assertEquals(AssetKnowledgeCatalogProvider(context).load().getOrThrow(), stored)
            val rawR59 = cat.getString("catalog_v1", null)
            assertNotNull(rawR59)
            assertTrue(repo().updateCatalog(before).isFailure)
            assertEquals(rawR59, cat.getString("catalog_v1", null))
            assertR59(repo().load() as KnowledgeLoadResult.Success)
            assertEquals(rawR59, cat.getString("catalog_v1", null))
            println("R54_TO_R59_SHARED_PREFS_MIGRATION_OK catalogue=1000 active=999 retainedIds=720 addedIds=280 preservedPrivateDocs=3 personalWriteCalls=0 blockedRetry=true rollbackRejected=true syntheticOnly=true")
        } finally {
            stores.forEach { assertTrue(it.edit().clear().commit()) }
        }
    }
}
