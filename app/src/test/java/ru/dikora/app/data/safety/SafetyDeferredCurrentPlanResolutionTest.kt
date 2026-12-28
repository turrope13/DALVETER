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
import java.security.MessageDigest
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

/** Owned actual current Safety prefs, journal and marker. Real Android shadows only; no physical restore. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = SafetyDualReceiverDeferredIntegrationTest.CountingApplication::class)
class SafetyDeferredCurrentPlanResolutionTest {
    @Test fun genuineTerminalCurrentRequestsPersistSameGenerationAnchoredResolvedAndReopen() {
        Fixture().use { f ->
            val plan = f.plan()
            f.replace(listOf(plan))
            val generation = f.pendingTerminal(generic = true)
            f.assertResolved("activeCurrent", generation)
            f.assertExactFuturePair(plan)
            println("SAFETY_PHASE4C1_EFFECT activeCurrent actualPair=true sameGenResolved=true stableReopen=true genericCancelled=true")
        }
    }

    @Test fun verifiedEmptyCurrentSetCanResolveSameGenerationWithoutBlanketCancellation() {
        Fixture().use { f ->
            f.replace(emptyList())
            val generation = f.pendingTerminal(generic = true)
            val before = f.alarmSnapshot()
            f.assertResolved("emptyCurrent", generation)
            assertEquals(before, f.alarmSnapshot())
            assertTrue(f.planAlarms().isEmpty())
            println("SAFETY_PHASE4C1_EFFECT emptyCurrent verifiedEmpty=true unrelatedPreserved=true sameGenResolved=true")
        }
    }

    @Test fun resolvedAnchorCannotClaimClearAfterNewOrMissingActualJournal() {
        Fixture().use { f ->
            f.replace(emptyList())
            val generation = f.pendingTerminal(generic = true)
            f.assertResolved("terminalDrift", generation)
            val original = f.marker.readBytes()
            val oldTerminal = requireNotNull(f.journal.readForRecovery())
            val later = f.journal.begin()
            assertNotEquals(oldTerminal.id, later.id)
            assertNotEquals(SafetyRecoveryStatus.CLEAR, SafetyDeferredMarkerStore(f.app).status())
            f.abort()
            assertNotEquals(oldTerminal.id, requireNotNull(f.journal.readForRecovery()).id)
            assertNotEquals(SafetyRecoveryStatus.CLEAR, SafetyDeferredMarkerStore(f.app).status())
            // Explicit test-owned raw removal models an absent terminal after a prior record.
            assertTrue(f.journalFile.delete())
            assertNull(f.journal.readForRecovery())
            assertNotEquals(SafetyRecoveryStatus.CLEAR, SafetyDeferredMarkerStore(f.app).status())
            assertArrayEquals(original, f.marker.readBytes())
            println("SAFETY_PHASE4C1_EFFECT terminalDrift differentTerminalNotClear=true absentTerminalNotClear=true resolvedBytesPreserved=true")
        }
    }

    @Test fun newUnsafeActualReceiverAfterResolvedCreatesFreshGenerationNotOldClear() {
        Fixture().use { f ->
            val plan = f.plan()
            f.replace(listOf(plan))
            val generation = f.pendingTerminal(generic = true)
            f.assertResolved("newGeneration", generation)
            f.assertExactFuturePair(plan)
            val beforeAlarms = f.alarmSnapshot()
            val beforeNotices = f.planNoticeSnapshot()
            f.journal.begin()
            f.reset()
            f.dispatchReminder(plan)
            assertEquals(0, f.app.safetyOpens.get()); assertEquals(0, f.app.safetyReads.get()); assertEquals(0, f.app.safetyEdits.get())
            assertEquals(beforeAlarms, f.alarmSnapshot()); assertEquals(beforeNotices, f.planNoticeSnapshot())
            val fresh = requireNotNull(f.store.noticeCandidate())
            assertNotEquals(generation, fresh.generation)
            assertTrue(fresh.requested)
            val actualGeneric = requireNotNull(f.generic())
            assertEquals(SafetyRecoveryStatus.PENDING, SafetyDeferredMarkerStore(f.app).status())
            assertEquals(SafetyRecoveryNoticeOutcome.COALESCED, SafetyDeferredRecoveryNotice(f.app).request())
            assertSame(actualGeneric, f.generic())
            assertEquals(2, shadowOf(f.notifications).allNotifications.size)
            println("SAFETY_PHASE4C1_EFFECT newGeneration actualReceiver=true noStalePlanActions=true distinctPending=true oneGeneric=true")
        }
    }

    @Test fun activePermissionDeniedBeforeAnyCancellationLeavesPending() {
        Fixture().use { f ->
            val plan = f.plan()
            f.replace(listOf(plan)); f.seedPlanEffects(plan)
            val generation = f.pendingTerminal(generic = true)
            shadowOf(f.app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
            assertEquals(android.content.pm.PackageManager.PERMISSION_DENIED,
                f.app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS))
            val alarms = f.alarmSnapshot(); val notices = f.planNoticeSnapshot()
            val count = shadowOf(f.notifications).allNotifications.size
            val actual = f.attempt(generation)
            assertEquals(SafetyCurrentResolutionOutcome.UNRESOLVED, actual)
            assertEquals(alarms, f.alarmSnapshot()); assertEquals(notices, f.planNoticeSnapshot())
            assertEquals(count, shadowOf(f.notifications).allNotifications.size)
            println("SAFETY_PHASE4C1_PERMISSION_OBSERVED opens=${f.app.safetyOpens.get()} reads=${f.app.safetyReads.get()} actualDenied=true priorEffectsUnchanged=true markerPending=true")
            assertTrue("SAFETY_PHASE4C1_PERMISSION_CURRENT_READ_UNAVAILABLE",
                f.app.safetyOpens.get() > 0 && f.app.safetyReads.get() > 0)
        }
    }

    @Test fun unavailableAdmissionMarkerWithAbsentJournalCannotResolveOrReadSafety() {
        Fixture().use { f ->
            f.replace(listOf(f.plan()))
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { lease ->
                assertTrue(lease.isHeld())
                assertEquals(SafetyDeferredMarkOutcome.CREATED, f.store.mark(SafetyDeferredReason.NORMAL_ADMISSION_UNAVAILABLE))
            }
            assertNull(f.journal.readForRecovery())
            f.assertIneligible("absentJournal", requireNotNull(f.store.noticeCandidate()).generation)
        }
    }

    @Test fun nonterminalJournalCannotResolveOrReadSafety() {
        Fixture().use { f ->
            f.replace(listOf(f.plan()))
            val generation = f.pending()
            val preparing = requireNotNull(f.journal.readForRecovery())
            f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
            f.assertIneligible("nonterminal", generation)
        }
    }

    @Test fun corruptJournalCannotResolveOrReadSafety() {
        Fixture().use { f ->
            f.replace(listOf(f.plan()))
            val generation = f.pending()
            f.journalFile.writeText("synthetic-resolution-corrupt-journal")
            assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, RestoreStartupPolicy.inspect(f.journal).decision)
            f.assertIneligible("corruptJournal", generation)
        }
    }

    @Test fun explicitTerminalWithoutMarkerCannotResolveOrReadSafety() {
        Fixture().use { f ->
            f.replace(listOf(f.plan()))
            f.journal.begin(); f.abort()
            assertFalse(f.root.exists())
            f.assertIneligible("absentMarker", UUID.randomUUID())
            assertFalse(f.root.exists())
        }
    }

    @Test fun wrongGenerationCannotResolveOrReadSafety() {
        Fixture().use { f ->
            f.replace(listOf(f.plan()))
            val generation = f.pendingTerminal()
            val wrong = UUID.randomUUID()
            assertNotEquals(generation, wrong)
            f.assertIneligible("wrongGeneration", wrong)
        }
    }

    @Test fun heldExclusiveCannotResolveOrReadSafety() {
        Fixture().use { f ->
            f.replace(listOf(f.plan()))
            val generation = f.pendingTerminal()
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { lease ->
                assertTrue(lease.isHeld())
                f.assertIneligible("heldExclusive", generation)
                assertTrue(lease.isHeld())
            }
        }
    }

    @Test fun conflictingMarkerStageCannotResolveReadSafetyOrRepairEvidence() {
        Fixture().use { f ->
            f.replace(listOf(f.plan()))
            val generation = f.pendingTerminal()
            val stage = File(f.root, "safety-deferred.notice-pending")
            assertTrue(stage.createNewFile()); stage.writeText("synthetic-resolution-stage-conflict")
            assertNull(f.store.noticeCandidate())
            f.assertIneligible("conflictingStage", generation)
            assertTrue(stage.isFile)
        }
    }

    private class Fixture : AutoCloseable {
        val app = RuntimeEnvironment.getApplication() as SafetyDualReceiverDeferredIntegrationTest.CountingApplication
        val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
        val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        val journal = RestoreOperationJournal(app.filesDir)
        val journalFile = File(app.filesDir, "restore-operation.state")
        val root = File(app.noBackupFilesDir, "safety-deferred-v1")
        val marker = File(root, "safety-deferred.state")
        val store = SafetyDeferredMarkerStore(app)
        private val sentinelTag = "synthetic-resolution-unrelated"
        private val sentinelAction = "ru.dikora.app.SYNTHETIC_RESOLUTION_UNRELATED"
        private val knownIds = mutableSetOf<String>()
        private var original: String? = null
        init {
            assertFalse(journalFile.exists()); assertFalse(root.exists()); assertNull(app.ownedRaw())
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(notifications).setNotificationsEnabled(true)
            notifications.createNotificationChannel(NotificationChannel(SafetyReminderScheduler.CHANNEL_ID,
                "Synthetic normal channel", NotificationManager.IMPORTANCE_DEFAULT))
            val unrelated = PendingIntent.getBroadcast(app, 43,
                Intent(sentinelAction).setPackage(app.packageName), PendingIntent.FLAG_IMMUTABLE)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 8_000_000L, unrelated)
            seedNotice(sentinelTag, "Synthetic unrelated notice")
        }
        fun plan() = SafetyPlan(id = "synthetic-resolution-${UUID.randomUUID()}", title = "Synthetic current plan",
            type = SafetyTripType.HIKE, returnAt = System.currentTimeMillis() + 3_600_000L).also { knownIds.add(it.id) }
        fun replace(plans: List<SafetyPlan>) {
            assertTrue(SharedPreferencesSafetyStorage(app).update { it.copy(plans = plans) } is SafetyWriteResult.Success)
            original = requireNotNull(app.ownedRaw())
            assertEquals(plans, requireNotNull((SharedPreferencesSafetyStorage(app).load() as? SafetyLoadResult.Success)?.snapshot).plans)
            reset()
        }
        fun reset() { app.safetyOpens.set(0); app.safetyReads.set(0); app.safetyEdits.set(0) }
        fun pending(): UUID {
            journal.begin()
            assertEquals(RestoreStartupDecision.PREPARATION_INTERRUPTED, RestoreStartupPolicy.inspect(journal).decision)
            assertEquals(SafetyDeferredMarkOutcome.CREATED, store.mark(SafetyDeferredReason.UNSAFE_JOURNAL))
            return requireNotNull(store.noticeCandidate()).generation
        }
        fun abort(): RestoreOperationJournal.Record {
            val actual = RestoreStartupPolicy.abortInterruptedPreparation(journal, RestoreStartupPolicy.inspect(journal))
            assertEquals(RestoreJournalPhase.ABORTED, actual.state)
            assertEquals(actual, journal.readForRecovery())
            return actual
        }
        fun pendingTerminal(generic: Boolean = false): UUID {
            val gen = pending(); abort()
            if (generic) assertEquals(SafetyRecoveryNoticeOutcome.REQUESTED, SafetyDeferredRecoveryNotice(app).request())
            return gen
        }
        private fun seedNotice(tag: String, title: String) {
            notifications.notify(tag, 0, Notification.Builder(app, SafetyReminderScheduler.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).build())
        }
        fun seedPlanEffects(plan: SafetyPlan) {
            assertEquals(SafetyReminderState.SCHEDULED_INEXACTLY, SafetyReminderScheduler(app).schedule(plan))
            assertExactFuturePair(plan)
            for (kind in listOf(SafetyReminderScheduler.WARNING, SafetyReminderScheduler.DUE)) {
                seedNotice("safety:${plan.id}:$kind", "Synthetic prior $kind")
            }
            shadowOf(alarms).scheduledAlarms.toList().forEach { alarm ->
                val saved = shadowOf(requireNotNull(alarm.operation)).savedIntent
                if (saved.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID) == plan.id)
                    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarm.triggerAtTime + 9876L, requireNotNull(alarm.operation))
            }
            reset()
        }
        fun generic() = shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID)
        private fun title(value: Notification?) = value?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        data class AlarmObserved(val action: String?, val id: String?, val kind: String?, val deadline: Long, val at: Long)
        fun alarmSnapshot(): List<AlarmObserved> = shadowOf(alarms).scheduledAlarms.map { alarm ->
            val saved = shadowOf(requireNotNull(alarm.operation)).savedIntent
            AlarmObserved(saved.action, saved.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID),
                saved.getStringExtra(SafetyReminderScheduler.EXTRA_KIND),
                saved.getLongExtra(SafetyReminderScheduler.EXTRA_DEADLINE, 0L), alarm.triggerAtTime)
        }.sortedWith(compareBy({ it.action.orEmpty() }, { it.id.orEmpty() }, { it.kind.orEmpty() }, { it.deadline }, { it.at }))
        fun planAlarms() = alarmSnapshot().filter { it.id != null }
        fun planNoticeSnapshot() = buildMap {
            for (id in knownIds) for (kind in listOf(SafetyReminderScheduler.WARNING, SafetyReminderScheduler.DUE)) {
                val tag = "safety:$id:$kind"
                put(tag, title(shadowOf(notifications).getNotification(tag, 0)))
            }
        }
        fun assertExactFuturePair(plan: SafetyPlan) {
            val deadline = requireNotNull(plan.returnAt)
            val actual = planAlarms().filter { it.id == plan.id }
            assertEquals(2, actual.size)
            assertTrue(actual.all { it.action == "ru.dikora.app.SAFETY_REMINDER" && it.deadline == deadline })
            assertEquals(mapOf(SafetyReminderScheduler.WARNING to deadline - 30 * 60 * 1000L,
                SafetyReminderScheduler.DUE to deadline), actual.associate { requireNotNull(it.kind) to it.at })
            assertEquals(2, planAlarms().size)
        }
        fun dispatchReminder(plan: SafetyPlan) {
            val receiver = SafetyReminderReceiver(); val action = "ru.dikora.app.SAFETY_REMINDER"
            app.registerReceiver(receiver, IntentFilter(action), Context.RECEIVER_NOT_EXPORTED)
            try {
                app.sendBroadcast(Intent(action).setPackage(app.packageName)
                    .putExtra(SafetyReminderScheduler.EXTRA_PLAN_ID, plan.id)
                    .putExtra(SafetyReminderScheduler.EXTRA_KIND, SafetyReminderScheduler.DUE)
                    .putExtra(SafetyReminderScheduler.EXTRA_DEADLINE, requireNotNull(plan.returnAt)))
                shadowOf(Looper.getMainLooper()).idle()
                val shadow = shadowOf(receiver)
                assertTrue(shadow.wentAsync())
                val pending = requireNotNull(shadow.originalPendingResult)
                assertSame(pending, Shadow.extract<ShadowBroadcastPendingResult>(pending).future.get(10, TimeUnit.SECONDS))
            } finally { app.unregisterReceiver(receiver) }
        }
        private data class Evidence(val journal: Map<String,List<Byte>>, val raw: String?, val lease: RestoreWriteBarrier.State)
        private fun evidence() = Evidence(app.filesDir.listFiles()!!.filter { it.name.startsWith("restore-operation.state") }
            .associate { it.name to it.readBytes().toList() }, app.ownedRaw(), LocalRestoreWriteBarrier.instance.state())
        private fun markerEvidence(): Pair<Boolean,Map<String,List<Byte>>> = root.exists() to
            (if (root.exists()) root.listFiles()!!.associate { it.name to it.readBytes().toList() } else emptyMap())
        fun attempt(generation: UUID): SafetyCurrentResolutionOutcome {
            val before = evidence()
            val beforeMarker = markerEvidence()
            val genericBefore = generic()
            val sentinelAlarm = alarmSnapshot().single { it.action == sentinelAction }
            val sentinelNotice = title(shadowOf(notifications).getNotification(sentinelTag, 0))
            reset()
            val outcome = SafetyDeferredCurrentPlanResolution(app).attempt(generation)
            assertEquals(before, evidence())
            assertEquals(sentinelAlarm, alarmSnapshot().single { it.action == sentinelAction })
            assertEquals(sentinelNotice, title(shadowOf(notifications).getNotification(sentinelTag, 0)))
            assertEquals(0, app.safetyEdits.get())
            if (outcome == SafetyCurrentResolutionOutcome.UNRESOLVED) {
                assertEquals(beforeMarker, markerEvidence())
                assertSame(genericBefore, generic())
                assertNotEquals(SafetyRecoveryStatus.CLEAR, store.status())
            }
            return outcome
        }
        fun assertResolved(case: String, generation: UUID) {
            val terminal = requireNotNull(journal.readForRecovery())
            assertTrue(terminal.state.isTerminal)
            val pending = requireNotNull(store.noticeCandidate())
            assertEquals(generation, pending.generation); assertTrue(pending.requested)
            assertNotNull(generic()); assertEquals(SafetyRecoveryStatus.PENDING, store.status())
            val actual = attempt(generation)
            println("SAFETY_PHASE4C1_VALID_OBSERVED $case $actual actualTerminal=true genuinePending=true genuineGeneric=true storageUnchanged=true sentinelPreserved=true")
            assertEquals("SAFETY_PHASE4C1_RESOLUTION_UNAVAILABLE $case", SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED, actual)
            assertTrue(app.safetyOpens.get() > 0 && app.safetyReads.get() > 0)
            val bytes = marker.readBytes()
            assertTrue(bytes.size in 1..512)
            val body = "2|RESOLVED|$generation|UNSAFE_JOURNAL|NOTICE_REQUESTED|${terminal.id}|${terminal.state.name}\n"
            val hash = MessageDigest.getInstance("SHA-256").digest(body.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
            assertArrayEquals((body + "sha256|$hash\n").toByteArray(Charsets.UTF_8), bytes)
            assertEquals(setOf(marker.name), root.list()!!.toSet())
            assertNull(store.noticeCandidate()); assertNull(generic())
            assertEquals(SafetyRecoveryStatus.CLEAR, SafetyDeferredMarkerStore(app).status())
            assertArrayEquals(bytes, marker.readBytes())
            assertEquals(1, shadowOf(notifications).allNotifications.size) // unrelated only
        }
        fun assertIneligible(case: String, generation: UUID) {
            val alarms = alarmSnapshot(); val notices = planNoticeSnapshot()
            val count = shadowOf(notifications).allNotifications.size
            assertEquals(SafetyCurrentResolutionOutcome.UNRESOLVED, attempt(generation))
            assertEquals(0, app.safetyOpens.get()); assertEquals(0, app.safetyReads.get())
            assertEquals(alarms, alarmSnapshot()); assertEquals(notices, planNoticeSnapshot())
            assertEquals(count, shadowOf(notifications).allNotifications.size)
            println("SAFETY_PHASE4C1_CONTROL $case unresolved=true noPlanAccess=true evidenceUnchanged=true noEffects=true")
        }
        override fun close() {
            assertEquals(original, app.ownedRaw()); assertEquals(0, app.safetyEdits.get())
            assertEquals(0, LocalRestoreWriteBarrier.instance.state().writers)
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
        }
    }
}
