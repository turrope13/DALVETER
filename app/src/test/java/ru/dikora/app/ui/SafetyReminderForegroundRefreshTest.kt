package ru.dikora.app.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.safety.*
import ru.dikora.app.ui.screens.SafetyReminderForegroundRefresh

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SafetyReminderForegroundRefreshTest {
    @get:Rule val compose = createComposeRule()

    @Test fun externalNotificationToggleIsRecheckedOnResumeWithoutReopeningSafetyScreen() {
        val owner = TestOwner()
        val dispatcher = FakeReminderDispatcher(now = 14_400_000L)
        val plan = SafetyPlan(id = "synthetic", title = "Fixture", type = SafetyTripType.HIKE, returnAt = 18_000_000L)
        val load = { SafetyLoadResult.Success(SafetySnapshot(plans = listOf(plan))) }
        val displayed = mutableStateOf<SafetyReminderState?>(null)

        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                SafetyReminderForegroundRefresh(dispatcher) {
                    displayed.value = SafetyReminderReconciler.reconcile(
                        previous = listOf(plan), load = load, cancel = dispatcher::cancel, schedule = dispatcher::schedule
                    )
                }
                BasicText(displayed.value?.name ?: "CHECKING")
            }
        }
        compose.onNodeWithText(SafetyReminderState.SCHEDULED_INEXACTLY.name).assertExists()
        compose.runOnIdle {
            assertEquals(mapOf(plan.id to 18_000_000L), dispatcher.armed)
            assertEquals(1, dispatcher.refreshes)
            owner.registry.currentState = Lifecycle.State.CREATED
            // Represents changing a system-level control outside any in-app launcher.
            dispatcher.notificationsEnabled = false
        }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, dispatcher.refreshes) }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.onNodeWithText(SafetyReminderState.PERMISSION_REQUIRED.name)
            .assertExists("Safety must replace the old scheduled result after notifications are disabled outside the app")
        compose.runOnIdle {
            assertTrue(dispatcher.armed.isEmpty())
            assertEquals(2, dispatcher.refreshes)
            owner.registry.currentState = Lifecycle.State.CREATED
            dispatcher.notificationsEnabled = true
        }
        compose.waitForIdle()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.onNodeWithText(SafetyReminderState.SCHEDULED_INEXACTLY.name).assertExists()
        compose.runOnIdle {
            assertEquals(3, dispatcher.refreshes)
            assertEquals(mapOf(plan.id to 18_000_000L), dispatcher.armed)
        }
    }

    private class TestOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private class FakeReminderDispatcher(private val now: Long) {
        var notificationsEnabled = true
        var refreshes = 0
            private set
        val armed = mutableMapOf<String, Long>()
        fun cancel(id: String) { armed.remove(id) }
        fun schedule(plan: SafetyPlan): SafetyReminderState {
            refreshes++
            cancel(plan.id)
            if (!notificationsEnabled) return SafetyReminderState.PERMISSION_REQUIRED
            armed[plan.id] = checkNotNull(safetyReminderTimes(plan, now)).dueAt
            return SafetyReminderState.SCHEDULED_INEXACTLY
        }
    }
}
