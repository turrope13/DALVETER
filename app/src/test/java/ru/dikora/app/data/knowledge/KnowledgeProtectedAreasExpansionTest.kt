package ru.dikora.app.data.knowledge

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgeProtectedAreasExpansionTest {
    @Test fun newProtectedAreaCardsAreOfflineAndReflectSourceReviewLimits() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        assertTrue(catalog.revision >= 57)
        val reviewed = setOf("guide-park-pribaikalsky", "guide-reserve-baikalo-lensky", "guide-park-zabaikalsky",
            "guide-park-sochi", "guide-park-kislovodsky")
        // R57 reviewed the existence of these services, not access on a particular date.
        val limited = mapOf(
            "guide-park-bashkiria" to ("https://npbashkiria.ru/resolution" to
                "Стоимость и режим необходимо сверять на дату поездки."),
            "guide-park-leopard-land" to ("https://www.leopard-land.ru/services/excursions" to
                "Доступность и требования проверяй перед посещением.")
        )
        for (id in reviewed + limited.keys) {
            val article = catalog.articles.single { it.id == id }
            assertEquals(KnowledgeCategory.GUIDES, article.category)
            assertTrue(article.isOfflineAvailable)
            assertFalse(article.isArchived)
            assertTrue(article.sourceUrl.orEmpty().startsWith("https://"))
            assertTrue(article.regions.isNotEmpty())
            assertNull(article.imageAssetPath)
            assertEquals(id, KnowledgeSourceStatus.PARTIALLY_VERIFIED, article.sourceStatus)
            assertNotNull(id, article.verifiedAt)
            limited[id]?.let { (url, boundary) ->
                assertEquals(id, 57, article.catalogRevision)
                assertEquals(id, 1798329600000L, article.verifiedAt)
                assertEquals(id, url, article.sourceUrl)
                assertTrue(id, article.evidence.isEmpty())
                assertTrue(id, article.body.contains("Полный текст источника не проверен"))
                assertTrue(id, article.body.contains("не подтверждает доступ на выбранную дату"))
                assertTrue(id, article.body.contains("Предел проверки."))
                assertTrue(id, article.body.contains(boundary))
            }
        }
        val entries = catalog.articles.map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        assertTrue(searchKnowledge(entries, query = "Земля леопарда").any { it.article.id == "guide-park-leopard-land" })
    }
}
