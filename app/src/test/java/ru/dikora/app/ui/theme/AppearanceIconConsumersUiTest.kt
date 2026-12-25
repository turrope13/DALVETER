package ru.dikora.app.ui.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.AppTab
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.ui.screens.DalveterHubAction
import ru.dikora.app.ui.screens.DalveterHubScreen
import ru.dikora.app.ui.screens.DalveterHubSection

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w412dp-h1000dp-port-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceIconConsumersUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private lateinit var ink: InkPalette


    @Test fun changingStyleRepaintsAllFiveNavIconsWithoutChangingDestinations() {
        val style = mutableStateOf(AppearanceIconStyle.OUTLINE)
        val selected = mutableStateOf(AppTab.HOME)
        val clicks = mutableListOf<AppTab>()
        val labels = listOf("Главная", "Карта", "Выезд", "Инструменты", "Ещё")
        val destinations = listOf(AppTab.HOME, AppTab.PLACES, AppTab.OUTING, AppTab.TOOLS, AppTab.MORE)
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                val colors = MaterialTheme.colorScheme
                SideEffect {
                    ink = InkPalette(colors.surface.toArgb(), colors.onSurfaceVariant.toArgb(),
                        colors.primaryContainer.toArgb(), colors.onPrimaryContainer.toArgb())
                }
                CompositionLocalProvider(LocalAppearanceIconStyle provides style.value) {
                    DikoraBottomNavigation(selected.value, onSelectTab = { clicks += it; selected.value = it })
                }
            }
        }
        compose.onAllNodes(role and hasClickAction()).assertCountEquals(5)
        fun navIcon(index: Int): PaintedRegion = capture("dv_nav_icon_$index", hub = false,
            foreground = if (index == 0) ink.onContainer else ink.onSurface,
            background = if (index == 0) ink.container else ink.surface)
        val outline = labels.indices.map(::navIcon)
        compose.runOnIdle { style.value = AppearanceIconStyle.ROUNDED }
        compose.waitForIdle()
        labels.indices.forEach { index ->
            val rounded = navIcon(index)
            assertRepaint("navigation glyph $index", outline[index], rounded)
        }
        compose.runOnIdle { assertTrue(clicks.isEmpty()); assertEquals(AppTab.HOME, selected.value) }
        compose.runOnIdle { style.value = AppearanceIconStyle.OUTLINE }
        labels.indices.forEach { index -> assertUnchanged("restored navigation glyph $index", outline[index], navIcon(index)) }
        for (pack in AppearanceIconStyle.entries) {
            compose.runOnIdle { style.value = pack }
            compose.onAllNodes(role and hasClickAction()).assertCountEquals(5)
            labels.forEach { label ->
                compose.onNode(role and (hasText(label) or hasContentDescription(label)))
                    .assertIsDisplayed().performTouchInput { click(center) }.assertIsSelected()
            }
        }
        compose.runOnIdle { assertEquals(destinations + destinations, clicks) }
    }

    @Test fun knownHubArtworkChangesButSpecializedArtworkAndCallbacksStayExact() {
        val style = mutableStateOf(AppearanceIconStyle.OUTLINE)
        val clicks = mutableListOf<String>()
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                val colors = MaterialTheme.colorScheme
                SideEffect {
                    ink = InkPalette(colors.surface.toArgb(), colors.onSurfaceVariant.toArgb(),
                        colors.primaryContainer.toArgb(), colors.onPrimaryContainer.toArgb())
                }
                CompositionLocalProvider(LocalAppearanceIconStyle provides style.value) {
                    DalveterHubScreen("Пример", sections = listOf(DalveterHubSection("Раздел", listOf(
                        DalveterHubAction("Карта", icon = Icons.Rounded.Map) { clicks += "map" },
                        DalveterHubAction("Рельеф", icon = Icons.Rounded.Terrain) { clicks += "terrain" },
                    ))))
                }
            }
        }
        val mapTag = "dalveter-hub-section-0-action-0"
        val terrainTag = "dalveter-hub-section-0-action-1"
        fun hubIcon(tag: String) = capture(tag, hub = true,
            foreground = ink.onContainer, background = ink.container)
        val outlineMap = hubIcon(mapTag)
        val originalTerrain = hubIcon(terrainTag)
        compose.runOnIdle { style.value = AppearanceIconStyle.ROUNDED }
        compose.waitForIdle()
        assertRepaint("mapped hub icon", outlineMap, hubIcon(mapTag))
        assertUnchanged("unmapped terrain artwork", originalTerrain, hubIcon(terrainTag))
        compose.runOnIdle { assertTrue(clicks.isEmpty()) }
        compose.runOnIdle { style.value = AppearanceIconStyle.OUTLINE }
        assertUnchanged("restored map artwork", outlineMap, hubIcon(mapTag))
        assertUnchanged("restored terrain artwork", originalTerrain, hubIcon(terrainTag))
        for (pack in AppearanceIconStyle.entries) {
            compose.runOnIdle { style.value = pack }
            for (tag in listOf(mapTag, terrainTag)) {
                compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
                    .assertHasClickAction().performTouchInput { click(center) }
            }
        }
        compose.runOnIdle { assertEquals(listOf("map", "terrain", "map", "terrain"), clicks) }
    }

    private data class InkPalette(val surface: Int, val onSurface: Int, val container: Int, val onContainer: Int)

    /** Keep copies of actual host pixels; geometry changes alone must not count as repaint. */
    private data class Raster(val bounds: Rect, val pixels: IntArray) {
        fun samePixels(other: Raster) = pixels.contentEquals(other.pixels)
    }

    private data class PaintedRegion(val whole: Raster, val glyph: Raster)

    private fun assertGeometry(message: String, first: PaintedRegion, second: PaintedRegion) {
        assertEquals("$message whole geometry", first.whole.bounds, second.whole.bounds)
        assertEquals("$message glyph geometry", first.glyph.bounds, second.glyph.bounds)
    }

    private fun assertRepaint(message: String, first: PaintedRegion, second: PaintedRegion) {
        assertGeometry(message, first, second)
        assertFalse("$message did not repaint", first.whole.samePixels(second.whole))
        assertFalse("$message glyph pixels did not repaint", first.glyph.samePixels(second.glyph))
    }

    private fun assertUnchanged(message: String, first: PaintedRegion, second: PaintedRegion) {
        assertGeometry(message, first, second)
        assertTrue("$message whole pixels changed", first.whole.samePixels(second.whole))
        assertTrue("$message glyph pixels changed", first.glyph.samePixels(second.glyph))
    }

    /**
     * Draw the real attached Android view, as the redesign screenshot tests do. PixelCopy-based
     * captureToImage timed out on this NATIVE Robolectric host; do not mock the artwork or compare
     * resource IDs instead. Window-space semantics are translated into decor-local pixels.
     * The isolated mdpi LTR fixture keeps the icon region inside its documented anchor: 22dp in
     * the 40x28dp navigation pill, 26dp in the actual 44dp tagged hub badge. Keep the
     * whole original tile crop too: its specialized art must remain exactly unchanged.
     * No file output, private contents, physical Android claim, or screenshot resizing.
     */
    private fun capture(tag: String, hub: Boolean, foreground: Int, background: Int): PaintedRegion {
        compose.waitForIdle()
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode()
        val bounds = node.boundsInWindow
        assertTrue("$tag has invalid bounds", listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
        assertTrue("$tag clipped or empty bounds", bounds.width > 0f && bounds.height > 0f &&
            abs(bounds.width - node.size.width) <= 1f && abs(bounds.height - node.size.height) <= 1f)
        val glyphAnchor = if (hub) {
            val badge = compose.onNodeWithTag("$tag-icon", useUnmergedTree = true)
                .assertIsDisplayed().assertHasNoClickAction().fetchSemanticsNode()
            val badgeBounds = badge.boundsInWindow
            assertTrue("$tag invalid badge bounds", listOf(badgeBounds.left, badgeBounds.top,
                badgeBounds.right, badgeBounds.bottom).all { it.isFinite() })
            assertTrue("$tag clipped or wrongly sized badge", badge.size.width == 44 && badge.size.height == 44 &&
                abs(badgeBounds.width - badge.size.width) <= 1f && abs(badgeBounds.height - badge.size.height) <= 1f)
            badgeBounds
        } else bounds
        return compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == 412 && view.height > 0 && view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val whole = Rect(floor(bounds.left - origin[0]).toInt(), floor(bounds.top - origin[1]).toInt(),
                ceil(bounds.right - origin[0]).toInt(), ceil(bounds.bottom - origin[1]).toInt())
            assertTrue("$tag outside decor", whole.left >= 0 && whole.top >= 0 &&
                whole.right <= view.width && whole.bottom <= view.height)
            val anchor = Rect(floor(glyphAnchor.left - origin[0]).toInt(), floor(glyphAnchor.top - origin[1]).toInt(),
                ceil(glyphAnchor.right - origin[0]).toInt(), ceil(glyphAnchor.bottom - origin[1]).toInt())
            if (hub) assertTrue("$tag wrong badge geometry", whole.contains(anchor) && anchor.width() == 44 && anchor.height() == 44)
            val glyphSide = if (hub) 26 else 22
            val glyphLeft = ((glyphAnchor.left + glyphAnchor.right) / 2f - origin[0] - glyphSide / 2f).roundToInt()
            val glyphTop = ((glyphAnchor.top + glyphAnchor.bottom) / 2f - origin[1] - glyphSide / 2f).roundToInt()
            val glyph = Rect(glyphLeft, glyphTop, glyphLeft + glyphSide, glyphTop + glyphSide)
            assertTrue("$tag wrong glyph geometry", whole.contains(glyph) && anchor.contains(glyph))
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                fun crop(rect: Rect): Raster {
                    val width = rect.width()
                    val height = rect.height()
                    val pixels = IntArray(width * height)
                    frame.getPixels(pixels, 0, width, rect.left, rect.top, width, height)
                    return Raster(rect, pixels)
                }
                val result = PaintedRegion(crop(whole), crop(glyph))
                assertInk(tag, result.glyph.pixels, foreground, background)
                result
            } finally { frame.recycle() }
        }
    }

    private fun assertInk(tag: String, pixels: IntArray, foreground: Int, background: Int) {
        fun rgbDistance(first: Int, second: Int): Int = listOf(16, 8, 0).sumOf { shift ->
            abs(((first ushr shift) and 255) - ((second ushr shift) and 255))
        }
        // Both actual glyph and actual chip/bar background must be represented. AA edge pixels
        // may blend, so classify by distance to the known real theme colors instead of requiring
        // exact foreground equality (three tiny outline dots have very few solid pixels).
        assertTrue("$tag colors not distinguishable", rgbDistance(foreground, background) >= 96)
        assertTrue("$tag contains transparent pixels", pixels.all { (it ushr 24) == 255 })
        val foregroundPixels = pixels.count { rgbDistance(it, foreground) < rgbDistance(it, background) }
        val backgroundPixels = pixels.count { rgbDistance(it, background) <= 12 }
        assertTrue("$tag missing rendered foreground", foregroundPixels >= 3)
        assertTrue("$tag missing rendered background", backgroundPixels >= 8)
    }
}
