package ru.dikora.app.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.backup.BackupPlan
import ru.dikora.app.ui.screens.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupExportDestinationTest {
    private val reviewed = BackupPlan("synthetic", "2026-12-18T00:00:00Z", emptyList(), emptyList(), listOf("synthetic preview"))
    private val uri = Uri.parse("content://fixture/selected")

    @Test fun cancellingPickerRetainsExactReviewedPlanWithoutWriting() {
        val retry = backupExportDestination(reviewed, null, armed = reviewed) as BackupExportDestination.Retry
        assertSame(reviewed, retry.plan)
        assertSame(reviewed, (backupExportDestination(retry.plan, uri, armed = retry.plan) as BackupExportDestination.Write).plan)
    }

    @Test fun unavailableAndDeniedPickerProduceRetryGuidanceNotCrashes() {
        val unavailable = launchBackupExportDestination { throw ActivityNotFoundException("private detail") }
        val denied = launchBackupExportDestination { throw SecurityException("private detail") }
        assertTrue(unavailable.orEmpty().contains("Повторите"))
        assertTrue(denied.orEmpty().contains("Повторите"))
        assertFalse((unavailable.orEmpty() + denied.orEmpty()).contains("private detail"))
        assertNull(launchBackupExportDestination {})
    }

    @Test fun recreatedScreenWithoutSnapshotCannotWriteSelectedDestination() {
        assertEquals(BackupExportDestination.SnapshotUnavailable, backupExportDestination(null, uri, armed = null))
        assertEquals(BackupExportDestination.Cancelled, backupExportDestination(null, null, armed = null))
        assertEquals(BackupExportDestination.SnapshotUnavailable, backupExportDestination(reviewed, uri, armed = null))
        val older = BackupPlan("older", "2026-12-17T00:00:00Z", emptyList(), emptyList(), emptyList())
        assertEquals(BackupExportDestination.SnapshotUnavailable, backupExportDestination(reviewed, uri, armed = older))
    }
}
