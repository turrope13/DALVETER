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
import ru.dikora.app.ui.theme.PearlLightColors
import ru.dikora.app.ui.theme.PearlDarkColors
import ru.dikora.app.ui.theme.NatureLightColors
import ru.dikora.app.ui.theme.NatureDarkColors
import ru.dikora.app.ui.theme.TaigaLightColors
import ru.dikora.app.ui.theme.TaigaDarkColors
import ru.dikora.app.ui.theme.MarbleLightColors
import ru.dikora.app.ui.theme.MarbleDarkColors
import ru.dikora.app.ui.theme.WoodLightColors
import ru.dikora.app.ui.theme.WoodDarkColors
import org.junit.Assert.assertSame
import ru.dikora.app.data.appearance.AppearanceCodec
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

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


    @Test
    fun newPremiumPresetsUseExactPairedColorsAndAccessibleRoles() {
        val rows = listOf(
            PremiumRow(AppearanceBasePalette.PEARL, false, PearlLightColors,
                Color(0xFFEDF1F8), Color(0xFFFFFFFF), Color(0xFF5245B8)),
            PremiumRow(AppearanceBasePalette.PEARL, true, PearlDarkColors,
                Color(0xFF101727), Color(0xFF24324D), Color(0xFFCDD8FF)),
            PremiumRow(AppearanceBasePalette.NATURE, false, NatureLightColors,
                Color(0xFFF0F3ED), Color(0xFFFFFFFB), Color(0xFF21604C)),
            PremiumRow(AppearanceBasePalette.NATURE, true, NatureDarkColors,
                Color(0xFF13231D), Color(0xFF233C31), Color(0xFFBBEACE)),
            PremiumRow(AppearanceBasePalette.TAIGA, false, TaigaLightColors,
                Color(0xFFE7F1F1), Color(0xFFF8FCFC), Color(0xFF225D5D)),
            PremiumRow(AppearanceBasePalette.TAIGA, true, TaigaDarkColors,
                Color(0xFF102326), Color(0xFF1D3438), Color(0xFFC7EAE8)),
            PremiumRow(AppearanceBasePalette.MARBLE, false, MarbleLightColors,
                Color(0xFFF1F2F5), Color(0xFFFEFEFF), Color(0xFF684974)),
            PremiumRow(AppearanceBasePalette.MARBLE, true, MarbleDarkColors,
                Color(0xFF171920), Color(0xFF2C2F3A), Color(0xFFE3D5EC)),
            PremiumRow(AppearanceBasePalette.WOOD, false, WoodLightColors,
                Color(0xFFF5EEE4), Color(0xFFFFF9EF), Color(0xFF74462D)),
            PremiumRow(AppearanceBasePalette.WOOD, true, WoodDarkColors,
                Color(0xFF241B16), Color(0xFF382B22), Color(0xFFEDD1B6))
        )
        for (row in rows) {
            val label = "${row.base} dark=${row.dark}"
            val scheme = row.scheme
            assertEquals(row.background, scheme.background)
            assertEquals(row.surface, scheme.surface)
            assertEquals(row.primary, scheme.primary)
            assertSame(scheme, resolveDalveterAppearanceScheme(
                AppearanceSettings(basePalette = row.base), row.dark
            ))
            checkSurfaces(label, scheme)
            val reference = if (row.dark) VioletDarkColors else VioletLightColors
            assertEquals(semanticRoles(reference), semanticRoles(scheme))
            assertContrast("$label primary button", scheme.onPrimary, scheme.primary, 4.5)
            assertContrast("$label selected", scheme.onPrimaryContainer, scheme.primaryContainer, 4.5)
            assertContrast("$label selected badge", scheme.onPrimaryContainer,
                composite(scheme.onPrimaryContainer, scheme.primaryContainer, 0.14f), 4.5)
            for (foreground in listOf(scheme.onSurface, scheme.onSurfaceVariant, scheme.primary,
                    scheme.secondary, scheme.tertiary, scheme.error)) {
                assertContrast("$label selected text", foreground, scheme.primaryContainer, 4.5)
            }
            val surfaces = listOf(scheme.background, scheme.surface, scheme.surfaceVariant,
                scheme.surfaceDim, scheme.surfaceBright, scheme.surfaceContainerLowest,
                scheme.surfaceContainerLow, scheme.surfaceContainer, scheme.surfaceContainerHigh,
                scheme.surfaceContainerHighest, scheme.primaryContainer)
            for (surface in surfaces) {
                assertContrast("$label tinted action", scheme.primary,
                    composite(scheme.primary, surface, 0.2f), 4.5)
            }
        }
        // Every new base has its own actual light and dark scheme. A custom
        // accent can change only accents, never the chosen surface or statuses.
        assertEquals(10, rows.map { Triple(it.background, it.surface, it.primary) }.toSet().size)
        for (row in rows) {
            val custom = resolveDalveterAppearanceScheme(
                AppearanceSettings(basePalette = row.base, accentHex = "#28765D"), row.dark
            )
            assertEquals(row.background, custom.background)
            assertEquals(row.surface, custom.surface)
            assertEquals(semanticRoles(row.scheme), semanticRoles(custom))
        }
    }

    @Test
    fun sevenV2PalettesAreDistinctReadableAndKeepCustomAccentAndSemanticRoles() {
        val tokens = listOf("taiga-v2", "marble-v2", "aurora-v2", "graphite-v2", "wood-v2", "lake-v2", "stone-v2")
        val exactDarkBackground = listOf(0xFF07110F, 0xFF151C1A, 0xFF0A0D1D, 0xFF0D1014, 0xFF22160F, 0xFF061A23, 0xFF15191C)
        val seen = mutableSetOf<Triple<Color,Color,Color>>()
        for ((index, token) in tokens.withIndex()) for (dark in listOf(false, true)) {
            val value = AppearanceCodec.decode("5|$token|default|outline|off|50|normal|comfortable|inherit|system|flat")
            val base = resolveDalveterAppearanceScheme(value, dark)
            assertTrue("V2_STYLE_PALETTE_REQUIRED $token", value.basePalette.name.endsWith("_V2"))
            if (dark) assertEquals(Color(exactDarkBackground[index]), base.background)
            assertTrue("Distinct scheme $token/$dark", seen.add(Triple(base.background, base.surface, base.primary)))
            val reference = if (dark) VioletDarkColors else VioletLightColors
            assertEquals(semanticRoles(reference), semanticRoles(base))
            for (seed in listOf(null, "#FFFFFF", "#000000", "#FF0000", "#246BD6", "#13845A")) {
                val custom = resolveDalveterAppearanceScheme(value.copy(accentHex = seed), dark)
                assertEquals(base.background, custom.background)
                assertEquals(base.surface, custom.surface)
                assertEquals(semanticRoles(base), semanticRoles(custom))
                checkSurfaces("$token/$dark/$seed", custom)
                assertContrast("button", custom.onPrimary, custom.primary, 4.5)
                assertContrast("selected", custom.onPrimaryContainer, custom.primaryContainer, 4.5)
                assertContrast("selected badge", custom.onPrimaryContainer,
                    composite(custom.onPrimaryContainer, custom.primaryContainer, 0.14f), 4.5)
                for (surface in listOf(custom.background, custom.surface, custom.surfaceVariant, custom.surfaceDim,
                    custom.surfaceBright, custom.surfaceContainerLowest, custom.surfaceContainerLow,
                    custom.surfaceContainer, custom.surfaceContainerHigh, custom.surfaceContainerHighest, custom.primaryContainer)) {
                    assertContrast("action/$token/$dark/$seed", custom.primary, composite(custom.primary, surface, 0.2f), 4.5)
                }
                for (foreground in listOf(custom.onSurface, custom.onSurfaceVariant, custom.primary,
                    custom.secondary, custom.tertiary, custom.error)) {
                    assertContrast("selected text/$token/$dark/$seed", foreground, custom.primaryContainer, 4.5)
                }
            }
        }
        assertEquals(14, seen.size)
    }

    private data class PremiumRow(
        val base: AppearanceBasePalette,
        val dark: Boolean,
        val scheme: ColorScheme,
        val background: Color,
        val surface: Color,
        val primary: Color,
    )

    private fun semanticRoles(s: ColorScheme) = listOf(
        s.secondary, s.onSecondary, s.secondaryContainer, s.onSecondaryContainer,
        s.tertiary, s.onTertiary, s.tertiaryContainer, s.onTertiaryContainer,
        s.error, s.onError, s.errorContainer, s.onErrorContainer
    )

    private fun composite(foreground: Color, background: Color, alpha: Float) = Color(
        red = foreground.red * alpha + background.red * (1f - alpha),
        green = foreground.green * alpha + background.green * (1f - alpha),
        blue = foreground.blue * alpha + background.blue * (1f - alpha)
    )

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
