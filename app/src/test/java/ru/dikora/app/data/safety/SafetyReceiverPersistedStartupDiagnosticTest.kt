package ru.dikora.app.data.safety

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Looper
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowBroadcastPendingResult
import ru.dikora.app.data.backup.*

/** Actual Android-code receiver under Robolectric, synthetic owned prefs/journal and shadow OS only.
 * Observes existing behavior; pending/corrupt delivery is a reproduced gap, NOT desired acceptance. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = SafetyReceiverPersistedStartupDiagnosticTest.CountingApplication::class)
class SafetyReceiverPersistedStartupDiagnosticTest {
    class CountingApplication : Application() {
        private val prefix = "startup_diagnostic_${UUID.randomUUID()}_"
        val safetyReads = AtomicInteger()
        val safetyOpens = AtomicInteger()
        val safetyEdits = AtomicInteger()
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            if (name != SharedPreferencesSafetyStorage.PREFERENCES_NAME) return super.getSharedPreferences(name, mode)
            safetyOpens.incrementAndGet()
            val actual = super.getSharedPreferences(prefix + name, mode)
            return object : SharedPreferences by actual {
                override fun getString(key: String?, defValue: String?): String? {
                    safetyReads.incrementAndGet()
                    return actual.getString(key, defValue)
                }
                override fun edit(): SharedPreferences.Editor {
                    safetyEdits.incrementAndGet()
                    return actual.edit()
                }
            }
        }
        fun ownedRaw(): String? = super.getSharedPreferences(prefix + SharedPreferencesSafetyStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getString("safety_v1", null)
    }

    @Test fun cleanJournalActualDueReceiverDeliversValidSyntheticReminder() {
        Fixture(future = false).use { f ->
            assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, RestoreStartupPolicy.inspect(f.journal).decision)
            f.dispatch()
            f.assertDelivered()
            println("SAFETY_RECEIVER_CLEAN_DUE actualPrefs=true shadowNotification=true pendingFinished=true noEdits=true")
        }
    }

    @Test fun pendingApplyingJournalActualDueReceiverStillReadsAndDelivers() {
        Fixture(future = false).use { f ->
            val start = f.journal.begin()
            val prepared = f.journal.transitionForRecovery(start, RestoreJournalPhase.PREPARED)
            val applying = f.journal.transitionForRecovery(prepared, RestoreJournalPhase.APPLYING)
            assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, RestoreStartupPolicy.inspect(f.journal).decision)
            f.dispatch()
            f.assertDelivered()
            assertEquals(applying, f.journal.readForRecovery())
            println("SAFETY_RECEIVER_PENDING_DUE_GAP actualPrefs=true shadowNotification=true pendingFinished=true noEdits=true")
        }
    }

    @Test fun corruptJournalActualDueReceiverStillReadsAndDelivers() {
        Fixture(future = false).use { f ->
            val file = File(f.app.filesDir, "restore-operation.state")
            val corrupt = "synthetic-corrupt".toByteArray()
            assertTrue(file.createNewFile()); file.writeBytes(corrupt)
            assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, RestoreStartupPolicy.inspect(f.journal).decision)
            f.dispatch()
            f.assertDelivered()
            assertArrayEquals(corrupt, file.readBytes())
            println("SAFETY_RECEIVER_CORRUPT_DUE_GAP actualPrefs=true shadowNotification=true pendingFinished=true noEdits=true")
        }
    }

    @Test fun pendingPreparedJournalActualEarlyDueReceiverStillReadsAndReschedules() {
        Fixture(future = true).use { f ->
            val prepared = f.journal.transitionForRecovery(f.journal.begin(), RestoreJournalPhase.PREPARED)
            assertEquals(RestoreStartupDecision.PREPARATION_INTERRUPTED, RestoreStartupPolicy.inspect(f.journal).decision)
            f.dispatch()
            assertTrue(f.app.safetyOpens.get() > 0 && f.app.safetyReads.get() > 0)
            assertNull(shadowOf(f.notifications).getNotification(f.tag, 0))
            assertEquals(2, shadowOf(f.alarms).scheduledAlarms.size)
            assertTrue(shadowOf(f.alarms).scheduledAlarms.any { it.triggerAtTime == f.deadline })
            assertEquals(prepared, f.journal.readForRecovery())
            println("SAFETY_RECEIVER_PENDING_EARLY_GAP actualPrefs=true shadowAlarms2=true noNotification=true pendingFinished=true noEdits=true")
        }
    }

    private class Fixture(future: Boolean) : AutoCloseable {
        val app = RuntimeEnvironment.getApplication() as CountingApplication
        val journal = RestoreOperationJournal(app.filesDir)
        val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
        val receiver = SafetyReminderReceiver()
        private val planId = "synthetic-startup-${UUID.randomUUID()}"
        val deadline = System.currentTimeMillis() + if (future) 3_600_000L else -60_000L
        val tag = "safety:$planId:${SafetyReminderScheduler.DUE}"
        private val original: String
        init {
            assertFalse(File(app.filesDir, "restore-operation.state").exists())
            assertNull(app.ownedRaw())
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(notifications).setNotificationsEnabled(true)
            notifications.createNotificationChannel(NotificationChannel(SafetyReminderScheduler.CHANNEL_ID,
                "Synthetic test channel", NotificationManager.IMPORTANCE_DEFAULT))
            val storage = SharedPreferencesSafetyStorage(app)
            val result = storage.update { it.copy(plans = listOf(SafetyPlan(id = planId, title = "Synthetic return plan",
                type = SafetyTripType.HIKE, returnAt = deadline))) }
            assertTrue(result is SafetyWriteResult.Success)
            original = requireNotNull(app.ownedRaw())
            app.safetyReads.set(0); app.safetyOpens.set(0); app.safetyEdits.set(0)
            assertTrue(shadowOf(notifications).allNotifications.isEmpty())
            assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
            app.registerReceiver(receiver, IntentFilter("ru.dikora.app.SAFETY_REMINDER"), Context.RECEIVER_NOT_EXPORTED)
        }
        fun dispatch() {
            val intent = Intent("ru.dikora.app.SAFETY_REMINDER").setPackage(app.packageName)
                .putExtra(SafetyReminderScheduler.EXTRA_PLAN_ID, planId)
                .putExtra(SafetyReminderScheduler.EXTRA_KIND, SafetyReminderScheduler.DUE)
                .putExtra(SafetyReminderScheduler.EXTRA_DEADLINE, deadline)
            app.sendBroadcast(intent)
            shadowOf(Looper.getMainLooper()).idle()
            val receiverShadow = shadowOf(receiver)
            assertTrue(receiverShadow.wentAsync())
            val pending = requireNotNull(receiverShadow.originalPendingResult)
            val pendingShadow = Shadow.extract<ShadowBroadcastPendingResult>(pending)
            assertSame(pending, pendingShadow.future.get(10, TimeUnit.SECONDS))
        }
        fun assertDelivered() {
            assertTrue(app.safetyOpens.get() > 0 && app.safetyReads.get() > 0)
            assertNotNull(shadowOf(notifications).getNotification(tag, 0))
            assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
        }
        override fun close() {
            app.unregisterReceiver(receiver)
            assertEquals(0, app.safetyEdits.get())
            assertEquals(original, app.ownedRaw())
        }
    }
}
