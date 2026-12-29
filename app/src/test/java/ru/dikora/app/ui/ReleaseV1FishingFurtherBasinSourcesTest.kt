package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingFurtherBasinSourcesTest {
    @Test fun exactRowsAndSourceCoverage() {
        val rows = releaseV1FurtherBasinRows
        assertEquals(11, rows.size)
        assertEquals(11, rows.map { it.id }.toSet().size)
        assertEquals(mapOf(ReleaseV1FishingRegion.ARKHANGELSK to 1, ReleaseV1FishingRegion.KOMI to 4,
            ReleaseV1FishingRegion.KARELIA to 3, ReleaseV1FishingRegion.SAMARA to 2,
            ReleaseV1FishingRegion.TATARSTAN to 1), rows.groupingBy { it.region }.eachCount())
        assertTrue(rows.all { it.water.isNotBlank() && !it.period.isNullOrBlank() && !it.primaryClause.isNullOrBlank() })
        assertTrue(rows.all { it.primarySourceUrl?.startsWith("https://fish.gov.ru/wp-content/uploads/2025/11/") == true })
        assertTrue(rows.all { it.notice.contains("Проверьте последующие изменения") })
        assertEquals(setOf("fish-burbot"), rows.single { it.articleIds.isNotEmpty() }.articleIds)
        assertEquals(90, releaseV1FishingPlaces("").size)
    }
    @Test fun northernRestrictionsRetainIceAndNamedTerritorialScope() {
        fun rows(id: String, place: String) = releaseV1FishingRulesForPlace(id, place)
        val ark = rows("fish-pike", "RU-ARK").single()
        assertEquals("1 октября — до распаления льда", ark.period)
        assertTrue(ark.water.contains("приложению № 4"))
        assertEquals("п. 68.4", ark.primaryClause)
        val komi = rows("fish-pike", "RU-KO")
        assertEquals(setOf("20 мая — 20 июня", "10 июня — 10 июля", "1 октября — до распаления льда"), komi.map { it.period }.toSet())
        assertEquals(2, komi.count { it.period == "1 октября — до распаления льда" })
        assertTrue(komi.filter { it.primaryClause?.startsWith("п. 71.1") == true }.all { it.water.contains("приложению № 10") && it.articleIds.isEmpty() })
        assertEquals(komi, rows("fish-bream", "RU-KO"))
        val karelia = rows("fish-pike", "RU-KR")
        assertEquals(setOf("1 мая — 31 октября", "20 апреля — 30 ноября", "1 октября — 31 октября"), karelia.map { it.period }.toSet())
        assertTrue(karelia.all { it.notice.contains("только на этих акваториях") })
    }
    @Test fun volgaRestrictsBurbotOnlyInSamaraAndDoesNotInventPermission() {
        fun rows(id: String, place: String) = releaseV1FishingRulesForPlace(id, place)
        val samara = rows("fish-burbot", "RU-SAM")
        val burbot = samara.single { it.articleIds.isNotEmpty() }
        assertEquals("15 декабря — 15 февраля", burbot.period)
        assertTrue(burbot.water.contains("Саратовское водохранилище в границах Самарской области"))
        assertEquals("02.12.2025", burbot.publishedOn)
        assertEquals("20 апреля — 10 июня", rows("fish-pike", "RU-SAM").single().period)
        val tatarstan = rows("fish-pike", "RU-TA").single()
        assertEquals("25 апреля — 5 июня", tatarstan.period)
        assertTrue(tatarstan.water.contains("Нижнекамское водохранилища"))
        assertTrue(tatarstan.notice.contains("исключения указаны в приказе"))
        assertEquals(90, releaseV1FishingPlaces("").size)
        assertTrue(rows("fish-burbot", "RU-AMU").isEmpty())
    }
}
