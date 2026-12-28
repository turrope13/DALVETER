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
import java.security.MessageDigest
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

/** Actual owned Phase4C storage/shadow fixtures; holder receives no caller-supplied generation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = SafetyDeferredCurrentPlanResolutionFaultTest.CountingApplication::class)
class SafetyRecoveryProducerCorrelationTest {
    private val pending = SafetyRecoveryProjectionState.PENDING
    private val ambiguous = SafetyRecoveryProjectionState.AMBIGUOUS
    private val neutral = SafetyRecoveryProjectionState.NO_RECORDED_INCIDENT
    private val resolved = SafetyRecoveryProjectionState.RESOLVED_RECORD

    private fun publish(holder: SafetyRecoveryRefreshHolder, capture: Capture) {
        val ticket = requireNotNull(holder.requestRefresh())
        assertNull(holder.complete(ticket, capture.observation))
    }

    @Test fun genuinePendingThenActualSameGenerationResolutionClearsOnlyHolderWarning() {
        Fixture().use { f ->
            val generation = f.pendingTerminal()
            val before = f.capture()
            f.resolve(generation)
            val after = f.capture()
            val holder = SafetyRecoveryRefreshHolder()
            publish(holder, before)
            println("SAFETY_PHASE4E2_OBSERVED sameGen holder=${holder.state()} before=${before.observation.state} after=${after.observation.state} genuineResolved=true noProjectionEffects=true")
            assertEquals("SAFETY_PHASE4E2_PENDING_UNAVAILABLE sameGen", pending, holder.state())
            publish(holder, after)
            assertEquals(resolved, holder.state())
            println("SAFETY_PHASE4E2_EFFECT sameGen actualPendingThenOwnResolved=true noCallerGen=true")
        }
    }

    @Test fun actualNewerPendingRejectsCapturedOlderResolvedUntilItsOwnActualResolution() {
        Fixture().use { f ->
            val older = f.pendingTerminal()
            f.resolve(older)
            val oldResolved = f.capture()
            val newer = f.pendingTerminal()
            assertTrue(older != newer)
            val newPending = f.capture()
            f.resolve(newer)
            val newResolved = f.capture()
            val holder = SafetyRecoveryRefreshHolder()
            publish(holder, newPending)
            println("SAFETY_PHASE4E2_OBSERVED newerGen holder=${holder.state()} oldResolved=${oldResolved.observation.state} newPending=${newPending.observation.state} newResolved=${newResolved.observation.state} genuineDistinct=true genuineResolved=true noProjectionEffects=true")
            assertEquals("SAFETY_PHASE4E2_PENDING_UNAVAILABLE newerGen", pending, holder.state())
            // Even a new refresh ticket may carry an older captured coherent record.
            publish(holder, oldResolved)
            assertEquals(pending, holder.state())
            publish(holder, newResolved)
            assertEquals(resolved, holder.state())
            println("SAFETY_PHASE4E2_EFFECT newerGen actualOlderDenied=true actualOwnResolved=true noCallerGen=true")
        }
    }

    @Test fun actualAbsentObservationCannotClearKnownPendingAndOwnResolutionStillWorks() {
        Fixture().use { f ->
            val generation = f.pendingTerminal()
            val original = f.marker.readBytes()
            val actualPending = f.capture()
            val alternate = f.alternate()
            val absent = f.capture(root = { alternate })
            assertTrue(alternate.listFiles()!!.isEmpty())
            assertArrayEquals(original, f.marker.readBytes())
            f.resolve(generation)
            val actualResolved = f.capture()
            val holder = SafetyRecoveryRefreshHolder()
            publish(holder, actualPending)
            println("SAFETY_PHASE4E2_OBSERVED missingEvidence holder=${holder.state()} before=${actualPending.observation.state} absent=${absent.observation.state} after=${actualResolved.observation.state} genuineResolved=true noProjectionEffects=true")
            assertEquals("SAFETY_PHASE4E2_PENDING_UNAVAILABLE missingEvidence", pending, holder.state())
            assertEquals(neutral, absent.observation.state)
            assertNull(absent.observation.correlation)
            publish(holder, absent)
            assertEquals(ambiguous, holder.state())
            publish(holder, actualResolved)
            assertEquals(resolved, holder.state())
            println("SAFETY_PHASE4E2_EFFECT missingEvidence actualAbsenceNotClear=true actualSameGenResolved=true")
        }
    }

    @Test fun actualUnknownAmbiguityCannotClearWithUncorrelatedResolvedObservation() {
        Fixture().use { f ->
            val generation = f.pendingTerminal()
            f.resolve(generation)
            val actualResolved = f.capture()
            val alternate = f.alternate()
            val empty = File(alternate, f.root.name)
            assertTrue(empty.mkdir()) // Existing empty dedicated root is ambiguous.
            val unknown = f.capture(root = { alternate })
            assertEquals(setOf(empty.name), alternate.list()!!.toSet())
            assertTrue(empty.listFiles()!!.isEmpty())
            assertEquals(ambiguous, unknown.observation.state)
            assertNull(unknown.observation.correlation)
            val holder = SafetyRecoveryRefreshHolder()
            publish(holder, unknown)
            assertEquals(ambiguous, holder.state())
            publish(holder, actualResolved)
            assertEquals(ambiguous, holder.state())
            val fresh = SafetyRecoveryRefreshHolder()
            publish(fresh, actualResolved)
            println("SAFETY_PHASE4E2_OBSERVED unknown holder=${holder.state()} fresh=${fresh.state()} actualResolved=${actualResolved.observation.state} genuineResolved=true noProjectionEffects=true")
            assertEquals("SAFETY_PHASE4E2_FRESH_RESOLVED_UNAVAILABLE", resolved, fresh.state())
            println("SAFETY_PHASE4E2_EFFECT unknown noManufacturedCorrelation=true freshResolvedRecord=true")
        }
    }

    @Test fun actualUnsafeNoMarkerHasNoCorrelationAndCannotAcceptEarlierResolvedRecord() {
        Fixture().use { f ->
            val generation = f.pendingTerminal()
            f.resolve(generation)
            val oldResolved = f.capture()
            val original = f.marker.readBytes()
            val actual = f.journal.begin()
            assertEquals(RestoreJournalPhase.PREPARING, actual.state)
            val alternate = f.alternate()
            val unsafe = f.capture(root = { alternate })
            assertNull(unsafe.observation.correlation)
            assertTrue(alternate.listFiles()!!.isEmpty())
            assertArrayEquals(original, f.marker.readBytes())
            val holder = SafetyRecoveryRefreshHolder()
            publish(holder, unsafe)
            println("SAFETY_PHASE4E2_OBSERVED unsafeNoMarker holder=${holder.state()} unsafe=${unsafe.observation.state} oldResolved=${oldResolved.observation.state} actualUnsafe=true noCorrelation=true noProjectionEffects=true")
            assertEquals("SAFETY_PHASE4E2_PENDING_UNAVAILABLE unsafeNoMarker", pending, holder.state())
            publish(holder, oldResolved)
            assertEquals(pending, holder.state())
            println("SAFETY_PHASE4E2_EFFECT unsafeNoMarker actualUnknownPending=true earlierResolvedDenied=true")
        }
    }

    @Test fun actualProducerUsesExactlyTwoCoherentReadsWithoutExtraEffects() {
        Fixture().use { f ->
            val generation = f.pendingTerminal()
            val before = f.capture()
            f.resolve(generation)
            val after = f.capture()
            println("SAFETY_PHASE4E2_OBSERVED twoReads beforeFiles=${before.filesCalls} beforeRoots=${before.rootCalls} afterFiles=${after.filesCalls} afterRoots=${after.rootCalls} genuineResolved=true noProjectionEffects=true")
            assertEquals("SAFETY_PHASE4E2_COHERENT_READ_UNAVAILABLE", 2, before.filesCalls)
            assertEquals(2, before.rootCalls); assertEquals(2, after.filesCalls); assertEquals(2, after.rootCalls)
            assertEquals(pending, before.observation.state); assertEquals(resolved, after.observation.state)
            assertNotNull(before.observation.correlation)
            assertEquals(before.observation.correlation, after.observation.correlation)
            println("SAFETY_PHASE4E2_EFFECT twoReads actualBothCoherent=true identicalOpaqueCorrelation=true noExtraRead=true")
        }
    }

    @Test fun actualDriftAfterPendingObservationCannotExposeCorrelation() {
        Fixture().use { f ->
            f.pendingTerminal()
            val original = f.marker.readBytes()
            val alternate = f.alternate()
            val actual = f.capture(root = { call -> if (call >= 2) alternate else f.app.noBackupFilesDir })
            assertTrue(alternate.listFiles()!!.isEmpty())
            assertArrayEquals(original, f.marker.readBytes())
            println("SAFETY_PHASE4E2_OBSERVED drift files=${actual.filesCalls} roots=${actual.rootCalls} state=${actual.observation.state} noCorrelation=${actual.observation.correlation==null} genuinePending=true noProjectionEffects=true")
            assertEquals("SAFETY_PHASE4E2_DRIFT_HOOK_UNAVAILABLE", 2, actual.rootCalls)
            assertEquals(2, actual.filesCalls)
            assertEquals(ambiguous, actual.observation.state)
            assertNull(actual.observation.correlation)
            println("SAFETY_PHASE4E2_EFFECT drift actualSecondRootChanged=true firstCorrelationSuppressed=true")
        }
    }

    private data class Capture(val observation: SafetyRecoveryRefreshObservation, val filesCalls: Int, val rootCalls: Int)

    private class Fixture : AutoCloseable {
        val app = RuntimeEnvironment.getApplication() as SafetyDeferredCurrentPlanResolutionFaultTest.CountingApplication
        val journal = RestoreOperationJournal(app.filesDir)
        val root = File(app.noBackupFilesDir, "safety-deferred-v1")
        val marker = File(root, "safety-deferred.state")
        private val store = SafetyDeferredMarkerStore(app)
        private val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
        private val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        private val plan = SafetyPlan(id = "synthetic-producer-${UUID.randomUUID()}",
            title = "Synthetic producer plan", type = SafetyTripType.HIKE,
            returnAt = System.currentTimeMillis() + 3_600_000L)
        private val sentinelTag = "synthetic-producer-unrelated"
        private val sentinelAction = "ru.dikora.app.SYNTHETIC_PRODUCER_UNRELATED"
        init {
            assertFalse(root.exists())
            assertNull(journal.readForRecovery())
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(notifications).setNotificationsEnabled(true)
            notifications.createNotificationChannel(NotificationChannel(SafetyReminderScheduler.CHANNEL_ID,
                "Synthetic normal channel", NotificationManager.IMPORTANCE_DEFAULT))
            val unrelated = PendingIntent.getBroadcast(app, 47, Intent(sentinelAction).setPackage(app.packageName), PendingIntent.FLAG_IMMUTABLE)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 9_000_000L, unrelated)
            notifications.notify(sentinelTag, 0, Notification.Builder(app, SafetyReminderScheduler.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Synthetic unrelated").build())
            assertNotNull(shadowOf(notifications).getNotification(sentinelTag, 0))
            assertTrue(SharedPreferencesSafetyStorage(app).update { it.copy(plans = listOf(plan)) } is SafetyWriteResult.Success)
        }

        fun pendingTerminal(): UUID {
            journal.begin()
            assertEquals(SafetyDeferredMarkOutcome.CREATED, store.mark(SafetyDeferredReason.UNSAFE_JOURNAL))
            val terminal = RestoreStartupPolicy.abortInterruptedPreparation(journal, RestoreStartupPolicy.inspect(journal))
            assertEquals(terminal, journal.readForRecovery())
            assertEquals(SafetyRecoveryNoticeOutcome.REQUESTED, SafetyDeferredRecoveryNotice(app).request())
            assertNotNull(shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID))
            return requireNotNull(store.noticeCandidate()).generation
        }

        fun resolve(generation: UUID) {
            val raw = app.ownedRaw()
            assertEquals(SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED,
                SafetyDeferredCurrentPlanResolution(app).attempt(generation))
            assertEquals(raw, app.ownedRaw())
            assertExactPair()
            assertNull(shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID))
            assertNull(store.noticeCandidate())
            val terminal = requireNotNull(journal.readForRecovery())
            assertTrue(terminal.state.isTerminal)
            val body = "2|RESOLVED|$generation|UNSAFE_JOURNAL|NOTICE_REQUESTED|${terminal.id}|${terminal.state.name}\n"
            val hash = MessageDigest.getInstance("SHA-256").digest(body.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
            assertArrayEquals((body + "sha256|$hash\n").toByteArray(Charsets.UTF_8), marker.readBytes())
            assertEquals(SafetyRecoveryStatus.CLEAR, store.status())
        }

        fun alternate(): File = File(app.noBackupFilesDir.parentFile, "synthetic-producer-alternate-${UUID.randomUUID()}").also {
            assertTrue(it.mkdir())
        }
        private data class AlarmObserved(val action: String?, val id: String?, val kind: String?, val deadline: Long, val at: Long)
        private fun alarmSnapshot(): List<AlarmObserved> = shadowOf(alarms).scheduledAlarms.map { alarm ->
            val saved = shadowOf(requireNotNull(alarm.operation)).savedIntent
            AlarmObserved(saved.action, saved.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID),
                saved.getStringExtra(SafetyReminderScheduler.EXTRA_KIND),
                saved.getLongExtra(SafetyReminderScheduler.EXTRA_DEADLINE, 0L), alarm.triggerAtTime)
        }.sortedWith(compareBy({ it.action.orEmpty() }, { it.id.orEmpty() }, { it.kind.orEmpty() }, { it.deadline }, { it.at }))
        private fun assertExactPair() {
            val deadline = requireNotNull(plan.returnAt)
            val actual = alarmSnapshot().filter { it.id == plan.id }
            assertEquals(2, actual.size); assertTrue(actual.all { it.deadline == deadline })
            assertEquals(mapOf(SafetyReminderScheduler.WARNING to deadline - 30 * 60 * 1000L,
                SafetyReminderScheduler.DUE to deadline), actual.associate { requireNotNull(it.kind) to it.at })
        }
        private fun evidence() = (root.exists() to
            (if (root.exists()) root.listFiles()!!.associate { it.name to it.readBytes().toList() } else emptyMap())) to
            app.filesDir.listFiles()!!.filter { it.name.startsWith("restore-operation.state") }
                .associate { it.name to it.readBytes().toList() }

        fun capture(root: (Int) -> File = { app.noBackupFilesDir }): Capture {
            val oldEvidence = evidence(); val raw = app.ownedRaw()
            val oldAlarms = alarmSnapshot(); val oldNotices = shadowOf(notifications).allNotifications.toList()
            val lease = LocalRestoreWriteBarrier.instance.state()
            val roots = AtomicInteger(); val files = AtomicInteger(); val prefs = AtomicInteger(); val services = AtomicInteger()
            app.safetyOpens.set(0); app.safetyReads.set(0); app.safetyEdits.set(0)
            val wrapper = object : ContextWrapper(app) {
                override fun getApplicationContext(): Context = this
                override fun getNoBackupFilesDir(): File = root(roots.incrementAndGet())
                override fun getFilesDir(): File { files.incrementAndGet(); return app.filesDir }
                override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                    prefs.incrementAndGet(); return super.getSharedPreferences(name, mode)
                }
                override fun getSystemService(name: String): Any? {
                    services.incrementAndGet(); return super.getSystemService(name)
                }
            }
            val observation = SafetyRecoveryProjection(wrapper).observeForHolder()
            assertEquals(0, prefs.get()); assertEquals(0, services.get())
            assertEquals(0, app.safetyOpens.get()); assertEquals(0, app.safetyReads.get()); assertEquals(0, app.safetyEdits.get())
            assertEquals(oldEvidence, evidence()); assertEquals(raw, app.ownedRaw())
            assertEquals(oldAlarms, alarmSnapshot())
            val after = shadowOf(notifications).allNotifications
            assertEquals(oldNotices.size, after.size); assertTrue(oldNotices.all { old -> after.any { it === old } })
            assertEquals(lease, LocalRestoreWriteBarrier.instance.state())
            return Capture(observation, files.get(), roots.get())
        }
        override fun close() {
            assertEquals(0, LocalRestoreWriteBarrier.instance.state().writers)
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
        }
    }
}
