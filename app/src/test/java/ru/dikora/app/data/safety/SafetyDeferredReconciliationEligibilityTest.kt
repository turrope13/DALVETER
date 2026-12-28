package ru.dikora.app.data.safety

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.dikora.app.data.backup.*

/** Genuine owned journal/marker filesystem, read-only eligibility only, Android OS shadows empty. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SafetyDeferredReconciliationEligibilityTest {
    @Test fun genuinePendingSameGenerationAndExplicitAbortedTerminalShouldBeEligibleReadOnly() {
        val f = Fixture()
        val pending = f.pending()
        f.abortPreparation()
        val before = f.evidence()
        val actual = f.probe().assess(pending.generation)
        f.assertUnchanged(before)
        assertEquals(SafetyRecoveryStatus.PENDING, f.store.status())
        println("SAFETY_PHASE4A_VALID_OBSERVED $actual actualAbortedTerminal=true genuinePending=true exactGeneration=true evidenceUnchanged=true noPlanAccess=true noEffects=true")
        assertEquals("SAFETY_PHASE4A_VALID_ELIGIBILITY_UNAVAILABLE",
            SafetyReconciliationEligibility.ELIGIBLE_FOR_FRESH_RECONCILIATION, actual)
    }

    @Test fun genuineUnavailableAdmissionMarkerWithoutJournalIsNotEligible() {
        val f = Fixture()
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { lease ->
            assertTrue(lease.isHeld())
            assertFalse(f.journalFile.exists())
            assertEquals(SafetyDeferredMarkOutcome.CREATED, f.store.mark(SafetyDeferredReason.NORMAL_ADMISSION_UNAVAILABLE))
            assertTrue(lease.isHeld())
        }
        val pending = requireNotNull(f.store.noticeCandidate())
        assertFalse(f.journalFile.exists())
        assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, RestoreStartupPolicy.inspect(f.journal).decision)
        assertNull(f.journal.readForRecovery())
        f.deny(pending.generation, "absentJournal")
    }

    @Test fun explicitTerminalWithoutDurableMarkerIsNotEligible() {
        val f = Fixture()
        f.journal.begin()
        f.abortPreparation()
        assertFalse(f.root.exists())
        f.deny(UUID.randomUUID(), "absentMarker")
        assertFalse(f.root.exists())
    }

    @Test fun genuinePendingPreparedJournalIsNotEligible() {
        val f = Fixture()
        val pending = f.pending()
        val preparing = requireNotNull(f.journal.readForRecovery())
        val prepared = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
        assertEquals(prepared, f.journal.readForRecovery())
        assertEquals(RestoreStartupDecision.PREPARATION_INTERRUPTED, RestoreStartupPolicy.inspect(f.journal).decision)
        f.deny(pending.generation, "preparedJournal")
    }

    @Test fun genuinePendingCorruptJournalIsNotEligibleAndEvidenceIsPreserved() {
        val f = Fixture()
        val pending = f.pending()
        f.journalFile.writeText("synthetic-corrupt-terminal-proof")
        assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, RestoreStartupPolicy.inspect(f.journal).decision)
        f.deny(pending.generation, "corruptJournal")
    }

    @Test fun wrongGenerationCannotBeEligibleEvenWithActualTerminal() {
        val f = Fixture()
        val pending = f.pending()
        f.abortPreparation()
        val wrong = UUID.randomUUID()
        assertNotEquals(pending.generation, wrong)
        f.deny(wrong, "wrongGeneration")
    }

    @Test fun heldExclusiveCannotBeEligibleEvenWithActualTerminalAndPendingMarker() {
        val f = Fixture()
        val pending = f.pending()
        f.abortPreparation()
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { lease ->
            assertTrue(lease.isHeld())
            f.deny(pending.generation, "heldExclusive")
            assertTrue(lease.isHeld())
        }
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { assertTrue(it.isHeld()) }
    }

    @Test fun conflictingMarkerStageCannotBeEligibleOrNormalized() {
        val f = Fixture()
        val pending = f.pending()
        f.abortPreparation()
        val stage = File(f.root, "safety-deferred.notice-pending")
        assertTrue(stage.createNewFile())
        stage.writeText("synthetic-interrupted-claimed-marker")
        assertNull(f.store.noticeCandidate())
        f.deny(pending.generation, "conflictingStage")
        assertTrue(stage.isFile)
    }

    private class Fixture {
        val app = RuntimeEnvironment.getApplication()
        val journal = RestoreOperationJournal(app.filesDir)
        val journalFile = File(app.filesDir, "restore-operation.state")
        val root = File(app.noBackupFilesDir, "safety-deferred-v1")
        private val marker = File(root, "safety-deferred.state")
        private val preferencesAccess = AtomicInteger()
        private val context = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): android.content.SharedPreferences {
                preferencesAccess.incrementAndGet()
                throw AssertionError("Eligibility must not access any preferences")
            }
        }
        private val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
        private val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        val store = SafetyDeferredMarkerStore(context)
        init {
            assertFalse(journalFile.exists()); assertFalse(root.exists())
            requireDisjointRestoreRoots(checkedRestoreRoot(app.noBackupFilesDir), checkedRestoreRoot(app.filesDir))
            assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, RestoreStartupPolicy.inspect(journal).decision)
            assertNoEffects()
        }
        fun probe() = SafetyDeferredReconciliationEligibility(context)
        fun pending(): SafetyDeferredMarkerStore.NoticeCandidate {
            journal.begin()
            assertEquals(RestoreStartupDecision.PREPARATION_INTERRUPTED, RestoreStartupPolicy.inspect(journal).decision)
            assertEquals(SafetyDeferredMarkOutcome.CREATED, store.mark(SafetyDeferredReason.UNSAFE_JOURNAL))
            val pending = requireNotNull(store.noticeCandidate())
            assertFalse(pending.requested)
            assertTrue(marker.isFile); assertEquals(SafetyRecoveryStatus.PENDING, store.status())
            assertEquals(setOf(marker.name), root.list()!!.toSet())
            return pending
        }
        fun abortPreparation() {
            val observed = RestoreStartupPolicy.inspect(journal)
            assertEquals(RestoreStartupDecision.PREPARATION_INTERRUPTED, observed.decision)
            val actual = RestoreStartupPolicy.abortInterruptedPreparation(journal, observed)
            assertEquals(RestoreJournalPhase.ABORTED, actual.state)
            assertEquals(actual, journal.readForRecovery())
            assertEquals(RestoreStartupAssessment(RestoreStartupDecision.NO_PENDING_OPERATION, actual),
                RestoreStartupPolicy.inspect(journal))
        }
        data class Evidence(val journalFiles: Map<String, List<Byte>>, val markerRootPresent: Boolean,
                            val markerFiles: Map<String, List<Byte>>, val lease: RestoreWriteBarrier.State)
        fun evidence(): Evidence {
            val journalFiles = app.filesDir.listFiles()!!.filter { it.name.startsWith("restore-operation.state") }
                .associate { it.name to it.readBytes().toList() }
            val markerFiles = if (root.exists()) root.listFiles()!!.associate { it.name to it.readBytes().toList() }
                else emptyMap()
            return Evidence(journalFiles, root.exists(), markerFiles, LocalRestoreWriteBarrier.instance.state())
        }
        fun assertUnchanged(before: Evidence) {
            assertEquals(before, evidence())
            assertNotEquals(SafetyRecoveryStatus.CLEAR, store.status())
            assertNoEffects()
        }
        fun deny(generation: UUID, case: String) {
            val before = evidence()
            val actual = probe().assess(generation)
            assertUnchanged(before)
            assertEquals(SafetyReconciliationEligibility.UNRESOLVED, actual)
            println("SAFETY_PHASE4A_CONTROL $case unresolved=true evidenceUnchanged=true noPlanAccess=true noEffects=true")
        }
        private fun assertNoEffects() {
            assertEquals(0, preferencesAccess.get())
            assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
            assertTrue(shadowOf(notifications).allNotifications.isEmpty())
        }
    }
}
