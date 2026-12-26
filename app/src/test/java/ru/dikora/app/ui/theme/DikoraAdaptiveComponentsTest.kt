package ru.dikora.app.ui.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DikoraAdaptiveComponentsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun informationalBannerIsNotAFalseButtonAndHeaderRetainsAction() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Column {
                    InformationBanner(title = "Информация", subtitle = "Локальные данные")
                    SectionHeader(title = "Подготовка к выезду", caption = "Сохранённые планы",
                        actionText = "Открыть все", onActionClick = {})
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Информация").assertHasNoClickAction()
        compose.onNodeWithText("Локальные данные").assertExists()
        compose.onNodeWithText("Подготовка к выезду").assertExists()
        compose.onNodeWithText("Сохранённые планы").assertExists()
        compose.onNodeWithText("Открыть все").assertHasClickAction()
    }

    /** Real 200% Compose text layout and semantic action; not a device touch or TalkBack result. */
    @Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h640dp-mdpi", fontScale = 2f)
    @Test fun sectionHeaderActionRemainsReadableAndInvokableAtDoubleFont() {
        val label = "Открыть все"
        var calls = 0
        var androidWidthDp = 0
        var androidFontScale = 0f
        var composeFontScale = 0f
        var pixelsPerDp = 0f
        compose.setContent {
            val configuration = LocalContext.current.resources.configuration
            val density = LocalDensity.current
            SideEffect {
                androidWidthDp = configuration.screenWidthDp
                androidFontScale = configuration.fontScale
                composeFontScale = density.fontScale
                pixelsPerDp = density.density
            }
            DikoraTheme(darkTheme = false) {
                Column(Modifier.fillMaxWidth().testTag("adaptive-header-viewport")) {
                    SectionHeader(
                        title = "Подготовка к выезду",
                        caption = "Сохранённые планы",
                        actionText = label,
                        onActionClick = { calls++ },
                    )
                }
            }
        }
        compose.runOnIdle {
            assertEquals(320, androidWidthDp)
            assertEquals(2f, androidFontScale, 0f)
            assertEquals(2f, composeFontScale, 0f)
            assertEquals(1f, pixelsPerDp, 0f)
            assertEquals(0, calls)
        }
        compose.onNodeWithTag("adaptive-header-viewport").assertWidthIsEqualTo(320.dp)
        val button = compose.onNode(hasText(label) and hasClickAction())
            .assertIsDisplayed().assertIsEnabled()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        // Merged semantics may expose the full label even when the actual Text is clipped.
        val text = compose.onNode(
            hasText(label) and hasAnyAncestor(hasClickAction()) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            assertTrue("Action text layout is unavailable", it(layouts))
        }
        val layout = layouts.single()
        assertEquals(label, layout.layoutInput.text.text)
        assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
        assertEquals(1f, layout.layoutInput.density.density, 0f)
        assertTrue("Action text has no lines", layout.lineCount > 0)
        // The general hasVisualOverflow flag can be a false positive at 200%.
        // Check real line truncation, extents and clipping instead.
        assertFalse("Action text dropped lines", layout.multiParagraph.didExceedMaxLines)
        assertEquals(label.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        assertTrue(layout.multiParagraph.height <= layout.size.height + 1f)
        for (line in 0 until layout.lineCount) {
            assertFalse("Action text is ellipsized", layout.isLineEllipsized(line))
            assertTrue(
                "Action text extends outside its measured width",
                layout.getLineLeft(line) >= -1f && layout.getLineRight(line) <= layout.size.width + 1f,
            )
        }
        val node = text.fetchSemanticsNode()
        assertEquals("Action text clipped horizontally", node.size.width.toFloat(), node.boundsInRoot.width, 1f)
        assertEquals("Action text clipped vertically", node.size.height.toFloat(), node.boundsInRoot.height, 1f)

        button.performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }
        compose.runOnIdle { assertEquals(1, calls) }
    }
}
