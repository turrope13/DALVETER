package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingEasternVolgaRegionalSourcesTest {
    @Test fun exactPrimaryRowsPreserveRegionAndDocumentScope() {
        val rows = releaseV1EasternVolgaRegionalRows
        assertEquals(13, rows.size)
        assertEquals(13, rows.map { it.id }.toSet().size)
        assertEquals(mapOf(ReleaseV1FishingRegion.SARATOV to 7, ReleaseV1FishingRegion.ORENBURG to 6),
            rows.groupingBy { it.region }.eachCount())
        val pdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
        val expected = mapOf(
            "saratov-145-dam-lower" to Triple(null, "п. 145", 103),
            "saratov-145-dam-upper" to Triple(null, "п. 145", 103),
            "saratov-145-volgograd-reservoir" to Triple("1 мая — 30 июня", "п. 145", 103),
            "saratov-145-saratov-reservoir" to Triple("20 апреля — 10 июня", "п. 145", 103),
            "saratov-145-uzen" to Triple("25 апреля — 25 июня", "п. 145", 103),
            "saratov-145-other" to Triple("20 апреля — 20 июня", "п. 145", 103),
            "saratov-145-sturgeons" to Triple(null, "п. 145", 104),
            "orenburg-129-spring" to Triple("25 апреля — 10 июня", "п. 129", 95),
            "orenburg-129-lakes" to Triple("1 мая — 15 мая", "п. 129", 95),
            "orenburg-129-whitefish" to Triple("25 октября — 25 ноября", "п. 129", 95),
            "orenburg-129-trout" to Triple(null, "п. 129", 95),
            "orenburg-129-sturgeons" to Triple(null, "п. 129", 95),
            "orenburg-129-grayling" to Triple(null, "п. 129", 95)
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
    }

    @Test fun saratovFourSeasonScopesAndDonBasinExclusionRemainExplicit() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-SAR")
        assertEquals("Саратовская область", releaseV1FishingPlaceLabel("RU-SAR"))
        val general = setOf("saratov-145-dam-lower", "saratov-145-dam-upper", "saratov-145-volgograd-reservoir",
            "saratov-145-saratov-reservoir", "saratov-145-uzen", "saratov-145-other")
        val pike = rows("fish-pike")
        assertEquals(general, pike.map { it.id }.toSet())
        assertTrue(pike.single { it.id == "saratov-145-dam-lower" }.water.contains("менее 2 км"))
        assertTrue(pike.single { it.id == "saratov-145-dam-upper" }.water.contains("менее 500 м"))
        assertTrue(pike.single { it.id == "saratov-145-volgograd-reservoir" }.water.contains("Волгоградское"))
        assertTrue(pike.single { it.id == "saratov-145-saratov-reservoir" }.water.contains("административных границах Саратовской области"))
        assertTrue(pike.single { it.id == "saratov-145-uzen" }.water.contains("Большой Узень и Малый Узень"))
        val other = pike.single { it.id == "saratov-145-other" }
        assertTrue(other.water.contains("исключает бассейн реки Дон"))
        assertTrue(other.water.contains("кроме отдельно названных"))
        pike.filter { it.period != null }.forEach { assertTrue(it.notice.contains("спиннинга (до двух крючков")) }
        assertEquals(general + "saratov-145-sturgeons", rows("fish-sterlet").map { it.id }.toSet())
        assertEquals(general, rows("fish-trout").map { it.id }.toSet())
    }

    @Test fun orenburgSpecificLakeAndSpeciesRestrictionsRemainExplicit() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-ORE")
        assertEquals("Оренбургская область", releaseV1FishingPlaceLabel("RU-ORE"))
        val general = setOf("orenburg-129-spring", "orenburg-129-lakes")
        val pike = rows("fish-pike")
        assertEquals(general, pike.map { it.id }.toSet())
        assertTrue(pike.single { it.id == "orenburg-129-spring" }.notice.contains("до двух крючков"))
        assertTrue(pike.single { it.id == "orenburg-129-lakes" }.water.contains("Только озёра Светлинского района"))
        assertTrue(pike.single { it.id == "orenburg-129-lakes" }.notice.contains("не переносить"))
        assertEquals(general + "orenburg-129-whitefish", rows("fish-whitefish").map { it.id }.toSet())
        assertEquals(general + "orenburg-129-whitefish", rows("fish-vendace").map { it.id }.toSet())
        val sig = rows("fish-whitefish").single { it.id == "orenburg-129-whitefish" }
        assertEquals("Только Ириклинское водохранилище", sig.water)
        assertTrue(sig.notice.contains("не подтверждают обитание"))
        assertTrue(rows("fish-trout").single { it.id == "orenburg-129-trout" }.notice.contains("пресноводная жилая форма"))
        assertEquals(general + "orenburg-129-sturgeons", rows("fish-sterlet").map { it.id }.toSet())
        val grayling = rows("fish-grayling").single { it.id == "orenburg-129-grayling" }
        assertNull(grayling.period)
        assertTrue(grayling.water.contains("Только бассейны рек Урал и Самара"))
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", "RU-AMU").isEmpty())
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", null).isEmpty())
    }
}
