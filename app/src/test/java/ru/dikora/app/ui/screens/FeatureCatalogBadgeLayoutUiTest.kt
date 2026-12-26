package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.runtime.SideEffect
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
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Actual catalogue, no repositories or system actions: disposable callbacks only. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw390dp-w390dp-h760dp-port-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeatureCatalogBadgeLayoutUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun historyBadgeDoesNotSplitOnNormalPhone() = verify(390, 1f, dark = false)

    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-port-mdpi", fontScale = 2f)
    @Test fun allLongBadgesRemainCompleteAtDoubleFont() = verify(320, 2f, dark = true)

    private fun verify(width: Int, font: Float, dark: Boolean) {
        var widthDp = 0
        var actualFont = 0f
        var journalOpened = 0
        var otherOpened = 0
        var back = 0
        compose.setContent {
            val configuration = LocalConfiguration.current
            val density = LocalDensity.current
            SideEffect { widthDp = configuration.screenWidthDp; actualFont = density.fontScale }
            DikoraAppearanceTheme(darkTheme = dark, appearance = AppearanceSettings(
                basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL)) {
                FeatureCatalogScreen(onBack = { back++ }, onOpenGear = { otherOpened++ },
                    onOpenPlanner = { otherOpened++ }, onOpenKnowledge = { otherOpened++ },
                    onOpenSafety = { otherOpened++ }, onOpenJournal = { journalOpened++ },
                    onOpenFieldMode = { otherOpened++ }, onOpenAi = { otherOpened++ },
                    onOpenSearch = { otherOpened++ }, onSearchPersonalData = { otherOpened++ })
            }
        }
        compose.runOnIdle {
            assertEquals(width, widthDp)
            assertEquals(font, actualFont, 0f)
            assertEquals(0, journalOpened + otherOpened + back)
        }

        for ((title, tag) in listOf("История и статистика" to "JOURNAL",
            "Полевой режим" to "FIELD MODE", "Локальный помощник" to "INTELLIGENCE")) {
            val card = compose.onNode(hasText(title) and hasClickAction()).performScrollTo()
            card.assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val parent = hasAnyAncestor(hasClickAction() and hasAnyDescendant(hasText(title)))
            // The real catalogue is a non-lazy scroll column; do the badge layout oracle
            // first, so a RED receipt names the badge rather than an unrelated scroll.
            val badge = compose.onNode(hasText(tag) and parent and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true)
            assertComplete(badge, tag, font, singleLine = true)
            badge.assertHasNoClickAction()
            val titleNode = compose.onNode(hasText(title) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true)
            assertComplete(titleNode, title, font, singleLine = false)
        }

        // The raw module key remains searchable; filtering does not trigger a route or personal lookup.
        compose.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("JOURNAL")
        compose.onNodeWithText("Локальный помощник").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, journalOpened + otherOpened + back) }
        val history = compose.onNode(hasText("История и статистика") and hasClickAction()).performScrollTo()
        history.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, journalOpened); assertEquals(0, otherOpened + back) }
        compose.onNodeWithContentDescription("Назад").performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, back); assertEquals(1, journalOpened); assertEquals(0, otherOpened) }
    }

    private fun assertComplete(node: SemanticsNodeInteraction, text: String, font: Float, singleLine: Boolean) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val result = layouts.single()
        assertEquals(text, result.layoutInput.text.text)
        assertEquals(font, result.layoutInput.density.fontScale, 0f)
        val lines = result.lineCount
        val lineWidths = (0 until lines).map { line -> result.getLineRight(line) - result.getLineLeft(line) }
        val ellipsized = (0 until lines).any(result::isLineEllipsized)
        val lineWidthsFit = lineWidths.all { it <= result.size.width + 1f }
        val visibleEnd = if (lines > 0) result.getLineEnd(lines - 1, visibleEnd = true) else -1
        val complete = lines > 0 && !result.didOverflowWidth && !result.didOverflowHeight &&
            !ellipsized && lineWidthsFit && visibleEnd == text.length
        if (singleLine) {
            val constraints = result.layoutInput.constraints
            val measurement = "tag=$text lines=$lines font=$font ow=${result.didOverflowWidth} oh=${result.didOverflowHeight} " +
                "ellipsis=$ellipsized lineFit=$lineWidthsFit end=$visibleEnd/${text.length} " +
                "boxPx=${result.size.width}x${result.size.height} maxPx=${constraints.maxWidth}x${constraints.maxHeight} " +
                "linePx=$lineWidths paragraphPx=${result.multiParagraph.width}x${result.multiParagraph.height}"
            println("FEATURE_CATALOG_BADGE_MEASURE $measurement")
            assertTrue("FEATURE_CATALOG_BADGE_LAYOUT_REJECTED $measurement", complete && lines == 1)
        } else {
            assertTrue("Title must remain complete: $text", complete)
        }
        node.performScrollTo().assertIsDisplayed()
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$text clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals("$text clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }
}
