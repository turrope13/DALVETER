package ru.dikora.app.data.knowledge

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.core.LocalTextQuery

class KnowledgeCollectionNormalizationWorkTest {
    @Test fun repeatedFullMissesDoNotRenormalizeAlreadyVisitedFieldsAtCollectionLimit() {
        val catalogue = List(KNOWLEDGE_COLLECTION_ARTICLES_MAX_COUNT) { entry(it) }
        val visited = mutableListOf<String>()
        val snapshot = CollectionBrowseSnapshot(catalogue.map { it.article.id }, catalogue) {
            visited += it
            LocalTextQuery.normalize(it)
        }
        assertEquals(catalogue.size, snapshot.browse("", CollectionBrowseFilter.ALL).rows.size)
        assertTrue(snapshot.browse("!!!", CollectionBrowseFilter.ALL).rows.isEmpty())
        assertTrue(visited.isEmpty())

        assertTrue(snapshot.browse("журнал несуществующий", CollectionBrowseFilter.ALL).rows.isEmpty())
        val initial = visited.size
        assertTrue("cold query must visit actual search fields", initial >= catalogue.size)
        for (query in listOf("журнал отменённый", "журнал чужой", "журнал далёкий", "журнал выдуманный")) {
            assertTrue(snapshot.browse(query, CollectionBrowseFilter.ALL).rows.isEmpty())
        }
        println("FIELD_NORMALIZATIONS first=$initial repeats=${visited.size - initial} rows=${catalogue.size}")
        assertEquals("fields normalized again by four queries (cold $initial)", 0, visited.size - initial)
    }

    @Test fun shortCircuitAndOversizedFieldFallbackArePreserved() {
        val oversized = "Тяжёлый " + "образец".repeat(200)
        val catalog = listOf(entry(1).let { it.copy(article = it.article.copy(title = oversized)) })
        val visited = mutableListOf<String>()
        val snapshot = CollectionBrowseSnapshot(catalog.map { it.article.id }, catalog) {
            visited += it
            LocalTextQuery.normalize(it)
        }
        assertEquals(listOf("fixture-1"), snapshot.browse("fixture 1", CollectionBrowseFilter.ALL).rows.map { it.articleId })
        assertEquals(listOf("fixture-1"), visited)
        repeat(2) {
            assertEquals(listOf("fixture-1"), snapshot.browse("тяже\u0308лый образец", CollectionBrowseFilter.UNOPENED).rows.map { it.articleId })
        }
        assertEquals(2, visited.count { it == oversized })
    }

    @Test fun distinctOverflowStillMatchesWithoutRetainingEveryField() {
        val catalogue = List(KNOWLEDGE_COLLECTION_ARTICLES_MAX_COUNT) { i ->
            entry(i).let { it.copy(article = it.article.copy(subjects = (1..6).map { s -> "тема $i $s" }.toSet())) }
        }
        var calls = 0
        val snapshot = CollectionBrowseSnapshot(catalogue.map { it.article.id }, catalogue) {
            calls++
            LocalTextQuery.normalize(it)
        }
        assertTrue(snapshot.browse("невозможная фраза", CollectionBrowseFilter.ALL).rows.isEmpty())
        val first = calls
        assertTrue(snapshot.browse("невозможная фраза", CollectionBrowseFilter.ALL).rows.isEmpty())
        val reused = first - (calls - first)
        assertEquals(2048, reused)
        assertEquals(listOf("fixture-499"), snapshot.browse("тема 499 6", CollectionBrowseFilter.ALL).rows.map { it.articleId })
    }

    private fun entry(i: Int): KnowledgeEntry {
        val id = "fixture-$i"
        return KnowledgeEntry(KnowledgeArticle(id, "Ёрш речной $i", KnowledgeCategory.FISH, "", "", null,
            "", "", "", null, KnowledgeSourceStatus.REFERENCE, null, true, 1,
            scientificName = "Gymnocephalus specimen $i", subjects = linkedSetOf("Тёмный карман", "Берег")),
            KnowledgePersonalRecord(id))
    }
}
