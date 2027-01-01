package ru.dikora.app.ui.screens

import androidx.compose.runtime.*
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
@Config(sdk=[34], qualifiers="w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V356MapPlanningRouteUiTest {
    @get:Rule val compose=createComposeRule()
    @Test fun activeMapToolsOpenSixSafeOfflineTripCalculatorsAndFuelWorks() {
        compose.setContent {
            DikoraTheme(darkTheme=false) {
                var page by remember { mutableStateOf<MapToolPage?>(MapToolPage.MENU) }
                page?.let { MapFieldTools(it,{ page=it }) }
            }
        }
        compose.onNodeWithTag("map-tools-PLANNING").assertExists().performScrollTo().performClick()
        listOf("Время движения","Расход топлива","Запас хода","Запас энергии","Запасы воды и продуктов","Бюджет поездки").forEach {
            compose.onNodeWithText(it).assertExists()
        }
        compose.onNodeWithText("Расход топлива").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasText("Полный путь, км")).performScrollTo().performTextInput("125")
        compose.onNode(hasSetTextAction() and hasText("Расход, л/100 км")).performScrollTo().performTextInput("8")
        compose.onNode(hasSetTextAction() and hasText("Дополнительный запас, %")).performScrollTo().performTextReplacement("20")
        compose.onNodeWithText("Расход: 10.00 л").assertExists()
        compose.onNodeWithText("С запасом: 12.00 л").assertExists()
        compose.onNodeWithTag("map-tools-back").performScrollTo().performClick()
        compose.onNodeWithTag("map-tools-PLANNING").assertExists()
    }
}
