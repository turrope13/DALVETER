package ru.dikora.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.screens.JournalModeTabs
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h760dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JournalModeTabsAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    @Test fun twoGroupedJournalTabsAtDefaultFont() = verifyPair(1f)

    @Test fun twoGroupedJournalTabsAtDoubleFontWithoutDuplicateActions() = verifyPair(2f)

    private fun verifyPair(fontScale: Float) {
        val opened = mutableListOf<String>()
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                var analyticsSelected by remember { mutableStateOf(false) }
                DikoraTheme(darkTheme = false) {
                    Box(Modifier.width(320.dp)) {
                        JournalModeTabs(
                            analyticsSelected = analyticsSelected,
                            onShowHistory = { opened += "history"; analyticsSelected = false },
                            onShowAnalytics = { opened += "analytics"; analyticsSelected = true }
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("История").assertIsSelected()
        compose.onNodeWithText("Аналитика").assertIsNotSelected()
        compose.onAllNodes(hasClickAction(), useUnmergedTree = true).assertCountEquals(2)

        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        compose.onAllNodes(tab and hasClickAction(), useUnmergedTree = true).assertCountEquals(2)
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup), useUnmergedTree = true).assertCountEquals(1)
        val history = compose.onNode(tab and hasText("История"))
        val analytics = compose.onNode(tab and hasText("Аналитика"))
        // A selected chip must not shrink its target or squeeze the neighbouring tab.
        val historyBounds = history.assertHeightIsAtLeast(56.dp).assertWidthIsAtLeast(48.dp)
            .fetchSemanticsNode().boundsInRoot
        val analyticsBounds = analytics.assertHeightIsAtLeast(56.dp).assertWidthIsAtLeast(48.dp)
            .fetchSemanticsNode().boundsInRoot
        if (fontScale >= 2f) {
            assertEquals(historyBounds.left, analyticsBounds.left, 1f)
            assertEquals(historyBounds.width, analyticsBounds.width, 1f)
            assertTrue(analyticsBounds.top >= historyBounds.bottom)
        } else {
            assertEquals(historyBounds.top, analyticsBounds.top, 1f)
            assertEquals(historyBounds.width, analyticsBounds.width, 1f)
            assertTrue(analyticsBounds.left >= historyBounds.right)
        }
        analytics.performClick().assertIsSelected()
        history.assertIsNotSelected().performClick().assertIsSelected()
        analytics.assertIsNotSelected()
        compose.runOnIdle { assertEquals(listOf("analytics", "history"), opened) }
    }
}
