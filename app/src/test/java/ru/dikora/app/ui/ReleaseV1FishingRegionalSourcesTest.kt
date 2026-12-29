package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingRegionalSourcesTest {
    @Test fun centralRegionalSourcesHaveExactCoverageAndNoDuplicateIds() {
        assertEquals(76, releaseV1MoscowRegionalRows.size)
        assertEquals(16, releaseV1MoscowRegionalRows.map { it.region }.toSet().size)
        assertEquals(76, releaseV1MoscowRegionalRows.map { it.id }.toSet().size)
        assertTrue(releaseV1MoscowRegionalRows.all { it.publishedOn == null && it.sourceUrl.startsWith("https://moktu.fish.gov.ru/activities/rybookhrana/vnimanie-nerest/") })
        assertTrue(releaseV1MoscowRegionalRows.all { it.water.isNotBlank() && !it.period.isNullOrBlank() })
        assertTrue(releaseV1MoscowRegionalRows.all { it.primarySourceUrl?.startsWith("https://fish.gov.ru/wp-content/uploads/2025/11/") == true && !it.primaryClause.isNullOrBlank() })
        assertEquals("п. 47.22", releaseV1MoscowRegionalRows.single { it.id == "tula-don-zander" }.primaryClause)
        assertEquals("п. 47.21", releaseV1MoscowRegionalRows.single { it.id == "tula-don-pike" }.primaryClause)
        assertTrue(releaseV1FishingRulesFor("fish-pike", ReleaseV1FishingRegion.OTHER).isEmpty())
    }
    @Test fun adjacentRegionsHaveDifferentWinterAndSpeciesRules() {
        fun rows(id: String, region: ReleaseV1FishingRegion) = releaseV1FishingRulesFor(id, region)
        assertEquals("1 октября — 1 апреля", rows("fish-pike", ReleaseV1FishingRegion.KALUGA).single { it.id == "kaluga-winter" }.period)
        assertEquals("1 октября — 30 апреля", rows("fish-pike", ReleaseV1FishingRegion.BELGOROD).single { it.id == "belgorod-winter" }.period)
        assertEquals("1 января — 30 января", rows("fish-burbot", ReleaseV1FishingRegion.TAMBOV).single { it.id == "tambov-burbot" }.period)
        assertFalse(rows("fish-pike", ReleaseV1FishingRegion.TAMBOV).any { it.id == "tambov-burbot" })
        assertEquals(setOf("12 марта — 20 апреля", "22 марта — 30 апреля"), rows("fish-pike", ReleaseV1FishingRegion.TVER).filter { it.id.startsWith("tver-pike-") }.map { it.period }.toSet())
        assertTrue(rows("fish-pike", ReleaseV1FishingRegion.TULA).single { it.id == "tula-don-pike" }.water.contains("Только водоёмы бассейна Дона"))
        assertFalse(rows("fish-roach", ReleaseV1FishingRegion.TULA).any { it.id == "tula-don-pike" })
    }
    @Test fun explicitNewOrdersKeepAbsoluteYearsAndGeography() {
        assertEquals(6, releaseV1VolgaOrderRows.size)
        val pike = releaseV1FishingRulesFor("fish-pike", ReleaseV1FishingRegion.ASTRAKHAN).single { it.id == "astrakhan-693-pike" }
        assertEquals("11 декабря 2026 — 15 февраля 2027", pike.period)
        assertTrue(pike.sourceUrl.endsWith("693.pdf"))
        val roach = releaseV1FishingRulesFor("fish-roach", ReleaseV1FishingRegion.ASTRAKHAN)
        assertEquals(setOf("1 января 2026 — 31 декабря 2026", "1 января 2027 — 31 декабря 2027"), roach.map { it.period }.toSet())
        assertTrue(roach.all { it.water.contains("семи районов") })
        assertTrue(releaseV1FishingRulesFor("fish-roach", ReleaseV1FishingRegion.KALMYKIA).isEmpty())
        val caspian = releaseV1FishingRulesFor("fish-perch-eu", ReleaseV1FishingRegion.CASPIAN).single()
        assertEquals("caspian-570-area", caspian.id)
        assertTrue(caspian.water.contains("26 точек"))
        assertTrue(caspian.sourceUrl.endsWith("570.pdf"))
    }
}
