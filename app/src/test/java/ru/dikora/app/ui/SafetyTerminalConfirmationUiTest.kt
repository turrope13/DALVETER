package ru.dikora.app.ui

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.safety.*
import ru.dikora.app.ui.screens.SafetyScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SafetyTerminalConfirmationUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun dismissingCancellationKeepsPlanActive() {
        val stored = show()
        compose.onNodeWithText("Отменить").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Отменить план?").assertExists()
        assertEquals(SafetyPlanStatus.ACTIVE, stored())
        compose.onNodeWithText("Оставить активным").performClick()
        assertEquals(SafetyPlanStatus.ACTIVE, stored())
        compose.onNodeWithText("Отменить план?").assertDoesNotExist()
    }

    @Test fun returnIsRecordedOnlyAfterConfirmation() {
        val stored = show()
        compose.onNodeWithText("Я вернулся").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Подтвердить возвращение?").assertExists()
        assertEquals(SafetyPlanStatus.ACTIVE, stored())
        compose.onNodeWithText("Подтвердить возвращение").performClick()
        compose.waitUntil(timeoutMillis = 10_000L) { stored() == SafetyPlanStatus.RETURNED }
    }

    @Test fun cancellationIsRecordedOnlyAfterConfirmation() {
        val stored = show()
        compose.onNodeWithText("Отменить").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Отменить план?").assertExists()
        assertEquals(SafetyPlanStatus.ACTIVE, stored())
        compose.onNodeWithText("Отменить план").performClick()
        compose.waitUntil(timeoutMillis = 10_000L) { stored() == SafetyPlanStatus.CANCELLED }
    }

    private fun show(): () -> SafetyPlanStatus {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = object : SafetyStorage {
            // No deadline: the synthetic setup cannot register or deliver an alarm.
            @Volatile var saved = SafetySnapshot(plans = listOf(
                SafetyPlan(id = "synthetic-plan", title = "Проверочный план", type = SafetyTripType.HIKE)
            ))
            override fun load() = SafetyLoadResult.Success(saved)
            override fun update(transform: (SafetySnapshot) -> SafetySnapshot): SafetyWriteResult {
                saved = transform(saved)
                return SafetyWriteResult.Success(saved)
            }
        }
        val repository = SafetyRepository(storage)
        compose.setContent { DikoraTheme(darkTheme = false) {
            SafetyScreen(repository, SafetyReminderScheduler(context), onBack = {})
        } }
        compose.waitUntil(timeoutMillis = 10_000L) {
            compose.onAllNodesWithText("Проверочный план").fetchSemanticsNodes().isNotEmpty()
        }
        return { storage.saved.plans.single().status }
    }
}
