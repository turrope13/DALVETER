package ru.dikora.app.data.backup

import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.app.Application

/** Test-only policy/ordering harness. Not an Android receiver, alarm, or production startup gate. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PersistedStartupAdmissionHarnessTest {
    @get:Rule val folder = TemporaryFolder()

    private enum class Admission { READY, BLOCKED, UNKNOWN }
    private enum class EntryOutcome { SIMULATED_NORMAL, DEFERRED_REVIEW_REQUIRED }
    private class Spies {
        var preferenceReads = 0
        var reconciliations = 0
        var schedules = 0
        var deliveries = 0
        var cancellations = 0
        var deferred = 0
    }

    // Contract adapter exists ONLY here. Actual journal inspection is production code.
    private fun assess(root: File): Admission = try {
        checkedRestoreRoot(root) // Missing/unusable root is not proven absence of a journal.
        val result = RestoreStartupPolicy.inspect(RestoreOperationJournal(root))
        when (result.decision) {
            RestoreStartupDecision.NO_PENDING_OPERATION -> Admission.READY
            RestoreStartupDecision.PREPARATION_INTERRUPTED, RestoreStartupDecision.RECOVERY_REQUIRED -> Admission.BLOCKED
            RestoreStartupDecision.JOURNAL_UNREADABLE -> when (result.problem) {
                RestoreJournalProblem.CONFLICTING_RECORDS, RestoreJournalProblem.UNCOMMITTED_RECORD,
                RestoreJournalProblem.INVALID_RECORD -> Admission.BLOCKED
                else -> Admission.UNKNOWN
            }
        }
    } catch (_: Exception) {
        Admission.UNKNOWN
    }

    private fun enter(admission: Admission, spies: Spies, boot: Boolean): EntryOutcome {
        if (admission != Admission.READY) {
            spies.deferred++
            return EntryOutcome.DEFERRED_REVIEW_REQUIRED
        }
        // Simulated ordering only; no Android preference store, scheduler or notification is invoked.
        spies.preferenceReads++
        if (boot) { spies.reconciliations++; spies.schedules++ } else spies.deliveries++
        return EntryOutcome.SIMULATED_NORMAL
    }

    private fun assertDeferred(admission: Admission) {
        for (boot in listOf(false, true)) {
            val spies = Spies()
            assertEquals(EntryOutcome.DEFERRED_REVIEW_REQUIRED, enter(admission, spies, boot))
            assertEquals(1, spies.deferred)
            assertEquals(0, spies.preferenceReads + spies.reconciliations + spies.schedules + spies.deliveries + spies.cancellations)
        }
    }

    private fun assertReady(admission: Admission) {
        assertEquals(Admission.READY, admission)
        for (boot in listOf(false, true)) {
            val spies = Spies()
            assertEquals(EntryOutcome.SIMULATED_NORMAL, enter(admission, spies, boot))
            assertEquals(1, spies.preferenceReads)
            assertEquals(if (boot) 1 else 0, spies.reconciliations)
            assertEquals(if (boot) 1 else 0, spies.schedules)
            assertEquals(if (boot) 0 else 1, spies.deliveries)
            assertEquals(0, spies.cancellations + spies.deferred)
        }
    }

    private fun state(root: File, phase: RestoreJournalPhase): RestoreOperationJournal.Record {
        val journal = RestoreOperationJournal(root)
        var record = journal.begin()
        val transitions = when (phase) {
            RestoreJournalPhase.PREPARING -> emptyList()
            RestoreJournalPhase.PREPARED -> listOf(RestoreJournalPhase.PREPARED)
            RestoreJournalPhase.ABORTED -> listOf(RestoreJournalPhase.ABORTED)
            RestoreJournalPhase.APPLYING -> listOf(RestoreJournalPhase.PREPARED, RestoreJournalPhase.APPLYING)
            RestoreJournalPhase.COMMITTED -> listOf(RestoreJournalPhase.PREPARED, RestoreJournalPhase.APPLYING, RestoreJournalPhase.COMMITTED)
            RestoreJournalPhase.ROLLING_BACK -> listOf(RestoreJournalPhase.PREPARED, RestoreJournalPhase.APPLYING, RestoreJournalPhase.ROLLING_BACK)
            RestoreJournalPhase.ROLLED_BACK -> listOf(RestoreJournalPhase.PREPARED, RestoreJournalPhase.APPLYING, RestoreJournalPhase.ROLLING_BACK, RestoreJournalPhase.ROLLED_BACK)
            RestoreJournalPhase.RECOVERY_REQUIRED -> listOf(RestoreJournalPhase.PREPARED, RestoreJournalPhase.APPLYING, RestoreJournalPhase.RECOVERY_REQUIRED)
        }
        for (next in transitions) record = journal.transitionForRecovery(record, next)
        assertEquals(phase, record.state)
        assertEquals(record, journal.readForRecovery())
        return record
    }

    private fun contents(root: File): Map<String, List<Byte>> =
        root.listFiles()!!.associate { it.name to it.readBytes().toList() }

    @Test fun noJournalAndEveryTerminalPhasePermitOnlySimulatedNormalEntry() {
        val empty = folder.newFolder()
        assertReady(assess(empty)); assertTrue(empty.listFiles()!!.isEmpty())
        for (phase in RestoreJournalPhase.values().filter { it.isTerminal }) {
            val root = folder.newFolder(); state(root, phase)
            val before = contents(root)
            assertReady(assess(root))
            assertEquals(before, contents(root))
        }
        println("STARTUP_HARNESS_READY noJournal=true terminal3=true syntheticSpiesOnly=true")
    }

    @Test fun everyNonterminalJournalDefersBeforeSimulatedPreferenceOrReminderSideEffects() {
        for (phase in RestoreJournalPhase.values().filterNot { it.isTerminal }) {
            val root = folder.newFolder(); state(root, phase)
            val before = contents(root)
            val admission = assess(root); assertEquals(Admission.BLOCKED, admission); assertDeferred(admission)
            assertEquals(before, contents(root))
        }
        println("STARTUP_HARNESS_BLOCKED nonterminal5=true zeroSpies=true explicitDeferred=true")
    }

    @Test fun corruptPendingAndConflictingJournalDeferWithoutCleanup() {
        val corrupt = folder.newFolder()
        File(corrupt, "restore-operation.state").writeText("synthetic corrupt")
        val pending = folder.newFolder()
        File(pending, "restore-operation.state.new").writeText("synthetic pending")
        val conflict = folder.newFolder()
        state(conflict, RestoreJournalPhase.ABORTED)
        File(conflict, "restore-operation.state.bak").writeText("synthetic conflict")
        val terminalPending = folder.newFolder()
        state(terminalPending, RestoreJournalPhase.COMMITTED)
        File(terminalPending, "restore-operation.state.new").writeText("synthetic unconfirmed next write")
        for (root in listOf(corrupt, pending, conflict, terminalPending)) {
            val before = contents(root)
            val admission = assess(root); assertEquals(Admission.BLOCKED, admission); assertDeferred(admission)
            assertEquals(before, contents(root))
        }
        println("STARTUP_HARNESS_CORRUPT cases4=true unchanged=true noCleanup=true")
    }

    @Test fun missingOrUnusableRootAndUnfinishedInspectionAreUnknownAndDefer() {
        val missing = File(folder.root, "not-created")
        assertFalse(missing.exists())
        assertEquals(Admission.UNKNOWN, assess(missing)); assertDeferred(assess(missing))
        val notDirectory = folder.newFile()
        assertEquals(Admission.UNKNOWN, assess(notDirectory)); assertDeferred(assess(notDirectory))
        val root = folder.newFolder()
        state(root, RestoreJournalPhase.PREPARING)
        val before = contents(root)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val task = FutureTask {
            entered.countDown()
            release.await()
            assess(root)
        }
        val worker = Thread(task, "synthetic-startup-inspection").apply { isDaemon = true; start() }
        try {
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            val admission = try { task.get(0, TimeUnit.MILLISECONDS) } catch (_: TimeoutException) { Admission.UNKNOWN }
            assertEquals(Admission.UNKNOWN, admission); assertDeferred(admission)
        } finally {
            task.cancel(true); release.countDown(); worker.join(5000)
        }
        assertFalse(worker.isAlive)
        assertEquals(before, contents(root))
        assertEquals(Admission.BLOCKED, assess(root))
        println("STARTUP_HARNESS_UNKNOWN missingRoot=true invalidRoot=true controlledTimeout=true explicitDeferred=true")
    }

    @Test fun freshAssessmentDoesNotReuseReadyAfterNewPendingJournal() {
        val root = folder.newFolder()
        assertReady(assess(root))
        val journal = RestoreOperationJournal(root)
        val preparing = journal.begin()
        val pending = contents(root)
        assertEquals(Admission.BLOCKED, assess(root)); assertDeferred(assess(root))
        assertEquals(pending, contents(root))
        // Explicit test-only terminal transition; never performed by the harness automatically.
        journal.transitionForRecovery(preparing, RestoreJournalPhase.ABORTED)
        val terminal = contents(root)
        assertReady(assess(root)); assertEquals(terminal, contents(root))
        println("STARTUP_HARNESS_FRESH readyPendingBlockedTerminalReady=true noCachedReady=true")
    }
}
