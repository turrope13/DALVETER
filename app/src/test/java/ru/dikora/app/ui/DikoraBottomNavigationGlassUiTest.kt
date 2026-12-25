package ru.dikora.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.AppTab
import ru.dikora.app.ui.theme.DikoraBottomNavigation
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DalveterNavigationChrome
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DikoraBottomNavigationGlassUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val labels = listOf("Главная", "Карта", "Выезд", "Инструменты", "Ещё")
    private val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private fun tab(label: String) = compose.onNode(role and (hasText(label) or hasContentDescription(label)))
    private val resolver get() = ApplicationProvider.getApplicationContext<Context>().contentResolver
    private var savedScale: String? = null

    @Before fun rememberAnimatorScale() {
        savedScale = Settings.Global.getString(resolver, Settings.Global.ANIMATOR_DURATION_SCALE)
    }

    @After fun restoreAnimatorScale() {
        compose.mainClock.autoAdvance = true
        Settings.Global.putString(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, savedScale)
    }

    // Real rendered pixels, not merely a color token comparison. Probe blank padding at
    // the middle of the bar, away from the border, icons and text.
    @Test fun frostedLookingSurfaceIsOpaqueAndShadedInLightTheme() = verifyGlass(false)
    @Test fun frostedLookingSurfaceIsOpaqueAndShadedInDarkTheme() = verifyGlass(true)

    private fun verifyGlass(dark: Boolean) {
        val backdrop = mutableStateOf(Color.Black)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                DikoraAppearanceTheme(darkTheme = dark,
                    appearance = AppearanceSettings(glassMode = AppearanceGlassMode.FROST, glassIntensity = 100)) {
                    Box(Modifier.width(390.dp).background(backdrop.value)) {
                        DikoraBottomNavigation(AppTab.HOME, onSelectTab = {})
                    }
                }
            }
        }
        val black = bitmap("dv_nav_glass_surface")
        val top = black.getPixel(black.width / 2, 4)
        val bottom = black.getPixel(black.width / 2, black.height - 5)
        assertTrue("Actual surface must have a subtle vertical shade", colorDistance(top, bottom) >= 3)
        compose.runOnIdle { backdrop.value = Color.White }
        val white = bitmap("dv_nav_glass_surface")
        assertEquals(black.width, white.width)
        assertEquals(black.height, white.height)
        // The shared fallback paints opaque pre-composited colors, not live refraction.
        assertEquals("Known backdrop is pre-composited; unrelated background must not bleed through",
            top, white.getPixel(white.width / 2, 4))
        assertEquals(bottom, white.getPixel(white.width / 2, white.height - 5))
        labels.forEach { tab(it).assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp) }
    }

    @Test fun selectedPillChangesVisuallyWithoutMovingTargetsOrDelayingSelection() =
        verifyIndicatorMotion(1f, AppearanceMotion.SYSTEM, shouldAnimate = true)
    @Test fun zeroAnimatorScaleKeepsTheSelectedPillImmediate() =
        verifyIndicatorMotion(0f, AppearanceMotion.SYSTEM, shouldAnimate = false)
    @Test fun reducedMotionDoesNotAnimateTheSelectedPill() =
        verifyIndicatorMotion(1f, AppearanceMotion.REDUCED, shouldAnimate = false)
    @Test fun offMotionDoesNotAnimateTheSelectedPill() =
        verifyIndicatorMotion(1f, AppearanceMotion.OFF, shouldAnimate = false)

    private fun verifyIndicatorMotion(scale: Float, motion: AppearanceMotion, shouldAnimate: Boolean) {
        assertTrue(Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale))
        val selected = mutableStateOf(AppTab.HOME)
        val clicks = mutableListOf<AppTab>()
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                DikoraAppearanceTheme(darkTheme = true, appearance = AppearanceSettings(motion = motion)) {
                    Box(Modifier.width(390.dp)) {
                        DikoraBottomNavigation(selected.value, onSelectTab = { clicks += it; selected.value = it })
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        val initialGeometry = labels.map { tab(it).fetchSemanticsNode().boundsInRoot }
        val unselectedMap = pillColor(index = 1)
        tab("Карта").performClick()
        compose.mainClock.advanceTimeByFrame()
        tab("Карта").assertIsSelected()
        tab("Главная").assertIsNotSelected()
        compose.onAllNodes(role and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)).assertCountEquals(1)
        val firstSelectedMap = pillColor(index = 1)
        assertTrue("Selection has an immediate visual cue", colorDistance(unselectedMap, firstSelectedMap) >= 3)
        compose.mainClock.advanceTimeBy(240)
        val settledMap = pillColor(index = 1)
        if (!shouldAnimate) {
            assertEquals("Disabled motion must render the final tint immediately", firstSelectedMap, settledMap)
        } else {
            assertTrue("Selected pill must animate, not just snap", colorDistance(firstSelectedMap, settledMap) >= 3)
        }
        assertEquals(initialGeometry, labels.map { tab(it).fetchSemanticsNode().boundsInRoot })
        compose.runOnIdle { assertEquals(listOf(AppTab.PLACES), clicks) }
    }

    @Test fun glassModesAndIntensityHaveDistinctVisualEffectsAndOffIsFlat() {
        val appearance = mutableStateOf(AppearanceSettings(motion = AppearanceMotion.OFF))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                DikoraAppearanceTheme(darkTheme = true, appearance = appearance.value) {
                    Box(Modifier.width(390.dp)) {
                        DikoraBottomNavigation(AppTab.HOME, onSelectTab = {})
                    }
                }
            }
        }
        fun fillStops(mode: AppearanceGlassMode, intensity: Int): Pair<Int, Int> {
            compose.runOnIdle {
                appearance.value = appearance.value.copy(glassMode = mode, glassIntensity = intensity)
            }
            val surface = bitmap("dv_nav_glass_surface")
            return surface.getPixel(surface.width / 2, 4) to surface.getPixel(surface.width / 2, surface.height - 5)
        }
        val off = fillStops(AppearanceGlassMode.OFF, 100)
        assertEquals("OFF at maximum intensity is still a flat fill", off.first, off.second)
        assertEquals("Zero intensity equals OFF", off, fillStops(AppearanceGlassMode.FROST, 0))
        val weakFrost = fillStops(AppearanceGlassMode.FROST, 40)
        val strongFrost = fillStops(AppearanceGlassMode.FROST, 100)
        val clear = fillStops(AppearanceGlassMode.CLEAR, 100)
        assertTrue("Intensity actually alters the visible sheen",
            colorDistance(off.first, strongFrost.first) > colorDistance(off.first, weakFrost.first))
        assertTrue("Frost and clear must be visibly distinct",
            colorDistance(clear.first, strongFrost.first) >= 3)
    }

    @Test fun previewChromeAndActualNavigationHaveTheSameRenderedSurface() {
        val appearance = AppearanceSettings(glassMode = AppearanceGlassMode.CLEAR,
            glassIntensity = 100, motion = AppearanceMotion.OFF)
        val previewSize = mutableStateOf(IntSize.Zero)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                DikoraAppearanceTheme(darkTheme = true, appearance = appearance) {
                    Column(Modifier.width(390.dp)) {
                        DikoraBottomNavigation(AppTab.HOME, onSelectTab = {})
                        if (previewSize.value != IntSize.Zero) {
                            // Same public-to-module entry point as the appearance preview; match
                            // actual dock dimensions to compare the painted surface, not content.
                            DalveterNavigationChrome(colors = MaterialTheme.colorScheme, appearance = appearance,
                                backdropColor = MaterialTheme.colorScheme.background,
                                modifier = Modifier.size(previewSize.value.width.dp, previewSize.value.height.dp)
                                    .testTag("nav-preview-chrome")) {}
                        }
                    }
                }
            }
        }
        val actual = bitmap("dv_nav_glass_surface")
        compose.runOnIdle { previewSize.value = IntSize(actual.width, actual.height) }
        val preview = bitmap("nav-preview-chrome")
        assertEquals(actual.width, preview.width)
        assertEquals(actual.height, preview.height)
        for (y in listOf(4, actual.height - 5)) {
            assertEquals("Preview and actual dock must use the same rendered chrome at y=$y",
                actual.getPixel(actual.width / 2, y), preview.getPixel(preview.width / 2, y))
        }
    }

    @Test fun customNavigationAccentOnlyChangesSelectedArtworkAndKeepsClickTargets() {
        val appearance = mutableStateOf(AppearanceSettings(accentHex = "#246BD6", motion = AppearanceMotion.OFF))
        var clicked: AppTab? = null
        compose.setContent {
            DikoraAppearanceTheme(darkTheme = false, appearance = appearance.value) {
                DikoraBottomNavigation(AppTab.HOME, onSelectTab = { clicked = it })
            }
        }
        val selected = bitmap("dv_nav_icon_0")
        val inactive = bitmap("dv_nav_icon_1")
        val before = labels.map { tab(it).fetchSemanticsNode().boundsInRoot }
        compose.runOnIdle { appearance.value = appearance.value.copy(navigationAccentHex = "#B65C20") }
        assertTrue("Navigation accent must change actual selected artwork", !selected.sameAs(bitmap("dv_nav_icon_0")))
        assertTrue("Inactive artwork remains unchanged", inactive.sameAs(bitmap("dv_nav_icon_1")))
        assertEquals(before, labels.map { tab(it).fetchSemanticsNode().boundsInRoot })
        tab("Карта").performClick()
        compose.runOnIdle { assertEquals(AppTab.PLACES, clicked) }
    }

    @Test fun clearGlassRetainsFiveReachableAccessibleNamesAtDoubleFontScale() {
        var selected: AppTab? = null
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                DikoraAppearanceTheme(darkTheme = true, appearance = AppearanceSettings(
                    glassMode = AppearanceGlassMode.CLEAR, glassIntensity = 100, motion = AppearanceMotion.OFF)) {
                    Box(Modifier.width(240.dp)) {
                        DikoraBottomNavigation(AppTab.HOME, onSelectTab = { selected = it })
                    }
                }
            }
        }
        compose.onAllNodes(role and hasClickAction(), useUnmergedTree = true).assertCountEquals(5)
        labels.forEach { label ->
            compose.onNode(role and hasContentDescription(label)).performScrollTo().assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
        tab("Ещё").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(AppTab.MORE, selected) }
    }

    private fun pillColor(index: Int): Int {
        val image = bitmap("dv_nav_icon_$index")
        // Midline, outside the 22dp centered glyph but inside the 40x28dp pill.
        return image.getPixel(image.width / 8, image.height / 2)
    }

    /** Attached-window NATIVE View rendering, as used by the accepted icon visual gate.
     * captureToImage timed out on this host. Crop the actual fully visible semantics bounds,
     * not a token proxy or reconstructed image. A paused test clock must not move during capture. */
    private fun bitmap(tag: String): Bitmap {
        val frozen = !compose.mainClock.autoAdvance
        val before = compose.mainClock.currentTime
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode()
        val bounds = node.boundsInWindow
        assertTrue("$tag invalid window bounds", listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
        assertTrue("$tag clipped or empty bounds", bounds.width > 0f && bounds.height > 0f &&
            abs(bounds.width - node.size.width) <= 1f && abs(bounds.height - node.size.height) <= 1f)
        // Unlike runOnIdle or captureToImage, runOnUiThread does not wait for a later
        // rendered frame. The animation test alone advances MainTestClock deliberately.
        val cropped = compose.runOnUiThread {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 390 && view.height > 0 && view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val box = Rect(floor(bounds.left - origin[0]).toInt(), floor(bounds.top - origin[1]).toInt(),
                ceil(bounds.right - origin[0]).toInt(), ceil(bounds.bottom - origin[1]).toInt())
            assertTrue("$tag outside decor or empty crop", box.left >= 0 && box.top >= 0 &&
                box.right <= view.width && box.bottom <= view.height && box.width() > 0 && box.height() > 0)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val pixels = IntArray(box.width() * box.height())
                frame.getPixels(pixels, 0, box.width(), box.left, box.top, box.width(), box.height())
                Bitmap.createBitmap(pixels, box.width(), box.height(), Bitmap.Config.ARGB_8888)
            } finally { frame.recycle() }
        }
        if (frozen) assertEquals("$tag capture advanced the paused animation clock", before, compose.mainClock.currentTime)
        return cropped
    }

    private fun colorDistance(a: Int, b: Int): Int =
        abs(android.graphics.Color.red(a) - android.graphics.Color.red(b)) +
            abs(android.graphics.Color.green(a) - android.graphics.Color.green(b)) +
            abs(android.graphics.Color.blue(a) - android.graphics.Color.blue(b))
}
