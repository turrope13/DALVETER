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

    @Test fun comparisonWithPunctuationAndNonBreakingSpaceUsesGuide() {
        val query = "ЧЕМ «СПИННИНГ» отличается от «ПОПЛАВОЧНОЙ\u00A0УДОЧКИ»?"
        val answer = requireNotNull(findFishingMethodsGuide(query, AiMode.LOCAL, launch))
        assertEquals(AiProviderType.DETERMINISTIC_CORE, answer.providerAttribution)
        assertTrue(answer.text.contains("https://dec.ny.gov/things-to-do/freshwater-fishing/learn-to-fish/tips-skills/basics"))
        assertTrue(answer.text.contains("https://www.takemefishing.org/how-to-fish/fishing-with-lures/cast-and-retrieve-fishing/"))
    }

    @Test fun comparisonDoesNotMatchInsideLargerWord() {
        val nonMatches = listOf(
            "Зачем сравнивать_спиннинг с поплавком?",
            "Чем xспиннинг отличается от поплавка?",
            "Чем 𐐀спиннинг отличается от поплавка?",
            "Чем спиннинг2 отличается от поплавка?",
            "Чем спиннинг\u0301 отличается от поплавка?",
            "Чем спиннинг отличается от суперпоплавка?",
            "Неотличим спиннинг от поплавка?"
        )
        nonMatches.forEach { assertNull(it, findFishingMethodsGuide(it, AiMode.LOCAL, launch)) }
    }

    @Test fun unicodePunctuationDoesNotBypassPriceAndRegulationExclusions() {
        val exclusions = listOf(
            "СРАВНИ «ЦЕНЫ» спиннинга и поплавочной удочки",
            "Чем «ЗАПРЕТЫ» на поплавок отличаются от запретов на спиннинг?",
            "Спиннинг или поплавок: что «КУПИТЬ»?"
        )
        exclusions.forEach { assertNull(it, findFishingMethodsGuide(it, AiMode.KNOWLEDGE, launch)) }
    }

    @Test fun cheaperQuestionDoesNotUseMethodsGuide() {
        assertNull(findFishingMethodsGuide("Что дешевле: спиннинг или поплавок?", AiMode.LOCAL, launch))
    }

    @Test fun explicitCostQuestionDoesNotUseMethodsGuide() {
        assertNull(findFishingMethodsGuide("Сколько стоит спиннинг или поплавок?", AiMode.LOCAL, launch))
    }

    @Test fun methodsComparisonsStillUseGuideWithOrAndOrdinaryUseOfStoit() {
        assertNotNull(findFishingMethodsGuide("Спиннинг или поплавок?", AiMode.LOCAL, launch))
        assertNotNull(findFishingMethodsGuide(
            "Чем спиннинг отличается от поплавка, если поплавок стоит на месте?", AiMode.LOCAL, launch
        ))
    }
}
