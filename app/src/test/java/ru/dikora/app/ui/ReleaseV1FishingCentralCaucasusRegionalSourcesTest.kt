package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingCentralCaucasusRegionalSourcesTest {
    @Test fun exactPrimaryRowsPreserveRegionAndDocumentScope() {
        val rows = releaseV1CentralCaucasusRegionalRows
        assertEquals(16, rows.size)
        assertEquals(16, rows.map { it.id }.toSet().size)
        assertEquals(mapOf(ReleaseV1FishingRegion.KABARDINO_BALKARIA to 8, ReleaseV1FishingRegion.NORTH_OSSETIA to 8),
            rows.groupingBy { it.region }.eachCount())
        val pdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
        val expected = mapOf(
            "balkaria-59-malka" to Triple(null, "п. 59", 49),
            "balkaria-59-rivers" to Triple(null, "п. 59", 49),
            "balkaria-59-springs" to Triple(null, "п. 59", 49),
            "balkaria-59-protected" to Triple(null, "п. 59", 49),
            "balkaria-59-season-whole" to Triple("15 апреля — 15 июня", "п. 59", 49),
            "balkaria-59-season-central" to Triple("15 апреля — 15 июня", "п. 59", 49),
            "balkaria-59-season-other" to Triple("15 апреля — 15 июня", "п. 59", 49),
            "balkaria-59-trout" to Triple(null, "п. 59", 49),
            "ossetia-71-terek-dam" to Triple(null, "п. 71", 57),
            "ossetia-71-canals" to Triple(null, "п. 71", 57),
            "ossetia-71-springs" to Triple(null, "п. 71", 57),
            "ossetia-71-floodplain" to Triple(null, "п. 71", 57),
            "ossetia-71-spring-species" to Triple("15 апреля — 15 июня", "п. 71", 57),
            "ossetia-71-trout-autumn" to Triple("15 октября — 15 декабря", "п. 71", 57),
            "ossetia-71-sturgeons" to Triple(null, "п. 71", 57),
            "ossetia-71-salmon-forms" to Triple(null, "п. 71", 57)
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
        assertEquals(16, releaseV1UpperKamaRegionalRows.size)
        assertEquals(13, releaseV1CaucasusRegionalRows.size)
    }

    @Test fun balkariaRiverSectionsAndTroutFormRemainExplicit() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-KB")
        assertEquals("Кабардино-Балкарская Республика", releaseV1FishingPlaceLabel("RU-KB"))
        val general = setOf("balkaria-59-malka", "balkaria-59-rivers", "balkaria-59-springs", "balkaria-59-protected",
            "balkaria-59-season-whole", "balkaria-59-season-central", "balkaria-59-season-other")
        val pike = rows("fish-pike")
        assertEquals(general, pike.map { it.id }.toSet())
        assertNull(pike.single { it.id == "balkaria-59-malka" }.period)
        assertTrue(pike.single { it.id == "balkaria-59-malka" }.water.contains("от истока до селения Хабаз"))
        assertTrue(pike.single { it.id == "balkaria-59-protected" }.water.contains("«Приэльбрусье»"))
        val spring = pike.filter { it.period != null }
        assertEquals(3, spring.size)
        spring.forEach { assertTrue(it.notice.contains("Не распространять этот срок на все водоёмы")) }
        val sections = spring.joinToString { it.water }
        listOf("Большая Золка", "Гедуко", "Чегем", "Урвань", "Нальчик", "Черек", "Малка", "Урух", "Лескен", "Шалушка").forEach {
            assertTrue(sections.contains(it))
        }
        assertTrue(spring.single { it.id == "balkaria-59-season-other" }.notice.contains("отдельный запрет"))
        val trout = rows("fish-trout").single { it.id == "balkaria-59-trout" }
        assertTrue(trout.notice.contains("предкавказская кумжа"))
        assertTrue(trout.notice.contains("только её пресноводная жилая форма"))
        assertEquals(general, rows("fish-amur-sturgeon").map { it.id }.toSet())
    }

    @Test fun ossetiaSpeciesSeasonsAndExceptionsRemainDistinct() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-SE")
        assertEquals("Республика Северная Осетия — Алания", releaseV1FishingPlaceLabel("RU-SE"))
        val general = setOf("ossetia-71-terek-dam", "ossetia-71-canals", "ossetia-71-springs", "ossetia-71-floodplain")
        val pike = rows("fish-pike")
        assertEquals(general, pike.map { it.id }.toSet())
        assertTrue(pike.single { it.id == "ossetia-71-canals" }.water.contains("кроме Терско-Кумского и Алханчурского"))
        assertTrue(pike.single { it.id == "ossetia-71-canals" }.notice.contains("не отменяют других ограничений"))
        val floodplain = pike.single { it.id == "ossetia-71-floodplain" }
        assertNull(floodplain.period)
        assertTrue(floodplain.water.contains("Моздокского района"))
        assertEquals(general + "ossetia-71-spring-species", rows("fish-bream").map { it.id }.toSet())
        assertEquals(general + "ossetia-71-spring-species", rows("fish-silver-carp").map { it.id }.toSet())
        val trout = rows("fish-trout")
        assertEquals(general + setOf("ossetia-71-trout-autumn", "ossetia-71-salmon-forms"), trout.map { it.id }.toSet())
        assertTrue(trout.single { it.id == "ossetia-71-trout-autumn" }.notice.contains("пресноводной жилой формы"))
        assertTrue(trout.single { it.id == "ossetia-71-salmon-forms" }.notice.contains("не отменяет её отдельного осеннего запрета"))
        assertEquals(general + "ossetia-71-sturgeons", rows("fish-sterlet").map { it.id }.toSet())
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", "RU-AMU").isEmpty())
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", null).isEmpty())
    }
}
