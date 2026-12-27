package ru.dikora.app.data.backup

import java.io.Closeable
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.CancellationException

/**
 * Isolated deny-default contract for an owned synthetic target descriptor.
 * No production caller, descriptor writer, primary writer, permit or restore authority.
 * A target identity here is only a test-fixture scope, not production Context identity.
 */
internal class PrimaryPilotTargetDescriptorSession private constructor(
    private val lease: RestoreExclusiveLease,
    private val journal: RestoreOperationJournal,
    private val snapshots: RestoreSnapshotStore,
    private val references: RestoreSnapshotReferenceStore,
    private val descriptorRoot: Path,
    private val target: OwnedTarget,
    private val inspectionOnly: Boolean,
) : Closeable {
    enum class Decision { DENIED, PINNED, EXACT_REOPEN }

    /** Exact namespace derived from a fixture owner, never caller-selected arbitrary filenames. */
    data class OwnedTarget(val ownerId: UUID, val ownerRoot: Path, val preferencesRoot: Path) {
        val prefix: String get() = "primary_descriptor_${ownerId.toString().replace("-", "")}_"
        val gearFile: String get() = prefix + "dikora_gear.xml"
        val plannerFile: String get() = prefix + "dikora_planner.xml"
        fun ownerMarkerBytes(): ByteArray = "1|$ownerId|$prefix\n".toByteArray(Charsets.UTF_8)
    }

    fun isHeld(): Boolean = lease.isHeld()

    // Compile-safe deliberately deny-default. No file write or successful descriptor can be returned.
    @Suppress("UNUSED_PARAMETER")
    fun pinBeforePrepared(operationId: UUID): Decision = Decision.DENIED

    @Suppress("UNUSED_PARAMETER")
    fun inspectPinned(operationId: UUID): Decision = Decision.DENIED

    override fun close() = lease.close()

    companion object {
        fun openForPreparation(journal: RestoreOperationJournal, snapshots: RestoreSnapshotStore,
            references: RestoreSnapshotReferenceStore, descriptorRoot: Path, target: OwnedTarget): PrimaryPilotTargetDescriptorSession? =
            open(journal, snapshots, references, descriptorRoot, target, null)

        fun openForInspection(journal: RestoreOperationJournal, snapshots: RestoreSnapshotStore,
            references: RestoreSnapshotReferenceStore, descriptorRoot: Path, target: OwnedTarget,
            operationId: UUID): PrimaryPilotTargetDescriptorSession? =
            open(journal, snapshots, references, descriptorRoot, target, operationId)

        private fun open(journal: RestoreOperationJournal, snapshots: RestoreSnapshotStore,
            references: RestoreSnapshotReferenceStore, descriptorRoot: Path, target: OwnedTarget,
            inspectionId: UUID?): PrimaryPilotTargetDescriptorSession? {
            // No injected lease or caller assertion. This scope holds actual exclusive admission itself.
            val lease = LocalRestoreWriteBarrier.instance.tryExclusive() ?: return null
            var transferred = false
            try {
                val descriptor = checkedRestoreRoot(descriptorRoot.toFile())
                val owner = checkedRestoreRoot(target.ownerRoot.toFile())
                val prefs = checkedRestoreRoot(target.preferencesRoot.toFile())
                check(descriptor == descriptorRoot && owner == target.ownerRoot && prefs == target.preferencesRoot)
                requireDisjointRestoreRoots(journal.storageRoot(), snapshots.storageRoot(), references.storageRoot(), descriptor, owner, prefs)
                val marker = owner.resolve("primary-target-owner-v1")
                val expected = target.ownerMarkerBytes()
                val before = restoreAttributes(marker)
                check(before.isRegularFile && before.size() == expected.size.toLong())
                val observed = ByteArray(expected.size + 1)
                var size = 0
                Files.newInputStream(marker, LinkOption.NOFOLLOW_LINKS).use { input ->
                    while (size < observed.size) {
                        val count = input.read(observed, size, observed.size - size)
                        if (count < 0) break
                        check(count > 0)
                        size += count
                    }
                }
                check(size == expected.size && observed.copyOf(size).contentEquals(expected))
                check(sameRestoreFile(before, restoreAttributes(marker)))
                for (name in listOf(target.gearFile, target.plannerFile)) {
                    val entry = restoreAttributes(prefs.resolve(name))
                    check(entry.isRegularFile && entry.size() in 1..131072L)
                }
                val record = journal.readForRecovery()
                if (inspectionId == null) {
                    if (record != null && !record.state.isTerminal) return null
                } else if (record?.id != inspectionId) return null
                return PrimaryPilotTargetDescriptorSession(lease, journal, snapshots, references, descriptor,
                    target, inspectionId != null).also { transferred = true }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return null
            } finally {
                if (!transferred) lease.close()
            }
        }
    }
}
