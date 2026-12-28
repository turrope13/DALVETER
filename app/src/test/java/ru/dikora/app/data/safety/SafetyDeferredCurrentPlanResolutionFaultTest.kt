package ru.dikora.app.data.safety

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Looper
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowBroadcastPendingResult
import ru.dikora.app.data.backup.*

/** Only owned synthetic files, actual receiver/current worker paths and Android shadows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = SafetyDeferredCurrentPlanResolutionFaultTest.CountingApplication::class)
class SafetyDeferredCurrentPlanResolutionFaultTest {
    class CountingApplication : Application() {
        private val prefix = "phase4c2_synthetic_${UUID.randomUUID()}_"
        val safetyOpens = AtomicInteger()
        val safetyReads = AtomicInteger()
        val safetyEdits = AtomicInteger()
        val fixtureWriterEdits = AtomicInteger()
        val receiverOpens = AtomicInteger()
        val receiverReads = AtomicInteger()
        val receiverThread = AtomicReference<Thread>()
        @Volatile var onRead: ((Int) -> Unit)? = null
        @Volatile var onFilesRoot: (() -> Unit)? = null
        override fun getFilesDir(): File = super.getFilesDir().also { onFilesRoot?.invoke() }
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            if (name != SharedPreferencesSafetyStorage.PREFERENCES_NAME) return super.getSharedPreferences(name, mode)
            safetyOpens.incrementAndGet()
            if (receiverThread.get() === Thread.currentThread()) receiverOpens.incrementAndGet()
            val actual = super.getSharedPreferences(prefix + name, mode)
            return object : SharedPreferences by actual {
                override fun getString(key: String?, defValue: String?): String? {
                    val raw = actual.getString(key, defValue)
                    val read = safetyReads.incrementAndGet()
                    if (receiverThread.get() === Thread.currentThread()) receiverReads.incrementAndGet()
                    onRead?.invoke(read)
                    return raw
                }
                override fun edit(): SharedPreferences.Editor {
                    if (Thread.currentThread().name == "synthetic-resolution-competing-writer")
                        fixtureWriterEdits.incrementAndGet() else safetyEdits.incrementAndGet()
                    return actual.edit()
                }
            }
        }
        private fun owned() = super.getSharedPreferences(prefix + SharedPreferencesSafetyStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        fun ownedRaw(): String? = owned().getString("safety_v1", null)
        fun setOwnedRaw(raw: String) { assertTrue(owned().edit().putString("safety_v1", raw).commit()) }
    }

    @Test fun genericCancellationServiceFailureAfterActualCurrentRequestsLeavesPending() {
        Fixture().use { f ->
            val hit = AtomicBoolean()
            val wrapped = object : ContextWrapper(f.app) {
                override fun getApplicationContext(): Context = this
                override fun getSystemService(name: String): Any? {
                    if (name == Context.NOTIFICATION_SERVICE && f.hasExactPair() &&
                        Thread.currentThread().stackTrace.any { it.methodName == "cancelGenericRecoveryNotice" }) {
                        hit.set(true); return null
                    }
                    return super.getSystemService(name)
                }
            }
            val actual = f.attempt(wrapped)
            assertEquals(SafetyCurrentResolutionOutcome.UNRESOLVED, actual)
            f.assertOriginalMarkerJournalAndRaw()
            assertSame(f.genericBefore, f.generic())
            f.assertMissingHookOrActualPair(hit.get())
            println("SAFETY_PHASE4C2_FAULT_OBSERVED genericCancel hook=${hit.get()} reads=${f.app.safetyReads.get()} pending=true")
            assertTrue("SAFETY_PHASE4C2_HOOK_UNAVAILABLE genericCancel", hit.get())
        }
    }

    @Test fun prepublicationConflictingStageAfterActualRequestsCannotOverwritePendingOrRepairEvidence() {
        Fixture().use { f ->
            val hit = AtomicBoolean()
            val conflict = "synthetic-foreign-resolution-stage".toByteArray()
            val wrapped = f.rootHook {
                if (f.hasExactPair() && hit.compareAndSet(false, true)) {
                    assertTrue(f.stage.createNewFile()); f.stage.writeBytes(conflict)
                }
                f.app.noBackupFilesDir
            }
            val actual = f.attempt(wrapped)
            assertNotEquals(SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED, actual)
            f.assertOriginalMarkerJournalAndRaw()
            f.assertMissingHookOrActualPair(hit.get())
            println("SAFETY_PHASE4C2_FAULT_OBSERVED stageConflict hook=${hit.get()} reads=${f.app.safetyReads.get()} pending=true")
            assertTrue("SAFETY_PHASE4C2_HOOK_UNAVAILABLE stageConflict", hit.get())
            assertArrayEquals(conflict, f.stage.readBytes())
            assertNotEquals(SafetyRecoveryStatus.CLEAR, f.store.status())
        }
    }

    @Test fun prepublicationRootDriftAfterCompleteStagePreservesOriginalPendingAndStage() {
        Fixture().use { f ->
            val hit = AtomicBoolean()
            val alternate = f.alternateRoot()
            val wrapped = f.rootHook {
                if (f.stage.isFile && f.stage.length() > 0) {
                    f.assertCanonicalResolved(f.stage.readBytes())
                    hit.set(true)
                }
                if (hit.get()) alternate else f.app.noBackupFilesDir
            }
            val actual = f.attempt(wrapped)
            assertNotEquals(SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED, actual)
            f.assertOriginalMarkerJournalAndRaw()
            f.assertMissingHookOrActualPair(hit.get())
            println("SAFETY_PHASE4C2_FAULT_OBSERVED stageRootDrift hook=${hit.get()} reads=${f.app.safetyReads.get()} pending=true")
            assertTrue("SAFETY_PHASE4C2_HOOK_UNAVAILABLE stageRootDrift", hit.get())
            f.assertCanonicalResolved(f.stage.readBytes())
            assertTrue(alternate.listFiles()!!.isEmpty())
            assertNotEquals(SafetyRecoveryStatus.CLEAR, f.store.status())
        }
    }

    @Test fun actualTerminalDriftAfterCurrentRequestsCannotPublishResolved() {
        Fixture().use { f ->
            val hit = AtomicBoolean()
            var induced: RestoreOperationJournal.Record? = null
            var inducedBytes: ByteArray? = null
            val wrapped = f.rootHook {
                if (f.hasExactPair() && hit.compareAndSet(false, true)) {
                    assertEquals(f.terminal, f.journal.readForRecovery())
                    induced = f.journal.begin()
                    inducedBytes = f.journalFile.readBytes()
                }
                f.app.noBackupFilesDir
            }
            val actual = f.attempt(wrapped)
            assertNotEquals(SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED, actual)
            f.assertOriginalMarkerAndRaw()
            f.assertMissingHookOrActualPair(hit.get())
            if (!hit.get()) f.assertOriginalJournal()
            println("SAFETY_PHASE4C2_FAULT_OBSERVED terminalDrift hook=${hit.get()} reads=${f.app.safetyReads.get()} pending=true")
            assertTrue("SAFETY_PHASE4C2_HOOK_UNAVAILABLE terminalDrift", hit.get())
            assertEquals(RestoreJournalPhase.PREPARING, requireNotNull(induced).state)
            assertEquals(induced, f.journal.readForRecovery())
            assertArrayEquals(requireNotNull(inducedBytes), f.journalFile.readBytes())
        }
    }

    @Test fun actualMarkerCorruptionAfterCurrentRequestsCannotPublishResolvedOrRepair() {
        Fixture().use { f ->
            val hit = AtomicBoolean()
            val corrupt = "synthetic-postrequest-marker-corruption".toByteArray()
            val wrapped = f.rootHook {
                if (f.hasExactPair() && hit.compareAndSet(false, true)) f.marker.writeBytes(corrupt)
                f.app.noBackupFilesDir
            }
            val actual = f.attempt(wrapped)
            assertNotEquals(SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED, actual)
            f.assertOriginalJournalAndRaw()
            f.assertMissingHookOrActualPair(hit.get())
            if (!hit.get()) f.assertOriginalMarker()
            println("SAFETY_PHASE4C2_FAULT_OBSERVED markerDrift hook=${hit.get()} reads=${f.app.safetyReads.get()} unresolved=true")
            assertTrue("SAFETY_PHASE4C2_HOOK_UNAVAILABLE markerDrift", hit.get())
            assertArrayEquals(corrupt, f.marker.readBytes())
            assertNotEquals(SafetyRecoveryStatus.CLEAR, f.store.status())
        }
    }

    @Test fun actualCurrentRawDriftAfterRequestsCannotPublishResolved() {
        Fixture().use { f ->
            val hit = AtomicBoolean()
            val changed = JSONObject(f.rawBefore).apply {
                getJSONArray("plans").getJSONObject(0).put("notes", "Synthetic raw postrequest drift")
            }.toString()
            f.app.onRead = {
                if (f.hasExactPair() && hit.compareAndSet(false, true)) f.app.setOwnedRaw(changed)
            }
            val actual = try { f.attempt() } finally { f.app.onRead = null }
            assertNotEquals(SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED, actual)
            f.assertOriginalMarker(); f.assertOriginalJournal()
            f.assertMissingHookOrActualPair(hit.get())
            if (!hit.get()) assertEquals(f.rawBefore, f.app.ownedRaw())
            println("SAFETY_PHASE4C2_FAULT_OBSERVED rawDrift hook=${hit.get()} reads=${f.app.safetyReads.get()} pending=true")
            assertTrue("SAFETY_PHASE4C2_HOOK_UNAVAILABLE rawDrift", hit.get())
            assertEquals(changed, f.app.ownedRaw())
        }
    }

    @Test fun activePermissionRevocationAfterActualRequestsCannotPublishResolved() {
        Fixture().use { f ->
            val hit = AtomicBoolean()
            val wrapped = f.rootHook {
                if (f.hasExactPair() && hit.compareAndSet(false, true))
                    shadowOf(f.app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
                f.app.noBackupFilesDir
            }
            val actual = f.attempt(wrapped)
            assertNotEquals(SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED, actual)
            f.assertOriginalMarkerJournalAndRaw()
            f.assertMissingHookOrActualPair(hit.get())
            println("SAFETY_PHASE4C2_FAULT_OBSERVED permissionDrift hook=${hit.get()} reads=${f.app.safetyReads.get()} pending=true")
            assertTrue("SAFETY_PHASE4C2_HOOK_UNAVAILABLE permissionDrift", hit.get())
            assertEquals(android.content.pm.PackageManager.PERMISSION_DENIED,
                f.app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS))
        }
    }

    @Test fun postpublicationLostAcknowledgmentIsUnconfirmedButExactStableReopenCanVerifyLogicalRecord() {
        Fixture().use { f ->
            val hit = AtomicBoolean()
            val alternate = f.alternateRoot()
            val wrapped = f.rootHook {
                if (f.isPublished()) {
                    f.assertCanonicalResolved(f.marker.readBytes())
                    hit.set(true)
                }
                if (hit.get()) alternate else f.app.noBackupFilesDir
            }
            val actual = f.attempt(wrapped)
            assertNotEquals(SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED, actual)
            f.assertOriginalJournalAndRaw()
            f.assertMissingHookOrActualPair(hit.get())
            if (!hit.get()) f.assertOriginalMarker()
            println("SAFETY_PHASE4C2_FAULT_OBSERVED lostAck hook=${hit.get()} reads=${f.app.safetyReads.get()} outcome=$actual")
            assertTrue("SAFETY_PHASE4C2_HOOK_UNAVAILABLE lostAck", hit.get())
            assertEquals(SafetyCurrentResolutionOutcome.UNCONFIRMED, actual)
            assertNotEquals(SafetyRecoveryStatus.CLEAR, SafetyDeferredMarkerStore(wrapped).status())
            assertTrue(alternate.listFiles()!!.isEmpty())
            f.assertCanonicalResolved(f.marker.readBytes())
            assertEquals(SafetyRecoveryStatus.CLEAR, SafetyDeferredMarkerStore(f.app).status())
            assertNull(f.generic())
            println("SAFETY_PHASE4C2_LOST_ACK_VERIFIED immediateUnconfirmed=true independentLogicalReopen=true physicalClaim=false")
        }
    }

    @Test fun actualCompetingStorageWriterCannotEnterTransformBeforeSameGenerationResolutionCommit() {
        Fixture().use { f ->
            val reached = CountDownLatch(1)
            val release = CountDownLatch(1)
            val transformEntered = CountDownLatch(1)
            val transformSawResolved = AtomicBoolean()
            f.reset()
            f.app.onRead = { read -> if (read == 1) {
                reached.countDown()
                check(release.await(10, TimeUnit.SECONDS)) { "synthetic current read release timed out" }
            } }
            val task = FutureTask { SafetyDeferredCurrentPlanResolution(f.app).attempt(f.generation) }
            val thread = Thread(task, "synthetic-resolution-worker").apply { isDaemon = true; start() }
            val update = FutureTask {
                SharedPreferencesSafetyStorage(f.app).update { before ->
                    transformSawResolved.set(f.hasExactPair() && SafetyDeferredMarkerStore(f.app).status() == SafetyRecoveryStatus.CLEAR)
                    transformEntered.countDown()
                    before.copy(plans = before.plans.map { it.copy(notes = "Synthetic later edit") })
                }
            }
            val writer = Thread(update, "synthetic-resolution-competing-writer").apply { isDaemon = true }
            var writerStarted = false
            try {
                waitFor(reached, task)
                val read = reached.count == 0L
                if (!read) {
                    assertTrue(task.isDone)
                    assertEquals(SafetyCurrentResolutionOutcome.UNRESOLVED, task.get(5, TimeUnit.SECONDS))
                    f.assertOriginalMarkerJournalAndRaw(); f.assertMissingHookOrActualPair(false)
                }
                println("SAFETY_PHASE4C2_LOCK_OBSERVED actualRead=$read workerEdits=${f.app.safetyEdits.get()}")
                assertTrue("SAFETY_PHASE4C2_HOOK_UNAVAILABLE stableResolutionLock", read)
                writer.start(); writerStarted = true
                repeat(250) {
                    if (LocalRestoreWriteBarrier.instance.state().writers < 2 && !update.isDone && transformEntered.count > 0)
                        transformEntered.await(20, TimeUnit.MILLISECONDS)
                }
                assertTrue(LocalRestoreWriteBarrier.instance.state().writers >= 2)
                assertEquals(1L, transformEntered.count)
                release.countDown()
                assertEquals(SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED, task.get(15, TimeUnit.SECONDS))
                assertTrue(update.get(10, TimeUnit.SECONDS) is SafetyWriteResult.Success)
                assertTrue(transformSawResolved.get())
                assertEquals(0, f.app.safetyEdits.get()); assertEquals(1, f.app.fixtureWriterEdits.get())
                f.assertCanonicalResolved(f.marker.readBytes()); f.assertOriginalJournal()
                assertNotEquals(f.rawBefore, f.app.ownedRaw())
                println("SAFETY_PHASE4C2_LOCK_VERIFIED competingWriterWaited=true resolvedBeforeTransform=true laterEdit=true")
            } finally {
                release.countDown(); f.app.onRead = null
                task.cancel(true); thread.join(5000)
                if (writerStarted) { update.cancel(true); writer.join(5000) }
            }
            assertFalse(thread.isAlive); assertFalse(writer.isAlive)
        }
    }

    @Test fun actualInFlightGenericRequestSerializesBeforeResolutionAndCannotReplayAfterIt() {
        Fixture(generic = false).use { f ->
            val posting = CountDownLatch(1)
            val allowPost = CountDownLatch(1)
            val noticeTask = FutureTask {
                SafetyDeferredRecoveryNotice(f.app) { manager, notification ->
                    posting.countDown()
                    check(allowPost.await(10, TimeUnit.SECONDS))
                    manager.notify(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID, notification)
                }.request()
            }
            val noticeThread = Thread(noticeTask, "synthetic-resolution-notice").apply { isDaemon = true; start() }
            val resolveTask = FutureTask { SafetyDeferredCurrentPlanResolution(f.app).attempt(f.generation) }
            val resolveThread = Thread(resolveTask, "synthetic-resolution-worker").apply { isDaemon = true }
            var started = false
            try {
                assertTrue(posting.await(5, TimeUnit.SECONDS))
                val pending = requireNotNull(f.store.noticeCandidate())
                assertEquals(f.generation, pending.generation); assertTrue(pending.requested)
                assertNull(f.generic())
                f.reset()
                resolveThread.start(); started = true
                repeat(250) {
                    if (LocalRestoreWriteBarrier.instance.state().writers < 1 && !resolveTask.isDone)
                        Thread.sleep(20)
                }
                val waited = !resolveTask.isDone && LocalRestoreWriteBarrier.instance.state().writers >= 1
                assertEquals(0, f.app.safetyOpens.get()); assertEquals(0, f.app.safetyReads.get())
                println("SAFETY_PHASE4C2_NOTICE_RACE_OBSERVED waited=$waited actualClaim=true noPlanReadWhileNotice=true")
                assertTrue("SAFETY_PHASE4C2_HOOK_UNAVAILABLE noticeSerial", waited)
                allowPost.countDown()
                assertEquals(SafetyRecoveryNoticeOutcome.REQUESTED, noticeTask.get(10, TimeUnit.SECONDS))
                assertEquals(SafetyCurrentResolutionOutcome.RESOLUTION_CONFIRMED, resolveTask.get(15, TimeUnit.SECONDS))
                assertNull(f.generic())
                f.assertCanonicalResolved(f.marker.readBytes(), requested = true)
                assertEquals(SafetyRecoveryStatus.CLEAR, f.store.status())
                println("SAFETY_PHASE4C2_NOTICE_RACE_VERIFIED actualNoticeThenResolution=true noLateReplay=true")
            } finally {
                allowPost.countDown()
                try { noticeTask.get(10, TimeUnit.SECONDS) } finally { noticeTask.cancel(true); noticeThread.join(5000) }
                if (started) { resolveTask.cancel(true); resolveThread.join(5000) }
            }
            assertFalse(noticeThread.isAlive); assertFalse(resolveThread.isAlive)
        }
    }

    @Test fun actualNewUnsafeReceiverAfterPublicationWaitsSerialAndOldAttemptCannotCancelFreshGeneration() {
        Fixture().use { f ->
            val published = CountDownLatch(1)
            val release = CountDownLatch(1)
            val reachedRoot = CountDownLatch(1)
            val testThread = Thread.currentThread()
            val once = AtomicBoolean()
            val wrapped = f.rootHook {
                if (f.isPublished() && once.compareAndSet(false, true)) {
                    f.assertCanonicalResolved(f.marker.readBytes())
                    published.countDown()
                    check(release.await(10, TimeUnit.SECONDS)) { "synthetic postpublication release timed out" }
                }
                f.app.noBackupFilesDir
            }
            val task = FutureTask { SafetyDeferredCurrentPlanResolution(wrapped).attempt(f.generation) }
            val thread = Thread(task, "synthetic-resolution-worker").apply { isDaemon = true; start() }
            val receiver = SafetyReminderReceiver()
            var registered = false
            var pending: android.content.BroadcastReceiver.PendingResult? = null
            try {
                waitFor(published, task)
                val hit = published.count == 0L
                if (!hit) {
                    assertTrue(task.isDone)
                    assertEquals(SafetyCurrentResolutionOutcome.UNRESOLVED, task.get(5, TimeUnit.SECONDS))
                    f.assertOriginalMarkerJournalAndRaw(); f.assertMissingHookOrActualPair(false)
                }
                println("SAFETY_PHASE4C2_RECEIVER_RACE_OBSERVED publishedHook=$hit")
                assertTrue("SAFETY_PHASE4C2_HOOK_UNAVAILABLE receiverSerial", hit)
                val newer = f.journal.begin() // controlled test-owned raw transition after old publication.
                assertEquals(RestoreJournalPhase.PREPARING, newer.state)
                f.app.onFilesRoot = {
                    val current = Thread.currentThread()
                    if (current !== testThread && current !== thread && LocalRestoreWriteBarrier.instance.state().writers >= 2) {
                        f.app.receiverThread.compareAndSet(null, current)
                        reachedRoot.countDown()
                    }
                }
                val action = "ru.dikora.app.SAFETY_REMINDER"
                f.app.registerReceiver(receiver, IntentFilter(action), Context.RECEIVER_NOT_EXPORTED)
                registered = true
                f.app.sendBroadcast(Intent(action).setPackage(f.app.packageName)
                    .putExtra(SafetyReminderScheduler.EXTRA_PLAN_ID, f.plan.id)
                    .putExtra(SafetyReminderScheduler.EXTRA_KIND, SafetyReminderScheduler.DUE)
                    .putExtra(SafetyReminderScheduler.EXTRA_DEADLINE, requireNotNull(f.plan.returnAt)))
                shadowOf(Looper.getMainLooper()).idle()
                val shadow = shadowOf(receiver)
                assertTrue(shadow.wentAsync())
                val actualPending = requireNotNull(shadow.originalPendingResult)
                pending = actualPending
                val future = Shadow.extract<ShadowBroadcastPendingResult>(actualPending).future
                assertTrue(reachedRoot.await(5, TimeUnit.SECONDS))
                repeat(250) {
                    if (LocalRestoreWriteBarrier.instance.state().writers > 1 && !future.isDone) Thread.sleep(20)
                }
                assertEquals(1, LocalRestoreWriteBarrier.instance.state().writers)
                assertFalse(future.isDone)
                assertEquals(0, f.app.receiverOpens.get()); assertEquals(0, f.app.receiverReads.get())
                release.countDown()
                assertEquals(SafetyCurrentResolutionOutcome.UNCONFIRMED, task.get(15, TimeUnit.SECONDS))
                assertSame(actualPending, future.get(10, TimeUnit.SECONDS))
                val fresh = requireNotNull(f.store.noticeCandidate())
                assertNotEquals(f.generation, fresh.generation)
                assertTrue(fresh.requested); assertNotNull(f.generic())
                assertEquals(SafetyRecoveryStatus.PENDING, f.store.status())
                assertEquals(0, f.app.receiverOpens.get()); assertEquals(0, f.app.receiverReads.get())
                assertEquals(2, shadowOf(f.notifications).allNotifications.size)
                println("SAFETY_PHASE4C2_RECEIVER_RACE_VERIFIED actualReceiverWaited=true oldUnconfirmed=true freshGeneration=true freshGenericPreserved=true")
            } finally {
                release.countDown(); f.app.onFilesRoot = null
                try { pending?.let { Shadow.extract<ShadowBroadcastPendingResult>(it).future.get(10, TimeUnit.SECONDS) } }
                finally {
                    if (registered) f.app.unregisterReceiver(receiver)
                    task.cancel(true); thread.join(5000)
                }
            }
            assertFalse(thread.isAlive)
        }
    }

    private fun waitFor(reached: CountDownLatch, task: FutureTask<*>) {
        repeat(250) { if (reached.count > 0 && !task.isDone) reached.await(20, TimeUnit.MILLISECONDS) }
    }

    private class Fixture(generic: Boolean = true) : AutoCloseable {
        val app = RuntimeEnvironment.getApplication() as CountingApplication
        val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
        val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
        val journal = RestoreOperationJournal(app.filesDir)
        val journalFile = File(app.filesDir, "restore-operation.state")
        private val root = File(app.noBackupFilesDir, "safety-deferred-v1")
        val marker = File(root, "safety-deferred.state")
        val stage = File(root, "safety-deferred.resolution-pending")
        val store = SafetyDeferredMarkerStore(app)
        val generation: UUID
        val terminal: RestoreOperationJournal.Record
        val plan = SafetyPlan(id = "synthetic-resolution-fault-${UUID.randomUUID()}",
            title = "Synthetic current plan", type = SafetyTripType.HIKE, returnAt = System.currentTimeMillis() + 3_600_000L)
        val rawBefore: String
        private val markerBefore: ByteArray
        private val journalBefore: ByteArray
        val genericBefore: Notification?
        private val sentinelTag = "synthetic-resolution-fault-unrelated"
        private val sentinelAction = "ru.dikora.app.SYNTHETIC_RESOLUTION_FAULT_UNRELATED"
        init {
            assertFalse(root.exists()); assertFalse(journalFile.exists())
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(notifications).setNotificationsEnabled(true)
            notifications.createNotificationChannel(NotificationChannel(SafetyReminderScheduler.CHANNEL_ID,
                "Synthetic normal channel", NotificationManager.IMPORTANCE_DEFAULT))
            val unrelated = PendingIntent.getBroadcast(app, 44, Intent(sentinelAction).setPackage(app.packageName), PendingIntent.FLAG_IMMUTABLE)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 9_000_000L, unrelated)
            notifications.notify(sentinelTag, 0, Notification.Builder(app, SafetyReminderScheduler.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Synthetic unrelated").build())
            assertTrue(SharedPreferencesSafetyStorage(app).update { it.copy(plans = listOf(plan)) } is SafetyWriteResult.Success)
            rawBefore = requireNotNull(app.ownedRaw())
            journal.begin()
            assertEquals(SafetyDeferredMarkOutcome.CREATED, store.mark(SafetyDeferredReason.UNSAFE_JOURNAL))
            terminal = RestoreStartupPolicy.abortInterruptedPreparation(journal, RestoreStartupPolicy.inspect(journal))
            assertEquals(terminal, journal.readForRecovery())
            if (generic) assertEquals(SafetyRecoveryNoticeOutcome.REQUESTED, SafetyDeferredRecoveryNotice(app).request())
            generation = requireNotNull(store.noticeCandidate()).generation
            markerBefore = marker.readBytes(); journalBefore = journalFile.readBytes()
            genericBefore = this.generic()
            assertEquals(SafetyRecoveryStatus.PENDING, store.status())
            reset()
        }
        fun reset() { app.safetyOpens.set(0); app.safetyReads.set(0); app.safetyEdits.set(0); app.fixtureWriterEdits.set(0) }
        fun generic() = shadowOf(notifications).getNotification(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID)
        fun rootHook(hook: () -> File): Context = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = hook()
        }
        fun alternateRoot() = File(app.noBackupFilesDir.parentFile, "synthetic-resolution-alternate-${UUID.randomUUID()}").also {
            assertTrue(it.mkdir())
        }
        data class AlarmObserved(val action: String?, val id: String?, val kind: String?, val deadline: Long, val at: Long)
        fun alarmSnapshot(): List<AlarmObserved> = shadowOf(alarms).scheduledAlarms.map { alarm ->
            val saved = shadowOf(requireNotNull(alarm.operation)).savedIntent
            AlarmObserved(saved.action, saved.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID),
                saved.getStringExtra(SafetyReminderScheduler.EXTRA_KIND),
                saved.getLongExtra(SafetyReminderScheduler.EXTRA_DEADLINE, 0L), alarm.triggerAtTime)
        }.sortedWith(compareBy({ it.action.orEmpty() }, { it.id.orEmpty() }, { it.kind.orEmpty() }, { it.deadline }, { it.at }))
        fun hasExactPair(): Boolean {
            val deadline = requireNotNull(plan.returnAt)
            val actual = alarmSnapshot().filter { it.id == plan.id }
            return actual.size == 2 && actual.all { it.deadline == deadline } &&
                actual.associate { it.kind to it.at } == mapOf(SafetyReminderScheduler.WARNING to deadline - 30 * 60 * 1000L,
                    SafetyReminderScheduler.DUE to deadline)
        }
        fun isPublished(): Boolean = marker.isFile && marker.readText().startsWith("2|RESOLVED|") && !stage.exists()
        fun assertCanonicalResolved(bytes: ByteArray, requested: Boolean = true) {
            val notice = if (requested) "NOTICE_REQUESTED" else "NOTICE_NOT_REQUESTED"
            val body = "2|RESOLVED|$generation|UNSAFE_JOURNAL|$notice|${terminal.id}|${terminal.state.name}\n"
            val hash = MessageDigest.getInstance("SHA-256").digest(body.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
            assertTrue(bytes.size in 1..512)
            assertArrayEquals((body + "sha256|$hash\n").toByteArray(Charsets.UTF_8), bytes)
        }
        fun attempt(context: Context = app): SafetyCurrentResolutionOutcome {
            val sentinelAlarm = alarmSnapshot().single { it.action == sentinelAction }
            val unrelated = shadowOf(notifications).getNotification(sentinelTag, 0)
            reset()
            val outcome = SafetyDeferredCurrentPlanResolution(context).attempt(generation)
            assertEquals(sentinelAlarm, alarmSnapshot().single { it.action == sentinelAction })
            assertSame(unrelated, shadowOf(notifications).getNotification(sentinelTag, 0))
            assertEquals(0, app.safetyEdits.get())
            assertEquals(0, LocalRestoreWriteBarrier.instance.state().writers)
            return outcome
        }
        fun assertMissingHookOrActualPair(hit: Boolean) {
            if (hit) assertTrue(hasExactPair())
            else {
                assertFalse(hasExactPair()); assertEquals(1, alarmSnapshot().size)
                assertSame(genericBefore, generic())
                assertEquals(0, app.safetyOpens.get()); assertEquals(0, app.safetyReads.get())
            }
        }
        fun assertOriginalMarker() { assertArrayEquals(markerBefore, marker.readBytes()) }
        fun assertOriginalJournal() { assertArrayEquals(journalBefore, journalFile.readBytes()) }
        fun assertOriginalMarkerAndRaw() { assertOriginalMarker(); assertEquals(rawBefore, app.ownedRaw()) }
        fun assertOriginalJournalAndRaw() { assertOriginalJournal(); assertEquals(rawBefore, app.ownedRaw()) }
        fun assertOriginalMarkerJournalAndRaw() { assertOriginalMarkerAndRaw(); assertOriginalJournal() }
        override fun close() {
            app.onRead = null; app.onFilesRoot = null
            assertEquals(0, app.safetyEdits.get())
            assertEquals(0, LocalRestoreWriteBarrier.instance.state().writers)
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
        }
    }
}
