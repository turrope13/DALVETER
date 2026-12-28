package ru.dikora.app.data.safety

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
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

/** Owned synthetic record transitions and controlled raw drift only; no restore of any document. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SafetyDeferredReconciliationEligibilityDriftTest {
    @Test fun genuineCommittedTerminalRecordIsReadOnlyEligibleWithoutDataRestore() {
        val f = Fixture()
        f.terminal(RestoreJournalPhase.COMMITTED)
        f.assertEligible()
        println("SAFETY_PHASE4A_GREEN_CONTROL committedRecord=true sameGenEligible=true noRestore=true evidenceUnchanged=true")
    }

    @Test fun genuineRolledBackTerminalRecordIsReadOnlyEligibleWithoutDataRollback() {
        val f = Fixture()
        f.terminal(RestoreJournalPhase.ROLLED_BACK)
        f.assertEligible()
        println("SAFETY_PHASE4A_GREEN_CONTROL rolledBackRecord=true sameGenEligible=true noRestore=true evidenceUnchanged=true")
    }

    @Test fun rawJournalChangesAfterInitialTerminalObservationDenyEligibility() {
        val f = Fixture()
        val terminal = f.terminal(RestoreJournalPhase.ABORTED)
        val markerBefore = f.marker.readBytes()
        val calls = AtomicInteger()
        var induced: RestoreOperationJournal.Record? = null
        var inducedBytes: ByteArray? = null
        val changed = object : ContextWrapper(f.context) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File {
                if (calls.incrementAndGet() == 1) {
                    // Initial terminal observation precedes the first marker-root access.
                    assertEquals(terminal, f.journal.readForRecovery())
                    induced = f.journal.begin()
                    inducedBytes = f.journalFile.readBytes()
                }
                return f.app.noBackupFilesDir
            }
        }
        assertEquals(SafetyReconciliationEligibility.UNRESOLVED,
            SafetyDeferredReconciliationEligibility(changed).assess(f.generation))
        assertTrue(calls.get() >= 1)
        assertEquals(RestoreJournalPhase.PREPARING, requireNotNull(induced).state)
        assertNotEquals(terminal.id, induced!!.id)
        assertEquals(induced, f.journal.readForRecovery())
        assertArrayEquals(requireNotNull(inducedBytes), f.journalFile.readBytes())
        assertArrayEquals(markerBefore, f.marker.readBytes())
        f.assertNoEffects()
        println("SAFETY_PHASE4A_GREEN_CONTROL journalDrift=true denied=true onlyFixtureMutation=true noEffects=true")
    }

    @Test fun rawMarkerCorruptionBetweenCanonicalObservationsDeniesWithoutRepair() {
        val f = Fixture()
        f.terminal(RestoreJournalPhase.ABORTED)
        val originalJournal = f.journalFile.readBytes()
        val originalMarker = f.marker.readBytes()
        val calls = AtomicInteger()
        val corrupt = "synthetic-marker-drift-after-first-observation".toByteArray()
        val changed = object : ContextWrapper(f.context) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File {
                // Canonical observation has four scope checks; the fifth access begins
                // the second independent observation, so the first genuine record was read.
                if (calls.incrementAndGet() == 5) {
                    assertArrayEquals(originalMarker, f.marker.readBytes())
                    f.marker.writeBytes(corrupt)
                }
                return f.app.noBackupFilesDir
            }
        }
        assertEquals(SafetyReconciliationEligibility.UNRESOLVED,
            SafetyDeferredReconciliationEligibility(changed).assess(f.generation))
        assertTrue(calls.get() >= 5)
        assertArrayEquals(corrupt, f.marker.readBytes())
        assertArrayEquals(originalJournal, f.journalFile.readBytes())
        assertEquals(setOf(f.marker.name), f.root.list()!!.toSet())
        f.assertNoEffects()
        println("SAFETY_PHASE4A_GREEN_CONTROL markerDrift=true denied=true noRepair=true noEffects=true")
    }

    @Test fun markerRootChangesBetweenCanonicalObservationsDenyWithoutCreatingAlternateMarker() {
        val f = Fixture()
        f.terminal(RestoreJournalPhase.ABORTED)
        val originalJournal = f.journalFile.readBytes()
        val originalMarker = f.marker.readBytes()
        val alternate = File(f.app.noBackupFilesDir.parentFile, "synthetic-eligibility-other-${UUID.randomUUID()}")
        assertTrue(alternate.mkdir())
        val calls = AtomicInteger()
        val changed = object : ContextWrapper(f.context) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File =
                if (calls.incrementAndGet() >= 5) alternate else f.app.noBackupFilesDir
        }
        assertEquals(SafetyReconciliationEligibility.UNRESOLVED,
            SafetyDeferredReconciliationEligibility(changed).assess(f.generation))
        assertTrue(calls.get() >= 5)
        assertTrue(alternate.listFiles()!!.isEmpty())
        assertArrayEquals(originalMarker, f.marker.readBytes())
        assertArrayEquals(originalJournal, f.journalFile.readBytes())
        assertEquals(SafetyRecoveryStatus.PENDING, f.store.status())
        f.assertNoEffects()
        println("SAFETY_PHASE4A_GREEN_CONTROL rootDrift=true denied=true alternateUnchanged=true noEffects=true")
    }

    private class Fixture {
        val app = RuntimeEnvironment.getApplication()
        val journal = RestoreOperationJournal(app.filesDir)
        val journalFile = File(app.filesDir, "restore-operation.state")
        val root = File(app.noBackupFilesDir, "safety-deferred-v1")
        val marker = File(root, "safety-deferred.state")
        private val reads = AtomicInteger()
        val context = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                reads.incrementAndGet(); throw AssertionError("Eligibility must not access any preferences")
            }
        }
        val store = SafetyDeferredMarkerStore(context)
        val generation: UUID
        private val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
        private val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        init {
            assertFalse(journalFile.exists()); assertFalse(root.exists())
            journal.begin()
            assertEquals(SafetyDeferredMarkOutcome.CREATED, store.mark(SafetyDeferredReason.UNSAFE_JOURNAL))
            generation = requireNotNull(store.noticeCandidate()).generation
            assertNoEffects()
        }
        fun terminal(phase: RestoreJournalPhase): RestoreOperationJournal.Record {
            val preparing = requireNotNull(journal.readForRecovery())
            val actual = if (phase == RestoreJournalPhase.ABORTED) {
                RestoreStartupPolicy.abortInterruptedPreparation(journal, RestoreStartupPolicy.inspect(journal))
            } else {
                val prepared = journal.transitionForRecovery(preparing, RestoreJournalPhase.PREPARED)
                val applying = journal.transitionForRecovery(prepared, RestoreJournalPhase.APPLYING)
                if (phase == RestoreJournalPhase.COMMITTED) journal.transitionForRecovery(applying, phase)
                else {
                    assertEquals(RestoreJournalPhase.ROLLED_BACK, phase)
                    val rolling = journal.transitionForRecovery(applying, RestoreJournalPhase.ROLLING_BACK)
                    journal.transitionForRecovery(rolling, phase)
                }
            }
            assertEquals(phase, actual.state)
            assertEquals(actual, journal.readForRecovery())
            assertEquals(RestoreStartupAssessment(RestoreStartupDecision.NO_PENDING_OPERATION, actual),
                RestoreStartupPolicy.inspect(journal))
            return actual
        }
        fun assertEligible() {
            val markerBefore = marker.readBytes(); val journalBefore = journalFile.readBytes()
            assertEquals(SafetyReconciliationEligibility.ELIGIBLE_FOR_FRESH_RECONCILIATION,
                SafetyDeferredReconciliationEligibility(context).assess(generation))
            assertEquals(SafetyRecoveryStatus.PENDING, store.status())
            assertArrayEquals(markerBefore, marker.readBytes()); assertArrayEquals(journalBefore, journalFile.readBytes())
            assertEquals(setOf(marker.name), root.list()!!.toSet())
            assertNoEffects()
        }
        fun assertNoEffects() {
            assertEquals(0, reads.get())
            assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
            assertTrue(shadowOf(notifications).allNotifications.isEmpty())
            assertEquals(0, LocalRestoreWriteBarrier.instance.state().writers)
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
            assertNotEquals(SafetyRecoveryStatus.CLEAR, store.status())
        }
    }
}
