package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingUpperKamaRegionalSourcesTest {
    @Test fun exactPrimaryRowsPreserveRegionAndDocumentScope() {
        val rows = releaseV1UpperKamaRegionalRows
        assertEquals(16, rows.size)
        assertEquals(16, rows.map { it.id }.toSet().size)
        assertEquals(mapOf(ReleaseV1FishingRegion.KIROV to 8, ReleaseV1FishingRegion.PERM to 8),
            rows.groupingBy { it.region }.eachCount())
        val pdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
        val expected = mapOf(
            "kirov-113-spring" to Triple("С распаления льда — 10 июня", "п. 113", 84),
            "kirov-113-burbot" to Triple("15 декабря — 15 февраля", "п. 113", 84),
            "kirov-113-winter" to Triple("1 октября — 1 мая", "п. 113", 84),
            "kirov-113-sterlet-vyatka" to Triple("1 ноября — 14 апреля", "п. 113", 84),
            "kirov-113-sterlet-kama" to Triple(null, "п. 113", 84),
            "kirov-113-species" to Triple(null, "п. 113", 84),
            "kirov-113-trout" to Triple(null, "п. 113", 84),
            "kirov-113-pyzhyan" to Triple(null, "п. 113", 84),
            "perm-86-dams" to Triple(null, "п. 86", 66),
            "perm-86-votkinsk" to Triple("1 мая — 10 июня", "п. 86", 67),
            "perm-86-kama" to Triple("5 мая — 15 июня", "п. 86", 67),
            "perm-86-other" to Triple("15 апреля — 15 июня", "п. 86", 67),
            "perm-86-trout" to Triple(null, "п. 86", 67),
            "perm-86-taimen" to Triple(null, "п. 86", 67),
            "perm-86-sterlet" to Triple(null, "п. 86", 67),
            "perm-86-grayling" to Triple(null, "п. 86", 67)
        )
        assertEquals(expected.keys, rows.map { it.id }.toSet())
        rows.forEach { row ->
            val evidence = expected.getValue(row.id)
            assertEquals(row.id, evidence.first, row.period)
            assertEquals(evidence.second, row.primaryClause)
            assertEquals(pdf + evidence.third, row.primarySourceUrl)
            assertNull(row.publishedOn)
            assertTrue(row.notice.contains("11.03.2025"))
            assertTrue(row.notice.contains("30.12.2026"))
            assertTrue(row.notice.contains("отсутствие других строк не означает разрешение"))
        }
        assertEquals(90, releaseV1FishingPlaces("").size)
        assertEquals(14, releaseV1WesternRegionalRows.size)
        assertEquals(10, releaseV1KamaRegionalRows.size)
        assertEquals(12, releaseV1MiddleVolgaRegionalRows.size)
        assertEquals(10, releaseV1SuraRegionalRows.size)
        assertEquals(13, releaseV1EasternVolgaRegionalRows.size)
    }

    @Test fun kirovConditionalIceDateAndSterletWaterScopesRemainDistinct() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-KIR")
        assertEquals("Кировская область", releaseV1FishingPlaceLabel("RU-KIR"))
        val general = setOf("kirov-113-spring", "kirov-113-winter")
        val pike = rows("fish-pike")
        assertEquals(general, pike.map { it.id }.toSet())
        val spring = pike.single { it.id == "kirov-113-spring" }
        assertTrue(spring.water.contains("исключает бассейн Северной Двины"))
        assertTrue(spring.notice.contains("календарная дата не установлена"))
        assertTrue(pike.single { it.id == "kirov-113-winter" }.water.contains("Только зимовальные ямы"))
        assertEquals(general + "kirov-113-burbot", rows("fish-burbot").map { it.id }.toSet())
        val sterlet = rows("fish-sterlet")
        assertEquals(general + setOf("kirov-113-sterlet-vyatka", "kirov-113-sterlet-kama"), sterlet.map { it.id }.toSet())
        assertTrue(sterlet.single { it.id == "kirov-113-sterlet-vyatka" }.water.contains("Только бассейн реки Вятка"))
        assertNull(sterlet.single { it.id == "kirov-113-sterlet-kama" }.period)
        assertTrue(sterlet.single { it.id == "kirov-113-sterlet-kama" }.water.contains("Только верховья реки Камы"))
        assertEquals(general + "kirov-113-species", rows("fish-nelma").map { it.id }.toSet())
        assertTrue(rows("fish-whitefish").single { it.id == "kirov-113-pyzhyan" }.notice.contains("не все рыбы семейства сиговых"))
        assertEquals(general, rows("fish-vendace").map { it.id }.toSet())
        assertTrue(rows("fish-trout").single { it.id == "kirov-113-trout" }.notice.contains("пресноводная жилая форма"))
    }

    @Test fun permThreeReservoirSeasonsAndRestrictedSpeciesStayExplicit() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-PER")
        assertEquals("Пермский край", releaseV1FishingPlaceLabel("RU-PER"))
        val general = setOf("perm-86-dams", "perm-86-votkinsk", "perm-86-kama", "perm-86-other")
        val pike = rows("fish-pike")
        assertEquals(general, pike.map { it.id }.toSet())
        assertTrue(pike.single { it.id == "perm-86-dams" }.water.contains("менее 2 км от каждой плотины"))
        assertTrue(pike.single { it.id == "perm-86-votkinsk" }.water.contains("Воткинское водохранилище"))
        assertTrue(pike.single { it.id == "perm-86-kama" }.water.contains("Камское водохранилище"))
        assertTrue(pike.single { it.id == "perm-86-other" }.water.contains("кроме Камского и Воткинского"))
        pike.filter { it.period != null }.forEach { assertTrue(it.notice.contains("вне нерестовых участков приложения № 2")) }
        assertEquals(general + "perm-86-sterlet", rows("fish-sterlet").map { it.id }.toSet())
        assertEquals(general + "perm-86-taimen", rows("fish-siberian-taimen").map { it.id }.toSet())
        assertEquals(general, rows("fish-sakhalin-taimen").map { it.id }.toSet())
        assertTrue(rows("fish-grayling").single { it.id == "perm-86-grayling" }.notice.contains("«окрестности»"))
        assertTrue(rows("fish-trout").single { it.id == "perm-86-trout" }.notice.contains("пресноводная жилая форма"))
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", "RU-AMU").isEmpty())
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", null).isEmpty())
    }
}
