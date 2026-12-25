package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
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
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.assertActualThemeCaptureRaster
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

/** Direct actual AppearanceScreen with an in-memory draft, never real preferences or app data. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi",
    application = Application::class, fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceHueSpectrumUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun lightSpectrumRepresentsNativeHueAndExactDraftSwatch() = captureCase(false)
    @Test fun darkSpectrumRepresentsNativeHueAndExactDraftSwatch() = captureCase(true)

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h480dp-mdpi", fontScale = 2f)
    fun compactSpectrumKeepsRealTouchSemanticsAndInvalidHexCannotApply() {
        val submitted = mutableListOf<AppearanceSettings>()
        render(false, 320, 480, 2f, submitted)
        val hue = hueControl()
        assertTarget(hue, 2f)
        hue.assert(hasContentDescription("Оттенок цвета"))
        // Actual tap near the top edge of the native 48dp slider, not its decorative track.
        hue.performTouchInput { click(Offset(width * 0.25f, 4.dp.toPx())) }
        val tapped = hue.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
        assertTrue("The real slider must react to the tap", tapped in 30f..150f)
        setHue(hue, 180f, "#4FD1D1", 320, 2f)
        assertSpectrum(320)
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
        capture("redesign-appearance-hue-compact-light", 320, 480)

        val field = compose.onNodeWithTag("appearance-hex")
        field.performScrollTo().performTextReplacement("not-hex")
        compose.onNodeWithTag("appearance-hue-draft-swatch", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("appearance-hue-default-light-swatch", useUnmergedTree = true).assertDoesNotExist()
        assertReadable("Цвет не задан · проверьте HEX", 2f)
        compose.onNodeWithTag("appearance-apply").assertIsNotEnabled()

        // Exact typed HEX (not the fixed-saturation hue sample) is what the swatch must paint.
        field.performScrollTo().performTextReplacement("12ab34")
        swatch("#12AB34", 320, 2f)
        hueControl().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "133°"))
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
        val apply = compose.onNodeWithTag("appearance-apply").performScrollTo().assertIsEnabled()
        apply.performClick()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
        compose.onNodeWithTag("appearance-confirm").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(listOf(AppearanceSettings("#12AB34")), submitted) }
    }

    private fun captureCase(dark: Boolean) {
        val submitted = mutableListOf<AppearanceSettings>()
        render(dark, 390, 844, 1f, submitted)
        val current = AppearanceSettings()
        val standardLight = compose.onNodeWithTag("appearance-hue-default-light-swatch", useUnmergedTree = true)
        val standardDark = compose.onNodeWithTag("appearance-hue-default-dark-swatch", useUnmergedTree = true)
        standardLight.performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        standardDark.assertIsDisplayed().assertHasNoClickAction()
        assertReadable("Стандартный акцент · светлая и тёмная темы", 1f)
        assertSwatchPixel(standardLight, 390, resolveDalveterAppearanceScheme(current, false).primary.toArgb())
        assertSwatchPixel(standardDark, 390, resolveDalveterAppearanceScheme(current, true).primary.toArgb())
        val hue = hueControl()
        assertTarget(hue, 1f)
        hue.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "250°"))
        setHue(hue, 120f, "#4FD14F", 390, 1f)
        compose.onNodeWithTag("appearance-hue-default-light-swatch", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("appearance-hue-default-dark-swatch", useUnmergedTree = true).assertDoesNotExist()
        assertSpectrum(390)
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
        capture(if (dark) "redesign-appearance-hue-dark" else "redesign-appearance-hue-light", 390, 844)
    }

    private fun render(dark: Boolean, width: Int, height: Int, font: Float,
        submitted: MutableList<AppearanceSettings>) {
        val current = AppearanceSettings()
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        var actualWidth = 0
        var actualHeight = 0
        var composeDensity = 0f
        var composeFont = 0f
        var androidFont = 0f
        compose.setContent {
            val configuration = LocalConfiguration.current
            val density = LocalDensity.current
            SideEffect {
                actualWidth = configuration.screenWidthDp
                actualHeight = configuration.screenHeightDp
                composeDensity = density.density
                composeFont = density.fontScale
                androidFont = configuration.fontScale
            }
            DikoraAppearanceTheme(darkTheme = dark, appearance = current) {
                // Match the real Scaffold's background and LocalContentColor.
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground) {
                    AppearanceScreen(current = current,
                        previewScheme = { settings, isDark -> resolveDalveterAppearanceScheme(settings, isDark) },
                        onApply = { submitted += it }, onBack = {})
                }
            }
        }
        compose.runOnIdle {
            assertEquals(width, actualWidth)
            assertEquals(height, actualHeight)
            assertEquals(1f, composeDensity, 0f)
            assertEquals(font, composeFont, 0f)
            assertEquals(font, androidFont, 0f)
        }
    }

    private fun hueControl() = compose.onNodeWithTag("appearance-hue").performScrollTo()

    private fun setHue(hue: SemanticsNodeInteraction, degrees: Float, hex: String, width: Int, font: Float) {
        hue.performSemanticsAction(SemanticsActions.SetProgress) { action -> assertTrue(action(degrees)) }
        hue.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "${degrees.roundToInt()}°"))
        swatch(hex, width, font)
        compose.onNodeWithText("Оттенок для выбора: ${degrees.roundToInt()}°").assertIsDisplayed()
        hue.assertIsDisplayed()
    }

    private fun swatch(hex: String, width: Int, font: Float) {
        val swatch = compose.onNodeWithTag("appearance-hue-draft-swatch", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        assertReadable("Черновик акцента: $hex", font)
        val expected = (0xFF000000L or hex.removePrefix("#").toLong(16)).toInt()
        assertSwatchPixel(swatch, width, expected)
    }

    private fun assertTarget(hue: SemanticsNodeInteraction, font: Float) {
        hue.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val node = hue.fetchSemanticsNode()
        val density = node.layoutInfo.density
        assertEquals(font, density.fontScale, 0f)
        assertTrue(with(density) { node.touchBoundsInRoot.height.toDp() } >= 48.dp)
        assertTrue(with(density) { node.touchBoundsInRoot.width.toDp() } >= 48.dp)
    }

    private fun assertReadable(label: String, font: Float) {
        val node = compose.onNodeWithText(label, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals((full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals((full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action -> assertTrue(action(layouts)) }
        val layout = layouts.single()
        assertEquals(font, layout.layoutInput.density.fontScale, 0f)
        assertFalse(layout.multiParagraph.didExceedMaxLines)
        assertTrue(layout.multiParagraph.height <= layout.size.height + 1f)
        assertEquals(label.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        for (line in 0 until layout.lineCount) {
            assertFalse(layout.isLineEllipsized(line))
            assertTrue(layout.getLineLeft(line) >= -1f && layout.getLineRight(line) <= layout.size.width + 1f)
        }
    }

    private fun assertSpectrum(width: Int) {
        val spectrum = compose.onNodeWithTag("appearance-hue-spectrum", useUnmergedTree = true)
            .assertIsDisplayed().assertHasNoClickAction()
        val pixels = crop(spectrum, width)
        try {
            assertTrue(pixels.width >= width - 48)
            assertEquals(16, pixels.height)
            // Stops well away from the actual thumb at 120/180 degrees.
            for ((degrees, rgb) in listOf(60f to 0xFFD1D14F, 240f to 0xFF4F4FD1, 300f to 0xFFD14FD1)) {
                val x = ((pixels.width - 1) * degrees / 359f).roundToInt()
                assertTrue("Spectrum must paint the actual hue-selector colors",
                    near(pixels.getPixel(x, pixels.height / 2), rgb.toInt(), 8))
            }
        } finally { pixels.recycle() }
    }

    private fun assertSwatchPixel(node: SemanticsNodeInteraction, width: Int, expected: Int) {
        val bitmap = crop(node, width)
        try {
            assertEquals(32, bitmap.width)
            assertEquals(32, bitmap.height)
            assertTrue("Swatch must paint the actual selected color",
                near(bitmap.getPixel(16, 16), expected, 2))
        } finally { bitmap.recycle() }
    }

    private fun near(pixel: Int, expected: Int, tolerance: Int): Boolean =
        listOf(0, 8, 16, 24).all { shift ->
            abs(((pixel ushr shift) and 255) - ((expected ushr shift) and 255)) <= tolerance
        }

    /** Native attached-window crop, never PixelCopy/captureToImage or resizing. */
    private fun crop(target: SemanticsNodeInteraction, width: Int): Bitmap {
        compose.waitForIdle()
        val node = target.assertIsDisplayed().fetchSemanticsNode()
        val bounds = node.boundsInWindow
        assertTrue(listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
        assertTrue(abs(bounds.width - node.size.width) <= 1f && abs(bounds.height - node.size.height) <= 1f)
        return compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == width && view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val left = floor(bounds.left - origin[0]).toInt()
            val top = floor(bounds.top - origin[1]).toInt()
            val right = ceil(bounds.right - origin[0]).toInt()
            val bottom = ceil(bounds.bottom - origin[1]).toInt()
            val w = right - left
            val h = bottom - top
            assertTrue(w > 0 && h > 0 && left >= 0 && top >= 0 && right <= view.width && bottom <= view.height)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val values = IntArray(w * h)
                frame.getPixels(values, 0, w, left, top, w, h)
                Bitmap.createBitmap(values, w, h, Bitmap.Config.ARGB_8888)
            } finally { frame.recycle() }
        }
    }

    private fun capture(name: String, width: Int, height: Int) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == width && view.height == height)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val scheme = resolveDalveterAppearanceScheme(AppearanceSettings(), name.endsWith("-dark"))
                assertActualThemeCaptureRaster(bitmap, scheme.background.toArgb(), scheme.onBackground.toArgb())
                val colors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    colors.add(bitmap.getPixel(x, y))
                }
                check(colors.size >= 6)
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        val CAPTURE_NAMES = setOf("redesign-appearance-hue-light", "redesign-appearance-hue-dark",
            "redesign-appearance-hue-compact-light")
    }
}
