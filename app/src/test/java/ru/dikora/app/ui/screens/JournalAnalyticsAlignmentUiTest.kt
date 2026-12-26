package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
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

/** Actual JournalAnalyticsCard under native layout, with synthetic slot text and local callback counters.
 * No JournalRepository, calendar, history, travel record, navigation or user-data operation is invoked. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JournalAnalyticsAlignmentUiTest {
    @get:Rule val compose = createComposeRule()
    private var earlier = 0
    private var later = 0

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
    fun analyticsCardHeadingsAndFullWidthSlotsAtDefaultFont() {
        open(390, 1f, dark = false, appearance = AppearanceSettings())
        verifyCards(358, 1f)
        verifyActions(1f)
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun longHeadingsAndStatusDisclaimersRemainCompleteAtDoubleFont() {
        open(320, 2f, dark = true, appearance = AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET,
            cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT,
            iconStyle = AppearanceIconStyle.ROUNDED))
        verifyCards(288, 2f)
        verifyActions(2f)
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w844dp-h390dp-land-mdpi", fontScale = 1f)
    fun analyticsLandscapeNormalCentersHeadings() = verifyLandscape(1f)

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w844dp-h390dp-land-mdpi", fontScale = 2f)
    fun analyticsLandscapeDoubleFontCentersHeadings() = verifyLandscape(2f)

    private fun verifyLandscape(font: Float) {
        open(844, font, dark = true, appearance = AppearanceSettings(basePalette = AppearanceBasePalette.TAIGA,
            cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT))
        verifyCards(812, font)
        verifyActions(font)
    }

    private fun open(width: Int, font: Float, dark: Boolean, appearance: AppearanceSettings) {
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
                    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        JournalAnalyticsCard(FIRST_TITLE, Modifier.testTag("journal-analytics-card-fixture-first")) {
                            Text("Всего записей: 3", style = MaterialTheme.typography.titleMedium)
                            Text(WARNING, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        JournalAnalyticsCard(LONG_TITLE, Modifier.testTag("journal-analytics-card-fixture-second")) {
                            Text(CAVEAT, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            JournalAnalyticsComparisonButton("Раньше", enabled = true, onClick = { earlier++ })
                            JournalAnalyticsComparisonButton("Позже", enabled = true, onClick = { later++ })
                        }
                    }
                }
            }
        }
        compose.onNodeWithText(FIRST_TITLE).assertExists()
        compose.runOnIdle {
            assertEquals(width, actualWidth)
            assertEquals(if (width == 844) 390 else if (width == 390) 844 else 760, actualHeight)
            assertEquals(font, actualFont, 0f)
            assertEquals(1f, density, 0f)
            assertEquals(font, composeFont, 0f)
        }
    }

    private fun verifyCards(width: Int, font: Float) {
        val first = compose.onNodeWithTag("journal-analytics-card-fixture-first", useUnmergedTree = true)
        val second = compose.onNodeWithTag("journal-analytics-card-fixture-second", useUnmergedTree = true)
        listOf(first, second).forEach { box -> box.assertWidthIsEqualTo(width.dp) }
        val firstBounds = first.getUnclippedBoundsInRoot()
        val secondBounds = second.getUnclippedBoundsInRoot()
        assertEquals(firstBounds.left.value, secondBounds.left.value, 1f)
        assertTrue(firstBounds.bottom <= secondBounds.top)
        val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        compose.onAllNodes(heading, useUnmergedTree = true).assertCountEquals(2)
        listOf(FIRST_TITLE, LONG_TITLE).forEach { text ->
            compose.onNode(heading and hasText(text), useUnmergedTree = true)
                .performScrollTo().assertIsDisplayed().assert(hasClickAction().not())
            assertCompleteText(text, font, if (text == FIRST_TITLE) "journal-analytics-card-fixture-first" else "journal-analytics-card-fixture-second")
        }
        assertCompleteText("Всего записей: 3", font)
        assertCompleteText(WARNING, font)
        assertCompleteText(CAVEAT, font)
    }

    private fun verifyActions(font: Float) {
        compose.onAllNodes(hasClickAction(), useUnmergedTree = true).assertCountEquals(2)
        listOf("Раньше", "Позже").forEach { text ->
            assertCompleteText(text, font)
            val action = compose.onNode(hasText(text) and hasClickAction()).performScrollTo().assertIsDisplayed()
            action.assertIsEnabled()
            action.assertHeightIsAtLeast(48.dp)
            action.assertWidthIsAtLeast(48.dp)
            val node = action.fetchSemanticsNode()
            assertTrue("Actual comparison touch height must be at least 48dp",
                with(node.layoutInfo.density) { node.touchBoundsInRoot.height.toDp() } >= 48.dp)
            assertTrue("Actual comparison touch width must be at least 48dp",
                with(node.layoutInfo.density) { node.touchBoundsInRoot.width.toDp() } >= 48.dp)
            action.performTouchInput { click(center) }
        }
        compose.runOnIdle { assertEquals(1, earlier); assertEquals(1, later) }
    }

    private fun assertCompleteText(text: String, font: Float, centerParentTag: String? = null) {
        val node = compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true).performScrollTo().assertIsDisplayed()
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
                assertEquals("JOURNAL_GLOBAL_LINE_CENTER", expected, actual, 1.5f)
            }
        }
    }

    private companion object {
        const val FIRST_TITLE = "Выезды"
        const val LONG_TITLE = "Сравнение годовой и сезонной активности"
        const val WARNING = "Неоднозначные записи исключены из статистики, в том числе конфликты за пределами выбранного периода. Итоги могут быть неполными."
        const val CAVEAT = "0 — нет сохранённых записей в доступном диапазоне; — нет истории. Не показатель фактического числа поездок."
    }
}
