package ru.dikora.app.data.knowledge

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class HuntingYamalRegionalNoticesTest {
    @Test fun exactSpeciesWindowsAndNoticeSources() {
        val expected = mapOf(
            "mammal-brown-bear" to ("2026-08-01" to "2026-12-31"),
            "mammals-wolf" to ("2026-08-01" to "2027-03-31"),
            "birds-willow-ptarmigan" to ("2026-08-15" to "2027-04-20"),
            "mammal-moose" to ("2026-09-15" to "2027-01-10"),
        )
        assertEquals(4, yamalRegionalHuntingNoticeRows.size)
        assertEquals(expected, yamalRegionalHuntingNoticeRows.associate { it.articleId to (it.startOn to it.endOn) })
        expected.forEach { (id, dates) ->
            val row = huntingRuleNotices(id, "RU-YAN").single()
            assertEquals(dates.first, row.startOn)
            assertEquals(dates.second, row.endOn)
            assertEquals("2026-12-29", row.checkedOn)
            assertTrue(row.limitation.contains("не подтверждены"))
            assertEquals(if (id == "mammal-moose") "2026-09-15" else "2026-07-30", row.publishedOn)
            assertEquals(if (id == "mammal-moose") "https://max.ru/id8901010954_gos/AaCkcJO3R-U" else "https://max.ru/id8901017195_gos/AZ-xtkepH6A", row.sourceUrl)
        }
        assertTrue(huntingRuleNotices("birds-rock-ptarmigan", "RU-YAN").isEmpty())
        assertTrue(huntingRuleNotices("mammals-mink", "RU-YAN").isEmpty())
    }

    @Test fun mooseRequirementAndCalendarAreNotPermission() {
        val moose = huntingRuleNotices("mammal-moose", "RU-YAN").single()
        assertTrue(moose.limitation.contains("разрешение") && moose.limitation.contains("10 дней"))
        assertEquals(HuntingNoticePeriod.UNVERIFIED_DATE, moose.periodStatus(LocalDate.parse("2026-09-14")))
        assertEquals(HuntingNoticePeriod.PUBLISHED_WINDOW, moose.periodStatus(LocalDate.parse("2027-01-10")))
        assertEquals(HuntingNoticePeriod.HISTORICAL, moose.periodStatus(LocalDate.parse("2027-01-11")))
        assertTrue(huntingRuleNotices("mammal-moose", "RU-TYU").none { it == moose })
    }
}
