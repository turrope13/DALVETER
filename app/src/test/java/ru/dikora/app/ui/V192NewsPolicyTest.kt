package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class V192NewsPolicyTest {
    private val federal = listOf("digital-atlas", "winter-travel-road-report", "federal-fishing-compliance")

    @Test fun regionIdsMatchExactSubjectsAndNeverInferWholeBasinOrMoscowCity() {
        fun ids(region: String?) = releaseV2NewsForRegion(region).map { it.id }
        assertEquals(federal, ids(null))
        assertEquals(federal, ids("RU-MOW"))
        assertEquals(federal, ids("RU-KAM"))
        assertEquals(federal, ids("UNKNOWN"))
        assertEquals(federal + "moscow-oblast-waterways", ids("RU-MOS"))
        assertEquals(federal + "astrakhan-checks", ids("RU-AST"))
        assertEquals(federal + "hunt-legal-education", ids("RU-TA"))
        assertEquals(federal + "north-ossetia-fishing-signs", ids("RU-SE"))
        assertEquals(federal + "kaliningrad-fishing-control", ids("RU-KGD"))
        assertEquals(federal + "irkutsk-ice-crossings", ids("RU-IRK"))
        assertEquals(federal + "amur-water-safety-proposal", ids("RU-AMU"))
        assertEquals(federal + "kalmykia-winter-family-safety", ids("RU-KL"))
        for (region in listOf("RU-PRI", "RU-KHA")) assertEquals(federal + "far-east-rules", ids(region))
        assertEquals(federal + listOf("far-east-rules", "north-digital-fishing-proposal"), ids("RU-SAK"))
        assertEquals(federal + "lena-pillars-winter-access", ids("RU-SA"))
        assertEquals(federal + "baikal-park-winter-routes", ids("RU-BU"))
        for (region in listOf("RU-ARK", "RU-MUR", "RU-MAG")) {
            assertEquals(federal + "north-digital-fishing-proposal", ids(region))
        }
        // The park's name is not its geographic subject and the proposal is not nationwide.
        assertEquals(federal, ids("RU-ZAB"))
        assertEquals(federal, ids("RU-KO"))
    }

    @Test fun scopeThenEditorialImportanceThenDateThenIdControlsOrder() {
        val base = releaseV2OfficialNews.first { it.scope == ReleaseV2NewsScope.FEDERAL }
        val regional = releaseV2OfficialNews.first { it.id == "far-east-rules" }
        val entries = listOf(
            regional.copy(publishedOn="2026-12-30"),
            base.copy(id="b", priority=ReleaseV2NewsPriority.SERVICE, publishedOn="2026-12-20"),
            base.copy(id="advisory-newest", priority=ReleaseV2NewsPriority.ADVISORY, publishedOn="2026-12-31"),
            base.copy(id="rules-oldest", priority=ReleaseV2NewsPriority.RULES, publishedOn="2026-11-01"),
            base.copy(id="a", priority=ReleaseV2NewsPriority.SERVICE, publishedOn="2026-12-20"),
            base.copy(id="service-older", priority=ReleaseV2NewsPriority.SERVICE, publishedOn="2026-12-01"),
        )
        assertEquals(listOf("rules-oldest","a","b","service-older","advisory-newest","far-east-rules"),
            releaseV2NewsForRegion("RU-PRI", entries).map { it.id })
    }

    @Test fun everyEntryHasConsistentScopeEvidenceAndDatedSource() {
        val rows=releaseV2OfficialNews
        assertEquals(15,rows.size)
        assertEquals(rows.size,rows.map { it.url }.distinct().size)
        assertTrue(rows.all { it.publishedOn<=it.checkedOn && it.checkedOn<=RELEASE_V2_NEWS_EDITION })
        assertTrue(rows.all { (it.scope==ReleaseV2NewsScope.FEDERAL)==it.regionIds.isEmpty() })
        assertTrue(rows.all { it.url.startsWith("https://") })
        assertTrue(rows.first { it.id=="moscow-oblast-waterways" }.summary.contains("ещё не подтверждены"))
        assertTrue(rows.flatMap { it.regionIds }.all { ru.dikora.app.data.profile.HomeRegionCatalog.find(it) != null })
        assertEquals(ReleaseV2NewsKind.PROPOSAL, rows.single { it.id=="amur-water-safety-proposal" }.kind)
        assertEquals(ReleaseV2NewsKind.SAFETY, rows.single { it.id=="irkutsk-ice-crossings" }.kind)
        assertEquals(ReleaseV2NewsKind.REPORT, rows.single { it.id=="winter-travel-road-report" }.kind)
        assertEquals("2026-12-31",rows.single { it.id=="digital-atlas" }.checkedOn)
        assertEquals("2027-01-01",rows.single { it.id=="north-ossetia-fishing-signs" }.checkedOn)
        val lena = rows.single { it.id == "lena-pillars-winter-access" }
        val baikal = rows.single { it.id == "baikal-park-winter-routes" }
        val north = rows.single { it.id == "north-digital-fishing-proposal" }
        assertEquals(setOf("RU-SA"), lena.regionIds)
        assertEquals(setOf("RU-BU"), baikal.regionIds)
        assertEquals(setOf("RU-ARK", "RU-MUR", "RU-MAG", "RU-SAK"), north.regionIds)
        assertEquals(ReleaseV2NewsKind.PROPOSAL, north.kind)
        assertEquals(ReleaseV2NewsPriority.SERVICE, north.priority)
        assertEquals(ReleaseV2NewsKind.SAFETY, baikal.kind)
        assertEquals(ReleaseV2NewsPriority.ADVISORY, lena.priority)
        assertEquals(ReleaseV2NewsPriority.ADVISORY, baikal.priority)
        assertEquals("2026-12-08", lena.publishedOn)
        assertEquals("2026-12-07", baikal.publishedOn)
        assertEquals("2026-12-07", north.publishedOn)
        assertTrue(listOf(lena, baikal, north).all { it.scope == ReleaseV2NewsScope.REGIONAL && it.checkedOn == RELEASE_V2_NEWS_EDITION })
        assertTrue(north.summary.contains("не новые обязанности"))
        assertTrue(lena.summary.contains("На дату сообщения"))
        assertTrue(baikal.summary.contains("на дату сообщения"))
    }
}
