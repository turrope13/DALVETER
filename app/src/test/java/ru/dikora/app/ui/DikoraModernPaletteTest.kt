package ru.dikora.app.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dikora.app.ui.theme.DarkColors
import ru.dikora.app.ui.theme.LightColors
import ru.dikora.app.ui.theme.VioletLightColors
import ru.dikora.app.ui.theme.VioletDarkColors

class DikoraModernPaletteTest {
    @Test
    fun previousVioletBrandColorsRemainAvailable() {
        assertEquals(Color(0xFFF7F7FC), VioletLightColors.background)
        assertEquals(Color.White, VioletLightColors.surface)
        assertEquals(Color(0xFF6850E8), VioletLightColors.primary)
        assertEquals(Color(0xFF10192B), VioletDarkColors.background)
        assertEquals(Color(0xFF1A2A43), VioletDarkColors.surface)
        assertEquals(Color(0xFFC2B5FF), VioletDarkColors.primary)
    }

    @Test
    fun approvedNeutralDefaultUsesActualColorSchemes() {
        assertEquals(Color(0xFFF7F7F8), LightColors.background)
        assertEquals(Color.White, LightColors.surface)
        assertEquals(Color(0xFF242424), LightColors.primary)
        assertEquals(Color(0xFF171717), DarkColors.background)
        assertEquals(Color(0xFF202020), DarkColors.surface)
        assertEquals(Color(0xFFF3F3F3), DarkColors.primary)
    }

    @Test
    fun lightAndDarkSurfaceRolesMeetAaContrast() {
        checkSurfaces("light", LightColors)
        checkSurfaces("dark", DarkColors)
        checkSurfaces("violet-light", VioletLightColors)
        checkSurfaces("violet-dark", VioletDarkColors)
    }

    private fun checkSurfaces(name: String, scheme: ColorScheme) {
        val surfaces = mapOf(
            "background" to scheme.background,
            "surface" to scheme.surface,
            "surfaceVariant" to scheme.surfaceVariant,
            "surfaceDim" to scheme.surfaceDim,
            "surfaceBright" to scheme.surfaceBright,
            "surfaceContainerLowest" to scheme.surfaceContainerLowest,
            "surfaceContainerLow" to scheme.surfaceContainerLow,
            "surfaceContainer" to scheme.surfaceContainer,
            "surfaceContainerHigh" to scheme.surfaceContainerHigh,
            "surfaceContainerHighest" to scheme.surfaceContainerHighest
        )
        val text = mapOf(
            "onSurface" to scheme.onSurface,
            "onSurfaceVariant" to scheme.onSurfaceVariant,
            "primary" to scheme.primary,
            "secondary" to scheme.secondary,
            "tertiary" to scheme.tertiary,
            "error" to scheme.error
        )
        for ((key, background) in surfaces) {
            for ((role, foreground) in text) {
                assertContrast("$name $role/$key", foreground, background, 4.5)
            }
            assertContrast("$name outline/$key", scheme.outline, background, 3.0)
            assertContrast("$name outlineVariant/$key", scheme.outlineVariant, background, 3.0)
        }
        assertContrast("$name inverseOnSurface", scheme.inverseOnSurface, scheme.inverseSurface, 4.5)
        assertContrast("$name inversePrimary", scheme.inversePrimary, scheme.inverseSurface, 4.5)
    }

    private fun assertContrast(label: String, foreground: Color, background: Color, minimum: Double) {
        val a = luminance(foreground)
        val b = luminance(background)
        val ratio = (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
        assertTrue("$label: $ratio < $minimum", ratio >= minimum)
    }

    private fun luminance(color: Color): Double {
        fun linear(value: Float): Double {
            val channel = value.toDouble()
            return if (channel <= 0.03928) channel / 12.92 else Math.pow((channel + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
    }
}
