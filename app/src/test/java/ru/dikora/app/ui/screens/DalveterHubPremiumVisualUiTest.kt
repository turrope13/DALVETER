package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow

/** Actual native card/toggle pixels from bounded synthetic hub fixtures. No app storage or network. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterHubPremiumVisualUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val appearance = AppearanceSettings(basePalette = AppearanceBasePalette.PEARL,
        cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT,
        motion = AppearanceMotion.OFF)

    @Test fun lightSecondaryTilesUseSoftRimsAndTonalDepthWithoutChangingPeerTargets() = verifyTiles(false)
    @Test fun darkSecondaryTilesUseSoftRimsAndTonalDepthWithoutChangingPeerTargets() = verifyTiles(true)

    private fun verifyTiles(dark: Boolean) {
        var outline = 0
        var onSurface = 0
        var onVariant = 0
        var background = 0
        val clicks = IntArray(2)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                DikoraAppearanceTheme(dark, appearance.copy(basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL)) {
                    val colors = MaterialTheme.colorScheme
                    SideEffect {
                        outline = colors.outlineVariant.toArgb()
                        onSurface = colors.onSurface.toArgb()
                        onVariant = colors.onSurfaceVariant.toArgb()
                        background = colors.background.toArgb()
                    }
                    Box(Modifier.size(390.dp, 844.dp).background(colors.background)) {
                        DalveterHubScreen("Подготовка", sections = listOf(DalveterHubSection("Действия", listOf(
                            DalveterHubAction("Инструменты", "Точки и маршруты", Icons.Rounded.Build) { clicks[0]++ },
                            DalveterHubAction("Погода", "Прогноз и наблюдения", Icons.Rounded.Cloud) { clicks[1]++ },
                        ))))
                    }
                }
            }
        }
        val firstTag = "dalveter-hub-section-0-action-0"
        val secondTag = "dalveter-hub-section-0-action-1"
        val left = compose.onNodeWithTag(firstTag).assertHasClickAction().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val right = compose.onNodeWithTag(secondTag).assertHasClickAction().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val a = left.fetchSemanticsNode().boundsInRoot
        val b = right.fetchSemanticsNode().boundsInRoot
        assertEquals(a.width, b.width, 1f)
        assertEquals(a.height, b.height, 1f)
        assertEquals(a.top, b.top, 1f)
        assertTrue(a.right < b.left)
        for (tag in listOf(firstTag, secondTag)) {
            val bitmap = capture(tag, 390)
            try {
                val top = bitmap.getPixel(bitmap.width / 2, 4)
                val bottom = bitmap.getPixel(bitmap.width / 2, bitmap.height - 5)
                val rim = bitmap.getPixel(0, bitmap.height / 2)
                val nearby = bitmap.getPixel(3, bitmap.height / 2)
                assertEquals(255, android.graphics.Color.alpha(top))
                assertEquals(255, android.graphics.Color.alpha(bottom))
                assertTrue("Actual tonal surface must not be a flat fill", distance(top, bottom) >= 3)
                assertTrue("Raised surface remains distinct from the theme backdrop",
                    maxOf(distance(top, background), distance(bottom, background)) >= 8)
                assertTrue("Rim must be less harsh than the previous opaque outline",
                    distance(rim, nearby) * 2 < distance(outline, nearby) + 2)
                for (fill in listOf(top, bottom)) {
                    assertTrue("Actual title colors retain AA contrast", contrast(onSurface, fill) >= 4.5)
                    assertTrue("Actual body colors retain AA contrast", contrast(onVariant, fill) >= 4.5)
                }
            } finally { bitmap.recycle() }
        }
        assertComplete("Инструменты", 1f)
        assertComplete("Точки и маршруты", 1f)
        left.performTouchInput { click(center) }
        compose.runOnIdle { assertArrayEquals(intArrayOf(1, 0), clicks) }
        right.performTouchInput { click(center) }
        compose.runOnIdle { assertArrayEquals(intArrayOf(1, 1), clicks) }
    }

    @Test fun normalFavoritesEditIsTonalSingleLineAndRemainsAnIndependentAction() = verifyFavorites(false)
    @Test @Config(qualifiers = "ru-rRU-w320dp-h760dp-mdpi")
    fun doubleFontFavoritesEditAndTemporaryPinDisclaimerRemainComplete() = verifyFavorites(true)

    private fun verifyFavorites(large: Boolean) {
        var tonal = 0
        var onTonal = 0
        var gear = 0
        var other = 0
        val font = if (large) 2f else 1f
        val width = if (large) 320 else 390
        val ignore: () -> Unit = { other++ }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, font)) {
                DikoraAppearanceTheme(large, appearance.copy(basePalette = if (large) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL)) {
                    val colors = MaterialTheme.colorScheme
                    SideEffect { tonal = colors.primaryContainer.toArgb(); onTonal = colors.onPrimaryContainer.toArgb() }
                    Box(Modifier.size(width.dp, (if (large) 760 else 844).dp).background(colors.background)) {
                        ToolsHubScreen(ignore, ignore, ignore, { gear++ }, ignore, ignore, ignore)
                    }
                }
            }
        }
        val editTag = "dalveter-hub-tools-edit-favorites"
        val disclaimer = "Закрепления временные, только для этого экрана"
        compose.onNodeWithText(disclaimer).performScrollTo().assertIsDisplayed()
        assertComplete(disclaimer, font)
        val edit = compose.onNodeWithTag(editTag).performScrollTo().assertIsDisplayed().assertIsEnabled()
            .assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val node = edit.fetchSemanticsNode()
        assertTrue(with(node.layoutInfo.density) { node.touchBoundsInRoot.height.toDp() } >= 48.dp)
        assertTrue(with(node.layoutInfo.density) { node.touchBoundsInRoot.width.toDp() } >= 48.dp)
        assertComplete("Настроить избранное", font, hasAnyAncestor(hasTestTag(editTag)), singleLine = !large)
        val editBitmap = capture(editTag, width)
        try {
            val fill = editBitmap.getPixel(8, editBitmap.height / 2)
            assertEquals("Actual secondary action has a tonal backing rather than detached text", tonal, fill)
            assertTrue("Edit label AA on the real surface", contrast(onTonal, fill) >= 4.5)
        } finally { editBitmap.recycle() }
        edit.performTouchInput { click(center) }
        compose.onNodeWithText("Закрепить: Снаряжение").performScrollTo().assertIsDisplayed()
        edit.performScrollTo().assertIsDisplayed()
        assertComplete("Готово", font, hasAnyAncestor(hasTestTag(editTag)), singleLine = true)
        edit.performTouchInput { click(center) }
        compose.onNodeWithText("Закрепить: Снаряжение").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, gear); assertEquals(0, other) }
    }

    private fun assertComplete(text: String, font: Float, scope: SemanticsMatcher? = null, singleLine: Boolean = false) {
        val match = hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val actual = compose.onNode(if (scope == null) match else match and scope, useUnmergedTree = true)
            .assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        actual.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertEquals(text, layout.layoutInput.text.text)
        assertEquals(font, layout.layoutInput.density.fontScale, 0f)
        assertTrue(layout.lineCount > 0)
        assertFalse("Complete label: $text", layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines)
        assertEquals(text.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        assertFalse((0 until layout.lineCount).any(layout::isLineEllipsized))
        if (singleLine) assertEquals("Normal edit fits a single line", 1, layout.lineCount)
    }

    private fun capture(tag: String, width: Int): Bitmap {
        val before = compose.mainClock.currentTime
        val frozen = !compose.mainClock.autoAdvance
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode()
        val bounds = node.boundsInWindow
        assertTrue(listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
        assertTrue(bounds.width > 0f && bounds.height > 0f && abs(bounds.width - node.size.width) <= 1f &&
            abs(bounds.height - node.size.height) <= 1f)
        val cropped = compose.runOnUiThread {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == width && view.height > 0 && view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val box = Rect(floor(bounds.left - origin[0]).toInt(), floor(bounds.top - origin[1]).toInt(),
                ceil(bounds.right - origin[0]).toInt(), ceil(bounds.bottom - origin[1]).toInt())
            assertTrue(box.left >= 0 && box.top >= 0 && box.right <= view.width && box.bottom <= view.height &&
                box.width() >= 48 && box.height() >= 48)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val pixels = IntArray(box.width() * box.height())
                frame.getPixels(pixels, 0, box.width(), box.left, box.top, box.width(), box.height())
                Bitmap.createBitmap(pixels, box.width(), box.height(), Bitmap.Config.ARGB_8888)
            } finally { frame.recycle() }
        }
        if (frozen) assertEquals(before, compose.mainClock.currentTime)
        return cropped
    }

    private fun distance(a: Int, b: Int): Int = abs(android.graphics.Color.red(a) - android.graphics.Color.red(b)) +
        abs(android.graphics.Color.green(a) - android.graphics.Color.green(b)) +
        abs(android.graphics.Color.blue(a) - android.graphics.Color.blue(b))

    private fun luminance(value: Int): Double {
        fun linear(channel: Int): Double {
            val v = channel / 255.0
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(android.graphics.Color.red(value)) + 0.7152 * linear(android.graphics.Color.green(value)) +
            0.0722 * linear(android.graphics.Color.blue(value))
    }

    private fun contrast(a: Int, b: Int): Double {
        val first = luminance(a); val second = luminance(b)
        return (maxOf(first, second) + 0.05) / (minOf(first, second) + 0.05)
    }
}
