package ru.dikora.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.ui.screens.*
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h900dp")
class PlannerDismissActionsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun dirtyRequestsConfirmAndOnlyUnchangedCanCloseImmediately() {
        assertEquals(PlannerDismissAction.Close, plannerDismissAction(saving = false, dirty = false))
        assertEquals(PlannerDismissAction.ConfirmDiscard, plannerDismissAction(saving = false, dirty = true))
        assertEquals(PlannerDismissAction.Wait, plannerDismissAction(saving = true, dirty = false))
        assertEquals(PlannerDismissAction.Wait, plannerDismissAction(saving = true, dirty = true))
    }

    @Test fun editingAndDiscardControlsAreSeparateActions() {
        var kept = 0
        var discarded = 0
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Column {
                    PlannerKeepEditingAction { kept++ }
                    PlannerDiscardEditingAction(enabled = true) { discarded++ }
                }
            }
        }
        compose.onNodeWithText("Продолжить редактирование").performClick()
        assertEquals(1, kept)
        assertEquals(0, discarded)
        compose.onNodeWithText("Не сохранять").performClick()
        assertEquals(1, kept)
        assertEquals(1, discarded)
    }

    @Test fun discardControlCannotBeUsedWhileDisabled() {
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                PlannerDiscardEditingAction(enabled = false) { error("Must not discard") }
            }
        }
        compose.onNodeWithText("Не сохранять").assertIsNotEnabled()
    }
}
