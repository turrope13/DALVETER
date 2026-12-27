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
class KnowledgeTaxonomyReview25Test {
    @Test fun reviewedTaxaKeepStableIdsAndExplicitEvidenceScope() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        assertTrue(catalog.revision >= 56)
        val reviewed = mapOf(
            // Revision 36 now supplies explicit taxonomy evidence for pike.
            "fish-pike" to "Esox lucius",
            "fish-perch-eu" to "Perca fluviatilis",
            "fish-zander" to "Sander lucioperca",
            "bird-mallard" to "Anas platyrhynchos",
            "bird-capercaillie" to "Tetrao urogallus",
            "bird-whooper-swan" to "Cygnus cygnus",
            "bird-common-crane" to "Grus grus",
            "mammal-brown-bear" to "Ursus arctos",
            "mammal-eurasian-beaver" to "Castor fiber"
        )
        val withOccurrences = mapOf(
            "bird-great-spotted-woodpecker" to "Dendrocopos major"
        )
        val entries = catalog.articles.map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        for ((id, name) in reviewed + withOccurrences) {
            val a = catalog.articles.single { it.id == id }
            assertEquals(name, a.scientificName)
            assertTrue(a.isOfflineAvailable)
            assertFalse(a.isArchived)
            assertTrue(a.sourceUrl.orEmpty().startsWith("https://"))
            if (id in reviewed) {
                assertEquals(KnowledgeSourceStatus.PARTIALLY_VERIFIED, a.sourceStatus)
                assertNotNull(a.verifiedAt)
                assertEquals(KnowledgeEvidenceKind.TAXONOMY, a.evidence.single().kind)
                assertEquals(a.sourceUrl, a.evidence.single().sourceUrl)
            } else {
                // R56 documents taxonomy and Russian records only.
                assertEquals(KnowledgeSourceStatus.PARTIALLY_VERIFIED, a.sourceStatus)
                assertEquals(56, a.catalogRevision)
                assertEquals(1798329600000L, a.verifiedAt)
                val taxonomy = "https://api.gbif.org/v1/species/2477968"
                val occurrences = "https://api.gbif.org/v1/occurrence/search?" +
                    "country=RU&taxon_key=2477968&limit=0&facet=month&facet=stateProvince"
                assertEquals(taxonomy, a.sourceUrl)
                assertEquals(2, a.evidence.size)
                assertEquals(setOf(
                    KnowledgeEvidence(KnowledgeEvidenceKind.TAXONOMY, "2026-12-27", taxonomy),
                    KnowledgeEvidence(KnowledgeEvidenceKind.RUSSIAN_OCCURRENCES, "2026-12-27", occurrences)
                ), a.evidence.toSet())
            }
            assertTrue(searchKnowledge(entries, query = name).any { it.article.id == id })
        }
    }
}
