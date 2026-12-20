package ru.dikora.app.ui

import android.content.Context
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MapSettlementSearchNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun bottomMapTabOpensAnEditableOfflineSettlementSearchWithoutScrolling() {
        val store = LocalStore(ApplicationProvider.getApplicationContext<Context>())
        val originalWelcome = store.hasCompletedWelcome
        store.hasCompletedWelcome = true
        try {
            compose.setContent { DikoraApp() }
            // The closed drawer still composes tabs; only the bottom bar has a Profile sibling.
            fun bottomTab(name: String) = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
                (hasText(name) or hasContentDescription(name)) and
                hasAnySibling(hasText("Профиль") or hasContentDescription("Профиль"))
            await("home navigation", bottomTab("Главная")).assertIsSelected()
            val map = compose.onNode(bottomTab("Карта"))
            map.assertIsNotSelected().assertIsDisplayed().performTouchInput { click() }
            val search = hasContentDescription("Поиск населённого пункта")
            val button = await("map toolbar", search)
            map.assertIsSelected()
            button.assertIsDisplayed().performTouchInput { click() }

            val field = hasTestTag("bundled-place-query") and hasSetTextAction()
            val input = await("editable search after toolbar tap", field)
            input.assertIsDisplayed().assertTextContains("Название населённого пункта")
            await("offline directory ready", hasText("Введите не менее двух букв.")).assertIsDisplayed()
            val result = hasText("Анадырь") and hasClickAction()
            compose.onNode(result).assertDoesNotExist()
            input.performTouchInput { click() }
            input.assertIsFocused().performTextInput("анадырь")
            compose.onNode(field and SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText, AnnotatedString("анадырь"),
            )).assertExists()
            await("matching settlement", result).assertIsDisplayed().performTouchInput { click() }
            await("selected settlement on map", hasText("Найдено: Анадырь")).assertIsDisplayed()
            compose.onNode(field).assertDoesNotExist()
        } finally {
            store.hasCompletedWelcome = originalWelcome
        }
    }

    private fun await(stage: String, matcher: SemanticsMatcher): SemanticsNodeInteraction {
        try {
            compose.waitUntil(10_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError("Map search timed out at $stage: $matcher", timeout)
        }
        return compose.onNode(matcher)
    }
}
