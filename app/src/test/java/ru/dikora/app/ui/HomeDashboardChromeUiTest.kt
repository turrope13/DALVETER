package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.screens.HomeDashboardBlock
import ru.dikora.app.ui.screens.HomeDashboardInfoPanel
import ru.dikora.app.ui.screens.homeDashboardChromeTokens
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

/** Actual production component, not a mock raster. Tests are isolated from repositories,
 * device location, map, permissions and preference writes. Root screenshot tests continue
 * to assert the complete, three-card Home layout and the five existing dock labels. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeDashboardChromeUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun lightRimAndTopInteriorActuallyRepaintWhileTargetsStayFixed() = verify(false)
    @Test fun darkRimAndTopInteriorActuallyRepaintWhileTargetsStayFixed() = verify(true)

    private fun verify(dark: Boolean) {
        val plain = AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET, glassIntensity = 100,
            motion = AppearanceMotion.OFF)
        val appearance = mutableStateOf(plain)
        var opens = 0
        compose.setContent {
            DikoraAppearanceTheme(dark, appearance.value) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 18.dp)) {
                    HomeDashboardBlock("weather", "Погода", DalveterIconKey.WEATHER, "Подробнее о погоде", { opens++ },
                        subtitle = "Нет сохранённых данных") {
                        HomeDashboardInfoPanel(DalveterIconKey.WEATHER) {
                            Text("Прогноз и журнал наблюдений", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        fun select(s: AppearanceSettings): IntArray {
            compose.runOnIdle { appearance.value = s }
            verifyGeometryAndTitle()
            return actualTopStrip()
        }
        val off = select(plain)
        val frost = select(plain.copy(glassMode = AppearanceGlassMode.FROST))
        val clear = select(plain.copy(glassMode = AppearanceGlassMode.CLEAR))
        assertRepaint(off, frost)
        assertRepaint(frost, clear)
        val customAccent = select(plain.copy(glassMode = AppearanceGlassMode.CLEAR, accentHex = "#246BD6"))
        assertRepaint(clear, customAccent)
        val zero = select(plain.copy(glassMode = AppearanceGlassMode.CLEAR, glassIntensity = 0))
        assertTrue("Zero intensity must match OFF at the actual card top", off.contentEquals(zero))
        val restored = select(plain)
        assertTrue("Restored OFF card top must match the initial capture", off.contentEquals(restored))
        compose.onNodeWithTag("home-cta-weather").performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, opens) }
    }

    private fun verifyGeometryAndTitle() {
        val card = hasTestTag("home-block-weather")
        compose.onNode(card, useUnmergedTree = true).assertIsDisplayed().assertHasNoClickAction()
            .assertWidthIsEqualTo(354.dp).assertHeightIsEqualTo(198.dp)
        compose.onNodeWithTag("home-cta-weather").assertHasClickAction().assertIsEnabled()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("home-expressive-icon-weather", useUnmergedTree = true).assertHasNoClickAction()
            .assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp)
        compose.onNodeWithTag("home-forward-chevron-weather", useUnmergedTree = true).assertHasNoClickAction()
            .assertWidthIsEqualTo(30.dp).assertHeightIsEqualTo(30.dp)
        compose.onAllNodes(hasClickAction()).assertCountEquals(1)
        val title = compose.onNode(hasText("Погода") and hasAnyAncestor(card), useUnmergedTree = true).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        title.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertEquals(22.sp, layout.layoutInput.style.fontSize)
        val diagnostic = homeLayoutDiagnostic(layout, "Погода".length)
        assertEquals(diagnostic, 1, layout.lineCount)
        assertEquals(diagnostic, "Погода".length, layout.getLineEnd(0, visibleEnd = true))
        assertFalse(diagnostic, layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines || layout.isLineEllipsized(0))
        val visible = title.getBoundsInRoot()
        val full = title.getUnclippedBoundsInRoot()
        assertEquals("Title must not be clipped horizontally", (full.right-full.left).value, (visible.right-visible.left).value, 1f)
        assertEquals("Title must not be clipped vertically", (full.bottom-full.top).value, (visible.bottom-visible.top).value, 1f)
    }

    /** Numeric-only layout receipt. The CI allowlist never exports user or label text. */
    private fun homeLayoutDiagnostic(layout: TextLayoutResult, expectedEnd: Int): String {
        val lines = layout.lineCount
        val end = if (lines > 0) layout.getLineEnd(lines-1, visibleEnd = true) else -1
        val ellipsized = (0 until lines).any(layout::isLineEllipsized)
        val left = (0 until lines).minOfOrNull(layout::getLineLeft) ?: 0f
        val right = (0 until lines).maxOfOrNull(layout::getLineRight) ?: 0f
        val bottom = if (lines > 0) layout.getLineBottom(lines-1) else 0f
        fun px(value: Float) = if (value.isFinite()) kotlin.math.ceil(value).toInt().coerceIn(-1, 99999) else -1
        return "DV_HOME_LAYOUT widthPx=${layout.size.width} heightPx=${layout.size.height} " +
            "paragraphWidthPx=${px(layout.multiParagraph.width)} paragraphHeightPx=${px(layout.multiParagraph.height)} " +
            "overflowWidth=${layout.didOverflowWidth} overflowHeight=${layout.didOverflowHeight} " +
            "lines=$lines lastEnd=$end expectedEnd=$expectedEnd ellipsized=$ellipsized " +
            "leftPx=${px(left)} rightPx=${px(right)} bottomPx=${px(bottom)}"
    }

    /** Sample the real card's upper rim and interior, away from title, icon and rounded corners. */
    private fun actualTopStrip(): IntArray {
        compose.waitForIdle()
        val b = compose.onNodeWithTag("home-block-weather", useUnmergedTree = true).fetchSemanticsNode().boundsInWindow
        assertEquals(354f, b.width, 1f); assertEquals(198f, b.height, 1f)
        return compose.runOnIdle {
            val view = compose.activity.window.decorView
            val origin = IntArray(2); view.getLocationInWindow(origin)
            val left = (b.left-origin[0]).roundToInt() + 210
            val top = (b.top-origin[1]).roundToInt()
            val width = 90; val height = 35
            check(view.width == 390 && view.resources.displayMetrics.densityDpi == 160)
            check(left >= 0 && top >= 0 && left+width <= view.width && top+height <= view.height)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                IntArray(width*height).also { pixels ->
                    frame.getPixels(pixels, 0, width, left, top, width, height)
                    assertTrue("Real opaque nonblank card raster", pixels.all { (it ushr 24)==255 } && pixels.toSet().size >= 3)
                }
            } finally { frame.recycle() }
        }
    }

    private fun assertRepaint(before: IntArray, after: IntArray) {
        assertEquals(before.size, after.size)
        assertTrue("Real upper-panel pixels must visibly change", before.indices.count { before[it] != after[it] } >= 500)
    }
}

class HomeDashboardChromeTokensTest {
    @Test fun opaqueCardChromeDoesNotCompromiseExistingTextOrActionColors() {
        for (dark in listOf(false, true)) for (palette in AppearanceBasePalette.entries) {
            for (seed in listOf(null, "#246BD6", "#FF0000", "#000000", "#FFFFFF", "#5EAD45")) {
                val base = resolveDalveterAppearanceScheme(AppearanceSettings(basePalette = palette, accentHex = seed), dark)
                for (mode in AppearanceGlassMode.entries) for (intensity in listOf(0, 25, 50, 75, 100)) {
                    val chrome = homeDashboardChromeTokens(base, mode, intensity)
                    for (stop in listOf(chrome.top, chrome.center, chrome.bottom)) {
                        assertEquals(1f, stop.alpha, 0f)
                        for (ink in listOf(base.onSurface, base.onSurfaceVariant, base.error)) {
                            assertTrue("Body ink contrast $dark/$palette/$seed/$mode/$intensity", contrast(ink, stop) >= 4.5f)
                        }
                    }
                    for (stop in listOf(chrome.center, chrome.bottom)) {
                        assertTrue("Secondary CTA contrast", contrast(base.primary, stop) >= 4.5f)
                    }
                    assertTrue("Softer decorative noninteractive edge", contrast(chrome.rimCenter, chrome.center) < contrast(base.outlineVariant, chrome.center))
                    assertTrue("Tonal secondary CTA actual pair", contrast(base.onPrimaryContainer, base.primaryContainer) >= 4.5f)
                    assertEquals(1f, chrome.rimTop.alpha, 0f)
                    assertEquals(1f, chrome.rimCenter.alpha, 0f)
                    assertEquals(1f, chrome.rimBottom.alpha, 0f)
                }
                assertEquals(homeDashboardChromeTokens(base, AppearanceGlassMode.OFF, 100),
                    homeDashboardChromeTokens(base, AppearanceGlassMode.CLEAR, 0))
            }
        }
    }

    @Test fun violetFinishAndCustomAccentAreMeaningfullyDistinct() {
        val base = resolveDalveterAppearanceScheme(AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET), false)
        val off = homeDashboardChromeTokens(base, AppearanceGlassMode.OFF, 100)
        val frost = homeDashboardChromeTokens(base, AppearanceGlassMode.FROST, 100)
        val clear = homeDashboardChromeTokens(base, AppearanceGlassMode.CLEAR, 100)
        val custom = resolveDalveterAppearanceScheme(AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET, accentHex = "#246BD6"), false)
        assertNotEquals(off.top, frost.top)
        assertNotEquals(frost.top, clear.top)
        assertNotEquals(clear.top, homeDashboardChromeTokens(custom, AppearanceGlassMode.CLEAR, 100).top)
        assertEquals(off.center, clear.center)
        assertEquals(off.bottom, clear.bottom)
    }

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance(); val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
}
