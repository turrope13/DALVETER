package ru.dikora.app.data.safety

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.dikora.app.data.backup.*

/** Real independent marker and Android shadows; no live alarms, plans, receivers or UI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SafetyDeferredRecoveryNoticeFailureTest {
    @Test fun postMoveRootChangeCannotRequestNoticeAndFreshReadCoalescesAttempt() {
        val f = Fixture()
        val alternate = File(f.app.noBackupFilesDir.parentFile, "synthetic-other-no-backup-${UUID.randomUUID()}")
        assertTrue(alternate.mkdir())
        val changed = object : ContextWrapper(f.context) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = if (f.requested()) alternate else f.app.noBackupFilesDir
        }
        val calls = AtomicInteger()
        val notice = SafetyDeferredRecoveryNotice(changed) { _, _ -> calls.incrementAndGet() }
        assertEquals(SafetyRecoveryNoticeOutcome.UNRESOLVED, notice.request())
        assertEquals(0, calls.get())
        assertTrue(f.requested())
        assertFalse(File(alternate, "safety-deferred-v1").exists())
        f.assertPendingNoReplay()
        println("SAFETY_NOTICE_FAULT rootChanged=true durableRequested=true noPost=true noReplay=true")
    }

    @Test fun platformRequestThrowAfterDurableAttemptNeverReplays() {
        val f = Fixture()
        var calls = 0
        val notice = SafetyDeferredRecoveryNotice(f.context) { _, _ ->
            assertTrue(f.requested())
            assertEquals(SafetyRecoveryStatus.PENDING, f.store.status())
            calls++
            throw SecurityException("synthetic platform request failure")
        }
        assertEquals(SafetyRecoveryNoticeOutcome.UNRESOLVED, notice.request())
        assertEquals(1, calls)
        f.assertPendingNoReplay()
        println("SAFETY_NOTICE_FAULT platformThrow=true durableRequestedBeforeAttempt=true noReplay=true")
    }

    @Test fun permissionRevokedAfterDurableAttemptCannotPostOrReplay() {
        val f = Fixture()
        val changed = object : ContextWrapper(f.context) {
            override fun getApplicationContext(): Context = this
            override fun checkSelfPermission(permission: String): Int =
                if (permission == Manifest.permission.POST_NOTIFICATIONS && f.requested())
                    PackageManager.PERMISSION_DENIED else super.checkSelfPermission(permission)
        }
        val calls = AtomicInteger()
        val notice = SafetyDeferredRecoveryNotice(changed) { _, _ -> calls.incrementAndGet() }
        assertEquals(SafetyRecoveryNoticeOutcome.UNRESOLVED, notice.request())
        assertTrue(f.requested())
        assertEquals(PackageManager.PERMISSION_DENIED, changed.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS))
        assertEquals(0, calls.get())
        f.assertPendingNoReplay()
        println("SAFETY_NOTICE_FAULT permissionChanged=true durableRequested=true noPost=true noReplay=true")
    }

    @Test fun conflictingStagingEvidenceCannotBeOverwrittenOrRequestNotice() {
        val f = Fixture()
        val stage = File(f.root, "safety-deferred.notice-pending")
        val evidence = "synthetic-interrupted-attempt".toByteArray()
        assertTrue(stage.createNewFile()); stage.writeBytes(evidence)
        val before = f.marker.readBytes()
        assertEquals(SafetyRecoveryNoticeOutcome.UNRESOLVED, SafetyDeferredRecoveryNotice(f.context).request())
        assertArrayEquals(evidence, stage.readBytes())
        assertArrayEquals(before, f.marker.readBytes())
        assertFalse(f.requested())
        assertTrue(shadowOf(f.manager).allNotifications.isEmpty())
        assertNotEquals(SafetyRecoveryStatus.CLEAR, f.store.status())
        println("SAFETY_NOTICE_FAULT conflictingStage=true unchanged=true noPost=true")
    }

    @Test fun concurrentSameGenerationMakesExactlyOnePlatformRequest() {
        val f = Fixture()
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val calls = AtomicInteger()
        val tasks = List(2) {
            FutureTask {
                ready.countDown()
                check(start.await(5, TimeUnit.SECONDS))
                SafetyDeferredRecoveryNotice(f.context) { manager, notification ->
                    assertTrue(f.requested())
                    calls.incrementAndGet()
                    manager.notify(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID, notification)
                }.request()
            }
        }
        val threads = tasks.map { task -> Thread(task, "synthetic-notice-request").apply { isDaemon = true; start() } }
        try {
            assertTrue(ready.await(5, TimeUnit.SECONDS)); start.countDown()
            assertEquals(setOf(SafetyRecoveryNoticeOutcome.REQUESTED, SafetyRecoveryNoticeOutcome.COALESCED),
                tasks.map { it.get(10, TimeUnit.SECONDS) }.toSet())
        } finally {
            start.countDown(); tasks.forEach { it.cancel(true) }; threads.forEach { it.join(5000) }
        }
        assertTrue(threads.none { it.isAlive })
        assertEquals(1, calls.get())
        assertEquals(1, shadowOf(f.manager).allNotifications.size)
        f.manager.cancel(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID)
        f.assertPendingNoReplay()
        println("SAFETY_NOTICE_FAULT concurrent=true onePlatformRequest=true noReplay=true")
    }

    private class Fixture {
        val app = RuntimeEnvironment.getApplication()
        val manager = requireNotNull(app.getSystemService(NotificationManager::class.java))
        val root = File(app.noBackupFilesDir, "safety-deferred-v1")
        val marker = File(root, "safety-deferred.state")
        val context = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int) =
                throw AssertionError("Recovery notice must not read any preferences")
        }
        val store = SafetyDeferredMarkerStore(context)
        private val before: SafetyDeferredMarkerStore.NoticeCandidate
        init {
            assertFalse(root.exists())
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(manager).setNotificationsEnabled(true)
            assertTrue(shadowOf(manager).allNotifications.isEmpty())
            RestoreOperationJournal(app.filesDir).begin()
            assertEquals(SafetyDeferredMarkOutcome.CREATED, store.mark(SafetyDeferredReason.UNSAFE_JOURNAL))
            before = requireNotNull(store.noticeCandidate())
            assertFalse(before.requested)
        }
        fun requested(): Boolean = marker.isFile &&
            marker.readText().lineSequence().first().endsWith("|NOTICE_REQUESTED")
        fun assertPendingNoReplay() {
            assertTrue(requested())
            assertEquals(before.copy(requested = true), store.noticeCandidate())
            val pinned = marker.readBytes()
            assertEquals(SafetyRecoveryStatus.PENDING, store.status())
            assertTrue(shadowOf(manager).allNotifications.isEmpty())
            assertEquals(SafetyRecoveryNoticeOutcome.COALESCED, SafetyDeferredRecoveryNotice(context).request())
            assertTrue(shadowOf(manager).allNotifications.isEmpty())
            assertArrayEquals(pinned, marker.readBytes())
            assertEquals(setOf(marker.name), root.list()!!.toSet())
        }
    }
}
