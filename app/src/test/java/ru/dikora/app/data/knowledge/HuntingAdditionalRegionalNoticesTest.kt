package ru.dikora.app.data.knowledge

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class HuntingAdditionalRegionalNoticesTest {
    @Test fun exactNewRegionsAndSourceProvenance() {
        val rows = additionalRegionalHuntingNoticeRows
        assertEquals(28, rows.size)
        assertEquals(mapOf("RU-IRK" to 24, "RU-SVE" to 2, "RU-KB" to 2), rows.groupingBy { it.regionId }.eachCount())
        assertEquals(28, rows.map { listOf(it.articleId, it.regionId, it.startOn, it.endOn) }.toSet().size)
        assertTrue(rows.all { it.checkedOn == "2026-12-29" && LocalDate.parse(it.endOn) >= LocalDate.parse(it.startOn) })
        assertTrue(rows.all { LocalDate.parse(it.publishedOn) <= LocalDate.parse(it.startOn) })
        assertTrue(rows.all { it.limitation.contains("местные запреты") && it.scope.contains("ООПТ") })
        assertTrue(rows.filter { it.regionId == "RU-IRK" }.all { it.publishedOn == "2026-07-31" && it.sourceUrl == "https://www.ogirk.ru/pravo/archives/law/386807" })
        assertTrue(rows.filter { it.regionId == "RU-SVE" }.all { it.publishedOn == "2026-02-27" && it.sourceUrl == "https://www.pravo.gov66.ru/49365/" })
        assertTrue(rows.filter { it.regionId == "RU-KB" }.all { it.publishedOn == "2026-05-01" && it.sourceUrl == "https://www.smikbr.ru/arhiv/2026/kbp/05/01d.pdf#page=1" })
    }

    @Test fun irkutskWindowsKeepRestrictionsAndNeverTransferAcrossSpecies() {
        val bear = huntingRuleNotices("mammal-brown-bear", "RU-IRK")
        assertEquals(2, bear.size)
        assertTrue(bear.all { it.limitation.contains("младше года") && it.limitation.contains("детёнышами") })
        assertEquals(HuntingNoticePeriod.PUBLISHED_WINDOW, bear.first().periodStatus(LocalDate.parse("2026-12-29")))
        assertEquals(HuntingNoticePeriod.NOT_YET, bear.last().periodStatus(LocalDate.parse("2026-12-29")))
        assertEquals(HuntingNoticePeriod.HISTORICAL, bear.last().periodStatus(LocalDate.parse("2027-06-11")))
        assertTrue(huntingRuleNotices("mammals-roe-deer", "RU-IRK").isEmpty())
        assertTrue(huntingRuleNotices("mammal-asian-black-bear", "RU-IRK").isEmpty())
        assertEquals("2026-08-28", huntingRuleNotices("birds-willow-ptarmigan", "RU-IRK").single().startOn)
        assertTrue(huntingRuleNotices("birds-willow-ptarmigan", "RU-IRK").single().limitation.contains("Красной книги"))
    }

    @Test fun sverdlovskJuneScopeAndKBRDistrictsAreNotLost() {
        val boar = huntingRuleNotices("mammals-wild-boar", "RU-SVE")
        assertEquals(2, boar.size)
        val june = boar.single { it.startOn == "2026-06-01" }
        assertTrue(june.scope.contains("юридические лица или ИП"))
        assertEquals("2026-06-30", june.endOn)
        val winter = boar.single { it.startOn == "2026-07-01" }
        assertEquals("2027-02-28", winter.endOn)
        assertTrue(winter.limitation.contains("ветеринарные ограничения"))
        assertTrue(huntingRuleNotices("mammals-wild-boar", "RU-TUL").isEmpty())

        val kb = huntingRuleNotices("birds-woodcock", "RU-KB").single()
        assertTrue(kb.scope.contains("Чегемский") && kb.scope.contains("Терский"))
        assertEquals("2027-03-01", kb.startOn)
        assertEquals("2027-03-10", kb.endOn)
        assertEquals(HuntingNoticePeriod.NOT_YET, kb.periodStatus(LocalDate.parse("2026-12-29")))
        assertEquals(HuntingNoticePeriod.HISTORICAL, kb.periodStatus(LocalDate.parse("2027-03-11")))
    }
}
