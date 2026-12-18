package ru.dikora.app.ui

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.safety.*
import ru.dikora.app.ui.screens.SafetyScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SafetyReminderDeniedFlowUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun deniedNotificationsDoNotImplyScheduledReminderOrInvalidateActivePlan() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val plan = SafetyPlan(id = "denied-fixture", title = "Проверочный план", type = SafetyTripType.HIKE,
            returnAt = System.currentTimeMillis() + 90 * 60_000L)
        val saved = SafetySnapshot(plans = listOf(plan))
        val storage = object : SafetyStorage {
            override fun load() = SafetyLoadResult.Success(saved)
            override fun update(transform: (SafetySnapshot) -> SafetySnapshot): SafetyWriteResult =
                error("Checking notification permission must not write a plan")
        }
        val repository = SafetyRepository(storage)
        compose.setContent { DikoraTheme(darkTheme = false) {
            SafetyScreen(repository, SafetyReminderScheduler(app), onBack = {})
        } }
        val recovery = "Открыть настройки уведомлений Android"
        compose.waitUntil(timeoutMillis = 10_000L) {
            compose.onAllNodesWithText(recovery).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(recovery).assertIsEnabled()
        compose.onNodeWithText(SafetyReminderState.SCHEDULED_INEXACTLY.label).assertDoesNotExist()
        compose.onNodeWithText("Напоминания заблокированы Android. Не рассчитывай на уведомление.",
            substring = true).assertExists()
        compose.onNodeWithText("Контрольное время сохранено в плане; его можно проверить вручную.",
            substring = true).assertExists()
        assertEquals(plan, (repository.load() as SafetyLoadResult.Success).snapshot.plans.single())
        val alarms = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
    }
}
