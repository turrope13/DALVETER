package ru.dikora.app.data.knowledge

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CancellationException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgeRussianSearchRegressionTest {
    private fun entry(
        id: String,
        title: String,
        category: KnowledgeCategory = KnowledgeCategory.MAMMALS,
        synonyms: Set<String> = emptySet(),
        summary: String = "",
        note: String = "",
    ) = KnowledgeEntry(
        article = KnowledgeArticle(
            id = id, title = title, category = category, summary = summary, body = "",
            imageAssetPath = null, regionalNotes = "", seasonalNotes = "", sourceTitle = "Тест",
            sourceUrl = null, sourceStatus = KnowledgeSourceStatus.REFERENCE, verifiedAt = null,
            isOfflineAvailable = true, catalogRevision = 1, synonyms = synonyms,
        ),
        personal = KnowledgePersonalRecord(id, note = note),
    )

    @Test fun curatedInflectionsReachRealCatalogNamesWithoutConflatingMooseAndSalmon() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val catalog = AssetKnowledgeCatalogProvider(ctx).load().getOrThrow()
        assertEquals(61, catalog.revision)
        assertEquals(1000, catalog.articles.size)
        val entries = knowledgeBrowseScope(catalog.articles.map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) },
            availableOfflineOnly = true)

        val expected = mapOf(
            "лося" to setOf("mammal-moose"),
            "ло\u0301ся" to setOf("mammal-moose"),
            "лосося" to setOf("fish-salmon", "fish-masu-salmon-sima"),
            "медведя" to setOf("mammal-brown-bear", "mammal-polar-bear", "mammal-asian-black-bear"),
            "щуку" to setOf("fish-pike", "fish-amur-pike"),
            "судака" to setOf("fish-zander"),
            "ерша" to setOf("fish-ruff"),
            "глухаря" to setOf("bird-capercaillie"),
            "окуня" to setOf("fish-perch-eu"),
            "гималайского медведя" to setOf("mammal-asian-black-bear"),
        )
        for ((query, ids) in expected) {
            assertEquals(query, ids, searchKnowledge(entries, query).take(ids.size).map { it.article.id }.toSet())
        }
        val mooseHits = searchKnowledge(entries, "лося").map { it.article.id }
        assertFalse("fish-salmon" in mooseHits)
        assertFalse("fish-masu-salmon-sima" in mooseHits)
        assertFalse(searchKnowledge(entries, "лосося").any { it.article.id == "mammal-moose" })
    }

    @Test fun exactNamesAndAliasesKeepOriginalPriorityAndPunctuationStaysEmpty() {
        val exact = entry("exact", "Лося")
        val moose = entry("moose", "Лось")
        val alias = entry("alias", "Млекопитающее", synonyms = setOf("Гималайский медведь"))
        fun score(item: KnowledgeEntry, query: String): Int {
            val normalized = normalizeKnowledgeSearchText(query)
            return rankKnowledgeText(item, normalizeKnowledgeSearchText(item.article.title), normalized,
                normalized.split(' '), ::normalizeKnowledgeSearchText) {}
        }
        assertEquals(6100, score(exact, "лося"))
        assertEquals(6100, score(moose, "лось"))
        assertEquals(5045, score(alias, "Гималайский медведь"))
        assertEquals(listOf("exact", "moose"), searchKnowledge(listOf(moose, exact), "лося").map { it.article.id })
        assertTrue(searchKnowledge(listOf(moose, exact), "!!! — ...").isEmpty())
    }

    @Test fun newInflectionRecallIsLimitedToCompleteSpeciesNamesNotBodyOrPrivateNotes() {
        val onlyNote = entry("note", "Справка", note = "Лось")
        val onlySummary = entry("summary", "Сведения", summary = "Лось")
        val wrongCategory = entry("wrong-category", "Лось", KnowledgeCategory.FISH)
        val unrelated = entry("other", "Медведица")
        val unreviewed = entry("unreviewed", "Берег")
        val entries = listOf(onlyNote, onlySummary, wrongCategory, unrelated, unreviewed)
        assertTrue(searchKnowledge(entries, "лося").isEmpty())
        assertTrue(searchKnowledge(entries, "медведя").isEmpty())
        assertTrue(searchKnowledge(entries, "берега").isEmpty())
        assertEquals(setOf("note", "summary", "wrong-category"),
            searchKnowledge(entries, "лось").map { it.article.id }.toSet())
    }

    @Test fun inflectionFallbackPropagatesCancellation() {
        val alias = entry("alias", "Млекопитающее", synonyms = setOf("Гималайский медведь"))
        val cancellation = CancellationException("Synthetic search cancellation")
        var checks = 0
        val result = runCatching {
            rankKnowledgeText(alias, normalizeKnowledgeSearchText(alias.article.title), "гималайского",
                listOf("гималайского"), ::normalizeKnowledgeSearchText) {
                if (++checks > 1) throw cancellation
            }
        }
        assertSame(cancellation, result.exceptionOrNull())
    }
}
