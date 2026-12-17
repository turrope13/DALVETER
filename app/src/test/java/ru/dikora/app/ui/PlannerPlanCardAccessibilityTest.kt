package ru.dikora.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.ui.components.LocalExportActions
import ru.dikora.app.ui.components.LocalExportActionsLocal
import ru.dikora.app.ui.screens.PlannerPlanCard
import ru.dikora.app.ui.screens.PlannerPreparationPanel
import ru.dikora.app.ui.screens.PlannerPreparationProgress
import ru.dikora.app.ui.theme.DikoraTheme

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h1100dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerPlanCardAccessibilityTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>(effectContext = StandardTestDispatcher())

    @Test
    fun oneNamedOpenTargetKeepsHeroFavoriteAndExportWorkingAtDefaultFont() = verifyCard(1f)

    @Test
    fun noExtraHeroFocusTargetAtDoubleTextSize() = verifyCard(2f)

    @Test
    fun wornGearWarningAndOpenStatusRemainVisibleAtFullMarks() {
        val progress = PlannerPreparationProgress(
            completedTasks = 0, totalTasks = 0, completedRequiredItems = 0, totalRequiredItems = 0,
            checkedGear = 1, packedGear = 1, selectedGear = 1, wornGearCount = 1
        )
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                PlannerPreparationPanel(progress)
            }
        }
        compose.onNodeWithText("100%").assertExists()
        compose.onNodeWithText("Есть открытые пункты").assertExists()
        compose.onNodeWithText("Проверить изношенное снаряжение: 1.").assertExists()
    }

    private fun verifyCard(fontScale: Float) {
        val title = "Лесная прогулка"
        val invoked = mutableListOf<String>()
        val time = 1_800_000_000_000L
        val plan = PlannerPlan(
            id = "fixture-planner-accessibility", title = title, type = PlannerTripType.REST,
            startsAt = time, durationMinutes = 45, placeId = null, notes = "", goals = "",
            status = PlannerStatus.PLANNED, gearKitIds = emptyList(), checklist = emptyList(),
            linkedOutingIds = emptyList(), createdAt = time, updatedAt = time
        )
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(d.density, fontScale),
                LocalExportActionsLocal provides LocalExportActions(isBusy = false) {
                    invoked += "export"; true
                }
            ) {
                var favorite by remember { mutableStateOf(false) }
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        PlannerPlanCard(
                            plan, places = emptyList(), liveOutings = emptyList(), progress = null,
                            favorite = favorite, favoriteAvailable = true, conflictCount = null,
                            onFavorite = { invoked += "favorite"; favorite = !favorite },
                            onOpen = { invoked += "open" },
                        )
                    }
                }
            }
        }
        compose.onAllNodes(hasClickAction(), useUnmergedTree = true).assertCountEquals(3)
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        val open = compose.onNode(hasText(title) and hasClickAction() and role)
        assertEquals("Открыть план", open.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        open.performClick()
        // The header occupies the first 96 dp of the actual open target.
        open.performTouchInput { click(Offset(center.x, 48.dp.toPx())) }
        compose.onNodeWithContentDescription("В избранное").performTouchInput { click(center) }
        compose.onNodeWithContentDescription("Убрать из избранного").assertExists()
        compose.onNodeWithText("Экспортировать").performClick()
        compose.runOnIdle { assertEquals(listOf("open", "open", "favorite", "export"), invoked) }
    }
}
