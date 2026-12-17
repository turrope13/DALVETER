package ru.dikora.app.ui

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.gear.*
import ru.dikora.app.ui.screens.GearPackCalculatorDialog
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h720dp")
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class GearPackingSessionRecoveryUiTest {
    @get:Rule val compose = createComposeRule()
    private val restoration = StateRestorationTester(compose)
    private val lantern = item("a", "Фонарь", 3)
    private val rope = item("b", "Верёвка", 3)
    private val open = mutableStateOf(true)
    private val inventory = mutableStateOf(listOf(lantern, rope))
    private var kit = GearKit("kit", "Ночёвка", listOf(lantern.id), false)

    @Test fun activePackingRestoresButRechecksCurrentStockAndDoesNotSurviveClosing() {
        show()
        field("Взять, шт.").performScrollTo().performTextReplacement("2")
        field("Вес одной единицы, г").performScrollTo().performTextReplacement("500")
        field("Предел веса всего комплекта, г (необязательно)").performScrollTo().performTextReplacement("900")
        field("Участники (1–1000)").performScrollTo().performTextReplacement("2")
        field("Предел на одного, г (необязательно)").performScrollTo().performTextReplacement("600")
        compose.onNodeWithText("Уложено всё: №1 · Фонарь · 2 шт.").performScrollTo().performClick()
        compose.onNodeWithText("Все запланированные единицы уложены.").assertExists()

        restoration.emulateSavedInstanceStateRestore()
        field("Взять, шт.").assertTextContains("2")
        field("Вес одной единицы, г").assertTextContains("500")
        field("Уложено, шт. · №1 · Фонарь").assertTextContains("2")
        field("Предел веса всего комплекта, г (необязательно)").assertTextContains("900")
        field("Участники (1–1000)").assertTextContains("2")
        field("Предел на одного, г (необязательно)").assertTextContains("600")
        compose.onNodeWithText("Все запланированные единицы уложены.").assertExists()

        compose.runOnIdle { inventory.value = listOf(lantern.copy(quantity = 1), rope) }
        val notice = "Проверьте отметки упаковки: 1 поз. Они не включены в подтверждённое количество."
        compose.onNode(hasText(notice) and SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Все запланированные единицы уложены.").assertDoesNotExist()
        compose.onNodeWithText("Снять отметку: №1 · Фонарь").performScrollTo().performClick()
        field("Уложено, шт. · №1 · Фонарь").assertTextContains("0")
        compose.onNodeWithText(notice).assertDoesNotExist()

        compose.onNodeWithText("Закрыть").performClick()
        compose.onNodeWithText("Вес и комплектность · Ночёвка").assertDoesNotExist()
        compose.runOnIdle { open.value = true }
        field("Взять, шт.").assertTextContains("1")
        field("Уложено, шт. · №1 · Фонарь").assertTextContains("0")
    }

    @Test fun changedMembershipCannotRestorePreviousPositionByIndex() {
        show()
        field("Взять, шт.").performScrollTo().performTextReplacement("3")
        compose.onNodeWithText("Уложено всё: №1 · Фонарь · 3 шт.").performScrollTo().performClick()
        compose.runOnIdle { kit = kit.copy(itemIds = listOf(rope.id)) }
        restoration.emulateSavedInstanceStateRestore()

        field("Взять, шт.").assertTextContains("1")
        field("Уложено, шт. · №1 · Верёвка").assertTextContains("0")
        compose.onNodeWithText("Состав комплекта изменился. Проверьте упаковку заново.")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Все запланированные единицы уложены.").assertDoesNotExist()
    }

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    private fun show() {
        restoration.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    if (open.value) GearPackCalculatorDialog(kit, inventory.value) { open.value = false }
                }
            }
        }
    }

    private fun item(id: String, name: String, quantity: Int) = GearItem(id, name, GearCategory.CAMPING, GearDirection.UNIVERSAL,
        null, null, null, null, GearCondition.GOOD, null, quantity, "", "", 1L, 1L)
}
