package ru.dikora.app.data.backup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupInputPolicyTest {
    @Test fun traversalAndBlankSegmentsAreRejected() {
        assertTrue(safeBackupPath("dalveter/backup.json", 80, 4))
        assertFalse(safeBackupPath("../backup.json", 80, 4))
        assertFalse(safeBackupPath("dalveter/./secret.json", 80, 4))
        assertFalse(safeBackupPath("dalveter//x.json", 80, 4))
        assertFalse(safeBackupPath("", 80, 4))
        assertFalse(safeBackupPath("a/b/c/d/e", 80, 3))
    }

    @Test fun timestampsMustBeRealCivilInstants() {
        assertTrue(validBackupTimestamp("2026-12-18T12:00:00Z"))
        assertTrue(validBackupTimestamp("2026-12-18T12:00:00+03:00"))
        assertFalse(validBackupTimestamp("2026-13-01T00:00:00Z"))
        assertFalse(validBackupTimestamp("1969-12-31T23:59:59Z"))
        assertFalse(validBackupTimestamp("not-a-time"))
    }
}
