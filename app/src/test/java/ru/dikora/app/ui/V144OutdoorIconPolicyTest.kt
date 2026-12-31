package ru.dikora.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.ui.screens.v144OutdoorIconPath

class V144OutdoorIconPolicyTest {
    @Test fun swissRemainsByteExact() {
        for (name in listOf("animals", "preparation", "map", "reference", "fish", "home", "community", "settings", "grounds")) {
            assertEquals("images/dalveter/v106/$name.webp", v144OutdoorIconPath(name, AppearanceBasePalette.SWISS))
        }
    }

    @Test fun taigaV2SelectsOnlyTwoDecorativeCards() {
        assertEquals("images/dalveter/gds001/animals.webp", v144OutdoorIconPath("animals", AppearanceBasePalette.TAIGA_V2))
        assertEquals("images/dalveter/gds001/preparation.webp", v144OutdoorIconPath("preparation", AppearanceBasePalette.TAIGA_V2))
    }

    @Test fun allOtherPalettesRetainExistingCardAssets() {
        for (palette in AppearanceBasePalette.values().filterNot { it == AppearanceBasePalette.TAIGA_V2 }) {
            for (name in listOf("animals", "preparation")) {
                assertEquals("images/dalveter/v106/$name.webp", v144OutdoorIconPath(name, palette))
            }
        }
    }

    @Test fun taigaV2RetainsEveryOtherRole() {
        for (name in listOf("map", "reference", "fish", "home", "community", "settings", "grounds", "ballistics")) {
            assertEquals("images/dalveter/v106/$name.webp", v144OutdoorIconPath(name, AppearanceBasePalette.TAIGA_V2))
        }
    }
}
