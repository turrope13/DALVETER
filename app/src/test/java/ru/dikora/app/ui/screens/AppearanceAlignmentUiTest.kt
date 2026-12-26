package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

/** Presentation only: existing draft and cancel controls, no persistence or app services. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi",
    application = Application::class, fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceAlignmentUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun portrait390KeepsSwatchesAndCenteredActionsAligned() = verify(390, 844, 1f, 1)

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun portrait320DoubleFontKeepsSwatchesAndCenteredActionsAligned() = verify(320, 760, 2f, 1)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w844dp-h390dp-land-mdpi", fontScale = 1f)
    fun landscapePairsHaveEqualSwatchGeometry() = verify(844, 390, 1f, 2)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w844dp-h390dp-land-mdpi", fontScale = 2f)
    fun landscapeDoubleFontKeepsOneColumnAndCenteredActions() = verify(844, 390, 2f, 1)

    private data class Geometry(val marker: String, val expected: Float, val actual: Float, val tolerance: Float)
    private val measures = mutableListOf<Geometry>()

    private fun measure(marker: String, expected: Float, actual: Float, tolerance: Float) {
        assertTrue(expected.isFinite() && actual.isFinite() && kotlin.math.abs(expected) <= 10000f && kotlin.math.abs(actual) <= 10000f)
        measures += Geometry(marker, expected, actual, tolerance)
    }

    private val swatches = listOf(
        Triple("default", "Стандартный акцент", null),
        Triple("ocean", "Океан", "#246BD6"),
        Triple("emerald", "Изумруд", "#13845A"),
        Triple("copper", "Медь", "#B65C20"),
        Triple("rose", "Роза", "#B83C87"),
        Triple("slate", "Сланец", "#526684")
    )

    private fun verify(width: Int, height: Int, font: Float, columns: Int) {
        val submissions = mutableListOf<AppearanceSettings>()
        var actualWidth = 0
        var actualHeight = 0
        var androidFont = 0f
        var composeFont = 0f
        var composeDensity = 0f
        compose.setContent {
            val configuration = LocalContext.current.resources.configuration
            val density = LocalDensity.current
            SideEffect {
                actualWidth = configuration.screenWidthDp
                actualHeight = configuration.screenHeightDp
                androidFont = configuration.fontScale
                composeFont = density.fontScale
                composeDensity = density.density
            }
            DikoraAppearanceTheme(false, AppearanceSettings()) {
                AppearanceScreen(current = AppearanceSettings(), previewScheme = ::resolveDalveterAppearanceScheme,
                    onApply = { submissions.add(it) }, onBack = {})
            }
        }
        compose.runOnIdle {
            assertEquals(width, actualWidth)
            assertEquals(height, actualHeight)
            assertEquals(font, androidFont, 0f)
            assertEquals(font, composeFont, 0f)
            assertEquals(1f, composeDensity, 0f)
        }

        val leftEdges = mutableListOf<Float>()
        val rightEdges = mutableListOf<Float>()
        swatches.chunked(columns).forEach { group ->
            val first = node("appearance-accent-" + group.first().first)
                .performScrollTo().assertIsDisplayed()
            val last = node("appearance-accent-" + group.last().first)
                .performScrollTo().assertIsDisplayed()
            first.assertIsDisplayed()
            val firstBounds = first.getUnclippedBoundsInRoot()
            val lastBounds = last.getUnclippedBoundsInRoot()
            leftEdges += firstBounds.left.value
            rightEdges += lastBounds.right.value
            if (columns == 2) {
                assertTrue("Actual paired branch", lastBounds.left > firstBounds.left && lastBounds.left >= firstBounds.right - 1.dp)
                measure("APPEARANCE_SWATCH_PAIR_TOP", firstBounds.top.value, lastBounds.top.value, 1f)
                measure("APPEARANCE_SWATCH_PAIR_BOTTOM", firstBounds.bottom.value, lastBounds.bottom.value, 1f)
                measure("APPEARANCE_SWATCH_PAIR_WIDTH", (firstBounds.right - firstBounds.left).value,
                    (lastBounds.right - lastBounds.left).value, 1f)
                measure("APPEARANCE_SWATCH_PAIR_GAP", 8f, (lastBounds.left - firstBounds.right).value, 1f)
            }
            group.forEach { (key, label, hex) ->
                val tag = "appearance-accent-$key"
                val target = node(tag).assertIsDisplayed().assertHasClickAction()
                    .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                assertUnclipped(target)
                assertLabel(tag, label, false)
                hex?.let { assertLabel(tag, it, false) }
            }
        }
        assertTrue("APPEARANCE_SWATCH_LEFT_COLUMN", leftEdges.all { kotlin.math.abs(it - leftEdges.first()) <= 1f })
        assertTrue("APPEARANCE_SWATCH_RIGHT_COLUMN", rightEdges.all { kotlin.math.abs(it - rightEdges.first()) <= 1f })

        node("appearance-accent-ocean").performScrollTo().performTouchInput { click(center) }.assertIsSelected()
        assertAction("appearance-reset", "Сбросить выбор к стандартному")
        assertAction("appearance-apply", "Сохранить оформление")
        compose.runOnIdle { assertTrue("Draft selection and scrolling must not submit", submissions.isEmpty()) }
        assertTrue(measures.isNotEmpty())
        println("APPEARANCE_ALIGNMENT_CONTROLS_OK width=$width height=$height font=$font columns=$columns")
        val firstMismatch = measures.firstOrNull { kotlin.math.abs(it.expected-it.actual) > it.tolerance }
        if (firstMismatch != null) {
            val m = firstMismatch
            fail("APPEARANCE_ALIGNMENT_MEASURED width=$width height=$height font=$font columns=$columns marker=${m.marker} expected=${m.expected} actual=${m.actual} tolerance=${m.tolerance}")
        }
        println("APPEARANCE_ALIGNMENT_OK width=$width height=$height font=$font columns=$columns")
    }

    private fun assertAction(tag: String, label: String) {
        val target = node(tag).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        assertUnclipped(target)
        assertLabel(tag, label, true)
    }

    private fun assertLabel(tag: String, label: String, centerText: Boolean) {
        val target = compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag(tag)) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        target.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val text = layouts.single()
        assertEquals(label, text.layoutInput.text.text)
        assertTrue(text.lineCount > 0)
        assertFalse(text.didOverflowHeight || text.multiParagraph.didExceedMaxLines)
        assertFalse((0 until text.lineCount).any(text::isLineEllipsized))
        assertEquals(label.length, text.getLineEnd(text.lineCount - 1, visibleEnd = true))
        assertTrue(text.multiParagraph.width <= text.layoutInput.constraints.maxWidth)
        for (line in 0 until text.lineCount) {
            assertTrue(text.getLineLeft(line) >= -1f && text.getLineRight(line) <= text.size.width + 1f)
            if (centerText) {
                measure("APPEARANCE_ACTION_LINE_CENTER", text.size.width / 2f,
                    (text.getLineLeft(line) + text.getLineRight(line)) / 2f, 2f)
            }
        }
        if (centerText) {
            val action = node(tag).getBoundsInRoot()
            val labelBounds = target.getBoundsInRoot()
            measure("APPEARANCE_ACTION_LABEL_CENTER",
                (action.left.value + action.right.value) / 2f,
                (labelBounds.left.value + labelBounds.right.value) / 2f, 1f)
        }
    }

    private fun assertUnclipped(target: SemanticsNodeInteraction) {
        val visible = target.getBoundsInRoot()
        val full = target.getUnclippedBoundsInRoot()
        assertEquals((full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals((full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }

    private fun node(tag: String) = compose.onNodeWithTag(tag)
}
