package ru.dikora.app.data.knowledge

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class HuntingRegionalNoticesExpansionTest {
    @Test fun crossRegionSameSpeciesKeepsDistinctExactWindows() {
        val wolf = huntingRuleNotices("mammals-wolf")
        assertEquals(setOf("RU-MOS", "RU-KGN", "RU-TYU"), wolf.map { it.regionId }.toSet())
        assertEquals(3, wolf.size)
        val minkMoscow = huntingRuleNotices("mammals-mink", "RU-MOS").single()
        val minkTyumen = huntingRuleNotices("mammals-mink", "RU-TYU").single()
        assertEquals("2026-10-15", minkMoscow.startOn)
        assertEquals("2026-11-01", minkTyumen.startOn)
        assertEquals("2027-02-28", minkTyumen.endOn)
        assertTrue(huntingRuleNotices("mammals-mink", "RU-KHM").isEmpty())
        assertTrue(huntingRuleNotices("mammals-mink", "RU-YAN").isEmpty())
        assertTrue(huntingRuleNotices("mammals-mink", "RU-KGN").isEmpty())
        assertTrue(huntingRuleNotices("mammals-roe-deer", "RU-TYU").isEmpty())
        assertTrue(huntingRuleNotices("mammals-roe-deer", "RU-KGN").isEmpty())
    }

    @Test fun datedNoticeAndUndatedTablesRemainDistinguished() {
        val kurganMoose = huntingRuleNotices("mammal-moose", "RU-KGN").single()
        assertEquals("2026-12-22", kurganMoose.publishedOn)
        assertEquals("2026-09-15", kurganMoose.startOn)
        assertEquals("2027-01-10", kurganMoose.endOn)
        assertEquals("https://animals.kurganobl.ru/about/news/13896/", kurganMoose.sourceUrl)
        assertEquals(HuntingNoticePeriod.PUBLISHED_WINDOW, kurganMoose.periodStatus(LocalDate.parse("2026-12-29")))
        assertEquals(HuntingNoticePeriod.HISTORICAL, kurganMoose.periodStatus(LocalDate.parse("2027-01-11")))
        val tyumenWolf = huntingRuleNotices("mammals-wolf", "RU-TYU").single()
        assertEquals("", tyumenWolf.publishedOn)
        assertEquals("2026-12-29", tyumenWolf.checkedOn)
        assertEquals(HuntingNoticePeriod.UNVERIFIED_DATE, tyumenWolf.periodStatus(LocalDate.parse("2026-12-29")))
        assertEquals(HuntingNoticePeriod.UNVERIFIED_DATE, tyumenWolf.periodStatus(LocalDate.parse("2027-08-01")))
        assertTrue(tyumenWolf.scope.contains("без ХМАО и ЯНАО"))
        assertTrue(tyumenWolf.limitation.contains("жеребьёвки"))
    }

    @Test fun separateMooseWindowsDoNotMergeOrEraseRestrictions() {
        val rows = huntingRuleNotices("mammal-moose", "RU-TYU")
        assertEquals(2, rows.size)
        val september = rows.single { it.startOn == "2026-09-01" }
        assertEquals("2026-09-30", september.endOn)
        assertTrue(september.limitation.contains("Взрослые самцы"))
        val winter = rows.single { it.startOn == "2026-09-15" }
        assertEquals("2027-01-10", winter.endOn)
        assertTrue(winter.limitation.contains("самок с приплодом текущего года"))
        assertTrue(winter.limitation.contains("1 особь за сезон"))
    }

    @Test fun historicalKurganCalendarDoesNotApplyToUnspecifiedSpecies() {
        val rows = huntingRuleNotices("mammals-wild-boar", "RU-KGN")
        assertEquals(1, rows.size)
        val boar = rows.single()
        assertEquals("2026-06-01", boar.startOn)
        assertEquals("2027-02-28", boar.endOn)
        assertTrue(boar.scope.contains("Общедоступные"))
        assertTrue(boar.limitation.contains("двух возрастных групп"))
        assertTrue(huntingRuleNotices("mammals-roe-deer", "RU-KGN").isEmpty())
        assertTrue(huntingRuleNotices("mammals-polecat", "RU-KGN").isEmpty())
    }

    @Test fun exactExpansionRowsAreScopedAndSourceBound() {
        val rows = regionalHuntingNoticeRows
        assertEquals(setOf("RU-KGN", "RU-TYU"), rows.map { it.regionId }.toSet())
        assertEquals(rows.size, rows.map { listOf(it.articleId, it.regionId, it.startOn, it.endOn) }.toSet().size)
        assertEquals(8, rows.count { it.regionId == "RU-KGN" })
        assertEquals(31, rows.count { it.regionId == "RU-TYU" })
        assertTrue(rows.all { it.checkedOn == "2026-12-29" })
        assertTrue(rows.all { LocalDate.parse(it.endOn) >= LocalDate.parse(it.startOn) })
        assertTrue(rows.all { it.sourceUrl.startsWith("https://animals.kurganobl.ru/") ||
            it.sourceUrl == "https://docs.mfcto.ru/api/file/654008ab-2d31-7cfe-595a-30719e3bbafa" })
        assertTrue(rows.none { it.articleId == "mammals-roe-deer" })
    }
}
