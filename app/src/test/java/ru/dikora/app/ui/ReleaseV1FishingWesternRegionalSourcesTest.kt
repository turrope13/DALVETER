package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingWesternRegionalSourcesTest {
    @Test fun exactPrimaryRowsPreserveRegionAndDocumentScope() {
        val rows = releaseV1WesternRegionalRows
        assertEquals(14, rows.size)
        assertEquals(14, rows.map { it.id }.toSet().size)
        assertEquals(mapOf(ReleaseV1FishingRegion.PSKOV to 6, ReleaseV1FishingRegion.NOVGOROD to 8),
            rows.groupingBy { it.region }.eachCount())
        val pdf = "https://fish.gov.ru/wp-content/uploads/2025/11/zapadnye.pdf#page="
        val byId = rows.associateBy { it.id }
        val expected = mapOf(
            "pskov-29.2a-zander-bream" to Triple("25 апреля — 15 июня", "п. 29.2 а", 75),
            "pskov-29.2a-pike" to Triple("1 апреля — 15 мая", "п. 29.2 а", 75),
            "pskov-29.2a-zhizhitsa" to Triple("1 апреля (или распадение льда) — 15 июня", "п. 29.2 а", 75),
            "pskov-29.2b-pike" to Triple("1 апреля — 10 мая", "п. 29.2 б", 75),
            "pskov-29.2b-zander" to Triple("5 мая — 15 июня", "п. 29.2 б", 75),
            "pskov-29.3-grayling" to Triple(null, "п. 29.3", 75),
            "novgorod-30.1-winter" to Triple("1 ноября — до распадения льда", "п. 30.1", 77),
            "novgorod-30.2-spring" to Triple("5 апреля — 1 июня", "п. 30.2", 77),
            "novgorod-30.2-pike" to Triple("5 апреля — 15 мая", "п. 30.2", 78),
            "novgorod-30.2-autumn" to Triple("1 октября — 20 ноября", "п. 30.2", 78),
            "novgorod-30.2-brook-trout" to Triple("1 октября — 20 ноября", "п. 30.2", 78),
            "novgorod-30.2-sig" to Triple("1 октября — 20 ноября", "п. 30.2", 78),
            "novgorod-30.3-salmon" to Triple(null, "п. 30.3", 78),
            "novgorod-30.3-sig" to Triple(null, "п. 30.3", 78),
        )
        assertEquals(expected.keys, byId.keys)
        expected.forEach { (id, evidence) ->
            val row = byId.getValue(id)
            assertEquals(id, evidence.first, row.period)
            assertEquals(id, evidence.second, row.primaryClause)
            assertEquals(id, pdf + evidence.third, row.primarySourceUrl)
            assertNull(row.publishedOn)
            assertTrue(row.notice.contains("21.09.2023"))
            assertTrue(row.notice.contains("30.12.2026"))
            assertTrue(row.notice.contains("отсутствие других строк не означает разрешение"))
        }
        assertEquals(90, releaseV1FishingPlaces("").size)
    }

    @Test fun pskovLakeAndSpeciesRestrictionsDoNotSpreadBeyondTheirScope() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-PSK")
        assertEquals("Псковская область", releaseV1FishingPlaceLabel("RU-PSK"))
        val pike = rows("fish-pike")
        assertEquals(setOf("pskov-29.2a-pike", "pskov-29.2a-zhizhitsa", "pskov-29.2b-pike"), pike.map { it.id }.toSet())
        assertTrue(pike.single { it.id == "pskov-29.2a-pike" }.water.contains("Псковское, Тёплое и Чудское"))
        assertTrue(pike.single { it.id == "pskov-29.2b-pike" }.water.contains("кроме перечисленных"))
        assertEquals(setOf("pskov-29.2a-zander-bream", "pskov-29.2a-zhizhitsa", "pskov-29.2b-zander"),
            rows("fish-zander").map { it.id }.toSet())
        assertEquals(setOf("pskov-29.2a-zander-bream", "pskov-29.2a-zhizhitsa"), rows("fish-bream").map { it.id }.toSet())
        val grayling = rows("fish-grayling")
        assertNull(grayling.single { it.id == "pskov-29.3-grayling" }.period)
        val general = rows("fish-roach").single()
        assertTrue(general.articleIds.isEmpty())
        assertTrue(general.water.contains("Только озеро Жижицкое"))
        assertTrue(general.period.orEmpty().contains("распадение льда"))
    }

    @Test fun novgorodWinterFormAndSpeciesRulesRemainExplicit() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-NGR")
        assertEquals("Новгородская область", releaseV1FishingPlaceLabel("RU-NGR"))
        val winter = rows("fish-roach").single()
        assertTrue(winter.articleIds.isEmpty())
        assertTrue(winter.water.contains("приложению № 4"))
        assertEquals(setOf("novgorod-30.1-winter", "novgorod-30.2-spring"), rows("fish-asp").map { it.id }.toSet())
        assertEquals(setOf("fish-peled", "fish-grayling", "fish-vendace", "fish-eel"),
            rows("fish-grayling").single { it.id == "novgorod-30.2-autumn" }.articleIds)
        assertTrue(rows("fish-trout").single { it.id == "novgorod-30.2-brook-trout" }.notice.contains("ручьевой форели"))
        val sig = rows("fish-whitefish")
        assertEquals(3, sig.size)
        assertTrue(sig.single { it.id == "novgorod-30.3-sig" }.water.contains("Волхов, Мста и озеро Ильмень"))
        assertTrue(sig.single { it.id == "novgorod-30.2-sig" }.notice.contains("не все рыбы семейства сиговых"))
        assertNull(rows("fish-salmon").single { it.id == "novgorod-30.3-salmon" }.period)
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", "RU-AMU").isEmpty())
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", null).isEmpty())
    }
}
