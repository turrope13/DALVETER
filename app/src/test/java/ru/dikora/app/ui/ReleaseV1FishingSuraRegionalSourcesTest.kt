package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingSuraRegionalSourcesTest {
    @Test fun exactPrimaryRowsPreserveRegionAndDocumentScope() {
        val rows = releaseV1SuraRegionalRows
        assertEquals(10, rows.size)
        assertEquals(10, rows.map { it.id }.toSet().size)
        assertEquals(mapOf(ReleaseV1FishingRegion.MORDOVIA to 6, ReleaseV1FishingRegion.PENZA to 4),
            rows.groupingBy { it.region }.eachCount())
        val pdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
        val expected = mapOf(
            "mordovia-68-lake" to Triple(null, "п. 68", 55),
            "mordovia-68-urkat" to Triple(null, "п. 68", 55),
            "mordovia-68-sivin" to Triple(null, "п. 68", 55),
            "mordovia-68-bridge" to Triple(null, "п. 68", 55),
            "mordovia-68-spring" to Triple("15 апреля — 15 июня", "п. 68", 56),
            "mordovia-68-species" to Triple(null, "п. 68", 56),
            "penza-135-upper" to Triple(null, "п. 135", 98),
            "penza-135-lower" to Triple(null, "п. 135", 98),
            "penza-136-spring" to Triple("15 апреля — 15 июня", "п. 136", 98),
            "penza-136-sterlet" to Triple(null, "п. 136", 99)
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
    }

    @Test fun mordoviaWaterScopeAndSeparateSpeciesProhibitionsRemainExplicit() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-MO")
        assertEquals("Республика Мордовия", releaseV1FishingPlaceLabel("RU-MO"))
        val general = setOf("mordovia-68-lake", "mordovia-68-urkat", "mordovia-68-sivin", "mordovia-68-bridge", "mordovia-68-spring")
        val pike = rows("fish-pike")
        assertEquals(general, pike.map { it.id }.toSet())
        assertTrue(pike.single { it.id == "mordovia-68-lake" }.water.contains("Только озеро Светлое"))
        val urkat = pike.single { it.id == "mordovia-68-urkat" }
        assertNull(urkat.period)
        assertTrue(urkat.water.contains("0,5 км вверх от устья"))
        assertTrue(urkat.water.contains("0,5 км вверх и вниз"))
        assertTrue(urkat.notice.contains("границы описаны координатами"))
        assertTrue(pike.single { it.id == "mordovia-68-sivin" }.water.contains("по 0,5 км вверх и вниз по Мокше"))
        assertTrue(pike.single { it.id == "mordovia-68-bridge" }.water.contains("300 м ниже и 500 м выше"))
        assertTrue(pike.single { it.id == "mordovia-68-bridge" }.notice.contains("Нельзя переносить запрет на любой мост"))
        assertTrue(pike.single { it.id == "mordovia-68-spring" }.notice.contains("вне нерестовых участков приложения № 2"))
        assertEquals(general + "mordovia-68-species", rows("fish-sterlet").map { it.id }.toSet())
        assertEquals(general + "mordovia-68-species", rows("fish-asp").map { it.id }.toSet())
        assertNull(rows("fish-asp").single { it.id == "mordovia-68-species" }.period)
        assertEquals(general, rows("fish-amur-sturgeon").map { it.id }.toSet())
    }

    @Test fun penzaHydraulicStructureAndSpeciesProhibitionStayDistinct() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-PNZ")
        assertEquals("Пензенская область", releaseV1FishingPlaceLabel("RU-PNZ"))
        val general = setOf("penza-135-upper", "penza-135-lower", "penza-136-spring")
        val pike = rows("fish-pike")
        assertEquals(general, pike.map { it.id }.toSet())
        val upper = pike.single { it.id == "penza-135-upper" }
        assertTrue(upper.water.contains("верхний бьеф"))
        assertTrue(upper.water.contains("административной границы села Камайка"))
        assertNull(upper.period)
        val lower = pike.single { it.id == "penza-135-lower" }
        assertTrue(lower.water.contains("Нижний бьеф"))
        assertTrue(lower.water.contains("1 км от плотины"))
        assertNull(lower.period)
        assertTrue(pike.single { it.id == "penza-136-spring" }.notice.contains("стр. 99 PDF"))
        assertEquals(general + "penza-136-sterlet", rows("fish-sterlet").map { it.id }.toSet())
        assertNull(rows("fish-sterlet").single { it.id == "penza-136-sterlet" }.period)
        assertEquals(general, rows("fish-asp").map { it.id }.toSet())
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", "RU-AMU").isEmpty())
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", null).isEmpty())
    }
}
