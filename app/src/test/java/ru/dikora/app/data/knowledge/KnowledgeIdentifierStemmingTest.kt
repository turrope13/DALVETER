package ru.dikora.app.data.knowledge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeIdentifierStemmingTest {
    private fun entry(id: String, summary: String, body: String = "") = KnowledgeEntry(
        KnowledgeArticle(
            id, "Тестовый вид", KnowledgeCategory.FUNGI, summary, body, null,
            "", "", "Тест", null, KnowledgeSourceStatus.REFERENCE, null, true, 1
        ),
        KnowledgePersonalRecord(id)
    )

    @Test fun identifierMatchesInflectedRussianTraitsAndComputesConfidence() {
        val mushroom = entry("m1", "Гриб с красной шляпкой и белым хвостом ножки в хвойном лесу")
        val result = identifyKnowledgeCandidates(
            listOf(mushroom),
            "красная шляпка, белый хвост, болото",
            KnowledgeCategory.FUNGI,
            null
        ).single()
        assertEquals(listOf("красная шляпка", "белый хвост"), result.matchedTraits)
        assertEquals(listOf("болото"), result.unconfirmedTraits)
        assertEquals(66, result.matchConfidencePercent)
    }

    @Test fun identifierStillBlocksShortSubstringAndCrossFieldMatches() {
        val word = entry("f1", "Сомнение на маршруте")
        assertTrue(identifyKnowledgeCandidates(listOf(word), "сом", null, null).isEmpty())

        val split = entry("f2", "Красная", "шляпка")
        assertTrue(identifyKnowledgeCandidates(listOf(split), "красная шляпка", null, null).isEmpty())
    }
}
