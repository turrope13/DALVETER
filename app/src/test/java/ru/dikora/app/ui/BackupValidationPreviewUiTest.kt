package ru.dikora.app.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.backup.*
import ru.dikora.app.ui.screens.BackupValidationResultCard
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h1100dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackupValidationPreviewUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun unsupportedReaderShowsStoppingReasonWithoutClaimingChecksCompletedOrCountsZero() {
        show(BackupValidationReport(
            status = BackupValidationStatus.UNSUPPORTED_VERSION,
            backupId = "synthetic-manifest",
            createdAt = "2026-12-17T00:00:00Z",
            errors = listOf("Архиву требуется читатель версии 3."),
            archiveCompleteness = PortableDataStatus.UNSUPPORTED,
            dataContract = BackupVerificationStatus.INVALID,
            overallVerification = BackupVerificationStatus.INVALID,
            restoreReadiness = BackupRestoreReadiness.UNSUPPORTED
        ))
        compose.onNodeWithText("Версия не поддерживается").assertExists()
        compose.onNodeWithText("Архиву требуется читатель версии 3.", substring = true).assertExists()
        compose.onNodeWithText("Готовность: UNSUPPORTED").assertExists()
        compose.onNodeWithText("SHA-256: VALID").assertDoesNotExist()
        compose.onNodeWithText("Медиа: VALID").assertDoesNotExist()
        compose.onNodeWithText("Связи: VALID").assertDoesNotExist()
        compose.onNodeWithText("0 файлов", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Полная проверка не завершена", substring = true).assertExists()
    }

    @Test fun acceptedPartialArchiveStillShowsObservedCountsWarningsAndBlockedRestore() {
        show(BackupValidationReport(
            status = BackupValidationStatus.VALID_WITH_WARNINGS,
            archiveCompleteness = PortableDataStatus.PARTIAL,
            modules = listOf(BackupModuleSummary("JOURNAL", 2, exportStatus = PortableDataStatus.PARTIAL)),
            entryCount = 9,
            warnings = listOf("Synthetic incomplete coverage"),
            restoreReadiness = BackupRestoreReadiness.BLOCKED
        ))
        compose.onNodeWithText("Есть ограничения").assertExists()
        compose.onNodeWithText("Архив: PARTIAL", substring = true).assertExists()
        compose.onNodeWithText("9 файлов", substring = true).assertExists()
        compose.onNodeWithText("JOURNAL: исходных 2", substring = true).assertExists()
        compose.onNodeWithText("Готовность: BLOCKED").assertExists()
        compose.onNodeWithText("Synthetic incomplete coverage", substring = true).assertExists()
    }

    @Test fun rejectedArchiveShowsReasonAndBlockWithoutUnobservedZeroOrCompletedChecks() {
        val report = BackupValidationReport(
            status = BackupValidationStatus.INVALID,
            errors = listOf("Архив не содержит читаемой структуры ZIP."),
            archiveStructure = BackupVerificationStatus.INVALID,
            crcIntegrity = BackupVerificationStatus.NOT_VERIFIED,
            sha256Integrity = BackupVerificationStatus.NOT_VERIFIED,
            restoreReadiness = BackupRestoreReadiness.BLOCKED
        )
        show(report)
        compose.onNodeWithText("Архив не прошёл проверку").assertExists()
        compose.onNodeWithText("Архив не содержит читаемой структуры ZIP.", substring = true).assertExists()
        compose.onNodeWithText("0 файлов", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Состав и полная целостность архива не подтверждены.").assertExists()
        compose.onNodeWithText("Восстановление из этого архива заблокировано.").assertExists()
        compose.onNodeWithText("Проверки целостности и безопасности").assertDoesNotExist()
        compose.onNodeWithText("SHA-256:", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Медиа:", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Связи:", substring = true).assertDoesNotExist()
    }

    private fun show(report: BackupValidationReport) {
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                BackupValidationResultCard(report, diagnosticLimit = 20, onShowMore = {})
            }
        }
    }
}
