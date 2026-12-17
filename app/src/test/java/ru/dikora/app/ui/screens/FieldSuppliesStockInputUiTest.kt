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
@Config(sdk = [34], qualifiers = "w480dp-h1000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FieldSuppliesStockInputUiTest {
    @get:Rule val compose = createComposeRule()
    private val stock = "В наличии, л (необязательно)"
    private val invalid = "Проверьте значение «В наличии»."
    private val missing = "Наличие не указано — сравнение невозможно."
    private val deficit = "Не хватает до расчётного количества:"

    @Test fun pastedStockCannotBecomeValidByDroppingItsSuffix() {
        prepare()
        replace(stock, "1" + " ".repeat(70) + "x")
        compose.onNodeWithText(deficit, substring = true).assertDoesNotExist()
        compose.onNodeWithText(invalid, substring = true).assertExists()
        compose.onNodeWithText(missing).assertDoesNotExist()
        replace(stock, "1,0")
        compose.onNodeWithText("$deficit 0.50 л").assertExists()
        compose.onNodeWithText(invalid, substring = true).assertDoesNotExist()
    }

    @Test fun malformedStockIdentifiesTheFieldRatherThanPresentingComparison() {
        prepare()
        replace(stock, "1e2")
        compose.onNodeWithText(invalid, substring = true).assertExists()
        compose.onNodeWithText(deficit, substring = true).assertDoesNotExist()
    }

    @Test fun blankAndExplicitZeroAreNotInterchangeable() {
        prepare()
        compose.onNodeWithText(missing).assertExists()
        replace(stock, "0")
        compose.onNodeWithText(missing).assertDoesNotExist()
        compose.onNodeWithText("$deficit 1.50 л").assertExists()
    }

    private fun replace(label: String, value: String) {
        compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(value)
    }

    private fun prepare() {
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Column(Modifier.verticalScroll(rememberScrollState())) { FieldCalculatorsPanel() }
            }
        }
        compose.onNodeWithText("Запасы воды и продуктов").performScrollTo().performClick()
        replace("Длительность, ч", "24")
        replace("Ваша норма на человека в сутки, л", "1,5")
    }
}
