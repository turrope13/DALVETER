package ru.dikora.app.data.backup

import android.util.Xml
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CancellationException
import org.xmlpull.v1.XmlPullParser

/**
 * Isolated owned synthetic target descriptor decision. No production caller,
 * primary writer, permit, transferable receipt or restore authority.
 * This scope's immutable descriptor is not an independent authorization of a real target.
 */
internal class PrimaryPilotTargetDescriptorSession private constructor(
    private val lease: RestoreExclusiveLease,
    private val journal: RestoreOperationJournal,
    private val snapshots: RestoreSnapshotStore,
    private val references: RestoreSnapshotReferenceStore,
    private val descriptorRoot: Path,
    private val target: OwnedTarget,
    private val acquiredRoots: List<RootIdentity>,
    private val inspectionRecord: RestoreOperationJournal.Record?,
    private val inspectionOnly: Boolean,
    private val bindingRootIdentity: RootIdentity?,
) : Closeable {
    enum class Decision { DENIED, PINNED, EXACT_REOPEN }

    /** Exact namespace derived from a fixture owner, never caller-selected arbitrary filenames. */
    data class OwnedTarget(val ownerId: UUID, val ownerRoot: Path, val preferencesRoot: Path) {
        val prefix: String get() = "primary_descriptor_${ownerId.toString().replace("-", "")}_"
        val gearFile: String get() = prefix + "dikora_gear.xml"
        val plannerFile: String get() = prefix + "dikora_planner.xml"
        fun ownerMarkerBytes(): ByteArray = "1|$ownerId|$prefix\n".toByteArray(Charsets.UTF_8)
    }

    private data class RootIdentity(val path: Path, val fileKey: String) {
        // No absolute paths are published in the descriptor; identity is re-derived on each read.
        fun digest(): String {
            val a = path.toString().toByteArray(Charsets.UTF_8)
            val b = fileKey.toByteArray(Charsets.UTF_8)
            check(a.size in 1..4096 && b.size in 1..4096)
            return sha(ByteBuffer.allocate(8 + a.size + b.size).putInt(a.size).put(a).putInt(b.size).put(b).array())
        }
    }
    private data class Entry(val name: String, val size: Long, val sha256: String)

    fun isHeld(): Boolean = lease.isHeld()

    @Synchronized
    fun pinBeforePrepared(operationId: UUID): Decision {
        if (inspectionOnly || !lease.isHeld()) return Decision.DENIED
        return decide {
            val record = requireNotNull(journal.readForRecovery())
            check(record.id == operationId && record.state == RestoreJournalPhase.PREPARING)
            val path = descriptorPath(operationId)
            check(directoryNames(descriptorRoot).isEmpty()) // No overwrite, pending or conflicting record.
            val expected = expectedDescriptor(record)
            guard(record)
            check(directoryNames(descriptorRoot).isEmpty())
            // File-level force and exact reread, not a physical power-loss guarantee. On failure leave
            // any partial/conflicting record untouched, with the operation still PREPARING.
            FileChannel.open(path, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS).use { output ->
                val buffer = ByteBuffer.wrap(expected)
                while (buffer.hasRemaining()) {
                    guard(record)
                    check(output.write(buffer) > 0)
                }
                output.force(true)
            }
            check(directoryNames(descriptorRoot) == setOf(path.fileName.toString()))
            check(readBounded(path, 16384).contentEquals(expected))
            check(expectedDescriptor(record).contentEquals(expected))
            guard(record)
            check(directoryNames(descriptorRoot) == setOf(path.fileName.toString()) && readBounded(path, 16384).contentEquals(expected))
            Decision.PINNED
        }
    }

    @Synchronized
    fun inspectPinned(operationId: UUID): Decision {
        if (!lease.isHeld()) return Decision.DENIED
        return decide {
            val record = requireNotNull(journal.readForRecovery())
            check(record.id == operationId && record.state in setOf(RestoreJournalPhase.PREPARING, RestoreJournalPhase.PREPARED))
            if (inspectionOnly) check(record == inspectionRecord)
            val path = descriptorPath(operationId)
            guard(record)
            check(directoryNames(descriptorRoot) == setOf(path.fileName.toString()))
            val observed = readBounded(path, 16384)
            val expected = expectedDescriptor(record)
            check(observed.contentEquals(expected))
            check(expectedDescriptor(record).contentEquals(expected))
            guard(record)
            check(directoryNames(descriptorRoot) == setOf(path.fileName.toString()) && readBounded(path, 16384).contentEquals(expected))
            Decision.EXACT_REOPEN
        }
    }

    /** Read-only staged primary contract. No caller path/payload or mutation permission. */
    enum class PrimaryModule(val logicalName: String) {
        GEAR(RestorePrimaryReadbackSources.GEAR_PRIMARY_NAME),
        PLANNER(RestorePrimaryReadbackSources.PLANNER_PRIMARY_NAME),
    }
    data class StagedReadRequest(
        val operationId: UUID,
        val role: RestoreCheckpointRole,
        val module: PrimaryModule,
        val selectedReference: RestoreSnapshotReference,
        val expectedEntrySha256: String,
        val expectedEntryLength: Long,
    )
    sealed interface StagedReadResult {
        data object Unavailable : StagedReadResult
        /** Immutable read-only logical bytes as strict canonical UTF-8. Never a permit or receipt. */
        sealed interface Verified : StagedReadResult {
            val operationId: UUID
            val role: RestoreCheckpointRole
            val module: PrimaryModule
            val selectedReference: RestoreSnapshotReference
            val entrySha256: String
            val entryLength: Long
            val canonicalUtf8: String
        }
    }

    private data class VerifiedDocument(
        override val operationId: UUID,
        override val role: RestoreCheckpointRole,
        override val module: PrimaryModule,
        override val selectedReference: RestoreSnapshotReference,
        override val entrySha256: String,
        override val entryLength: Long,
        override val canonicalUtf8: String,
    ) : StagedReadResult.Verified

    /** Verified staged bytes only; the result grants no mutation authority. */
    @Synchronized
    fun readStagedPrimary(request: StagedReadRequest): StagedReadResult {
        if (!lease.isHeld() || request.expectedEntryLength !in 1..131072L ||
            !request.expectedEntrySha256.matches(Regex("[0-9a-f]{64}"))) return StagedReadResult.Unavailable
        return try {
            val record = requireNotNull(journal.readForRecovery())
            check(record.id == request.operationId &&
                record.state in setOf(RestoreJournalPhase.PREPARING, RestoreJournalPhase.PREPARED))
            if (inspectionOnly) check(record == inspectionRecord)
            check(inspectPinned(record.id) == Decision.EXACT_REOPEN)
            fun verifyGuard() = guard(record)
            verifyGuard()
            val pair = references.read(record.id, ::verifyGuard)
            val selected = when (request.role) {
                RestoreCheckpointRole.BASELINE -> pair.baseline
                RestoreCheckpointRole.CANDIDATE -> pair.candidate
            }
            check(pair.operationId == record.id && selected == request.selectedReference)
            check(snapshots.verify(selected, ::verifyGuard).verified)
            val entry = manifestEntries(selected).single { it.name == request.module.logicalName }
            check(entry.size == request.expectedEntryLength && entry.sha256 == request.expectedEntrySha256)
            val root = snapshots.storageRoot()
            val operation = root.resolve(record.id.toString())
            val generation = operation.resolve(selected.kind.name)
            val data = generation.resolve("data")
            check(listOf(operation, generation, data).all { restoreAttributes(it).isDirectory })
            val path = data.resolve(request.module.logicalName)
            val bytes = readBounded(path, 131072)
            check(bytes.size.toLong() == entry.size && sha(bytes) == entry.sha256)
            val text = Charsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
            check(text.toByteArray(Charsets.UTF_8).contentEquals(bytes))
            verifyGuard()
            check(references.read(record.id, ::verifyGuard) == pair)
            check(snapshots.verify(selected, ::verifyGuard).verified)
            check(inspectPinned(record.id) == Decision.EXACT_REOPEN)
            check(readBounded(path, 131072).contentEquals(bytes))
            verifyGuard()
            VerifiedDocument(record.id, request.role, request.module, selected, entry.sha256, entry.size, text)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            StagedReadResult.Unavailable
        }
    }

    /** Diagnostic binding decision only, never a permit or a writer. */
    enum class BindingDecision { DENIED, BOUND, EXACT_REOPEN }
    @Synchronized
    fun pinOperationBindingBeforePrepared(operationId: UUID): BindingDecision {
        if (inspectionOnly || !lease.isHeld() || bindingRootIdentity == null) return BindingDecision.DENIED
        return bindingDecision {
            val record = requireNotNull(journal.readForRecovery())
            check(record.id == operationId && record.state == RestoreJournalPhase.PREPARING)
            val root = checkedBindingRoot(record)
            val path = root.resolve("$operationId.primary-operation-binding-v1")
            check(directoryNames(root).isEmpty())
            val expected = expectedOperationBinding(record)
            check(checkedBindingRoot(record) == root && directoryNames(root).isEmpty())
            FileChannel.open(path, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS).use { output ->
                val buffer = ByteBuffer.wrap(expected)
                while (buffer.hasRemaining()) {
                    checkedBindingRoot(record)
                    check(output.write(buffer) > 0)
                }
                output.force(true)
            }
            check(directoryNames(root) == setOf(path.fileName.toString()))
            check(readBounded(path, 16384).contentEquals(expected))
            check(expectedOperationBinding(record).contentEquals(expected))
            check(checkedBindingRoot(record) == root && directoryNames(root) == setOf(path.fileName.toString()))
            check(readBounded(path, 16384).contentEquals(expected))
            diagnosticBoundRecord = record
            diagnosticBindingSha256 = sha(expected)
            BindingDecision.BOUND
        }
    }

    @Synchronized
    fun inspectOperationBinding(operationId: UUID): BindingDecision {
        if (!lease.isHeld() || bindingRootIdentity == null) return BindingDecision.DENIED
        return bindingDecision {
            val record = requireNotNull(journal.readForRecovery())
            check(record.id == operationId && record.state in setOf(RestoreJournalPhase.PREPARING, RestoreJournalPhase.PREPARED))
            if (inspectionOnly) check(record == inspectionRecord)
            val root = checkedBindingRoot(record)
            val path = root.resolve("$operationId.primary-operation-binding-v1")
            check(directoryNames(root) == setOf(path.fileName.toString()))
            val observed = readBounded(path, 16384)
            val expected = expectedOperationBinding(record)
            check(observed.contentEquals(expected))
            check(expectedOperationBinding(record).contentEquals(expected))
            check(checkedBindingRoot(record) == root && directoryNames(root) == setOf(path.fileName.toString()))
            check(readBounded(path, 16384).contentEquals(expected))
            BindingDecision.EXACT_REOPEN
        }
    }

    private inline fun bindingDecision(block: () -> BindingDecision): BindingDecision = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        BindingDecision.DENIED
    }

    private fun checkedBindingRoot(record: RestoreOperationJournal.Record): Path {
        guard(record)
        val acquired = requireNotNull(bindingRootIdentity)
        val root = checkedRestoreRoot(acquired.path.toFile())
        check(rootIdentity(root) == acquired)
        requireDisjointRestoreRoots(*(roots() + root).toTypedArray())
        return root
    }

    /** Independently re-derive the diagnostic binding; no permit, token, or live writer. */
    private fun expectedOperationBinding(record: RestoreOperationJournal.Record): ByteArray {
        val root = checkedBindingRoot(record)
        check(inspectPinned(record.id) == Decision.EXACT_REOPEN)
        val descriptor = readBounded(descriptorPath(record.id), 16384)
        val pair = references.read(record.id) { checkedBindingRoot(record) }
        check(pair.operationId == record.id)
        val body = buildString {
            append("1|${record.id}|${target.ownerId}\n")
            append("binding-root|${requireNotNull(bindingRootIdentity).digest()}\n")
            append("descriptor|${descriptor.size}|${sha(descriptor)}\n")
            for ((role, ref) in listOf(RestoreCheckpointRole.BASELINE to pair.baseline, RestoreCheckpointRole.CANDIDATE to pair.candidate)) {
                append("${role.name}|${ref.manifestSha256}\n")
                val entries = manifestEntries(ref)
                for (module in PrimaryModule.values()) {
                    val entry = entries.single { it.name == module.logicalName }
                    val result = readStagedPrimary(StagedReadRequest(record.id, role, module, ref, entry.sha256, entry.size))
                    check(result is StagedReadResult.Verified && result.operationId == record.id &&
                        result.role == role && result.module == module && result.selectedReference == ref &&
                        result.entrySha256 == entry.sha256 && result.entryLength == entry.size)
                    append("${module.logicalName}|${entry.size}|${entry.sha256}\n")
                }
            }
        }.toByteArray(Charsets.UTF_8)
        check(checkedBindingRoot(record) == root)
        check(references.read(record.id) { checkedBindingRoot(record) } == pair)
        check(inspectPinned(record.id) == Decision.EXACT_REOPEN)
        check(readBounded(descriptorPath(record.id), 16384).contentEquals(descriptor))
        check(checkedBindingRoot(record) == root)
        return (body + "sha256|${sha(body)}\n".toByteArray(Charsets.UTF_8)).also { check(it.size in 1..16384) }
    }

    /** Diagnostic identity only. No storage or coordinator accepts this type. */
    sealed interface DiagnosticHandle
    enum class DiagnosticCheck { DENIED, CONSUMED }

    private class PrivateDiagnosticHandle : DiagnosticHandle
    private var diagnosticBoundRecord: RestoreOperationJournal.Record? = null
    private var diagnosticBindingSha256: String? = null
    private var activeDiagnostic: PrivateDiagnosticHandle? = null
    private var diagnosticIssuedOrRevoked = false

    /** In-memory diagnostic identity only. No permit, callback, store or writer. */
    @Synchronized
    fun issueDiagnosticHandle(operationId: UUID): DiagnosticHandle? {
        if (inspectionOnly || !lease.isHeld() || diagnosticIssuedOrRevoked) return null
        val bound = diagnosticBoundRecord ?: return null
        if (bound.id != operationId) return null
        return try {
            val current = journal.readForRecovery()
            // PREPARING is not yet eligible, but a genuinely bound operation may later become PREPARED.
            if (current == bound) return null
            check(current == bound.copy(state = RestoreJournalPhase.PREPARED))
            verifyDiagnosticBinding(requireNotNull(current))
            val handle = PrivateDiagnosticHandle()
            diagnosticIssuedOrRevoked = true
            activeDiagnostic = handle
            handle
        } catch (cancelled: CancellationException) {
            revokeDiagnostic()
            throw cancelled
        } catch (_: Exception) {
            revokeDiagnostic()
            null
        }
    }

    /** Consume one exact session-owned identity once; returns only a diagnostic enum. */
    @Synchronized
    fun consumeDiagnosticHandle(handle: DiagnosticHandle): DiagnosticCheck {
        if (activeDiagnostic !== handle) return DiagnosticCheck.DENIED
        // Remove the identity before verification; no uncertain/rejected result can be replayed.
        activeDiagnostic = null
        return try {
            val bound = requireNotNull(diagnosticBoundRecord)
            val record = requireNotNull(journal.readForRecovery())
            check(!inspectionOnly && lease.isHeld() && record == bound.copy(state = RestoreJournalPhase.PREPARED))
            verifyDiagnosticBinding(record)
            DiagnosticCheck.CONSUMED
        } catch (cancelled: CancellationException) {
            revokeDiagnostic()
            throw cancelled
        } catch (_: Exception) {
            DiagnosticCheck.DENIED
        } finally {
            revokeDiagnostic()
        }
    }

    private fun verifyDiagnosticBinding(record: RestoreOperationJournal.Record) {
        check(record.state == RestoreJournalPhase.PREPARED && !inspectionOnly && lease.isHeld())
        val root = checkedBindingRoot(record)
        val file = root.resolve("${record.id}.primary-operation-binding-v1")
        val expectedHash = requireNotNull(diagnosticBindingSha256)
        check(inspectOperationBinding(record.id) == BindingDecision.EXACT_REOPEN)
        check(sha(readBounded(file, 16384)) == expectedHash)
        check(checkedBindingRoot(record) == root)
    }

    private fun revokeDiagnostic() {
        activeDiagnostic = null
        diagnosticBoundRecord = null
        diagnosticBindingSha256 = null
        diagnosticIssuedOrRevoked = true
    }

    private inline fun decide(block: () -> Decision): Decision = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        Decision.DENIED
    }

    private fun descriptorPath(id: UUID): Path = descriptorRoot.resolve("$id.primary-target-v1")

    private fun roots() = listOf(journal.storageRoot(), snapshots.storageRoot(), references.storageRoot(),
        checkedRestoreRoot(descriptorRoot.toFile()), checkedRestoreRoot(target.ownerRoot.toFile()),
        checkedRestoreRoot(target.preferencesRoot.toFile()))

    private fun guard(record: RestoreOperationJournal.Record) {
        check(lease.isHeld() && journal.readForRecovery() == record)
        val paths = roots()
        requireDisjointRestoreRoots(*paths.toTypedArray())
        check(paths.map(::rootIdentity) == acquiredRoots)
        check(targetMarkerMatches(target))
    }

    /** Independently derive exact expected bytes from the real journal, refs, snapshots and owned target. */
    private fun expectedDescriptor(record: RestoreOperationJournal.Record): ByteArray {
        fun verifyGuard() = guard(record)
        verifyGuard()
        val pair = references.read(record.id, ::verifyGuard)
        check(pair.operationId == record.id)
        check(snapshots.verify(pair.baseline, ::verifyGuard).verified && snapshots.verify(pair.candidate, ::verifyGuard).verified)
        val baseline = manifestEntries(pair.baseline)
        val candidate = manifestEntries(pair.candidate)
        val gear = diskDocument(target.preferencesRoot.resolve(target.gearFile), "snapshot_v1")
        val planner = diskDocument(target.preferencesRoot.resolve(target.plannerFile), "plans_v1")
        val gearEntry = baseline.single { it.name == RestorePrimaryReadbackSources.GEAR_PRIMARY_NAME }
        val plannerEntry = baseline.single { it.name == RestorePrimaryReadbackSources.PLANNER_PRIMARY_NAME }
        // B0a only accepts the actual owned baseline bytes, never changed/unknown live primary data.
        check(gear.size.toLong() == gearEntry.size && sha(gear) == gearEntry.sha256)
        check(planner.size.toLong() == plannerEntry.size && sha(planner) == plannerEntry.sha256)
        verifyGuard()
        check(references.read(record.id, ::verifyGuard) == pair)
        check(snapshots.verify(pair.baseline, ::verifyGuard).verified && snapshots.verify(pair.candidate, ::verifyGuard).verified)
        verifyGuard()
        val body = buildString {
            append("1|${record.id}|${target.ownerId}\n")
            acquiredRoots.forEachIndexed { index, root -> append("root$index|${root.digest()}\n") }
            append("owner-marker|${sha(target.ownerMarkerBytes())}\n")
            append("GEAR|${target.gearFile}|snapshot_v1\n")
            append("PLANNER|${target.plannerFile}|plans_v1\n")
            for ((ref, entries) in listOf(pair.baseline to baseline, pair.candidate to candidate)) {
                append("${ref.kind.name}|${ref.manifestSha256}\n")
                entries.sortedBy { it.name }.forEach { append("${it.name}|${it.size}|${it.sha256}\n") }
            }
        }.toByteArray(Charsets.UTF_8)
        // Canonical encoding with version, explicit fixed field order, and checksum. Reopen compares
        // independently re-derived expected bytes; a self-hash is never an authorization.
        return (body + "sha256|${sha(body)}\n".toByteArray(Charsets.UTF_8)).also { check(it.size in 1..16384) }
    }

    private fun manifestEntries(reference: RestoreSnapshotReference): List<Entry> {
        val generation = snapshots.storageRoot().resolve(reference.operationId.toString()).resolve(reference.kind.name)
        check(restoreAttributes(generation.parent).isDirectory && restoreAttributes(generation).isDirectory)
        val bytes = readBounded(generation.resolve("manifest.txt"), 16384)
        check(sha(bytes) == reference.manifestSha256)
        val lines = bytes.toString(Charsets.UTF_8).split('\n')
        check(lines.size == 4 && lines.last().isEmpty() && lines.first() == "1|${reference.operationId}|${reference.kind.name}")
        val entries = lines.drop(1).dropLast(1).map { line ->
            val fields = line.split('|'); check(fields.size == 3)
            val size = requireNotNull(fields[1].toLongOrNull())
            check(size in 1..131072L && size.toString() == fields[1] && fields[2].matches(Regex("[0-9a-f]{64}")))
            Entry(fields[0], size, fields[2])
        }
        check(entries.size == 2 && entries.map { it.name }.toSet() == setOf(
            RestorePrimaryReadbackSources.GEAR_PRIMARY_NAME, RestorePrimaryReadbackSources.PLANNER_PRIMARY_NAME))
        return entries
    }

    private fun diskDocument(path: Path, key: String): ByteArray {
        val xml = readBounded(path, 131072)
        check(!xml.toString(Charsets.UTF_8).contains("<!DOCTYPE", ignoreCase = true))
        var value: String? = null
        var maps = 0
        xml.inputStream().use { input ->
            val parser = Xml.newPullParser(); parser.setInput(input, "UTF-8")
            while (true) when (parser.next()) {
                XmlPullParser.END_DOCUMENT -> break
                XmlPullParser.DOCDECL -> error("Unexpected XML doctype")
                XmlPullParser.START_TAG -> when (parser.name) {
                    "map" -> { check(parser.depth == 1); maps++ }
                    "string" -> {
                        check(parser.depth == 2 && parser.getAttributeValue(null, "name") == key && value == null)
                        value = parser.nextText()
                    }
                    else -> error("Unexpected primary preference tag")
                }
            }
        }
        check(maps == 1)
        return requireNotNull(value).toByteArray(Charsets.UTF_8).also { check(it.size in 1..131072) }
    }

    @Synchronized
    override fun close() {
        revokeDiagnostic()
        lease.close()
    }

    companion object {
        fun openForPreparation(journal: RestoreOperationJournal, snapshots: RestoreSnapshotStore,
            references: RestoreSnapshotReferenceStore, descriptorRoot: Path, target: OwnedTarget): PrimaryPilotTargetDescriptorSession? =
            open(journal, snapshots, references, descriptorRoot, target, null)

        fun openForInspection(journal: RestoreOperationJournal, snapshots: RestoreSnapshotStore,
            references: RestoreSnapshotReferenceStore, descriptorRoot: Path, target: OwnedTarget,
            operationId: UUID): PrimaryPilotTargetDescriptorSession? =
            open(journal, snapshots, references, descriptorRoot, target, operationId)

        fun openForBindingPreparation(journal: RestoreOperationJournal, snapshots: RestoreSnapshotStore,
            references: RestoreSnapshotReferenceStore, descriptorRoot: Path, target: OwnedTarget,
            bindingRoot: Path): PrimaryPilotTargetDescriptorSession? =
            open(journal, snapshots, references, descriptorRoot, target, null, bindingRoot)

        fun openForBindingInspection(journal: RestoreOperationJournal, snapshots: RestoreSnapshotStore,
            references: RestoreSnapshotReferenceStore, descriptorRoot: Path, target: OwnedTarget,
            operationId: UUID, bindingRoot: Path): PrimaryPilotTargetDescriptorSession? =
            open(journal, snapshots, references, descriptorRoot, target, operationId, bindingRoot)

        private fun open(journal: RestoreOperationJournal, snapshots: RestoreSnapshotStore,
            references: RestoreSnapshotReferenceStore, descriptorRoot: Path, target: OwnedTarget,
            inspectionId: UUID?, bindingRoot: Path? = null): PrimaryPilotTargetDescriptorSession? {
            val lease = LocalRestoreWriteBarrier.instance.tryExclusive() ?: return null
            var transferred = false
            try {
                val descriptor = checkedRestoreRoot(descriptorRoot.toFile())
                val owner = checkedRestoreRoot(target.ownerRoot.toFile())
                val prefs = checkedRestoreRoot(target.preferencesRoot.toFile())
                check(descriptor == descriptorRoot && owner == target.ownerRoot && prefs == target.preferencesRoot)
                val roots = listOf(journal.storageRoot(), snapshots.storageRoot(), references.storageRoot(), descriptor, owner, prefs)
                requireDisjointRestoreRoots(*roots.toTypedArray())
                val binding = bindingRoot?.let {
                    val checked = checkedRestoreRoot(it.toFile())
                    check(checked == it)
                    requireDisjointRestoreRoots(*(roots + checked).toTypedArray())
                    rootIdentity(checked)
                }
                val identity = roots.map(::rootIdentity)
                check(targetMarkerMatches(target))
                for (name in listOf(target.gearFile, target.plannerFile)) {
                    val entry = restoreAttributes(prefs.resolve(name))
                    check(entry.isRegularFile && entry.size() in 1..131072L)
                }
                val record = journal.readForRecovery()
                if (inspectionId == null) {
                    if (record != null && !record.state.isTerminal) return null
                } else if (record == null || record.id != inspectionId || record.state !in setOf(RestoreJournalPhase.PREPARING, RestoreJournalPhase.PREPARED)) return null
                return PrimaryPilotTargetDescriptorSession(lease, journal, snapshots, references, descriptor,
                    target, identity, record, inspectionId != null, binding).also { transferred = true }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return null
            } finally {
                if (!transferred) lease.close()
            }
        }

        private fun rootIdentity(path: Path): RootIdentity {
            val attrs = restoreAttributes(path); check(attrs.isDirectory)
            return RootIdentity(path, requireNotNull(attrs.fileKey()).toString())
        }
        private fun targetMarkerMatches(target: OwnedTarget): Boolean =
            readBounded(target.ownerRoot.resolve("primary-target-owner-v1"), 256).contentEquals(target.ownerMarkerBytes())
        private fun directoryNames(path: Path): Set<String> = Files.newDirectoryStream(path).use { children ->
            val names = mutableSetOf<String>()
            for (child in children) { check(names.size < 8 && names.add(child.fileName.toString())) }
            names
        }
        private fun readBounded(path: Path, maximum: Int): ByteArray {
            val before = restoreAttributes(path)
            check(before.isRegularFile && before.size() in 1..maximum.toLong())
            val buffer = ByteArray(maximum + 1)
            var size = 0
            Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS).use { input ->
                while (true) {
                    check(size < buffer.size)
                    val count = input.read(buffer, size, buffer.size - size)
                    if (count < 0) break
                    check(count > 0)
                    size += count
                }
            }
            check(size in 1..maximum && sameRestoreFile(before, restoreAttributes(path)))
            return buffer.copyOf(size)
        }
        private fun sha(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
