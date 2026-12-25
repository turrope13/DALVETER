package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.AppearanceScreen
import ru.dikora.app.ui.screens.dalveterReadyAppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

/** Genuine native Compose frames of the production Appearance form using a synthetic confirmed
 * Pearl value and real palette/badge resolver. No app data, Preference writes, actual save,
 * network, map, personal data or stitched/mock images. Cancellation is tested, not a save. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterPremiumAppearanceCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val submissions = mutableListOf<AppearanceSettings>()
    private val current get() = dalveterReadyAppearanceSettings().toMap().getValue("pearl")

    @Test fun premiumGalleryHueAndPreviewLight() {
        render(false)
        node("appearance-ready-pearl").performScrollTo().assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("Жемчуг / Полночь").assertIsDisplayed()
        capture("redesign-appearance-premium-gallery-light")
        // Hue slider is the actual native production control; no keyboard input is required.
        node("appearance-hue").performScrollTo().assertIsEnabled().performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(210f)) }
        compose.onNodeWithTag("appearance-hue-draft-swatch", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Оттенок для выбора: 210°").assertIsDisplayed()
        compose.onNodeWithTag("appearance-hue-spectrum", useUnmergedTree = true).assertIsDisplayed()
        capture("redesign-appearance-premium-hue-light")

        choose("appearance-glass-CLEAR")
        node("appearance-glass-intensity").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(65f)) }
        choose("appearance-shape-ROUNDED")
        choose("appearance-density-COMPACT")
        choose("appearance-nav-accent-custom")
        node("appearance-nav-hex").performScrollTo().performTextReplacement("#168C85")
        choose("appearance-motion-REDUCED")
        node("appearance-badge-RELIEF").performScrollTo().assertIsSelected()
        // Explicit navigation-only jump clears focus; then naturally scroll back to the real
        // light preview. This is one actual viewport, not a composite of different positions.
        node("appearance-jump-to-save").performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("appearance-apply")).fetchSemanticsNodes().size == 1 }
        node("appearance-apply").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Светлая тема").performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        compose.onAllNodesWithText("Пример карточки").onFirst().assertIsDisplayed()
        compose.onAllNodesWithText("Значки главной").onFirst().assertIsDisplayed()
        compose.onAllNodesWithText("Навигация").onFirst().assertIsDisplayed()
        compose.onAllNodesWithText("Анимации: Меньше движения").onFirst().assertIsDisplayed()
        capture("redesign-appearance-premium-preview-light")
        compose.runOnIdle { assertTrue(submissions.isEmpty()) }
    }

    @Test fun premiumRecipesBadgeAndConfirmationDark() {
        render(true)
        // Scroll naturally to the later custom recipes from the base palette section;
        // this yields the actual lower gallery viewport, not an artificial gallery image.
        node("appearance-base-NEUTRAL").performScrollTo().assertIsDisplayed()
        node("appearance-ready-aurora").performScrollTo().assertIsDisplayed()
        node("appearance-ready-sunrise").performScrollTo().assertIsDisplayed()
        node("appearance-ready-aurora").assertIsDisplayed()
        node("appearance-ready-lake").assertIsDisplayed()
        capture("redesign-appearance-premium-recipes-dark")

        choose("appearance-ready-pearl")
        choose("appearance-pack-OUTLINE")
        node("appearance-glass-OFF").performScrollTo().assertIsDisplayed()
        node("appearance-badge-FLAT").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("appearance-badge-example-RELIEF-1", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        node("appearance-badge-FLAT").assertIsDisplayed()
        node("appearance-badge-RELIEF").assertIsDisplayed().assertIsSelected()
        for (style in AppearanceBadgeStyle.entries) for (index in 0..1) {
            compose.onNodeWithTag("appearance-badge-example-${style.name}-$index", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp).assertHasNoClickAction()
        }
        capture("redesign-appearance-premium-badges-dark")
        // Real editing and review. Deliberately do not confirm or save; cancel afterwards.
        node("appearance-hex").performScrollTo().performTextReplacement("#5F4BC8")
        choose("appearance-glass-CLEAR")
        node("appearance-glass-intensity").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(65f)) }
        choose("appearance-shape-NORMAL")
        choose("appearance-density-COMPACT")
        choose("appearance-nav-accent-custom")
        node("appearance-nav-hex").performScrollTo().performTextReplacement("#168C85")
        choose("appearance-motion-REDUCED")
        node("appearance-apply").performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        node("appearance-confirm").assertIsDisplayed().assertIsEnabled()
        val summary = listOf("Основа: Жемчужная основа", "Акцент: #5F4BC8", "Значки: Контурные", "Значки главной: Объёмные декоративные",
            "Стекло: Прозрачное стекло, 65%", "Карточки: Стандартные", "Плотность: Компактная",
            "Цвет навигации: #168C85", "Анимации: Меньше движения")
        summary.forEach { label ->
            compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag("appearance-confirm-body"))).performScrollTo().assertIsDisplayed()
        }
        compose.onNode(hasText(summary.first()) and hasAnyAncestor(hasTestTag("appearance-confirm-body"))).performScrollTo().assertIsDisplayed()
        node("appearance-confirm").assertIsDisplayed(); node("appearance-cancel-confirm").assertIsDisplayed()
        capture("redesign-appearance-premium-confirm-dark")
        node("appearance-cancel-confirm").performTouchInput { click(center) }
        node("appearance-confirm").assertDoesNotExist()
        compose.runOnIdle { assertTrue(submissions.isEmpty()) }
    }

    private fun render(dark: Boolean) {
        val config = compose.activity.resources.configuration
        assertEquals(390, config.screenWidthDp)
        assertEquals(844, config.screenHeightDp)
        assertEquals(1f, config.fontScale, 0f)
        assertEquals(listOf("pearl", "forest", "taiga", "marble", "wood", "aurora", "lake", "sunrise", "graphite", "violet"),
            dalveterReadyAppearanceSettings().map { it.first })
        assertEquals(AppearanceBasePalette.PEARL, current.basePalette)
        assertEquals(AppearanceBadgeStyle.RELIEF, current.badgeStyle)
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        compose.setContent {
            DikoraAppearanceTheme(dark, current) {
                // The actual root Scaffold supplies both the opaque background and
                // LocalContentColor. Direct component evidence must supply the same pair.
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground) {
                    AppearanceScreen(current = current, previewScheme = ::resolveDalveterAppearanceScheme,
                        onApply = { submissions.add(it) }, onBack = {})
                }
            }
        }
        node("dalveter-appearance").assertIsDisplayed()
    }

    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun choose(tag: String) { node(tag).performScrollTo().assertIsEnabled().performTouchInput { click(center) }.assertIsSelected() }

    private fun capture(name: String) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        val isConfirmation = name == "redesign-appearance-premium-confirm-dark"
        // Separate native dialog window: actual title and both actual buttons must
        // be readable in that window before its layer is eligible for evidence.
        val dialogLabels = if (isConfirmation) listOf(
            compose.onNodeWithText("Применить оформление?").assertIsDisplayed().fetchSemanticsNode().boundsInWindow,
            node("appearance-confirm").assertIsDisplayed().assertIsEnabled().fetchSemanticsNode().boundsInWindow,
            node("appearance-cancel-confirm").assertIsDisplayed().assertIsEnabled().fetchSemanticsNode().boundsInWindow,
        ) else emptyList()
        compose.runOnIdle {
            assertTrue("No paid, persisted or real save action", submissions.isEmpty())
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 390 && view.height == 844)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val scheme = resolveDalveterAppearanceScheme(current, name.endsWith("-dark"))
                // The same dark host is already raster-proved at recipes/badges before
                // confirmation. Do not prescribe unscripted platform dialog scrim pixels.
                assertActualThemeCaptureRaster(bitmap, scheme.background.toArgb(), scheme.onBackground.toArgb(),
                    checkGutters = !isConfirmation)
                if (isConfirmation) captureActualConfirmationWindow(bitmap, view, dialogLabels, scheme)
                val sampledColors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    sampledColors.add(bitmap.getPixel(x, y))
                }
                check(sampledColors.size >= 6) { "Capture has insufficient pixel variation" }
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }

    /** Native Activity.decorView.draw does not contain a Compose Dialog's separate
     * Android window. Capture that actual showing, attached decor layer and place
     * it at its own measured screen offset; use platform window dim attributes.
     * Never fabricate a center position or draw a mock dialog. If the native host
     * cannot supply actual geometry/content, fail before creating this PNG. */
    private fun captureActualConfirmationWindow(frame: Bitmap, parent: View,
        labels: List<androidx.compose.ui.geometry.Rect>, scheme: ColorScheme) {
        check(labels.size == 3)
        val dialog = requireNotNull(ShadowDialog.getLatestDialog()) { "Actual confirmation dialog missing" }
        check(dialog.isShowing) { "Latest dialog is not showing" }
        val window = requireNotNull(dialog.window) { "Actual confirmation window missing" }
        val decor = window.decorView
        check(decor !== parent && decor.isAttachedToWindow && decor.visibility == View.VISIBLE &&
            decor.width > 0 && decor.height > 0 && decor.context.applicationContext === parent.context.applicationContext) {
            "Actual attached confirmation decor missing"
        }
        val parentScreen = IntArray(2)
        val dialogScreen = IntArray(2)
        val dialogWindow = IntArray(2)
        parent.getLocationOnScreen(parentScreen)
        decor.getLocationOnScreen(dialogScreen)
        decor.getLocationInWindow(dialogWindow)
        val x = dialogScreen[0] - parentScreen[0]
        val y = dialogScreen[1] - parentScreen[1]
        check(x >= 0 && y >= 0 && x + decor.width <= frame.width && y + decor.height <= frame.height) {
            "Actual dialog window is outside the capture frame"
        }
        val attributes = window.attributes
        // A narrow window with center gravity must actually report a centered
        // horizontal screen position; an erroneous (0,0) shadow cannot be used.
        val horizontal = attributes.gravity and Gravity.HORIZONTAL_GRAVITY_MASK
        if (horizontal == Gravity.CENTER_HORIZONTAL && decor.width < frame.width) {
            check(kotlin.math.abs(2 * x + decor.width - frame.width) <= 4) {
                "Actual centered dialog offset is not established"
            }
        }
        val vertical = attributes.gravity and Gravity.VERTICAL_GRAVITY_MASK
        if (vertical == Gravity.CENTER_VERTICAL && decor.height < frame.height) {
            // Actual system visible frame can exclude bars; tolerate those insets,
            // but reject an unpositioned shorter centered dialog at y=0.
            val visible = Rect()
            parent.getWindowVisibleDisplayFrame(visible)
            check(visible.height() > 0)
            val expectedCenter = visible.centerY() - parentScreen[1]
            check(kotlin.math.abs(2 * y + decor.height - 2 * expectedCenter) <= 48) {
                "Actual centered dialog vertical offset is not established"
            }
        }
        val crops = labels.map { bounds ->
            check(listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
            Rect(kotlin.math.floor(bounds.left - dialogWindow[0]).toInt(),
                kotlin.math.floor(bounds.top - dialogWindow[1]).toInt(),
                kotlin.math.ceil(bounds.right - dialogWindow[0]).toInt(),
                kotlin.math.ceil(bounds.bottom - dialogWindow[1]).toInt()).also { box ->
                check(box.left >= 0 && box.top >= 0 && box.right <= decor.width && box.bottom <= decor.height &&
                    box.width() > 0 && box.height() > 0) { "Actual dialog label is not inside dialog decor" }
            }
        }
        val layer = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        try {
            decor.draw(Canvas(layer))
            assertNativeDialogLabel(layer, crops[0], scheme.onSurface.toArgb())
            assertNativeDialogLabel(layer, crops[1], scheme.primary.toArgb())
            assertNativeDialogLabel(layer, crops[2], scheme.primary.toArgb())
            // Compare actual title-layer pixels with the corresponding final frame,
            // not just the parent screenshot or a merely showing semantic dialog.
            val title = crops[0]
            val count = title.width() * title.height()
            val nativeTitle = IntArray(count)
            val beforeTitle = IntArray(count)
            layer.getPixels(nativeTitle, 0, title.width(), title.left, title.top, title.width(), title.height())
            frame.getPixels(beforeTitle, 0, title.width(), x + title.left, y + title.top, title.width(), title.height())
            // Actual platform dim attribute and actual native decor layer only.
            val canvas = Canvas(frame)
            if (attributes.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
                val amount = attributes.dimAmount
                check(amount.isFinite() && amount in 0f..1f) { "Invalid actual dialog dim amount" }
                canvas.drawColor(android.graphics.Color.argb(kotlin.math.round(amount * 255f).toInt(), 0, 0, 0))
            }
            canvas.drawBitmap(layer, x.toFloat(), y.toFloat(), null)
            val afterTitle = IntArray(count)
            frame.getPixels(afterTitle, 0, title.width(), x + title.left, y + title.top, title.width(), title.height())
            val contributing = nativeTitle.indices.count { i -> android.graphics.Color.alpha(nativeTitle[i]) == 255 &&
                afterTitle[i] == nativeTitle[i] && afterTitle[i] != beforeTitle[i] }
            check(contributing >= 10) { "Actual native dialog title layer did not contribute to final capture" }
        } finally {
            layer.recycle()
        }
    }

    /** Require actual native title/action glyph pixels and an opaque observed
     * backdrop in each semantic label crop. This tests dialog content, not an
     * unrelated parent preview or an undrawn transparent dialog window. */
    private fun assertNativeDialogLabel(layer: Bitmap, bounds: Rect, expectedForeground: Int) {
        val pixels = IntArray(bounds.width() * bounds.height())
        layer.getPixels(pixels, 0, bounds.width(), bounds.left, bounds.top, bounds.width(), bounds.height())
        fun distance(pixel: Int): Int = kotlin.math.abs(android.graphics.Color.red(pixel) - android.graphics.Color.red(expectedForeground)) +
            kotlin.math.abs(android.graphics.Color.green(pixel) - android.graphics.Color.green(expectedForeground)) +
            kotlin.math.abs(android.graphics.Color.blue(pixel) - android.graphics.Color.blue(expectedForeground))
        val backdrop = pixels.asSequence().filter { android.graphics.Color.alpha(it) == 255 && distance(it) > 3 }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }
        assertTrue("Actual native dialog label backdrop missing", backdrop != null && backdrop.value >= 10)
        assertActualThemeCaptureRaster(layer, requireNotNull(backdrop).key, expectedForeground,
            checkGutters = false, foregroundBounds = bounds)
    }

    private companion object {
        val CAPTURE_NAMES = setOf("redesign-appearance-premium-gallery-light", "redesign-appearance-premium-hue-light",
            "redesign-appearance-premium-preview-light", "redesign-appearance-premium-recipes-dark",
            "redesign-appearance-premium-badges-dark", "redesign-appearance-premium-confirm-dark")
    }
}

/** Test-only native raster witness shared by the direct Appearance/Center captures.
 * The app content's side gutters are outside its padded cards, so they must be
 * the exact resolved opaque root backdrop. A modal may dim this backdrop; its
 * same host is validated before opening it. Require actual solid foreground
 * glyph pixels, plus contrast against the proved background (or expected
 * pre-dialog backdrop for the modal). No image synthesis or pixel replacement. */
internal fun assertActualThemeCaptureRaster(
    bitmap: Bitmap,
    expectedBackground: Int,
    expectedForeground: Int,
    checkGutters: Boolean = true,
    foregroundBounds: Rect? = null,
) {
    fun distance(a: Int, b: Int): Int = kotlin.math.abs(android.graphics.Color.red(a) - android.graphics.Color.red(b)) +
        kotlin.math.abs(android.graphics.Color.green(a) - android.graphics.Color.green(b)) +
        kotlin.math.abs(android.graphics.Color.blue(a) - android.graphics.Color.blue(b))
    fun match(pixel: Int, expected: Int): Boolean = android.graphics.Color.alpha(pixel) == 255 && distance(pixel, expected) <= 3
    fun luminance(pixel: Int): Double {
        fun linear(component: Int): Double {
            val channel = component / 255.0
            return if (channel <= 0.04045) channel / 12.92 else Math.pow((channel + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linear(android.graphics.Color.red(pixel)) + 0.7152 * linear(android.graphics.Color.green(pixel)) +
            0.0722 * linear(android.graphics.Color.blue(pixel))
    }
    var backgroundSample = expectedBackground
    if (checkGutters) {
        val samples = listOf(4, 8, bitmap.width - 5, bitmap.width - 9).flatMap { x ->
            (60 until bitmap.height - 60 step 20).map { y -> bitmap.getPixel(x, y) }
        }
        val matching = samples.filter { match(it, expectedBackground) }
        assertTrue("Actual opaque theme background must occupy the side gutters (${matching.size}/${samples.size})",
            samples.isNotEmpty() && matching.size * 100 >= samples.size * 90)
        backgroundSample = matching.first()
    }
    val bounds = foregroundBounds ?: Rect(0, 0, bitmap.width, bitmap.height)
    assertTrue("Raster foreground witness must be within capture", bounds.left >= 0 && bounds.top >= 0 &&
        bounds.right <= bitmap.width && bounds.bottom <= bitmap.height && bounds.width() > 0 && bounds.height() > 0)
    val pixels = IntArray(bounds.width() * bounds.height())
    bitmap.getPixels(pixels, 0, bounds.width(), bounds.left, bounds.top, bounds.width(), bounds.height())
    var foregroundCount = 0
    var foregroundSample = expectedForeground
    pixels.forEach { pixel ->
        if (match(pixel, expectedForeground)) {
            if (foregroundCount == 0) foregroundSample = pixel
            foregroundCount++
        }
    }
    assertTrue("Actual rendered theme foreground pixels missing", foregroundCount >= 10)
    val a = luminance(backgroundSample)
    val b = luminance(foregroundSample)
    assertTrue("Actual themed foreground/background contrast below 4.5:1", (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05) >= 4.5)
}
