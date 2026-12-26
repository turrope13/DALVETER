package ru.dikora.app.ui.screens

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

/** Real AppearanceScreen with synthetic callback-only data. No LocalStore, networking,
 * app-root repository initialization, preference writes, or device/IME claim. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceSaveJumpUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun jumpOnlyScrollsAndInlineReviewCancelAndPhysicalConfirmationRemainExplicit() {
        val submitted = mutableListOf<AppearanceSettings>()
        render(AppearanceSettings(motion = AppearanceMotion.OFF), 700) { submitted += it }
        val jump = jump().assertIsDisplayed()
        compose.onNodeWithTag("appearance-apply").assertIsNotDisplayed().assertIsNotEnabled()
        compose.onAllNodesWithTag("appearance-apply").assertCountEquals(1)
        compose.onAllNodesWithTag("appearance-jump-to-save").assertCountEquals(1)
        compose.onNodeWithTag("appearance-base-VIOLET").performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        compose.onNodeWithTag("appearance-base-VIOLET").assertIsSelected()
        compose.onNodeWithTag("appearance-apply").assertIsEnabled()
        jump.performScrollTo().assertIsDisplayed(); fullJumpLabel()
        jump.performTouchInput { click(center) }
        compose.waitForIdle()
        assertAtRealScrollEnd(700)
        val apply = compose.onNodeWithTag("appearance-apply").assertIsDisplayed().assertIsEnabled()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertHasClickAction()
        compose.onNodeWithTag("appearance-confirm").assertDoesNotExist()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
        compose.onNodeWithTag("appearance-reset").assertIsDisplayed()
        apply.performTouchInput { click(center) }
        compose.onNodeWithTag("appearance-confirm").assertIsDisplayed().assertIsEnabled()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
        compose.onNodeWithTag("appearance-cancel-confirm").assertIsDisplayed().performTouchInput { click(center) }
        compose.onNodeWithTag("appearance-confirm").assertDoesNotExist()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
        apply.assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
        compose.onNodeWithTag("appearance-confirm").assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
        compose.runOnIdle {
            assertEquals(listOf(AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET, motion = AppearanceMotion.OFF)), submitted)
        }
        // Parent confirmation behavior is exercised by existing root/store tests;
        // here the actual unchanged onApply callback must have fired exactly once.
    }

    @Test fun shortViewportAtDoubleFontKeepsInlineApplyReachableAndInvalidDraftUnsaved() {
        val submitted = mutableListOf<AppearanceSettings>()
        // A 300dp available body is a deterministic stress layout, not a real keyboard simulation.
        render(AppearanceSettings(motion = AppearanceMotion.OFF), 300) { submitted += it }
        jump(scrollTo = true).assertIsDisplayed().performTouchInput { click(center) }
        compose.waitForIdle()
        assertAtRealScrollEnd(300)
        compose.onNodeWithTag("appearance-apply").assertIsDisplayed().assertIsNotEnabled().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("appearance-confirm").assertDoesNotExist()
        val hex = compose.onNodeWithTag("appearance-hex").performScrollTo().assertIsDisplayed()
        hex.performTouchInput { click(center) }
        hex.assertIsFocused().performTextReplacement("not-hex")
        compose.onNodeWithTag("appearance-apply").assertIsNotEnabled()
        // This is a layout/semantics fixture, not evidence that a software keyboard displayed.
        jump(scrollTo = true).assertIsDisplayed(); fullJumpLabel()
        hex.assertIsFocused()
        assertEquals("not-hex", hex.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        jump().performTouchInput { click(center) }
        compose.waitForIdle()
        assertAtRealScrollEnd(300)
        hex.assertIsNotFocused()
        assertEquals("not-hex", hex.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        compose.onNodeWithTag("appearance-apply").assertIsDisplayed().assertIsNotEnabled().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("appearance-confirm").assertDoesNotExist()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }

        // A focused valid draft also survives the same jump; it enables the one
        // existing Apply button without creating a confirmation or a storage call.
        hex.performScrollTo().assertIsDisplayed().performTouchInput { click(center) }
        hex.assertIsFocused().performTextReplacement("246bd6")
        jump(scrollTo = true).assertIsDisplayed()
        hex.assertIsFocused()
        assertEquals("246bd6", hex.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        jump().performTouchInput { click(center) }
        compose.waitForIdle()
        assertAtRealScrollEnd(300)
        hex.assertIsNotFocused()
        assertEquals("246bd6", hex.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        compose.onNodeWithTag("appearance-apply").assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
        compose.onAllNodesWithTag("appearance-apply").assertCountEquals(1)
        compose.onNodeWithTag("appearance-confirm").assertDoesNotExist()
        compose.runOnIdle { assertTrue(submitted.isEmpty()) }
    }

    private fun render(initial: AppearanceSettings, height: Int, onApply: (AppearanceSettings) -> Unit) {
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        compose.setContent {
            DikoraAppearanceTheme(false, initial) {
                Box(Modifier.fillMaxWidth().height(height.dp).testTag("appearance-jump-host")) {
                    AppearanceScreen(initial, ::resolveDalveterAppearanceScheme, onApply, {})
                }
            }
        }
        assertViewport(height)
    }

    private fun jump(scrollTo: Boolean = false): SemanticsNodeInteraction {
        val node = compose.onNodeWithTag("appearance-jump-to-save")
        if (scrollTo) node.performScrollTo()
        return node.assertIsEnabled().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }

    private fun fullJumpLabel() {
        val text = compose.onNode(hasText("К сохранению") and hasAnyAncestor(hasTestTag("appearance-jump-to-save")),
            useUnmergedTree = true).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
        assertEquals("К сохранению", layout.layoutInput.text.text)
        assertTrue("Jump label must lay out at least one line", layout.lineCount > 0)
        val ellipsized = (0 until layout.lineCount).any(layout::isLineEllipsized)
        val measuredEnd = layout.getLineEnd(layout.lineCount - 1, visibleEnd = true)
        val diagnostic = "DV_APPEARANCE_LAYOUT widthPx=${layout.size.width} heightPx=${layout.size.height} " +
            "paragraphWidthPx=${layout.multiParagraph.width} paragraphHeightPx=${layout.multiParagraph.height} " +
            "overflowWidth=${layout.didOverflowWidth} overflowHeight=${layout.didOverflowHeight} " +
            "lines=${layout.lineCount} lastEnd=$measuredEnd expectedEnd=${"К сохранению".length} " +
            "ellipsized=$ellipsized leftPx=${(0 until layout.lineCount).minOf(layout::getLineLeft)} " +
            "rightPx=${(0 until layout.lineCount).maxOf(layout::getLineRight)} " +
            "bottomPx=${layout.getLineBottom(layout.lineCount - 1)}"
        assertFalse(diagnostic, layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines || ellipsized)
        assertEquals(diagnostic, "К сохранению".length, measuredEnd)
        val visible = text.getBoundsInRoot()
        val full = text.getUnclippedBoundsInRoot()
        assertEquals("Complete label width", (full.right-full.left).value, (visible.right-visible.left).value, 1f)
        assertEquals("Complete label height", (full.bottom-full.top).value, (visible.bottom-visible.top).value, 1f)
    }

    private fun assertViewport(expectedHeight: Int): DpRect {
        val host = compose.onNodeWithTag("appearance-jump-host", useUnmergedTree = true).assertIsDisplayed()
        val form = compose.onNodeWithTag("dalveter-appearance", useUnmergedTree = true).assertIsDisplayed()
        val hostBounds = host.getBoundsInRoot()
        val viewport = form.getBoundsInRoot()
        fun assertExactBounds(label: String, bounds: DpRect) {
            assertEquals("$label actual width", 320f, (bounds.right - bounds.left).value, 1f)
            assertEquals("$label actual height", expectedHeight.toFloat(), (bounds.bottom - bounds.top).value, 1f)
        }
        assertExactBounds("Host", hostBounds)
        assertExactBounds("Real scrolling form viewport", viewport)
        assertEquals(hostBounds.left.value, viewport.left.value, 1f)
        assertEquals(hostBounds.top.value, viewport.top.value, 1f)
        assertEquals(hostBounds.right.value, viewport.right.value, 1f)
        assertEquals(hostBounds.bottom.value, viewport.bottom.value, 1f)
        // The measured form, not merely its surrounding host, owns actual scroll semantics.
        form.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        return viewport
    }

    private fun assertFullApplyVisible(viewport: DpRect) {
        val apply = compose.onNodeWithTag("appearance-apply").assertIsDisplayed().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val visible = apply.getBoundsInRoot()
        val full = apply.getUnclippedBoundsInRoot()
        assertEquals("Apply width is not clipped", (full.right-full.left).value, (visible.right-visible.left).value, 1f)
        assertEquals("Apply height is not clipped", (full.bottom-full.top).value, (visible.bottom-visible.top).value, 1f)
        assertTrue("Whole Apply lies inside the measured scroll viewport",
            full.left.value >= viewport.left.value - 1f && full.top.value >= viewport.top.value - 1f &&
                full.right.value <= viewport.right.value + 1f && full.bottom.value <= viewport.bottom.value + 1f)
    }

    private fun assertAtRealScrollEnd(expectedHeight: Int) {
        val viewport = assertViewport(expectedHeight)
        val scroll = compose.onNodeWithTag("dalveter-appearance", useUnmergedTree = true)
        val range = scroll.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        compose.runOnIdle {
            assertTrue("Actual form must overflow", range.maxValue() > 0f)
            assertEquals("Jump uses the actual form scroll state", range.maxValue(), range.value(), 1f)
        }
        // Assert full original action geometry before any subsequent interaction can
        // scroll it into view. Do not mask a jump that leaves Apply partly off-screen.
        assertFullApplyVisible(viewport)
    }
}
