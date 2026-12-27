package ru.dikora.app.data.safety

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.dikora.app.data.backup.*

/** Owned synthetic journal/marker/current store only. Actual Phase4C worker when required. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = SafetyDeferredCurrentPlanResolutionFaultTest.CountingApplication::class)
class SafetyRecoveryProjectionTest {
    @Test fun coherentAbsentJournalAndMarkerRootHasNoRecordedIncident() {
        Fixture().use { f ->
            assertFalse(f.root.exists()); assertFalse(f.journalFile.exists())
            assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, RestoreStartupPolicy.inspect(f.journal).decision)
            assertEquals(SafetyRecoveryStatus.CHECKING, f.store.status())
            f.assertProjection("ordinaryAbsent", SafetyRecoveryProjectionState.NO_RECORDED_INCIDENT)
        }
    }

    @Test fun coherentExplicitTerminalWithoutMarkerRootHasNoRecordedIncident() {
        Fixture().use { f ->
            val terminal = f.terminalWithoutMarker()
            assertEquals(terminal, f.journal.readForRecovery())
            assertFalse(f.root.exists())
            f.assertProjection("terminalAbsent", SafetyRecoveryProjectionState.NO_RECORDED_INCIDENT)
        }
    }

    @Test fun emptyDedicatedMarkerRootIsAmbiguousNotOrdinaryAbsence() {
        Fixture().use { f ->
            assertTrue(f.root.mkdir()); assertTrue(f.root.listFiles()!!.isEmpty())
            assertNull(f.journal.readForRecovery())
            f.assertProjection("emptyDedicatedRoot", SafetyRecoveryProjectionState.AMBIGUOUS)
        }
    }

    @Test fun actualNonterminalJournalWithoutMarkerIsPending() {
        Fixture().use { f ->
            val prepared = f.journal.transitionForRecovery(f.journal.begin(), RestoreJournalPhase.PREPARED)
            val actual = f.journal.transitionForRecovery(prepared, RestoreJournalPhase.APPLYING)
            assertEquals(actual, f.journal.readForRecovery())
            assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, RestoreStartupPolicy.inspect(f.journal).decision)
            assertFalse(f.root.exists())
            f.assertProjection("unsafeNoMarker", SafetyRecoveryProjectionState.PENDING)
        }
    }

    @Test fun genuinePendingNoticeDismissalPermissionDenialRemainsPending() {
        Fixture().use { f ->
            val generation = f.pendingTerminal(generic = true)
            assertNotNull(f.generic())
            // Actual test-owned shadow cancellation models no longer visible generic notice.
            f.notifications.cancel(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID)
            assertNull(f.generic())
            shadowOf(f.app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
            assertEquals(PackageManager.PERMISSION_DENIED, f.app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS))
            assertEquals(generation, requireNotNull(f.store.noticeCandidate()).generation)
            assertTrue(requireNotNull(f.store.noticeCandidate()).requested)
            f.assertProjection("pendingDismissedDenied", SafetyRecoveryProjectionState.PENDING)
        }
    }

    @Test fun genuineAdmissionUnavailableMarkerWithAbsentJournalRemainsPending() {
        Fixture().use { f ->
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { lease ->
                assertTrue(lease.isHeld())
                assertEquals(SafetyDeferredMarkOutcome.CREATED, f.store.mark(SafetyDeferredReason.NORMAL_ADMISSION_UNAVAILABLE))
            }
            assertNull(f.journal.readForRecovery())
            assertNotNull(f.store.noticeCandidate())
            f.assertProjection("absentJournalPending", SafetyRecoveryProjectionState.PENDING)
        }
    }

    @Test fun corruptMarkerAndConflictingStageRemainAmbiguousUnchanged() {
        Fixture().use { f ->
            f.pendingTerminal()
            assertTrue(f.stage.createNewFile()); f.stage.writeText("synthetic-conflicting-projection-stage")
            f.assertProjection("conflictingStage", SafetyRecoveryProjectionState.AMBIGUOUS)
            // Mutation is solely fixture-owned; projection never repairs/deletes evidence.
            assertTrue(f.stage.delete())
            f.marker.writeText("synthetic-corrupt-projection-marker")
            f.assertProjection("corruptMarker", SafetyRecoveryProjectionState.AMBIGUOUS)
        }
    }

    @Test fun actualCorruptJournalWithoutMarkerIsAmbiguous() {
        Fixture().use { f ->
            f.journal.begin()
            f.journalFile.writeText("synthetic-corrupt-projection-journal")
            assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, RestoreStartupPolicy.inspect(f.journal).decision)
            assertFalse(f.root.exists())
            f.assertProjection("corruptJournal", SafetyRecoveryProjectionState.AMBIGUOUS)
        }
    }

    @Test fun actualCurrentWorkerResolvedSameAnchorShowsLogicalRecordOnly() {
        Fixture().use { f ->
            f.genuineResolved()
            f.assertProjection("logicalResolved", SafetyRecoveryProjectionState.RESOLVED_RECORD)
        }
    }

    @Test fun actualResolvedRecordWithChangedOrAbsentTerminalIsAmbiguous() {
        Fixture().use { f ->
            val resolved = f.genuineResolved()
            val old = requireNotNull(f.journal.readForRecovery())
            val new = f.terminalWithoutMarker()
            assertNotEquals(old.id, new.id)
            assertArrayEquals(resolved, f.marker.readBytes())
            f.assertProjection("resolvedDifferentTerminal", SafetyRecoveryProjectionState.AMBIGUOUS)
            assertTrue(f.journalFile.delete()) // Test-owned raw removal, never projection.
            assertNull(f.journal.readForRecovery())
            assertArrayEquals(resolved, f.marker.readBytes())
            f.assertProjection("resolvedAbsentTerminal", SafetyRecoveryProjectionState.AMBIGUOUS)
        }
    }

    @Test fun actualPrepublicationFaultAfterGenericCancellationRemainsAmbiguousAndVisible() {
        Fixture().use { f ->
            val generation = f.pendingTerminal(generic = true)
            val original = f.marker.readBytes()
            assertNotNull(f.generic())
            val alternate = File(f.app.noBackupFilesDir.parentFile, "synthetic-projection-alternate-${UUID.randomUUID()}")
            assertTrue(alternate.mkdir())
            val hit = AtomicBoolean()
            val wrapped = object : ContextWrapper(f.app) {
                override fun getApplicationContext(): Context = this
                override fun getNoBackupFilesDir(): File {
                    if (f.stage.isFile && f.stage.length() > 0) hit.set(true)
                    return if (hit.get()) alternate else f.app.noBackupFilesDir
                }
            }
            assertNotEquals(SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED,
                SafetyDeferredCurrentPlanResolution(wrapped).attempt(generation))
            assertTrue("actual Phase4C publication stage hook", hit.get())
            assertTrue(f.stage.isFile); f.assertCanonicalResolved(f.stage.readBytes(), generation)
            assertArrayEquals(original, f.marker.readBytes())
            assertTrue(alternate.listFiles()!!.isEmpty())
            f.assertExactPair()
            assertNull(f.generic())
            assertNotEquals(SafetyRecoveryStatus.CLEAR, f.store.status())
            println("SAFETY_PHASE4D1_REAL_FAULT currentPair=true stagePresent=true pendingBytesPreserved=true genericAbsent=true")
            f.assertProjection("canceledGenericFault", SafetyRecoveryProjectionState.AMBIGUOUS)
        }
    }

    private class Fixture : AutoCloseable {
        val app = RuntimeEnvironment.getApplication() as SafetyDeferredCurrentPlanResolutionFaultTest.CountingApplication
        val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
        val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        val journal = RestoreOperationJournal(app.filesDir)
        val journalFile = File(app.filesDir, "restore-operation.state")
        val root = File(app.noBackupFilesDir, "safety-deferred-v1")
        val marker = File(root, "safety-deferred.state")
        val stage = File(root, "safety-deferred.resolution-pending")
        val store = SafetyDeferredMarkerStore(app)
        private val plan = SafetyPlan(id = "synthetic-projection-${UUID.randomUUID()}",
            title = "Synthetic projection plan", type = SafetyTripType.HIKE,
            returnAt = System.currentTimeMillis() + 3_600_000L)
        private val sentinelTag = "synthetic-projection-unrelated"
        private val sentinelAction = "ru.dikora.app.SYNTHETIC_PROJECTION_UNRELATED"
        init {
            assertFalse(root.exists()); assertFalse(journalFile.exists())
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(notifications).setNotificationsEnabled(true)
            notifications.createNotificationChannel(NotificationChannel(SafetyReminderScheduler.CHANNEL_ID,
                "Synthetic normal channel", NotificationManager.IMPORTANCE_DEFAULT))
            val unrelated = PendingIntent.getBroadcast(app, 45, Intent(sentinelAction).setPackage(app.packageName), PendingIntent.FLAG_IMMUTABLE)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 9_000_000L, unrelated)
            notifications.notify(sentinelTag, 0, Notification.Builder(app, SafetyReminderScheduler.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Synthetic unrelated").build())
            assertTrue(SharedPreferencesSafetyStorage(app).update { it.copy(plans = listOf(plan)) } is SafetyWriteResult.Success)
        }

        fun terminalWithoutMarker(): RestoreOperationJournal.Record {
            journal.begin()
            return RestoreStartupPolicy.abortInterruptedPreparation(journal, RestoreStartupPolicy.inspect(journal)).also {
                assertEquals(RestoreJournalPhase.ABORTED, it.state); assertEquals(it, journal.readForRecovery())
            }
        }
        fun pendingTerminal(generic: Boolean = false): UUID {
            journal.begin()
            assertEquals(SafetyDeferredMarkOutcome.CREATED, store.mark(SafetyDeferredReason.UNSAFE_JOURNAL))
            RestoreStartupPolicy.abortInterruptedPreparation(journal, RestoreStartupPolicy.inspect(journal))
            if (generic) assertEquals(SafetyRecoveryNoticeOutcome.REQUESTED, SafetyDeferredRecoveryNotice(app).request())
            return requireNotNull(store.noticeCandidate()).generation
        }
        fun generic() = shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID)
        fun genuineResolved(): ByteArray {
            val generation = pendingTerminal(generic = true)
            val raw = app.ownedRaw()
            assertEquals(SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED,
                SafetyDeferredCurrentPlanResolution(app).attempt(generation))
            assertEquals(raw, app.ownedRaw()); assertExactPair()
            assertNull(generic()); assertNull(store.noticeCandidate())
            assertEquals(SafetyRecoveryStatus.CLEAR, store.status())
            val bytes = marker.readBytes(); assertCanonicalResolved(bytes, generation)
            println("SAFETY_PHASE4D1_REAL_RESOLUTION currentPair=true canonicalSameGen=true noDeliveryClaim=true")
            return bytes
        }
        fun assertCanonicalResolved(bytes: ByteArray, generation: UUID) {
            val terminal = requireNotNull(journal.readForRecovery())
            assertTrue(terminal.state.isTerminal)
            val body = "2|RESOLVED|$generation|UNSAFE_JOURNAL|NOTICE_REQUESTED|${terminal.id}|${terminal.state.name}\n"
            val hash = MessageDigest.getInstance("SHA-256").digest(body.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
            assertTrue(bytes.size in 1..512)
            assertArrayEquals((body + "sha256|$hash\n").toByteArray(Charsets.UTF_8), bytes)
        }
        private data class AlarmObserved(val action: String?, val id: String?, val kind: String?, val deadline: Long, val at: Long)
        private fun alarmSnapshot(): List<AlarmObserved> = shadowOf(alarms).scheduledAlarms.map { alarm ->
            val saved = shadowOf(requireNotNull(alarm.operation)).savedIntent
            AlarmObserved(saved.action, saved.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID),
                saved.getStringExtra(SafetyReminderScheduler.EXTRA_KIND),
                saved.getLongExtra(SafetyReminderScheduler.EXTRA_DEADLINE, 0L), alarm.triggerAtTime)
        }.sortedWith(compareBy({ it.action.orEmpty() }, { it.id.orEmpty() }, { it.kind.orEmpty() }, { it.deadline }, { it.at }))
        fun assertExactPair() {
            val deadline = requireNotNull(plan.returnAt)
            val actual = alarmSnapshot().filter { it.id == plan.id }
            assertEquals(2, actual.size)
            assertTrue(actual.all { it.deadline == deadline })
            assertEquals(mapOf(SafetyReminderScheduler.WARNING to deadline - 30 * 60 * 1000L,
                SafetyReminderScheduler.DUE to deadline), actual.associate { requireNotNull(it.kind) to it.at })
        }
        private fun markerEvidence() = root.exists() to
            (if (root.exists()) root.listFiles()!!.associate { it.name to it.readBytes().toList() } else emptyMap())
        private fun journalEvidence() = app.filesDir.listFiles()!!.filter { it.name.startsWith("restore-operation.state") }
            .associate { it.name to it.readBytes().toList() }

        fun assertProjection(case: String, expected: SafetyRecoveryProjectionState) {
            val beforeMarker = markerEvidence(); val beforeJournal = journalEvidence()
            val raw = app.ownedRaw(); val beforeAlarms = alarmSnapshot()
            val beforeNotices = shadowOf(notifications).allNotifications.toList()
            val lease = LocalRestoreWriteBarrier.instance.state()
            val preferencesCalls = AtomicInteger()
            val servicesCalls = AtomicInteger()
            app.safetyOpens.set(0); app.safetyReads.set(0); app.safetyEdits.set(0)
            val observedContext = object : ContextWrapper(app) {
                override fun getApplicationContext(): Context = this
                override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                    preferencesCalls.incrementAndGet()
                    return super.getSharedPreferences(name, mode)
                }
                override fun getSystemService(name: String): Any? {
                    servicesCalls.incrementAndGet()
                    return super.getSystemService(name)
                }
            }
            val actual = SafetyRecoveryProjection(observedContext).observe()
            assertEquals(0, preferencesCalls.get()); assertEquals(0, servicesCalls.get())
            assertEquals(0, app.safetyOpens.get()); assertEquals(0, app.safetyReads.get()); assertEquals(0, app.safetyEdits.get())
            assertEquals(beforeMarker, markerEvidence()); assertEquals(beforeJournal, journalEvidence())
            assertEquals(raw, app.ownedRaw()); assertEquals(beforeAlarms, alarmSnapshot())
            val afterNotices = shadowOf(notifications).allNotifications
            assertEquals(beforeNotices.size, afterNotices.size)
            assertTrue(beforeNotices.all { before -> afterNotices.any { it === before } })
            assertEquals(lease, LocalRestoreWriteBarrier.instance.state())
            println("SAFETY_PHASE4D1_OBSERVED $case $actual evidenceUnchanged=true zeroPrefs=true zeroServices=true zeroPlanAccess=true effectsUnchanged=true")
            assertEquals("SAFETY_PHASE4D1_PROJECTION_UNAVAILABLE $case", expected, actual)
        }

        override fun close() {
            app.onRead = null; app.onFilesRoot = null
            assertEquals(0, LocalRestoreWriteBarrier.instance.state().writers)
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
        }
    }
}
