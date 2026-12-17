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
class FieldCoordinateConverterUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun differentiatesIncompleteMalformedAndOutOfRangeInsteadOfShowingStaleResult() {
        open()
        fill(LAT, "-0,125")
        compose.onNodeWithText("Укажи и широту, и долготу.").assertExists()
        compose.onNodeWithText(COPY).assertDoesNotExist()

        fill(LON, "+,")
        compose.onNodeWithText("Долгота должна быть числом.").assertExists()
        compose.onNodeWithText(COPY).assertDoesNotExist()

        fill(LON, "+0,375")
        compose.onNodeWithText(RESULT).assertExists()

        fill(LAT, "90,00000000000000001")
        compose.onNodeWithText("Широта: от −90 до 90, долгота: от −180 до 180.").assertExists()
        compose.onNodeWithText(COPY).assertDoesNotExist()
        compose.onNodeWithText(RESULT).assertDoesNotExist()
    }

    @Test fun signedCommaDecimalsSurviveSwitchingToolsAndKeepExistingCopyFormat() {
        open()
        fill(LAT, "-0,125")
        fill(LON, "+0,375")
        compose.onNodeWithText(RESULT).assertExists()
        compose.onNodeWithText("Масштаб карты").performScrollTo().performClick()
        compose.onNodeWithText("Форматы координат").performScrollTo().performClick()
        compose.onNodeWithText("-0,125").assertExists()
        compose.onNodeWithText("+0,375").assertExists()
        compose.onNodeWithText(RESULT).assertExists()
        compose.onNodeWithText(COPY).assertExists()
    }

    private fun open() {
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Column(Modifier.verticalScroll(rememberScrollState())) { FieldCalculatorsPanel() }
            }
        }
        compose.onNodeWithText("Форматы координат").performScrollTo().performClick()
    }

    private fun fill(label: String, text: String) {
        compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(text)
    }

    private companion object {
        const val LAT = "Широта, десятичные градусы"
        const val LON = "Долгота, десятичные градусы"
        const val COPY = "Копировать: Десятичные градусы"
        const val RESULT = "0.125000° S, 0.375000° E"
    }
}
