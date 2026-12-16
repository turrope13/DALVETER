package ru.dikora.app.ui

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
import ru.dikora.app.data.planner.*
import ru.dikora.app.ui.screens.PlannerPlanEditorDialog
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h1100dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerKitLinkEditorUiTest {
    @get:Rule val compose = createComposeRule()

    private val current = GearKit("fixture-current", "Действующий набор", listOf("fixture-item"), false)
    private val ambiguous = GearKit("fixture-conflict", "Неоднозначный набор", emptyList(), false)
    private val links = listOf(current.id, "fixture-missing", ambiguous.id)
    private val plan = PlannerPlan(
        "fixture-plan", "Синтетическая поездка", PlannerTripType.REST, 1_800_000_000_000L, 90,
        placeId = null, notes = "", goals = "", status = PlannerStatus.PREPARING,
        gearKitIds = links, checklist = emptyList(), linkedOutingIds = emptyList(), createdAt = 10, updatedAt = 20
    )
    private val kits = listOf(current, ambiguous, ambiguous.copy(name = "Другая запись с тем же ID"))
    private var saved: PlannerPlanDraft? = null

    @Test fun editorCanExplicitlyUnlinkMissingOrAmbiguousKitsWithoutDroppingValidLinks() {
        open()
        compose.onNodeWithText("Сохранить").performClick()
        compose.runOnIdle { assertEquals(links.toSet(), saved?.gearKitIds) }

        val missing = "Убрать связь с комплектом fixture-missing"
        compose.onNodeWithContentDescription(missing).performScrollTo().performClick()
        compose.onNodeWithContentDescription(missing).assertDoesNotExist()
        compose.onNodeWithText("Сохранить").performClick()
        compose.runOnIdle { assertEquals(setOf(current.id, ambiguous.id), saved?.gearKitIds) }

        compose.onNodeWithContentDescription("Убрать связь с комплектом ${ambiguous.id}")
            .performScrollTo().performClick()
        compose.onNodeWithText("Сохранить").performClick()
        compose.runOnIdle {
            assertEquals(setOf(current.id), saved?.gearKitIds)
            assertEquals(20L, saved?.expectedUpdatedAt)
        }
    }

    @Test fun unknownCatalogDoesNotPresentLinksAsMissingOrRemoveThemOnSave() {
        val ready = mutableStateOf(false)
        open { ready.value }
        compose.onNodeWithText("Комплекты не проверены. Сохранённые связи не изменятся.")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Убрать связь с комплектом fixture-missing").assertDoesNotExist()
        compose.onNodeWithText("Сохранить").performClick()
        compose.runOnIdle {
            assertEquals(links.toSet(), saved?.gearKitIds)
            ready.value = true
        }
        compose.onNodeWithContentDescription("Убрать связь с комплектом fixture-missing")
            .performScrollTo().assertIsDisplayed()
    }

    private fun open(ready: () -> Boolean = { true }) {
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                PlannerPlanEditorDialog(
                    initial = plan, places = emptyList(), kits = kits, initialStatus = plan.status,
                    saving = false, onDismiss = {}, onSave = { saved = it }, kitCatalogReady = ready()
                )
            }
        }
    }
}
