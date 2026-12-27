package ru.dikora.app.data.knowledge

import org.junit.Assert.*
import org.junit.Test

class KnowledgeLab55Test {
    private fun entry(id: String, alias: String, favorite: Boolean = false) = KnowledgeEntry(
        KnowledgeArticle(id, "Тест $id", KnowledgeCategory.FISH, "Описание", "Материал", null,
            "", "", "Источник", null, KnowledgeSourceStatus.REFERENCE, null, true, 1,
            synonyms = setOf(alias), subjects = setOf("Республика Мордовия")),
        KnowledgePersonalRecord(id, isFavorite = favorite)
    )

    @Test fun normalizedAliasParticipatesInSearchAndSpellingSuggestions() {
        val x = entry("a", "Ёрш-речной")
        assertEquals(listOf(x), searchKnowledge(listOf(x), "ерш речной"))
        assertEquals(listOf("Ёрш-речной"), suggestKnowledgeQueries(listOf(x), "ерш речнй"))
        assertTrue(searchKnowledge(listOf(x), "ёрш лишнее").isEmpty())
    }

    @Test fun personalTieBreakAndSubjectOrderPreserveFilters() {
        val a = entry("a", "Головешка")
        val b = entry("b", "Головешка", true)
        val rows = listOf(a, b)
        assertEquals(listOf(b, a), searchKnowledge(rows, "головешка", regionQuery = "Мордовия Республика"))
        assertEquals(listOf(b), searchKnowledge(rows, "головешка", favoritesOnly = true))
        assertTrue(searchKnowledge(rows, "головешка", regionQuery = "Мордовия Алтай").isEmpty())
        assertTrue(searchKnowledge(rows, "головешка", favoritesOnly = true, withPhoto = true).isEmpty())
    }

    @Test fun curatedComparisonBeatsIncidentalCategoryAndRejectsBrokenReferences() {
        val a = entry("a", "один")
        val b = entry("b", "два")
        val c = entry("c", "три")
        val start = a.copy(article = a.article.copy(relatedIds = setOf("c")))
        assertEquals(c, relatedKnowledgeEntries(start, listOf(start, b, c), emptySet(), 1).single())
        validateCatalog(KnowledgeCatalog(1, listOf(start.article, c.article)))
        for (invalid in listOf(start.article, a.article.copy(relatedIds = setOf("a")),
            a.article.copy(synonyms = setOf("Ерш", "Ёрш")))) {
            assertThrows(IllegalArgumentException::class.java) { validateCatalog(KnowledgeCatalog(1, listOf(invalid))) }
        }
    }

    @Test fun upgradeAndStaleFavoriteDoNotOverwriteNotesOrRetiredIds() {
        val old = entry("a", "Первое")
        val retired = entry("b", "Второе")
        var saved = KnowledgeCatalog(1, listOf(old.article, retired.article))
        val bundled = KnowledgeCatalog(2, listOf(old.article.copy(title = "Новое название")))
        val catalog = object : KnowledgeCatalogStorage {
            override fun load() = KnowledgeCatalogLoadResult.Success(saved)
            override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult {
                saved = catalog
                return KnowledgeWriteResult.Updated
            }
        }
        var records = listOf(old.personal.copy(note = "полевой дневник"), retired.personal.copy(isFavorite = true))
        val personal = object : KnowledgePersonalStorage {
            override fun load() = KnowledgePersonalLoadResult.Success(records)
            override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>) =
                try {
                    records = transform(records)
                    KnowledgeWriteResult.Updated
                } catch (_: IllegalArgumentException) {
                    KnowledgeWriteResult.Failure("Конфликт")
                }
        }
        val repo = KnowledgeRepository(catalog, personal) { Result.success(bundled) }
        assertTrue(repo.setFavorite("a", true, expectedFavorite = false).isSuccess)
        assertTrue(repo.setFavorite("a", false, expectedFavorite = false).isFailure)
        assertTrue(saved.articles.single { it.id == "b" }.isArchived)
        assertEquals(listOf("a", "b"), records.map { it.articleId })
        assertTrue(records.all { it.isFavorite })
        assertEquals("полевой дневник", records.first().note)
    }
}
