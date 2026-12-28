package ru.dikora.app.data.safety

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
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

/** Actual registered receivers, owned synthetic prefs/journal and Android shadows only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = SafetyDualReceiverDeferredIntegrationTest.CountingApplication::class)
class SafetyDualReceiverDeferredIntegrationTest {
    class CountingApplication : Application() {
        private val prefix = "phase3a_synthetic_${UUID.randomUUID()}_"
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
                    safetyEdits.incrementAndGet(); return actual.edit()
                }
            }
        }
        fun ownedRaw(): String? = super.getSharedPreferences(prefix + SharedPreferencesSafetyStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getString("safety_v1", null)
    }

    @Test fun preparedBootPreservesExistingPlanEffectsAndCreatesGenericDeferredNotice() {
        Fixture(boot = true).use { f ->
            f.journal.transitionForRecovery(f.journal.begin(), RestoreJournalPhase.PREPARED)
            f.assertBlocked("bootPrepared", SafetyDeferredReason.UNSAFE_JOURNAL, generic = true)
        }
    }

    @Test fun applyingReminderPreservesExistingPlanEffectsAndCreatesGenericDeferredNotice() {
        Fixture(boot = false).use { f ->
            val prepared = f.journal.transitionForRecovery(f.journal.begin(), RestoreJournalPhase.PREPARED)
            f.journal.transitionForRecovery(prepared, RestoreJournalPhase.APPLYING)
            f.assertBlocked("reminderApplying", SafetyDeferredReason.UNSAFE_JOURNAL, generic = true)
        }
    }

    @Test fun deniedNotificationPermissionStillDefersReminderWithoutPlanAccess() {
        Fixture(boot = false).use { f ->
            f.journal.begin()
            shadowOf(f.app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
            assertEquals(android.content.pm.PackageManager.PERMISSION_DENIED,
                f.app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS))
            f.assertBlocked("reminderDenied", SafetyDeferredReason.UNSAFE_JOURNAL, generic = false)
        }
    }

    @Test fun obstructedMarkerRootStillBlocksCorruptBootWithoutChangingEvidence() {
        Fixture(boot = true).use { f ->
            assertTrue(f.journalFile.createNewFile())
            f.journalFile.writeText("synthetic-corrupt-journal")
            assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, RestoreStartupPolicy.inspect(f.journal).decision)
            val obstructed = "synthetic-root-obstruction".toByteArray()
            assertTrue(f.markerRoot.createNewFile()); f.markerRoot.writeBytes(obstructed)
            f.assertBlocked("bootMarkerFault", SafetyDeferredReason.UNKNOWN_JOURNAL, generic = false, fault = true)
            assertArrayEquals(obstructed, f.markerRoot.readBytes())
        }
    }

    @Test fun heldExclusiveLeaseBlocksCleanBootAndRecordsDeferredReason() {
        Fixture(boot = true).use { f ->
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { lease ->
                assertTrue(lease.isHeld())
                assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, RestoreStartupPolicy.inspect(f.journal).decision)
                f.assertBlocked("bootExclusive", SafetyDeferredReason.NORMAL_ADMISSION_UNAVAILABLE, generic = true)
                assertTrue(lease.isHeld())
            }
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
        }
    }

    @Test fun heldExclusiveLeaseBlocksCleanReminderAndRecordsDeferredReason() {
        Fixture(boot = false).use { f ->
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { lease ->
                assertTrue(lease.isHeld())
                assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, RestoreStartupPolicy.inspect(f.journal).decision)
                f.assertBlocked("reminderExclusive", SafetyDeferredReason.NORMAL_ADMISSION_UNAVAILABLE, generic = true)
                assertTrue(lease.isHeld())
            }
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
        }
    }

    @Test fun invalidReminderKindCleanDoesNotTouchPlansOrCreateMarker() {
        Fixture(boot = false).use { f ->
            f.dispatch(invalid = true)
            f.assertInvalid("reminderInvalid")
        }
    }

    @Test fun invalidBootActionCleanDoesNotTouchPlansOrCreateMarker() {
        Fixture(boot = true).use { f ->
            f.dispatch(invalid = true)
            f.assertInvalid("bootInvalid")
        }
    }

    private class Fixture(private val boot: Boolean) : AutoCloseable {
        val app = RuntimeEnvironment.getApplication() as CountingApplication
        val journal = RestoreOperationJournal(app.filesDir)
        val journalFile = File(app.filesDir, "restore-operation.state")
        val markerRoot = File(app.noBackupFilesDir, "safety-deferred-v1")
        private val marker = File(markerRoot, "safety-deferred.state")
        private val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        private val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
        private val receiver: BroadcastReceiver = if (boot) SafetyBootReceiver() else SafetyReminderReceiver()
        private val planId = "synthetic-phase3a-${UUID.randomUUID()}"
        private val deadline = System.currentTimeMillis() + if (boot) 3_600_000L else -60_000L
        private val scheme = "dalveter-synthetic-phase3a"
        private val invalidBootAction = "ru.dikora.app.SYNTHETIC_INVALID_BOOT"
        private val warningTag = "safety:$planId:${SafetyReminderScheduler.WARNING}"
        private val dueTag = "safety:$planId:${SafetyReminderScheduler.DUE}"
        private val sentinelTag = "synthetic-unrelated"
        private val original: String
        private val originalAlarms: List<String>
        private val originalNotices: List<String?>
        init {
            assertFalse(journalFile.exists())
            assertFalse(markerRoot.exists())
            assertNull(app.ownedRaw())
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(notifications).setNotificationsEnabled(true)
            notifications.createNotificationChannel(NotificationChannel(SafetyReminderScheduler.CHANNEL_ID,
                "Synthetic test channel", NotificationManager.IMPORTANCE_DEFAULT))
            val plan = SafetyPlan(id = planId, title = "Synthetic return plan", type = SafetyTripType.HIKE, returnAt = deadline)
            assertTrue(SharedPreferencesSafetyStorage(app).update { it.copy(plans = listOf(plan)) } is SafetyWriteResult.Success)
            original = requireNotNull(app.ownedRaw())
            assertEquals(SafetyReminderState.SCHEDULED_INEXACTLY, SafetyReminderScheduler(app).schedule(plan))
            val preseeded = shadowOf(alarms).scheduledAlarms.toList()
            assertEquals(if (boot) 2 else 1, preseeded.size)
            // Shift actual existing plan alarms to detect replacement/reconciliation, even if the
            // old and recomputed logical deadlines match. Shadow OS only; never fires.
            preseeded.forEach { a -> alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.triggerAtTime + 9876L, requireNotNull(a.operation)) }
            val unrelated = PendingIntent.getBroadcast(app, 41,
                Intent("ru.dikora.app.SYNTHETIC_UNRELATED").setPackage(app.packageName), PendingIntent.FLAG_IMMUTABLE)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 7_200_000L, unrelated)
            fun prior(tag: String, title: String) {
                notifications.notify(tag, 0, Notification.Builder(app, SafetyReminderScheduler.CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).build())
            }
            prior(warningTag, "Synthetic prior warning"); prior(sentinelTag, "Synthetic unrelated notice")
            originalAlarms = alarmSnapshot()
            originalNotices = noticeSnapshot()
            assertEquals(if (boot) 3 else 2, originalAlarms.size)
            assertEquals(listOf("Synthetic prior warning", null, "Synthetic unrelated notice"), originalNotices)
            resetCounters()
            val filter = if (boot) IntentFilter(Intent.ACTION_BOOT_COMPLETED).apply {
                addAction(invalidBootAction); addDataScheme(scheme)
            } else IntentFilter("ru.dikora.app.SAFETY_REMINDER")
            app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        }
        fun dispatch(invalid: Boolean = false) {
            val intent = if (boot)
                Intent(if (invalid) invalidBootAction else Intent.ACTION_BOOT_COMPLETED, Uri.parse("$scheme://owned"))
            else Intent("ru.dikora.app.SAFETY_REMINDER")
                .putExtra(SafetyReminderScheduler.EXTRA_PLAN_ID, planId)
                .putExtra(SafetyReminderScheduler.EXTRA_KIND, if (invalid) "invalid-synthetic-kind" else SafetyReminderScheduler.DUE)
                .putExtra(SafetyReminderScheduler.EXTRA_DEADLINE, deadline)
            app.sendBroadcast(intent.setPackage(app.packageName))
            shadowOf(Looper.getMainLooper()).idle()
            val receiverShadow = shadowOf(receiver)
            if (boot && invalid) { assertFalse(receiverShadow.wentAsync()); return }
            assertTrue(receiverShadow.wentAsync())
            val pending = requireNotNull(receiverShadow.originalPendingResult)
            val pendingShadow = Shadow.extract<ShadowBroadcastPendingResult>(pending)
            assertSame(pending, pendingShadow.future.get(10, TimeUnit.SECONDS))
        }
        fun assertBlocked(case: String, reason: SafetyDeferredReason, generic: Boolean, fault: Boolean = false) {
            val priorJournal = journalFile.takeIf { it.isFile }?.readBytes()
            dispatch()
            if (priorJournal == null) assertFalse(journalFile.exists())
            else assertArrayEquals(priorJournal, journalFile.readBytes())
            assertOriginalStorage()
            val noRead = app.safetyOpens.get() == 0 && app.safetyReads.get() == 0
            val alarmsUnchanged = originalAlarms == alarmSnapshot()
            val planNoticesUnchanged = originalNotices == noticeSnapshot()
            val actual = SafetyDeferredMarkerStore(app)
            val durable = actual.noticeCandidate()
            val reasonMatches = if (fault) markerRoot.isFile && durable == null else
                durable != null && marker.isFile && marker.readText().lineSequence().first().split('|').getOrNull(3) == reason.name
            val actualNotice = shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID)
            val noticeMatches = if (generic) actualNotice != null &&
                actualNotice.channelId == SafetyDeferredRecoveryNotice.CHANNEL_ID &&
                actualNotice.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() == SafetyDeferredRecoveryNotice.TITLE &&
                durable?.requested == true else actualNotice == null && durable?.requested != true
            val statusPending = actual.status() != SafetyRecoveryStatus.CLEAR
            val observed = listOf(noRead, alarmsUnchanged, planNoticesUnchanged, reasonMatches, noticeMatches, statusPending)
            println("SAFETY_PHASE3A_OBSERVED $case opens=${app.safetyOpens.get()} reads=${app.safetyReads.get()} alarmsUnchanged=$alarmsUnchanged planNoticesUnchanged=$planNoticesUnchanged marker=$reasonMatches notice=$noticeMatches unresolved=$statusPending pendingFinished=true noEdits=true journalUnchanged=true")
            assertEquals("SAFETY_PHASE3A_REQUIRED $case", List(6) { true }, observed)
            assertEquals(2 + (if (generic) 1 else 0), shadowOf(notifications).allNotifications.size)
            if (!fault) {
                assertNotNull(durable)
                assertEquals(durable, SafetyDeferredMarkerStore(app).noticeCandidate())
                assertEquals(SafetyRecoveryStatus.PENDING, actual.status())
            }
        }
        fun assertInvalid(case: String) {
            assertOriginalStorage()
            assertEquals(0, app.safetyOpens.get()); assertEquals(0, app.safetyReads.get())
            assertEquals(originalAlarms, alarmSnapshot())
            assertEquals(originalNotices, noticeSnapshot())
            assertFalse(markerRoot.exists()); assertFalse(journalFile.exists())
            assertNull(shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID))
            println("SAFETY_PHASE3A_INVALID $case noPlanAccess=true sentinelUnchanged=true noMarker=true")
        }
        private fun alarmSnapshot(): List<String> = shadowOf(alarms).scheduledAlarms.map { alarm ->
            val saved = shadowOf(requireNotNull(alarm.operation)).savedIntent
            listOf(saved.action, saved.dataString, saved.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID),
                saved.getStringExtra(SafetyReminderScheduler.EXTRA_KIND),
                saved.getLongExtra(SafetyReminderScheduler.EXTRA_DEADLINE, 0L), alarm.triggerAtTime).joinToString("|")
        }.sorted()
        private fun noticeSnapshot() = listOf(warningTag, dueTag, sentinelTag).map {
            shadowOf(notifications).getNotification(it, 0)?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        }
        private fun resetCounters() { app.safetyReads.set(0); app.safetyOpens.set(0); app.safetyEdits.set(0) }
        private fun assertOriginalStorage() {
            assertEquals(0, app.safetyEdits.get()); assertEquals(original, app.ownedRaw())
        }
        override fun close() { app.unregisterReceiver(receiver); assertOriginalStorage() }
    }
}
