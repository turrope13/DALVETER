package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Actual catalogue, no repositories or system actions: disposable callbacks only. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw390dp-w390dp-h760dp-port-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeatureCatalogBadgeLayoutUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun historyBadgeDoesNotSplitOnNormalPhone() = verify(390, 1f, dark = false)

    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-port-mdpi", fontScale = 2f)
    @Test fun allLongBadgesRemainCompleteAtDoubleFont() = verify(320, 2f, dark = true)

    private fun verify(width: Int, font: Float, dark: Boolean) {
        var widthDp = 0
        var actualFont = 0f
        var journalOpened = 0
        var otherOpened = 0
        var back = 0
        compose.setContent {
            val configuration = LocalConfiguration.current
            val density = LocalDensity.current
            SideEffect { widthDp = configuration.screenWidthDp; actualFont = density.fontScale }
            DikoraAppearanceTheme(darkTheme = dark, appearance = AppearanceSettings(
                basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL)) {
                FeatureCatalogScreen(onBack = { back++ }, onOpenGear = { otherOpened++ },
                    onOpenPlanner = { otherOpened++ }, onOpenKnowledge = { otherOpened++ },
                    onOpenSafety = { otherOpened++ }, onOpenJournal = { journalOpened++ },
                    onOpenFieldMode = { otherOpened++ }, onOpenAi = { otherOpened++ },
                    onOpenSearch = { otherOpened++ }, onSearchPersonalData = { otherOpened++ })
            }
        }
        compose.runOnIdle {
            assertEquals(width, widthDp)
            assertEquals(font, actualFont, 0f)
            assertEquals(0, journalOpened + otherOpened + back)
        }

        for ((title, tag) in listOf("История и статистика" to "JOURNAL",
            "Полевой режим" to "FIELD MODE", "Локальный помощник" to "INTELLIGENCE")) {
            val card = compose.onNode(hasText(title) and hasClickAction()).performScrollTo()
            card.assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val parent = hasAnyAncestor(hasClickAction() and hasAnyDescendant(hasText(title)))
            // The real catalogue is a non-lazy scroll column; do the badge layout oracle
            // first, so a RED receipt names the badge rather than an unrelated scroll.
            val badge = compose.onNode(hasText(tag) and parent and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true)
            assertComplete(badge, tag, font, singleLine = true)
            badge.assertHasNoClickAction()
            val titleNode = compose.onNode(hasText(title) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true)
            assertComplete(titleNode, title, font, singleLine = false)
        }

        // The raw module key remains searchable; filtering does not trigger a route or personal lookup.
        compose.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("JOURNAL")
        compose.onNodeWithText("Локальный помощник").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, journalOpened + otherOpened + back) }
        val history = compose.onNode(hasText("История и статистика") and hasClickAction()).performScrollTo()
        history.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, journalOpened); assertEquals(0, otherOpened + back) }
        compose.onNodeWithContentDescription("Назад").performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, back); assertEquals(1, journalOpened); assertEquals(0, otherOpened) }
    }

    private fun assertComplete(node: SemanticsNodeInteraction, text: String, font: Float, singleLine: Boolean) {
        val diagnosticTag = when (text) {
            "JOURNAL", "FIELD MODE", "INTELLIGENCE" -> text
            "История и статистика" -> "TITLE_JOURNAL"
            "Полевой режим" -> "TITLE_FIELD_MODE"
            "Локальный помощник" -> "TITLE_INTELLIGENCE"
            else -> error("Unexpected synthetic catalogue label")
        }
        var diagnosticStage = "LAYOUT_RESULT"
        var diagnosticCell = -1
        var diagnosticInk = -1
        try {
            val layouts = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
            val result = layouts.single()
            assertEquals(text, result.layoutInput.text.text)
            assertEquals(font, result.layoutInput.density.fontScale, 0f)
            val lines = result.lineCount
            val lineWidths = (0 until lines).map { line -> result.getLineRight(line) - result.getLineLeft(line) }
            val ellipsized = (0 until lines).any(result::isLineEllipsized)
            val lineWidthsFit = lineWidths.all { it <= result.size.width + 1f }
            val visibleEnd = if (lines > 0) result.getLineEnd(lines - 1, visibleEnd = true) else -1
            // The single-string semantics path in Compose Foundation 1.7.6 reconstructs
            // MultiParagraph with the previous max constraints but returns the actual tight layoutSize.
            // TextLayoutResult.didOverflowWidth compares those two different widths. It is not alone
            // sufficient to establish clipped glyphs when the reconstructed width equals maxWidth.
            val constraints = result.layoutInput.constraints
            val lineEdgesFit = (0 until lines).all { line ->
                val left = result.getLineLeft(line); val right = result.getLineRight(line)
                val top = result.getLineTop(line); val bottom = result.getLineBottom(line)
                left.isFinite() && right.isFinite() && top.isFinite() && bottom.isFinite() &&
                    left >= -1f && right <= result.size.width + 1f && right >= left &&
                    top >= -1f && bottom <= result.size.height + 1f && bottom >= top
            }
            val glyphs = text.indices.filterNot { text[it].isWhitespace() }.map { offset -> result.getBoundingBox(offset) }
            val glyphsFit = glyphs.isNotEmpty() && glyphs.all { box ->
                box.left.isFinite() && box.right.isFinite() && box.top.isFinite() && box.bottom.isFinite() &&
                    box.width > 0f && box.height > 0f && box.left >= -1f && box.top >= -1f &&
                    box.right <= result.size.width + 1f && box.bottom <= result.size.height + 1f
            }
            val reconstructedWidthOnly = result.didOverflowWidth &&
                abs(result.multiParagraph.width - constraints.maxWidth.toFloat()) <= 1f &&
                lineEdgesFit && glyphsFit
            val complete = lines > 0 && (!result.didOverflowWidth || reconstructedWidthOnly) && !result.didOverflowHeight &&
                !ellipsized && lineWidthsFit && lineEdgesFit && glyphsFit && visibleEnd == text.length
            diagnosticStage = "GLYPH_CONTAINMENT"
            if (singleLine) {
                val measurement = "tag=$text lines=$lines font=$font ow=${result.didOverflowWidth} oh=${result.didOverflowHeight} " +
                    "ellipsis=$ellipsized lineFit=$lineWidthsFit end=$visibleEnd/${text.length} " +
                    "boxPx=${result.size.width}x${result.size.height} maxPx=${constraints.maxWidth}x${constraints.maxHeight} " +
                    "linePx=$lineWidths paragraphPx=${result.multiParagraph.width}x${result.multiParagraph.height} " +
                    "lineEdgesFit=$lineEdgesFit glyphsFit=$glyphsFit glyphCount=${glyphs.size} reconstructedWidthOnly=$reconstructedWidthOnly"
                println("FEATURE_CATALOG_BADGE_GLYPH_MEASURE $measurement")
                assertTrue("FEATURE_CATALOG_BADGE_GLYPH_REJECTED $measurement", complete && lines == 1)
            } else {
                assertTrue("Title must remain complete: $text ow=${result.didOverflowWidth} oh=${result.didOverflowHeight} " +
                    "lineEdgesFit=$lineEdgesFit glyphsFit=$glyphsFit end=$visibleEnd/${text.length}", complete)
            }
            diagnosticStage = "SCROLL_DISPLAY"
            node.performScrollTo().assertIsDisplayed()
            diagnosticStage = "VISIBLE_BOUNDS"
            val visible = node.getBoundsInRoot()
            val full = node.getUnclippedBoundsInRoot()
            println("FEATURE_CATALOG_DIAG_BOUNDS tag=$diagnosticTag font=$font visibleDp=${(visible.right-visible.left).value}x${(visible.bottom-visible.top).value} fullDp=${(full.right-full.left).value}x${(full.bottom-full.top).value}")
            assertEquals("$text clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
            assertEquals("$text clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
            // A badge (and any width-flag exception on a title) must also paint real ink
            // inside every non-space character cell; no simulated preview or hardcoded palette.
            if (singleLine || reconstructedWidthOnly) {
                assertNativeGlyphInk(node, result, glyphs, text, diagnosticTag, font) { stage, cell, ink ->
                    diagnosticStage = stage
                    diagnosticCell = cell
                    diagnosticInk = ink
                }
            }
        } catch (failure: Throwable) {
            val kind = failure.javaClass.simpleName.take(60).replace(Regex("[^A-Za-z0-9_]"), "_").ifEmpty { "Unknown" }
            println("FEATURE_CATALOG_DIAG_FAILURE tag=$diagnosticTag font=$font stage=$diagnosticStage kind=$kind cell=$diagnosticCell ink=$diagnosticInk")
            throw failure // Preserve the original strict test failure and Gradle failure.
        }
    }

    private class NativeGlyphCrop(val width: Int, val height: Int, private val pixels: IntArray) {
        operator fun get(x: Int, y: Int): Int = pixels[y * width + x]
    }

    /** Draw the actual laid-out Activity decor hierarchy under native Robolectric graphics,
     * as the existing HomeDashboardChromeUiTest does. Crop from real window coordinates,
     * not a reconstructed text canvas or synthetic screenshot. No PixelCopy callback wait.
     * Any missing/clipped/out-of-frame geometry fails closed before pixel verification. */
    private fun actualNativeGlyphCrop(node: SemanticsNodeInteraction, result: TextLayoutResult): NativeGlyphCrop {
        compose.waitForIdle()
        val bounds = node.fetchSemanticsNode().boundsInWindow
        val width = result.size.width
        val height = result.size.height
        assertTrue("Native crop requires finite positive bounds",
            listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() } &&
                width > 0 && height > 0 && bounds.width > 0f && bounds.height > 0f)
        assertEquals("Native bounds width must match measured text", width.toFloat(), bounds.width, 1f)
        assertEquals("Native bounds height must match measured text", height.toFloat(), bounds.height, 1f)
        return compose.runOnIdle {
            val view = compose.activity.window.decorView
            assertTrue("Actual Activity decor must be attached and laid out", view.isAttachedToWindow && view.isLaidOut)
            assertTrue("Actual Activity decor must have bounded dimensions", view.width in 1..1600 && view.height in 1..1600)
            assertEquals("Measured text and actual decor must share density",
                result.layoutInput.density.density, view.resources.displayMetrics.density, 0.001f)
            assertEquals("Native fixture must have mdpi", 160, view.resources.displayMetrics.densityDpi)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val left = (bounds.left - origin[0]).roundToInt()
            val top = (bounds.top - origin[1]).roundToInt()
            assertTrue("Actual text crop must lie wholly inside real decor",
                left >= 0 && top >= 0 && left + width <= view.width && top + height <= view.height)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val pixels = IntArray(width * height)
                frame.getPixels(pixels, 0, width, left, top, width, height)
                assertTrue("Actual native crop must be opaque and nonblank",
                    pixels.all { android.graphics.Color.alpha(it) == 255 } && pixels.toSet().size >= 2)
                NativeGlyphCrop(width, height, pixels)
            } finally {
                frame.recycle()
            }
        }
    }

    private fun assertNativeGlyphInk(node: SemanticsNodeInteraction, result: TextLayoutResult,
        glyphs: List<androidx.compose.ui.geometry.Rect>, text: String, diagnosticTag: String, font: Float,
        progress: (String, Int, Int) -> Unit) {
        progress("NATIVE_CAPTURE", -1, -1)
        val rendered = actualNativeGlyphCrop(node, result)
        progress("NATIVE_DIMENSIONS", -1, -1)
        println("FEATURE_CATALOG_DIAG_CROP tag=$diagnosticTag font=$font actualPx=${rendered.width}x${rendered.height} expectedPx=${result.size.width}x${result.size.height}")
        assertEquals("$text native crop width", result.size.width.toFloat(), rendered.width.toFloat(), 1f)
        assertEquals("$text native crop height", result.size.height.toFloat(), rendered.height.toFloat(), 1f)
        progress("NATIVE_PIXELS", -1, -1)
        val histogram = mutableMapOf<Int, Int>()
        for (y in 0 until rendered.height) for (x in 0 until rendered.width) {
            val color = rendered[x, y]
            histogram[color] = (histogram[color] ?: 0) + 1
        }
        progress("NATIVE_BACKGROUND", -1, -1)
        val background = histogram.maxByOrNull { it.value } ?: error("Empty native text crop")
        val area = rendered.width * rendered.height
        println("FEATURE_CATALOG_DIAG_BACKGROUND tag=$diagnosticTag font=$font dominant=${background.value} area=$area alpha=${android.graphics.Color.alpha(background.key)}")
        assertTrue("$text needs a dominant real rendered background", background.value * 2 > area)
        assertEquals("$text must have an opaque real rendered background", 255, android.graphics.Color.alpha(background.key))
        fun distance(color: Int): Int = abs(android.graphics.Color.red(color) - android.graphics.Color.red(background.key)) +
            abs(android.graphics.Color.green(color) - android.graphics.Color.green(background.key)) +
            abs(android.graphics.Color.blue(color) - android.graphics.Color.blue(background.key))
        for ((index, box) in glyphs.withIndex()) {
            // Bounds are already proved contained; 1 px tolerance accounts for edge rounding.
            val left = floor(box.left).toInt().coerceIn(0, rendered.width)
            val right = ceil(box.right).toInt().coerceIn(0, rendered.width)
            val top = floor(box.top).toInt().coerceIn(0, rendered.height)
            val bottom = ceil(box.bottom).toInt().coerceIn(0, rendered.height)
            progress("NATIVE_CELL_AREA", index, -1)
            assertTrue("$text glyph cell $index must have positive native area", right > left && bottom > top)
            var ink = 0
            for (y in top until bottom) for (x in left until right) {
                if (distance(rendered[x, y]) >= 48) ink++
            }
            progress("NATIVE_CELL_INK", index, ink)
            assertTrue("$text glyph cell $index has no substantial visible native ink", ink >= 2)
        }
        println("FEATURE_CATALOG_NATIVE_GLYPH_INK_OK tag=$text chars=${glyphs.size} boxPx=${rendered.width}x${rendered.height}")
    }
}
