package ru.dikora.app.data.knowledge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeMasterRoadmapTest {

    private fun sampleEntry(
        id: String,
        title: String,
        category: KnowledgeCategory,
        summary: String,
        body: String = summary,
        scientificName: String? = null,
        regions: Set<KnowledgeRegion> = setOf(KnowledgeRegion.CENTRAL),
        imageAssetPath: String? = null
    ): KnowledgeEntry = KnowledgeEntry(
        article = KnowledgeArticle(
            id = id,
            title = title,
            category = category,
            summary = summary,
            body = body,
            imageAssetPath = imageAssetPath,
            regionalNotes = "Встречается в лесах и у водоёмов.",
            seasonalNotes = "Активен с весны до осени.",
            sourceTitle = "Test Source",
            sourceUrl = "https://example.org",
            sourceStatus = KnowledgeSourceStatus.VERIFIED,
            verifiedAt = 1766700000000L,
            isOfflineAvailable = true,
            catalogRevision = 42,
            regions = regions,
            scientificName = scientificName
        ),
        personal = KnowledgePersonalRecord(articleId = id)
    )

    @Test
    fun stage3_journalDraftIncludesTitleScienceRegionAndRiskNotice() {
        val fungi = sampleEntry(
            id = "fungi-boletus",
            title = "Белый гриб",
            category = KnowledgeCategory.FUNGI,
            summary = "Ценный трубчатый гриб хвойных и лиственных лесов.",
            scientificName = "Boletus edulis"
        ).article

        val draft = KnowledgeFieldIntegrations.buildJournalObservationDraft(
            article = fungi,
            region = KnowledgeRegion.NORTHWEST,
            noteSnippet = "Найден в сосновом бору у края просеки"
        )
        assertTrue(draft.title.contains("Белый гриб"))
        assertTrue(draft.title.contains("Boletus edulis"))
        assertTrue(draft.body.contains("Северо-Запад России"))
        assertTrue(draft.body.contains("Найден в сосновом бору"))
        assertTrue(draft.body.contains("Памятка безопасности"))
        assertEquals("fungi-boletus", draft.articleId)
    }

    @Test
    fun stage3_contextualAiPromptsReturnThreeItemsForEveryCategory() {
        KnowledgeCategory.entries.forEach { cat ->
            val article = sampleEntry("id-${cat.name}", "Тест ${cat.label}", cat, "Описание").article
            val prompts = KnowledgeFieldIntegrations.contextualAiPrompts(article)
            assertEquals("Expected 3 prompts for $cat", 3, prompts.size)
            assertTrue(prompts.all { it.chipLabel.isNotBlank() && it.promptText.contains(article.title) })
        }
    }

    @Test
    fun stage4_dichotomousKeyRanksExpectedSpeciesAndCapsHighRiskConfidence() {
        val entries = listOf(
            sampleEntry(
                id = "fungi-boletus",
                title = "Белый гриб",
                category = KnowledgeCategory.FUNGI,
                summary = "Трубчатый гриб с губкой под шляпкой, растёт в сосновом и берёзовом лесу, ножка без кольца.",
                scientificName = "Boletus edulis"
            ),
            sampleEntry(
                id = "fungi-fly-agaric",
                title = "Мухомор красный",
                category = KnowledgeCategory.FUNGI,
                summary = "Пластинчатый ядовитый гриб с кольцом и вольвой на ножке.",
                scientificName = "Amanita muscaria"
            )
        )

        val results = KnowledgeDichotomousKey.evaluate(
            entries = entries,
            domain = DichotomousDomain.FUNGI,
            selectedOptionIds = listOf("fungi_tubes", "fungi_clean_stem", "fungi_conifer"),
            region = KnowledgeRegion.CENTRAL
        )
        assertTrue(results.isNotEmpty())
        assertEquals("fungi-boletus", results.first().entry.article.id)
        assertTrue("High-risk fungi confidence must be capped at 85%", results.first().confidencePercent <= 85)
    }

    @Test
    fun stage4_visionSafetyGateEnforcesCeilingAndDisclaimerOnHighRiskCategories() {
        assertFalse(SafetyGatedUnavailableVisionClassifier.isModelInstalled)
        val gated = SafetyGatedUnavailableVisionClassifier.applySafetyGate(
            rawPredictions = listOf(VisionPrediction("fungi-boletus", "Boletus edulis", 99, false)),
            category = KnowledgeCategory.FUNGI
        )
        assertEquals(85, gated.first().confidencePercent)
        assertTrue(gated.first().safetyDisclaimerRequired)
    }

    @Test
    fun stage5_fastSearchIndexHandlesRussianPrefixStemmingAndLatin() {
        val entries = listOf(
            sampleEntry(
                id = "mammal-bear",
                title = "Бурый медведь",
                category = KnowledgeCategory.MAMMALS,
                summary = "Крупный всеядный хищник тайги.",
                scientificName = "Ursus arctos",
                regions = setOf(KnowledgeRegion.KAMCHATKA, KnowledgeRegion.EAST_SIBERIA),
                imageAssetPath = "knowledge/photos/test.webp"
            ),
            sampleEntry(
                id = "fish-pike",
                title = "Обыкновенная щука",
                category = KnowledgeCategory.FISH,
                summary = "Пресноводная хищная рыба озёр и рек.",
                scientificName = "Esox lucius"
            )
        )
        val index = KnowledgeFastSearchIndex(entries)
        assertEquals(2, index.stats().articleCount)

        val byStem = index.search("медведя", region = KnowledgeRegion.KAMCHATKA)
        assertEquals("mammal-bear", byStem.first().article.id)

        val byLatin = index.search("Esox")
        assertEquals("fish-pike", byLatin.first().article.id)
    }
}
