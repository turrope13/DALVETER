package ru.dikora.app.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import android.app.Application
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.junit.Test
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceSettings

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterSwissPresentationTest {
    @Test fun referenceWhiteRedAndDarkHaveReadableFunctionalColours() {
        val settings = AppearanceSettings(basePalette = AppearanceBasePalette.SWISS)
        val light = resolveDalveterSwissPresentation(resolveDalveterAppearanceScheme(settings, false), settings)
        val dark = resolveDalveterSwissPresentation(resolveDalveterAppearanceScheme(settings, true), settings)
        assertEquals(Color.White, light.canvas)
        assertEquals(Color.White, light.panel)
        assertEquals(Color(0xFF101112), light.ink)
        assertEquals(Color(0xFFED111C), light.accent)
        assertEquals(Color(0xFFE9111C), light.actionFill)
        assertEquals(Color.White, light.actionInk)
        assertTrue(dalveterSwissContrast(light.accent, Color.White) < 4.5f)
        assertTrue(dalveterSwissContrast(light.actionInk, light.actionFill) >= 4.5f)
        assertTrue(dalveterSwissContrast(light.accentText, light.canvas) >= 4.5f)
        assertNotEquals(Color.White, dark.canvas)
        assertTrue(dalveterSwissContrast(dark.accentText, dark.canvas) >= 4.5f)
        assertTrue(dalveterSwissContrast(dark.actionInk, dark.actionFill) >= 4.5f)
    }

    @Test fun allExistingPalettesAndUserColoursStayAuthoritative() {
        for (palette in AppearanceBasePalette.entries) for (dark in listOf(false, true))
            for (accent in listOf(null, "#ED111C", "#0066CC", "#FFFFFF", "#000000", "#168C85")) {
                val settings = AppearanceSettings(basePalette = palette, accentHex = accent, navigationAccentHex = "#526684")
                val scheme = resolveDalveterAppearanceScheme(settings, dark)
                val tokens = resolveDalveterSwissPresentation(scheme, settings, referencePalette = false)
                val identity = "$palette dark=$dark accent=$accent"
                assertEquals(identity, scheme.background, tokens.canvas)
                assertEquals(identity, scheme.surface, tokens.panel)
                assertEquals(identity, scheme.primary, tokens.accent)
                assertEquals(identity, scheme.primary, tokens.actionFill)
                for (surface in listOf(tokens.canvas, tokens.panel)) {
                    for (ink in listOf(tokens.ink, tokens.mutedInk, tokens.accentText)) {
                        assertTrue(identity, dalveterSwissContrast(ink, surface) >= 4.5f)
                    }
                    assertTrue(identity, dalveterSwissContrast(tokens.strongRule, surface) >= 3f)
                }
                assertTrue(identity, dalveterSwissContrast(tokens.actionFill, tokens.actionInk) >= 4.5f)
                assertTrue(identity, dalveterSwissContrast(tokens.selectionFill, tokens.selectionInk) >= 4.5f)
                assertEquals(identity, accent, settings.accentHex)
                assertEquals(identity, "#526684", settings.navigationAccentHex)
            }
    }

    @Test fun genericSwissControlsRemainReadableOnActualTintedSurfaces() {
        val settings = AppearanceSettings(basePalette = AppearanceBasePalette.SWISS)
        for (dark in listOf(false, true)) {
            val scheme = resolveDalveterAppearanceScheme(settings, dark)
            val surfaces = listOf(scheme.background, scheme.surface, scheme.surfaceVariant,
                scheme.surfaceDim, scheme.surfaceBright, scheme.surfaceContainerLowest,
                scheme.surfaceContainerLow, scheme.surfaceContainer, scheme.surfaceContainerHigh,
                scheme.surfaceContainerHighest, scheme.primaryContainer)
            for (surface in surfaces) {
                val tinted = scheme.primary.copy(alpha = 0.2f).compositeOver(surface)
                assertTrue(dalveterSwissContrast(scheme.primary, surface) >= 4.5f)
                assertTrue(dalveterSwissContrast(scheme.primary, tinted) >= 4.5f)
            }
            assertTrue(dalveterSwissContrast(scheme.primary, scheme.onPrimary) >= 4.5f)
        }
    }

    @Test fun diagonalIsExplicitAndLargeTextFallsBackToRectangle() {
        val size = Size(320f, 56f)
        val density = Density(1f, 1f)
        assertTrue(dalveterSwissActionShape(320f, 1f).createOutline(size, LayoutDirection.Ltr, density) is Outline.Generic)
        assertTrue(dalveterSwissActionShape(320f, 1f).createOutline(size, LayoutDirection.Rtl, density) is Outline.Generic)
        for ((width, font) in listOf(240f to 1f, 320f to 2f, Float.NaN to 1f, 320f to Float.NaN)) {
            val shape = dalveterSwissActionShape(width, font)
            assertSame(RectangleShape, shape)
            assertTrue(shape.createOutline(size, LayoutDirection.Ltr, density) is Outline.Rectangle)
        }
    }
}
