package ru.dikora.app.data.ai

import org.junit.Assert.*
import org.junit.Test

class FishingMethodsGuideTest {
    private val launch = AiLaunchContext()
    private val question = "Объясни по-русски разницу между спиннингом и поплавочной удочкой"

    @Test fun directQuestionHasGroundedDifferenceAndSources() {
        val answered = requireNotNull(findFishingMethodsGuide(question, AiMode.LOCAL, launch))
        assertEquals(AiProviderType.DETERMINISTIC_CORE, answered.providerAttribution)
        assertFalse(answered.insufficientData)
        assertTrue(answered.text.contains("проводкой"))
        assertTrue(answered.text.contains("поклёвку"))
        assertTrue(answered.text.contains("dec.ny.gov"))
        assertTrue(answered.text.contains("takemefishing.org"))
        assertTrue(answered.sources.isEmpty())
    }

    @Test fun paraphraseAndMissingReferenceNeverInvent() {
        val paraphrase = "Чем поплавочная оснастка отличается от спиннинга?"
        assertNotNull(findFishingMethodsGuide(paraphrase, AiMode.KNOWLEDGE, launch))
        val missing = requireNotNull(findFishingMethodsGuide(paraphrase, AiMode.LOCAL, launch, reference = null))
        assertTrue(missing.insufficientData)
        assertTrue(missing.text.contains("не буду угадывать", ignoreCase = true))
        assertFalse(missing.text.contains("https://"))
    }

    @Test fun legalPriceAndPersonalScopesAreNotHijacked() {
        assertNull(findFishingMethodsGuide("Сравни запреты на поплавок и спиннинг", AiMode.LOCAL, launch))
        assertNull(findFishingMethodsGuide("Сравни цены спиннинга и поплавочной удочки", AiMode.LOCAL, launch))
        assertNull(findFishingMethodsGuide("Как настроить спиннинг?", AiMode.LOCAL, launch))
        assertNull(findFishingMethodsGuide(question, AiMode.DATA, launch))
        assertNull(findFishingMethodsGuide(question, AiMode.LOCAL, AiLaunchContext(AiModule.KNOWLEDGE, "article")))
    }
}
