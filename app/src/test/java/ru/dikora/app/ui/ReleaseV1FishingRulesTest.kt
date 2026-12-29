package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingRulesTest {
    @Test fun eightOfficialBasinsAreSourceDirectoryNotPermissions() {
        assertEquals(8, releaseV1FishingBasinSources.size)
        assertEquals(8, releaseV1FishingBasinSources.map { it.url }.toSet().size)
        assertTrue(releaseV1FishingBasinSources.all { it.url.startsWith("https://fish.gov.ru/") })
    }
    @Test fun exactSpeciesAndRegionScopeNeverLeaksSpeciesRule() {
        val burbot = releaseV1FishingRulesFor("fish-burbot", ReleaseV1FishingRegion.MOSCOW)
        assertTrue(burbot.any { it.id == "moscow-burbot" && it.period == "15 декабря — 15 января" })
        val pike = releaseV1FishingRulesFor("fish-pike", ReleaseV1FishingRegion.MOSCOW)
        assertFalse(pike.any { it.id == "moscow-burbot" })
        assertTrue(pike.any { it.id == "moscow-other" })
        assertTrue(releaseV1FishingRulesFor("fish-burbot", ReleaseV1FishingRegion.OTHER).isEmpty())
    }
    @Test fun regionRestrictionsRemainExplicitlyScopedAndAdvisory() {
        val fish = releaseV1FishingRulesFor("fish-whitefish", ReleaseV1FishingRegion.MURMANSK)
        assertTrue(fish.any { it.id == "murmansk-67.8" && it.water.contains("Княжегуб") })
        assertTrue(fish.all { it.sourceUrl.startsWith("https://murmansk.fish.gov.ru/") })
        val sakhalin = releaseV1FishingRulesFor("fish-pink-salmon", ReleaseV1FishingRegion.SAKHALIN)
        assertEquals(1, sakhalin.size)
        assertNull(sakhalin.single().period)
    }
}
