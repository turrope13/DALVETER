package ru.dikora.app.data.backup

import java.io.Closeable
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.security.MessageDigest
import java.util.concurrent.CancellationException
import java.nio.file.Path
import java.util.UUID

/**
 * Isolated, read-only admission decision. Not connected to any production flow.
 * ELIGIBLE_FOR_PROBE is a decision, NEVER a permit, receipt or authority to mutate.
 * No write callback, writer, or public restore entrypoint exists here.
 */
internal class PrimaryPilotAdmissionProbe private constructor(
    private val lease: RestoreExclusiveLease,
    private val journal: RestoreOperationJournal,
    private val snapshots: RestoreSnapshotStore,
    private val references: RestoreSnapshotReferenceStore,
    private val targetRoot: Path,
    private val acquiredRoots: List<Path>,
    private val initialRecord: RestoreOperationJournal.Record?,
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

    /** A point-in-time decision only; no persistent target descriptor or mutation authority. */
    @Synchronized
    fun assess(request: Request): Decision {
        if (!lease.isHeld() || request.phase != RestoreJournalPhase.APPLYING ||
            request.role != RestoreCheckpointRole.CANDIDATE || request.targetRoot != targetRoot ||
            request.selectedReference.operationId != request.operationId ||
            request.selectedReference.kind != RestoreSnapshotKind.CANDIDATE ||
            request.operationId == initialRecord?.id) return Decision.DENIED
        return try {
            val expected = RestoreOperationJournal.Record(request.operationId, request.phase)
            fun guard() {
                check(lease.isHeld() && journal.readForRecovery() == expected)
                val roots = listOf(journal.storageRoot(), snapshots.storageRoot(), references.storageRoot(),
                    checkedRestoreRoot(targetRoot.toFile()))
                check(roots == acquiredRoots)
                requireDisjointRestoreRoots(*roots.toTypedArray())
            }
            guard()
            val pair = references.read(expected.id, ::guard)
            check(pair.operationId == expected.id && pair.candidate == request.selectedReference)
            check(snapshots.verify(pair.baseline, ::guard).verified && snapshots.verify(pair.candidate, ::guard).verified)
            val modules = setOf(RestorePrimaryReadbackSources.GEAR_PRIMARY_NAME, RestorePrimaryReadbackSources.PLANNER_PRIMARY_NAME)
            val requestedModule = when (request.module) {
                Module.GEAR -> RestorePrimaryReadbackSources.GEAR_PRIMARY_NAME
                Module.PLANNER -> RestorePrimaryReadbackSources.PLANNER_PRIMARY_NAME
            }
            check(requestedModule in modules)
            // verify() authenticates the canonical manifest and all files. Read only the pinned,
            // bounded manifest here to check the exact primary module closure (no store bytes).
            check(exactManifestModules(pair.baseline, modules) && exactManifestModules(pair.candidate, modules))
            guard()
            check(references.read(expected.id, ::guard) == pair)
            check(snapshots.verify(pair.baseline, ::guard).verified && snapshots.verify(pair.candidate, ::guard).verified)
            guard()
            check(references.read(expected.id, ::guard) == pair)
            guard()
            Decision.ELIGIBLE_FOR_PROBE
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Decision.DENIED
        }
    }

    private fun exactManifestModules(reference: RestoreSnapshotReference, modules: Set<String>): Boolean {
        val generation = snapshots.storageRoot().resolve(reference.operationId.toString()).resolve(reference.kind.name)
        val manifest = generation.resolve("manifest.txt")
        if (!restoreAttributes(generation.parent).isDirectory || !restoreAttributes(generation).isDirectory) return false
        val before = restoreAttributes(manifest)
        if (!before.isRegularFile || before.size() !in 1..16384L) return false
        val buffer = ByteArray(16385)
        var size = 0
        Files.newInputStream(manifest, LinkOption.NOFOLLOW_LINKS).use { input ->
            while (true) {
                if (size == buffer.size) return false
                val count = input.read(buffer, size, buffer.size - size)
                if (count < 0) break
                if (count == 0) return false
                size += count
            }
        }
        if (size !in 1..16384 || !sameRestoreFile(before, restoreAttributes(manifest))) return false
        val bytes = buffer.copyOf(size)
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        if (digest != reference.manifestSha256) return false
        val lines = bytes.toString(Charsets.UTF_8).split('\n')
        if (lines.size != modules.size + 2 || lines.last() != "" ||
            lines.first() != "1|${reference.operationId}|${reference.kind.name}") return false
        val names = mutableSetOf<String>()
        for (line in lines.drop(1).dropLast(1)) {
            val fields = line.split('|')
            if (fields.size != 3 || fields[0] !in modules || !names.add(fields[0]) ||
                fields[1].toLongOrNull()?.let { it >= 0L && it.toString() == fields[1] } != true ||
                !fields[2].matches(Regex("[0-9a-f]{64}"))) return false
        }
        return names == modules
    }

    @Synchronized
    override fun close() = lease.close()

    companion object {
        fun open(
            journal: RestoreOperationJournal,
            snapshots: RestoreSnapshotStore,
            references: RestoreSnapshotReferenceStore,
            targetRoot: File,
        ): PrimaryPilotAdmissionProbe? {
            // No injected lease or caller assertion. This probe obtains and owns the real lease itself.
            val lease = LocalRestoreWriteBarrier.instance.tryExclusive() ?: return null
            var transferred = false
            try {
                val target = checkedRestoreRoot(targetRoot)
                val roots = listOf(journal.storageRoot(), snapshots.storageRoot(), references.storageRoot(), target)
                requireDisjointRestoreRoots(*roots.toTypedArray())
                val record = journal.readForRecovery()
                // An existing interrupted operation cannot become a fresh candidate probe.
                if (record != null && !record.state.isTerminal) return null
                return PrimaryPilotAdmissionProbe(lease, journal, snapshots, references, target, roots, record)
                    .also { transferred = true }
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
