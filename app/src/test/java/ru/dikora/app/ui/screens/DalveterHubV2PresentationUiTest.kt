package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache

/** Native component fixtures only; callbacks are local counters, no map or user data. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterHubV2PresentationUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var invoked = 0

    @Test fun outingV2HeaderUsesApprovedDecorativeImageAndSeparateMotif() =
        verify("outing", AppearanceBasePalette.TAIGA_V2, true, "season_spring.webp", true)
    @Test fun toolsV2HeaderUsesApprovedDecorativeImageAndSeparateMotif() =
        verify("tools", AppearanceBasePalette.MARBLE_V2, false, "season_summer.webp", true)
    @Test fun moreV2HeaderUsesApprovedDecorativeImageAndSeparateMotif() =
        verify("more", AppearanceBasePalette.AURORA_V2, true, "season_autumn.webp", true)
    @Test fun legacyPaletteDoesNotGainV2Decoration() =
        verify("tools", AppearanceBasePalette.PEARL, false, "season_summer.webp", false)
    @Test fun noGlassV2DoesNotGainDecorativeArt() =
        verify("more", AppearanceBasePalette.AURORA_V2, true, "season_autumn.webp", false,
            glass = AppearanceGlassMode.OFF)
    @Test @Config(qualifiers = "ru-rRU-w320dp-h760dp-mdpi")
    fun largeFontStillUsesFullWidthHeadingWithoutDecoration() =
        verify("outing", AppearanceBasePalette.TAIGA_V2, true, "season_spring.webp", false,
            font = 2f, width = 320, height = 760)

    private fun verify(
        slug: String, palette: AppearanceBasePalette, dark: Boolean, image: String, expectArt: Boolean,
        glass: AppearanceGlassMode = AppearanceGlassMode.FROST, font: Float = 1f,
        width: Int = 390, height: Int = 844,
    ) {
        val root = "dalveter-hub-$slug"
        val title = when (slug) { "outing" -> "Выезд"; "tools" -> "Инструменты"; else -> "Ещё" }
        val destination = when (slug) { "outing" -> "Мои планы"; "tools" -> "Карта и места"; else -> "Все разделы" }
        val press: () -> Unit = { invoked++ }
        val asset = "images/dalveter/$image"
        val cacheKey = DikoraAssetBitmapCache.key(asset, 128)
        val decoded = if (expectArt) {
            // Access ActivityScenario on the test thread, before switching to IO.
            // Only the application context and actual asset decode cross dispatchers.
            val appContext = compose.activity.applicationContext
            runBlocking {
                withContext(Dispatchers.IO) { DikoraAssetBitmapCache.prefetch(appContext, asset, 128) }
            }
        } else null
        if (expectArt) {
            assertNotNull("Approved bundled image decodes before visual test", decoded)
            assertTrue(decoded!!.width in 60..70 && decoded.height in 32..40)
        }
        try {
            compose.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, font)) {
                    DikoraAppearanceTheme(darkTheme = dark, appearance = AppearanceSettings(
                        basePalette = palette, density = AppearanceDensity.COMPACT,
                        cardShape = AppearanceCardShape.ROUNDED, glassMode = glass,
                        glassIntensity = 65, iconStyle = AppearanceIconStyle.OUTLINE,
                        motion = AppearanceMotion.OFF)) {
                        Box(Modifier.size(width.dp, height.dp)) {
                            when (slug) {
                                "outing" -> OutingHubScreen(press, press, press, press, press, press, press, press)
                                "tools" -> ToolsHubScreen(press, press, press, press, press, press, press,
                                    onOpenFieldMode = press, onOpenPlaces = press)
                                else -> MoreHubScreen(press, press, press, press, press, press, press, onOpenKnowledge = press)
                            }
                        }
                    }
                }
            }
            val heading = compose.onNodeWithText(title, useUnmergedTree = true).assertIsDisplayed()
            val headingBounds = heading.getUnclippedBoundsInRoot()
            if (slug == "outing") {
                compose.onNodeWithTag("dalveter-outing-segment-planned").assertIsSelected()
            } else {
                compose.onNodeWithTag("$root-search").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            }
            val action = compose.onNode(
                hasText(destination) and hasClickAction() and
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
            ).assertExists().assertIsEnabled().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            compose.runOnIdle { assertEquals(0, invoked) }
            // These real semantic controls must pass BEFORE accepting missing visual enrichment as RED.
            println("HUB_V2_PRESENTATION_CONTROLS_OK case=$slug expectedArt=${if (expectArt) 1 else 0}")
            val photoTag = "$root-v2-art"
            val motifTag = "$root-v2-motif"
            if (expectArt) {
                val count = compose.onAllNodesWithTag(photoTag, useUnmergedTree = true).fetchSemanticsNodes().size
                assertEquals("HUB_V2_ART_MISSING case=$slug actual=$count", 1, count)
                val photo = compose.onNodeWithTag(photoTag, useUnmergedTree = true)
                    .assertIsDisplayed().assertHasNoClickAction().assertWidthIsEqualTo(64.dp).assertHeightIsEqualTo(36.dp)
                val motif = compose.onNodeWithTag(motifTag, useUnmergedTree = true)
                    .assertIsDisplayed().assertHasNoClickAction().assertWidthIsEqualTo(12.dp).assertHeightIsEqualTo(36.dp)
                val pb = photo.getUnclippedBoundsInRoot()
                val mb = motif.getUnclippedBoundsInRoot()
                assertTrue("Heading, photograph and decorative edge do not overlap",
                    headingBounds.right <= pb.left && pb.right <= mb.left)
                assertEquals(pb.top.value, mb.top.value, 1f)
                assertActualImagePixels(photo, requireNotNull(decoded))
            } else {
                compose.onNodeWithTag(photoTag, useUnmergedTree = true).assertDoesNotExist()
                compose.onNodeWithTag(motifTag, useUnmergedTree = true).assertDoesNotExist()
            }
            action.performScrollTo().assertIsDisplayed().performTouchInput { click(center) }
            compose.runOnIdle { assertEquals(1, invoked) }
            println("HUB_V2_PRESENTATION_PASS case=$slug expectedArt=${if (expectArt) 1 else 0}")
        } finally {
            if (expectArt) DikoraAssetBitmapCache.drop(cacheKey)
        }
    }

    /** Compare actual software-drawn native decor pixels with the independent decoded
     * reference in the center of the reserved image: a fallback colour cannot pass.
     * No generated screenshot or private file is exported. */
    private fun assertActualImagePixels(node: SemanticsNodeInteraction, reference: Bitmap) {
        val bounds = node.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val origin = IntArray(2); view.getLocationInWindow(origin)
            val actual = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(actual))
                val sampleColors = mutableSetOf<Int>()
                var matching = 0
                val fractions = listOf(0.20f, 0.35f, 0.50f, 0.65f, 0.80f)
                for (u in fractions) for (v in fractions) {
                    val x = (bounds.left + bounds.width * u - origin[0]).toInt()
                    val y = (bounds.top + bounds.height * v - origin[1]).toInt()
                    assertTrue(x in 0 until actual.width && y in 0 until actual.height)
                    val observed = actual.getPixel(x, y)
                    sampleColors.add(observed)
                    val expected = reference.getPixel(
                        (reference.width * u).toInt().coerceIn(0, reference.width - 1),
                        (reference.height * v).toInt().coerceIn(0, reference.height - 1))
                    val distance = listOf(16, 8, 0).sumOf { shift ->
                        abs(((observed shr shift) and 255) - ((expected shr shift) and 255))
                    }
                    if (distance <= 96) matching++
                }
                assertTrue("Actual decorative image must contain varying pixels", sampleColors.size >= 8)
                assertTrue("Actual displayed colours must match the bundled image", matching >= 18)
            } finally { actual.recycle() }
        }
        println("HUB_V2_ART_PIXELS_OK")
    }
}
