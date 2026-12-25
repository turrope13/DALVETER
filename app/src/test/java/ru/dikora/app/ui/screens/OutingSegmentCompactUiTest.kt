package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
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
import ru.dikora.app.ui.theme.DikoraTheme

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w390dp-h1000dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutingSegmentCompactUiTest {
    @get:Rule val compose = createComposeRule()
    private val labels = listOf("Запланированные", "Активный", "История")
    private val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    @Test fun plannedSegmentUsesEnoughWidthToStayOnOneLineAt390dp() {
        show(width = 390, fontScale = 1f)
        labels.forEach { assertFullLabel(it, singleLine = true) }
        val planned = tab(labels[0]).assertIsSelected().fetchSemanticsNode().boundsInRoot
        val active = tab(labels[1]).assertIsNotSelected().fetchSemanticsNode().boundsInRoot
        val history = tab(labels[2]).assertIsNotSelected().fetchSemanticsNode().boundsInRoot
        assertEquals(planned.top, active.top, 1f)
        assertEquals(active.top, history.top, 1f)
        assertTrue("planned label should receive more width", planned.width > active.width && planned.width > history.width)
        verifyRealTouchRoutes()
    }

    @Test fun allExactLabelsRemainFullAndStackAt320dpDoubleFont() {
        show(width = 320, fontScale = 2f)
        labels.forEach { assertFullLabel(it, singleLine = false) }
        val planned = tab(labels[0]).assertIsSelected().fetchSemanticsNode().boundsInRoot
        val active = tab(labels[1]).assertIsNotSelected().fetchSemanticsNode().boundsInRoot
        val history = tab(labels[2]).assertIsNotSelected().fetchSemanticsNode().boundsInRoot
        assertTrue(active.top >= planned.bottom)
        assertTrue(history.top >= active.bottom)
        assertEquals(planned.width, active.width, 1f)
        assertEquals(active.width, history.width, 1f)
        verifyRealTouchRoutes()
    }

    private var diary = 0
    private var plans = 0
    private var others = 0
    private fun show(width: Int, fontScale: Float) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                DikoraTheme(darkTheme = false) {
                    Box(Modifier.size(width.dp, 1000.dp)) {
                        val unused: () -> Unit = { others++ }
                        OutingHubScreen(onOpenDiary = { diary++ }, onCreateOuting = unused,
                            onOpenPlanner = { plans++ }, onCreatePlan = unused, onOpenFieldMode = unused,
                            onOpenGear = unused, onOpenSafety = unused, onOpenWeather = unused)
                    }
                }
            }
        }
        compose.onAllNodes(role and hasClickAction(), useUnmergedTree = true).assertCountEquals(3)
    }

    private fun tab(label: String) = compose.onNode(role and hasClickAction() and hasText(label))
        .performScrollTo().assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

    private fun assertFullLabel(label: String, singleLine: Boolean) {
        val node = compose.onNodeWithText(label, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action -> assertTrue(action(layouts)) }
        val layout = layouts.single()
        if (singleLine) assertEquals("word split: $label", 1, layout.lineCount)
        assertFalse("dropped lines: $label", layout.multiParagraph.didExceedMaxLines)
        assertEquals("text truncated: $label", label.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        for (line in 0 until layout.lineCount) assertFalse("ellipsized: $label", layout.isLineEllipsized(line))
    }

    private fun verifyRealTouchRoutes() {
        compose.onNode(hasText("Мои планы") and hasClickAction()).performScrollTo().performTouchInput { click(center) }
        tab(labels[1]).performTouchInput { click(center) }.assertIsSelected()
        tab(labels[0]).assertIsNotSelected()
        compose.onNodeWithText("Дневник выезда").performScrollTo().assertIsDisplayed()
        tab(labels[2]).performTouchInput { click(center) }.assertIsSelected()
        tab(labels[1]).assertIsNotSelected()
        compose.runOnIdle { assertEquals(1, plans); assertEquals(0, diary); assertEquals(0, others) }
        compose.onNode(hasText("История и статистика") and hasClickAction()).performScrollTo().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, plans); assertEquals(1, diary); assertEquals(0, others) }
    }
}
