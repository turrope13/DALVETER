package ru.dikora.app.data.backup

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.planner.*

/** Owned primary documents only. No live restore, production data or physical crash. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
class PersistedPrimaryWriterAdmissionControlsTest {
    @Test fun pristineAndExplicitTerminalPermitOrdinaryPrimaryWrites() {
        val f=Fixture()
        f.seed()
        val terminal=f.journal.transitionForRecovery(f.journal.begin(),RestoreJournalPhase.ABORTED)
        val before=f.journalFile.readBytes().toList()
        assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION,RestoreStartupPolicy.inspect(f.journal).decision)
        var calls=0
        assertTrue(f.gear().update { calls++;it } is GearUpdateResult.Updated)
        assertTrue(f.planner().update { calls++;it } is PlannerUpdateResult.Updated)
        assertEquals(2,calls);assertEquals(4,f.edits)
        assertEquals(terminal,f.journal.readForRecovery())
        assertEquals(before,f.journalFile.readBytes().toList())
        f.assertNoDefaultStores()
        println("PRIMARY_PERSISTED_CONTROL terminal pristineSeed=2 terminalWrites=2 journalUnchanged=true syntheticOnly=true")
    }

    @Test fun corruptPersistedJournalDeniesBothBeforeTransformWithoutRepair() {
        val f=Fixture()
        f.seed()
        assertTrue(f.journalFile.createNewFile())
        f.journalFile.writeBytes("synthetic-corrupt".toByteArray())
        f.assertDenied(f.journalFile)
        println("PRIMARY_PERSISTED_CONTROL corrupt transforms=0 edits=0 bytesUnchanged=true syntheticOnly=true")
    }

    @Test fun pendingJournalStageDeniesBothBeforeTransformWithoutNormalization() {
        val f=Fixture()
        f.seed()
        val pending=File(f.app.filesDir,"restore-operation.state.new")
        assertTrue(pending.createNewFile())
        pending.writeBytes("synthetic-pending".toByteArray())
        f.assertDenied(pending)
        assertFalse(f.journalFile.exists())
        println("PRIMARY_PERSISTED_CONTROL pending transforms=0 edits=0 bytesUnchanged=true syntheticOnly=true")
    }

    @Test fun reentrantJournalBeginCannotInterruptAdmittedOrdinaryPrimaryWrite() {
        val f=Fixture()
        f.seed()
        var denied=0
        assertTrue(f.gear().update {
            assertTrue(runCatching { f.journal.begin() }.exceptionOrNull() is IllegalStateException)
            denied++
            it
        } is GearUpdateResult.Updated)
        assertTrue(f.planner().update {
            assertTrue(runCatching { f.journal.begin() }.exceptionOrNull() is IllegalStateException)
            denied++
            it
        } is PlannerUpdateResult.Updated)
        assertEquals(2,denied);assertEquals(4,f.edits)
        assertFalse(inspectRestoreJournalPaths(f.app.filesDir.toPath()).anyPresent)
        val preparing=f.journal.begin()
        assertEquals(RestoreJournalPhase.PREPARING,preparing.state)
        assertEquals(preparing,f.journal.readForRecovery())
        f.assertNoDefaultStores()
        println("PRIMARY_PERSISTED_CONTROL reentrant attemptsDenied=2 ordinaryWrites=2 laterBegin=true syntheticOnly=true")
    }

    private class Fixture {
        val app=RuntimeEnvironment.getApplication()
        val journal=RestoreOperationJournal(app.filesDir)
        val journalFile=File(app.filesDir,"restore-operation.state")
        private val data=app.dataDir.canonicalFile
        private val prefsRoot=File(data,"shared_prefs").canonicalFile
        private val prefix="primary_admission_control_${UUID.randomUUID().toString().replace("-","")}_"
        private val names=setOf(SharedPreferencesGearStorage.PREFERENCES_NAME,SharedPreferencesPlannerStorage.PREFERENCES_NAME)
        var edits=0
            private set
        init {
            assertTrue(app.javaClass==Application::class.java)
            val sandbox=RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
            assertTrue(data!=sandbox && data.toPath().startsWith(sandbox.toPath()))
            val files=checkedRestoreRoot(app.filesDir)
            val noBackup=checkedRestoreRoot(app.noBackupFilesDir)
            assertEquals(data.toPath(),files.parent);assertEquals(data.toPath(),noBackup.parent)
            requireDisjointRestoreRoots(files,noBackup)
            assertFalse(inspectRestoreJournalPaths(files).anyPresent)
            assertEquals(data,prefsRoot.parentFile)
            assertTrue(prefsRoot.isDirectory || prefsRoot.mkdir())
            assertFalse(Files.isSymbolicLink(prefsRoot.toPath()))
            assertNoDefaultStores()
            for(name in names) assertFalse(ownedFile(name).exists())
        }
        private fun ownedFile(name:String)=File(prefsRoot,prefix+name+".xml").also {
            check(name in names && it.canonicalFile==it.absoluteFile)
        }
        fun assertNoDefaultStores() {
            for(name in names) assertFalse(File(prefsRoot,name+".xml").exists())
            assertEquals(0,LocalRestoreWriteBarrier.instance.state().writers)
            assertFalse(LocalRestoreWriteBarrier.instance.state().exclusive)
        }
        private val context=object:ContextWrapper(app) {
            override fun getApplicationContext():Context=this
            override fun getFilesDir():File=app.filesDir
            override fun getNoBackupFilesDir():File=app.noBackupFilesDir
            override fun getSharedPreferences(name:String,mode:Int):SharedPreferences {
                check(name in names && mode==Context.MODE_PRIVATE)
                val prefs=app.getSharedPreferences(prefix+name,mode)
                return object:SharedPreferences by prefs {
                    override fun edit():SharedPreferences.Editor {
                        edits++
                        return prefs.edit()
                    }
                }
            }
        }
        fun gear()=SharedPreferencesGearStorage(context)
        fun planner()=SharedPreferencesPlannerStorage(context)
        fun seed() {
            assertTrue(gear().update { GearSnapshot(emptyList(),emptyList()) } is GearUpdateResult.Updated)
            assertTrue(planner().update { emptyList() } is PlannerUpdateResult.Updated)
            assertEquals(2,edits)
            disk()
        }
        private fun disk()=names.associateWith { name ->
            val file=ownedFile(name)
            assertTrue(Files.isRegularFile(file.toPath(),LinkOption.NOFOLLOW_LINKS))
            assertTrue(file.length() in 1..131072L)
            file.readBytes().toList()
        }
        fun assertDenied(evidence:File) {
            assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE,RestoreStartupPolicy.inspect(journal).decision)
            val before=disk()
            val bytes=evidence.readBytes().toList()
            var calls=0
            assertTrue(gear().update { calls++;it } is GearUpdateResult.Rejected)
            assertTrue(planner().update { calls++;it } is PlannerUpdateResult.Rejected)
            assertEquals(0,calls);assertEquals(2,edits)
            assertEquals(before,disk())
            assertEquals(bytes,evidence.readBytes().toList())
            assertNoDefaultStores()
        }
    }
}
