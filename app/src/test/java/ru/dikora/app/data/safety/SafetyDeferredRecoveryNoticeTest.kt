package ru.dikora.app.data.safety

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.ComponentName
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.dikora.app.MainActivity
import ru.dikora.app.data.backup.*

/** Owned marker and actual Android notification shadow only. Never starts an Activity or posts a real alert. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SafetyDeferredRecoveryNoticeTest {
    @Test fun genuinePendingMarkerRequestsGenericNoticeOnceAcrossDismissalAndReopen() {
        val f = Fixture()
        val before = f.pending()
        f.assertOnlyPending(before, "NOTICE_NOT_REQUESTED")
        val actual = f.notice().request()
        println("SAFETY_NOTICE_POSITIVE_OBSERVED $actual actualMarker=true shadowOnly=true noPlanReads=true")
        assertEquals("SAFETY_NOTICE_VALID_REQUEST_UNAVAILABLE", SafetyRecoveryNoticeOutcome.REQUESTED, actual)
        val posted = requireNotNull(f.posted())
        assertEquals(SafetyDeferredRecoveryNotice.CHANNEL_ID, posted.channelId)
        assertEquals("Напоминания не подтверждены", posted.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals("Не удалось проверить данные напоминаний. Откройте DALVETER для проверки.",
            posted.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertNull(posted.fullScreenIntent)
        assertNull(posted.deleteIntent)
        assertTrue(posted.actions.isNullOrEmpty())
        val content = requireNotNull(posted.contentIntent)
        assertTrue(content.isImmutable)
        val intent = shadowOf(content).savedIntent
        assertEquals(ComponentName(f.app, MainActivity::class.java), intent.component)
        assertNull(intent.data)
        assertTrue(intent.extras == null || intent.extras!!.isEmpty)
        assertTrue(intent.action == null || intent.action == android.content.Intent.ACTION_MAIN)
        assertEquals(1, shadowOf(f.notifications).allNotifications.size)
        val requested = f.marker.readBytes()
        f.assertOnlyPending(requested, "NOTICE_REQUESTED")
        assertEquals(f.generation(before), f.generation(requested))
        assertEquals(SafetyRecoveryStatus.PENDING, f.store().status())
        // Simulates dismissal by removing shadow notification; never launches real protection UI.
        f.notifications.cancel(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID)
        assertNull(f.posted())
        assertEquals(SafetyRecoveryNoticeOutcome.COALESCED, f.notice().request())
        assertNull(f.posted())
        assertArrayEquals(requested, f.marker.readBytes())
        assertEquals(SafetyRecoveryStatus.PENDING, f.store().status())
        println("SAFETY_NOTICE_REQUESTED_DISMISS_COALESCED sameGeneration=true shadowOnly=true pending=true noReplay=true")
    }

    @Test fun deniedRuntimePermissionLeavesGenuineMarkerUnchangedAndPending() {
        val f = Fixture()
        val before = f.pending()
        shadowOf(f.app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertEquals(android.content.pm.PackageManager.PERMISSION_DENIED,
            f.app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS))
        f.assertNoNotice(before)
        println("SAFETY_NOTICE_CONTROL permissionDenied=true markerUnchanged=true")
    }

    @Test fun globalNotificationsDisabledLeavesGenuineMarkerUnchangedAndPending() {
        val f = Fixture()
        val before = f.pending()
        shadowOf(f.notifications).setNotificationsEnabled(false)
        assertFalse(f.notifications.areNotificationsEnabled())
        f.assertNoNotice(before)
        println("SAFETY_NOTICE_CONTROL globalDisabled=true markerUnchanged=true")
    }

    @Test fun dedicatedChannelDisabledLeavesGenuineMarkerUnchangedAndPending() {
        val f = Fixture()
        val before = f.pending()
        f.notifications.createNotificationChannel(NotificationChannel(
            SafetyDeferredRecoveryNotice.CHANNEL_ID, "Synthetic recovery channel", NotificationManager.IMPORTANCE_NONE))
        assertEquals(NotificationManager.IMPORTANCE_NONE,
            f.notifications.getNotificationChannel(SafetyDeferredRecoveryNotice.CHANNEL_ID).importance)
        f.assertNoNotice(before)
        println("SAFETY_NOTICE_CONTROL channelDisabled=true markerUnchanged=true")
    }

    @Test fun noDurableMarkerCannotRequestNoticeEvenWithUnsafeJournal() {
        val f = Fixture()
        f.journal.begin()
        assertFalse(f.marker.exists())
        assertEquals(SafetyRecoveryNoticeOutcome.UNRESOLVED, f.notice().request())
        assertTrue(shadowOf(f.notifications).allNotifications.isEmpty())
        assertFalse(f.marker.exists())
        assertNotEquals(SafetyRecoveryStatus.CLEAR, f.store().status())
        println("SAFETY_NOTICE_CONTROL markerAbsent=true noPost=true")
    }

    @Test fun corruptDurableMarkerCannotRequestNoticeOrBeOverwritten() {
        val f = Fixture()
        f.pending()
        val corrupt = "synthetic-corrupt-marker".toByteArray()
        f.marker.writeBytes(corrupt)
        f.assertNoNotice(corrupt)
        println("SAFETY_NOTICE_CONTROL markerCorrupt=true markerUnchanged=true")
    }

    private class Fixture {
        val app = RuntimeEnvironment.getApplication()
        val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        val journal = RestoreOperationJournal(app.filesDir)
        val root = File(app.noBackupFilesDir, "safety-deferred-v1")
        val marker = File(root, "safety-deferred.state")
        private val guarded = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int) =
                throw AssertionError("Recovery notice must not read any preferences")
        }
        init {
            assertFalse(root.exists())
            assertFalse(File(app.filesDir, "restore-operation.state").exists())
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(notifications).setNotificationsEnabled(true)
            assertTrue(notifications.areNotificationsEnabled())
            assertTrue(shadowOf(notifications).allNotifications.isEmpty())
            assertEquals(android.content.pm.PackageManager.PERMISSION_GRANTED,
                app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS))
            requireDisjointRestoreRoots(checkedRestoreRoot(app.noBackupFilesDir), checkedRestoreRoot(app.filesDir))
        }
        fun store() = SafetyDeferredMarkerStore(guarded)
        fun notice() = SafetyDeferredRecoveryNotice(guarded)
        fun posted() = shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID)
        fun pending(): ByteArray {
            journal.begin()
            assertEquals(RestoreStartupDecision.PREPARATION_INTERRUPTED, RestoreStartupPolicy.inspect(journal).decision)
            assertEquals(SafetyDeferredMarkOutcome.CREATED, store().mark(SafetyDeferredReason.UNSAFE_JOURNAL))
            return marker.readBytes().also { assertOnlyPending(it, "NOTICE_NOT_REQUESTED") }
        }
        fun generation(bytes: ByteArray): UUID = UUID.fromString(bytes.toString(Charsets.UTF_8).split('|')[2])
        fun assertOnlyPending(bytes: ByteArray, expectedNotice: String) {
            assertTrue(bytes.size in 1..512)
            val lines = bytes.toString(Charsets.UTF_8).split('\n')
            assertEquals(3, lines.size)
            val fields = lines[0].split('|')
            assertEquals(listOf("1", "PENDING", generation(bytes).toString(), "UNSAFE_JOURNAL", expectedNotice), fields)
            val body = (lines[0] + "\n").toByteArray(Charsets.UTF_8)
            val hash = MessageDigest.getInstance("SHA-256").digest(body).joinToString("") { "%02x".format(it) }
            assertArrayEquals((lines[0] + "\nsha256|$hash\n").toByteArray(Charsets.UTF_8), bytes)
            assertEquals(setOf(marker.name), root.list()!!.toSet())
        }
        fun assertNoNotice(before: ByteArray) {
            val journalBefore = File(app.filesDir, "restore-operation.state").readBytes()
            assertEquals(SafetyRecoveryNoticeOutcome.UNRESOLVED, notice().request())
            assertTrue(shadowOf(notifications).allNotifications.isEmpty())
            assertArrayEquals(before, marker.readBytes())
            assertArrayEquals(journalBefore, File(app.filesDir, "restore-operation.state").readBytes())
            assertNotEquals(SafetyRecoveryStatus.CLEAR, store().status())
        }
    }
}
