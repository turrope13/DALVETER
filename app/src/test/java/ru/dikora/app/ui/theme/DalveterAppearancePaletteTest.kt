package ru.dikora.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import kotlin.math.pow

class DalveterAppearancePaletteTest {
    @Test
    fun defaultAndMalformedValuesReturnTheExactApprovedScheme() {
        for ((dark, base) in modes()) {
            for (hex in listOf(null, "", "FFFFFF", "#123", "#FFFFFFFF", "#GG1234", " #ABCDEF", "#ABCDEF\n", "#АBCDEF")) {
                assertSame(base, appearanceColorScheme(base, hex, dark))
            }
            assertEquals(
                appearanceColorScheme(base, "#16A96B", dark).primary,
                appearanceColorScheme(base, "#16a96b", dark).primary
            )
        }
    }

    @Test
    fun customColorOnlyUpdatesAccentRolesAndKeepsSemanticAndNeutralRoles() {
        for ((dark, base) in modes()) {
            val result = appearanceColorScheme(base, "#246BD6", dark)
            assertTrue(result.primary != base.primary)
            assertEquals(result.primary, result.surfaceTint)
            assertEquals(
                neutralAndSemanticRoles(base),
                neutralAndSemanticRoles(result)
            )
            // Keep the exact old readable-seed rule for the two original bases.
            // New, denser palettes can require a lighter/darker accent. Their
            // fully readable endpoints must still remain exact.
            val original = base === LightColors || base === DarkColors ||
                base === VioletLightColors || base === VioletDarkColors
            val readableSeed = if (original) {
                if (dark) "#FFF4C7" else "#143F72"
            } else if (dark) "#FFFFFF" else "#000000"
            val readableColor = if (original) {
                if (dark) Color(0xFFFFF4C7) else Color(0xFF143F72)
            } else if (dark) Color.White else Color.Black
            assertEquals(readableColor, appearanceColorScheme(base, readableSeed, dark).primary)
        }
    }

    @Test
    fun generatedColorsMeetAaAcrossArbitrarySeedsAndBothModes() {
        val seeds = listOf("#246BD6", "#13845A", "#B65C20", "#B83C87", "#526684", "#6850E8",
            "#6353DD", "#7C9AFE", "#28765D", "#9CE0B8", "#276A6A", "#91D6D1", "#694A75", "#D0B9DF", "#8C5536", "#E5BB94")
        for ((dark, base) in modes()) {
            for (seed in seeds) verifyContrast(appearanceColorScheme(base, seed, dark), seed, dark)
            for (red in 0..255 step 17) {
                for (green in 0..255 step 17) {
                    for (blue in 0..255 step 17) {
                        val seed = String.format(Locale.ROOT, "#%02X%02X%02X", red, green, blue)
                        verifyContrast(appearanceColorScheme(base, seed, dark), seed, dark)
                    }
                }
            }
        }
    }

    private fun modes() = listOf(
        false to LightColors, true to DarkColors,
        false to VioletLightColors, true to VioletDarkColors,
        false to PearlLightColors,
        true to PearlDarkColors,
        false to NatureLightColors,
        true to NatureDarkColors,
        false to TaigaLightColors,
        true to TaigaDarkColors,
        false to MarbleLightColors,
        true to MarbleDarkColors,
        false to WoodLightColors,
        true to WoodDarkColors
    )

    private fun neutralAndSemanticRoles(s: ColorScheme) = listOf(
        s.background, s.onBackground, s.surface, s.onSurface, s.surfaceVariant, s.onSurfaceVariant,
        s.surfaceDim, s.surfaceBright, s.surfaceContainerLowest, s.surfaceContainerLow,
        s.surfaceContainer, s.surfaceContainerHigh, s.surfaceContainerHighest, s.outline,
        s.outlineVariant, s.inverseSurface, s.inverseOnSurface, s.scrim,
        s.secondary, s.onSecondary, s.secondaryContainer, s.onSecondaryContainer,
        s.tertiary, s.onTertiary, s.tertiaryContainer, s.onTertiaryContainer,
        s.error, s.onError, s.errorContainer, s.onErrorContainer
    )

    private fun verifyContrast(s: ColorScheme, seed: String, dark: Boolean) {
        val label = "$seed dark=$dark"
        val surfaces = listOf(
            s.background, s.surface, s.surfaceVariant, s.surfaceDim, s.surfaceBright,
            s.surfaceContainerLowest, s.surfaceContainerLow, s.surfaceContainer,
            s.surfaceContainerHigh, s.surfaceContainerHighest
        )
        for (background in surfaces) {
            assertContrast(label, s.primary, background)
            assertContrast("$label tinted action", s.primary, composite(s.primary, background, 0.2f))
        }
        assertContrast("$label button", s.onPrimary, s.primary)
        assertContrast("$label selected", s.onPrimaryContainer, s.primaryContainer)
        assertContrast("$label selected action", s.primary, s.primaryContainer)
        assertContrast(
            "$label selected badge",
            s.onPrimaryContainer,
            composite(s.onPrimaryContainer, s.primaryContainer, 0.14f)
        )
        for (foreground in listOf(s.onSurface, s.onSurfaceVariant, s.secondary, s.tertiary, s.error)) {
            assertContrast("$label semantic text on selected", foreground, s.primaryContainer)
        }
        assertContrast("$label inverse action", s.inversePrimary, s.inverseSurface)
        for (color in listOf(s.primary, s.onPrimary, s.primaryContainer, s.onPrimaryContainer, s.inversePrimary, s.surfaceTint)) {
            assertEquals(1f, color.alpha, 0f)
        }
    }

    private fun composite(foreground: Color, background: Color, alpha: Float) = Color(
        red = foreground.red * alpha + background.red * (1f - alpha),
        green = foreground.green * alpha + background.green * (1f - alpha),
        blue = foreground.blue * alpha + background.blue * (1f - alpha)
    )

    private fun assertContrast(label: String, foreground: Color, background: Color) {
        val a = luminance(foreground)
        val b = luminance(background)
        val ratio = (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
        assertTrue("$label: $ratio < 4.5", ratio >= 4.5)
    }

    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double {
            val x = value.toDouble()
            return if (x <= 0.04045) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4)
        }
        return channel(color.red) * 0.2126 + channel(color.green) * 0.7152 + channel(color.blue) * 0.0722
    }
}
