package ru.dikora.app.data.knowledge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeDomainProfilesTest {
    private fun entry(id: String, title: String, category: KnowledgeCategory, summary: String = "") = KnowledgeEntry(
        KnowledgeArticle(id, title, category, summary, "", null, "", "", "Источник", null, KnowledgeSourceStatus.REFERENCE, null, true, 1),
        KnowledgePersonalRecord(id)
    )

    @Test fun mushroomPassportDetectsLookalikesAndLatinFallback() {
        val boletus = entry("f1", "Белый гриб", KnowledgeCategory.FUNGI, "Трубчатый гриб в хвойном лесу")
        val bitter = entry("f2", "Желчный гриб", KnowledgeCategory.FUNGI, "Горький двойник белого гриба")
        val passport = fungiPassportFor(boletus.article)
        assertEquals("Трубчатый", passport.hymenophore)
        assertEquals("Boletus edulis", passport.latinFallback)
        val twins = findMushroomLookalikes(boletus.article, listOf(boletus, bitter))
        assertEquals(listOf("f2"), twins.map { it.article.id })
    }

    @Test fun fishPassportClassifiesPredatorPeacefulAndWinter() {
        val pike = entry("fish-1", "Щука", KnowledgeCategory.FISH, "Хищная рыба рек и озёр, ловится зимой подо льдом")
        val bream = entry("fish-2", "Лещ", KnowledgeCategory.FISH, "Мирная донная рыба")
        assertTrue(matchesDomainQuickFilter(pike, DomainQuickFilter.FISH_PREDATOR))
        assertTrue(matchesDomainQuickFilter(pike, DomainQuickFilter.FISH_WINTER))
        assertTrue(matchesDomainQuickFilter(bream, DomainQuickFilter.FISH_PEACEFUL))
    }

    @Test fun mammalAndTrackLinkBidirectionallyAndFlagSafety() {
        val bear = entry("m-bear", "Бурый медведь", KnowledgeCategory.MAMMALS, "Крупный хищник, зимой в берлоге")
        val fox = entry("m-fox", "Лисица обыкновенная", KnowledgeCategory.MAMMALS, "Хищник лесов и полей")
        val foxTrack = entry("t-fox", "Следы лисицы", KnowledgeCategory.TRACKS, "Цепочка следов на снегу")
        val bearPassport = mammalPassportFor(bear.article)
        assertTrue(bearPassport.isHighCaution)
        assertNotNull(bearPassport.encounterProtocol)
        assertEquals("t-fox", findLinkedTrackOrMammal(fox.article, listOf(fox, foxTrack))?.article?.id)
        assertEquals("m-fox", findLinkedTrackOrMammal(foxTrack.article, listOf(fox, foxTrack))?.article?.id)
    }

    @Test fun birdAndPlantPassportsAndFiltersWorkOffline() {
        val eagle = entry("b1", "Орлан-белохвост", KnowledgeCategory.BIRDS, "Крупная хищная птица у водоёмов")
        val hogweed = entry("p1", "Борщевик Сосновского", KnowledgeCategory.PLANTS, "Опасное растение, вызывает ожог кожи")
        assertTrue(matchesDomainQuickFilter(eagle, DomainQuickFilter.BIRD_PREDATOR))
        assertTrue(matchesDomainQuickFilter(eagle, DomainQuickFilter.BIRD_WATERFOWL))
        assertTrue(matchesDomainQuickFilter(hogweed, DomainQuickFilter.PLANT_CAUTION))
    }

    @Test fun reptileLookalikesAndArthropodSafetyWorkOffline() {
        val viper = entry("r1", "Гадюка обыкновенная", KnowledgeCategory.REPTILES, "Ядовитая змея лесных полян")
        val grassSnake = entry("r2", "Уж обыкновенный", KnowledgeCategory.REPTILES, "Неядовитая змея у воды")
        val tick = entry("a1", "Таёжный клещ", KnowledgeCategory.ARACHNIDS, "Опасный переносчик инфекций весной")
        assertTrue(reptileAmphibianPassportFor(viper.article).isVenomousOrCaution)
        assertEquals(listOf("r2"), findReptileLookalikes(viper.article, listOf(viper, grassSnake)).map { it.article.id })
        assertTrue(arthropodPassportFor(tick.article).isBitingOrHazard)
    }
}
