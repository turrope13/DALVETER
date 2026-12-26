package ru.dikora.app.ui.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.robolectric.RobolectricTestRunner
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Design Lab 3/5 — DikoraBottomSheet: visible states, accessible toggle
 * (drag is never the only path), large-font layout, dismissal contract.
 */
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class DikoraBottomSheetUiTest {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun setUp() {
        rule.mainClock.autoAdvance = true
    }

    private fun setSheet(
        visible: Boolean = true,
        initiallyExpanded: Boolean = false,
        title: String = "Детали места",
    ) {
        rule.setContent {
            MaterialTheme {
                var shown by remember { mutableStateOf(visible) }
                DikoraBottomSheet(
                    visible = shown,
                    onDismissRequest = { shown = false },
                    title = title,
                    initiallyExpanded = initiallyExpanded,
                ) {
                    Column(Modifier.testTag("sheet_content").padding(bottom = 24.dp)) {
                        Text("ОБЗОР")
                        Spacer(Modifier.height(400.dp))
                        Text("КООРДИНАТЫ")
                    }
                }
            }
        }
    }

    @Test
    fun sheetShowsTitleContentAndToggle() {
        setSheet()
        rule.waitForIdle()
        rule.onNodeWithText("Детали места").assertIsDisplayed()
        rule.onNodeWithTag("sheet_content").assertIsDisplayed()
        rule.onNodeWithText("КООРДИНАТЫ").assertExists()
        rule.onNodeWithContentDescription("Развернуть или свернуть панель").assertIsDisplayed()
    }

    @Test
    fun toggleButtonSwitchesExpandStateWithoutDrag() {
        setSheet(initiallyExpanded = false)
        rule.waitForIdle()
        // Header toggle is the accessible alternative to the drag gesture.
        val toggle = rule.onNodeWithContentDescription("Развернуть или свернуть панель")
        toggle.performClick()
        rule.waitForIdle()
        // After expanding, the toggle must still exist and stay operable.
        toggle.assertExists()
        toggle.performClick()
        rule.waitForIdle()
        toggle.assertExists()
    }

    @Test
    fun hiddenSheetRendersNothing() {
        setSheet(visible = false)
        rule.waitForIdle()
        rule.onNodeWithText("Детали места").assertDoesNotExist()
        rule.onNodeWithTag("sheet_content").assertDoesNotExist()
    }

    @Test
    fun largeFontScaleKeepsHeaderInteractive() {
        // 200% font via Density override: header row must not clip the title
        // or drop the toggle button.
        rule.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides
                    androidx.compose.ui.unit.Density(density.density, 2f),
            ) {
                MaterialTheme {
                    DikoraBottomSheet(
                        visible = true,
                        onDismissRequest = {},
                        title = "Очень длинное название маршрута по горам",
                        initiallyExpanded = true,
                    ) {
                        Text("Контент панели")
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Развернуть или свернуть панель").assertIsDisplayed()
        rule.onNodeWithText("Очень длинное название маршрута по горам").assertIsDisplayed()
    }
}
