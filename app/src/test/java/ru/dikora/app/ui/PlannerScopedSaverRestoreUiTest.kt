package ru.dikora.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.planner.ExpeditionTemplate
import ru.dikora.app.ui.screens.plannerDraftScopeKey
import ru.dikora.app.ui.screens.rememberScopedPlannerDraftValue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerScopedSaverRestoreUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun samePlanRestoresClearedPlaceTemplateAndOldExpectedRevision() {
        exercise("plan-a", "восстановлено: null / WALK / 100")
    }

    @Test fun switchingPlanDuringRegistryRestorationRejectsOldScopedState() {
        exercise("plan-b", "восстановлено: place-b / FISHING / 200")
    }

    private fun exercise(restoredPlan: String, expected: String) {
        val restore = StateRestorationTester(compose)
        // The parent supplies a new baseline only when the old composition is recreated.
        // Plain variables intentionally do not trigger recomposition before registry capture.
        var planId = "plan-a"
        var initialPlace = "place-a"
        var serverRevision = 100L
        var token = "prior-attempt"
        restore.setContent {
            val scope = plannerDraftScopeKey(planId, token)
            var place by rememberScopedPlannerDraftValue<String?>(scope) { initialPlace }
            var template by rememberScopedPlannerDraftValue(scope) { ExpeditionTemplate.FISHING }
            val revision by rememberScopedPlannerDraftValue(scope) { serverRevision }
            Column {
                Text("восстановлено: ${place ?: "null"} / ${template.name} / $revision")
                TextButton(onClick = { place = null; template = ExpeditionTemplate.WALK }) {
                    Text("Изменить черновик")
                }
            }
        }
        compose.onNodeWithText("восстановлено: place-a / FISHING / 100").assertExists()
        compose.onNodeWithText("Изменить черновик").performClick()
        compose.onNodeWithText("восстановлено: null / WALK / 100").assertExists()
        compose.runOnIdle {
            planId = restoredPlan
            initialPlace = "place-b"
            serverRevision = 200L
            token = "fresh-attempt"
        }
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText(expected).assertExists()
    }
}
