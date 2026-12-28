package ru.dikora.app.data.safety

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Looper
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowBroadcastPendingResult
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.backup.RestoreOperationJournal
import ru.dikora.app.data.backup.RestoreStartupDecision
import ru.dikora.app.data.backup.RestoreStartupPolicy

/** Additional clean ordinary receiver controls; owned data and Android shadows only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = SafetyDualReceiverDeferredIntegrationTest.CountingApplication::class)
class SafetyReceiverNormalBehaviorTest {
    @Test fun cleanEarlyDueReschedulesCurrentWarningAndDuePair() {
        Fixture(futureMillis = 3_600_000L).use { f ->
            f.dispatchReminder(SafetyReminderScheduler.DUE, f.deadline)
            f.assertExactPair()
            assertTrue(f.app.safetyReads.get() >= 2)
            println("SAFETY_PHASE3_NORMAL earlyDue exactPair=true noRecovery=true")
        }
    }

    @Test fun cleanWarningWithinWindowDeliversOnlyWarning() {
        Fixture(futureMillis = 600_000L).use { f ->
            f.dispatchReminder(SafetyReminderScheduler.WARNING, f.deadline)
            assertNotNull(shadowOf(f.notifications).getNotification("safety:${f.planId}:${SafetyReminderScheduler.WARNING}", 0))
            assertNull(shadowOf(f.notifications).getNotification("safety:${f.planId}:${SafetyReminderScheduler.DUE}", 0))
            assertEquals(1, shadowOf(f.notifications).allNotifications.size)
            assertTrue(shadowOf(f.alarms).scheduledAlarms.isEmpty())
            assertTrue(f.app.safetyReads.get() >= 2)
            println("SAFETY_PHASE3_NORMAL warningWindow warningOnly=true noRecovery=true")
        }
    }

    @Test fun cleanMismatchedPositiveDeadlineIgnoresStaleIntentWithoutRecovery() {
        Fixture(futureMillis = 3_600_000L).use { f ->
            f.dispatchReminder(SafetyReminderScheduler.DUE, f.deadline - 60_000L)
            assertTrue(shadowOf(f.notifications).allNotifications.isEmpty())
            assertTrue(shadowOf(f.alarms).scheduledAlarms.isEmpty())
            assertEquals(1, f.app.safetyReads.get())
            println("SAFETY_PHASE3_NORMAL staleDeadline noEffect=true noRecovery=true")
        }
    }

    @Test fun cleanPackageReplacementReconcilesCurrentWarningAndDuePair() {
        Fixture(futureMillis = 3_600_000L).use { f ->
            f.dispatchReplacement()
            f.assertExactPair()
            assertEquals(1, f.app.safetyOpens.get())
            assertEquals(1, f.app.safetyReads.get())
            println("SAFETY_PHASE3_NORMAL packageReplacement exactPair=true noRecovery=true")
        }
    }

    private class Fixture(futureMillis: Long) : AutoCloseable {
        val app = RuntimeEnvironment.getApplication() as SafetyDualReceiverDeferredIntegrationTest.CountingApplication
        val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
        val deadline = System.currentTimeMillis() + futureMillis
        val planId = "synthetic-clean-${UUID.randomUUID()}"
        private val original: String
        private val markerRoot = File(app.noBackupFilesDir, "safety-deferred-v1")
        private val journalFile = File(app.filesDir, "restore-operation.state")
        private val scheme = "dalveter-synthetic-clean-package-replacement"
        init {
            assertFalse(markerRoot.exists()); assertFalse(journalFile.exists())
            assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION,
                RestoreStartupPolicy.inspect(RestoreOperationJournal(app.filesDir)).decision)
            assertNull(app.ownedRaw())
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(notifications).setNotificationsEnabled(true)
            notifications.createNotificationChannel(NotificationChannel(SafetyReminderScheduler.CHANNEL_ID,
                "Synthetic normal channel", NotificationManager.IMPORTANCE_DEFAULT))
            assertTrue(SharedPreferencesSafetyStorage(app).update { it.copy(plans = listOf(SafetyPlan(
                id = planId, title = "Synthetic normal plan", type = SafetyTripType.HIKE, returnAt = deadline))) }
                is SafetyWriteResult.Success)
            original = requireNotNull(app.ownedRaw())
            app.safetyReads.set(0); app.safetyOpens.set(0); app.safetyEdits.set(0)
            assertTrue(shadowOf(notifications).allNotifications.isEmpty())
            assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
        }
        fun dispatchReminder(kind: String, scheduled: Long) {
            val action = "ru.dikora.app.SAFETY_REMINDER"
            dispatch(SafetyReminderReceiver(), IntentFilter(action), Intent(action)
                .putExtra(SafetyReminderScheduler.EXTRA_PLAN_ID, planId)
                .putExtra(SafetyReminderScheduler.EXTRA_KIND, kind)
                .putExtra(SafetyReminderScheduler.EXTRA_DEADLINE, scheduled))
        }
        fun dispatchReplacement() {
            val action = "android.intent.action.MY_PACKAGE_REPLACED"
            dispatch(SafetyBootReceiver(), IntentFilter(action).apply { addDataScheme(scheme) },
                Intent(action, Uri.parse("$scheme://owned")))
        }
        private fun dispatch(receiver: BroadcastReceiver, filter: IntentFilter, intent: Intent) {
            app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            try {
                app.sendBroadcast(intent.setPackage(app.packageName))
                shadowOf(Looper.getMainLooper()).idle()
                val receiverShadow = shadowOf(receiver)
                assertTrue(receiverShadow.wentAsync())
                val pending = requireNotNull(receiverShadow.originalPendingResult)
                assertSame(pending, Shadow.extract<ShadowBroadcastPendingResult>(pending).future.get(10, TimeUnit.SECONDS))
            } finally { app.unregisterReceiver(receiver) }
        }
        fun assertExactPair() {
            val scheduled = shadowOf(alarms).scheduledAlarms
            assertEquals(2, scheduled.size)
            val actual = scheduled.associate { alarm ->
                val saved = shadowOf(requireNotNull(alarm.operation)).savedIntent
                assertEquals("ru.dikora.app.SAFETY_REMINDER", saved.action)
                assertEquals(planId, saved.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID))
                assertEquals(deadline, saved.getLongExtra(SafetyReminderScheduler.EXTRA_DEADLINE, 0L))
                requireNotNull(saved.getStringExtra(SafetyReminderScheduler.EXTRA_KIND)) to alarm.triggerAtTime
            }
            assertEquals(mapOf(SafetyReminderScheduler.WARNING to deadline - 30 * 60 * 1000L,
                SafetyReminderScheduler.DUE to deadline), actual)
            assertTrue(shadowOf(notifications).allNotifications.isEmpty())
        }
        override fun close() {
            assertEquals(0, app.safetyEdits.get()); assertEquals(original, app.ownedRaw())
            assertFalse(markerRoot.exists()); assertFalse(journalFile.exists())
            assertNull(shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID))
            assertEquals(0, LocalRestoreWriteBarrier.instance.state().writers)
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
        }
    }
}
