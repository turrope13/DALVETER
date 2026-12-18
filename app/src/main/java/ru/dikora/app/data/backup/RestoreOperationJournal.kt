package ru.dikora.app.data.backup

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.UUID

/** Single-process journal foundation. Not a writer barrier or restore authorization. */
internal class RestoreOperationJournal(private val directory: File) {
    internal fun storageRoot() = checkedRestoreRoot(directory)
    private val file = AtomicFile(File(directory, FILE_NAME))

    data class Record(val id: UUID, val state: RestoreJournalPhase)

    fun read(): Record? = synchronized(lock) { readLocked() }

    /** Authorization must never normalize or overlook an interrupted journal write. */
    fun readForRecovery(): Record? = synchronized(lock) { readLocked(rejectPending = true) }

    fun begin(): Record = synchronized(lock) {
        val previous = readLocked()
        check(previous == null || previous.state.isTerminal) { "Unfinished restore operation" }
        Record(UUID.randomUUID(), RestoreJournalPhase.PREPARING).also { persist(it) }
    }

    fun transition(expected: Record, next: RestoreJournalPhase): Record = synchronized(lock) {
        check(readLocked() == expected) { "Stale restore operation" }
        check(expected.state.canTransitionTo(next)) { "Invalid restore transition" }
        expected.copy(state = next).also { persist(it) }
    }

    fun transitionForRecovery(expected: Record, next: RestoreJournalPhase): Record = synchronized(lock) {
        check(readLocked(rejectPending = true) == expected) { "Stale restore operation" }
        check(expected.state.canTransitionTo(next)) { "Invalid restore transition" }
        expected.copy(state = next).also { persist(it) }
    }

    private fun readLocked(rejectPending: Boolean = false): Record? {
        val root = directory.toPath()
        val paths = inspectRestoreJournalPaths(root)
        if (paths.base && paths.backup) {
            throw RestoreJournalReadException(RestoreJournalProblem.CONFLICTING_RECORDS, "Conflicting restore journal records")
        }
        if (paths.pending && (rejectPending || (!paths.base && !paths.backup))) {
            throw RestoreJournalReadException(RestoreJournalProblem.UNCOMMITTED_RECORD, "Uncommitted restore journal")
        }

        // AtomicFile.openRead() can rename a legacy backup and delete a pending write.
        // Read only the authoritative record here; only explicit writes may normalize files.
        val source = when {
            paths.base -> root.resolve(FILE_NAME)
            paths.backup -> root.resolve("$FILE_NAME.bak")
            else -> return null
        }
        val bytes = Files.newInputStream(source, LinkOption.NOFOLLOW_LINKS).use {
            val buffer = ByteArray(257)
            var size = 0
            while (size < buffer.size) {
                val count = it.read(buffer, size, buffer.size - size)
                if (count < 0) break
                if (count == 0) throw IOException("Journal read stalled")
                size += count
            }
            if (size > 256) throw RestoreJournalReadException(RestoreJournalProblem.INVALID_RECORD, "Journal too large")
            buffer.copyOf(size)
        }
        val fields = bytes.toString(Charsets.UTF_8).split('|')
        if (fields.size != 3 || fields[0] != "1") throw RestoreJournalReadException(RestoreJournalProblem.INVALID_RECORD, "Invalid restore journal")
        return try {
            val id = UUID.fromString(fields[1])
            if (id.toString() != fields[1]) throw RestoreJournalReadException(RestoreJournalProblem.INVALID_RECORD, "Noncanonical restore identifier")
            Record(id, RestoreJournalPhase.valueOf(fields[2]))
        } catch (e: IllegalArgumentException) {
            throw RestoreJournalReadException(RestoreJournalProblem.INVALID_RECORD, "Invalid restore journal", e)
        }
    }

    private fun validateJournalPaths() {
        val paths = inspectRestoreJournalPaths(directory.toPath())
        if (paths.base && paths.backup) {
            throw IOException("Conflicting restore journal records")
        }
    }

    private fun persist(record: Record) {
        validateJournalPaths()
        val stream = file.startWrite()
        try {
            stream.write("1|${record.id}|${record.state.name}".toByteArray(Charsets.UTF_8))
            stream.fd.sync()
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
        if (readLocked() != record) throw IOException("Restore journal write not confirmed")
    }

    private companion object {
        const val FILE_NAME = "restore-operation.state"
        val lock = Any()
    }
}
