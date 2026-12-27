package ru.dikora.app.data.safety

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.dikora.app.data.backup.*

/** Owned actual current Safety prefs, controlled fault hooks and OS shadows only. No restore. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = SafetyDeferredCurrentPlanReconcilerFaultTest.CountingApplication::class)
class SafetyDeferredCurrentPlanReconcilerFaultTest {
    class CountingApplication : Application() {
        private val prefix = "phase4b2_synthetic_${UUID.randomUUID()}_"
        val safetyOpens = AtomicInteger()
        val safetyReads = AtomicInteger()
        val safetyEdits = AtomicInteger()
        val fixtureWriterEdits = AtomicInteger()
        @Volatile var onRead: ((Int) -> Unit)? = null
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            if (name != SharedPreferencesSafetyStorage.PREFERENCES_NAME) return super.getSharedPreferences(name, mode)
            safetyOpens.incrementAndGet()
            val actual = super.getSharedPreferences(prefix + name, mode)
            return object : SharedPreferences by actual {
                override fun getString(key: String?, defValue: String?): String? {
                    val raw = actual.getString(key, defValue)
                    val read = safetyReads.incrementAndGet()
                    onRead?.invoke(read)
                    return raw
                }
                override fun edit(): SharedPreferences.Editor {
                    if (Thread.currentThread().name == "synthetic-competing-safety-writer")
                        fixtureWriterEdits.incrementAndGet() else safetyEdits.incrementAndGet()
                    return actual.edit()
                }
            }
        }
        private fun owned() = super.getSharedPreferences(prefix + SharedPreferencesSafetyStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        fun ownedRaw(): String? = owned().getString("safety_v1", null)
        fun setOwnedRaw(raw: String) { assertTrue(owned().edit().putString("safety_v1", raw).commit()) }
    }

    @Test fun globalNotificationsDisabledBeforeActiveCancellationPreservesKnownEffects() {
        Fixture().use { f ->
            val plan = f.plan("global")
            f.replace(listOf(plan)); f.seedRealPlanEffects(plan); f.terminalPending()
            shadowOf(f.notifications).setNotificationsEnabled(false)
            assertFalse(f.notifications.areNotificationsEnabled())
            f.assertPermissionGate("globalDisabled")
        }
    }

    @Test fun disabledSafetyChannelBeforeActiveCancellationPreservesKnownEffects() {
        Fixture(channelBlocked = true).use { f ->
            val plan = f.plan("channel")
            f.replace(listOf(plan))
            // Actual Android shadow preexisting known plan alarms, deliberately seeded via the
            // exact production PI identities while the dedicated channel is disabled. This is
            // fixture-owned prior state, NOT a successful scheduler/recovery result.
            f.seedKnownAlarmSentinels(plan)
            f.terminalPending()
            assertEquals(NotificationManager.IMPORTANCE_NONE,
                f.notifications.getNotificationChannel(SafetyReminderScheduler.CHANNEL_ID).importance)
            assertEquals(2, f.planAlarms().size)
            f.assertPermissionGate("channelBlocked")
        }
    }

    @Test fun firstRegistrationServiceFailureLeavesPendingAndNoConfirmedReceipt() {
        Fixture().use { f ->
            val plan = f.plan("first-registration")
            f.replace(listOf(plan)); f.terminalPending()
            val beforeAlarms = f.alarmSnapshot(); val beforeNotices = f.noticeSnapshot()
            val hits = AtomicInteger()
            val wrapped = f.withAlarmServiceFault {
                if (f.inScheduler("scheduleAlarm") && hits.get() == 0) { hits.incrementAndGet(); true } else false
            }
            val actual = f.attempt(wrapped)
            assertEquals(SafetyCurrentReconciliationOutcome.UNRESOLVED, actual)
            f.assertEvidenceUnchanged()
            if (hits.get() == 0) { assertEquals(beforeAlarms, f.alarmSnapshot()); assertEquals(beforeNotices, f.noticeSnapshot()) }
            println("SAFETY_PHASE4B2_FAULT_OBSERVED firstRegistration hookHits=${hits.get()} reads=${f.app.safetyReads.get()} markerPending=true noWorkerEdits=true")
            assertTrue("SAFETY_PHASE4B2_HOOK_UNAVAILABLE firstRegistration", hits.get() == 1)
            assertTrue(f.app.safetyReads.get() > 0)
            assertTrue(f.planAlarms().isEmpty())
        }
    }

    @Test fun laterPlanPartialRegistrationFailureCannotBeHiddenByEarlierSuccessfulPlan() {
        Fixture().use { f ->
            val first = f.plan("first-plan")
            val later = f.plan("later-plan", 7_200_000L)
            f.replace(listOf(first, later)); f.terminalPending()
            val beforeAlarms = f.alarmSnapshot(); val beforeNotices = f.noticeSnapshot()
            val hits = AtomicInteger()
            val actualPartialObserved = AtomicBoolean()
            val wrapped = f.withAlarmServiceFault {
                val firstKinds = f.kinds(first.id)
                val laterKinds = f.kinds(later.id)
                if (f.inScheduler("scheduleAlarm") &&
                    firstKinds == setOf(SafetyReminderScheduler.WARNING, SafetyReminderScheduler.DUE) &&
                    laterKinds == setOf(SafetyReminderScheduler.WARNING)) {
                    actualPartialObserved.set(true); hits.incrementAndGet(); true
                } else false
            }
            val actual = f.attempt(wrapped)
            assertEquals(SafetyCurrentReconciliationOutcome.UNRESOLVED, actual)
            f.assertEvidenceUnchanged()
            if (hits.get() == 0) { assertEquals(beforeAlarms, f.alarmSnapshot()); assertEquals(beforeNotices, f.noticeSnapshot()) }
            println("SAFETY_PHASE4B2_FAULT_OBSERVED laterPartial hookHits=${hits.get()} reads=${f.app.safetyReads.get()} realPartial=${actualPartialObserved.get()} markerPending=true noWorkerEdits=true")
            assertTrue("SAFETY_PHASE4B2_HOOK_UNAVAILABLE laterPartial", hits.get() > 0 && actualPartialObserved.get())
            assertTrue(f.app.safetyReads.get() > 0)
            // Cleanup may alter partial requests; no rollback claim. The actually observed
            // complete first pair and later warning before injection cannot be hidden by aggregate success.
        }
    }

    @Test fun knownCurrentCancellationServiceFailureLeavesPendingAndPreservesAlarm() {
        Fixture().use { f ->
            val plan = f.plan("cancel-failure")
            f.replace(listOf(plan)); f.seedRealPlanEffects(plan); f.terminalPending()
            val before = f.alarmSnapshot()
            val hits = AtomicInteger()
            val wrapped = f.withAlarmServiceFault {
                if (f.inScheduler("cancelAlarms")) { hits.incrementAndGet(); true } else false
            }
            val actual = f.attempt(wrapped)
            assertEquals(SafetyCurrentReconciliationOutcome.UNRESOLVED, actual)
            f.assertEvidenceUnchanged()
            assertEquals(before, f.alarmSnapshot())
            println("SAFETY_PHASE4B2_FAULT_OBSERVED cancelFailure hookHits=${hits.get()} reads=${f.app.safetyReads.get()} markerPending=true noWorkerEdits=true")
            assertTrue("SAFETY_PHASE4B2_HOOK_UNAVAILABLE cancelFailure", hits.get() > 0)
            assertTrue(f.app.safetyReads.get() > 0)
        }
    }

    @Test fun strictUnreadableCurrentSnapshotLeavesPendingWithoutOsActions() {
        Fixture().use { f ->
            f.replace(listOf(f.plan("strict-storage"))); f.terminalPending()
            // Unknown field is genuinely readable by the existing normal load, but recovery
            // must not confirm an incomplete schema. Then test malformed bytes separately.
            val unknown = JSONObject(requireNotNull(f.app.ownedRaw())).put("syntheticUnknownRecoveryField", true).toString()
            f.app.setOwnedRaw(unknown)
            assertTrue(SharedPreferencesSafetyStorage(f.app).load() is SafetyLoadResult.Success)
            f.pinEvidence()
            f.assertStorageDenied("unknownSchema")
            val malformed = "{synthetic-invalid"
            f.app.setOwnedRaw(malformed)
            assertTrue(SharedPreferencesSafetyStorage(f.app).load() is SafetyLoadResult.Failure)
            f.pinEvidence()
            f.assertStorageDenied("malformedStorage")
        }
    }

    @Test fun rawJournalTransitionDuringActualCurrentReadDeniesSubsequentEffects() {
        Fixture().use { f ->
            f.replace(listOf(f.plan("raw-journal"))); f.terminalPending()
            val oldTerminal = requireNotNull(f.journal.readForRecovery())
            val beforeAlarms = f.alarmSnapshot(); val beforeNotice = f.noticeSnapshot()
            var induced: RestoreOperationJournal.Record? = null
            var inducedBytes: ByteArray? = null
            f.app.onRead = { read ->
                if (read == 1) {
                    assertEquals(oldTerminal, f.journal.readForRecovery())
                    induced = f.journal.begin()
                    inducedBytes = f.journalFile.readBytes()
                }
            }
            val actual = try { f.attempt() } finally { f.app.onRead = null }
            assertEquals(SafetyCurrentReconciliationOutcome.UNRESOLVED, actual)
            assertEquals(beforeAlarms, f.alarmSnapshot()); assertEquals(beforeNotice, f.noticeSnapshot())
            f.assertMarkerAndStorageUnchanged()
            if (induced == null) f.assertJournalAndStorageUnchanged()
            println("SAFETY_PHASE4B2_DRIFT_OBSERVED journalDrift hookReached=${induced != null} reads=${f.app.safetyReads.get()} noEffects=true markerPending=true")
            assertTrue("SAFETY_PHASE4B2_HOOK_UNAVAILABLE journalDrift", induced != null)
            assertEquals(RestoreJournalPhase.PREPARING, induced!!.state)
            assertEquals(induced, f.journal.readForRecovery())
            assertArrayEquals(requireNotNull(inducedBytes), f.journalFile.readBytes())
        }
    }

    @Test fun rawMarkerDriftDuringActualCurrentReadDeniesSubsequentEffects() {
        Fixture().use { f ->
            f.replace(listOf(f.plan("raw-marker"))); f.terminalPending()
            val beforeAlarms = f.alarmSnapshot(); val beforeNotice = f.noticeSnapshot()
            val corrupt = "synthetic-worker-marker-drift".toByteArray()
            val reached = AtomicBoolean()
            f.app.onRead = { read -> if (read == 1) {
                f.marker.writeBytes(corrupt); reached.set(true)
            } }
            val actual = try { f.attempt() } finally { f.app.onRead = null }
            assertEquals(SafetyCurrentReconciliationOutcome.UNRESOLVED, actual)
            assertEquals(beforeAlarms, f.alarmSnapshot()); assertEquals(beforeNotice, f.noticeSnapshot())
            f.assertJournalAndStorageUnchanged()
            if (!reached.get()) f.assertMarkerAndStorageUnchanged()
            println("SAFETY_PHASE4B2_DRIFT_OBSERVED markerDrift hookReached=${reached.get()} reads=${f.app.safetyReads.get()} noEffects=true unresolved=true")
            assertTrue("SAFETY_PHASE4B2_HOOK_UNAVAILABLE markerDrift", reached.get())
            assertArrayEquals(corrupt, f.marker.readBytes())
            assertNotEquals(SafetyRecoveryStatus.CLEAR, f.store.status())
        }
    }

    @Test fun actualConcurrentSafetyUpdateCannotEnterTransformBeforeRecoveryEffectsUnderStorageLock() {
        Fixture().use { f ->
            val plan = f.plan("stable-lock")
            f.replace(listOf(plan)); f.terminalPending()
            val beforeAlarms = f.alarmSnapshot(); val beforeNotices = f.noticeSnapshot()
            val reached = CountDownLatch(1)
            val release = CountDownLatch(1)
            val transformEntered = CountDownLatch(1)
            val transformSawEffects = AtomicBoolean()
            f.reset()
            f.app.onRead = { read -> if (read == 1) {
                reached.countDown()
                check(release.await(10, TimeUnit.SECONDS)) { "synthetic current read release timed out" }
            } }
            val task = FutureTask { SafetyDeferredCurrentPlanReconciler(f.app).attempt(f.generation) }
            val thread = Thread(task, "synthetic-recovery-worker").apply { isDaemon = true; start() }
            val update = FutureTask {
                SharedPreferencesSafetyStorage(f.app).update { before ->
                    transformSawEffects.set(f.kinds(plan.id) == setOf(SafetyReminderScheduler.WARNING, SafetyReminderScheduler.DUE))
                    transformEntered.countDown()
                    before.copy(plans = before.plans.map { it.copy(notes = "Synthetic later edit") })
                }
            }
            val writer = Thread(update, "synthetic-competing-safety-writer").apply { isDaemon = true }
            var writerStarted = false
            try {
                repeat(250) {
                    if (reached.count > 0 && !task.isDone) reached.await(20, TimeUnit.MILLISECONDS)
                }
                val actualRead = reached.count == 0L
                if (!actualRead) {
                    assertTrue(task.isDone)
                    assertEquals(SafetyCurrentReconciliationOutcome.UNRESOLVED, task.get(5, TimeUnit.SECONDS))
                    f.assertEvidenceUnchanged()
                    assertEquals(beforeAlarms, f.alarmSnapshot()); assertEquals(beforeNotices, f.noticeSnapshot())
                }
                println("SAFETY_PHASE4B2_LOCK_OBSERVED actualRead=$actualRead workerEdits=${f.app.safetyEdits.get()} markerPending=true")
                assertTrue("SAFETY_PHASE4B2_HOOK_UNAVAILABLE stableStorageLock", actualRead)
                writer.start(); writerStarted = true
                repeat(250) {
                    if (LocalRestoreWriteBarrier.instance.state().writers < 2 && !update.isDone && transformEntered.count > 0)
                        transformEntered.await(20, TimeUnit.MILLISECONDS)
                }
                assertTrue(LocalRestoreWriteBarrier.instance.state().writers >= 2)
                assertEquals(1L, transformEntered.count)
                release.countDown()
                assertEquals(SafetyCurrentReconciliationOutcome.CURRENT_REQUESTS_VERIFIED, task.get(10, TimeUnit.SECONDS))
                assertTrue(update.get(10, TimeUnit.SECONDS) is SafetyWriteResult.Success)
                assertTrue(transformSawEffects.get())
                assertEquals(0, f.app.safetyEdits.get()); assertEquals(1, f.app.fixtureWriterEdits.get())
                f.assertJournalAndMarkerUnchanged()
                assertNotEquals(f.rawBefore, f.app.ownedRaw())
                assertEquals(SafetyRecoveryStatus.PENDING, f.store.status())
                println("SAFETY_PHASE4B2_LOCK_VERIFIED competingWriterWaited=true actualEffectsBeforeTransform=true laterEdit=true markerPending=true")
            } finally {
                release.countDown(); f.app.onRead = null
                task.cancel(true); thread.join(5000)
                if (writerStarted) { update.cancel(true); writer.join(5000) }
            }
            assertFalse(thread.isAlive)
            assertFalse(writer.isAlive)
        }
    }

    private class Fixture(channelBlocked: Boolean = false) : AutoCloseable {
        val app = RuntimeEnvironment.getApplication() as CountingApplication
        val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
        val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        val journal = RestoreOperationJournal(app.filesDir)
        val journalFile = File(app.filesDir, "restore-operation.state")
        private val markerRoot = File(app.noBackupFilesDir, "safety-deferred-v1")
        val marker = File(markerRoot, "safety-deferred.state")
        val store = SafetyDeferredMarkerStore(app)
        lateinit var generation: UUID
        var rawBefore: String? = null
            private set
        private lateinit var markerBefore: ByteArray
        private lateinit var journalBefore: ByteArray
        private var genericBefore: Notification? = null
        private val sentinelTag = "synthetic-worker-fault-unrelated"
        private val sentinelAction = "ru.dikora.app.SYNTHETIC_WORKER_FAULT_UNRELATED"
        private val sentinelChannel = "synthetic-worker-fault-channel"
        private val knownIds = mutableSetOf<String>()
        init {
            assertFalse(journalFile.exists()); assertFalse(markerRoot.exists()); assertNull(app.ownedRaw())
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(notifications).setNotificationsEnabled(true)
            notifications.createNotificationChannel(NotificationChannel(SafetyReminderScheduler.CHANNEL_ID,
                "Synthetic normal channel", if (channelBlocked) NotificationManager.IMPORTANCE_NONE else NotificationManager.IMPORTANCE_DEFAULT))
            notifications.createNotificationChannel(NotificationChannel(sentinelChannel, "Synthetic unrelated channel", NotificationManager.IMPORTANCE_DEFAULT))
            val unrelated = PendingIntent.getBroadcast(app, 42,
                Intent(sentinelAction).setPackage(app.packageName), PendingIntent.FLAG_IMMUTABLE)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 9_000_000L, unrelated)
            notifications.notify(sentinelTag, 0, Notification.Builder(app, sentinelChannel)
                .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Synthetic unrelated").build())
        }
        fun plan(prefix: String, delta: Long = 3_600_000L) = SafetyPlan(id = "synthetic-$prefix-${UUID.randomUUID()}",
            title = "Synthetic current plan", type = SafetyTripType.HIKE, returnAt = System.currentTimeMillis() + delta)
            .also { knownIds.add(it.id) }
        fun replace(plans: List<SafetyPlan>) {
            assertTrue(SharedPreferencesSafetyStorage(app).update { it.copy(plans = plans) } is SafetyWriteResult.Success)
            assertEquals(plans, requireNotNull((SharedPreferencesSafetyStorage(app).load() as? SafetyLoadResult.Success)?.snapshot).plans)
            reset()
        }
        fun terminalPending() {
            journal.begin()
            assertEquals(SafetyDeferredMarkOutcome.CREATED, store.mark(SafetyDeferredReason.UNSAFE_JOURNAL))
            val terminal = RestoreStartupPolicy.abortInterruptedPreparation(journal, RestoreStartupPolicy.inspect(journal))
            assertEquals(RestoreJournalPhase.ABORTED, terminal.state)
            assertEquals(terminal, journal.readForRecovery())
            assertEquals(SafetyRecoveryNoticeOutcome.REQUESTED, SafetyDeferredRecoveryNotice(app).request())
            generation = requireNotNull(store.noticeCandidate()).generation
            assertEquals(SafetyRecoveryStatus.PENDING, store.status())
            pinEvidence()
        }
        fun pinEvidence() {
            rawBefore = app.ownedRaw(); markerBefore = marker.readBytes(); journalBefore = journalFile.readBytes()
            genericBefore = requireNotNull(shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID))
            reset()
        }
        fun reset() { app.safetyOpens.set(0); app.safetyReads.set(0); app.safetyEdits.set(0); app.fixtureWriterEdits.set(0) }
        fun inScheduler(method: String) = Thread.currentThread().stackTrace.any {
            it.className == SafetyReminderScheduler::class.java.name && it.methodName == method
        }
        fun withAlarmServiceFault(fault: () -> Boolean): Context = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getSystemService(name: String): Any? =
                if (name == Context.ALARM_SERVICE && fault()) null else super.getSystemService(name)
        }
        fun seedRealPlanEffects(plan: SafetyPlan) {
            assertEquals(SafetyReminderState.SCHEDULED_INEXACTLY, SafetyReminderScheduler(app).schedule(plan))
            assertEquals(setOf(SafetyReminderScheduler.WARNING, SafetyReminderScheduler.DUE), kinds(plan.id))
            for (kind in listOf(SafetyReminderScheduler.WARNING, SafetyReminderScheduler.DUE)) {
                notifications.notify("safety:${plan.id}:$kind", 0, Notification.Builder(app, SafetyReminderScheduler.CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Synthetic prior $kind").build())
            }
            reset()
        }
        fun seedKnownAlarmSentinels(plan: SafetyPlan) {
            val deadline = requireNotNull(plan.returnAt)
            for ((kind, at) in listOf(SafetyReminderScheduler.WARNING to deadline - 30 * 60 * 1000L,
                SafetyReminderScheduler.DUE to deadline)) {
                val intent = Intent(app, SafetyReminderReceiver::class.java).apply {
                    action = "ru.dikora.app.SAFETY_REMINDER"
                    data = Uri.parse("dikora-safety://reminder/${Uri.encode(plan.id)}/$kind")
                    putExtra(SafetyReminderScheduler.EXTRA_PLAN_ID, plan.id)
                    putExtra(SafetyReminderScheduler.EXTRA_KIND, kind)
                    putExtra(SafetyReminderScheduler.EXTRA_DEADLINE, deadline)
                }
                val pi = PendingIntent.getBroadcast(app, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at + 9876L, pi)
            }
            assertEquals(setOf(SafetyReminderScheduler.WARNING, SafetyReminderScheduler.DUE), kinds(plan.id))
        }
        data class AlarmObserved(val action: String?, val id: String?, val kind: String?, val deadline: Long, val at: Long)
        fun alarmSnapshot(): List<AlarmObserved> = shadowOf(alarms).scheduledAlarms.map { alarm ->
            val saved = shadowOf(requireNotNull(alarm.operation)).savedIntent
            AlarmObserved(saved.action, saved.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID),
                saved.getStringExtra(SafetyReminderScheduler.EXTRA_KIND),
                saved.getLongExtra(SafetyReminderScheduler.EXTRA_DEADLINE, 0L), alarm.triggerAtTime)
        }.sortedWith(compareBy({ it.action.orEmpty() }, { it.id.orEmpty() }, { it.kind.orEmpty() }, { it.deadline }, { it.at }))
        fun planAlarms() = alarmSnapshot().filter { it.id != null }
        fun kinds(id: String) = planAlarms().filter { it.id == id }.mapNotNull { it.kind }.toSet()
        fun noticeSnapshot() = buildMap {
            put(sentinelTag, title(shadowOf(notifications).getNotification(sentinelTag, 0)))
            put(SafetyDeferredRecoveryNotice.TAG, title(shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID)))
            for (id in knownIds) for (kind in listOf(SafetyReminderScheduler.WARNING, SafetyReminderScheduler.DUE)) {
                val tag = "safety:$id:$kind"
                put(tag, title(shadowOf(notifications).getNotification(tag, 0)))
            }
        }
        private fun title(value: Notification?) = value?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        fun attempt(context: Context = app): SafetyCurrentReconciliationOutcome {
            val sentinelAlarm = alarmSnapshot().single { it.action == sentinelAction }
            val sentinelNotice = title(shadowOf(notifications).getNotification(sentinelTag, 0))
            reset()
            val actual = SafetyDeferredCurrentPlanReconciler(context).attempt(generation)
            assertEquals(sentinelAlarm, alarmSnapshot().single { it.action == sentinelAction })
            assertEquals(sentinelNotice, title(shadowOf(notifications).getNotification(sentinelTag, 0)))
            assertSame(genericBefore, shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID))
            assertEquals(0, app.safetyEdits.get()); assertEquals(0, app.fixtureWriterEdits.get())
            assertEquals(0, LocalRestoreWriteBarrier.instance.state().writers)
            return actual
        }
        fun assertPermissionGate(case: String) {
            val before = alarmSnapshot(); val notices = noticeSnapshot()
            assertEquals(SafetyCurrentReconciliationOutcome.UNRESOLVED, attempt())
            assertEquals(before, alarmSnapshot()); assertEquals(notices, noticeSnapshot())
            assertEvidenceUnchanged()
            println("SAFETY_PHASE4B2_PERMISSION_OBSERVED $case opens=${app.safetyOpens.get()} reads=${app.safetyReads.get()} priorEffectsUnchanged=true markerPending=true")
            assertTrue("SAFETY_PHASE4B2_READ_UNAVAILABLE $case", app.safetyOpens.get() > 0 && app.safetyReads.get() > 0)
        }
        fun assertStorageDenied(case: String) {
            val before = alarmSnapshot(); val notices = noticeSnapshot()
            assertEquals(SafetyCurrentReconciliationOutcome.UNRESOLVED, attempt())
            assertEquals(before, alarmSnapshot()); assertEquals(notices, noticeSnapshot())
            assertEvidenceUnchanged()
            println("SAFETY_PHASE4B2_STORAGE_OBSERVED $case opens=${app.safetyOpens.get()} reads=${app.safetyReads.get()} noEffects=true markerPending=true")
            assertTrue("SAFETY_PHASE4B2_READ_UNAVAILABLE $case", app.safetyOpens.get() > 0 && app.safetyReads.get() > 0)
        }
        fun assertJournalAndMarkerUnchanged() {
            assertArrayEquals(journalBefore, journalFile.readBytes())
            assertArrayEquals(markerBefore, marker.readBytes())
            assertEquals(setOf(marker.name), markerRoot.list()!!.toSet())
            assertSame(genericBefore, shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID))
        }
        fun assertEvidenceUnchanged() {
            assertJournalAndMarkerUnchanged(); assertEquals(rawBefore, app.ownedRaw())
            assertEquals(SafetyRecoveryStatus.PENDING, store.status())
        }
        fun assertMarkerAndStorageUnchanged() { assertArrayEquals(markerBefore, marker.readBytes()); assertEquals(rawBefore, app.ownedRaw()) }
        fun assertJournalAndStorageUnchanged() { assertArrayEquals(journalBefore, journalFile.readBytes()); assertEquals(rawBefore, app.ownedRaw()) }
        override fun close() {
            app.onRead = null
            assertEquals(0, app.safetyEdits.get())
            assertEquals(0, LocalRestoreWriteBarrier.instance.state().writers)
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
        }
    }
}
