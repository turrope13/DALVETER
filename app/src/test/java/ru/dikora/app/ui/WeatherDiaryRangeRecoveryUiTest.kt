package ru.dikora.app.ui

import android.app.DatePickerDialog
import android.content.Context
import android.content.DialogInterface
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.theme.DikoraTheme
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherDiaryRangeRecoveryUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun invertedDatesExplainNoResultAndSwapPreservesOtherFilters() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val timestamp = LocalDate.of(2026, 7, 15).atTime(12, 0)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val records = listOf(
            WeatherObservation(id = "target", observedAt = timestamp, comment = "Проверка выбранной записи"),
            WeatherObservation(id = "other", observedAt = timestamp, comment = "Другая запись")
        )
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(emptyList(), records)
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                error("Filtering must not modify the diary")
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context))
        compose.setContent { DikoraTheme(darkTheme = false) {
            WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(), onOpenMapPlace = {}, onBack = {})
        } }
        compose.onNodeWithText("Дневник").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10_000L) { compose.onAllNodesWithText("Проверка выбранной записи").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Поиск по месту и заметке").performTextInput("выбранной")
        pick("Дата с", 20)
        pick("Дата по", 10)
        compose.onNodeWithText("Начальная дата позже конечной.").assertExists()
        compose.onNodeWithText("Наблюдения не найдены").assertDoesNotExist()
        compose.onNodeWithText("Поменять даты местами").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Проверка выбранной записи").assertExists()
        compose.onNodeWithText("Другая запись").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
    fun diaryDateFiltersMatchWidthAndHeightAt390() = checkDateFilterLayout(390, 844, stacked = false, fontScale = 1f)

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun diaryDateFiltersStackAt320And200Percent() = checkDateFilterLayout(320, 760, stacked = true, fontScale = 2f)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w844dp-h390dp-land-mdpi", fontScale = 1f)
    fun diaryDateFiltersMatchWidthAndHeightInLandscape() = checkDateFilterLayout(844, 390, stacked = false, fontScale = 1f)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w844dp-h390dp-land-mdpi", fontScale = 2f)
    fun diaryDateFiltersStackInLandscapeAt200Percent() = checkDateFilterLayout(844, 390, stacked = true, fontScale = 2f)

    private fun checkDateFilterLayout(width: Int, height: Int, stacked: Boolean, fontScale: Float) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = object : WeatherStorage {
            override fun load() = WeatherLoadResult.Success(emptyList(), emptyList())
            override fun update(transform: (WeatherSnapshot) -> WeatherSnapshot): WeatherWriteResult =
                error("Date layout/filter controls must not modify the diary")
        }
        val repository = WeatherRepository(storage, WeatherPhotoStore(context))
        var measuredWidth = 0
        var measuredHeight = 0
        var measuredFont = 0f
        compose.setContent {
            val configuration = LocalConfiguration.current
            val density = LocalDensity.current
            SideEffect {
                measuredWidth = configuration.screenWidthDp
                measuredHeight = configuration.screenHeightDp
                measuredFont = density.fontScale
            }
            DikoraTheme(darkTheme = false) {
                WeatherScreen(repository, emptyList(), null, emptyList(), emptyList(), onOpenMapPlace = {}, onBack = {})
            }
        }
        compose.runOnIdle {
            assertEquals(width, measuredWidth)
            assertEquals(height, measuredHeight)
            assertEquals(fontScale, measuredFont, 0f)
        }
        compose.onNodeWithText("Дневник").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10_000L) { compose.onAllNodesWithText("Погодный дневник").fetchSemanticsNodes().size == 1 }
        checkDatePair("Дата с", "Дата по", stacked, fontScale, phase = 0)
        compose.onNode(hasText("Дата с") and hasClickAction()).performScrollTo().assertIsDisplayed()
        pick("Дата с", 20)
        checkDatePair("С 2026-07-20", "Дата по", stacked, fontScale, phase = 1)
        compose.onNode(hasText("Дата по") and hasClickAction()).performScrollTo().assertIsDisplayed()
        pick("Дата по", 25)
        checkDatePair("С 2026-07-20", "По 2026-07-25", stacked, fontScale, phase = 2)
        compose.onNode(hasText("Сбросить") and hasClickAction()).performScrollTo()
            .assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).performClick()
        checkDatePair("Дата с", "Дата по", stacked, fontScale, phase = 3)
        println("WEATHER_DATE_ALIGNMENT_OK width=$width height=$height stacked=$stacked font=$fontScale")
    }

    private fun checkDatePair(from: String, to: String, stacked: Boolean, fontScale: Float, phase: Int) {
        val first = compose.onNode(hasText(from) and hasClickAction()).assertExists()
        val second = compose.onNode(hasText(to) and hasClickAction()).assertExists()
        // Prove both controls can be reached even with a short landscape viewport.
        // Do not impose the new geometry until the original controls are reachable.
        first.performScrollTo().assertIsDisplayed().assertIsEnabled()
        second.performScrollTo().assertIsDisplayed().assertIsEnabled()
        // Measure both at the same final scroll position; unclipped bounds retain their layout.
        val a = first.getUnclippedBoundsInRoot()
        val b = second.getUnclippedBoundsInRoot()
        if (stacked) {
            assertEquals("WEATHER_DATE_STACK_LEFT", a.left.value, b.left.value, 1f)
            assertEquals("WEATHER_DATE_STACK_RIGHT", a.right.value, b.right.value, 1f)
            assertTrue("WEATHER_DATE_STACK_FULL_WIDTH", (a.right-a.left) >= 260.dp)
            assertEquals("WEATHER_DATE_STACK_GAP", 6f, (b.top-a.bottom).value, 1f)
        } else {
            assertEquals("WEATHER_DATE_PAIR_WIDTH", (a.right-a.left).value, (b.right-b.left).value, 1f)
            assertEquals("WEATHER_DATE_PAIR_TOP", a.top.value, b.top.value, 1f)
            assertEquals("WEATHER_DATE_PAIR_BOTTOM", a.bottom.value, b.bottom.value, 1f)
            assertEquals("WEATHER_DATE_PAIR_GAP", 6f, (b.left-a.right).value, 1f)
        }
        for ((side, label) in listOf(from, to).withIndex()) {
            val button = compose.onNode(hasText(label) and hasClickAction()).performScrollTo()
                .assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
            val textNode = compose.onNodeWithText(label, useUnmergedTree = true).assertIsDisplayed()
            val buttonBounds = button.getUnclippedBoundsInRoot()
            val textBounds = textNode.getUnclippedBoundsInRoot()
            assertEquals("WEATHER_DATE_LABEL_BUTTON_CENTER",
                (buttonBounds.left.value+buttonBounds.right.value)/2f, (textBounds.left.value+textBounds.right.value)/2f, 1.5f)
            val layoutResults = mutableListOf<TextLayoutResult>()
            textNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
                assertTrue(action(layoutResults))
            }
            val layout = layoutResults.single()
            assertEquals(fontScale, layout.layoutInput.density.fontScale, 0f)
            diagnoseLabel(phase, side, layout, label,
                buttonBounds, textBounds, button.getBoundsInRoot(), textNode.getBoundsInRoot())
            // The prior diagnostic proves a reconstructed centered paragraph, not
            // that ink is visible. Require exact signature before adjusting coordinates.
            // Every label must pass both geometry and actual native decor pixel proof.
            assertEquals(label, layout.layoutInput.text.text)
            assertTrue("WEATHER_DATE_LABEL_NOT_CLIPPED", !layout.didOverflowHeight &&
                layout.lineCount > 0 && (0 until layout.lineCount).none(layout::isLineEllipsized))
            assertEquals(label.length, layout.getLineEnd(layout.lineCount-1, visibleEnd = true))
            val sizeWidth = layout.size.width.toFloat()
            val sizeHeight = layout.size.height.toFloat()
            val paragraphWidth = layout.multiParagraph.width
            val paragraphHeight = layout.multiParagraph.height
            val constraints = layout.layoutInput.constraints
            assertTrue("WEATHER_DATE_LAYOUT_FINITE_POSITIVE", listOf(sizeWidth, sizeHeight,
                paragraphWidth, paragraphHeight).all { it.isFinite() && it > 0f })
            val reconstructed = layout.didOverflowWidth
            val offset = if (reconstructed) {
                assertTrue("WEATHER_DATE_RECONSTRUCTION_SIGNATURE",
                    layout.lineCount == 1 && constraints.hasBoundedWidth &&
                        paragraphWidth > sizeWidth && abs(paragraphWidth - constraints.maxWidth.toFloat()) <= 1f &&
                        abs(paragraphHeight - sizeHeight) <= 1f &&
                        layout.layoutInput.style.textAlign == androidx.compose.ui.text.style.TextAlign.Center)
                (paragraphWidth - sizeWidth) / 2f
            } else 0f
            fun contained(box: Rect): Boolean = listOf(box.left, box.top, box.right, box.bottom).all { it.isFinite() } &&
                box.left >= -1f && box.top >= -1f && box.right <= sizeWidth + 1f && box.bottom <= sizeHeight + 1f &&
                box.right >= box.left && box.bottom >= box.top
            // Original paragraph-space center check stays; additionally validate
            // actual local size and midpoint after the precisely evidenced shift.
            for (line in 0 until layout.lineCount) {
                val left = layout.getLineLeft(line); val right = layout.getLineRight(line)
                val top = layout.getLineTop(line); val bottom = layout.getLineBottom(line)
                val lineCenter = (left + right) / 2f
                assertEquals("WEATHER_DATE_LABEL_LINE_CENTER", paragraphWidth / 2f, lineCenter, 1.5f)
                val local = Rect(left-offset, top, right-offset, bottom)
                assertTrue("WEATHER_DATE_ACTUAL_LINE_CONTAINMENT", contained(local) && local.width > 0f && local.height > 0f)
                assertEquals("WEATHER_DATE_ACTUAL_LINE_CENTER", sizeWidth / 2f, (local.left+local.right)/2f, 1.5f)
            }
            val glyphs = label.indices.filterNot { label[it].isWhitespace() }.map { charIndex ->
                val box = layout.getBoundingBox(charIndex)
                Rect(box.left-offset,box.top,box.right-offset,box.bottom)
            }
            assertTrue("WEATHER_DATE_ACTUAL_GLYPH_CONTAINMENT", glyphs.isNotEmpty() &&
                glyphs.all { contained(it) && it.width > 0f && it.height > 0f })
            assertFullyVisible(buttonBounds, button.getBoundsInRoot())
            assertFullyVisible(textBounds, textNode.getBoundsInRoot())
            assertTrue("WEATHER_DATE_LABEL_INSIDE_BUTTON", textBounds.left >= buttonBounds.left &&
                textBounds.top >= buttonBounds.top && textBounds.right <= buttonBounds.right && textBounds.bottom <= buttonBounds.bottom)
            val density = layout.layoutInput.density.density
            assertEquals(sizeWidth, (textBounds.right-textBounds.left).value*density, 1f)
            assertEquals(sizeHeight, (textBounds.bottom-textBounds.top).value*density, 1f)
            assertEquals("WEATHER_DATE_LABEL_VERTICAL_CENTER", (buttonBounds.top.value+buttonBounds.bottom.value)/2f,
                (textBounds.top.value+textBounds.bottom.value)/2f, 1.5f)
            val minInk = assertNativeGlyphInk(textNode, layout, glyphs)
            println("WEATHER_DATE_NATIVE_LABEL_OK phase=$phase side=$side font=$fontScale reconstructed=$reconstructed " +
                "glyphs=${glyphs.size} minInk=$minInk offset=$offset")

        }
    }

    /** Diagnostic only: original assertions below are preserved. Emit bounded scalar
     * geometry and synthetic fixture indices, never label contents or bitmap data. */
    private fun diagnoseLabel(
        phase: Int, side: Int, layout: TextLayoutResult, expected: String,
        buttonFull: androidx.compose.ui.unit.DpRect, textFull: androidx.compose.ui.unit.DpRect,
        buttonVisible: androidx.compose.ui.unit.DpRect, textVisible: androidx.compose.ui.unit.DpRect,
    ) {
        fun n(value: Float): String = if (value.isFinite() && kotlin.math.abs(value) <= 100_000f) {
            java.lang.String.format(java.util.Locale.ROOT, "%.3f", value)
        } else "invalid"
        fun bounds(rect: androidx.compose.ui.unit.DpRect): String =
            listOf(rect.left.value, rect.top.value, rect.right.value, rect.bottom.value).joinToString(",") { n(it) }
        val constraints = layout.layoutInput.constraints
        val lines = layout.lineCount
        val actual = layout.layoutInput.text.text
        val visibleEnd = if (lines > 0) layout.getLineEnd(lines - 1, visibleEnd = true) else -1
        val ellipsis = (0 until lines.coerceIn(0, 32)).any(layout::isLineEllipsized)
        val prefix = "phase=$phase side=$side font=${n(layout.layoutInput.density.fontScale)}"
        println("WEATHER_DATE_LABEL_DIAG $prefix lines=$lines ow=${layout.didOverflowWidth} oh=${layout.didOverflowHeight} " +
            "ellipsis=$ellipsis textMatches=${actual == expected} end=$visibleEnd/${expected.length} " +
            "size=${layout.size.width},${layout.size.height} min=${constraints.minWidth},${constraints.minHeight} " +
            "max=${constraints.maxWidth},${constraints.maxHeight} paragraph=${n(layout.multiParagraph.width)},${n(layout.multiParagraph.height)} " +
            "density=${n(layout.layoutInput.density.density)}")
        println("WEATHER_DATE_LABEL_BOUNDS $prefix buttonFull=${bounds(buttonFull)} textFull=${bounds(textFull)} " +
            "buttonVisible=${bounds(buttonVisible)} textVisible=${bounds(textVisible)}")
        val lineEdges = (0 until lines.coerceIn(0, 32)).map { line ->
            val left = layout.getLineLeft(line); val right = layout.getLineRight(line)
            val top = layout.getLineTop(line); val bottom = layout.getLineBottom(line)
            println("WEATHER_DATE_LABEL_LINE $prefix line=$line bounds=${listOf(left, top, right, bottom).joinToString(",") { n(it) }}")
            listOf(left, top, right, bottom)
        }
        val glyphs = actual.indices.filterNot { actual[it].isWhitespace() }.take(32).map { offset ->
            val box = layout.getBoundingBox(offset)
            println("WEATHER_DATE_LABEL_GLYPH $prefix offset=$offset bounds=${listOf(box.left, box.top, box.right, box.bottom).joinToString(",") { n(it) }}")
            listOf(box.left, box.top, box.right, box.bottom)
        }
        fun fit(box: List<Float>): Boolean = box.all { it.isFinite() } &&
            box[0] >= -1f && box[1] >= -1f && box[2] <= layout.size.width + 1f &&
            box[3] <= layout.size.height + 1f && box[2] >= box[0] && box[3] >= box[1]
        val lineFit = lines in 1..32 && lineEdges.all(::fit)
        val glyphFit = actual.length <= 32 && glyphs.isNotEmpty() && glyphs.all { box ->
            fit(box) && box[2] > box[0] && box[3] > box[1]
        }
        println("WEATHER_DATE_LABEL_DIAG_SUMMARY $prefix lineFit=$lineFit glyphFit=$glyphFit glyphCount=${glyphs.size} " +
            "paragraphEqualsMax=${kotlin.math.abs(layout.multiParagraph.width - constraints.maxWidth.toFloat()) <= 1f}")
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

    private fun assertFullyVisible(full: androidx.compose.ui.unit.DpRect, visible: androidx.compose.ui.unit.DpRect) {
        assertTrue("WEATHER_DATE_FULL_BOUNDS_FINITE", listOf(full.left.value, full.top.value, full.right.value, full.bottom.value,
            visible.left.value, visible.top.value, visible.right.value, visible.bottom.value).all { it.isFinite() })
        assertEquals("WEATHER_DATE_CLIPPED_LEFT", full.left.value, visible.left.value, 1f)
        assertEquals("WEATHER_DATE_CLIPPED_TOP", full.top.value, visible.top.value, 1f)
        assertEquals("WEATHER_DATE_CLIPPED_RIGHT", full.right.value, visible.right.value, 1f)
        assertEquals("WEATHER_DATE_CLIPPED_BOTTOM", full.bottom.value, visible.bottom.value, 1f)
    }

    private fun assertNativeGlyphInk(node: SemanticsNodeInteraction, result: TextLayoutResult, glyphs: List<Rect>): Int {
        val rendered = actualNativeGlyphCrop(node, result)
        assertEquals(result.size.width, rendered.width)
        assertEquals(result.size.height, rendered.height)
        val histogram = mutableMapOf<Int, Int>()
        for (y in 0 until rendered.height) for (x in 0 until rendered.width) {
            val color = rendered[x,y]
            histogram[color] = (histogram[color] ?: 0) + 1
        }
        val background = histogram.maxByOrNull { it.value } ?: error("WEATHER_DATE_NATIVE_EMPTY_CROP")
        val area = rendered.width * rendered.height
        assertTrue("WEATHER_DATE_NATIVE_BACKGROUND", background.value * 2 > area)
        assertEquals(255, android.graphics.Color.alpha(background.key))
        fun distance(color: Int): Int = abs(android.graphics.Color.red(color) - android.graphics.Color.red(background.key)) +
            abs(android.graphics.Color.green(color) - android.graphics.Color.green(background.key)) +
            abs(android.graphics.Color.blue(color) - android.graphics.Color.blue(background.key))
        var minInk = Int.MAX_VALUE
        for ((ordinal, box) in glyphs.withIndex()) {
            val left = floor(box.left).toInt().coerceIn(0, rendered.width)
            val right = ceil(box.right).toInt().coerceIn(0, rendered.width)
            val top = floor(box.top).toInt().coerceIn(0, rendered.height)
            val bottom = ceil(box.bottom).toInt().coerceIn(0, rendered.height)
            assertTrue("WEATHER_DATE_NATIVE_CELL_AREA ordinal=$ordinal", right > left && bottom > top)
            var ink = 0
            for (y in top until bottom) for (x in left until right) {
                if (distance(rendered[x,y]) >= 48) ink++
            }
            assertTrue("WEATHER_DATE_NATIVE_CELL_INK ordinal=$ordinal count=$ink", ink >= 2)
            minInk = minOf(minInk, ink)
        }
        return minInk
    }

    private fun pick(label: String, day: Int) {
        compose.onNodeWithText(label).performSemanticsAction(SemanticsActions.OnClick)
        compose.runOnIdle {
            val picker = ShadowDialog.getLatestDialog() as DatePickerDialog
            picker.datePicker.updateDate(2026, 6, day)
            picker.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        }
    }
}
