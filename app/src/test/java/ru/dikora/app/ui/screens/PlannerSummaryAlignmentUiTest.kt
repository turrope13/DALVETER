package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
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
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Direct renders of the actual summary components used by PlannerScreen, with synthetic counts.
 * No PlannerRepository, calendar, favorite, history, journal or place action is opened here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerSummaryAlignmentUiTest {
    @get:Rule val compose = createComposeRule()
    private var toggles = 0
    private var disclosureInset = 0f

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
    fun summaryUsesEqualMetricPairsAndExplicitDisclosureAtNormalFont() {
        open(390, 1f, dark = false, appearance = AppearanceSettings())
        compose.onNodeWithTag("planner-summary").assertWidthIsEqualTo(358.dp)
        assertCompleteText("Мои путешествия", 1f)
        compose.onNodeWithTag("planner-summary-badge", useUnmergedTree = true)
            .assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp).assert(hasClickAction().not())
        assertCompleteText(COLLAPSED, 1f)
        toggle("Подробнее", 1f)
        val boxes = METRICS.indices.map { index ->
            compose.onNodeWithTag("planner-summary-metric-$index", useUnmergedTree = true).getUnclippedBoundsInRoot()
        }
        boxes.chunked(2).forEach { (first, second) ->
            assertEquals((first.right - first.left).value, (second.right - second.left).value, 1f)
            assertEquals(first.top.value, second.top.value, 1f)
            assertEquals(first.bottom.value, second.bottom.value, 1f)
            assertTrue(first.right <= second.left)
        }
        assertTrue(boxes[0].bottom <= boxes[2].top)
        assertMetrics(1f)
        toggle("Свернуть", 1f)
        METRICS.indices.forEach { index -> compose.onNodeWithTag("planner-summary-metric-$index").assertDoesNotExist() }
        assertCompleteText(COLLAPSED, 1f)
        compose.runOnIdle { assertEquals(2, toggles) }
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun summaryKeepsFullLabelsStackedAtDoubleFontWithCompactAppearance() {
        open(320, 2f, dark = true, appearance = AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET,
            cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT,
            iconStyle = AppearanceIconStyle.ROUNDED))
        compose.onNodeWithTag("planner-summary").assertWidthIsEqualTo(288.dp)
        assertCompleteText("Мои путешествия", 2f)
        assertCompleteText(COLLAPSED, 2f)
        toggle("Подробнее", 2f)
        val boxes = METRICS.indices.map { index ->
            compose.onNodeWithTag("planner-summary-metric-$index", useUnmergedTree = true).getUnclippedBoundsInRoot()
        }
        assertTrue(boxes.zipWithNext().all { (first, second) -> first.bottom <= second.top })
        boxes.forEach { assertEquals(264f, (it.right - it.left).value, 1f) }
        assertMetrics(2f)
        assertCompleteText(UNCERTAINTY, 2f)
        toggle("Свернуть", 2f)
        METRICS.indices.forEach { index -> compose.onNodeWithTag("planner-summary-metric-$index").assertDoesNotExist() }
        assertCompleteText(COLLAPSED, 2f)
        compose.runOnIdle { assertEquals(2, toggles) }
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w844dp-h390dp-land-mdpi", fontScale = 1f)
    fun summaryLandscapeNormalCentersDisclosureAndMetrics() = verifyLandscape(1f)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w844dp-h390dp-land-mdpi", fontScale = 2f)
    fun summaryLandscapeDoubleFontCentersDisclosureAndMetrics() = verifyLandscape(2f)

    private fun verifyLandscape(font: Float) {
        open(844, font, dark = true, appearance = AppearanceSettings(basePalette = AppearanceBasePalette.TAIGA,
            cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT))
        compose.onNodeWithTag("planner-summary").assertWidthIsEqualTo(812.dp)
        toggle("Подробнее", font)
        val boxes = METRICS.indices.map { index ->
            compose.onNodeWithTag("planner-summary-metric-$index", useUnmergedTree = true).getUnclippedBoundsInRoot()
        }
        if (font >= 1.3f) {
            assertTrue(boxes.zipWithNext().all { (first, second) -> first.bottom <= second.top })
            boxes.forEach { assertEquals(788f, (it.right - it.left).value, 1f) }
        } else boxes.chunked(2).forEach { (first, second) ->
            assertEquals((first.right - first.left).value, (second.right - second.left).value, 1f)
            assertEquals(first.top.value, second.top.value, 1f)
            assertEquals(first.bottom.value, second.bottom.value, 1f)
        }
        assertMetrics(font)
        toggle("Свернуть", font)
        compose.runOnIdle { assertEquals(2, toggles) }
    }

    private fun open(width: Int, font: Float, dark: Boolean, appearance: AppearanceSettings) {
        disclosureInset = if (appearance.density == AppearanceDensity.COMPACT) 12f else 16f
        var actualWidth = 0
        var actualHeight = 0
        var actualFont = 0f
        var density = 0f
        var composeFont = 0f
        compose.setContent {
            val configuration = LocalConfiguration.current
            val display = LocalDensity.current
            SideEffect {
                actualWidth = configuration.screenWidthDp
                actualHeight = configuration.screenHeightDp
                actualFont = configuration.fontScale
                density = display.density
                composeFont = display.fontScale
            }
            DikoraAppearanceTheme(darkTheme = dark, appearance = appearance) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
                        var expanded by rememberSaveable { mutableStateOf(false) }
                        PlannerWorkspaceSummaryFrame(expanded, onToggle = { toggles++; expanded = !expanded }) {
                            if (expanded) {
                                PlannerWorkspaceSummaryMetrics(METRICS)
                                Text(UNCERTAINTY, style = MaterialTheme.typography.bodySmall)
                            } else Text(COLLAPSED, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("planner-summary").assertExists()
        compose.runOnIdle {
            assertEquals(width, actualWidth)
            assertEquals(if (width == 844) 390 else if (width == 390) 844 else 760, actualHeight)
            assertEquals(font, actualFont, 0f)
            assertEquals(1f, density, 0f)
            assertEquals(font, composeFont, 0f)
        }
    }

    private fun toggle(label: String, font: Float) {
        val action = compose.onNodeWithTag("planner-summary-toggle").performScrollTo().assertIsDisplayed()
            .assertIsEnabled().assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        val frame = compose.onNodeWithTag("planner-summary").getUnclippedBoundsInRoot()
        val button = action.getUnclippedBoundsInRoot()
        assertEquals("PLANNER_DISCLOSURE_SYMMETRY", (button.left - frame.left).value,
            (frame.right - button.right).value, 1f)
        assertEquals("PLANNER_DISCLOSURE_WIDTH", (frame.right - frame.left).value - 2f * disclosureInset,
            (button.right - button.left).value, 1f)
        assertCompleteText(label, font, hasAnyAncestor(hasTestTag("planner-summary-toggle")), "planner-summary-toggle")
        action.performTouchInput { click(center) }
    }

    private fun assertMetrics(font: Float) {
        METRICS.forEachIndexed { index, (label, value) ->
            val tag = hasTestTag("planner-summary-metric-$index")
            compose.onNode(tag, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
                .assertHeightIsAtLeast(88.dp).assert(hasClickAction().not())
            assertCompleteText(label, font, hasAnyAncestor(tag), "planner-summary-metric-$index")
            assertCompleteText(value, font, hasAnyAncestor(tag), "planner-summary-metric-$index")
        }
    }

    private fun assertCompleteText(text: String, font: Float, scope: SemanticsMatcher? = null, centerParentTag: String? = null) {
        val matcher = hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val node = compose.onNode(if (scope == null) matcher else matcher and scope, useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val result = layouts.single()
        assertEquals(text, result.layoutInput.text.text)
        assertEquals(font, result.layoutInput.density.fontScale, 0f)
        assertTrue(result.lineCount > 0)
        assertFalse(result.didOverflowHeight || (0 until result.lineCount).any(result::isLineEllipsized))
        assertFalse((0 until result.lineCount).any { line -> result.getLineRight(line) - result.getLineLeft(line) > result.size.width + 1f })
        assertEquals(text.length, result.getLineEnd(result.lineCount - 1, visibleEnd = true))
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals((full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals((full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
        if (centerParentTag != null) {
            val parent = compose.onNodeWithTag(centerParentTag, useUnmergedTree = true).getUnclippedBoundsInRoot()
            val expected = (parent.left.value + parent.right.value) / 2f
            for (line in 0 until result.lineCount) {
                val actual = full.left.value + (result.getLineLeft(line) + result.getLineRight(line)) /
                    (2f * result.layoutInput.density.density)
                assertEquals("PLANNER_GLOBAL_LINE_CENTER", expected, actual, 1.5f)
            }
        }
    }

    private companion object {
        const val COLLAPSED = "Планов: 3 · Текущие и ближайшие: 2"
        const val UNCERTAINTY = "Без места: 1 · прогресс подготовки неизвестен (GEAR или локальные отметки недоступны)"
        val METRICS = listOf("Всего планов" to "3", "Текущие и ближайшие" to "2", "Завершённые" to "1", "Подготовка" to "—")
    }
}
