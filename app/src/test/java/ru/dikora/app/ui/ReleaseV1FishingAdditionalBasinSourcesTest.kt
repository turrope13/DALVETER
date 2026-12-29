package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingAdditionalBasinSourcesTest {
    @Test fun exactNewRowsAndPrimarySourceCoverage() {
        val rows = releaseV1AdditionalBasinRows
        assertEquals(19, rows.size)
        assertEquals(19, rows.map { it.id }.toSet().size)
        assertEquals(mapOf(ReleaseV1FishingRegion.VORONEZH to 3, ReleaseV1FishingRegion.VOLGOGRAD to 3,
            ReleaseV1FishingRegion.KRASNODAR to 3, ReleaseV1FishingRegion.KALININGRAD to 3,
            ReleaseV1FishingRegion.LENINGRAD to 4, ReleaseV1FishingRegion.PETERSBURG to 3), rows.groupingBy { it.region }.eachCount())
        assertTrue(rows.all { it.water.isNotBlank() && !it.period.isNullOrBlank() && !it.primaryClause.isNullOrBlank() })
        assertTrue(rows.all { it.primarySourceUrl?.startsWith("https://fish.gov.ru/wp-content/uploads/2025/11/") == true })
        assertTrue(rows.all { it.notice.contains("Проверьте последующие изменения") })
        assertTrue(rows.none { it.period?.contains("2027") == true })
        assertEquals("01.04.2026", rows.single { it.id == "voronezh-47.21-pike" }.publishedOn)
    }
    @Test fun azovRestrictionsStayWithinRegionSpeciesAndWaterScope() {
        fun rows(id: String, place: String) = releaseV1FishingRulesForPlace(id, place)
        val pike = rows("fish-pike", "RU-VOR").single { it.id == "voronezh-47.21-pike" }
        assertEquals("20 марта — 25 апреля", pike.period)
        assertEquals("п. 47.21", pike.primaryClause)
        assertFalse(rows("fish-zander", "RU-VOR").any { it.id == pike.id })
        val volgograd = rows("fish-zander", "RU-VGG").single { it.id == "volgograd-47.22-zander" }
        assertTrue(volgograd.water.startsWith("Только водоёмы бассейна Дона"))
        assertEquals("15 апреля — 8 июня", volgograd.period)
        val winter = rows("fish-pike", "RU-VGG").single { it.id == "volgograd-47.13-winter" }
        assertEquals("15 ноября — 31 марта", winter.period)
        assertTrue(winter.water.contains("приложению № 1"))
        val krasnodar = rows("fish-zander", "RU-KDA")
        assertEquals(setOf("15 марта — 30 апреля", "Круглый год"), krasnodar.map { it.period }.toSet())
        assertTrue(krasnodar.single { it.period == "Круглый год" }.water.contains("азовские лиманы"))
        assertEquals("15 января — 28 февраля (29 в високосный год)", rows("fish-pike", "RU-KDA").single().period)
    }
    @Test fun westernScopeDistinguishesCityFromOblastAndPreservesOldRecords() {
        fun rows(id: String, place: String) = releaseV1FishingRulesForPlace(id, place)
        assertEquals("1 марта — 10 апреля", rows("fish-pike", "RU-KGD").single().period)
        assertEquals(setOf("1 сентября — 30 ноября", "Круглый год"), rows("fish-salmon", "RU-KGD").map { it.period }.toSet())
        val lenPike = rows("fish-pike", "RU-LEN")
        val spbPike = rows("fish-pike", "RU-SPE")
        assertEquals(3, lenPike.size); assertEquals(2, spbPike.size)
        assertTrue(lenPike.any { it.water.contains("Нарвское водохранилище") })
        assertFalse(spbPike.any { it.water.contains("Нарвское водохранилище") })
        assertEquals("1 мая — 15 июня", rows("fish-grayling", "RU-SPE").single().period)
        assertEquals(setOf("moscow-coolers", "moscow-other", "moscow-winter", "moscow-burbot"), rows("fish-burbot", "RU-MOW").map { it.id }.toSet())
        assertEquals("11 декабря 2026 — 15 февраля 2027", rows("fish-pike", "RU-AST").single().period)
        assertTrue(rows("fish-pike", "RU-AMU").isEmpty())
        assertEquals(90, releaseV1FishingPlaces("").size)
    }
}
