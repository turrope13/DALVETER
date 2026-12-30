package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingMoscowPrimarySourcesTest {
    @Test fun sixExistingAdvisoriesRetainExactPrimarySourceAndSpeciesScope() {
        val expectedPeriods = linkedMapOf(
            "moscow-coolers" to "22 марта — 1 июня",
            "moscow-other" to "1 апреля — 10 июня",
            "moscow-winter" to "1 октября — 30 апреля",
            "moscow-burbot" to "15 декабря — 15 января",
            "moscow-sterlet" to null,
            "moscow-trout" to null
        )
        val common = setOf("moscow-coolers", "moscow-other", "moscow-winter")
        val specific = mapOf("fish-burbot" to "moscow-burbot",
            "fish-sterlet" to "moscow-sterlet", "fish-trout" to "moscow-trout")
        val queries = listOf("fish-pike", "fish-burbot", "fish-sterlet", "fish-trout")
        val primary = "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf#page=90"
        for (articleId in queries) {
            val rows = releaseV1FishingRulesFor(articleId, ReleaseV1FishingRegion.MOSCOW)
            val selected = rows.filter { it.id in expectedPeriods }
            val expected = common + listOfNotNull(specific[articleId])
            assertEquals(expected, selected.map { it.id }.toSet())
            assertEquals(expected.size, selected.size)
            assertEquals(expected, rows.filter { it.primarySourceUrl == primary && it.primaryClause == "п. 122" }
                .map { it.id }.toSet())
            selected.forEach { row ->
                assertEquals(ReleaseV1FishingRegion.MOSCOW, row.region)
                assertEquals(expectedPeriods[row.id], row.period)
                assertEquals("https://moktu.fish.gov.ru/activities/rybookhrana/vnimanie-nerest/gorod-moskva-i-moskovskaya-oblast/", row.sourceUrl)
                assertNull(row.publishedOn)
                assertEquals(primary, row.primarySourceUrl)
                assertEquals("п. 122", row.primaryClause)
                assertEquals(if (row.id in common) emptySet<String>() else setOf(articleId), row.articleIds)
            }
        }
        val trout = releaseV1FishingRulesFor("fish-trout", ReleaseV1FishingRegion.MOSCOW)
            .single { it.id == "moscow-trout" }
        assertTrue(trout.notice.contains("жилой пресноводной формы кумжи"))
        assertTrue(trout.notice.contains("действующую редакцию нужно уточнить"))
        ReleaseV1FishingRegion.values().filter { it != ReleaseV1FishingRegion.MOSCOW }.forEach { region ->
            queries.forEach { articleId ->
                assertTrue(releaseV1FishingRulesFor(articleId, region).none { it.id in expectedPeriods })
            }
        }
    }
}
