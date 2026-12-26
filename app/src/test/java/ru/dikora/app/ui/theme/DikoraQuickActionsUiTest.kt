package ru.dikora.app.ui.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.robolectric.RobolectricTestRunner
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ru.dikora.app.R

/**
 * Design Lab 4/5 — DikoraQuickActions: real working actions only, click
 * contract, wrapping under 200% font, reduced-motion entrance.
 */
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class DikoraQuickActionsUiTest {

    @get:Rule
    val rule = createComposeRule()

    private fun setActions(
        fontScale: Float = 1f,
        animate: Boolean = true,
    ): MutableList<String> {
        val clicked = mutableListOf<String>()
        rule.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides
                    androidx.compose.ui.unit.Density(density.density, fontScale),
            ) {
                MaterialTheme {
                    val actions = listOf(
                        DikoraQuickAction("place", "Отметить место", R.drawable.dv_tabler_map_pin) { clicked += "place" },
                        DikoraQuickAction("journal", "Открыть дневник", R.drawable.dv_tabler_notebook) { clicked += "journal" },
                        DikoraQuickAction("gear", "Снаряжение", R.drawable.dv_tabler_route) { clicked += "gear" },
                    )
                    Column {
                        DikoraQuickActionsRow(actions, animateEntrance = animate)
                    }
                }
            }
        }
        rule.waitForIdle()
        return clicked
    }

    @Test
    fun everyActionIsRenderedAndClickable() {
        val clicked = setActions()
        rule.onNodeWithTag("quick-action-place").assertIsDisplayed()
        rule.onNodeWithTag("quick-action-journal").assertIsDisplayed()
        rule.onNodeWithTag("quick-action-gear").assertIsDisplayed()
        rule.onNodeWithText("Отметить место").assertIsDisplayed()
        rule.onNodeWithTag("quick-action-journal").performClick()
        rule.waitForIdle()
        assertEquals(listOf("journal"), clicked)
    }

    @Test
    fun doubleFontScaleWrapsWithoutClipping() {
        setActions(fontScale = 2f)
        // 200% font: every label must remain displayed (chips wrap, not clip).
        rule.onNodeWithText("Отметить место").assertIsDisplayed()
        rule.onNodeWithText("Открыть дневник").assertIsDisplayed()
        rule.onNodeWithText("Снаряжение").assertIsDisplayed()
    }

    @Test
    fun reducedMotionStillRendersAllChips() {
        setActions(animate = false)
        rule.onNodeWithTag("quick-action-place").assertIsDisplayed()
        rule.onNodeWithTag("quick-action-gear").assertIsDisplayed()
    }
}
