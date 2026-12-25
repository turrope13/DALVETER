package ru.dikora.app.ui.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.R
import ru.dikora.app.data.appearance.AppearanceIconStyle

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w390dp-h760dp-port-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterStyledActionCalendarIconUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var palette: InkPalette

    @Test fun exactExistingCalendarArtworkIsPreservedByDefaultAndRoundedRepaints() {
        val style = mutableStateOf(AppearanceIconStyle.OUTLINE)
        var clicked = 0
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                val colors = MaterialTheme.colorScheme
                SideEffect { palette = InkPalette(colors.onSurface.toArgb(), colors.surface.toArgb()) }
                Surface(Modifier.fillMaxSize(), color = colors.surface, contentColor = colors.onSurface) {
                    CompositionLocalProvider(LocalAppearanceIconStyle provides style.value) {
                        Column {
                            Row {
                                Box(Modifier.size(48.dp).testTag(OLD), contentAlignment = Alignment.Center) {
                                    DalveterAssetIcon(R.drawable.dv_action_calendar, modifier = Modifier.size(24.dp))
                                }
                                Box(Modifier.size(48.dp).testTag(STYLED), contentAlignment = Alignment.Center) {
                                    DalveterStyledActionCalendarIcon(modifier = Modifier.size(24.dp), contentDescription = "Календарь")
                                }
                                Box(Modifier.size(48.dp).testTag(SPECIALIZED), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Terrain, contentDescription = null, modifier = Modifier.size(24.dp))
                                }
                            }
                            // Production date buttons use a decorative icon and own the text/click target.
                            // This isolated component fixture does not open a real date picker or repository.
                            OutlinedButton(onClick = { clicked++ }, modifier = Modifier.heightIn(min = 48.dp).testTag(DATE)) {
                                DalveterStyledActionCalendarIcon(contentDescription = null)
                                Text("Дата")
                            }
                        }
                    }
                }
            }
        }
        assertAccessibleControls()
        val outline = capture()
        assertTrue("outline source must be pixel-identical", outline.getValue(OLD).samePixels(outline.getValue(STYLED)))
        compose.runOnIdle { style.value = AppearanceIconStyle.ROUNDED }
        assertAccessibleControls()
        val rounded = capture()
        assertSameGeometry(outline, rounded)
        assertTrue("unopted source must never change", outline.getValue(OLD).samePixels(rounded.getValue(OLD)))
        assertTrue("specialized terrain artwork must remain unchanged", outline.getValue(SPECIALIZED).samePixels(rounded.getValue(SPECIALIZED)))
        assertFalse("rounded source should repaint", outline.getValue(STYLED).samePixels(rounded.getValue(STYLED)))
        assertFalse("rounded glyph itself should repaint", outline.getValue(STYLED).glyph.contentEquals(rounded.getValue(STYLED).glyph))
        compose.runOnIdle { assertEquals(0, clicked); style.value = AppearanceIconStyle.OUTLINE }
        val restored = capture()
        assertSameGeometry(outline, restored)
        for (tag in ART_TAGS) assertTrue("$tag must restore exact outline pixels", outline.getValue(tag).samePixels(restored.getValue(tag)))
        for (pack in AppearanceIconStyle.entries) {
            compose.runOnIdle { style.value = pack }
            assertAccessibleControls()
            compose.onNodeWithTag(DATE).performTouchInput { click(center) }
        }
        compose.runOnIdle { assertEquals(2, clicked) }
    }

    private fun assertAccessibleControls() {
        compose.onAllNodesWithContentDescription("Календарь").assertCountEquals(1)
        compose.onNodeWithContentDescription("Календарь").assertExists().assertIsDisplayed().assertHasNoClickAction()
        for (tag in ART_TAGS) compose.onNodeWithTag(tag, useUnmergedTree = true)
            .assertIsDisplayed().assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
        compose.onNode(hasTestTag(DATE) and hasText("Дата")).assertIsDisplayed().assertIsEnabled()
            .assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }

    private data class InkPalette(val foreground: Int, val background: Int)

    private data class Raster(val bounds: Rect, val pixels: IntArray, val glyph: IntArray) {
        fun samePixels(other: Raster) = bounds.width() == other.bounds.width() && bounds.height() == other.bounds.height() &&
            pixels.contentEquals(other.pixels) && glyph.contentEquals(other.glyph)
    }

    private fun assertSameGeometry(first: Map<String, Raster>, second: Map<String, Raster>) {
        for (tag in ART_TAGS) assertEquals("$tag geometry changed", first.getValue(tag).bounds, second.getValue(tag).bounds)
    }

    /** Actual attached View drawing, not a resource ID proxy. The original captureToImage method
     * timed out in other NATIVE host icon tests. Capture all three siblings in one actual frame;
     * translate verified full window-space semantics into the decor's pixel coordinates.
     * MDPI fixture only, no screenshot file, Android device or publication claim. */
    private fun capture(): Map<String, Raster> {
        compose.waitForIdle()
        val windows = ART_TAGS.associateWith { tag ->
            val node = compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode()
            node.boundsInWindow.also { bounds ->
                assertTrue("$tag invalid bounds", listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
                assertTrue("$tag clipped or empty bounds", bounds.width > 0f && bounds.height > 0f &&
                    abs(bounds.width - node.size.width) <= 1f && abs(bounds.height - node.size.height) <= 1f)
            }
        }
        return compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == 390 && view.height > 0 && view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                fun crop(rect: Rect): IntArray = IntArray(rect.width() * rect.height()).also { pixels ->
                    frame.getPixels(pixels, 0, rect.width(), rect.left, rect.top, rect.width(), rect.height())
                }
                windows.mapValues { (tag, bounds) ->
                    val box = Rect(floor(bounds.left - origin[0]).toInt(), floor(bounds.top - origin[1]).toInt(),
                        ceil(bounds.right - origin[0]).toInt(), ceil(bounds.bottom - origin[1]).toInt())
                    assertTrue("$tag outside decor or incorrect fixture size", box.left >= 0 && box.top >= 0 &&
                        box.right <= view.width && box.bottom <= view.height && box.width() == 48 && box.height() == 48)
                    // The centered 24dp art is exactly 12dp inside each 48dp fixture box.
                    val glyphBox = Rect(box.left + 12, box.top + 12, box.right - 12, box.bottom - 12)
                    assertTrue("$tag incorrect glyph crop", box.contains(glyphBox))
                    val glyph = crop(glyphBox)
                    assertInk(tag, glyph)
                    Raster(box, crop(box), glyph)
                }
            } finally { frame.recycle() }
        }
    }

    private fun assertInk(tag: String, pixels: IntArray) {
        fun rgbDistance(first: Int, second: Int): Int = listOf(16, 8, 0).sumOf { shift ->
            abs(((first ushr shift) and 255) - ((second ushr shift) and 255))
        }
        assertTrue("$tag colors not distinguishable", rgbDistance(palette.foreground, palette.background) >= 96)
        assertTrue("$tag contains transparent pixels", pixels.all { (it ushr 24) == 255 })
        val fg = pixels.count { rgbDistance(it, palette.foreground) < rgbDistance(it, palette.background) }
        val bg = pixels.count { rgbDistance(it, palette.background) <= 12 }
        assertTrue("$tag missing rendered foreground", fg >= 3)
        assertTrue("$tag missing rendered background", bg >= 8)
    }

    private companion object {
        const val OLD = "old-calendar-art"
        const val STYLED = "styled-calendar-art"
        const val SPECIALIZED = "specialized-terrain-art"
        const val DATE = "date-action"
        val ART_TAGS = listOf(OLD, STYLED, SPECIALIZED)
    }
}
