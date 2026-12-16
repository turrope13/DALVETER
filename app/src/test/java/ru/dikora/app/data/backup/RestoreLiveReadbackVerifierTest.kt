package ru.dikora.app.data.backup

import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestoreLiveReadbackVerifierTest {
    @get:Rule val folder = TemporaryFolder()

    private inner class Fixture {
        private val journal = RestoreOperationJournal(folder.newFolder())
        private val snapshotRoot = folder.newFolder()
        private val referenceRoot = folder.newFolder()
        private val liveRoot = folder.newFolder()
        private val snapshots = RestoreSnapshotStore(snapshotRoot, 1024)
        private val references = RestoreSnapshotReferenceStore(referenceRoot)
        private val verifier = RestoreLiveReadbackVerifier(references, snapshots)
        val before = linkedMapOf("MAP" to "before-map", "PLANNER" to "before-plan")
        val after = linkedMapOf("MAP" to "after-map", "PLANNER" to "after-plan")
        private val prepared = RestorePreparationCoordinator(journal, snapshots, references)
            .prepare(sources(before), sources(after), isolationStillHeld = { true })
        var operation: RestoreOperationJournal.Record? = journal.transition(prepared, RestoreJournalPhase.APPLYING)
        var isolated = true

        fun verify(
            role: RestoreCheckpointRole = RestoreCheckpointRole.CANDIDATE,
            expected: RestoreOperationJournal.Record = checkNotNull(operation),
            readback: () -> List<RestoreSnapshotSource> = { sources(after) },
            checkCancellation: () -> Unit = {}
        ) = verifier.verify(expected, role, { operation }, { isolated }, readback, checkCancellation)

        fun useBaseline() {
            operation = journal.transition(checkNotNull(operation), RestoreJournalPhase.ROLLING_BACK)
        }

        fun sources(values: Map<String, String>): List<RestoreSnapshotSource> =
            values.map { (name, content) -> RestoreSnapshotSource(name) { ByteArrayInputStream(content.toByteArray()) } }

        fun writeSyntheticLiveFiles(values: Map<String, String>) {
            values.forEach { (name, content) -> File(liveRoot, name).writeText(content) }
        }

        fun filesReadback(): List<RestoreSnapshotSource> =
            checkNotNull(liveRoot.listFiles()).map { file -> RestoreSnapshotSource(file.name) { file.inputStream() } }

        fun liveContents() = checkNotNull(liveRoot.listFiles()).associate { it.name to it.readText() }

        fun damageStagedCandidate() {
            File(snapshotRoot, "${prepared.id}/CANDIDATE/data/PLANNER").writeText("not-staged")
        }

        fun tamperIndependentReference() {
            checkNotNull(referenceRoot.listFiles()).single().appendText("untrusted-fixture")
        }
    }

    @Test fun realSyntheticFilesMatchOnlyTheSelectedPinnedRoleWithoutMutatingInputs() {
        val f = Fixture()
        f.writeSyntheticLiveFiles(f.after)
        val applying = f.operation
        assertTrue(f.verify(readback = f::filesReadback).verified)
        val wrongPhase = f.verify(RestoreCheckpointRole.BASELINE, readback = { error("unexpected live read") })
        assertFalse(wrongPhase.verified)
        assertEquals(applying, f.operation)
        assertEquals(f.after, f.liveContents())

        f.useBaseline()
        f.writeSyntheticLiveFiles(f.before)
        val rollingBack = f.operation
        assertTrue(f.verify(RestoreCheckpointRole.BASELINE, readback = f::filesReadback).verified)
        assertFalse(f.verify(readback = { error("unexpected live read") }).verified)
        assertEquals(rollingBack, f.operation)
        assertEquals(f.before, f.liveContents())
    }

    @Test fun missingExtraOrDuplicateModuleFailsBeforeAnySourceIsOpened() {
        val f = Fixture()
        fun denied(name: String) = RestoreSnapshotSource(name) { error("unexpected open: $name") }
        val badSets = listOf(
            listOf(denied("MAP")),
            listOf(denied("MAP"), denied("PLANNER"), denied("EXTRA")),
            listOf(denied("MAP"), denied("MAP"))
        )
        for (sources in badSets) {
            val result = f.verify(readback = { sources })
            assertFalse(result.verified)
            assertTrue(result.reason.orEmpty().contains("module"))
        }
    }

    @Test fun sameLengthMismatchShortStreamAndSingleExtraByteAllFail() {
        val f = Fixture()
        fun result(map: String) = f.verify(readback = { f.sources(f.after + ("MAP" to map)) })
        assertEquals("Readback checksum mismatch: MAP", result("other-map").reason)
        assertEquals("Readback length mismatch: MAP", result("after").reason)
        assertEquals("Readback length mismatch: MAP", result("after-map-extra").reason)
        val unread = RestoreSnapshotSource("MAP") { throw IOException("synthetic open failure") }
        val readFailed = f.verify(readback = { listOf(unread, f.sources(f.after).last()) })
        assertEquals("Readback stream cannot be read", readFailed.reason)
    }

    @Test fun stagedDamageFailsBeforeReadbackProviderIsCalled() {
        val f = Fixture()
        f.damageStagedCandidate()
        val result = f.verify(readback = { error("damaged checkpoint must prevent live reads") })
        assertFalse(result.verified)
        assertNotNull(result.reason)
    }

    @Test fun evidenceChangedWhileReadingCannotProduceSuccess() {
        val f = Fixture()
        val live = f.sources(f.after)
        val last = RestoreSnapshotSource("PLANNER") {
            f.tamperIndependentReference()
            live.last().open()
        }
        assertFalse(f.verify(readback = { listOf(live.first(), last) }).verified)
    }

    @Test fun losingIsolationOrCurrentOperationDuringReadClosesStreamAndRejectsEvidence() {
        for (loseIsolation in listOf(true, false)) {
            val f = Fixture()
            var closed = false
            val interrupted = RestoreSnapshotSource("MAP") {
                object : ByteArrayInputStream(f.after.getValue("MAP").toByteArray()) {
                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        if (loseIsolation) f.isolated = false else f.operation = null
                        return super.read(b, off, len)
                    }
                    override fun close() { closed = true; super.close() }
                }
            }
            val result = f.verify(readback = { listOf(interrupted, f.sources(f.after).last()) })
            assertEquals("Readback operation or isolation changed", result.reason)
            assertTrue(closed)
        }
    }

    @Test fun cancellationPropagatesAndClosesAlreadyOpenedStream() {
        val f = Fixture()
        var cancel = false
        var closed = false
        val cancellation = CancellationException("synthetic readback cancelled")
        val source = RestoreSnapshotSource("MAP") {
            object : InputStream() {
                override fun read(): Int = error("only bounded bulk reads are expected")
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    cancel = true
                    b[off] = 1
                    return 1
                }
                override fun close() { closed = true }
            }
        }
        val failure = assertThrows(CancellationException::class.java) {
            f.verify(readback = { listOf(source, f.sources(f.after).last()) },
                checkCancellation = { if (cancel) throw cancellation })
        }
        assertSame(cancellation, failure)
        assertTrue(closed)
    }

    @Test fun stagedFileChangedDuringAReadIsRecheckedBeforeSuccess() {
        val f = Fixture()
        val live = f.sources(f.after)
        val last = RestoreSnapshotSource("PLANNER") {
            f.damageStagedCandidate()
            live.last().open()
        }
        assertFalse(f.verify(readback = { listOf(live.first(), last) }).verified)
    }
}
