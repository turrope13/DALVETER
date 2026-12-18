package ru.dikora.app.data.backup

import java.io.IOException

/** Startup gate. Only a confirmed pre-application record can be explicitly aborted;
 * applying/rollback/unreadable states never authorize normal startup. */
internal enum class RestoreStartupDecision {
    NO_PENDING_OPERATION, PREPARATION_INTERRUPTED, RECOVERY_REQUIRED, JOURNAL_UNREADABLE
}

internal enum class RestoreJournalProblem(val userMessage: String) {
    CONFLICTING_RECORDS("Найдены конфликтующие записи журнала восстановления. Не удаляйте файлы; повторная проверка не меняет данные."),
    UNCOMMITTED_RECORD("Запись журнала восстановления не была завершена. Не удаляйте файлы, пока состояние не проверено."),
    INVALID_RECORD("Запись журнала восстановления повреждена или имеет неподдерживаемый формат."),
    READ_FAILED("Не удалось прочитать журнал восстановления. Проверьте доступность локального хранилища и повторите проверку.")
}

internal class RestoreJournalReadException(val problem: RestoreJournalProblem, detail: String, cause: Throwable? = null) :
    IOException(detail, cause)

internal data class RestoreStartupAssessment(
    val decision: RestoreStartupDecision,
    val record: RestoreOperationJournal.Record? = null,
    val problem: RestoreJournalProblem? = null
)

internal object RestoreStartupPolicy {
    fun assess(journal: RestoreOperationJournal): RestoreStartupDecision = inspect(journal).decision

    fun inspect(journal: RestoreOperationJournal): RestoreStartupAssessment = try {
        val record = journal.readForRecovery()
        RestoreStartupAssessment(classify(record?.state), record)
    } catch (e: RestoreJournalReadException) {
        RestoreStartupAssessment(RestoreStartupDecision.JOURNAL_UNREADABLE, problem = e.problem)
    } catch (_: IOException) {
        RestoreStartupAssessment(RestoreStartupDecision.JOURNAL_UNREADABLE, problem = RestoreJournalProblem.READ_FAILED)
    } catch (_: SecurityException) {
        RestoreStartupAssessment(RestoreStartupDecision.JOURNAL_UNREADABLE, problem = RestoreJournalProblem.READ_FAILED)
    }

    // Only call from the startup gate, before live repositories are opened.
    // The durable protocol requires APPLYING to be committed before any live mutation.
    // A future restore writer must preserve that invariant and exclude concurrent startup recovery.
    fun abortInterruptedPreparation(
        journal: RestoreOperationJournal,
        assessment: RestoreStartupAssessment
    ): RestoreOperationJournal.Record {
        val expected = assessment.record
        require(assessment.decision == RestoreStartupDecision.PREPARATION_INTERRUPTED) {
            "Отмена разрешена только до начала применения данных."
        }
        require(expected != null && classify(expected.state) == RestoreStartupDecision.PREPARATION_INTERRUPTED) {
            "Отмена разрешена только до начала применения данных."
        }
        // transition compares the exact persisted UUID and phase under the journal lock.
        // Do not delete the journal, temporary archives or user files.
        return journal.transitionForRecovery(expected, RestoreJournalPhase.ABORTED)
    }

    fun classify(state: RestoreJournalPhase?): RestoreStartupDecision = when (state) {
        null, RestoreJournalPhase.COMMITTED, RestoreJournalPhase.ROLLED_BACK,
        RestoreJournalPhase.ABORTED -> RestoreStartupDecision.NO_PENDING_OPERATION
        RestoreJournalPhase.PREPARING, RestoreJournalPhase.PREPARED ->
            RestoreStartupDecision.PREPARATION_INTERRUPTED
        RestoreJournalPhase.APPLYING, RestoreJournalPhase.ROLLING_BACK,
        RestoreJournalPhase.RECOVERY_REQUIRED -> RestoreStartupDecision.RECOVERY_REQUIRED
    }
}
