package ru.dikora.app.data.safety

import android.content.Context
import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.CodingErrorAction
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CancellationException
import ru.dikora.app.data.backup.*

/** Read-only coarse UI signal. Never confirms alarm delivery or authorizes restore. */
internal enum class SafetyRecoveryStatus { CHECKING, PENDING, CLEAR }
internal enum class SafetyDeferredReason { UNSAFE_JOURNAL, UNKNOWN_JOURNAL, NORMAL_ADMISSION_UNAVAILABLE }
internal enum class SafetyDeferredMarkOutcome { CREATED, COALESCED, UNRESOLVED }

/**
 * Independent deferred metadata only. Unused until notice + actual receiver/reconciliation gates.
 * No plan access, direct OS notification, restore permit, or callable marker resolution.
 */
internal class SafetyDeferredMarkerStore(context: Context) {
    private val appContext = context.applicationContext

    private enum class NoticeState { NOTICE_NOT_REQUESTED, NOTICE_REQUESTED }
    private data class Anchor(val id: UUID, val phase: RestoreJournalPhase)
    private data class Record(val generation: UUID, val reason: SafetyDeferredReason, val notice: NoticeState,
        val anchor: Anchor? = null)
    private data class DirectoryIdentity(val path: Path, val key: String)
    private data class Scope(val parent: DirectoryIdentity, val root: DirectoryIdentity, val journal: DirectoryIdentity)

    fun mark(reason: SafetyDeferredReason): SafetyDeferredMarkOutcome =
        synchronized(SafetyDeferredRecoverySerialization.lock) { markSerialized(reason) }

    private fun markSerialized(reason: SafetyDeferredReason): SafetyDeferredMarkOutcome = synchronized(lock) {
        try {
            val scope = requireNotNull(scope(create = true))
            guard(scope)
            val existing = readRecord(scope)
            if (existing != null) {
                guard(scope)
                check(readRecord(scope) == existing)
                guard(scope)
                if (existing.anchor == null) return@synchronized SafetyDeferredMarkOutcome.COALESCED
                // A genuinely new deferred event never reuses a completed generation.
                val fresh = Record(UUID.randomUUID(), reason, NoticeState.NOTICE_NOT_REQUESTED)
                replaceGeneration(scope, existing, fresh)
                return@synchronized SafetyDeferredMarkOutcome.CREATED
            }
            val record = Record(UUID.randomUUID(), reason, NoticeState.NOTICE_NOT_REQUESTED)
            val expected = encode(record)
            val path = scope.root.path.resolve(FILE_NAME)
            guard(scope)
            check(names(scope.root.path).isEmpty())
            // Write-once, file force, exact readback. A failed/interrupted write is left untouched;
            // no automatic AtomicFile recovery/normalization or replacement of uncertain evidence.
            FileChannel.open(path, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS).use { output ->
                val buffer = ByteBuffer.wrap(expected)
                while (buffer.hasRemaining()) check(output.write(buffer) > 0)
                output.force(true)
            }
            guard(scope)
            check(names(scope.root.path) == setOf(FILE_NAME))
            check(readBounded(path).contentEquals(expected))
            check(readRecord(scope) == record)
            guard(scope)
            SafetyDeferredMarkOutcome.CREATED
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            SafetyDeferredMarkOutcome.UNRESOLVED
        }
    }

    /** A coarse generation-scoped notice request state, never delivery or reconciliation proof. */
    internal data class NoticeCandidate(val generation: UUID, val requested: Boolean)
    internal enum class NoticeClaim { CLAIMED, COALESCED, UNRESOLVED }

    /** Exact in-memory read observation only. No path, plan data or mutation authority is exposed. */
    internal data class PendingEligibilityObservation(
        val generation: UUID,
        private val reason: SafetyDeferredReason,
        private val noticeRequested: Boolean,
        private val rootIdentities: List<Pair<Path, String>>
    ) {
        override fun toString(): String = "PendingEligibilityObservation"
    }

    /** Reuses the canonical bounded PENDING parser and the actual independent-root guards. */
    fun observePendingForEligibility(): PendingEligibilityObservation? = synchronized(lock) {
        try {
            val scope = scope(create = false) ?: return@synchronized null
            guard(scope)
            val record = readRecord(scope) ?: return@synchronized null
            guard(scope)
            check(readRecord(scope) == record)
            guard(scope)
            if (record.anchor != null) return@synchronized null
            pendingObservation(scope, record)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    fun noticeCandidate(): NoticeCandidate? = synchronized(lock) {
        try {
            val scope = scope(create = false) ?: return@synchronized null
            guard(scope)
            val record = readRecord(scope) ?: return@synchronized null
            guard(scope)
            check(readRecord(scope) == record)
            guard(scope)
            if (record.anchor != null) return@synchronized null
            NoticeCandidate(record.generation, record.notice == NoticeState.NOTICE_REQUESTED)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Durable attempt BEFORE the OS request. Never retries or clears an uncertain claim.
     * Same-process serialization only; no unsupported atomic move fallback.
     */
    fun claimNoticeRequest(generation: UUID): NoticeClaim = synchronized(lock) {
        try {
            val scope = requireNotNull(scope(create = false))
            guard(scope)
            val original = requireNotNull(readRecord(scope))
            check(original.generation == generation && original.anchor == null)
            val path = scope.root.path.resolve(FILE_NAME)
            val before = restoreAttributes(path)
            val oldBytes = encode(original)
            check(readBounded(path).contentEquals(oldBytes))
            guard(scope)
            if (original.notice == NoticeState.NOTICE_REQUESTED) {
                check(readRecord(scope) == original)
                guard(scope)
                return@synchronized NoticeClaim.COALESCED
            }
            val requested = original.copy(notice = NoticeState.NOTICE_REQUESTED)
            val expected = encode(requested)
            val staged = scope.root.path.resolve(NOTICE_STAGE)
            check(names(scope.root.path) == setOf(FILE_NAME))
            FileChannel.open(staged, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS).use { output ->
                val buffer = ByteBuffer.wrap(expected)
                while (buffer.hasRemaining()) check(output.write(buffer) > 0)
                output.force(true)
            }
            guard(scope)
            check(names(scope.root.path) == setOf(FILE_NAME, NOTICE_STAGE))
            check(readBounded(staged).contentEquals(expected))
            val stagedIdentity = restoreAttributes(staged)
            check(sameRestoreFile(before, restoreAttributes(path)) && readBounded(path).contentEquals(oldBytes))
            guard(scope)
            check(sameRestoreFile(stagedIdentity, restoreAttributes(staged)))
            check(sameRestoreFile(before, restoreAttributes(path)))
            Files.move(staged, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            // Unsupported move or interrupted/uncertain state remains unresolved; no repair/delete.
            guard(scope)
            check(names(scope.root.path) == setOf(FILE_NAME))
            check(sameRestoreFile(stagedIdentity, restoreAttributes(path)))
            check(readBounded(path).contentEquals(expected) && readRecord(scope) == requested)
            guard(scope)
            NoticeClaim.CLAIMED
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            NoticeClaim.UNRESOLVED
        }
    }

    /** Absence alone is not reconciliation proof. CHECKING does not block ordinary app startup. */
    fun status(): SafetyRecoveryStatus = synchronized(lock) {
        try {
            val journal = actualJournalAssessment()
            if (journal.decision != RestoreStartupDecision.NO_PENDING_OPERATION)
                return@synchronized SafetyRecoveryStatus.PENDING
            val scope = scope(create = false) ?: return@synchronized SafetyRecoveryStatus.CHECKING
            guard(scope)
            val record = readRecord(scope)
            guard(scope)
            check(actualJournalAssessment() == journal)
            if (record == null) return@synchronized SafetyRecoveryStatus.CHECKING
            val anchor = record.anchor ?: return@synchronized SafetyRecoveryStatus.PENDING
            val terminal = SafetyDeferredReconciliationEligibility(appContext).observeTerminal()
                ?: return@synchronized SafetyRecoveryStatus.CHECKING
            if (terminal.record.id != anchor.id || terminal.record.state != anchor.phase ||
                terminal.record != journal.record) return@synchronized SafetyRecoveryStatus.CHECKING
            guard(scope)
            check(readRecord(scope) == record && actualJournalAssessment() == journal)
            check(SafetyDeferredReconciliationEligibility(appContext).observeTerminal() == terminal)
            guard(scope)
            check(readRecord(scope) == record &&
                SafetyDeferredReconciliationEligibility(appContext).observeTerminal() == terminal)
            SafetyRecoveryStatus.CLEAR
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            SafetyRecoveryStatus.CHECKING
        }
    }

    /**
     * Independent product observation, not historical status(), admission or a receipt. Two
     * complete canonical reads use fresh Context roots; absence is neutral only when both agree.
     * Same-process marker writers are serialized by lock; arbitrary raw/cross-process writers
     * are not excluded. No dedicated marker creation, repair, deletion or service access.
     */
    internal fun projectRecoveryStatus(): SafetyRecoveryProjectionState = projectRecoveryObservation().state

    /** Same single pair of complete read observations for the internal presentation producer.
     * Correlation is created only after both observations agree and classification succeeds. */
    internal fun projectRecoveryObservation(): SafetyRecoveryRefreshObservation = synchronized(lock) {
        fun plain(state: SafetyRecoveryProjectionState) =
            SafetyRecoveryRefreshObservation.fromProjection(state)
        fun correlated(state: SafetyRecoveryProjectionState, record: Record) =
            SafetyRecoveryRefreshObservation.fromProjection(state,
                SafetyRecoveryCorrelation.fromProjectionGeneration(record.generation))
        try {
            val first = projectionObservation()
            val second = projectionObservation()
            if (first != second) return@synchronized plain(SafetyRecoveryProjectionState.AMBIGUOUS)
            val journal = second.journal
            if (journal.decision == RestoreStartupDecision.JOURNAL_UNREADABLE)
                return@synchronized plain(SafetyRecoveryProjectionState.AMBIGUOUS)
            val record = second.marker
            if (record == null && second.markerRoot != null)
                return@synchronized plain(SafetyRecoveryProjectionState.AMBIGUOUS) // prior attempted root, no record
            if (record != null) {
                val anchor = record.anchor
                if (anchor == null) return@synchronized correlated(SafetyRecoveryProjectionState.PENDING, record)
                val terminal = journal.record
                return@synchronized if (journal.decision == RestoreStartupDecision.NO_PENDING_OPERATION &&
                    terminal != null && terminal.state.isTerminal && terminal.id == anchor.id &&
                    terminal.state == anchor.phase) correlated(SafetyRecoveryProjectionState.RESOLVED_RECORD, record)
                else plain(SafetyRecoveryProjectionState.AMBIGUOUS)
            }
            if (journal.decision != RestoreStartupDecision.NO_PENDING_OPERATION)
                plain(SafetyRecoveryProjectionState.PENDING) // Known unsafe, but no coherent generation.
            else plain(SafetyRecoveryProjectionState.NO_RECORDED_INCIDENT) // NOT verified recovery
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            plain(SafetyRecoveryProjectionState.AMBIGUOUS)
        }
    }

    private data class ProjectionFile(val key: String, val modified: java.nio.file.attribute.FileTime, val bytes: List<Byte>)
    private data class ProjectionObservation(
        val app: DirectoryIdentity,
        val parent: DirectoryIdentity,
        val journalRoot: DirectoryIdentity,
        val journal: RestoreStartupAssessment,
        val journalFiles: Map<String, ProjectionFile>,
        val markerRoot: DirectoryIdentity?,
        val markerFile: ProjectionFile?,
        val marker: Record?
    )

    /** Canonical full bounded file observation; absence is only NoSuchFileException. */
    private fun projectionFile(path: Path): ProjectionFile? {
        val before = try { restoreAttributes(path) } catch (_: NoSuchFileException) { return null }
        val key = requireNotNull(before.fileKey()).toString()
        val bytes = readBounded(path)
        check(sameRestoreFile(before, restoreAttributes(path)))
        return ProjectionFile(key, before.lastModifiedTime(), bytes.toList())
    }

    /** Exact journal namespace, with actual readForRecovery parser remaining authoritative. */
    private fun projectionJournalFiles(root: Path): Map<String, ProjectionFile> {
        val paths = inspectRestoreJournalPaths(root)
        val evidence = linkedMapOf<String, ProjectionFile>()
        val expected = listOf("restore-operation.state" to paths.base,
            "restore-operation.state.bak" to paths.backup, "restore-operation.state.new" to paths.pending)
        for ((name, present) in expected) {
            val file = projectionFile(root.resolve(name))
            check((file != null) == present)
            if (file != null) {
                check(file.bytes.size <= 256)
                evidence[name] = file
            }
        }
        check(inspectRestoreJournalPaths(root) == paths)
        return evidence
    }

    /** Each invocation acquires the two actual Context roots exactly once, then completes its
     * own canonical journal and marker reads before the next independent invocation begins. */
    private fun projectionObservation(): ProjectionObservation {
        val app = checkedRestoreRoot(File(appContext.applicationInfo.dataDir))
        val journalRoot = checkedRestoreRoot(appContext.filesDir)
        val parent = checkedRestoreRoot(appContext.noBackupFilesDir)
        check(parent.parent == app && journalRoot.parent == app)
        requireDisjointRestoreRoots(parent, journalRoot)
        val appIdentity = identity(app)
        val journalIdentity = identity(journalRoot)
        val parentIdentity = identity(parent)
        val journalFiles = projectionJournalFiles(journalRoot)
        val journal = RestoreStartupPolicy.inspect(RestoreOperationJournal(journalRoot.toFile()))
        check(projectionJournalFiles(journalRoot) == journalFiles)
        val child = parent.resolve(ROOT_NAME)
        fun childIdentity(): DirectoryIdentity? {
            val observed = try { restoreAttributes(child) } catch (_: NoSuchFileException) { return null }
            check(observed.isDirectory && observed.fileKey() != null)
            val root = checkedRestoreRoot(child.toFile())
            check(root == child && root.parent == parent)
            requireDisjointRestoreRoots(root, journalRoot)
            val actual = identity(root)
            check(actual.key == observed.fileKey().toString())
            return actual
        }
        val markerRoot = childIdentity()
        var markerFile: ProjectionFile? = null
        var record: Record? = null
        if (markerRoot != null) {
            val entries = names(markerRoot.path)
            check(entries.isEmpty() || entries == setOf(FILE_NAME))
            if (entries.isNotEmpty()) {
                val observed = requireNotNull(projectionFile(markerRoot.path.resolve(FILE_NAME)))
                markerFile = observed
                record = decode(observed.bytes.toByteArray())
                check(projectionFile(markerRoot.path.resolve(FILE_NAME)) == observed)
            }
            check(names(markerRoot.path) == entries)
        }
        check(childIdentity() == markerRoot)
        check(identity(app) == appIdentity && identity(parent) == parentIdentity &&
            identity(journalRoot) == journalIdentity)
        check(projectionJournalFiles(journalRoot) == journalFiles)
        return ProjectionObservation(appIdentity, parentIdentity, journalIdentity, journal,
            journalFiles, markerRoot, markerFile, record)
    }

    /** Read-only same-generation eligibility. No reconciliation evidence or clearing capability. */
    fun eligibleForFreshReconciliation(generation: UUID): Boolean = synchronized(lock) {
        try {
            val assessment = actualJournalAssessment()
            if (assessment.decision != RestoreStartupDecision.NO_PENDING_OPERATION) return@synchronized false
            val scope = scope(create = false) ?: return@synchronized false
            guard(scope)
            val record = readRecord(scope) ?: return@synchronized false
            if (record.generation != generation || record.anchor != null) return@synchronized false
            guard(scope)
            check(actualJournalAssessment() == assessment && readRecord(scope) == record)
            guard(scope)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    private fun pendingObservation(scope: Scope, record: Record): PendingEligibilityObservation =
        PendingEligibilityObservation(record.generation, record.reason,
            record.notice == NoticeState.NOTICE_REQUESTED,
            listOf(scope.parent.path to scope.parent.key, scope.root.path to scope.root.key,
                scope.journal.path to scope.journal.key))

    /**
     * No standalone clearing API. The actual nonreturned worker scope owns a single completion
     * after private per-plan evidence, while normal lease, serial, scheduler and storage locks
     * remain held. The live guard checks raw current data and active platform admission.
     */
    internal fun publishCurrentResolution(
        worker: SafetyCurrentRecoveryScope,
        pending: PendingEligibilityObservation,
        terminal: SafetyDeferredReconciliationEligibility.TerminalObservation,
        sameCurrentAndPermission: () -> Boolean
    ): SafetyCurrentResolutionOutcome = synchronized(lock) {
        try {
            check(worker.matchesCompletion(pending, terminal))
            check(worker.terminalUnchanged() && sameCurrentAndPermission())
            val scope = requireNotNull(scope(create = false))
            guard(scope)
            val original = requireNotNull(readRecord(scope))
            check(original.anchor == null && pendingObservation(scope, original) == pending)
            val resolved = original.copy(anchor = Anchor(terminal.record.id, terminal.record.state))
            val path = scope.root.path.resolve(FILE_NAME)
            val staged = scope.root.path.resolve(RESOLUTION_STAGE)
            val before = restoreAttributes(path)
            val oldBytes = encode(original)
            val expected = encode(resolved)
            fun originalUnchanged() {
                guard(scope)
                check(sameRestoreFile(before, restoreAttributes(path)))
                check(readBounded(path).contentEquals(oldBytes))
                check(worker.matchesCompletion(pending, terminal))
                check(worker.terminalUnchanged() && sameCurrentAndPermission() && worker.terminalUnchanged())
                guard(scope)
                check(sameRestoreFile(before, restoreAttributes(path)) && readBounded(path).contentEquals(oldBytes))
            }
            originalUnchanged()
            check(names(scope.root.path) == setOf(FILE_NAME))
            writeNew(staged, expected)
            // While OUR exact stage exists, validate it and original independently instead of
            // treating it as a valid ordinary marker observation. No adoption of foreign stages.
            val stagedIdentity = restoreAttributes(staged)
            originalUnchanged()
            check(names(scope.root.path) == setOf(FILE_NAME, RESOLUTION_STAGE))
            check(sameRestoreFile(stagedIdentity, restoreAttributes(staged)) && readBounded(staged).contentEquals(expected))
            originalUnchanged()
            check(names(scope.root.path) == setOf(FILE_NAME, RESOLUTION_STAGE))
            check(sameRestoreFile(stagedIdentity, restoreAttributes(staged)) && readBounded(staged).contentEquals(expected))
            // Mark possible publication before the atomic syscall. If it throws, do not claim
            // acknowledgment or attempt to repair either record.
            worker.notePublicationPossible()
            Files.move(staged, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            guard(scope)
            check(names(scope.root.path) == setOf(FILE_NAME))
            check(sameRestoreFile(stagedIdentity, restoreAttributes(path)))
            check(readBounded(path).contentEquals(expected) && readRecord(scope) == resolved)
            check(worker.terminalUnchanged() && sameCurrentAndPermission() && worker.terminalUnchanged())
            guard(scope)
            check(readRecord(scope) == resolved && sameRestoreFile(stagedIdentity, restoreAttributes(path)))
            check(worker.terminalUnchanged() && sameCurrentAndPermission() && worker.terminalUnchanged())
            guard(scope)
            SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED
        } catch (cancelled: CancellationException) {
            if (worker.failureOutcome() == SafetyCurrentResolutionOutcome.UNCONFIRMED)
                SafetyCurrentResolutionOutcome.UNCONFIRMED else throw cancelled
        } catch (_: Exception) {
            worker.failureOutcome()
        }
    }

    private fun replaceGeneration(scope: Scope, original: Record, fresh: Record) {
        val path = scope.root.path.resolve(FILE_NAME)
        val stage = scope.root.path.resolve(GENERATION_STAGE)
        val before = restoreAttributes(path)
        val old = encode(original)
        val expected = encode(fresh)
        guard(scope)
        check(names(scope.root.path) == setOf(FILE_NAME) && readBounded(path).contentEquals(old))
        writeNew(stage, expected)
        val identity = restoreAttributes(stage)
        guard(scope)
        check(names(scope.root.path) == setOf(FILE_NAME, GENERATION_STAGE))
        check(sameRestoreFile(before, restoreAttributes(path)) && readBounded(path).contentEquals(old))
        check(sameRestoreFile(identity, restoreAttributes(stage)) && readBounded(stage).contentEquals(expected))
        guard(scope)
        check(sameRestoreFile(before, restoreAttributes(path)) && sameRestoreFile(identity, restoreAttributes(stage)))
        Files.move(stage, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        guard(scope)
        check(sameRestoreFile(identity, restoreAttributes(path)) && readRecord(scope) == fresh)
        guard(scope)
    }

    private fun writeNew(path: Path, bytes: ByteArray) {
        FileChannel.open(path, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS).use { output ->
            val buffer = ByteBuffer.wrap(bytes)
            while (buffer.hasRemaining()) check(output.write(buffer) > 0)
            output.force(true)
        }
    }

    private fun actualJournalAssessment(): RestoreStartupAssessment {
        val root = checkedRestoreRoot(appContext.filesDir)
        return RestoreStartupPolicy.inspect(RestoreOperationJournal(root.toFile()))
    }

    private fun scope(create: Boolean): Scope? {
        val app = checkedRestoreRoot(File(appContext.applicationInfo.dataDir))
        val parent = checkedRestoreRoot(appContext.noBackupFilesDir)
        val journal = checkedRestoreRoot(appContext.filesDir)
        check(parent.parent == app && journal.parent == app)
        requireDisjointRestoreRoots(parent, journal)
        val parentIdentity = identity(parent)
        val journalIdentity = identity(journal)
        val child = parent.resolve(ROOT_NAME)
        val exists = try { restoreAttributes(child); true } catch (_: NoSuchFileException) { false }
        if (!exists) {
            if (!create) return null
            check(identity(parent) == parentIdentity)
            Files.createDirectory(child)
        }
        // checkedRestoreRoot rejects a symlink/non-directory at the final path.
        val root = checkedRestoreRoot(child.toFile())
        check(root == child && root.parent == parent)
        requireDisjointRestoreRoots(root, journal)
        check(identity(parent) == parentIdentity && identity(journal) == journalIdentity)
        return Scope(parentIdentity, identity(root), journalIdentity)
    }

    private fun guard(expected: Scope) {
        check(scope(create = false) == expected)
    }

    private fun readRecord(scope: Scope): Record? {
        val entries = names(scope.root.path)
        if (entries.isEmpty()) return null
        check(entries == setOf(FILE_NAME)) // Fail closed on partial/pending/conflicting/unexpected records.
        return decode(readBounded(scope.root.path.resolve(FILE_NAME)))
    }

    private fun encode(record: Record): ByteArray {
        val anchor = record.anchor
        val body = (if (anchor == null) "1|PENDING|${record.generation}|${record.reason.name}|${record.notice.name}\n"
            else "2|RESOLVED|${record.generation}|${record.reason.name}|${record.notice.name}|${anchor.id}|${anchor.phase.name}\n")
            .toByteArray(Charsets.UTF_8)
        return (body + "sha256|${sha(body)}\n".toByteArray(Charsets.UTF_8)).also { check(it.size in 1..512) }
    }

    private fun decode(bytes: ByteArray): Record {
        val text = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
        val lines = text.split('\n')
        check(lines.size == 3 && lines.last().isEmpty())
        val fields = lines[0].split('|')
        val anchor = when {
            fields.size == 5 && fields[0] == "1" && fields[1] == "PENDING" -> null
            fields.size == 7 && fields[0] == "2" && fields[1] == "RESOLVED" -> {
                val id = UUID.fromString(fields[5]); check(id.toString() == fields[5])
                val phase = RestoreJournalPhase.valueOf(fields[6]); check(phase.isTerminal)
                Anchor(id, phase)
            }
            else -> error("Unrecognized deferred record")
        }
        val id = UUID.fromString(fields[2]); check(id.toString() == fields[2])
        val record = Record(id, SafetyDeferredReason.valueOf(fields[3]), NoticeState.valueOf(fields[4]), anchor)
        check(encode(record).contentEquals(bytes))
        return record
    }

    private fun identity(path: Path): DirectoryIdentity {
        val value = restoreAttributes(path); check(value.isDirectory)
        return DirectoryIdentity(path, requireNotNull(value.fileKey()).toString())
    }

    private fun names(path: Path): Set<String> = Files.newDirectoryStream(path).use { stream ->
        val result = mutableSetOf<String>()
        for (entry in stream) { check(result.size < 8 && result.add(entry.fileName.toString())) }
        result
    }

    private fun readBounded(path: Path): ByteArray {
        val before = restoreAttributes(path)
        check(before.isRegularFile && before.size() in 1..512L)
        val buffer = ByteArray(513)
        var size = 0
        Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS).use { input ->
            while (true) {
                check(size < buffer.size)
                val count = input.read(buffer, size, buffer.size - size)
                if (count < 0) break
                check(count > 0); size += count
            }
        }
        check(size in 1..512 && sameRestoreFile(before, restoreAttributes(path)))
        return buffer.copyOf(size)
    }

    private fun sha(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private companion object {
        const val ROOT_NAME = "safety-deferred-v1"
        const val FILE_NAME = "safety-deferred.state"
        const val NOTICE_STAGE = "safety-deferred.notice-pending"
        const val RESOLUTION_STAGE = "safety-deferred.resolution-pending"
        const val GENERATION_STAGE = "safety-deferred.generation-pending"
        val lock = Any()
    }
}
