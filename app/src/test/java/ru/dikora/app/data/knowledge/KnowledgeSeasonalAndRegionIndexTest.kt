package ru.dikora.app.data.knowledge

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeSeasonalAndRegionIndexTest {
    private fun entry(
        id: String,
        title: String,
        category: KnowledgeCategory = KnowledgeCategory.MAMMALS,
        summary: String = "Подробное описание вида в естественной среде обитания на территории России.",
        regionalNotes: String = "",
        seasonalNotes: String = "",
        status: KnowledgeSourceStatus = KnowledgeSourceStatus.REFERENCE
    ) = KnowledgeEntry(
        KnowledgeArticle(
            id, title, category, summary, "", null,
            regionalNotes, seasonalNotes, "Источник", null, status, null, true, 1
        ),
        KnowledgePersonalRecord(id)
    )

    @Test fun seasonalRecommendationsRankCurrentSeasonAndExcludeWithdrawn() {
        val winter = entry("w1", "Следы на снегу", seasonalNotes = "Зимой хорошо читается на снегу в мороз")
        val summer = entry("s1", "Летний клещ", seasonalNotes = "Активен в июне и июле")
        val withdrawn = entry("x1", "Зимний архив", seasonalNotes = "Зима снег", status = KnowledgeSourceStatus.WITHDRAWN)
        val picks = seasonalKnowledgeRecommendations(listOf(summer, withdrawn, winter), KnowledgeSeason.WINTER, limit = 5)
        assertEquals(listOf("w1"), picks.map { it.article.id })
        assertEquals(KnowledgeSeason.WINTER, currentKnowledgeSeason(Calendar.DECEMBER))
        assertEquals(KnowledgeSeason.AUTUMN, currentKnowledgeSeason(Calendar.OCTOBER))
    }

    @Test fun inferRegionsExtractsExplicitRegionsAndIgnoresDisclaimers() {
        val kamchatka = entry("k1", "Нерка", regionalNotes = "Встречается на Камчатке и в реках Приморья")
        val disclaimer = entry("d1", "Ягоды", regionalNotes = "Российский ареал пока не подтверждён.")
        assertEquals(setOf(KnowledgeRegion.KAMCHATKA, KnowledgeRegion.PRIMORYE), inferRegionsFromText(kamchatka.article))
        assertTrue(inferRegionsFromText(disclaimer.article).isEmpty())
    }

    @Test fun hazardClassificationDistinguishesCautionRegulatedAndStandard() {
        val danger = entry("h1", "Гадюка обыкновенная", KnowledgeCategory.REPTILES, summary = "Ядовитая змея, укус опасен.")
        val law = entry("r1", "Правила лова", KnowledgeCategory.REGULATIONS, summary = "Нерестовый запрет и ограничения.")
        val info = entry("i1", "Берёза повислая", KnowledgeCategory.PLANTS, summary = "Распространённое лиственное дерево лесов.")
        assertEquals(KnowledgeFieldHazard.HIGH_CAUTION, classifyKnowledgeHazard(danger.article))
        assertEquals(KnowledgeFieldHazard.REGULATED, classifyKnowledgeHazard(law.article))
        assertEquals(KnowledgeFieldHazard.STANDARD, classifyKnowledgeHazard(info.article))
    }

    @Test fun fieldQuizBuildsValidFourOptionQuestionsOffline() {
        val entries = listOf(
            entry("a1", "Бурый медведь", KnowledgeCategory.MAMMALS),
            entry("a2", "Рысь обыкновенная", KnowledgeCategory.MAMMALS),
            entry("a3", "Лось европейский", KnowledgeCategory.MAMMALS),
            entry("a4", "Лисица обыкновенная", KnowledgeCategory.MAMMALS),
            entry("a5", "Заяц-беляк", KnowledgeCategory.MAMMALS)
        )
        val questions = buildFieldQuizQuestions(entries, maxQuestions = 3, seed = 7)
        assertEquals(3, questions.size)
        questions.forEach { q ->
            assertEquals(4, q.options.size)
            assertEquals(4, q.options.toSet().size)
            assertEquals(q.article.title, q.options[q.correctIndex])
        }
    }
}
