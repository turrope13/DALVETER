package ru.dikora.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class DalveterGlassChromeTokensTest {
    @Test
    fun opaqueContentRemainsReadableForBothBasesAndCustomAccents() {
        for ((dark, base) in modes()) {
            for (seed in listOf(null, "#FF0000", "#FFFFFF", "#000000", "#246BD6")) {
                val scheme = appearanceColorScheme(base, seed, dark)
                for ((container, foreground) in contentPairs(scheme)) {
                    for (mode in listOf(DalveterGlassFinish.FROST, DalveterGlassFinish.CLEAR)) {
                        for (requested in listOf(25, 50, 100)) {
                            val tokens = dalveterGlassChromeTokens(
                                container, foreground, scheme.outlineVariant, glassMode = mode, intensity = requested
                            )
                            assertEquals(foreground, tokens.foreground)
                            for (stop in listOf(tokens.top, tokens.center, tokens.bottom)) {
                                assertEquals(1f, stop.alpha, 0f)
                                assertTrue("$seed dark=$dark $mode intensity=$requested contrast", contrast(tokens.foreground, stop) >= 4.5)
                            }
                            if (tokens.effectsApplied) {
                                assertEquals(mode, tokens.finishApplied)
                                assertTrue(tokens.effectiveIntensity in 1..requested)
                                assertEquals(2.dp * (tokens.effectiveIntensity / 100f), tokens.elevation)
                                if (tokens.effectiveIntensity >= 50) {
                                    assertTrue(tokens.rimTop.alpha < 1f)
                                    assertTrue(tokens.rimCenter.alpha < 1f)
                                    assertTrue(tokens.rimBottom.alpha < 1f)
                                }
                            } else {
                                assertEquals(0, tokens.effectiveIntensity)
                                assertEquals(0.dp, tokens.elevation)
                                assertEquals(tokens.center, tokens.top)
                                assertEquals(tokens.center, tokens.bottom)
                                assertTrue(contrast(tokens.rimCenter, tokens.center) >= 3.0)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun explicitReducedEffectsAndDisabledContentUseSolidFallback() {
        val base = DarkColors
        val plain = dalveterGlassChromeTokens(base.surface, base.onSurface, base.outline)
        val reduced = dalveterGlassChromeTokens(
            base.surface, base.onSurface, base.outline, effectsEnabled = false, glassMode = DalveterGlassFinish.CLEAR
        )
        val zero = dalveterGlassChromeTokens(
            base.surface, base.onSurface, base.outline, glassMode = DalveterGlassFinish.CLEAR, intensity = -20
        )
        assertEquals(plain, reduced)
        assertEquals(plain, zero)
        assertFalse(plain.effectsApplied)
        assertEquals(0.dp, plain.elevation)
        assertEquals(base.surface, plain.top)
        assertEquals(base.surface, plain.center)
        assertEquals(base.surface, plain.bottom)
        assertEquals(base.onSurface, plain.foreground)
        assertEquals(1f, plain.rimCenter.alpha, 0f)
        assertTrue(contrast(plain.rimCenter, plain.center) >= 3.0)

        val disabledInk = base.onSurface.copy(alpha = 0.38f)
        val disabledRim = base.outline.copy(alpha = 0.09f)
        val disabled = dalveterGlassChromeTokens(base.surface, disabledInk, disabledRim, glassMode = DalveterGlassFinish.CLEAR)
        assertFalse(disabled.effectsApplied)
        assertEquals(0.dp, disabled.elevation)
        assertEquals(disabledInk, disabled.foreground)
        assertEquals(disabledRim, disabled.rimCenter)
    }

    @Test
    fun invalidOpaquePairIsRepairedWithoutAVisualEffect() {
        val gray = Color(0xFF777777)
        val repaired = dalveterGlassChromeTokens(gray, gray, gray, glassMode = DalveterGlassFinish.CLEAR, intensity = 100)
        assertFalse(repaired.effectsApplied)
        assertEquals(0.dp, repaired.elevation)
        assertEquals(gray, repaired.top)
        assertEquals(gray, repaired.center)
        assertEquals(gray, repaired.bottom)
        assertTrue(contrast(repaired.foreground, gray) >= 4.5)
        assertTrue(contrast(repaired.rimCenter, gray) >= 3.0)
    }

    @Test
    fun translucentSeedUsesKnownOpaqueBackdropAndBadgeHasBoundedDepth() {
        val behind = DarkColors.surface
        val tokens = dalveterGlassChromeTokens(
            Color.White.copy(alpha = 0.14f),
            Color.White,
            DarkColors.outlineVariant,
            depth = DalveterGlassDepth.BADGE,
            backdrop = behind,
            glassMode = DalveterGlassFinish.FROST,
            intensity = 100
        )
        assertTrue(tokens.effectsApplied)
        assertEquals(1.dp, tokens.elevation)
        assertEquals(1f, tokens.center.alpha, 0f)
        assertTrue(tokens.center != behind)
        for (stop in listOf(tokens.top, tokens.center, tokens.bottom)) {
            assertEquals(1f, stop.alpha, 0f)
            assertTrue(contrast(tokens.foreground, stop) >= 4.5)
        }
    }

    @Test
    fun modesDifferAndIntensityClampsOrReducesForReadableContrast() {
        val base = DarkColors
        val frost = dalveterGlassChromeTokens(
            base.surface, base.onSurface, base.outline, glassMode = DalveterGlassFinish.FROST
        )
        val clear = dalveterGlassChromeTokens(
            base.surface, base.onSurface, base.outline, glassMode = DalveterGlassFinish.CLEAR
        )
        assertTrue(frost.effectsApplied && clear.effectsApplied)
        assertTrue(clear.top.red > frost.top.red)
        assertTrue(clear.rimCenter.alpha < frost.rimCenter.alpha)
        val full = dalveterGlassChromeTokens(
            base.surface, base.onSurface, base.outline, glassMode = DalveterGlassFinish.CLEAR, intensity = 100
        )
        assertEquals(full, dalveterGlassChromeTokens(
            base.surface, base.onSurface, base.outline, glassMode = DalveterGlassFinish.CLEAR, intensity = 1000
        ))
        assertTrue(full.top.red > clear.top.red)

        val violet = VioletLightColors
        val guarded = dalveterGlassChromeTokens(
            violet.primary, violet.onPrimary, violet.outline, glassMode = DalveterGlassFinish.CLEAR, intensity = 100
        )
        assertTrue(guarded.effectiveIntensity < 100)
        assertTrue(contrast(guarded.foreground, guarded.top) >= 4.5)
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

    private fun contentPairs(s: ColorScheme) = listOf(
        s.surface to s.onSurface,
        s.background to s.onBackground,
        s.primary to s.onPrimary,
        s.primaryContainer to s.onPrimaryContainer,
        s.secondaryContainer to s.onSecondaryContainer,
        s.tertiaryContainer to s.onTertiaryContainer,
        s.errorContainer to s.onErrorContainer
    )

    private fun contrast(a: Color, b: Color): Double {
        fun luminance(color: Color): Double {
            fun linear(channel: Float): Double {
                val x = channel.toDouble()
                return if (x <= 0.04045) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
        }
        val hi = maxOf(luminance(a), luminance(b))
        val lo = minOf(luminance(a), luminance(b))
        return (hi + 0.05) / (lo + 0.05)
    }
}
