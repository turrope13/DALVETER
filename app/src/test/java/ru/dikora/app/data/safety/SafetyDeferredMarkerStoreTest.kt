package ru.dikora.app.data.safety

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ru.dikora.app.data.backup.*

/** Owned synthetic marker filesystem only; no receiver, plan storage or notification. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SafetyDeferredMarkerStoreTest {
    @Test fun genuineUnsafeJournalShouldCreateCanonicalPendingAndCoalesceAcrossReopen() {
        val f = Fixture()
        val preparing = f.journal.begin()
        assertEquals(RestoreStartupDecision.PREPARATION_INTERRUPTED, RestoreStartupPolicy.inspect(f.journal).decision)
        assertFalse(f.root.exists())
        val outcome = f.store().mark(SafetyDeferredReason.UNSAFE_JOURNAL)
        println("SAFETY_MARKER_VALID_OBSERVED $outcome actualUnsafeJournal=true independentRoot=true syntheticOnly=true noPlanReads=true")
        assertEquals(SafetyDeferredMarkOutcome.CREATED, outcome)
        val marker = f.marker()
        val pinned = marker.readBytes()
        val generation = readCanonicalPending(pinned)
        assertEquals(SafetyRecoveryStatus.PENDING, f.store().status())
        assertFalse(f.store().eligibleForFreshReconciliation(generation))
        assertEquals(SafetyDeferredMarkOutcome.COALESCED, f.store().mark(SafetyDeferredReason.UNKNOWN_JOURNAL))
        assertArrayEquals(pinned, marker.readBytes())
        assertEquals(setOf(marker.name), f.root.list()!!.toSet())
        val aborted = f.journal.transitionForRecovery(preparing, RestoreJournalPhase.ABORTED)
        assertEquals(aborted, f.journal.readForRecovery())
        assertTrue(f.store().eligibleForFreshReconciliation(generation))
        assertFalse(f.store().eligibleForFreshReconciliation(UUID.randomUUID()))
        // Eligibility is read-only. Same-generation terminal journal alone may not clear.
        assertEquals(SafetyRecoveryStatus.PENDING, f.store().status())
        assertArrayEquals(pinned, marker.readBytes())
    }

    @Test fun unusableIndependentRootCannotCommitOrClaimClear() {
        val f = Fixture()
        f.journal.begin()
        // Real filesystem obstruction at the exact owned root; no privileged chmod or injected receipt.
        assertTrue(f.root.createNewFile())
        val original = "synthetic-root-obstruction".toByteArray()
        f.root.writeBytes(original)
        assertEquals(SafetyDeferredMarkOutcome.UNRESOLVED, f.store().mark(SafetyDeferredReason.UNSAFE_JOURNAL))
        assertNotEquals(SafetyRecoveryStatus.CLEAR, f.store().status())
        assertArrayEquals(original, f.root.readBytes())
        assertFalse(f.store().eligibleForFreshReconciliation(UUID.randomUUID()))
    }

    @Test fun partialCorruptAndConflictingMarkerBytesAreNeverOverwrittenOrCleared() {
        val f = Fixture()
        f.journal.begin()
        assertTrue(f.root.mkdir())
        val base = f.marker()
        val states = listOf(base to byteArrayOf(1,2), File(f.root, "${base.name}.new") to byteArrayOf(3,4),
            File(f.root, "${base.name}.bak") to byteArrayOf(5,6))
        for ((file, bytes) in states) {
            assertTrue(file.createNewFile()); file.writeBytes(bytes)
            assertEquals(SafetyDeferredMarkOutcome.UNRESOLVED, f.store().mark(SafetyDeferredReason.UNSAFE_JOURNAL))
            assertNotEquals(SafetyRecoveryStatus.CLEAR, f.store().status())
            assertFalse(f.store().eligibleForFreshReconciliation(UUID.randomUUID()))
            for ((existing, expected) in states.filter { it.first.exists() }) assertArrayEquals(expected, existing.readBytes())
        }
        assertEquals(states.map { it.first.name }.toSet(), f.root.list()!!.toSet())
    }

    @Test fun unsafeOrIndeterminateJournalWithoutMarkerNeverClaimsClearOrEligible() {
        val f = Fixture()
        f.journal.begin()
        assertNotEquals(SafetyRecoveryStatus.CLEAR, f.store().status())
        assertFalse(f.store().eligibleForFreshReconciliation(UUID.randomUUID()))
        assertFalse(f.root.exists())
        val journalFile = File(f.app.filesDir, "restore-operation.state")
        val hostile = "synthetic-corrupt".toByteArray()
        journalFile.writeBytes(hostile)
        assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, RestoreStartupPolicy.inspect(f.journal).decision)
        assertNotEquals(SafetyRecoveryStatus.CLEAR, f.store().status())
        assertFalse(f.store().eligibleForFreshReconciliation(UUID.randomUUID()))
        assertArrayEquals(hostile, journalFile.readBytes())
        assertFalse(f.root.exists())
    }

    @Test fun concurrentSameProcessMarksCreateOneGenerationAndCoalesceAcrossReopen() {
        val f = Fixture()
        f.journal.begin()
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val tasks = List(2) {
            FutureTask {
                ready.countDown()
                check(start.await(5, TimeUnit.SECONDS))
                f.store().mark(SafetyDeferredReason.UNSAFE_JOURNAL)
            }
        }
        val threads = tasks.map { task -> Thread(task, "synthetic-marker-writer").apply { isDaemon = true; start() } }
        try {
            assertTrue(ready.await(5, TimeUnit.SECONDS)); start.countDown()
            assertEquals(setOf(SafetyDeferredMarkOutcome.CREATED, SafetyDeferredMarkOutcome.COALESCED),
                tasks.map { it.get(10, TimeUnit.SECONDS) }.toSet())
        } finally {
            start.countDown(); tasks.forEach { it.cancel(true) }; threads.forEach { it.join(5000) }
        }
        assertTrue(threads.none { it.isAlive })
        val pinned = f.marker().readBytes()
        readCanonicalPending(pinned)
        assertEquals(SafetyDeferredMarkOutcome.COALESCED, f.store().mark(SafetyDeferredReason.UNKNOWN_JOURNAL))
        assertEquals(SafetyRecoveryStatus.PENDING, f.store().status())
        assertArrayEquals(pinned, f.marker().readBytes())
        assertEquals(setOf(f.marker().name), f.root.list()!!.toSet())
        println("SAFETY_MARKER_CONCURRENT oneCreatedOneCoalesced=true unchanged=true")
    }

    @Test fun postWriteRootChangeCannotConfirmCommitAndOriginalMarkerRemainsPending() {
        val f = Fixture()
        f.journal.begin()
        val alternate = File(f.app.noBackupFilesDir.parentFile, "synthetic-other-no-backup-${UUID.randomUUID()}")
        assertTrue(alternate.mkdir())
        val changed = object : ContextWrapper(f.app) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int) =
                throw AssertionError("Marker must not access any preferences")
            override fun getNoBackupFilesDir(): File =
                if (f.marker().isFile && f.marker().length() > 0) alternate else f.app.noBackupFilesDir
        }
        val uncertain = SafetyDeferredMarkerStore(changed)
        assertEquals(SafetyDeferredMarkOutcome.UNRESOLVED, uncertain.mark(SafetyDeferredReason.UNSAFE_JOURNAL))
        val actual = f.marker().readBytes()
        readCanonicalPending(actual) // genuine write happened; root confirmation still failed.
        assertNotEquals(SafetyRecoveryStatus.CLEAR, uncertain.status())
        assertFalse(File(alternate, "safety-deferred-v1").exists())
        assertEquals(SafetyRecoveryStatus.PENDING, f.store().status())
        assertArrayEquals(actual, f.marker().readBytes())
        println("SAFETY_MARKER_POSTWRITE_UNCERTAIN actualFile=true changedRootDenied=true originalPending=true")
    }

    @Test fun cleanNoPendingJournalDoesNotCreateMarkerOrClaimReconciled() {
        val f = Fixture()
        assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, RestoreStartupPolicy.inspect(f.journal).decision)
        assertEquals(SafetyRecoveryStatus.CHECKING, f.store().status())
        assertFalse(f.store().eligibleForFreshReconciliation(UUID.randomUUID()))
        assertFalse(f.root.exists())
        assertTrue(f.root.mkdir())
        assertEquals(SafetyRecoveryStatus.CHECKING, f.store().status())
        assertTrue(f.root.listFiles()!!.isEmpty())
        assertFalse(f.store().eligibleForFreshReconciliation(UUID.randomUUID()))
        assertTrue(f.app.filesDir.listFiles()!!.none { it.name.startsWith("restore-operation.state") })
        println("SAFETY_MARKER_CLEAN_ABSENCE journalReady=true statusChecking=true noMarkerWrite=true")
    }

    @Test fun symlinkRootOrMarkerIsNotFollowedOrOverwritten() {
        val f = Fixture()
        f.journal.begin()
        val elsewhere = File(f.app.noBackupFilesDir.parentFile, "synthetic-symlink-target-${UUID.randomUUID()}")
        assertTrue(elsewhere.mkdir())
        Files.createSymbolicLink(f.root.toPath(), elsewhere.toPath())
        assertEquals(SafetyDeferredMarkOutcome.UNRESOLVED, f.store().mark(SafetyDeferredReason.UNSAFE_JOURNAL))
        assertTrue(elsewhere.listFiles()!!.isEmpty())
        assertTrue(Files.isSymbolicLink(f.root.toPath()))
        Files.delete(f.root.toPath()) // test-owned link only, not its target.
        assertTrue(f.root.mkdir())
        val target = File(elsewhere, "synthetic-marker-target")
        val bytes = "owned target".toByteArray(); assertTrue(target.createNewFile()); target.writeBytes(bytes)
        Files.createSymbolicLink(f.marker().toPath(), target.toPath())
        assertEquals(SafetyDeferredMarkOutcome.UNRESOLVED, f.store().mark(SafetyDeferredReason.UNSAFE_JOURNAL))
        assertNotEquals(SafetyRecoveryStatus.CLEAR, f.store().status())
        assertTrue(Files.isSymbolicLink(f.marker().toPath()))
        assertArrayEquals(bytes, target.readBytes())
        println("SAFETY_MARKER_SYMLINK rootDenied=true markerDenied=true targetUnchanged=true")
    }

    private fun readCanonicalPending(bytes: ByteArray): UUID {
        assertTrue(bytes.size in 1..512)
        val text = bytes.toString(Charsets.UTF_8)
        assertArrayEquals(bytes, text.toByteArray(Charsets.UTF_8))
        val lines = text.split('\n')
        assertEquals(3, lines.size); assertEquals("", lines.last())
        val fields = lines[0].split('|')
        assertEquals(5, fields.size)
        assertEquals("1", fields[0]); assertEquals("PENDING", fields[1])
        val id = UUID.fromString(fields[2]); assertEquals(id.toString(), fields[2])
        assertEquals("UNSAFE_JOURNAL", fields[3]); assertEquals("NOTICE_NOT_REQUESTED", fields[4])
        val body = (lines[0] + "\n").toByteArray(Charsets.UTF_8)
        val hash = MessageDigest.getInstance("SHA-256").digest(body).joinToString("") { "%02x".format(it) }
        assertEquals("sha256|$hash", lines[1])
        return id
    }

    private class Fixture {
        val app = RuntimeEnvironment.getApplication()
        val journal = RestoreOperationJournal(app.filesDir)
        val root = File(app.noBackupFilesDir, "safety-deferred-v1")
        private val guardedContext = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int) =
                throw AssertionError("Marker must not access any preferences")
        }
        init {
            val parent = checkedRestoreRoot(app.noBackupFilesDir)
            requireDisjointRestoreRoots(parent, checkedRestoreRoot(app.filesDir))
            assertFalse(root.exists())
            assertFalse(File(app.filesDir, "restore-operation.state").exists())
            check(root.canonicalFile == root.absoluteFile && root.parentFile.canonicalFile.toPath() == parent)
        }
        fun store() = SafetyDeferredMarkerStore(guardedContext)
        fun marker() = File(root, "safety-deferred.state")
    }
}
