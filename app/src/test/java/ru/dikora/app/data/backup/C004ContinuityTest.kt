package ru.dikora.app.data.backup

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

/** Decision tests only. No store, journal, checkpoint directory or restore executor is opened. */
class C004ContinuityTest {
    private val operation = UUID(0, 4)
    private val baseline = mapOf("primary" to "row-A", "sidecar" to "ref-A", "photo" to "img-A")
    private val candidate = mapOf("primary" to "row-B", "sidecar" to "ref-B", "photo" to "img-B")

    private fun compare(expected: Map<String, String>, actual: Map<String, String>, denied: String? = null):
        RestoreCheckpointVerification {
        val files = expected.map { (name, value) ->
            val bytes = value.toByteArray()
            val evidence = backupByteEvidence(bytes.inputStream(), bytes.size.toLong())
            RestoreCheckpointFile(name, evidence.size, evidence.sha256)
        }
        val sources = actual.map { (name, value) ->
            RestoreSnapshotSource(name) {
                if (name == denied) throw SecurityException("synthetic denial")
                value.byteInputStream()
            }
        }
        return compareRestoreReadback(files, sources) {}
    }

    private fun input(phase: RestoreJournalPhase) = RestoreProtocolInput(
        RestoreOperationJournal.Record(operation, phase),
        RestoreCheckpointEvidence(operation, RestoreCheckpointRole.BASELINE, compare(baseline, baseline.toMap())),
        RestoreCheckpointEvidence(operation, RestoreCheckpointRole.CANDIDATE, compare(candidate, candidate.toMap())),
        exclusiveIsolationProven = true // protocol fixture, not an assertion about app-wide isolation
    )

    private fun decision(live: Map<String, String>, rollback: Boolean = false, denied: String? = null,
                         acknowledged: Boolean = true): RestoreProtocolAction {
        val phase = if (rollback) RestoreJournalPhase.ROLLING_BACK else RestoreJournalPhase.APPLYING
        val role = if (rollback) RestoreCheckpointRole.BASELINE else RestoreCheckpointRole.CANDIDATE
        val verified = compare(if (rollback) baseline else candidate, live, denied).verified && acknowledged
        return nextRestoreAction(input(phase).copy(
            liveResult = if (verified) RestoreLiveResult.VERIFIED else RestoreLiveResult.FAILED_OR_UNCERTAIN,
            liveEvidence = if (verified) RestoreLiveEvidence(operation, role) else null
        ))
    }

    @Test fun everyMixedGenerationIsRejectedInBothDirections() {
        val keys = baseline.keys.toList()
        for (mask in 0..7) {
            val observed = keys.associateWith { key ->
                (if (mask and (1 shl keys.indexOf(key)) != 0) candidate else baseline).getValue(key)
            }
            assertEquals("apply $mask", if (mask == 7) RestoreProtocolAction.RECORD_COMMITTED
                else RestoreProtocolAction.RECORD_ROLLING_BACK, decision(observed))
            assertEquals("rollback $mask", if (mask == 0) RestoreProtocolAction.RECORD_ROLLED_BACK
                else RestoreProtocolAction.RECORD_RECOVERY_REQUIRED, decision(observed, rollback = true))
        }
    }

    @Test fun missingPhotoOrDeniedSidecarCannotConfirmEitherGeneration() {
        assertEquals(RestoreProtocolAction.RECORD_ROLLING_BACK, decision(candidate - "photo"))
        assertEquals(RestoreProtocolAction.RECORD_RECOVERY_REQUIRED, decision(baseline - "photo", true))
        assertEquals(RestoreProtocolAction.RECORD_ROLLING_BACK, decision(candidate, denied = "sidecar"))
        assertEquals(RestoreProtocolAction.RECORD_RECOVERY_REQUIRED, decision(baseline, true, "sidecar"))
    }

    @Test fun exceptionBeforeOrAfterEditorCommitCannotConfirmPublication() {
        for (after in listOf(false, true)) {
            var visible = baseline
            val type = SharedPreferences.Editor::class.java
            val editor = type.cast(Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
                check(method.name == "commit")
                if (after) visible = candidate // atomic in-memory generation swap, not Android durability
                throw IllegalStateException("lost acknowledgement")
            })!!
            val failure = assertThrows(IllegalStateException::class.java) {
                editor.commitRestoreSetting(mutableListOf(), "synthetic")
            }
            assertEquals("lost acknowledgement", failure.message)
            assertEquals(if (after) candidate else baseline, visible)
            assertEquals(RestoreProtocolAction.RECORD_ROLLING_BACK, decision(visible, acknowledged = false))
            assertEquals(RestoreProtocolAction.RECORD_ROLLING_BACK, nextRestoreAction(
                input(RestoreJournalPhase.APPLYING).copy(recoveringAfterRestart = true)))
        }
    }

    @Test fun terminalJournalNeverReplaysAndDoesNotCertifyNewBytes() {
        val terminal = input(RestoreJournalPhase.COMMITTED)
        repeat(2) {
            assertEquals(RestoreProtocolAction.FINISHED, nextRestoreAction(terminal.copy(recoveringAfterRestart = true)))
        }
        assertTrue(compare(candidate, candidate.toMap()).verified)
        assertFalse(compare(candidate, candidate + ("sidecar" to "ref-X")).verified)
        val other = input(RestoreJournalPhase.PREPARED).copy(
            record = RestoreOperationJournal.Record(UUID(0, 5), RestoreJournalPhase.PREPARED))
        assertEquals(RestoreProtocolAction.HOLD, nextRestoreAction(other))
    }

    @Test fun writerAndRestoreExcludeEachOtherInBothOrders() {
        val barrier = RestoreWriteBarrier()
        val worker = Executors.newSingleThreadExecutor()
        try {
            checkNotNull(barrier.tryWriter()).use {
                assertFalse(worker.submit<Boolean> { barrier.tryExclusive()?.use { true } ?: false }
                    .get(5, TimeUnit.SECONDS))
            }
            checkNotNull(barrier.tryExclusive()).use { lease ->
                assertFalse(worker.submit<Boolean> { barrier.tryWriter()?.use { true } ?: false }
                    .get(5, TimeUnit.SECONDS))
                assertTrue(lease.isHeld())
            }
            checkNotNull(barrier.tryWriter()).close()
            assertEquals(RestoreWriteBarrier.State(0, false), barrier.state())
        } finally {
            worker.shutdownNow()
        }
    }
}
