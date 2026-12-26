package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DarkColors
import ru.dikora.app.ui.theme.LightColors
import ru.dikora.app.ui.theme.VioletDarkColors
import ru.dikora.app.ui.theme.VioletLightColors
import ru.dikora.app.ui.theme.appearanceColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceGlassModePreviewUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun glassSamplesRenderDifferentOpaqueFinishesWithoutExtraActions() {
        val submissions = mutableListOf<AppearanceSettings>()
        render(390, 1f, submissions)
        val images = AppearanceGlassMode.entries.map { mode ->
            choice(mode).performScrollTo().assertHasClickAction().assertHeightIsAtLeast(48.dp)
            val sample = compose.onNodeWithTag("appearance-glass-sample-" + mode.name, useUnmergedTree = true)
            sample.assertIsDisplayed().assertHasNoClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(36.dp)
            bitmap(sample)
        }
        // Compare only the opaque middle of the two unselected samples. The parent
        // selection fill and corners cannot make these samples appear different.
        val frost = images[1]
        val clear = images[2]
        assertTrue("Matte and clear samples must render distinctly",
            (frost.width / 3 until frost.width * 2 / 3).any { x ->
                (frost.height / 4 until frost.height / 3).any { y -> frost.getPixel(x, y) != clear.getPixel(x, y) }
            })
        images.forEach(Bitmap::recycle)
        compose.runOnIdle { assertTrue(submissions.isEmpty()) }
    }

    @Test
    @Config(qualifiers = "ru-rRU-w320dp-h700dp-mdpi", fontScale = 2f)
    fun doubleFontGlassChoicesRemainReachableAndPreviewNeverPersistsDraft() {
        val submissions = mutableListOf<AppearanceSettings>()
        render(320, 2f, submissions)
        for ((mode, label) in listOf(
                AppearanceGlassMode.OFF to "Без стекла",
                AppearanceGlassMode.FROST to "Матовое стекло",
                AppearanceGlassMode.CLEAR to "Прозрачное стекло")) {
            choice(mode).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            val layout = mutableListOf<TextLayoutResult>()
            // The same mode name may also appear twice in the light/dark palette
            // previews. The actual choice text must be uniquely identified within its row.
            val matcher = hasText(label) and hasAnyAncestor(hasTestTag("appearance-glass-" + mode.name)) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
            compose.onAllNodes(matcher, useUnmergedTree = true).assertCountEquals(1)
            val actualLabel = compose.onNode(matcher, useUnmergedTree = true).assertIsDisplayed()
            actualLabel.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layout)) }
            val result = layout.single()
            assertEquals(2f, result.layoutInput.density.fontScale, 0f)
            val lastEnd = result.getLineEnd(result.lineCount - 1, visibleEnd = true)
            val ellipsized = (0 until result.lineCount).any(result::isLineEllipsized)
            val b = actualLabel.fetchSemanticsNode().boundsInWindow
            val diag = "DV_APPEARANCE_LAYOUT widthPx=${result.size.width} heightPx=${result.size.height} " +
                "paragraphWidthPx=${result.multiParagraph.width} paragraphHeightPx=${result.multiParagraph.height} " +
                "overflowWidth=${result.didOverflowWidth} overflowHeight=${result.didOverflowHeight} " +
                "lines=${result.lineCount} lastEnd=$lastEnd expectedEnd=${label.length} ellipsized=$ellipsized " +
                "leftPx=${b.left} rightPx=${b.right} bottomPx=${b.bottom}"
            assertTrue(diag, !result.didOverflowHeight && !result.multiParagraph.didExceedMaxLines && !ellipsized && lastEnd == label.length)
            val full = actualLabel.getUnclippedBoundsInRoot()
            val visible = actualLabel.getBoundsInRoot()
            assertTrue("Choice label must be fully visible",
                abs((full.right-full.left).value-(visible.right-visible.left).value) <= 1f &&
                abs((full.bottom-full.top).value-(visible.bottom-visible.top).value) <= 1f)
        }
        choice(AppearanceGlassMode.FROST).performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).performClick().assertIsSelected()
        choice(AppearanceGlassMode.CLEAR).performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).performClick().assertIsSelected()
        compose.onNodeWithTag("appearance-glass-sample-CLEAR", useUnmergedTree = true)
            .assertIsDisplayed().assertHasNoClickAction()
        choice(AppearanceGlassMode.OFF).performScrollTo().assertHeightIsAtLeast(48.dp)
            .performClick().assertIsSelected()
        compose.runOnIdle { assertTrue(submissions.isEmpty()) }
    }

    private fun choice(mode: AppearanceGlassMode) = compose.onNodeWithTag("appearance-glass-" + mode.name)

    private fun render(width: Int, font: Float, submissions: MutableList<AppearanceSettings>) {
        val current = AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET, glassIntensity = 100)
        var actualWidth = 0
        var androidFont = 0f
        var density = 0f
        var composeFont = 0f
        compose.setContent {
            val configuration = LocalConfiguration.current
            val metrics = LocalDensity.current
            SideEffect {
                actualWidth = configuration.screenWidthDp
                androidFont = configuration.fontScale
                density = metrics.density
                composeFont = metrics.fontScale
            }
            DikoraAppearanceTheme(darkTheme = true, appearance = current) {
                    Box(Modifier.size(width.dp, 700.dp)) {
                        AppearanceScreen(current = current,
                            previewScheme = { settings, dark ->
                                val base = if (settings.basePalette == AppearanceBasePalette.VIOLET) {
                                    if (dark) VioletDarkColors else VioletLightColors
                                } else if (dark) DarkColors else LightColors
                                appearanceColorScheme(base, settings.accentHex, dark)
                            },
                            onApply = { submissions.add(it) }, onBack = {})
                    }
                }
        }
        compose.runOnIdle {
            assertEquals(width, actualWidth)
            assertEquals(font, androidFont, 0f)
            assertEquals(1f, density, 0f)
            assertEquals(font, composeFont, 0f)
        }
    }

    private fun bitmap(sample: SemanticsNodeInteraction): Bitmap {
        val node = sample.assertIsDisplayed().fetchSemanticsNode()
        val bounds = node.boundsInWindow
        assertTrue(listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
        assertTrue(abs(bounds.width - node.size.width) <= 1f && abs(bounds.height - node.size.height) <= 1f)
        return compose.runOnUiThread {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 390 && view.height > 0 &&
                view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val rect = Rect(floor(bounds.left - origin[0]).toInt(), floor(bounds.top - origin[1]).toInt(),
                ceil(bounds.right - origin[0]).toInt(), ceil(bounds.bottom - origin[1]).toInt())
            assertTrue(rect.left >= 0 && rect.top >= 0 && rect.right <= view.width && rect.bottom <= view.height)
            assertTrue(rect.width() in 48..49 && rect.height() in 36..37)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val pixels = IntArray(rect.width() * rect.height())
                frame.getPixels(pixels, 0, rect.width(), rect.left, rect.top, rect.width(), rect.height())
                Bitmap.createBitmap(pixels, rect.width(), rect.height(), Bitmap.Config.ARGB_8888)
            } finally { frame.recycle() }
        }
    }
}
