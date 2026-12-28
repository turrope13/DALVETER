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
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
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

/** Host-only actual lifecycle and real coherent producer diagnostic, not root/UI release acceptance. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f,application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SafetyRecoveryReadOnlyHostLifecycleDiagnosticTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun actualHostPublishesPendingBeforeQueuedReadAndPreservesWarningAfterMissingEvidence() {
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
        val alternate=File(app.noBackupFilesDir.parentFile,"synthetic-host-alternate-${UUID.randomUUID()}")
        assertTrue(alternate.mkdir())
        val alternatePath=checkedRestoreRoot(alternate)
        assertEquals(appData.toPath(),alternatePath.parent)
        requireDisjointRestoreRoots(files,noBackup,alternatePath)
        assertTrue(alternate.listFiles()!!.isEmpty())

        val journal=RestoreOperationJournal(app.filesDir)
        journal.begin()
        val store=SafetyDeferredMarkerStore(app)
        assertEquals(SafetyDeferredMarkOutcome.CREATED,store.mark(SafetyDeferredReason.UNSAFE_JOURNAL))
        val terminal=RestoreStartupPolicy.abortInterruptedPreparation(journal,RestoreStartupPolicy.inspect(journal))
        assertEquals(RestoreJournalPhase.ABORTED,terminal.state)
        assertEquals(terminal,journal.readForRecovery())
        assertEquals(SafetyRecoveryProjectionState.PENDING,SafetyRecoveryProjection(app).observe())
        val pinned=evidence(app,root)
        val safetyPrefs=app.getSharedPreferences(SharedPreferencesSafetyStorage.PREFERENCES_NAME,Context.MODE_PRIVATE)
        assertTrue(safetyPrefs.all.isEmpty())
        val alarms=requireNotNull(app.getSystemService(AlarmManager::class.java))
        val notifications=requireNotNull(app.getSystemService(NotificationManager::class.java))
        val initialAlarms=shadowOf(alarms).scheduledAlarms.toList()
        val initialNotices=shadowOf(notifications).allNotifications.toList()
        val initialLaunch=shadowOf(app).peekNextStartedActivity()
        assertTrue(initialAlarms.isEmpty());assertTrue(initialNotices.isEmpty())

        val rootCalls=AtomicInteger();val filesCalls=AtomicInteger()
        val prefsCalls=AtomicInteger();val servicesCalls=AtomicInteger()
        val firstEntered=CountDownLatch(1);val releaseFirst=CountDownLatch(1)
        val queuedEntered=CountDownLatch(1);val releaseQueued=CountDownLatch(1)
        val firstBlocked=AtomicBoolean(false);val queuedBlocked=AtomicBoolean(false)
        val firstPublication=CountDownLatch(1);val secondPublication=CountDownLatch(1)
        val pendingSeen=AtomicBoolean(false)
        val latest=AtomicReference<SafetyRecoveryUiObservation?>()
        val readSequence=ConcurrentLinkedQueue<String>()
        fun recordRead(kind:String,n:Int) {
            val phase=if(releaseFirst.count>0)"beforeFirstRelease" else if(releaseQueued.count>0)"beforeQueuedRelease" else "afterQueuedRelease"
            if(n<=20)readSequence.add("$kind$n:$phase")
        }
        val wrapper=object:ContextWrapper(app) {
            override fun getApplicationContext():Context=this
            override fun getFilesDir():File {
                val n=filesCalls.incrementAndGet();recordRead("F",n);return app.filesDir
            }
            override fun getNoBackupFilesDir():File {
                val n=rootCalls.incrementAndGet();recordRead("R",n)
                when(n) {
                    1 -> {
                        firstBlocked.set(true);firstEntered.countDown()
                        try { check(releaseFirst.await(10,TimeUnit.SECONDS)) { "synthetic first release not signalled" } }
                        finally { firstBlocked.set(false) }
                    }
                    3 -> {
                        queuedBlocked.set(true);queuedEntered.countDown()
                        try { check(releaseQueued.await(10,TimeUnit.SECONDS)) { "synthetic queued release not signalled" } }
                        finally { queuedBlocked.set(false) }
                    }
                }
                // First complete actual observation is original PENDING. Second complete
                // observation uses the same independent absent owned parent on both reads.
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

        val scenario=compose.activityRule.scenario
        val actualActivity=compose.activity
        try {
            // No lifecycle request can start before this actual STARTED-only composition.
            scenario.moveToState(Lifecycle.State.STARTED)
            compose.setContent {
                CompositionLocalProvider(LocalContext provides wrapper) {
                    SafetyRecoveryReadOnlyHost {
                        val current=requireNotNull(LocalSafetyRecoveryUi.current)
                        // Only the real producer host gets wrapped app context. Rendering uses
                        // the real Activity context, not the counted producer context.
                        CompositionLocalProvider(LocalContext provides actualActivity) {
                            MaterialTheme { SafetyRecoveryStatusPanel(current.state,null) }
                        }
                        SideEffect {
                            latest.set(current)
                            if(current.state!=SafetyRecoveryProjectionState.CHECKING)firstPublication.countDown()
                            if(current.state==SafetyRecoveryProjectionState.PENDING)pendingSeen.set(true)
                            if(pendingSeen.get()&&current.state==SafetyRecoveryProjectionState.AMBIGUOUS)
                                secondPublication.countDown()
                        }
                    }
                }
            }
            val initial=snapshot("initial",latest,filesCalls,rootCalls,firstBlocked,queuedBlocked)
            assertEquals(SafetyRecoveryProjectionState.CHECKING,initial.state)
            assertEquals(0,initial.status);assertEquals(1,initial.checking)
            assertEquals(0,filesCalls.get());assertEquals(0,rootCalls.get())

            scenario.moveToState(Lifecycle.State.RESUMED)
            assertTrue("Actual first producer root hook not reached",firstEntered.await(10,TimeUnit.SECONDS))
            assertTrue(firstBlocked.get())
            val before=snapshot("firstBlocked",latest,filesCalls,rootCalls,firstBlocked,queuedBlocked)
            assertTrue(firstBlocked.get()) // Never claim a blocked-state observation after its release.
            assertEquals(SafetyRecoveryProjectionState.CHECKING,before.state)
            assertEquals(0,before.status);assertEquals(1,before.checking)
            assertEquals(1,filesCalls.get());assertEquals(1,rootCalls.get())

            // Route-equivalent read-only requests plus genuine pause/resume while the same
            // actual producer read is in flight. No worker/action and no fake observation.
            scenario.onActivity {
                val readOnly=requireNotNull(latest.get()).refresh
                readOnly();readOnly()
            }
            scenario.moveToState(Lifecycle.State.STARTED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.onActivity {
                assertSame(actualActivity,it)
                assertEquals(Lifecycle.State.RESUMED,it.lifecycle.currentState)
            }
            assertTrue(firstBlocked.get());assertEquals(1,rootCalls.get())
            println("SAFETY_PHASE4F1_HOST_DIAG requestedWhileBlocked=true actualPauseResume=true rootCalls=1")

            releaseFirst.countDown()
            assertTrue("Actual queued producer root hook not reached",queuedEntered.await(10,TimeUnit.SECONDS))
            assertTrue("Actual first publication not observed",firstPublication.await(10,TimeUnit.SECONDS))
            assertTrue(queuedBlocked.get())
            val queued=snapshot("queuedBlocked",latest,filesCalls,rootCalls,firstBlocked,queuedBlocked)
            assertTrue(queuedBlocked.get())
            assertEquals(SafetyRecoveryProjectionState.PENDING,queued.state)
            assertEquals(1,queued.status);assertEquals(0,queued.checking)
            assertEquals(3,filesCalls.get());assertEquals(3,rootCalls.get())
            compose.onNodeWithText("Напоминания не подтверждены",useUnmergedTree=true).assertExists().assertHasNoClickAction()

            releaseQueued.countDown()
            // Second coherent absence cannot clear known PENDING; its distinct actual
            // AMBIGUOUS presentation is a completion witness, not a guessed IO finish.
            assertTrue("Actual second publication not observed",secondPublication.await(10,TimeUnit.SECONDS))
            scenario.onActivity { assertSame(actualActivity,it) }
            val completed=snapshot("completed",latest,filesCalls,rootCalls,firstBlocked,queuedBlocked)
            assertEquals(SafetyRecoveryProjectionState.AMBIGUOUS,completed.state)
            assertEquals(1,completed.status);assertEquals(0,completed.checking)
            // Late actual lifecycle delivery can legitimately request another observation.
            // Report exact checkpoint counts; do not turn timing into a coalescing failure.
            assertTrue(filesCalls.get()>=4 && rootCalls.get()>=4)
            assertFalse(firstBlocked.get());assertFalse(queuedBlocked.get())
            compose.onNodeWithText("Напоминания не подтверждены",useUnmergedTree=true).assertExists().assertHasNoClickAction()
            assertEquals(0,prefsCalls.get());assertEquals(0,servicesCalls.get())
            assertTrue(safetyPrefs.all.isEmpty())
            assertEquals(pinned,evidence(app,root));assertTrue(alternate.listFiles()!!.isEmpty())
            assertEquals(initialAlarms,shadowOf(alarms).scheduledAlarms.toList())
            assertEquals(initialNotices.size,shadowOf(notifications).allNotifications.size)
            assertSame(initialLaunch,shadowOf(app).peekNextStartedActivity())
            assertEquals(0,LocalRestoreWriteBarrier.instance.state().writers)
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
            val observedFiles=filesCalls.get();val observedRoots=rootCalls.get()
            println("SAFETY_PHASE4F1_HOST_DIAG_EFFECT actualHost=true firstPendingBeforeQueuedFinish=true absenceStayedWarning=true observedFiles=$observedFiles observedRoots=$observedRoots extraReads=${observedFiles!=4||observedRoots!=4} zeroPrefs=true zeroServices=true zeroWrites=true zeroOsEffects=true hostOnly=true")
        } finally {
            // Release before any teardown/idling; never query marker lock while callback held.
            releaseFirst.countDown();releaseQueued.countDown()
            println("SAFETY_PHASE4F1_HOST_DIAG_SEQUENCE ${readSequence.joinToString(",")} files=${filesCalls.get()} roots=${rootCalls.get()}")
        }
    }

    private data class Snapshot(val state:SafetyRecoveryProjectionState,val status:Int,val checking:Int)
    private fun snapshot(phase:String,latest:AtomicReference<SafetyRecoveryUiObservation?>,
                         files:AtomicInteger,roots:AtomicInteger,first:AtomicBoolean,queued:AtomicBoolean):Snapshot {
        val status=compose.onAllNodesWithTag("safety-recovery-status",useUnmergedTree=true).fetchSemanticsNodes().size
        val checking=compose.onAllNodesWithTag("safety-recovery-checking",useUnmergedTree=true).fetchSemanticsNodes().size
        val state=requireNotNull(latest.get()).state
        println("SAFETY_PHASE4F1_HOST_DIAG phase=$phase state=$state status=$status checking=$checking files=${files.get()} roots=${roots.get()} firstBlocked=${first.get()} queuedBlocked=${queued.get()}")
        return Snapshot(state,status,checking)
    }
    private fun evidence(app:Application,root:File)=
        app.filesDir.listFiles()!!.filter { it.name.startsWith("restore-operation.state") }.associate { it.name to it.readBytes().toList() } to
            root.listFiles()!!.associate { it.name to it.readBytes().toList() }
}
