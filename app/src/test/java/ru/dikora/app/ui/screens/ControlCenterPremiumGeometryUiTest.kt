package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.core.ControlSection
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Actual read-only control-center presentation components, not the integrity/data screen.
 * Nothing is read from or written to repositories, preferences, map or external services. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw320dp-w320dp-h720dp-mdpi", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ControlCenterPremiumGeometryUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun pearlRowsKeepFullTextAndTonalFramesAtDoubleFontLight() = verifyPanel(false, AppearanceBasePalette.PEARL)
    @Test fun forestRowsKeepFullTextAndTonalFramesAtDoubleFontDark() = verifyPanel(true, AppearanceBasePalette.NATURE)

    private fun verifyPanel(darkTheme: Boolean, base: AppearanceBasePalette) {
        assertConfiguration()
        var appearance by mutableStateOf(AppearanceSettings(basePalette = base))
        compose.setContent {
            DikoraAppearanceTheme(darkTheme, appearance) {
                Column(Modifier.fillMaxSize().background(Color.Magenta).padding(8.dp)) {
                    CenterSection("Синтетическая панель", cardModifier = Modifier.testTag("center-card")) {
                        CenterRow("Статус проверки", "Чтение не подтверждено", "Синтетическое пояснение",
                            modifier = Modifier.testTag("center-row"))
                    }
                }
            }
        }
        val row = compose.onNodeWithTag("center-row", useUnmergedTree = true)
        row.assertIsDisplayed().assertHasNoClickAction()
        val original = row.getUnclippedBoundsInRoot()
        assertTextFits("Статус проверки", "Чтение не подтверждено", "Синтетическое пояснение")
        assertTonalRow(appearance, darkTheme)
        assertCorner(rounded = false)
        compose.runOnIdle { appearance = appearance.copy(density = AppearanceDensity.COMPACT) }
        val compact = row.getUnclippedBoundsInRoot()
        assertEquals(4f, (original.bottom - original.top - (compact.bottom - compact.top)).value, 1f)
        assertEquals((original.right - original.left).value, (compact.right - compact.left).value, 0.1f)
        assertTextFits("Статус проверки", "Чтение не подтверждено", "Синтетическое пояснение")
        assertTonalRow(appearance, darkTheme)
        compose.runOnIdle { appearance = appearance.copy(cardShape = AppearanceCardShape.ROUNDED) }
        assertCorner(rounded = true)
        assertEquals(compact, row.getUnclippedBoundsInRoot())
        assertTextFits("Статус проверки", "Чтение не подтверждено", "Синтетическое пояснение")
        assertTonalRow(appearance, darkTheme)
        row.assertHasNoClickAction()
    }

    private fun assertTonalRow(appearance: AppearanceSettings, darkTheme: Boolean) {
        val panel = compose.onNodeWithTag("center-card", useUnmergedTree = true).fetchSemanticsNode().boundsInWindow
        val row = compose.onNodeWithTag("center-row", useUnmergedTree = true).fetchSemanticsNode().boundsInWindow
        val colors = resolveDalveterAppearanceScheme(appearance, darkTheme)
        assertTrue("Row must be inside panel", row.left >= panel.left && row.right <= panel.right && row.top >= panel.top && row.bottom <= panel.bottom)
        val card = renderCard()
        try {
            // Fixed sample at the inner left padded edge, away from words and rounded corners.
            val x = (row.left - panel.left).toInt() + 8
            val y = (row.center.y - panel.top).toInt()
            assertTrue("Tonal row sample must be within its safe inner padding", x in 0 until card.width && y in 0 until card.height)
            val sample = card.getPixel(x, y)
            assertTrue("Actual tonal row expected opaque themed container", colorDistance(sample, colors.surfaceContainer.toArgb()) <= 12)
            val panelSample = card.getPixel(card.width / 2, 2)
            assertTrue("Expected distinct outer panel and row tones", colorDistance(sample, panelSample) >= 8)
        } finally { card.recycle() }
    }

    private fun assertConfiguration() {
        val configuration = compose.activity.resources.configuration
        assertEquals(320, configuration.screenWidthDp)
        assertEquals(2f, configuration.fontScale, 0f)
    }

    private fun assertTextFits(vararg labels: String) {
        labels.forEachIndexed { index, label ->
            val layouts = mutableListOf<TextLayoutResult>()
            val node = compose.onNodeWithText(label).assertIsDisplayed()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action -> assertTrue(action(layouts)) }
            val layout = layouts.single()
            assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
            val lines = layout.lineCount
            val end = if (lines > 0) layout.getLineEnd(lines - 1, visibleEnd = true) else -1
            val ellipsized = (0 until lines).any(layout::isLineEllipsized)
            val left = (0 until lines).minOfOrNull(layout::getLineLeft) ?: 0f
            val right = (0 until lines).maxOfOrNull(layout::getLineRight) ?: 0f
            val bottom = if (lines > 0) layout.getLineBottom(lines - 1) else 0f
            // Fixed fixture index and bounded numeric geometry only; never raw text/prefs.
            fun bounded(value: Int) = value.coerceIn(-1, 99999)
            fun px(value: Float) = if (value.isFinite()) bounded(ceil(value).toInt()) else -1
            val diagnostic = "DV_CENTER_LAYOUT label=$index widthPx=${bounded(layout.size.width)} heightPx=${bounded(layout.size.height)} " +
                "paragraphWidthPx=${px(layout.multiParagraph.width)} paragraphHeightPx=${px(layout.multiParagraph.height)} " +
                "overflowWidth=${layout.didOverflowWidth} overflowHeight=${layout.didOverflowHeight} " +
                "lines=${bounded(lines)} lastEnd=${bounded(end)} expectedEnd=${bounded(label.length)} ellipsized=$ellipsized " +
                "leftPx=${px(left)} rightPx=${px(right)} bottomPx=${px(bottom)}"
            assertFalse(diagnostic, layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines)
            assertTrue(diagnostic, lines > 0 && !layout.multiParagraph.didExceedMaxLines && !ellipsized)
            assertEquals(diagnostic, label.length, end)
            val visual = node.getBoundsInRoot()
            val full = node.getUnclippedBoundsInRoot()
            assertEquals(diagnostic, (full.right - full.left).value, (visual.right - visual.left).value, 1f)
            assertEquals(diagnostic, (full.bottom - full.top).value, (visual.bottom - visual.top).value, 1f)
        }
    }

    private fun assertCorner(rounded: Boolean) {
        val card = renderCard()
        try {
            val fill = card.getPixel(card.width / 2, 1)
            val outside = card.getPixel(0, 0)
            assertTrue("Panel and fixture background must be distinguishable", colorDistance(fill, outside) > 100)
            listOf(6, card.width - 7).forEach { x ->
                // At mdpi (6,6) is inside the 18dp round rect and outside the 24dp one.
                val corner = card.getPixel(x, 6)
                if (rounded) assertTrue("Rounded corner must expose more fixture background",
                    colorDistance(corner, outside) < colorDistance(corner, fill))
                else assertTrue("Normal corner must preserve the original radius",
                    colorDistance(corner, fill) < colorDistance(corner, outside))
            }
        } finally { card.recycle() }
    }

    private fun colorDistance(a: Int, b: Int): Int =
        abs(android.graphics.Color.red(a) - android.graphics.Color.red(b)) +
            abs(android.graphics.Color.green(a) - android.graphics.Color.green(b)) +
            abs(android.graphics.Color.blue(a) - android.graphics.Color.blue(b))

    private fun renderCard(): Bitmap {
        val node = compose.onNodeWithTag("center-card", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode()
        val bounds = node.boundsInWindow
        assertTrue("Card geometry must fit window", listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() } &&
            bounds.width > 48f && bounds.height > 48f && abs(bounds.width - node.size.width) <= 1f && abs(bounds.height - node.size.height) <= 1f)
        // Use the already verified decor draw adapter instead of captureToImage in native Robolectric.
        return compose.runOnUiThread {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 320 && view.height > 0 && view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val box = Rect(floor(bounds.left - origin[0]).toInt(), floor(bounds.top - origin[1]).toInt(),
                ceil(bounds.right - origin[0]).toInt(), ceil(bounds.bottom - origin[1]).toInt())
            assertTrue("Card crop must be inside decor", box.left >= 0 && box.top >= 0 && box.right <= view.width && box.bottom <= view.height)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val pixels = IntArray(box.width() * box.height())
                frame.getPixels(pixels, 0, box.width(), box.left, box.top, box.width(), box.height())
                Bitmap.createBitmap(pixels, box.width(), box.height(), Bitmap.Config.ARGB_8888)
            } finally { frame.recycle() }
        }
    }
}
