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
class FieldBudgetPasteUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun invalidSuffixAndOversizedPasteDoNotLeaveAValidBudgetTotal() {
        open()
        fill("Транспорт, ₽", "12,50")
        compose.onNodeWithText(total("12,50")).assertExists()

        fill("Транспорт, ₽", "12,50" + " ".repeat(15) + "руб.")
        compose.onNodeWithText(total("12,50")).assertDoesNotExist()
        compose.onNodeWithText("Введите неотрицательные суммы", substring = true).assertExists()

        fill("Транспорт, ₽", " ".repeat(65))
        compose.onNodeWithText("Слишком длинное значение", substring = true).assertExists()
        compose.onNodeWithText(total("0,00")).assertDoesNotExist()

        fill("Транспорт, ₽", "")
        compose.onNodeWithText(total("0,00")).assertExists()
    }

    @Test fun validCommaAmountsAndOptionalBlankCategoriesKeepTheirMeaning() {
        open()
        fill("Транспорт, ₽", "12,50")
        fill("Резерв на непредвиденные расходы, %", "10")
        compose.onNodeWithText(total("13,75")).assertExists()
        compose.onNodeWithText("Остаток: 86,25 ₽").assertExists()
        fill("Транспорт, ₽", "")
        compose.onNodeWithText(total("0,00")).assertExists()
    }

    private fun open() {
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Column(Modifier.verticalScroll(rememberScrollState())) { FieldCalculatorsPanel() }
            }
        }
        compose.onNodeWithText("Бюджет поездки").performScrollTo().performClick()
        fill("Планируемый бюджет, ₽", "100")
    }

    private fun fill(label: String, value: String) {
        compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(value)
    }

    private fun total(number: String) = "Всего с резервом: ${number} ₽"
}
