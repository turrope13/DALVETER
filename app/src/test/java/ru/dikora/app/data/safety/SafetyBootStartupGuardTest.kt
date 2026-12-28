package ru.dikora.app.data.safety

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.net.Uri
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

/** Desired fail-closed actual Boot receiver assertions; synthetic journal/prefs and Robolectric OS shadows.
 * No real boot, alarm, production gate or recovery remedy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = SafetyBootStartupGuardTest.CountingApplication::class)
class SafetyBootStartupGuardTest {
    class CountingApplication : Application() {
        private val prefix = "boot_startup_synthetic_${UUID.randomUUID()}_"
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

    @Test fun cleanJournalActualBootReconcilesCurrentSyntheticPlan() {
        Fixture().use { f ->
            assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, RestoreStartupPolicy.inspect(f.journal).decision)
            f.dispatch()
            f.assertExactShadowAlarmPair()
            assertFalse(File(f.app.filesDir, "restore-operation.state").exists())
            println("SAFETY_GUARD_CLEAN boot actualPrefsOnce=true shadowAlarms2=true exactDeadline=true pendingFinished=true noEdits=true")
        }
    }

    @Test fun preparedJournalActualBootMustNotReadOrRescheduleStalePlan() {
        Fixture().use { f ->
            val prepared = f.journal.transitionForRecovery(f.journal.begin(), RestoreJournalPhase.PREPARED)
            assertEquals(RestoreStartupDecision.PREPARATION_INTERRUPTED, RestoreStartupPolicy.inspect(f.journal).decision)
            f.dispatch()
            assertEquals(prepared, f.journal.readForRecovery())
            f.assertNoStalePlanActions("bootPrepared")
        }
    }

    @Test fun applyingJournalActualBootMustNotReadOrRescheduleStalePlan() {
        Fixture().use { f ->
            val prepared = f.journal.transitionForRecovery(f.journal.begin(), RestoreJournalPhase.PREPARED)
            val applying = f.journal.transitionForRecovery(prepared, RestoreJournalPhase.APPLYING)
            assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, RestoreStartupPolicy.inspect(f.journal).decision)
            f.dispatch()
            assertEquals(applying, f.journal.readForRecovery())
            f.assertNoStalePlanActions("bootApplying")
        }
    }

    @Test fun corruptJournalActualBootMustNotReadOrRescheduleStalePlan() {
        Fixture().use { f ->
            val file = File(f.app.filesDir, "restore-operation.state")
            val corrupt = "synthetic-corrupt".toByteArray()
            assertTrue(file.createNewFile()); file.writeBytes(corrupt)
            assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, RestoreStartupPolicy.inspect(f.journal).decision)
            f.dispatch()
            assertArrayEquals(corrupt, file.readBytes())
            f.assertNoStalePlanActions("bootCorrupt")
        }
    }

    private class Fixture : AutoCloseable {
        val app = RuntimeEnvironment.getApplication() as CountingApplication
        val journal = RestoreOperationJournal(app.filesDir)
        private val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        private val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
        private val receiver = SafetyBootReceiver()
        private val planId = "synthetic-boot-${UUID.randomUUID()}"
        private val deadline = System.currentTimeMillis() + 3_600_000L
        // Test routing only: this unique scheme excludes the manifest's action-only filter.
        // Actual receiver code checks the BOOT_COMPLETED action, not data. No manifest/permission edit.
        private val scheme = "dalveter-synthetic-boot-diagnostic"
        private val original: String
        init {
            assertFalse(File(app.filesDir, "restore-operation.state").exists())
            assertNull(app.ownedRaw())
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(notifications).setNotificationsEnabled(true)
            val result = SharedPreferencesSafetyStorage(app).update { it.copy(plans = listOf(SafetyPlan(
                id = planId, title = "Synthetic boot return plan", type = SafetyTripType.HIKE, returnAt = deadline))) }
            assertTrue(result is SafetyWriteResult.Success)
            original = requireNotNull(app.ownedRaw())
            app.safetyReads.set(0); app.safetyOpens.set(0); app.safetyEdits.set(0)
            assertTrue(shadowOf(notifications).allNotifications.isEmpty())
            assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
            val filter = IntentFilter(Intent.ACTION_BOOT_COMPLETED).apply { addDataScheme(scheme) }
            app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        }

        fun dispatch() {
            val intent = Intent(Intent.ACTION_BOOT_COMPLETED, Uri.parse("$scheme://owned"))
                .setPackage(app.packageName)
            app.sendBroadcast(intent)
            shadowOf(Looper.getMainLooper()).idle()
            val receiverShadow = shadowOf(receiver)
            assertTrue(receiverShadow.wentAsync())
            val pending = requireNotNull(receiverShadow.originalPendingResult)
            val pendingShadow = Shadow.extract<ShadowBroadcastPendingResult>(pending)
            assertSame(pending, pendingShadow.future.get(10, TimeUnit.SECONDS))
        }

        fun assertExactShadowAlarmPair() {
            // Exact one read/open proves this fixture did not accidentally observe a second Boot receiver.
            assertEquals(1, app.safetyOpens.get())
            assertEquals(1, app.safetyReads.get())
            val scheduled = shadowOf(alarms).scheduledAlarms
            assertEquals(2, scheduled.size)
            val byKind = scheduled.associate { alarm ->
                val saved = shadowOf(requireNotNull(alarm.operation)).savedIntent
                assertEquals("ru.dikora.app.SAFETY_REMINDER", saved.action)
                assertEquals(planId, saved.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID))
                assertEquals(deadline, saved.getLongExtra(SafetyReminderScheduler.EXTRA_DEADLINE, 0L))
                requireNotNull(saved.getStringExtra(SafetyReminderScheduler.EXTRA_KIND)) to alarm.triggerAtTime
            }
            assertEquals(mapOf(SafetyReminderScheduler.WARNING to deadline - 30 * 60 * 1000L,
                SafetyReminderScheduler.DUE to deadline), byKind)
            assertTrue(shadowOf(notifications).allNotifications.isEmpty())
        }

        fun assertNoStalePlanActions(case: String) {
            val planAlarms = shadowOf(alarms).scheduledAlarms.count { alarm ->
                alarm.operation?.let { shadowOf(it).savedIntent.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID) == planId } == true
            }
            val planNotices = listOf(SafetyReminderScheduler.WARNING, SafetyReminderScheduler.DUE).count {
                shadowOf(notifications).getNotification("safety:$planId:$it", 0) != null
            }
            val observed = listOf(app.safetyOpens.get(), app.safetyReads.get(), planAlarms, planNotices)
            assertEquals(0, app.safetyEdits.get()); assertEquals(original, app.ownedRaw())
            println("SAFETY_GUARD_OBSERVED $case opens=${observed[0]} reads=${observed[1]} alarms=${observed[2]} notices=${observed[3]} pendingFinished=true noEdits=true")
            assertEquals("Unsafe journal must not read or act on stale Safety plan", listOf(0, 0, 0, 0), observed)
        }
        override fun close() {
            app.unregisterReceiver(receiver)
            assertEquals(0, app.safetyEdits.get())
            assertEquals(original, app.ownedRaw())
        }
    }
}
