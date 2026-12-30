package ru.dikora.app.data.knowledge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeDichotomousKeyPrecisionTest {

    private fun entry(
        id: String,
        category: KnowledgeCategory,
        title: String = "Тестовая карточка",
        summary: String = "",
        body: String = "",
        synonyms: Set<String> = emptySet(),
        subjects: Set<String> = emptySet(),
        archived: Boolean = false,
    ) = KnowledgeEntry(
        article = KnowledgeArticle(
            id = id,
            title = title,
            category = category,
            summary = summary,
            body = body,
            imageAssetPath = null,
            regionalNotes = "",
            seasonalNotes = "",
            sourceTitle = "Синтетическая запись для проверки поиска",
            sourceUrl = null,
            sourceStatus = KnowledgeSourceStatus.REFERENCE,
            verifiedAt = null,
            isOfflineAvailable = true,
            catalogRevision = 42,
            isArchived = archived,
            synonyms = synonyms,
            subjects = subjects,
        ),
        personal = KnowledgePersonalRecord(articleId = id),
    )

    private fun find(
        domain: DichotomousDomain,
        option: String,
        vararg entries: KnowledgeEntry,
    ) = KnowledgeDichotomousKey.evaluate(entries.toList(), domain, listOf(option))
        .map { it.entry.article.id }

    @Test
    fun shortRootsRequireWholeTokensAndLongerPhraseStemsRemainBounded() {
        val unrelated = mapOf(
            "ел" to "белый",
            "пн" to "крупный",
            "лос" to "полосы",
            "уж" to "уже",
            "ус" to "условия",
            "сом" to "сомнение",
            "сиг" to "сигнал",
            "бор" to "борьба",
            "пор" to "порода",
            "лис" to "лист",
            "ил" to "иллюстрация",
            "бел" to "белый",
        )
        for ((keyword, token) in unrelated) {
            assertFalse("$keyword must not match $token",
                KnowledgeDichotomousKey.matchesDichotomousKeyword(listOf(token), keyword))
        }
        assertTrue(KnowledgeDichotomousKey.matchesDichotomousKeyword(listOf("сом"), "сом"))
        assertTrue(KnowledgeDichotomousKey.matchesDichotomousKeyword(listOf("лапа", "без", "когтей"), "без когт"))
        assertFalse(KnowledgeDichotomousKey.matchesDichotomousKeyword(listOf("лапа", "с", "когтями"), "без когт"))
    }

    @Test
    fun coniferAndWoodQueriesRejectUnrelatedWords() {
        val unrelated = entry(
            "unrelated", KnowledgeCategory.FUNGI,
            summary = "Крупный белый объект, определение по телу, борьба с сорняками.",
        )
        val explicit = entry("explicit", KnowledgeCategory.FUNGI, summary = "Ельник.")
        assertEquals(listOf("explicit"), find(DichotomousDomain.FUNGI, "fungi_conifer", unrelated, explicit))
        assertTrue(find(DichotomousDomain.FUNGI, "fungi_wood", unrelated).isEmpty())
    }

    @Test
    fun fishQuerySeparatesUnrelatedWordsAndDoesNotUseTopicTagsAsTraits() {
        val unrelated = entry("unrelated", KnowledgeCategory.FISH,
            summary = "Статус стабильный, сомнение, условия, сигнал.",
            subjects = setOf("усики"))
        val explicit = entry("explicit", KnowledgeCategory.FISH, summary = "Усики.")
        assertEquals(listOf("explicit"), find(DichotomousDomain.FISH, "fish_barbels", unrelated, explicit))
    }

    @Test
    fun existingAliasSetCanMatchWithoutAnUnrelatedSubstring() {
        val unrelated = entry("unrelated", KnowledgeCategory.MAMMALS, summary = "Тёмные полосы, лососевые.")
        val alias = entry("alias", KnowledgeCategory.MAMMALS, synonyms = setOf("Лось"))
        assertEquals(listOf("alias"), find(DichotomousDomain.TRACKS, "track_hoof", unrelated, alias))
    }

    @Test
    fun phraseCannotBeAssembledAcrossArticleFieldsOrIndividualAliases() {
        val acrossFields = entry("fields", KnowledgeCategory.TRACKS, summary = "Без", body = "когтей")
        val acrossAliases = entry("aliases", KnowledgeCategory.TRACKS, synonyms = setOf("Без", "когтей"))
        val sameField = entry("one", KnowledgeCategory.TRACKS, summary = "Без когтей")
        assertEquals(listOf("one"), find(DichotomousDomain.TRACKS, "track_paw_noclaws",
            acrossFields, acrossAliases, sameField))
    }

    @Test
    fun exactShortTitleKeywordAndExistingDomainFiltersArePreserved() {
        val unrelated = entry("unrelated", KnowledgeCategory.REPTILES, summary = "Уже нужно отойти.")
        val explicit = entry("explicit", KnowledgeCategory.REPTILES, title = "Уж")
        val archived = entry("archived", KnowledgeCategory.REPTILES, title = "Уж", archived = true)
        val otherDomain = entry("other", KnowledgeCategory.FISH, title = "Уж")
        assertEquals(listOf("explicit"), find(DichotomousDomain.REPTILES, "reptile_yellow_ears",
            unrelated, explicit, archived, otherDomain))
    }

    @Test
    fun highRiskSearchRetainsWarningsAndExistingConfidenceCeiling() {
        assertTrue(DichotomousDomain.FUNGI.safetyWarning.orEmpty().contains("Никогда не определяйте съедобность"))
        assertTrue(DichotomousDomain.REPTILES.safetyWarning.orEmpty().contains("Не приближайтесь"))
        assertTrue(DichotomousDomain.TRACKS.safetyWarning.orEmpty().isNotBlank())
        val fixture = entry("fixture", KnowledgeCategory.FUNGI, summary = "Трубчатый, ножка, хвойный")
        val result = KnowledgeDichotomousKey.evaluate(
            listOf(fixture), DichotomousDomain.FUNGI,
            listOf("fungi_tubes", "fungi_clean_stem", "fungi_conifer"),
        ).single()
        assertTrue(result.confidencePercent <= 85)
    }
}
