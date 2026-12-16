package ru.dikora.app.data.knowledge

import org.junit.Assert.*
import org.junit.Test

class KnowledgeCollectionBrowseTest {
    private fun entry(id: String, title: String = id, status: KnowledgeSourceStatus = KnowledgeSourceStatus.REFERENCE,
        viewed: Long? = null, verified: Long? = null) =
        KnowledgeEntry(KnowledgeArticle(id, title, KnowledgeCategory.FISH, "", "", null, "", "", "", null,
            status, verified, true, 1), KnowledgePersonalRecord(id, lastViewedAt = viewed))
    private fun collection(vararg ids: String) = KnowledgeCollection("c", "Подборка", createdAt = 1L, updatedAt = 1L, articleIds = ids.toList())

    @Test fun filteredRowsKeepOriginalIndicesAndOrder() {
        val rows = listOf(entry("a", "Щука"), entry("b", "Окунь"), entry("c", "Щука речная"))
        val report = browseCollection(collection("c", "b", "a"), rows, "щука")
        assertEquals(listOf("c", "a"), report.rows.map { it.articleId })
        assertEquals(listOf(0, 2), report.rows.map { it.index })
    }
    @Test fun ambiguousAndMissingArticlesNeedAttention() {
        val a = entry("a")
        val report = browseCollection(collection("a", "b"), listOf(a, a.copy(article = a.article.copy(title = "Other"))),
            filter = CollectionBrowseFilter.ATTENTION)
        assertEquals(2, report.attention)
        assertEquals(0, report.available)
        assertTrue(report.rows.all { it.entry == null })
    }
    @Test fun verifiedRequiresDateAndActiveArticle() {
        val rows = listOf(entry("a", status = KnowledgeSourceStatus.VERIFIED, verified = 1L),
            entry("b", status = KnowledgeSourceStatus.VERIFIED),
            entry("c", status = KnowledgeSourceStatus.WITHDRAWN))
        val report = browseCollection(collection("a", "b", "c"), rows, filter = CollectionBrowseFilter.VERIFIED)
        assertEquals(listOf("a"), report.rows.map { it.articleId })
        assertEquals(2, report.attention)
    }
    @Test fun mismatchedPersonalIdentityAndBlankArticleAreUnavailable() {
        val a = entry("a").let { it.copy(personal = it.personal.copy(articleId = "other")) }
        val report = browseCollection(collection("a", ""), listOf(a, entry("")))
        assertEquals(0, report.available)
        assertEquals(0, report.unopened)
        assertEquals(2, report.attention)
        assertTrue(report.rows.all { it.entry == null })
    }

    @Test fun identicalEntriesResolveButConflictingPersonalCopiesDoNot() {
        val a = entry("a")
        val b = entry("b")
        val report = browseCollection(collection("a", "b"), listOf(a, a, b,
            b.copy(personal = b.personal.copy(lastViewedAt = 2L))))
        assertEquals(1, report.available)
        assertEquals(a, report.rows.first().entry)
        assertNull(report.rows.last().entry)
    }

    @Test fun outdatedArticlesRemainAccessibleButAreNotRecommendedAsUnopened() {
        val outdated = entry("old", status = KnowledgeSourceStatus.OUTDATED)
        val current = entry("current")
        val rows = listOf(outdated, current)
        val saved = collection("old", "current")
        val all = browseCollection(saved, rows)
        assertEquals(2, all.available)
        assertEquals(1, all.unopened)
        assertEquals(listOf("current"), browseCollection(saved, rows,
            filter = CollectionBrowseFilter.UNOPENED).rows.map { it.articleId })
        assertTrue(browseCollection(saved, rows, filter = CollectionBrowseFilter.ATTENTION)
            .rows.any { it.articleId == "old" })
        assertEquals(listOf("old", "current"), all.rows.map { it.articleId })
    }

    @Test fun unopenedAndUnicodeSearchAreConsistent() {
        val rows = listOf(entry("a", "Ёрш речной"), entry("b", "Ёрш речной", viewed = 1L))
        val report = browseCollection(collection("a", "b"), rows, "ерш\u00a0речной", CollectionBrowseFilter.UNOPENED)
        assertEquals(listOf("a"), report.rows.map { it.articleId })
        assertEquals(1, report.unopened)
    }

    @Test fun savedSubjectCanMatchAlongsideTitleWithPunctuationAndYoFolding() {
        val plain = entry("plain", "Полевой блокнот")
        val tagged = entry("tagged", "Полевой блокнот").let {
            it.copy(article = it.article.copy(subjects = setOf("Тёмный карман")))
        }
        val rows = listOf(plain, tagged)
        val query = "КАРМАН — блокнот темный"
        assertEquals(listOf(tagged), searchKnowledge(rows, query))
        val report = browseCollection(collection("plain", "tagged"), rows, query)
        assertEquals(listOf("tagged"), report.rows.map { it.articleId })
        assertEquals(listOf(1), report.rows.map { it.index })
        assertEquals(2, report.available)
        assertTrue(browseCollection(collection("plain"), rows, query).rows.isEmpty())
    }

    @Test fun conflictingArticleCopiesCannotExposeSubjectsButTheSavedIdRemainsSearchable() {
        val one = entry("conflict", "Чехол").let {
            it.copy(article = it.article.copy(subjects = setOf("Тёмный карман")))
        }
        val two = one.copy(article = one.article.copy(subjects = setOf("Светлый карман")))
        val articles = listOf(one, two)
        val saved = collection("conflict")
        assertTrue(browseCollection(saved, articles, "темный карман").rows.isEmpty())
        assertTrue(browseCollection(saved, articles, "светлый карман").rows.isEmpty())
        val byId = browseCollection(saved, articles, "conflict").rows.single()
        assertEquals(0, byId.index)
        assertNull(byId.entry)
    }
}
