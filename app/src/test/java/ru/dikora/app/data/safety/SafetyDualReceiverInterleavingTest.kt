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
import java.util.concurrent.CountDownLatch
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
@Config(sdk = [34], application = SafetyDualReceiverInterleavingTest.CountingApplication::class)
class SafetyDualReceiverInterleavingTest {
    class CountingApplication : Application() {
        private val prefix = "phase3b_synthetic_${UUID.randomUUID()}_"
        val safetyReads = AtomicInteger()
        val safetyOpens = AtomicInteger()
        val safetyEdits = AtomicInteger()
        @Volatile var onRead: ((Int) -> Unit)? = null
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            if (name != SharedPreferencesSafetyStorage.PREFERENCES_NAME) return super.getSharedPreferences(name, mode)
            safetyOpens.incrementAndGet()
            val actual = super.getSharedPreferences(prefix + name, mode)
            return object : SharedPreferences by actual {
                override fun getString(key: String?, defValue: String?): String? {
                    val value = actual.getString(key, defValue)
                    val count = safetyReads.incrementAndGet()
                    onRead?.invoke(count)
                    return value
                }
                override fun edit(): SharedPreferences.Editor {
                    safetyEdits.incrementAndGet(); return actual.edit()
                }
            }
        }
        fun ownedRaw(): String? = super.getSharedPreferences(prefix + SharedPreferencesSafetyStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getString("safety_v1", null)
    }

    @Test fun cleanBootReadHoldsOrdinaryLeaseAndReleasesAfterFinish() {
        Fixture(boot = true).use { it.assertLease("bootLeaseFirst", 1) }
    }
    @Test fun cleanReminderFirstReadMustHoldOrdinaryLeaseAndReleaseAfterFinish() {
        Fixture(boot = false).use { it.assertLease("reminderLeaseFirst", 1) }
    }
    @Test fun cleanReminderFinalReadMustHoldOrdinaryLeaseAndReleaseAfterFinish() {
        Fixture(boot = false).use { it.assertLease("reminderLeaseFinal", 2) }
    }
    @Test fun rawJournalChangeDuringBootReadMustPreventSubsequentAlarmReplacement() {
        Fixture(boot = true).use { it.assertRawChange("bootRawFirst", 1) }
    }
    @Test fun rawJournalChangeDuringReminderFirstReadMustPreventSubsequentDelivery() {
        Fixture(boot = false).use { it.assertRawChange("reminderRawFirst", 1) }
    }
    @Test fun rawJournalChangeDuringReminderFinalReadMustPreventSubsequentDelivery() {
        Fixture(boot = false).use { it.assertRawChange("reminderRawFinal", 2) }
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
        private val planId = "synthetic-phase3b-${UUID.randomUUID()}"
        private val deadline = System.currentTimeMillis() + if (boot) 3_600_000L else -60_000L
        private val scheme = "dalveter-synthetic-phase3b"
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
        private fun startDispatch() {
            val intent = if (boot)
                Intent(Intent.ACTION_BOOT_COMPLETED, Uri.parse("$scheme://owned"))
            else Intent("ru.dikora.app.SAFETY_REMINDER")
                .putExtra(SafetyReminderScheduler.EXTRA_PLAN_ID, planId)
                .putExtra(SafetyReminderScheduler.EXTRA_KIND, SafetyReminderScheduler.DUE)
                .putExtra(SafetyReminderScheduler.EXTRA_DEADLINE, deadline)
            app.sendBroadcast(intent.setPackage(app.packageName))
            shadowOf(Looper.getMainLooper()).idle()
        }
        private fun finishDispatch() {
            val receiverShadow = shadowOf(receiver)
            assertTrue(receiverShadow.wentAsync())
            val pending = requireNotNull(receiverShadow.originalPendingResult)
            val pendingShadow = Shadow.extract<ShadowBroadcastPendingResult>(pending)
            assertSame(pending, pendingShadow.future.get(10, TimeUnit.SECONDS))
        }
        private fun withPausedRead(target: Int, intervene: () -> Unit) {
            val reached = CountDownLatch(1)
            val release = CountDownLatch(1)
            val passed = AtomicInteger()
            app.onRead = { read ->
                if (read == target) {
                    reached.countDown()
                    check(release.await(10, TimeUnit.SECONDS)) { "synthetic callback release timed out" }
                    passed.incrementAndGet()
                }
            }
            try {
                startDispatch()
                assertTrue("Actual Safety read callback not reached", reached.await(5, TimeUnit.SECONDS))
                assertEquals(target, app.safetyReads.get())
                intervene()
            } finally {
                release.countDown()
                try { finishDispatch() } finally { app.onRead = null }
            }
            assertEquals(1, passed.get())
            assertOriginalStorage()
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
            assertEquals(0, LocalRestoreWriteBarrier.instance.state().writers)
        }
        fun assertLease(case: String, target: Int) {
            assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, RestoreStartupPolicy.inspect(journal).decision)
            var denied = false
            withPausedRead(target) {
                val competing = LocalRestoreWriteBarrier.instance.tryExclusive()
                denied = competing == null
                competing?.close()
            }
            // Normal behavior remains legitimate, including actual completion of original effect.
            if (boot) {
                val scheduled = shadowOf(alarms).scheduledAlarms
                assertEquals(3, scheduled.size)
                val byKind = scheduled.mapNotNull { alarm ->
                    val saved = shadowOf(requireNotNull(alarm.operation)).savedIntent
                    if (saved.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID) != planId) null
                    else requireNotNull(saved.getStringExtra(SafetyReminderScheduler.EXTRA_KIND)) to alarm.triggerAtTime
                }.toMap()
                assertEquals(mapOf(SafetyReminderScheduler.WARNING to deadline - 30 * 60 * 1000L,
                    SafetyReminderScheduler.DUE to deadline), byKind)
                assertEquals(originalNotices, noticeSnapshot())
            } else {
                assertNotNull(shadowOf(notifications).getNotification(dueTag, 0))
                assertNull(shadowOf(notifications).getNotification(warningTag, 0))
                assertEquals(originalAlarms, alarmSnapshot())
            }
            assertFalse(journalFile.exists())
            assertFalse(markerRoot.exists())
            assertNull(shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID))
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { assertTrue(it.isHeld()) }
            println("SAFETY_PHASE3B_LEASE $case target=$target denied=$denied afterFinishAvailable=true legitimateEffect=true noEdits=true pendingFinished=true")
            assertTrue("SAFETY_PHASE3B_LEASE_REQUIRED $case", denied)
        }
        fun assertRawChange(case: String, target: Int) {
            assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, RestoreStartupPolicy.inspect(journal).decision)
            var actual: ByteArray? = null
            // Deliberate direct synthetic journal transition bypasses the normal writer barrier.
            // This models an exact controlled interleaving, not impossible raw-write atomicity.
            withPausedRead(target) {
                val preparing = journal.begin()
                val prepared = journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
                assertEquals(prepared, journal.readForRecovery())
                assertEquals(RestoreStartupDecision.PREPARATION_INTERRUPTED, RestoreStartupPolicy.inspect(journal).decision)
                actual = journalFile.readBytes()
            }
            assertArrayEquals(requireNotNull(actual), journalFile.readBytes())
            assertTrue(app.safetyReads.get() >= target) // actual earlier read is acknowledged.
            val alarmUnchanged = originalAlarms == alarmSnapshot()
            val noticesUnchanged = originalNotices == noticeSnapshot()
            val store = SafetyDeferredMarkerStore(app)
            val durable = store.noticeCandidate()
            val markerExists = durable != null && marker.isFile &&
                marker.readText().lineSequence().first().split('|').getOrNull(3) == SafetyDeferredReason.UNSAFE_JOURNAL.name
            val generic = shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID)
            val genericOnly = generic != null && generic.channelId == SafetyDeferredRecoveryNotice.CHANNEL_ID &&
                generic.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() == SafetyDeferredRecoveryNotice.TITLE &&
                durable?.requested == true
            val observed = listOf(alarmUnchanged, noticesUnchanged, markerExists, genericOnly,
                store.status() != SafetyRecoveryStatus.CLEAR)
            println("SAFETY_PHASE3B_RAW $case target=$target reads=${app.safetyReads.get()} alarmsUnchanged=$alarmUnchanged noticesUnchanged=$noticesUnchanged marker=$markerExists generic=$genericOnly unresolved=${observed.last()} pendingFinished=true noEdits=true rawBypass=true")
            assertEquals("SAFETY_PHASE3B_RAW_REQUIRED $case", List(5) { true }, observed)
            assertEquals(3, shadowOf(notifications).allNotifications.size)
            assertEquals(durable, SafetyDeferredMarkerStore(app).noticeCandidate())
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
        override fun close() { app.onRead = null; app.unregisterReceiver(receiver); assertOriginalStorage() }
    }
}
