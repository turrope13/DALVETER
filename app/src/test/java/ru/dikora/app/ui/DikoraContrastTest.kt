package ru.dikora.app.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dikora.app.ui.theme.DarkColors
import ru.dikora.app.ui.theme.LightColors
import ru.dikora.app.ui.theme.LegacyMapLightColors
import ru.dikora.app.ui.theme.LegacyMapDarkColors

/**
 * §12 (ЭТАП018) visual premium: WCAG 2.1 contrast of the *actual* colorScheme
 * pairs used for results, buttons and states — light and dark.
 * Thresholds: 4.5 for body text pairs, 3.0 for borders/outlines (large/non-text).
 * Reads the same LightColors/DarkColors objects DikoraTheme applies (no literals copied).
 * Pure JVM — no Compose rule: the theme drives entrance motion, which never idles
 * under Robolectric's master-idling policy (observed in CI #148).
 */
class DikoraContrastTest {

    @Test fun lightTextPairsMeetWcagAa() = checkPairs("light", LightColors)
    @Test fun darkTextPairsMeetWcagAa() = checkPairs("dark", DarkColors)
    @Test fun legacyMapLightTextPairsRemainAccessible() = checkPairs("legacy-map-light", LegacyMapLightColors)
    @Test fun legacyMapDarkTextPairsRemainAccessible() = checkPairs("legacy-map-dark", LegacyMapDarkColors)

    @Test fun navigationUsesAccessibleActualPairs() {
        for ((mode, scheme) in listOf("light" to LightColors, "dark" to DarkColors)) {
            // New bottom surface and labels/inactive icons use these exact roles.
            assertRatio("$mode navigation selected label", scheme.primary, scheme.surface, 4.5)
            assertRatio("$mode navigation inactive label/icon", scheme.onSurfaceVariant, scheme.surface, 4.5)
            assertRatio("$mode navigation selected icon", scheme.onPrimaryContainer, scheme.primaryContainer, 3.0)
        }
    }

    private fun checkPairs(mode: String, scheme: ColorScheme) {
        // Body text pairs (AA 4.5:1)
        assertRatio("$mode onSurface/surface", scheme.onSurface, scheme.surface, 4.5)
        assertRatio("$mode onBackground/background", scheme.onBackground, scheme.background, 4.5)
        assertRatio("$mode onSurfaceVariant/surfaceVariant", scheme.onSurfaceVariant, scheme.surfaceVariant, 4.5)
        assertRatio("$mode onPrimary/primary", scheme.onPrimary, scheme.primary, 4.5)
        assertRatio("$mode onPrimaryContainer/primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, 4.5)
        assertRatio("$mode onSecondary/secondary", scheme.onSecondary, scheme.secondary, 4.5)
        assertRatio("$mode onSecondaryContainer/secondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer, 4.5)
        assertRatio("$mode onTertiary/tertiary", scheme.onTertiary, scheme.tertiary, 4.5)
        assertRatio("$mode onTertiaryContainer/tertiaryContainer", scheme.onTertiaryContainer, scheme.tertiaryContainer, 4.5)
        assertRatio("$mode onError/error", scheme.onError, scheme.error, 4.5)
        assertRatio("$mode onErrorContainer/errorContainer", scheme.onErrorContainer, scheme.errorContainer, 4.5)
        // Borders and outlines (non-text AA 3:1)
        assertRatio("$mode outline/surface", scheme.outline, scheme.surface, 3.0)
        assertRatio("$mode outlineVariant/surface", scheme.outlineVariant, scheme.surface, 3.0)
    }

    private fun assertRatio(name: String, foreground: Color, background: Color, min: Double) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            "WCAG contrast $name = %.2f (need ≥ %.1f)".format(ratio, min),
            ratio >= min,
        )
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        val (hi, lo) = if (la >= lb) la to lb else lb to la
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun relativeLuminance(c: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92 else Math.pow((d + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    }
}
