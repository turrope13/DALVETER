package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h720dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FieldPlusCodePanelUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun correctsTheAffectedInputAndRejectsAnOverlongPasteAtTwoHundredPercent() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) { FieldPlusCodePanel() }
                }
            }
        }
        fill(LAT, "47,0000625")
        compose.onNodeWithText("Укажи долготу.").performScrollTo().assertIsDisplayed()
        fill(LON, "181")
        field(LON).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        compose.onNodeWithText("Копировать код").assertDoesNotExist()
        fill(LON, "8,0000625")
        compose.onNodeWithText(CODE).performScrollTo().assertIsDisplayed()

        fill(DECODE, CODE + " ".repeat(21) + "trailing-token")
        field(DECODE).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        compose.onNodeWithText("Копировать центр области").assertDoesNotExist()
        compose.onNodeWithText("Очистить только код").performScrollTo().performClick()
        compose.onNodeWithText("Очистить только код").assertDoesNotExist()
        compose.onNodeWithText("Копировать код").assertExists()

        fill(DECODE, CODE.lowercase())
        compose.onNodeWithText("Копировать центр области").performScrollTo().assertIsDisplayed()
    }

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    private fun fill(label: String, text: String) {
        field(label).performScrollTo().performTextReplacement(text)
    }

    private companion object {
        const val LAT = "Широта, десятичные градусы"
        const val LON = "Долгота, десятичные градусы"
        const val DECODE = "Полный Plus Code"
        const val CODE = "8FVC2222+22"
    }
}
