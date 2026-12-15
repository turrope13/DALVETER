package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FieldCalculatorsPanelUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun retainsInputWhenSwitchingTools() {
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    FieldCalculatorsPanel()
                }
            }
        }
        compose.onNodeWithText("Время движения").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("Расстояние по маршруту, км"))
            .performScrollTo().performTextInput("12.5")
        compose.onNodeWithText("Масштаб карты").performScrollTo().performClick()
        compose.onNodeWithText("Время движения").performScrollTo().performClick()
        compose.onNodeWithText("12.5").assertExists()
    }
}
