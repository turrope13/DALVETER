package ru.dikora.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.planner.PlannerChecklistEntry
import ru.dikora.app.data.planner.PlannerChecklistKind
import ru.dikora.app.ui.screens.PlannerChecklistRow
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerChecklistRowAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    @Test fun checklistNamesEachToggleAndPreservesSeparateActionsAtDoubleTextSize() {
        val first = PlannerChecklistEntry("task-a", "Зарядить фонарь", PlannerChecklistKind.TASK)
        val second = PlannerChecklistEntry("task-b", "Проверить аптечку", PlannerChecklistKind.REQUIRED_ITEM, true)
        val selected = mutableStateOf(setOf(second.id))
        val disabled = mutableStateOf(false)
        val actions = mutableListOf<String>()

        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Column {
                        listOf(first, second).forEach { entry ->
                            PlannerChecklistRow(
                                entry = entry.copy(isCompleted = entry.id in selected.value),
                                disabled = disabled.value,
                                onToggle = { item, completed ->
                                    selected.value = if (completed) selected.value + item.id else selected.value - item.id
                                },
                                onEdit = { actions += "edit:${it.id}" },
                                onDelete = { actions += "delete:${it.id}" }
                            )
                        }
                    }
                }
            }
        }

        val checkbox = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
        val firstToggle = compose.onNode(hasText(first.title) and isToggleable() and checkbox)
        val secondToggle = compose.onNode(hasText(second.title) and isToggleable() and checkbox)
        firstToggle.assertExists().assertIsOff().performClick().assertIsOn()
        secondToggle.assertExists().assertIsOn()
        compose.onAllNodes(isToggleable(), useUnmergedTree = true).assertCountEquals(2)
        compose.onNodeWithText(first.title, useUnmergedTree = true).performTouchInput { click(center) }
        firstToggle.assertIsOff()
        compose.onAllNodes(hasContentDescription("Изменить пункт") and hasClickAction()).assertCountEquals(2)
        compose.onAllNodes(hasContentDescription("Удалить пункт") and hasClickAction()).assertCountEquals(2)
        compose.onAllNodes(hasContentDescription("Изменить пункт") and hasClickAction())[0].performClick()
        compose.onAllNodes(hasContentDescription("Удалить пункт") and hasClickAction())[1].performClick()
        compose.runOnIdle {
            assertEquals(setOf(second.id), selected.value)
            assertEquals(listOf("edit:task-a", "delete:task-b"), actions)
            disabled.value = true
        }
        firstToggle.assertIsNotEnabled().assertIsOff()
        secondToggle.assertIsNotEnabled().assertIsOn()
    }
}
