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
    private data class Record(val generation: UUID, val reason: SafetyDeferredReason, val notice: NoticeState)
    private data class DirectoryIdentity(val path: Path, val key: String)
    private data class Scope(val parent: DirectoryIdentity, val root: DirectoryIdentity, val journal: DirectoryIdentity)

    fun mark(reason: SafetyDeferredReason): SafetyDeferredMarkOutcome = synchronized(lock) {
        try {
            val scope = requireNotNull(scope(create = true))
            guard(scope)
            val existing = readRecord(scope)
            if (existing != null) {
                guard(scope)
                check(readRecord(scope) == existing)
                guard(scope)
                return@synchronized SafetyDeferredMarkOutcome.COALESCED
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
            PendingEligibilityObservation(
                record.generation, record.reason, record.notice == NoticeState.NOTICE_REQUESTED,
                listOf(scope.parent.path to scope.parent.key, scope.root.path to scope.root.key,
                    scope.journal.path to scope.journal.key)
            )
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
            check(original.generation == generation)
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
            if (record != null) SafetyRecoveryStatus.PENDING else SafetyRecoveryStatus.CHECKING
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            SafetyRecoveryStatus.CHECKING
        }
    }

    /** Read-only same-generation eligibility. No reconciliation evidence or clearing capability. */
    fun eligibleForFreshReconciliation(generation: UUID): Boolean = synchronized(lock) {
        try {
            val assessment = actualJournalAssessment()
            if (assessment.decision != RestoreStartupDecision.NO_PENDING_OPERATION) return@synchronized false
            val scope = scope(create = false) ?: return@synchronized false
            guard(scope)
            val record = readRecord(scope) ?: return@synchronized false
            if (record.generation != generation) return@synchronized false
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
        val body = "1|PENDING|${record.generation}|${record.reason.name}|${record.notice.name}\n".toByteArray(Charsets.UTF_8)
        return (body + "sha256|${sha(body)}\n".toByteArray(Charsets.UTF_8)).also { check(it.size in 1..512) }
    }

    private fun decode(bytes: ByteArray): Record {
        val text = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
        val lines = text.split('\n')
        check(lines.size == 3 && lines.last().isEmpty())
        val fields = lines[0].split('|')
        check(fields.size == 5 && fields[0] == "1" && fields[1] == "PENDING")
        val id = UUID.fromString(fields[2]); check(id.toString() == fields[2])
        val record = Record(id, SafetyDeferredReason.valueOf(fields[3]), NoticeState.valueOf(fields[4]))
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
        val lock = Any()
    }
}
