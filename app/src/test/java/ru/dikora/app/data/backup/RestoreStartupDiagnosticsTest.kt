package ru.dikora.app.data.backup

import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestoreStartupDiagnosticsTest {
    @get:Rule val folder = TemporaryFolder()
    private val id = "54844c41-21c8-431b-b350-bff803c5320d"

    @Test fun conflictingRecordsAreReportedWithoutPromotingOrRemovingFiles() {
        assertBlocked(RestoreJournalProblem.CONFLICTING_RECORDS,
            "restore-operation.state" to "1|$id|APPLYING",
            "restore-operation.state.bak" to "1|$id|ABORTED")
    }

    @Test fun orphanedPendingWriteIsDistinctFromCorruptCommittedRecord() {
        assertBlocked(RestoreJournalProblem.UNCOMMITTED_RECORD, "restore-operation.state.new" to "partial")
    }

    @Test fun invalidRecordDoesNotExposePrivateBytesOrAllowStartup() {
        assertBlocked(RestoreJournalProblem.INVALID_RECORD, "restore-operation.state" to "private synthetic detail")
    }

    @Test fun committedRecoveryStateStillDoesNotAuthorizeStartupOrPreparationAbort() {
        File(folder.root, "restore-operation.state").writeText("1|$id|APPLYING")
        val journal = RestoreOperationJournal(folder.root)
        val scan = RestoreStartupPolicy.inspect(journal)
        assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, scan.decision)
        assertNull(scan.problem)
        assertTrue(runCatching { RestoreStartupPolicy.abortInterruptedPreparation(journal, scan) }.isFailure)
    }

    private fun assertBlocked(problem: RestoreJournalProblem, vararg files: Pair<String, String>) {
        for ((name, value) in files) File(folder.root, name).writeText(value)
        val journal = RestoreOperationJournal(folder.root)
        repeat(2) {
            val result = RestoreStartupPolicy.inspect(journal)
            assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, result.decision)
            assertEquals(problem, result.problem)
            assertNull(result.record)
            assertTrue(runCatching { RestoreStartupPolicy.abortInterruptedPreparation(journal, result) }.isFailure)
            assertEquals(files.map { it.first }.toSet(), folder.root.list().orEmpty().toSet())
            for ((name, value) in files) assertEquals(value, File(folder.root, name).readText())
        }
    }
}
