package ru.dikora.app.ui

import android.app.Application
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.backup.*
import ru.dikora.app.data.safety.*
import ru.dikora.app.ui.screens.LocalSafetyRecoveryUi
import ru.dikora.app.ui.screens.SafetyRecoveryReadOnlyHost
import ru.dikora.app.ui.screens.SafetyRecoveryStatusPanel
import ru.dikora.app.ui.screens.SafetyRecoveryUiObservation

/** Actual RESUMED composition host and real coherent producer; no app root acceptance claim. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f,application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SafetyRecoveryHostDeadlineTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun genuinePendingSurvivesDeadlineAndLateNeutralUntilFreshObservation() = exercise(true)
    @Test fun cleanHostWarnsWhileActualReadBlockedAndFreshNeutralReplacesTimeoutOnly() = exercise(false)

    private fun exercise(knownPending:Boolean) {
        val scope=if(knownPending)"pending" else "clean"
        val app=RuntimeEnvironment.getApplication()
        assertTrue(app.javaClass==Application::class.java)
        assertSame(app,compose.activity.applicationContext)
        val sandbox=RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
        val appData=app.dataDir.canonicalFile
        assertTrue(Files.isDirectory(sandbox.toPath(),LinkOption.NOFOLLOW_LINKS) &&
            appData!=sandbox && appData.toPath().startsWith(sandbox.toPath()))
        val files=checkedRestoreRoot(app.filesDir)
        val noBackup=checkedRestoreRoot(app.noBackupFilesDir)
        assertEquals(appData.toPath(),files.parent);assertEquals(appData.toPath(),noBackup.parent)
        requireDisjointRestoreRoots(files,noBackup)
        val root=File(app.noBackupFilesDir,"safety-deferred-v1")
        assertTrue(Files.notExists(root.toPath(),LinkOption.NOFOLLOW_LINKS))
        assertFalse(inspectRestoreJournalPaths(files).anyPresent)
        val alternate=File(app.noBackupFilesDir.parentFile,"synthetic-deadline-alternate-${UUID.randomUUID()}")
        assertTrue(alternate.mkdir())
        val alternatePath=checkedRestoreRoot(alternate)
        assertEquals(appData.toPath(),alternatePath.parent)
        requireDisjointRestoreRoots(files,noBackup,alternatePath)
        assertTrue(alternate.listFiles()!!.isEmpty())

        val journal=RestoreOperationJournal(app.filesDir)
        journal.begin()
        if(knownPending) {
            assertEquals(SafetyDeferredMarkOutcome.CREATED,
                SafetyDeferredMarkerStore(app).mark(SafetyDeferredReason.UNSAFE_JOURNAL))
        }
        val terminal=RestoreStartupPolicy.abortInterruptedPreparation(journal,RestoreStartupPolicy.inspect(journal))
        assertEquals(RestoreJournalPhase.ABORTED,terminal.state)
        assertEquals(terminal,journal.readForRecovery())
        val initial=if(knownPending) SafetyRecoveryProjectionState.PENDING else SafetyRecoveryProjectionState.NO_RECORDED_INCIDENT
        assertEquals(initial,SafetyRecoveryProjection(app).observe())
        val pinned=evidence(app,root)
        val safetyPrefs=app.getSharedPreferences(SharedPreferencesSafetyStorage.PREFERENCES_NAME,Context.MODE_PRIVATE)
        assertTrue(safetyPrefs.all.isEmpty())
        val alarms=requireNotNull(app.getSystemService(AlarmManager::class.java))
        val notifications=requireNotNull(app.getSystemService(NotificationManager::class.java))
        val initialAlarms=shadowOf(alarms).scheduledAlarms.toList()
        val initialNotices=shadowOf(notifications).allNotifications.toList()
        val initialLaunch=shadowOf(app).peekNextStartedActivity()
        assertTrue(initialAlarms.isEmpty());assertTrue(initialNotices.isEmpty())

        val roots=AtomicInteger();val fileCalls=AtomicInteger()
        val prefsCalls=AtomicInteger();val servicesCalls=AtomicInteger()
        val secondHeld=AtomicBoolean(false);val thirdHeld=AtomicBoolean(false)
        val releaseSecond=CountDownLatch(1);val releaseThird=CountDownLatch(1)
        val deadlineCalls=AtomicInteger();val deadlineReturned=AtomicInteger()
        val deadlineGates=List(3){CompletableDeferred<Unit>()}
        val latest=AtomicReference<SafetyRecoveryUiObservation?>()
        val wrapper=object:ContextWrapper(app) {
            override fun getApplicationContext():Context=this
            override fun getFilesDir():File { fileCalls.incrementAndGet();return app.filesDir }
            override fun getNoBackupFilesDir():File {
                val n=roots.incrementAndGet()
                when(n) {
                    3 -> {
                        secondHeld.set(true)
                        try { check(releaseSecond.await(10,TimeUnit.SECONDS)) { "synthetic second release absent" } }
                        finally { secondHeld.set(false) }
                    }
                    5 -> {
                        thirdHeld.set(true)
                        try { check(releaseThird.await(10,TimeUnit.SECONDS)) { "synthetic third release absent" } }
                        finally { thirdHeld.set(false) }
                    }
                }
                check(n<=6) { "unexpected extra synthetic root read" }
                // Independent canonical absent parent, same on each pair of later reads.
                return if(n<=2) app.noBackupFilesDir else alternate
            }
            override fun getSharedPreferences(name:String,mode:Int):SharedPreferences {
                prefsCalls.incrementAndGet();return super.getSharedPreferences(name,mode)
            }
            override fun getSystemService(name:String):Any? {
                servicesCalls.incrementAndGet();return super.getSystemService(name)
            }
        }
        assertSame(wrapper,wrapper.applicationContext)
        assertEquals(app.applicationInfo.dataDir,wrapper.applicationInfo.dataDir)

        val activity=compose.activity
        val scenario=compose.activityRule.scenario
        fun assertNoEffects() {
            assertEquals(0,prefsCalls.get());assertEquals(0,servicesCalls.get())
            assertTrue(safetyPrefs.all.isEmpty())
            assertEquals(pinned,evidence(app,root));assertTrue(alternate.listFiles()!!.isEmpty())
            assertEquals(initialAlarms,shadowOf(alarms).scheduledAlarms.toList())
            assertEquals(initialNotices.size,shadowOf(notifications).allNotifications.size)
            assertSame(initialLaunch,shadowOf(app).peekNextStartedActivity())
            assertEquals(0,LocalRestoreWriteBarrier.instance.state().writers)
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
        }
        fun assertPanel(expected:SafetyRecoveryProjectionState) {
            assertEquals(expected,requireNotNull(latest.get()).state)
            val checking=expected==SafetyRecoveryProjectionState.CHECKING
            compose.onAllNodesWithTag("safety-recovery-status",useUnmergedTree=true).assertCountEquals(if(checking)0 else 1)
            compose.onAllNodesWithTag("safety-recovery-checking",useUnmergedTree=true).assertCountEquals(if(checking)1 else 0)
            if(expected==SafetyRecoveryProjectionState.PENDING || expected==SafetyRecoveryProjectionState.AMBIGUOUS)
                compose.onNodeWithText("Напоминания не подтверждены",useUnmergedTree=true).assertExists().assertHasNoClickAction()
            if(expected==SafetyRecoveryProjectionState.NO_RECORDED_INCIDENT)
                compose.onNodeWithText("Нет сохранённой записи о незавершённой проверке",useUnmergedTree=true).assertExists().assertHasNoClickAction()
        }

        try {
            scenario.onActivity { assertSame(activity,it);assertEquals(Lifecycle.State.RESUMED,it.lifecycle.currentState) }
            compose.setContent {
                CompositionLocalProvider(LocalContext provides wrapper) {
                    SafetyRecoveryReadOnlyHost(awaitPresentationDeadline={
                        val index=deadlineCalls.incrementAndGet()
                        check(index in 1..3) { "unexpected deadline callback" }
                        deadlineGates[index-1].await()
                        deadlineReturned.set(index)
                    }) {
                        val current=requireNotNull(LocalSafetyRecoveryUi.current)
                        CompositionLocalProvider(LocalContext provides activity) {
                            MaterialTheme { SafetyRecoveryStatusPanel(current.state,null) }
                        }
                        SideEffect { latest.set(current) }
                    }
                }
            }
            compose.waitUntil(5_000) { latest.get()?.state==initial && roots.get()==2 && fileCalls.get()==2 }
            assertPanel(initial)
            assertNoEffects()
            scenario.onActivity { requireNotNull(latest.get()).refresh() }
            compose.waitUntil(5_000) { secondHeld.get() }
            assertTrue(secondHeld.get());assertEquals(3,roots.get());assertEquals(3,fileCalls.get())
            val before=if(knownPending)initial else SafetyRecoveryProjectionState.CHECKING
            compose.waitUntil(5_000) { latest.get()?.state==before }
            assertPanel(before)
            scenario.onActivity {
                val refresh=requireNotNull(latest.get()).refresh
                refresh();refresh()
            }
            assertTrue(secondHeld.get());assertEquals(3,roots.get());assertEquals(3,fileCalls.get())
            // The first real ticket was complete and the second is definitely blocked.
            // Observe callback invocation, not elapsed production-clock time.
            try { compose.waitUntil(2_000) { deadlineCalls.get()==2 } }
            catch (_:ComposeTimeoutException) { /* Exact missing callback assertion below. */ }
            assertTrue("Second actual read must still be held at classifier",secondHeld.get())
            assertEquals(3,roots.get());assertEquals(3,fileCalls.get())
            assertNoEffects()
            println("SAFETY_HOST_DEADLINE_OBSERVED $scope initial=$initial current=${latest.get()?.state} files=3 roots=3 callbackCalls=${deadlineCalls.get()} held=true zeroEffects=true")
            assertEquals("SAFETY_HOST_DEADLINE_UNAVAILABLE $scope",2,deadlineCalls.get())

            deadlineGates[1].complete(Unit)
            compose.waitUntil(5_000) { deadlineReturned.get()==2 }
            // The suspend seam returned on the actual host main scope. Drain its immediate
            // continuation before releasing IO, including the unchanged-PENDING case.
            scenario.onActivity { assertEquals(Lifecycle.State.RESUMED,it.lifecycle.currentState) }
            val after=if(knownPending)SafetyRecoveryProjectionState.PENDING else SafetyRecoveryProjectionState.AMBIGUOUS
            compose.waitUntil(5_000) { latest.get()?.state==after }
            assertPanel(after)
            assertTrue(secondHeld.get());assertEquals(3,roots.get());assertEquals(3,fileCalls.get())
            assertNoEffects()

            releaseSecond.countDown()
            compose.waitUntil(5_000) { thirdHeld.get() && deadlineCalls.get()==3 }
            assertPanel(after) // Late coherent neutral was not allowed to clear or weaken warning.
            assertTrue(thirdHeld.get());assertEquals(5,roots.get());assertEquals(5,fileCalls.get())
            releaseThird.countDown()
            val final=if(knownPending)SafetyRecoveryProjectionState.AMBIGUOUS else SafetyRecoveryProjectionState.NO_RECORDED_INCIDENT
            compose.waitUntil(5_000) { latest.get()?.state==final && roots.get()==6 && fileCalls.get()==6 }
            assertPanel(final)
            assertFalse(secondHeld.get());assertFalse(thirdHeld.get())
            assertNoEffects()
            scenario.onActivity { assertEquals(Lifecycle.State.RESUMED,it.lifecycle.currentState) }
            println("SAFETY_HOST_DEADLINE_EFFECT $scope actualResumed=true independentDeadline=true blockedReads=3 finalReads=6 callbacks=3 noLateOptimism=true fresh=$final zeroEffects=true")
        } finally {
            releaseSecond.countDown();releaseThird.countDown()
            deadlineGates.forEach { it.complete(Unit) }
        }
    }

    private fun evidence(app:Application,root:File)=
        app.filesDir.listFiles()!!.filter { it.name.startsWith("restore-operation.state") }.associate { it.name to it.readBytes().toList() } to
            (if(root.isDirectory) root.listFiles()!!.associate { it.name to it.readBytes().toList() } else null)
}
