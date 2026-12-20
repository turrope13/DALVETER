package ru.dikora.app.data.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI

class FishingOfficialSourcesTest {
    private val national = "https://fish.gov.ru/dokumenty/spravochnaya-informacziya/"

    @Test fun kaliningradHasTerritorialDirectoryAndNationalIndex() {
        assertEquals(
            listOf("https://fish.gov.ru/territorial_adm/zapadno-baltijskoe/", national),
            FishingOfficialSources.forRegion("RU-KGD").map { it.url },
        )
    }

    @Test fun chukotkaShowsOfficialDirectoriesWithoutChoosingARule() {
        assertEquals(
            listOf(
                "https://fish.gov.ru/territorial_adm/severo-vostochnoe/",
                "https://prim.fish.gov.ru/activities/organizatsiya-rybolovstva/vnesenie-izmeneniy/",
                "https://vstu.fish.gov.ru/docs/prikazi-i-rasporiazheniia-mini/",
                national,
            ),
            FishingOfficialSources.forRegion("RU-CHU").map { it.url },
        )
    }

    @Test fun absentOrUnknownRegionOnlyOffersNationalIndex() {
        for (region in listOf(null, "RU-MOW", "", "https://example.invalid/", "RU-CHU?unsafe")) {
            assertEquals(listOf(national), FishingOfficialSources.forRegion(region).map { it.url })
        }
    }

    @Test fun everyLinkIsFixedHttpsAndUsesAnOfficialHost() {
        val allowedHosts = setOf("fish.gov.ru", "prim.fish.gov.ru", "vstu.fish.gov.ru")
        val sources = listOf(null, "RU-KGD", "RU-CHU").flatMap(FishingOfficialSources::forRegion)
        assertTrue(sources.map { it.url }.distinct().size == 5)
        for (source in sources) {
            val uri = URI(source.url)
            assertTrue(source.label.isNotBlank())
            assertEquals("https", uri.scheme)
            assertTrue(uri.host in allowedHosts)
            assertTrue(uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null)
        }
    }
}
