package ru.dikora.app.data.backup

import java.io.Closeable
import java.io.File
import java.nio.file.Path
import java.util.UUID

/**
 * Isolated, deny-default design contract. Not connected to any production flow.
 * ELIGIBLE_FOR_PROBE is a decision, NEVER a permit, receipt or authority to mutate.
 * No write callback, writer, or public restore entrypoint exists here.
 */
internal class PrimaryPilotAdmissionProbe private constructor(
    private val lease: RestoreExclusiveLease,
    private val journal: RestoreOperationJournal,
    private val snapshots: RestoreSnapshotStore,
    private val references: RestoreSnapshotReferenceStore,
    private val targetRoot: Path,
) : Closeable {
    enum class Module { GEAR, PLANNER }
    enum class Decision { DENIED, ELIGIBLE_FOR_PROBE }
    data class Request(
        val operationId: UUID,
        val phase: RestoreJournalPhase,
        val role: RestoreCheckpointRole,
        val module: Module,
        val selectedReference: RestoreSnapshotReference,
        val targetRoot: Path,
    )

    fun isHeld(): Boolean = lease.isHeld()

    // Deliberately deny all requests until the reviewed admission decision is implemented.
    // Merely implementing this decision can never authorize a store mutation.
    @Suppress("UNUSED_PARAMETER")
    fun assess(request: Request): Decision = Decision.DENIED

    override fun close() = lease.close()

    companion object {
        fun open(
            journal: RestoreOperationJournal,
            snapshots: RestoreSnapshotStore,
            references: RestoreSnapshotReferenceStore,
            targetRoot: File,
        ): PrimaryPilotAdmissionProbe? {
            val target = checkedRestoreRoot(targetRoot)
            requireDisjointRestoreRoots(journal.storageRoot(), snapshots.storageRoot(), references.storageRoot(), target)
            // No injected lease or caller assertion. This probe obtains and owns the real lease itself.
            val lease = LocalRestoreWriteBarrier.instance.tryExclusive() ?: return null
            return PrimaryPilotAdmissionProbe(lease, journal, snapshots, references, target)
        }
    }
}
