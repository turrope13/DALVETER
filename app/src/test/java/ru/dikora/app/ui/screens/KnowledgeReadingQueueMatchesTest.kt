package ru.dikora.app.ui.screens

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.knowledge.*

class KnowledgeReadingQueueMatchesTest {
    private fun entry(id: String, title: String, viewed: Long?) = KnowledgeEntry(
        KnowledgeArticle(id, title, KnowledgeCategory.FISH, "", "", null, "", "",
            "Тест", null, KnowledgeSourceStatus.REFERENCE, null, true, 1),
        KnowledgePersonalRecord(id, isFavorite = true, lastViewedAt = viewed)
    )

    private val entries = listOf(entry("new", "Синтетический лещ", null), entry("seen", "Синтетический ёрш", 1L))

    @Test fun unopenedTabOffersMatchingOpenedArticles() {
        val queue = knowledgeReadingQueue(entries, query = "ерш")
        assertTrue(queue.unopened.isEmpty())
        assertEquals("seen", queue.revisit.single().article.id)
        val notice = queue.emptyNotice(revisit = false, regionalOnly = false, hasQuery = true)
        assertEquals(true, notice.switchToRevisit)
        assertNotEquals("Совпадений нет. Измени запрос.", notice.message)
    }

    @Test fun openedTabOffersMatchingUnopenedArticles() {
        val queue = knowledgeReadingQueue(entries, query = "лещ")
        assertTrue(queue.revisit.isEmpty())
        assertEquals("new", queue.unopened.single().article.id)
        val notice = queue.emptyNotice(revisit = true, regionalOnly = false, hasQuery = true)
        assertEquals(false, notice.switchToRevisit)
        assertNotEquals("Совпадений нет. Измени запрос.", notice.message)
    }

    @Test fun noMatchAndRegionalEmptyNoticesDoNotOfferATabSwitch() {
        val noMatch = knowledgeReadingQueue(entries, query = "неизвестная запись")
            .emptyNotice(revisit = false, regionalOnly = false, hasQuery = true)
        assertNull(noMatch.switchToRevisit)
        assertEquals("Совпадений нет. Измени запрос.", noMatch.message)
        val region = knowledgeReadingQueue(entries, region = KnowledgeRegion.ALTAI)
            .emptyNotice(revisit = false, regionalOnly = true, hasQuery = false)
        assertNull(region.switchToRevisit)
        assertEquals("В этом регионе список пуст. Сними фильтр региона.", region.message)
    }
}
