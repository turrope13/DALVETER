package ru.dikora.app.data.safety

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import java.io.File
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.dikora.app.data.backup.*

/** Actual owned filesystem/journal drift at the independent context-root observations. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = SafetyDeferredCurrentPlanResolutionFaultTest.CountingApplication::class)
class SafetyRecoveryProjectionDriftTest {
    @Test fun absentMarkerRootChangesDuringObservationCannotReturnNeutral() {
        Fixture().use { f ->
            val alternate = f.alternate()
            val rootKey = requireNotNull(restoreAttributes(f.app.noBackupFilesDir.toPath()).fileKey())
            val alternateKey = requireNotNull(restoreAttributes(alternate.toPath()).fileKey())
            assertNotEquals(rootKey, alternateKey)
            val hits = AtomicInteger()
            val calls = AtomicInteger()
            val before = f.evidence()
            val actual = f.observe(root = {
                val n = calls.incrementAndGet()
                if (n == 1) assertFalse(f.root.exists())
                if (n == 2) {
                    assertFalse(f.root.exists())
                    assertFalse(File(alternate, f.root.name).exists())
                    hits.incrementAndGet()
                }
                if (n >= 2) alternate else f.app.noBackupFilesDir
            })
            assertEquals(before, f.evidence())
            assertTrue(alternate.listFiles()!!.isEmpty())
            f.assertDrift("rootIdentity", hits.get(), calls.get(), actual, exactAmbiguous = true)
        }
    }

    @Test fun actualJournalChangesBetweenObservationsCannotReturnNeutral() {
        Fixture().use { f ->
            val old = abortInterruptedPreparationAfterSyntheticBegin(f.journal)
            val originalBytes = f.journalFile.readBytes()
            val hits = AtomicInteger()
            val calls = AtomicInteger()
            var induced: RestoreOperationJournal.Record? = null
            var inducedBytes: ByteArray? = null
            val actual = f.observe(files = {
                val n = calls.incrementAndGet()
                if (n == 1) assertEquals(old, f.journal.readForRecovery())
                if (n == 2) {
                    assertEquals(old, f.journal.readForRecovery())
                    induced = f.journal.begin()
                    inducedBytes = f.journalFile.readBytes()
                    hits.incrementAndGet()
                }
                f.app.filesDir
            })
            if (hits.get() == 0) {
                assertEquals(old, f.journal.readForRecovery())
                assertArrayEquals(originalBytes, f.journalFile.readBytes())
            } else {
                val newer = requireNotNull(induced)
                assertNotEquals(old.id, newer.id)
                assertEquals(RestoreJournalPhase.PREPARING, newer.state)
                assertEquals(newer, f.journal.readForRecovery())
                assertArrayEquals(requireNotNull(inducedBytes), f.journalFile.readBytes())
            }
            assertFalse(f.root.exists())
            f.assertDrift("journalRecord", hits.get(), calls.get(), actual, exactAmbiguous = false)
        }
    }

    @Test fun actualMarkerAppearsBetweenAbsenceReadsCannotReturnNeutral() {
        Fixture().use { f ->
            // Prepare a genuine pending marker through the actual store in an independently
            // owned synthetic root under an actual exclusive lease. No fabricated record.
            val alternate = f.alternate()
            val stagedRoot = File(alternate, f.root.name)
            val stagedContext = object : ContextWrapper(f.app) {
                override fun getApplicationContext(): Context = this
                override fun getNoBackupFilesDir(): File = alternate
            }
            val stagedStore = SafetyDeferredMarkerStore(stagedContext)
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { lease ->
                assertTrue(lease.isHeld())
                assertEquals(SafetyDeferredMarkOutcome.CREATED,
                    stagedStore.mark(SafetyDeferredReason.NORMAL_ADMISSION_UNAVAILABLE))
            }
            val generation = requireNotNull(stagedStore.noticeCandidate()).generation
            val stagedMarker = File(stagedRoot, f.marker.name)
            val exactBytes = stagedMarker.readBytes()
            assertFalse(f.root.exists()); assertNull(f.journal.readForRecovery())
            val hits = AtomicInteger()
            val calls = AtomicInteger()
            val actual = f.observe(root = {
                val n = calls.incrementAndGet()
                if (n == 1) assertFalse(f.root.exists())
                if (n == 2) {
                    assertFalse(f.root.exists())
                    assertArrayEquals(exactBytes, stagedMarker.readBytes())
                    // Test-owned external raw move, not an app projection write or restore.
                    Files.move(stagedRoot.toPath(), f.root.toPath())
                    hits.incrementAndGet()
                }
                f.app.noBackupFilesDir
            })
            assertNull(f.journal.readForRecovery())
            if (hits.get() == 0) {
                assertFalse(f.root.exists())
                assertArrayEquals(exactBytes, stagedMarker.readBytes())
                assertEquals(generation, requireNotNull(stagedStore.noticeCandidate()).generation)
            } else {
                assertTrue(alternate.listFiles()!!.isEmpty())
                assertArrayEquals(exactBytes, f.marker.readBytes())
                assertEquals(generation, requireNotNull(SafetyDeferredMarkerStore(f.app).noticeCandidate()).generation)
                assertEquals(setOf(f.marker.name), f.root.list()!!.toSet())
            }
            f.assertDrift("markerAppeared", hits.get(), calls.get(), actual, exactAmbiguous = false)
        }
    }

    // Only the test fixture transitions its synthetic journal; no production API changes.
    private fun abortInterruptedPreparationAfterSyntheticBegin(journal: RestoreOperationJournal): RestoreOperationJournal.Record {
        journal.begin()
        return RestoreStartupPolicy.abortInterruptedPreparation(journal, RestoreStartupPolicy.inspect(journal)).also {
            assertEquals(RestoreJournalPhase.ABORTED, it.state); assertEquals(it, journal.readForRecovery())
        }
    }

    private class Fixture : AutoCloseable {
        val app = RuntimeEnvironment.getApplication() as SafetyDeferredCurrentPlanResolutionFaultTest.CountingApplication
        val journal = RestoreOperationJournal(app.filesDir)
        val journalFile = File(app.filesDir, "restore-operation.state")
        val root = File(app.noBackupFilesDir, "safety-deferred-v1")
        val marker = File(root, "safety-deferred.state")
        private val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
        private val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        private val sentinelTag = "synthetic-projection-drift-unrelated"
        private val sentinelAction = "ru.dikora.app.SYNTHETIC_PROJECTION_DRIFT_UNRELATED"
        init {
            assertFalse(root.exists()); assertFalse(journalFile.exists())
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(notifications).setNotificationsEnabled(true)
            notifications.createNotificationChannel(NotificationChannel(SafetyReminderScheduler.CHANNEL_ID,
                "Synthetic normal channel", NotificationManager.IMPORTANCE_DEFAULT))
            val unrelated = PendingIntent.getBroadcast(app, 46, Intent(sentinelAction).setPackage(app.packageName), PendingIntent.FLAG_IMMUTABLE)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 9_000_000L, unrelated)
            notifications.notify(sentinelTag, 0, Notification.Builder(app, SafetyReminderScheduler.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Synthetic unrelated").build())
            assertNotNull(shadowOf(notifications).getNotification(sentinelTag, 0))
            assertEquals(1, shadowOf(alarms).scheduledAlarms.size)
        }
        fun alternate(): File = File(app.noBackupFilesDir.parentFile, "synthetic-projection-drift-${UUID.randomUUID()}").also {
            assertTrue(it.mkdir())
        }
        fun evidence() = (root.exists() to
            (if (root.exists()) root.listFiles()!!.associate { it.name to it.readBytes().toList() } else emptyMap())) to
            app.filesDir.listFiles()!!.filter { it.name.startsWith("restore-operation.state") }
                .associate { it.name to it.readBytes().toList() }

        private fun alarmEvidence() = shadowOf(alarms).scheduledAlarms.map {
            val intent = shadowOf(requireNotNull(it.operation)).savedIntent
            listOf(intent.action, intent.dataString, it.triggerAtTime.toString())
        }

        fun observe(
            root: () -> File = { app.noBackupFilesDir },
            files: () -> File = { app.filesDir }
        ): SafetyRecoveryProjectionState {
            val oldRaw = app.ownedRaw()
            val oldAlarms = alarmEvidence()
            val oldNotices = shadowOf(notifications).allNotifications.toList()
            val lease = LocalRestoreWriteBarrier.instance.state()
            val prefs = AtomicInteger(); val services = AtomicInteger()
            app.safetyOpens.set(0); app.safetyReads.set(0); app.safetyEdits.set(0)
            val wrapped = object : ContextWrapper(app) {
                override fun getApplicationContext(): Context = this
                override fun getNoBackupFilesDir(): File = root()
                override fun getFilesDir(): File = files()
                override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                    prefs.incrementAndGet(); return super.getSharedPreferences(name, mode)
                }
                override fun getSystemService(name: String): Any? {
                    services.incrementAndGet(); return super.getSystemService(name)
                }
            }
            val actual = SafetyRecoveryProjection(wrapped).observe()
            assertEquals(0, prefs.get()); assertEquals(0, services.get())
            assertEquals(0, app.safetyOpens.get()); assertEquals(0, app.safetyReads.get()); assertEquals(0, app.safetyEdits.get())
            assertEquals(oldRaw, app.ownedRaw()); assertEquals(oldAlarms, alarmEvidence())
            val notices = shadowOf(notifications).allNotifications
            assertEquals(oldNotices.size, notices.size); assertTrue(oldNotices.all { before -> notices.any { it === before } })
            assertEquals(lease, LocalRestoreWriteBarrier.instance.state())
            return actual
        }
        fun assertDrift(case: String, hits: Int, calls: Int, actual: SafetyRecoveryProjectionState, exactAmbiguous: Boolean) {
            assertTrue(hits in 0..1)
            println("SAFETY_PHASE4D2_DRIFT_OBSERVED $case hook=${hits==1} rootCalls=$calls actual=$actual zeroPrefs=true zeroServices=true zeroPlanAccess=true effectsUnchanged=true evidenceOnlyFixture=true")
            assertEquals("SAFETY_PHASE4D2_HOOK_UNAVAILABLE $case", 1, hits)
            assertTrue(calls >= 2)
            if (exactAmbiguous) assertEquals(SafetyRecoveryProjectionState.AMBIGUOUS, actual)
            else assertTrue(actual == SafetyRecoveryProjectionState.AMBIGUOUS || actual == SafetyRecoveryProjectionState.PENDING)
        }
        override fun close() {
            assertEquals(0, LocalRestoreWriteBarrier.instance.state().writers)
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
        }
    }
}
