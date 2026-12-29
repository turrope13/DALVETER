package ru.dikora.app.data.knowledge

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class HuntingFurtherRegionalNoticesTest {
    @Test fun exactNewRegionsAndSources() {
        val rows = furtherRegionalHuntingNoticeRows
        assertEquals(21, rows.size)
        assertEquals(mapOf("RU-SAR" to 4, "RU-NEN" to 13, "RU-AMU" to 2, "RU-KHM" to 2), rows.groupingBy { it.regionId }.eachCount())
        assertEquals(rows.size, rows.map { listOf(it.articleId, it.regionId, it.startOn, it.endOn) }.toSet().size)
        assertTrue(rows.all {
            it.checkedOn == "2026-12-29" && LocalDate.parse(it.endOn) >= LocalDate.parse(it.startOn) &&
                it.limitation.contains("не подтверждены")
        })
        assertTrue(rows.filter { it.regionId == "RU-SAR" }.all { it.sourceUrl.startsWith("https://ohotasaratov.ru/") })
        assertTrue(rows.filter { it.regionId == "RU-NEN" }.all { it.sourceUrl == "https://dprea.adm-nao.ru/press-centr/news/40095/" })
        assertTrue(rows.filter { it.regionId == "RU-AMU" }.all { it.sourceUrl == "https://max.ru/id2801135236_gos/AZ8WNFpJQ_g" })
        assertTrue(rows.filter { it.regionId == "RU-KHM" }.all { it.sourceUrl == "https://max.ru/depnedraugra/AaIMSAQnCLw" })
    }

    @Test fun saratovAndNenetsWindowsAreSeparateAndSpeciesExact() {
        val saratov = huntingRuleNotices("mammals-brown-hare", "RU-SAR").single()
        assertEquals("2026-10-31", saratov.startOn)
        assertEquals("2027-01-31", saratov.endOn)
        assertTrue(saratov.limitation.contains("10 за сезон"))
        assertTrue(huntingRuleNotices("mammals-mountain-hare", "RU-SAR").isEmpty())
        val nenets = huntingRuleNotices("mammals-mountain-hare", "RU-NEN").single()
        assertEquals("2026-09-15", nenets.startOn)
        assertEquals("2027-02-28", nenets.endOn)
        assertTrue(huntingRuleNotices("mammals-brown-hare", "RU-NEN").isEmpty())
        assertEquals("2027-04-20", huntingRuleNotices("birds-willow-ptarmigan", "RU-NEN").single().endOn)
        assertEquals("2027-01-10", huntingRuleNotices("mammal-moose", "RU-SAR").single().endOn)
        assertTrue(huntingRuleNotices("mammals-roe-deer", "RU-SAR").isEmpty())
    }

    @Test fun amurScopeIsConditionalAndYugraBaselineNotCurrentPermission() {
        val boar = huntingRuleNotices("mammals-wild-boar", "RU-AMU").single()
        assertTrue(boar.scope.contains("Только общедоступные") && boar.scope.contains("Ромненский"))
        assertTrue(boar.limitation.contains("30 календарных дней"))
        val wolf = huntingRuleNotices("mammals-wolf", "RU-AMU").single()
        assertTrue(wolf.scope.contains("кроме Солнечного") && wolf.scope.contains("Эвенкийского"))
        val bear = huntingRuleNotices("mammal-brown-bear", "RU-KHM")
        assertEquals(2, bear.size)
        assertTrue(bear.all { it.limitation.contains("После 27.11.2026") && it.limitation.contains("итоговая редакция не подтверждена") })
        assertEquals(HuntingNoticePeriod.UNVERIFIED_DATE, bear.first().periodStatus(LocalDate.parse("2026-11-23")))
        assertEquals(HuntingNoticePeriod.NOT_YET, bear.last().periodStatus(LocalDate.parse("2026-12-29")))
        assertEquals(HuntingNoticePeriod.HISTORICAL, bear.last().periodStatus(LocalDate.parse("2027-06-11")))
    }
}
