package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.profile.HomeRegionCatalog
import ru.dikora.app.ui.screens.*

class ReleaseV1FishingPlaceSelectionTest {
    @Test fun allSharedDirectoryLabelsPlusCaspianAreSearchable() {
        val all = releaseV1FishingPlaces("")
        val directory = HomeRegionCatalog.search("")
        assertEquals(89, directory.size)
        assertEquals(90, all.size)
        assertEquals(90, all.map { it.id }.toSet().size)
        assertEquals(directory.map { it.id to it.name }.toSet(), all.filter { it.id != RELEASE_V1_CASPIAN_PLACE_ID }.map { it.id to it.label }.toSet())
        assertEquals(setOf("RU-MOW", "RU-MOS"), releaseV1FishingPlaces("моск").map { it.id }.toSet())
        assertEquals(RELEASE_V1_CASPIAN_PLACE_ID, releaseV1FishingPlaces("КАСПИЙСКОЕ").single().id)
        assertEquals("Москва", releaseV1FishingPlaceLabel("RU-MOW"))
        assertEquals("Московская область", releaseV1FishingPlaceLabel("RU-MOS"))
        assertTrue(releaseV1FishingPlaces("несуществующий регион").isEmpty())
    }
    @Test fun exactMappingRetainsAllCurrentRulesWithoutUnknownFallback() {
        val expected = mapOf(
            "RU-MOW" to ReleaseV1FishingRegion.MOSCOW, "RU-MOS" to ReleaseV1FishingRegion.MOSCOW,
            "RU-MUR" to ReleaseV1FishingRegion.MURMANSK, "RU-SAK" to ReleaseV1FishingRegion.SAKHALIN,
            "RU-BEL" to ReleaseV1FishingRegion.BELGOROD, "RU-BRY" to ReleaseV1FishingRegion.BRYANSK,
            "RU-VLA" to ReleaseV1FishingRegion.VLADIMIR, "RU-VLG" to ReleaseV1FishingRegion.VOLOGDA,
            "RU-IVA" to ReleaseV1FishingRegion.IVANOVO, "RU-KLU" to ReleaseV1FishingRegion.KALUGA,
            "RU-KOS" to ReleaseV1FishingRegion.KOSTROMA, "RU-KRS" to ReleaseV1FishingRegion.KURSK,
            "RU-NIZ" to ReleaseV1FishingRegion.NIZHNY, "RU-ORL" to ReleaseV1FishingRegion.OREL,
            "RU-RYA" to ReleaseV1FishingRegion.RYAZAN, "RU-SMO" to ReleaseV1FishingRegion.SMOLENSK,
            "RU-TAM" to ReleaseV1FishingRegion.TAMBOV, "RU-TVE" to ReleaseV1FishingRegion.TVER,
            "RU-TUL" to ReleaseV1FishingRegion.TULA, "RU-YAR" to ReleaseV1FishingRegion.YAROSLAVL,
            "RU-AST" to ReleaseV1FishingRegion.ASTRAKHAN, "RU-KL" to ReleaseV1FishingRegion.KALMYKIA,
            "RU-VOR" to ReleaseV1FishingRegion.VORONEZH, "RU-VGG" to ReleaseV1FishingRegion.VOLGOGRAD,
            "RU-KDA" to ReleaseV1FishingRegion.KRASNODAR, "RU-KGD" to ReleaseV1FishingRegion.KALININGRAD,
            "RU-LEN" to ReleaseV1FishingRegion.LENINGRAD, "RU-SPE" to ReleaseV1FishingRegion.PETERSBURG,
            "RU-ARK" to ReleaseV1FishingRegion.ARKHANGELSK, "RU-KO" to ReleaseV1FishingRegion.KOMI,
            "RU-KR" to ReleaseV1FishingRegion.KARELIA, "RU-SAM" to ReleaseV1FishingRegion.SAMARA,
            "RU-TA" to ReleaseV1FishingRegion.TATARSTAN,
            "RU-PSK" to ReleaseV1FishingRegion.PSKOV, "RU-NGR" to ReleaseV1FishingRegion.NOVGOROD,
            "RU-BA" to ReleaseV1FishingRegion.BASHKORTOSTAN, "RU-UD" to ReleaseV1FishingRegion.UDMURTIA,
            "RU-ME" to ReleaseV1FishingRegion.MARI_EL, "RU-CU" to ReleaseV1FishingRegion.CHUVASHIA,
            "RU-MO" to ReleaseV1FishingRegion.MORDOVIA, "RU-PNZ" to ReleaseV1FishingRegion.PENZA,
            "RU-SAR" to ReleaseV1FishingRegion.SARATOV, "RU-ORE" to ReleaseV1FishingRegion.ORENBURG,
            "RU-KIR" to ReleaseV1FishingRegion.KIROV, "RU-PER" to ReleaseV1FishingRegion.PERM,
            "RU-DA" to ReleaseV1FishingRegion.DAGESTAN, "RU-CE" to ReleaseV1FishingRegion.CHECHNYA,
            "RU-KB" to ReleaseV1FishingRegion.KABARDINO_BALKARIA, "RU-SE" to ReleaseV1FishingRegion.NORTH_OSSETIA,
            RELEASE_V1_CASPIAN_PLACE_ID to ReleaseV1FishingRegion.CASPIAN
        )
        assertEquals(50, expected.size)
        val ids = listOf("fish-pike", "fish-burbot", "fish-roach", "fish-zander", "fish-tench", "fish-ide", "fish-asp", "fish-bream", "fish-trout", "fish-whitefish", "fish-pink-salmon", "fish-sterlet")
        for (place in releaseV1FishingPlaces("")) for (id in ids) {
            val baseline = expected[place.id]?.let { releaseV1FishingRulesFor(id, it) }.orEmpty()
            assertEquals("${place.id} $id", baseline, releaseV1FishingRulesForPlace(id, place.id))
        }
        assertEquals("Амурская область", releaseV1FishingPlaceLabel("RU-AMU"))
        assertTrue(releaseV1FishingRulesForPlace("fish-burbot", "RU-AMU").isEmpty())
        for (invalid in listOf(null, "", "MOSCOW", "Москва", "RU-MOS ", "WATER-CASPIAN-1")) {
            assertNull(releaseV1FishingPlaceLabel(invalid))
            assertTrue(releaseV1FishingRulesForPlace("fish-burbot", invalid).isEmpty())
        }
    }
}
