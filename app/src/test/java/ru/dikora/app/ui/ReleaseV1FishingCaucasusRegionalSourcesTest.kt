package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingCaucasusRegionalSourcesTest {
    @Test fun exactPrimaryRowsPreserveRegionAndDocumentScope() {
        val rows = releaseV1CaucasusRegionalRows
        assertEquals(13, rows.size)
        assertEquals(13, rows.map { it.id }.toSet().size)
        assertEquals(mapOf(ReleaseV1FishingRegion.DAGESTAN to 11, ReleaseV1FishingRegion.CHECHNYA to 2),
            rows.groupingBy { it.region }.eachCount())
        val pdf = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page="
        val expected = mapOf(
            "dagestan-53-mouths-1km" to Triple("В течение всего года", "п. 53", 44),
            "dagestan-53-mouths-2km" to Triple("В течение всего года", "п. 53", 44),
            "dagestan-53-springs" to Triple("В течение всего года", "п. 53", 44),
            "dagestan-53-rail-bridges" to Triple("В течение всего года", "п. 53", 45),
            "dagestan-53-coast" to Triple("В течение всего года", "п. 53", 45),
            "dagestan-53-spring" to Triple("15 апреля — 15 июня", "п. 53", 45),
            "dagestan-53-channels-spring" to Triple("1 марта — 15 июня", "п. 53", 45),
            "dagestan-53-channels-autumn" to Triple("1 ноября — 31 декабря", "п. 53", 45),
            "dagestan-53-sturgeons" to Triple(null, "п. 53", 45),
            "dagestan-53-salmon" to Triple(null, "п. 53", 45),
            "dagestan-53-trout" to Triple(null, "п. 53", 45),
            "chechnya-80-spring" to Triple("15 апреля — 15 июня", "п. 80", 62),
            "chechnya-80-sturgeons" to Triple(null, "п. 80", 62)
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
    }

    @Test fun dagestanYearRoundSpatialAndSeasonalRestrictionsRemainExplicit() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-DA")
        assertEquals("Республика Дагестан", releaseV1FishingPlaceLabel("RU-DA"))
        val general = setOf("dagestan-53-mouths-1km", "dagestan-53-mouths-2km", "dagestan-53-springs",
            "dagestan-53-rail-bridges", "dagestan-53-coast", "dagestan-53-spring", "dagestan-53-channels-spring", "dagestan-53-channels-autumn")
        val pike = rows("fish-pike")
        assertEquals(general, pike.map { it.id }.toSet())
        assertTrue(pike.single { it.id == "dagestan-53-mouths-1km" }.water.contains("радиус 1 км"))
        assertTrue(pike.single { it.id == "dagestan-53-mouths-2km" }.water.contains("Терек, Сулак, Самур, Подсамурок, Средняя и Кума"))
        assertTrue(pike.single { it.id == "dagestan-53-mouths-2km" }.water.contains("радиусом 2 км"))
        assertTrue(pike.single { it.id == "dagestan-53-rail-bridges" }.water.contains("на каждой из них"))
        assertTrue(pike.single { it.id == "dagestan-53-coast" }.notice.contains("не переносить этот запрет на всё Каспийское море"))
        val spring = pike.single { it.id == "dagestan-53-spring" }
        assertTrue(spring.notice.contains("без отдельного исключения для снасти"))
        val channelsSpring = pike.single { it.id == "dagestan-53-channels-spring" }
        val channelsAutumn = pike.single { it.id == "dagestan-53-channels-autumn" }
        assertEquals(channelsSpring.water, channelsAutumn.water)
        assertTrue(channelsSpring.water.contains("Юзбаш"))
        assertEquals(general + "dagestan-53-sturgeons", rows("fish-sterlet").map { it.id }.toSet())
        assertTrue(rows("fish-salmon").single { it.id == "dagestan-53-salmon" }.notice.contains("лишь часть"))
        assertTrue(rows("fish-trout").single { it.id == "dagestan-53-trout" }.notice.contains("не отменяет сезонные и территориальные запреты"))
    }

    @Test fun chechnyaProhibitionsRemainSeparateAndNoRegionalFallbackExists() {
        fun rows(id: String) = releaseV1FishingRulesForPlace(id, "RU-CE")
        assertEquals("Чеченская Республика", releaseV1FishingPlaceLabel("RU-CE"))
        val spring = rows("fish-pike").single()
        assertEquals("chechnya-80-spring", spring.id)
        assertTrue(spring.notice.contains("без отдельного исключения для снасти"))
        val sturgeon = rows("fish-sterlet").single { it.id == "chechnya-80-sturgeons" }
        assertNull(sturgeon.period)
        assertTrue(sturgeon.notice.contains("не весь перечень"))
        assertTrue(sturgeon.notice.contains("не подтверждает обитание"))
        assertEquals(setOf("chechnya-80-spring"), rows("fish-trout").map { it.id }.toSet())
        assertEquals(setOf("chechnya-80-spring"), rows("fish-salmon").map { it.id }.toSet())
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", "RU-AMU").isEmpty())
        assertTrue(releaseV1FishingRulesForPlace("fish-pike", null).isEmpty())
    }
}
