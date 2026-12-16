package ru.dikora.app.data.backup

import java.io.IOException
import java.security.MessageDigest

/**
 * Verifies readback against an independently anchored snapshot. This is deliberately not a
 * RestoreExecutionSession: it cannot apply a checkpoint or advance the journal.
 * All supplied readers and the operation observer must be read-only. The caller must hold
 * actual isolation across every module until the execution controller accepts the evidence.
 */
internal class RestoreLiveReadbackVerifier(
    private val references: RestoreSnapshotReferenceStore,
    private val snapshots: RestoreSnapshotStore
) {
    fun verify(
        expectedOperation: RestoreOperationJournal.Record,
        role: RestoreCheckpointRole,
        currentOperation: () -> RestoreOperationJournal.Record?,
        isolationStillHeld: () -> Boolean,
        readbackSources: () -> List<RestoreSnapshotSource>,
        checkCancellation: () -> Unit = {}
    ): RestoreCheckpointVerification {
        fun failure(reason: String) = RestoreCheckpointVerification(false, reason)
        checkCancellation()
        val expectedPhase = when (role) {
            RestoreCheckpointRole.CANDIDATE -> RestoreJournalPhase.APPLYING
            RestoreCheckpointRole.BASELINE -> RestoreJournalPhase.ROLLING_BACK
        }
        if (expectedOperation.state != expectedPhase) return failure("Readback role does not match the operation phase")

        fun guard() {
            checkCancellation()
            if (!isolationStillHeld() || currentOperation() != expectedOperation) throw ReadbackAdmissionLost()
        }

        return try {
            guard()
            try {
                requireDisjointRestoreRoots(references.storageRoot(), snapshots.storageRoot())
            } catch (_: IllegalArgumentException) {
                return failure("Invalid readback evidence roots")
            }
            val pair = references.read(expectedOperation.id, ::guard)
            val selected = if (role == RestoreCheckpointRole.BASELINE) pair.baseline else pair.candidate
            val result = snapshots.verifyReadback(selected, readbackSources, ::guard)
            guard()
            if (!result.verified) return result
            val confirmed = references.read(expectedOperation.id, ::guard)
            guard()
            if (pair != confirmed) failure("Independent readback reference changed") else result
        } catch (_: ReadbackAdmissionLost) {
            failure("Readback operation or isolation changed")
        } catch (_: IOException) {
            failure("Readback evidence cannot be read")
        } catch (_: SecurityException) {
            failure("Readback access denied")
        }
    }

    // Do not catch cancellation or turn a test double's programming failure into success.
    private class ReadbackAdmissionLost : IllegalStateException()
}

/** Exact logical module inventory and bounded streaming comparison. Does not open for writing. */
internal fun compareRestoreReadback(
    expected: List<RestoreCheckpointFile>,
    observed: List<RestoreSnapshotSource>,
    checkCancellation: () -> Unit
): RestoreCheckpointVerification {
    fun failure(reason: String) = RestoreCheckpointVerification(false, reason)
    checkCancellation()
    if (observed.size != expected.size) return failure("Readback module set does not match the checkpoint")
    val byName = observed.associateBy { it.name }
    if (byName.size != observed.size || expected.any { it.name !in byName }) {
        return failure("Readback module names are missing, duplicate or unexpected")
    }

    val buffer = ByteArray(64 * 1024)
    return try {
        for ((name, size, hash) in expected) {
            checkCancellation()
            val digest = MessageDigest.getInstance("SHA-256")
            var remaining = size
            byName.getValue(name).open().use { source ->
                while (true) {
                    checkCancellation()
                    // At most one byte beyond the expected length; don't exhaust an overlong stream.
                    val requested = if (remaining >= buffer.size) buffer.size else remaining.toInt() + 1
                    val count = source.read(buffer, 0, requested)
                    if (count == -1) break
                    if (count !in 1..requested) return failure("Readback stream stalled: $name")
                    if (count.toLong() > remaining) return failure("Readback length mismatch: $name")
                    digest.update(buffer, 0, count)
                    remaining -= count.toLong()
                }
            }
            checkCancellation()
            if (remaining != 0L) return failure("Readback length mismatch: $name")
            val observedHash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
            if (observedHash != hash) return failure("Readback checksum mismatch: $name")
        }
        RestoreCheckpointVerification(true)
    } catch (_: IOException) {
        failure("Readback stream cannot be read")
    } catch (_: SecurityException) {
        failure("Readback stream access denied")
    } finally {
        buffer.fill(0)
    }
}
