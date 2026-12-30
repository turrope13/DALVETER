package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingKamaRegionalSourcesTest {
    @Test fun exactPrimaryRowsPreserveRegionAndDocumentScope() {
        val rows = releaseV1KamaRegionalRows
        assertEquals(10, rows.size)
        assertEquals(10, rows.map { it.id }.toSet().size)
        assertEquals(mapOf(ReleaseV1FishingRegion.BASHKORTOSTAN to 6, ReleaseV1FishingRegion.UDMURTIA to 4),
            rows.groupingBy { it.region }.eachCount())
        val pdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
        val expected = mapOf(
            "bashkortostan-50-belaya" to null,
            "bashkortostan-50-spring" to "25 апреля — 5 июня",
            "bashkortostan-50-winter" to "1 октября — 1 мая",
            "bashkortostan-50-species" to null,
            "bashkortostan-50-trout" to null,
            "bashkortostan-50-sig" to null,
            "udmurtia-77-spring" to "25 апреля — 5 июня",
            "udmurtia-77-sturgeons" to null,
            "udmurtia-77-trout" to null,
            "udmurtia-77-taimen" to null
        )
        assertEquals(expected.keys, rows.map { it.id }.toSet())
        rows.forEach { row ->
            assertEquals(row.id, expected.getValue(row.id), row.period)
            val bashkir = row.region == ReleaseV1FishingRegion.BASHKORTOSTAN
            assertEquals(if (bashkir) "п. 50" else "п. 77", row.primaryClause)
            assertEquals(pdf + (if (bashkir) 43 else 61), row.primarySourceUrl)
            assertNull(row.publishedOn)
            assertTrue(row.notice.contains("11.03.2025"))
            assertTrue(row.notice.contains("30.12.2026"))
            assertTrue(row.notice.contains("отсутствие других строк не означает разрешение"))
        }
        assertEquals(90, releaseV1FishingPlaces("").size)
    }

    @Test fun bashkirWaterSectionsAndSpeciesRemainExplicit() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-BA")
        assertEquals("Республика Башкортостан", releaseV1FishingPlaceLabel("RU-BA"))
        val general = setOf("bashkortostan-50-belaya", "bashkortostan-50-spring", "bashkortostan-50-winter")
        val pike = rows("fish-pike")
        assertEquals(general, pike.map { it.id }.toSet())
        val belaya = pike.single { it.id == "bashkortostan-50-belaya" }
        assertNull(belaya.period)
        listOf("Юлдузовского", "Ангасяк", "Красный Яр", "Бачурино").forEach { assertTrue(belaya.water.contains(it)) }
        val spring = pike.single { it.id == "bashkortostan-50-spring" }
        assertTrue(spring.water.contains("Павловское и Нижнекамское"))
        assertTrue(spring.notice.contains("вне нерестовых участков приложения № 2"))
        assertTrue(pike.single { it.id == "bashkortostan-50-winter" }.water.contains("Только зимовальные ямы"))
        assertEquals(general + "bashkortostan-50-species", rows("fish-sterlet").map { it.id }.toSet())
        assertEquals(general + "bashkortostan-50-species", rows("fish-grayling").map { it.id }.toSet())
        assertEquals(general, rows("fish-amur-sturgeon").map { it.id }.toSet())
        assertEquals(general, rows("fish-sakhalin-taimen").map { it.id }.toSet())
        val sig = rows("fish-whitefish").single { it.id == "bashkortostan-50-sig" }
        assertTrue(sig.water.contains("Только озеро Банное"))
        assertTrue(sig.notice.contains("не все рыбы семейства сиговых"))
        assertTrue(rows("fish-trout").single { it.id == "bashkortostan-50-trout" }.notice.contains("пресноводная жилая форма"))
    }

    @Test fun udmurtSeasonDoesNotExtendToAllWatersAndTaxaRemainExplicit() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-UD")
        assertEquals("Удмуртская Республика", releaseV1FishingPlaceLabel("RU-UD"))
        val spring = rows("fish-pike").single()
        assertEquals("udmurtia-77-spring", spring.id)
        assertTrue(spring.water.contains("Нижнекамское водохранилище"))
        assertTrue(spring.notice.contains("Не распространять этот срок на все водоёмы Удмуртии"))
        assertTrue(spring.notice.contains("до двух крючков"))
        val sturgeon = rows("fish-sterlet").single { it.id == "udmurtia-77-sturgeons" }
        assertNull(sturgeon.period)
        assertTrue(sturgeon.notice.contains("не подтверждает обитание"))
        assertEquals(setOf("fish-sterlet", "fish-siberian-sturgeon", "fish-amur-sturgeon"), sturgeon.articleIds)
        assertEquals(setOf("udmurtia-77-spring", "udmurtia-77-taimen"), rows("fish-siberian-taimen").map { it.id }.toSet())
        assertEquals(setOf("udmurtia-77-spring"), rows("fish-sakhalin-taimen").map { it.id }.toSet())
        assertTrue(rows("fish-trout").single { it.id == "udmurtia-77-trout" }.notice.contains("пресноводная жилая форма"))
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", "RU-AMU").isEmpty())
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", null).isEmpty())
    }
}
