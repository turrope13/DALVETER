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
 * No plan access, notification, restore permit, or callable marker resolution.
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
        val lock = Any()
    }
}
