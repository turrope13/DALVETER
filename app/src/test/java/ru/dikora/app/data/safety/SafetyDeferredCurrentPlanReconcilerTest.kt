package ru.dikora.app.data.safety

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import ru.dikora.app.data.backup.*

/** Owned actual current Safety prefs, real receiver/scheduler, genuine marker/journal, OS shadows only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = SafetyDualReceiverDeferredIntegrationTest.CountingApplication::class)
class SafetyDeferredCurrentPlanReconcilerTest {
    @Test fun freshChangedCurrentPlansAfterActualBlockedReminderRequestOnlyCurrentAlarms() {
        Fixture().use { f ->
            val old = f.plan("old", -60_000L)
            f.replace(listOf(old))
            f.journal.begin()
            f.reset()
            f.dispatchBlocked(old)
            val pending = requireNotNull(f.store.noticeCandidate())
            assertTrue(pending.requested)
            f.abort()
            val future = f.plan("new-future", 3_600_000L)
            val overdue = f.plan("new-overdue", -90_000L)
            f.replace(listOf(future, overdue))
            assertTrue(f.planAlarms().isEmpty())
            assertNull(f.notice(old.id, SafetyReminderScheduler.DUE))
            assertNotNull(f.generic())
            val before = System.currentTimeMillis()
            f.assertVerified("freshChanged", pending.generation)
            val after = System.currentTimeMillis()
            assertEquals(3, f.planAlarms().size)
            f.assertFuturePair(future)
            f.assertOverdueOnly(overdue, before, after)
            assertFalse(f.planAlarms().any { it.planId == old.id })
            assertNull(f.notice(old.id, SafetyReminderScheduler.DUE))
            assertEquals(2, shadowOf(f.notifications).allNotifications.size) // generic + unrelated only
            println("SAFETY_PHASE4B1_EFFECT freshChanged actualCurrentPair=true actualCurrentDue=true noOldReplay=true markerPending=true")
        }
    }

    @Test fun explicitTerminalAndGenuineEmptyCurrentSetVerifiesNoActiveRequests() {
        Fixture().use { f ->
            f.replace(emptyList())
            val pending = f.pendingTerminal(generic = true)
            val alarms = f.alarmSnapshot()
            val notices = f.noticeSnapshot()
            f.assertVerified("emptyCurrent", pending.generation)
            assertEquals(alarms, f.alarmSnapshot())
            assertEquals(notices, f.noticeSnapshot())
            assertTrue(f.planAlarms().isEmpty())
            println("SAFETY_PHASE4B1_EFFECT emptyCurrent verifiedEmpty=true unrelatedPreserved=true markerPending=true")
        }
    }

    @Test fun inactiveKnownCurrentPlanCancelsOnlyItsOwnWarningAndDueRequests() {
        Fixture().use { f ->
            val plan = f.plan("known-inactive", 3_600_000L)
            f.replace(listOf(plan))
            f.seedPlanEffects(plan)
            val pending = f.pendingTerminal(generic = true)
            f.replace(listOf(plan.copy(status = SafetyPlanStatus.RETURNED)))
            assertEquals(2, f.planAlarms().size)
            assertNotNull(f.notice(plan.id, SafetyReminderScheduler.WARNING))
            assertNotNull(f.notice(plan.id, SafetyReminderScheduler.DUE))
            f.assertVerified("inactiveKnown", pending.generation)
            assertTrue(f.planAlarms().isEmpty())
            assertNull(f.notice(plan.id, SafetyReminderScheduler.WARNING))
            assertNull(f.notice(plan.id, SafetyReminderScheduler.DUE))
            assertEquals(2, shadowOf(f.notifications).allNotifications.size)
            println("SAFETY_PHASE4B1_EFFECT inactiveKnown exactKnownCancellation=true unrelatedPreserved=true markerPending=true")
        }
    }

    @Test fun overdueCurrentPlanRequestsNearTermDueWithoutExpiredWarning() {
        Fixture().use { f ->
            val overdue = f.plan("overdue", -90_000L)
            f.replace(listOf(overdue))
            val pending = f.pendingTerminal(generic = true)
            val before = System.currentTimeMillis()
            f.assertVerified("overdueCurrent", pending.generation)
            val after = System.currentTimeMillis()
            f.assertOverdueOnly(overdue, before, after)
            assertEquals(1, f.planAlarms().size)
            assertEquals(2, shadowOf(f.notifications).allNotifications.size)
            println("SAFETY_PHASE4B1_EFFECT overdueCurrent dueOnly=true noExpiredWarning=true markerPending=true")
        }
    }

    @Test fun pendingMarkerWithAbsentJournalDoesNotOpenSafety() {
        Fixture().use { f ->
            f.replace(listOf(f.plan("absent-journal", 3_600_000L)))
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { lease ->
                assertTrue(lease.isHeld())
                assertEquals(SafetyDeferredMarkOutcome.CREATED,
                    f.store.mark(SafetyDeferredReason.NORMAL_ADMISSION_UNAVAILABLE))
            }
            assertNull(f.journal.readForRecovery())
            f.assertIneligible("absentJournal", requireNotNull(f.store.noticeCandidate()).generation)
        }
    }

    @Test fun pendingMarkerWithNonterminalJournalDoesNotOpenSafety() {
        Fixture().use { f ->
            f.replace(listOf(f.plan("nonterminal", 3_600_000L)))
            val pending = f.pending()
            val preparing = requireNotNull(f.journal.readForRecovery())
            f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            assertEquals(RestoreStartupDecision.PREPARATION_INTERRUPTED, RestoreStartupPolicy.inspect(f.journal).decision)
            f.assertIneligible("nonterminal", pending.generation)
        }
    }

    @Test fun pendingMarkerWithCorruptJournalDoesNotOpenSafety() {
        Fixture().use { f ->
            f.replace(listOf(f.plan("corrupt-journal", 3_600_000L)))
            val pending = f.pending()
            f.journalFile.writeText("synthetic-worker-corrupt-journal")
            assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, RestoreStartupPolicy.inspect(f.journal).decision)
            f.assertIneligible("corruptJournal", pending.generation)
        }
    }

    @Test fun terminalWithoutMarkerDoesNotOpenSafety() {
        Fixture().use { f ->
            f.replace(listOf(f.plan("no-marker", 3_600_000L)))
            f.journal.begin(); f.abort()
            assertFalse(f.markerRoot.exists())
            f.assertIneligible("absentMarker", UUID.randomUUID())
            assertFalse(f.markerRoot.exists())
        }
    }

    @Test fun wrongGenerationDoesNotOpenSafetyWithActualTerminal() {
        Fixture().use { f ->
            f.replace(listOf(f.plan("wrong-generation", 3_600_000L)))
            val actual = f.pendingTerminal()
            val wrong = UUID.randomUUID()
            assertNotEquals(actual.generation, wrong)
            f.assertIneligible("wrongGeneration", wrong)
        }
    }

    @Test fun heldExclusiveDoesNotOpenSafetyWithActualTerminal() {
        Fixture().use { f ->
            f.replace(listOf(f.plan("held-exclusive", 3_600_000L)))
            val pending = f.pendingTerminal()
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { lease ->
                assertTrue(lease.isHeld())
                f.assertIneligible("heldExclusive", pending.generation)
                assertTrue(lease.isHeld())
            }
        }
    }

    @Test fun conflictingMarkerStageDoesNotOpenSafetyOrRepairEvidence() {
        Fixture().use { f ->
            f.replace(listOf(f.plan("stage-conflict", 3_600_000L)))
            val pending = f.pendingTerminal()
            val stage = File(f.markerRoot, "safety-deferred.notice-pending")
            assertTrue(stage.createNewFile()); stage.writeText("synthetic-worker-stage-conflict")
            assertNull(f.store.noticeCandidate())
            f.assertIneligible("conflictingStage", pending.generation)
            assertTrue(stage.isFile)
        }
    }

    @Test fun deniedActiveNotificationPermissionIsCheckedBeforeAnyCurrentCancellation() {
        Fixture().use { f ->
            val plan = f.plan("permission-denied", 3_600_000L)
            f.replace(listOf(plan))
            f.seedPlanEffects(plan)
            val pending = f.pendingTerminal(generic = true)
            shadowOf(f.app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
            assertEquals(android.content.pm.PackageManager.PERMISSION_DENIED,
                f.app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS))
            val alarms = f.alarmSnapshot(); val notices = f.noticeSnapshot()
            val noticesCount = shadowOf(f.notifications).allNotifications.size
            val actual = f.attempt(pending.generation)
            assertEquals(SafetyCurrentReconciliationOutcome.UNRESOLVED, actual)
            assertEquals(alarms, f.alarmSnapshot()); assertEquals(notices, f.noticeSnapshot())
            assertEquals(noticesCount, shadowOf(f.notifications).allNotifications.size)
            println("SAFETY_PHASE4B1_PERMISSION_OBSERVED opens=${f.app.safetyOpens.get()} reads=${f.app.safetyReads.get()} actualDenied=true priorEffectsUnchanged=true evidenceUnchanged=true markerPending=true")
            assertTrue("SAFETY_PHASE4B1_PERMISSION_CURRENT_READ_UNAVAILABLE",
                f.app.safetyOpens.get() > 0 && f.app.safetyReads.get() > 0)
        }
    }

    private class Fixture : AutoCloseable {
        val app = RuntimeEnvironment.getApplication() as SafetyDualReceiverDeferredIntegrationTest.CountingApplication
        val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
        val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        val journal = RestoreOperationJournal(app.filesDir)
        val journalFile = File(app.filesDir, "restore-operation.state")
        val markerRoot = File(app.noBackupFilesDir, "safety-deferred-v1")
        val store = SafetyDeferredMarkerStore(app)
        private val sentinelTag = "synthetic-worker-unrelated"
        private val sentinelAction = "ru.dikora.app.SYNTHETIC_WORKER_UNRELATED"
        private var original: String? = null
        private val seededPlanIds = mutableSetOf<String>()
        init {
            assertFalse(journalFile.exists()); assertFalse(markerRoot.exists()); assertNull(app.ownedRaw())
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(notifications).setNotificationsEnabled(true)
            notifications.createNotificationChannel(NotificationChannel(SafetyReminderScheduler.CHANNEL_ID,
                "Synthetic normal channel", NotificationManager.IMPORTANCE_DEFAULT))
            assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
            assertTrue(shadowOf(notifications).allNotifications.isEmpty())
            val unrelated = PendingIntent.getBroadcast(app, 41,
                Intent(sentinelAction).setPackage(app.packageName), PendingIntent.FLAG_IMMUTABLE)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 7_200_000L, unrelated)
            seedNotice(sentinelTag, "Synthetic unrelated notice")
        }
        fun plan(prefix: String, delta: Long) = SafetyPlan(id = "synthetic-$prefix-${UUID.randomUUID()}",
            title = "Synthetic return plan", type = SafetyTripType.HIKE, returnAt = System.currentTimeMillis() + delta)
            .also { seededPlanIds.add(it.id) }
        fun replace(plans: List<SafetyPlan>) {
            assertTrue(SharedPreferencesSafetyStorage(app).update { it.copy(plans = plans) } is SafetyWriteResult.Success)
            original = requireNotNull(app.ownedRaw())
            val observed = requireNotNull((SharedPreferencesSafetyStorage(app).load() as? SafetyLoadResult.Success)?.snapshot)
            assertEquals(plans, observed.plans)
            reset()
        }
        fun reset() { app.safetyOpens.set(0); app.safetyReads.set(0); app.safetyEdits.set(0) }
        fun pending(): SafetyDeferredMarkerStore.NoticeCandidate {
            journal.begin()
            assertEquals(RestoreStartupDecision.PREPARATION_INTERRUPTED, RestoreStartupPolicy.inspect(journal).decision)
            assertEquals(SafetyDeferredMarkOutcome.CREATED, store.mark(SafetyDeferredReason.UNSAFE_JOURNAL))
            return requireNotNull(store.noticeCandidate())
        }
        fun abort() {
            val actual = RestoreStartupPolicy.abortInterruptedPreparation(journal, RestoreStartupPolicy.inspect(journal))
            assertEquals(RestoreJournalPhase.ABORTED, actual.state)
            assertEquals(actual, journal.readForRecovery())
        }
        fun pendingTerminal(generic: Boolean = false): SafetyDeferredMarkerStore.NoticeCandidate {
            pending(); abort()
            if (generic) assertEquals(SafetyRecoveryNoticeOutcome.REQUESTED, SafetyDeferredRecoveryNotice(app).request())
            return requireNotNull(store.noticeCandidate())
        }
        fun dispatchBlocked(old: SafetyPlan) {
            val receiver = SafetyReminderReceiver(); val action = "ru.dikora.app.SAFETY_REMINDER"
            app.registerReceiver(receiver, IntentFilter(action), Context.RECEIVER_NOT_EXPORTED)
            try {
                app.sendBroadcast(Intent(action).setPackage(app.packageName)
                    .putExtra(SafetyReminderScheduler.EXTRA_PLAN_ID, old.id)
                    .putExtra(SafetyReminderScheduler.EXTRA_KIND, SafetyReminderScheduler.DUE)
                    .putExtra(SafetyReminderScheduler.EXTRA_DEADLINE, requireNotNull(old.returnAt)))
                shadowOf(Looper.getMainLooper()).idle()
                val shadow = shadowOf(receiver)
                assertTrue(shadow.wentAsync())
                val pending = requireNotNull(shadow.originalPendingResult)
                assertSame(pending, Shadow.extract<ShadowBroadcastPendingResult>(pending).future.get(10, TimeUnit.SECONDS))
            } finally { app.unregisterReceiver(receiver) }
            assertEquals(0, app.safetyOpens.get()); assertEquals(0, app.safetyReads.get()); assertEquals(0, app.safetyEdits.get())
            assertTrue(planAlarms().isEmpty()); assertNull(notice(old.id, SafetyReminderScheduler.DUE))
            assertNotNull(generic()); assertEquals(original, app.ownedRaw())
            println("SAFETY_PHASE4B1_BLOCKED_FIXTURE actualReceiver=true pendingFinished=true noStalePlanActions=true genuineGeneric=true")
        }
        fun seedPlanEffects(plan: SafetyPlan) {
            assertEquals(SafetyReminderState.SCHEDULED_INEXACTLY, SafetyReminderScheduler(app).schedule(plan))
            assertFuturePair(plan)
            // Shift actual plan alarm requests in the shadow to detect even a cancel/re-register.
            shadowOf(alarms).scheduledAlarms.toList().forEach { alarm ->
                val saved = shadowOf(requireNotNull(alarm.operation)).savedIntent
                if (saved.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID) == plan.id)
                    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarm.triggerAtTime + 9876L, requireNotNull(alarm.operation))
            }
            for (kind in listOf(SafetyReminderScheduler.WARNING, SafetyReminderScheduler.DUE))
                seedNotice("safety:${plan.id}:$kind", "Synthetic prior $kind")
            reset()
        }
        private fun seedNotice(tag: String, title: String) {
            notifications.notify(tag, 0, Notification.Builder(app, SafetyReminderScheduler.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).build())
        }
        fun notice(id: String, kind: String) = shadowOf(notifications).getNotification("safety:$id:$kind", 0)
        fun generic() = shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID)
        private fun title(value: Notification?) = value?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        data class AlarmObserved(val action: String?, val planId: String?, val kind: String?, val deadline: Long, val at: Long)
        fun alarmSnapshot(): List<AlarmObserved> = shadowOf(alarms).scheduledAlarms.map { alarm ->
            val saved = shadowOf(requireNotNull(alarm.operation)).savedIntent
            AlarmObserved(saved.action, saved.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID),
                saved.getStringExtra(SafetyReminderScheduler.EXTRA_KIND),
                saved.getLongExtra(SafetyReminderScheduler.EXTRA_DEADLINE, 0L), alarm.triggerAtTime)
        }.sortedWith(compareBy({ it.action.orEmpty() }, { it.planId.orEmpty() }, { it.kind.orEmpty() }, { it.deadline }, { it.at }))
        fun planAlarms() = alarmSnapshot().filter { it.planId != null }
        fun noticeSnapshot(): Map<String, String?> = buildMap {
            put(sentinelTag, title(shadowOf(notifications).getNotification(sentinelTag, 0)))
            put(SafetyDeferredRecoveryNotice.TAG, title(generic()))
            for (id in seededPlanIds) for (kind in listOf(SafetyReminderScheduler.WARNING, SafetyReminderScheduler.DUE))
                put("safety:$id:$kind", title(notice(id, kind)))
        }
        fun assertFuturePair(plan: SafetyPlan) {
            val deadline = requireNotNull(plan.returnAt)
            val actual = planAlarms().filter { it.planId == plan.id }
            assertEquals(2, actual.size)
            assertTrue(actual.all { it.action == "ru.dikora.app.SAFETY_REMINDER" && it.deadline == deadline })
            assertEquals(mapOf(SafetyReminderScheduler.WARNING to deadline - 30 * 60 * 1000L,
                SafetyReminderScheduler.DUE to deadline), actual.associate { requireNotNull(it.kind) to it.at })
        }
        fun assertOverdueOnly(plan: SafetyPlan, before: Long, after: Long) {
            val actual = planAlarms().filter { it.planId == plan.id }.single()
            assertEquals("ru.dikora.app.SAFETY_REMINDER", actual.action)
            assertEquals(SafetyReminderScheduler.DUE, actual.kind)
            assertEquals(requireNotNull(plan.returnAt), actual.deadline)
            assertTrue(actual.at in (before + 1000L)..(after + 1000L))
        }
        private data class Evidence(val journal: Map<String,List<Byte>>, val markerRoot: Boolean,
            val marker: Map<String,List<Byte>>, val original: String?, val lease: RestoreWriteBarrier.State)
        private fun evidence() = Evidence(app.filesDir.listFiles()!!.filter { it.name.startsWith("restore-operation.state") }
            .associate { it.name to it.readBytes().toList() }, markerRoot.exists(),
            if (markerRoot.exists()) markerRoot.listFiles()!!.associate { it.name to it.readBytes().toList() } else emptyMap(),
            app.ownedRaw(), LocalRestoreWriteBarrier.instance.state())
        fun attempt(generation: UUID): SafetyCurrentReconciliationOutcome {
            val before = evidence()
            val genericBefore = generic()
            val sentinelAlarm = alarmSnapshot().single { it.action == sentinelAction }
            val sentinelNotice = title(shadowOf(notifications).getNotification(sentinelTag, 0))
            reset()
            val actual = SafetyDeferredCurrentPlanReconciler(app).attempt(generation)
            assertEquals(before, evidence())
            assertSame(genericBefore, generic())
            assertEquals(sentinelAlarm, alarmSnapshot().single { it.action == sentinelAction })
            assertEquals(sentinelNotice, title(shadowOf(notifications).getNotification(sentinelTag, 0)))
            assertEquals(0, app.safetyEdits.get())
            assertNotEquals(SafetyRecoveryStatus.CLEAR, store.status())
            return actual
        }
        fun assertVerified(case: String, generation: UUID) {
            val terminal = requireNotNull(journal.readForRecovery())
            assertTrue(terminal.state.isTerminal)
            assertEquals(generation, requireNotNull(store.noticeCandidate()).generation)
            assertEquals(SafetyRecoveryStatus.PENDING, store.status())
            val actual = attempt(generation)
            println("SAFETY_PHASE4B1_VALID_OBSERVED $case $actual actualTerminal=true genuinePending=true evidenceUnchanged=true sentinelPreserved=true")
            assertEquals("SAFETY_PHASE4B1_CURRENT_REQUESTS_UNAVAILABLE $case",
                SafetyCurrentReconciliationOutcome.CURRENT_REQUESTS_VERIFIED, actual)
            assertTrue(app.safetyOpens.get() > 0 && app.safetyReads.get() > 0)
            assertEquals(SafetyRecoveryStatus.PENDING, store.status())
        }
        fun assertIneligible(case: String, generation: UUID) {
            val alarms = alarmSnapshot(); val notices = noticeSnapshot()
            val noticesCount = shadowOf(notifications).allNotifications.size
            assertEquals(SafetyCurrentReconciliationOutcome.UNRESOLVED, attempt(generation))
            assertEquals(0, app.safetyOpens.get()); assertEquals(0, app.safetyReads.get())
            assertEquals(alarms, alarmSnapshot()); assertEquals(notices, noticeSnapshot())
            assertEquals(noticesCount, shadowOf(notifications).allNotifications.size)
            println("SAFETY_PHASE4B1_CONTROL $case unresolved=true noPlanAccess=true evidenceUnchanged=true noEffects=true")
        }
        override fun close() {
            assertEquals(original, app.ownedRaw())
            assertEquals(0, app.safetyEdits.get())
            assertEquals(0, LocalRestoreWriteBarrier.instance.state().writers)
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
        }
    }
}
