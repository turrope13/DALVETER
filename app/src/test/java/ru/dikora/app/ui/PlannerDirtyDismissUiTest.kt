package ru.dikora.app.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.ui.screens.PlannerPlanEditorDialog
import ru.dikora.app.ui.screens.plannerDraftScopeKey
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h1100dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerDirtyDismissUiTest {
    @get:Rule val compose = createComposeRule()
    private var dismisses = 0
    private var saves = 0

    @Test fun dirtyCancelKeepsDraftAndOnlyExplicitDiscardClosesIt() {
        show()
        compose.onNodeWithText("Название *").performTextInput("Незаконченный план")
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Закрыть без сохранения?").assertExists()
        assertEquals(0, dismisses)
        compose.onNodeWithText("Продолжить редактирование").performClick()
        compose.onNodeWithText("Незаконченный план").assertExists()
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Не сохранять").performClick()
        assertEquals(1, dismisses)
        assertEquals(0, saves)
    }

    @Test fun unchangedCancelClosesWithoutConfirmationOrSave() {
        show()
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Закрыть без сохранения?").assertDoesNotExist()
        assertEquals(1, dismisses)
        assertEquals(0, saves)
    }

    @Test fun restoredDirtyDraftStillRequiresDiscardChoice() {
        val restore = StateRestorationTester(compose)
        restore.setContent { editor() }
        compose.onNodeWithText("Название *").performTextInput("Черновик после поворота")
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Черновик после поворота").assertExists()
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Закрыть без сохранения?").assertExists()
        assertEquals(0, dismisses)
        assertEquals(0, saves)
    }

    private fun show() = compose.setContent { editor() }

    @androidx.compose.runtime.Composable
    private fun editor() {
        DikoraTheme(darkTheme = false) {
            PlannerPlanEditorDialog(initial = null, places = emptyList(), kits = emptyList(),
                gearCatalogReady = true, initialStatus = PlannerStatus.DRAFT,
                draftScope = plannerDraftScopeKey(null, "dirty-dismiss-test"),
                saving = false, saveError = null,
                onDismiss = { dismisses++ }, onSave = { saves++ })
        }
    }
}
