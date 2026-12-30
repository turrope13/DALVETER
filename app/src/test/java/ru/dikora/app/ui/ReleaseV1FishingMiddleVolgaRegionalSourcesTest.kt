package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingMiddleVolgaRegionalSourcesTest {
    @Test fun exactPrimaryRowsPreserveRegionAndDocumentScope() {
        val rows = releaseV1MiddleVolgaRegionalRows
        assertEquals(12, rows.size)
        assertEquals(12, rows.map { it.id }.toSet().size)
        assertEquals(mapOf(ReleaseV1FishingRegion.MARI_EL to 5, ReleaseV1FishingRegion.CHUVASHIA to 7),
            rows.groupingBy { it.region }.eachCount())
        val pdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
        val expected = mapOf(
            "mari-el-65-kuibyshev" to ("25 апреля — 5 июня" to 53),
            "mari-el-65-other-spring" to ("10 апреля — 10 июня" to 53),
            "mari-el-65-burbot" to ("15 декабря — 31 января" to 53),
            "mari-el-65-species" to (null to 53),
            "mari-el-65-sturgeons" to (null to 53),
            "chuvashia-83-kuibyshev" to ("25 апреля — 5 июня" to 64),
            "chuvashia-83-other-spring" to ("10 апреля — 10 июня" to 65),
            "chuvashia-83-sura-winter" to ("1 января — 15 марта" to 64),
            "chuvashia-83-burbot" to ("15 декабря — 31 января" to 65),
            "chuvashia-83-trout" to (null to 65),
            "chuvashia-83-species" to (null to 65),
            "chuvashia-83-sterlet" to (null to 65)
        )
        assertEquals(expected.keys, rows.map { it.id }.toSet())
        rows.forEach { row ->
            val evidence = expected.getValue(row.id)
            assertEquals(row.id, evidence.first, row.period)
            assertEquals(if (row.region == ReleaseV1FishingRegion.MARI_EL) "п. 65" else "п. 83", row.primaryClause)
            assertEquals(pdf + evidence.second, row.primarySourceUrl)
            assertNull(row.publishedOn)
            assertTrue(row.notice.contains("11.03.2025"))
            assertTrue(row.notice.contains("30.12.2026"))
            assertTrue(row.notice.contains("отсутствие других строк не означает разрешение"))
        }
        assertEquals(90, releaseV1FishingPlaces("").size)
        assertEquals(14, releaseV1WesternRegionalRows.size)
        assertEquals(10, releaseV1KamaRegionalRows.size)
    }

    @Test fun mariElReservoirsAndRestrictedSpeciesRemainExplicit() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-ME")
        assertEquals("Республика Марий Эл", releaseV1FishingPlaceLabel("RU-ME"))
        val general = setOf("mari-el-65-kuibyshev", "mari-el-65-other-spring")
        val pike = rows("fish-pike")
        assertEquals(general, pike.map { it.id }.toSet())
        assertTrue(pike.single { it.id == "mari-el-65-kuibyshev" }.water.contains("впадающие в него реки"))
        assertTrue(pike.single { it.id == "mari-el-65-other-spring" }.water.contains("кроме Куйбышевского"))
        pike.forEach { assertTrue(it.notice.contains("вне нерестовых участков приложения № 2")) }
        assertEquals(general + "mari-el-65-burbot", rows("fish-burbot").map { it.id }.toSet())
        assertEquals(general + "mari-el-65-species", rows("fish-grayling").map { it.id }.toSet())
        assertEquals(general + "mari-el-65-sturgeons", rows("fish-sterlet").map { it.id }.toSet())
        assertEquals(general + "mari-el-65-sturgeons", rows("fish-kaluga").map { it.id }.toSet())
        assertTrue(rows("fish-kaluga").single { it.id == "mari-el-65-sturgeons" }.notice.contains("не подтверждает обитание"))
        assertEquals(general, rows("fish-chub").map { it.id }.toSet())
    }

    @Test fun chuvashiaSuraBoundariesAndRestrictedTaxaRemainExplicit() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-CU")
        assertEquals("Чувашская Республика — Чувашия", releaseV1FishingPlaceLabel("RU-CU"))
        val general = setOf("chuvashia-83-kuibyshev", "chuvashia-83-other-spring", "chuvashia-83-sura-winter")
        val pike = rows("fish-pike")
        assertEquals(general, pike.map { it.id }.toSet())
        val sura = pike.single { it.id == "chuvashia-83-sura-winter" }
        listOf("0,5 км", "Чёрная", "Выла", "Урга", "Засурье", "Малое Чурашево").forEach { assertTrue(sura.water.contains(it)) }
        assertTrue(sura.notice.contains("не на всей реке Сура"))
        assertTrue(sura.notice.contains("64–65 PDF"))
        assertEquals(general + "chuvashia-83-sterlet", rows("fish-sterlet").map { it.id }.toSet())
        assertTrue(rows("fish-sterlet").single { it.id == "chuvashia-83-sterlet" }.water.contains("Только бассейн реки Сура"))
        assertEquals(general, rows("fish-amur-sturgeon").map { it.id }.toSet())
        assertEquals(general + "chuvashia-83-species", rows("fish-chub").map { it.id }.toSet())
        assertEquals(general + "chuvashia-83-species", rows("fish-common-minnow").map { it.id }.toSet())
        assertTrue(rows("fish-trout").single { it.id == "chuvashia-83-trout" }.notice.contains("пресноводная жилая форма"))
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", "RU-AMU").isEmpty())
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", null).isEmpty())
    }
}
