package ru.dikora.app.data.knowledge

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class HuntingRuleNoticesTest {
    @Test fun exactSpeciesAndRegionOnly() {
        val wolf = huntingRuleNotices("mammals-wolf", "RU-MOS").single()
        assertEquals("RU-MOS", wolf.regionId)
        assertEquals("2026-08-01", wolf.startOn)
        assertEquals("2027-03-31", wolf.endOn)
        assertEquals(wolf, huntingRuleNotices("mammals-wolf", "RU-MOS").single())
        assertTrue(huntingRuleNotices("mammals-wolf", "RU-MOW").isEmpty())
        assertTrue(huntingRuleNotices("Волк").isEmpty())
        assertTrue(huntingRuleNotices("tracks-wolf-sign").isEmpty())
        assertTrue(huntingRuleNotices("fish-perch-eu").isEmpty())
    }

    @Test fun datedNoticeDoesNotRollOverOrInferPermission() {
        val wolf = huntingRuleNotices("mammals-wolf", "RU-MOS").single()
        assertEquals(HuntingNoticePeriod.PUBLISHED_WINDOW, wolf.periodStatus(LocalDate.parse("2026-08-01")))
        assertEquals(HuntingNoticePeriod.PUBLISHED_WINDOW, wolf.periodStatus(LocalDate.parse("2027-03-31")))
        assertEquals(HuntingNoticePeriod.HISTORICAL, wolf.periodStatus(LocalDate.parse("2027-04-01")))
        assertEquals(HuntingNoticePeriod.HISTORICAL, wolf.periodStatus(LocalDate.parse("2027-08-01")))
        assertEquals(HuntingNoticePeriod.NOT_YET, wolf.periodStatus(LocalDate.parse("2026-07-31")))
        assertEquals(HuntingNoticePeriod.UNVERIFIED_DATE, wolf.periodStatus(LocalDate.parse("2026-07-30")))
    }

    @Test fun sourceScopeAndLimitsRemainAttached() {
        val hare = huntingRuleNotices("mammals-mountain-hare", "RU-MOS").single()
        assertEquals("2026-07-31", hare.publishedOn)
        assertEquals("2026-12-29", hare.checkedOn)
        assertTrue(hare.sourceUrl.startsWith("https://klh.mosreg.ru/"))
        assertTrue(hare.scope.contains("Общедоступные"))
        assertTrue(hare.limitation.contains("1 особь"))
        assertTrue(huntingRuleNotices("mammal-eurasian-beaver", "RU-MOS").single().limitation.contains("не уточнён"))
        assertEquals(HuntingNoticePeriod.UNVERIFIED_DATE,
            hare.copy(startOn = "2026-02-30").periodStatus(LocalDate.parse("2026-12-29")))
        assertEquals(HuntingNoticePeriod.UNVERIFIED_DATE,
            hare.copy(endOn = "2026-01-01").periodStatus(LocalDate.parse("2026-12-29")))
    }

    @Test fun seedContainsOnlyExplicitNoticeLinks() {
        val ids = listOf("mammals-wolf", "mammal-red-fox", "mammals-raccoon-dog",
            "mammals-mountain-hare", "mammals-brown-hare", "mammal-eurasian-beaver",
            "mammals-squirrel", "mammals-stoat", "mammals-weasel", "mammals-pine-marten",
            "mammals-mink")
        val notices = ids.flatMap { huntingRuleNotices(it, "RU-MOS") }
        assertEquals(11, notices.size)
        assertEquals(11, notices.map { it.articleId }.toSet().size)
        assertEquals(setOf("RU-MOS"), notices.map { it.regionId }.toSet())
        assertTrue(notices.all { it.sourceUrl == notices.first().sourceUrl })
    }
}
