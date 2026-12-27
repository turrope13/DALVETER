package ru.dikora.app.data.knowledge

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import java.security.MessageDigest
import java.util.UUID
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgeR58AcceptanceTest {
    private lateinit var context: Context
    private lateinit var catPrefs: SharedPreferences
    private lateinit var personalPrefs: SharedPreferences
    private lateinit var rawR54: String
    private lateinit var rawPersonal: String
    private lateinit var oldIds: Set<String>
    private val marker = "петрофикстурауникальназаметка"
    private val records = listOf(
        KnowledgePersonalRecord("fish-bream", true, marker, true, 123L),
        KnowledgePersonalRecord("amphibians-alpine-newt", isFavorite = true),
        KnowledgePersonalRecord("animal-snow-leopard", isSavedOffline = true)
    )

    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }
    private fun catalogStore() = SharedPreferencesKnowledgeCatalogStorage(catPrefs)
    private fun personalStore() = SharedPreferencesKnowledgePersonalStorage(personalPrefs)
    private fun repository(personal: KnowledgePersonalStorage = personalStore()) =
        KnowledgeRepository(catalogStore(), personal, AssetKnowledgeCatalogProvider(context))
    private fun retained() = (catalogStore().load() as KnowledgeCatalogLoadResult.Success).catalog!!

    @Before fun seedExactR54() {
        context = ApplicationProvider.getApplicationContext()
        val suffix = UUID.randomUUID().toString()
        catPrefs = context.getSharedPreferences("knowledge-r58-catalog-$suffix", Context.MODE_PRIVATE)
        personalPrefs = context.getSharedPreferences("knowledge-r58-personal-$suffix", Context.MODE_PRIVATE)
        val bytes = requireNotNull(javaClass.getResourceAsStream("/knowledge-r54-pinned.json")) {
            "Missing pinned R54 fixture"
        }.use { it.readBytes() }
        assertEquals(1_140_039, bytes.size)
        assertEquals("557017e11928e5e439ded0dae954d7911493a5649c5b584b820e60269985183a", sha(bytes))
        rawR54 = bytes.toString(Charsets.UTF_8)
        assertTrue(catPrefs.edit().putString("catalog_v1", rawR54).commit())
        val old = retained()
        assertEquals(54, old.revision)
        oldIds = old.articles.map { it.id }.toSet()
        assertEquals(720, oldIds.size)
        assertEquals(719, old.articles.count { !it.isArchived })
        assertEquals("knowledge/photos/979ee8881550d30417e7186982bb16e6cc0b7adb733b8593ae7080417f932cb2.webp",
            old.articles.single { it.id == "fish-bream" }.imageAssetPath)
        assertNotNull(old.articles.single { it.id == "animal-snow-leopard" }.imageAssetPath)
        assertEquals(KnowledgeWriteResult.Updated, personalStore().update { records })
        rawPersonal = requireNotNull(personalPrefs.getString("personal_v1", null))
    }

    @After fun cleanIsolatedStores() {
        if (::catPrefs.isInitialized) catPrefs.edit().clear().commit()
        if (::personalPrefs.isInitialized) personalPrefs.edit().clear().commit()
    }

    private fun assertMigrated(r: KnowledgeLoadResult.Success) {
        assertEquals(58, r.catalogRevision)
        assertNull(r.catalogWarning)
        assertNull(r.personalWarning)
        assertEquals(1000, r.entries.size)
        assertEquals(1000, r.entries.map { it.article.id }.toSet().size)
        assertTrue(r.entries.map { it.article.id }.toSet().containsAll(oldIds))
        assertEquals(999, knowledgeBrowseScope(r.entries).size)
        assertEquals("amphibians-alpine-newt",
            knowledgeBrowseScope(r.entries, archiveOnly = true).single().article.id)
        assertEquals("knowledge/photos/d6b405b350f4750e8cd7c1303c4f05e2afc30ace6d27355db1bc519245770d31.webp",
            r.entries.single { it.article.id == "fish-bream" }.article.imageAssetPath)
        assertNull(r.entries.single { it.article.id == "animal-snow-leopard" }.article.imageAssetPath)
        assertEquals(records.sortedBy { it.articleId }, r.personalRecords.sortedBy { it.articleId })
        assertEquals(records.sortedBy { it.articleId },
            r.entries.filter { e -> records.any { it.articleId == e.article.id } }
                .map { it.personal }.sortedBy { it.articleId })
        assertEquals(rawPersonal, personalPrefs.getString("personal_v1", null))
    }

    @Test fun exactR54AutoUpgradePreservesAllPersonalRowsAndReopens() {
        val r = repository().load() as KnowledgeLoadResult.Success
        assertMigrated(r)
        val persisted = retained()
        assertEquals(58, persisted.revision)
        assertEquals(1000, persisted.articles.size)
        assertEquals(AssetKnowledgeCatalogProvider(context).load().getOrThrow(), persisted)
        val reopened = repository().load() as KnowledgeLoadResult.Success
        assertMigrated(reopened)
        val active = knowledgeBrowseScope(reopened.entries)
        val latin = searchKnowledge(active, query = "Columba livia", category = KnowledgeCategory.BIRDS,
            region = KnowledgeRegion.CENTRAL)
        assertTrue(latin.any { it.article.id == "ru-gbif-2495414" })
        val russian = searchKnowledge(active, query = "Сизый голубь", category = KnowledgeCategory.BIRDS)
        assertTrue(russian.any { it.article.id == "ru-gbif-2495414" })
        assertTrue(searchKnowledge(active, query = "Columba livia", withPhoto = true)
            .none { it.article.id == "ru-gbif-2495414" })
    }

    @Test fun realRestoreBarrierKeepsR54AndPersonalUnchangedThenUpgradeRetries() {
        val repo = repository()
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            val blocked = repo.load() as KnowledgeLoadResult.Success
            assertEquals(54, blocked.catalogRevision)
            assertNotNull(blocked.catalogWarning)
            assertEquals(rawR54, catPrefs.getString("catalog_v1", null))
            assertEquals(rawPersonal, personalPrefs.getString("personal_v1", null))
            assertTrue(repo.setFavorite("fish-bream", false).isFailure)
            assertEquals(rawPersonal, personalPrefs.getString("personal_v1", null))
            assertEquals(rawR54, catPrefs.getString("catalog_v1", null))
        }
        assertMigrated(repo.load() as KnowledgeLoadResult.Success)
        assertEquals(58, retained().revision)
    }

    @Test fun publicR54UpgradeNeverReadsPrivateStoreOrExposesMarker() {
        var reads = 0
        var writes = 0
        val forbidden = object : KnowledgePersonalStorage {
            override fun load(): KnowledgePersonalLoadResult {
                reads++
                error("private read")
            }
            override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult {
                writes++
                error("private write")
            }
        }
        val public = repository(forbidden).loadPublicCatalog() as KnowledgeLoadResult.Success
        assertEquals(58, public.catalogRevision)
        assertEquals(1000, public.entries.size)
        assertNull(public.catalogWarning)
        assertEquals(0, reads)
        assertEquals(0, writes)
        assertTrue(public.personalRecords.isEmpty())
        assertTrue(public.entries.all { it.personal == KnowledgePersonalRecord(it.article.id) })
        assertTrue(searchKnowledge(public.entries, marker).isEmpty())
        assertEquals(rawPersonal, personalPrefs.getString("personal_v1", null))
        val privateResult = repository().load() as KnowledgeLoadResult.Success
        assertMigrated(privateResult)
        assertEquals(setOf("fish-bream"),
            searchKnowledge(privateResult.entries, marker).map { it.article.id }.toSet())
    }
}
