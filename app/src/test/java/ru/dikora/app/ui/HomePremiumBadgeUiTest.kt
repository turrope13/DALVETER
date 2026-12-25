package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBadgeStyle
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.screens.HomePremiumBadge
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Same physical slot and actual native painter rendering. No repository or preferences. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomePremiumBadgeUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun flatGlyphsRespectBothPacksAndReliefIsActualIndependentArtwork() {
        val key = mutableStateOf(DalveterIconKey.WEATHER)
        val mode = mutableStateOf(AppearanceBadgeStyle.FLAT)
        val style = mutableStateOf(AppearanceIconStyle.OUTLINE)
        compose.setContent {
            DikoraAppearanceTheme(false, AppearanceSettings(basePalette = AppearanceBasePalette.PEARL,
                motion = AppearanceMotion.OFF)) {
                Box(Modifier.size(112.dp).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                    HomePremiumBadge(key.value, mode.value, style.value, MaterialTheme.colorScheme,
                        Modifier.testTag("premium-badge-slot"))
                }
            }
        }
        val originals = mutableListOf<IntArray>()
        for (glyph in listOf(DalveterIconKey.WEATHER, DalveterIconKey.NAV_OUTING, DalveterIconKey.PROFILE)) {
            compose.runOnIdle { key.value = glyph; mode.value = AppearanceBadgeStyle.FLAT; style.value = AppearanceIconStyle.OUTLINE }
            val outline = actualPixels()
            compose.onNodeWithTag("home-relief-art-${glyph.name}", useUnmergedTree = true).assertDoesNotExist()
            compose.runOnIdle { style.value = AppearanceIconStyle.ROUNDED }
            val rounded = actualPixels()
            assertFalse("Native FLAT packs must really differ", outline.contentEquals(rounded))
            compose.runOnIdle { mode.value = AppearanceBadgeStyle.RELIEF }
            val relief = actualPixels()
            compose.onNodeWithTag("home-relief-art-${glyph.name}", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp).assertHasNoClickAction()
            assertFalse("RELIEF must really repaint the flat badge", rounded.contentEquals(relief))
            compose.runOnIdle { style.value = AppearanceIconStyle.OUTLINE }
            assertTrue("Decorative original art remains exact across native icon pack choice", relief.contentEquals(actualPixels()))
            compose.runOnIdle { mode.value = AppearanceBadgeStyle.FLAT }
            assertTrue("Returning to FLAT restores the originally selected glyph", outline.contentEquals(actualPixels()))
            originals += relief
        }
        assertFalse(originals[0].contentEquals(originals[1]))
        assertFalse(originals[0].contentEquals(originals[2]))
        assertFalse(originals[1].contentEquals(originals[2]))
    }

    private fun actualPixels(): IntArray {
        compose.waitForIdle()
        val node = compose.onNodeWithTag("premium-badge-slot", useUnmergedTree = true)
            .assertIsDisplayed().assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp).assertHasNoClickAction().fetchSemanticsNode()
        val bounds = node.boundsInWindow
        assertEquals(56f, bounds.width, 1f); assertEquals(56f, bounds.height, 1f)
        return compose.runOnIdle {
            val view = compose.activity.window.decorView
            val origin = IntArray(2); view.getLocationInWindow(origin)
            val left = (bounds.left-origin[0]).roundToInt(); val top = (bounds.top-origin[1]).roundToInt()
            check(view.width == 390 && view.resources.displayMetrics.densityDpi == 160)
            check(left >= 0 && top >= 0 && left+56 <= view.width && top+56 <= view.height)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                IntArray(56*56).also { pixels ->
                    frame.getPixels(pixels, 0, 56, left, top, 56, 56)
                    assertTrue("Real opaque nonblank crop", pixels.all { (it ushr 24) == 255 } && pixels.toSet().size >= 6)
                }
            } finally { frame.recycle() }
        }
    }
}
