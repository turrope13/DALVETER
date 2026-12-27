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
class KnowledgeEditorialSourcesTest {
    @Test fun limitedSourceReviewNeverClaimsVerification() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        assertTrue(catalog.revision >= 57)
        val ids = listOf("guide-first-outing", "guides-group-plan",
            "guides-packing-list", "guide-route-review", "safety-cold-water",
            "safety-autumn-fishing-weather", "gear-bright-forest-clothing")
        for (id in ids) {
            val a = catalog.articles.single { it.id == id }
            assertEquals(id, KnowledgeSourceStatus.PARTIALLY_VERIFIED, a.sourceStatus)
            if (id == "safety-cold-water") {
                // R56 retained the limited R32 evidence and its original date.
                assertEquals(56, a.catalogRevision)
                assertEquals(1797033600000L, a.verifiedAt)
                val url = requireNotNull(a.sourceUrl)
                assertTrue(url.startsWith("https://53.mchs.gov.ru/"))
                assertTrue(KnowledgeEvidence(KnowledgeEvidenceKind.SAFETY_GUIDANCE, "2026-12-12", url) in a.evidence)
                assertTrue(a.body.contains("не проверялись"))
                assertTrue(a.body.contains("112"))
                assertTrue(a.isOfflineAvailable)
                continue
            }
            assertEquals(id, 57, a.catalogRevision)
            assertEquals(id, 1798329600000L, a.verifiedAt)
            assertTrue(id, a.body.contains("Предел проверки."))
            val evidenceUrl = when (id) {
                "gear-bright-forest-clothing" -> null
                "safety-autumn-fishing-weather" -> "https://69.mchs.gov.ru/deyatelnost/press-centr/novosti/5822983"
                "guides-packing-list" -> "https://www.nps.gov/anch/planyourvisit/outdoor-gear-checklist.htm"
                "guide-first-outing", "guides-group-plan", "guide-route-review" ->
                    "https://home.nps.gov/articles/hiking-safety.htm"
                else -> error("Missing evidence expectation for $id")
            }
            if (evidenceUrl == null) {
                assertTrue(id, a.evidence.isEmpty())
            } else {
                assertEquals(id, KnowledgeEvidence(KnowledgeEvidenceKind.SAFETY_GUIDANCE,
                    "2026-12-27", evidenceUrl), a.evidence.single())
            }
            if (id == "gear-bright-forest-clothing" || id == "safety-autumn-fishing-weather") {
                assertTrue(id, a.body.contains("По индексированной выдержке"))
            }
            assertTrue(a.sourceUrl.orEmpty().startsWith("https://"))
            assertTrue(a.body.contains("Полный текст источника не проверен"))
            assertTrue(a.isOfflineAvailable)
        }
    }

    @Test fun newSafetyAndGearCardsAreSearchableOffline() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        val entries = catalog.articles.map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        assertTrue(searchKnowledge(entries, query = "гроза", category = KnowledgeCategory.SAFETY).any { it.article.id == "safety-thunderstorm-trip" })
        assertTrue(searchKnowledge(entries, query = "заметная одежда", category = KnowledgeCategory.GEAR).any { it.article.id == "gear-bright-forest-clothing" })
    }
}
