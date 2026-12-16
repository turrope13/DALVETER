package ru.dikora.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.ui.screens.PlannerKitLinkEditor
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h1100dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerKitLinkEditorUiTest {
    @get:Rule val compose = createComposeRule()

    private val current = GearKit("fixture-current", "Действующий набор", listOf("fixture-item"), false)
    private val ambiguous = GearKit("fixture-conflict", "Неоднозначный набор", emptyList(), false)
    private val links = listOf(current.id, "fixture-missing", ambiguous.id)
    private val kits = listOf(current, ambiguous, ambiguous.copy(name = "Другая запись с тем же ID"))
    private val selected = mutableStateOf(links)

    @Test fun editorCanExplicitlyUnlinkMissingOrAmbiguousKitsWithoutDroppingValidLinks() {
        open()
        compose.runOnIdle { assertEquals(links, selected.value) }

        val missing = "Убрать связь с комплектом fixture-missing"
        compose.onNodeWithContentDescription(missing).performClick()
        compose.onNodeWithContentDescription(missing).assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(current.id, ambiguous.id), selected.value) }

        compose.onNodeWithContentDescription("Убрать связь с комплектом ${ambiguous.id}").performClick()
        compose.runOnIdle { assertEquals(listOf(current.id), selected.value) }
    }

    @Test fun unknownCatalogDoesNotPresentLinksAsMissingOrDropThem() {
        val ready = mutableStateOf(false)
        open { ready.value }
        compose.onNodeWithText("Комплекты не проверены. Связи не сброшены.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Убрать связь с комплектом fixture-missing").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(links, selected.value)
            ready.value = true
        }
        compose.onNodeWithContentDescription("Убрать связь с комплектом fixture-missing").assertIsDisplayed()
    }

    private fun open(ready: () -> Boolean = { true }) {
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Column {
                    PlannerKitLinkEditor(kits, selected.value, ready(), saving = false) { selected.value = it }
                }
            }
        }
    }
}
