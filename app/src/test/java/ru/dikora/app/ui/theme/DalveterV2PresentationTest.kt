package ru.dikora.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings

class DalveterV2PresentationTest {
    @Test fun exactSevenMotifsAreDistinctAndLegacyMapDefaultIsNeverOptedIn() {
        val variants = listOf(
            AppearanceBasePalette.TAIGA_V2 to DalveterV2Motif.CONTOUR,
            AppearanceBasePalette.MARBLE_V2 to DalveterV2Motif.MARBLE,
            AppearanceBasePalette.AURORA_V2 to DalveterV2Motif.AURORA,
            AppearanceBasePalette.GRAPHITE_V2 to DalveterV2Motif.GRAPHITE,
            AppearanceBasePalette.WOOD_V2 to DalveterV2Motif.WOOD,
            AppearanceBasePalette.LAKE_V2 to DalveterV2Motif.LAKE,
            AppearanceBasePalette.STONE_V2 to DalveterV2Motif.STONE,
        )
        assertEquals(7, variants.map { (palette, motif) ->
            val chosen = AppearanceSettings(basePalette = palette, glassMode = AppearanceGlassMode.CLEAR)
            requireNotNull(resolveDalveterV2Presentation(chosen, resolveDalveterAppearanceScheme(chosen, true)))
                .motif.also { assertEquals(motif, it) }
        }.toSet().size)
        for (old in AppearanceBasePalette.entries.filterNot { it.name.endsWith("_V2") }) {
            val chosen = AppearanceSettings(basePalette = old, glassMode = AppearanceGlassMode.CLEAR)
            assertNull(resolveDalveterV2Presentation(chosen, resolveDalveterAppearanceScheme(chosen, true)))
        }
        assertNull(resolveDalveterV2Presentation(AppearanceSettings(), LegacyMapDarkColors))
        assertNull(resolveDalveterV2Presentation(AppearanceSettings(), LegacyMapLightColors))
    }

    @Test fun allV2DecorationsRespectOpaqueTextContrastIntensityAndMotionChoices() {
        for (palette in AppearanceBasePalette.entries.filter { it.name.endsWith("_V2") })
            for (dark in listOf(false, true))
                for (custom in listOf(null, "#FFFFFF", "#000000", "#FF0000", "#246BD6")) {
                    val chosen = AppearanceSettings(basePalette = palette, accentHex = custom)
                    val colors = resolveDalveterAppearanceScheme(chosen,dark)
                    val inks = listOf(colors.onSurface, colors.onSurfaceVariant, colors.primary,
                        colors.secondary, colors.tertiary, colors.error)
                    val off = requireNotNull(resolveDalveterV2Presentation(chosen, colors))
                    assertEquals(colors.surface, off.center)
                    assertEquals(off.center, off.top)
                    assertEquals(off.center, off.bottom)
                    assertEquals(0f, off.ornament.alpha, 0f)
                    for (mode in AppearanceGlassMode.entries)
                        for (intensity in listOf(0,25,50,100)) {
                            val setting = chosen.copy(glassMode=mode,glassIntensity=intensity)
                            val token = requireNotNull(resolveDalveterV2Presentation(setting,colors))
                            assertEquals(token,resolveDalveterV2Presentation(setting.copy(motion=AppearanceMotion.OFF),colors))
                            assertEquals(off.center, token.center)
                            if (mode==AppearanceGlassMode.OFF || intensity==0) assertEquals(off,token)
                            assertTrue(token.ornament.alpha in 0f..0.145f) // allow 8-bit alpha rounding
                            assertEquals(1f,token.rim.alpha,0f)
                            for (i in 0..32) for (stop in listOf(
                                token.top.copy(alpha=i/32f).compositeOver(token.center),
                                token.bottom.copy(alpha=i/32f).compositeOver(token.center))) {
                                assertEquals(1f,stop.alpha,0f)
                                for (ink in inks) assertTrue("V2 decorative panel contrast $palette/$dark/$mode/$intensity", contrast(ink,stop)>=4.5f)
                            }
                        }
                }
    }
    private fun contrast(a: Color,b: Color): Float {
        val x=a.luminance(); val y=b.luminance()
        return (maxOf(x,y)+0.05f)/(minOf(x,y)+0.05f)
    }
}
