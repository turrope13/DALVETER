package ru.dikora.app.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.ui.theme.DikoraTheme

/**
 * §12 (ЭТАП018) visual premium: WCAG 2.1 contrast of the *actual* colorScheme
 * pairs used for results, buttons and states — light and dark.
 * Thresholds: 4.5 for body text pairs, 3.0 for borders/outlines (large/non-text).
 * Reads MaterialTheme.colorScheme produced by DikoraTheme (no duplicated literals).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DikoraContrastTest {
    @get:Rule val compose = createComposeRule()

    @Test fun lightTextPairsMeetWcagAa() = checkPairs(dark = false)
    @Test fun darkTextPairsMeetWcagAa() = checkPairs(dark = true)

    private fun checkPairs(dark: Boolean) {
        lateinit var scheme: ColorScheme
        compose.setContent {
            DikoraTheme(darkTheme = dark) { scheme = MaterialTheme.colorScheme }
        }
        compose.waitForIdle()
        // Body text pairs (AA 4.5:1)
        assertRatio("onSurface/surface", scheme.onSurface, scheme.surface, 4.5)
        assertRatio("onBackground/background", scheme.onBackground, scheme.background, 4.5)
        assertRatio("onSurfaceVariant/surfaceVariant", scheme.onSurfaceVariant, scheme.surfaceVariant, 4.5)
        assertRatio("onPrimary/primary", scheme.onPrimary, scheme.primary, 4.5)
        assertRatio("onPrimaryContainer/primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, 4.5)
        assertRatio("onSecondary/secondary", scheme.onSecondary, scheme.secondary, 4.5)
        assertRatio("onSecondaryContainer/secondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer, 4.5)
        assertRatio("onTertiary/tertiary", scheme.onTertiary, scheme.tertiary, 4.5)
        assertRatio("onTertiaryContainer/tertiaryContainer", scheme.onTertiaryContainer, scheme.tertiaryContainer, 4.5)
        assertRatio("onError/error", scheme.onError, scheme.error, 4.5)
        assertRatio("onErrorContainer/errorContainer", scheme.onErrorContainer, scheme.errorContainer, 4.5)
        // Borders and outlines (non-text AA 3:1)
        assertRatio("outline/surface", scheme.outline, scheme.surface, 3.0)
        assertRatio("outlineVariant/surface", scheme.outlineVariant, scheme.surface, 3.0)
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
