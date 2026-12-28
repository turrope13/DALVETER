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

/** Real ordinary writers on two owned synthetic primary documents. No restore adapter,
 * app startup, physical process restart, live user store or public restore. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
class PersistedPrimaryWriterAdmissionTest {
    @Test fun persistedApplyingWithoutProcessLeaseMustRejectBothOrdinaryWritersBeforeTransform() {
        val app=RuntimeEnvironment.getApplication()
        assertTrue(app.javaClass==Application::class.java)
        val sandbox=RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
        val data=app.dataDir.canonicalFile
        assertTrue(data!=sandbox && data.toPath().startsWith(sandbox.toPath()))
        val files=checkedRestoreRoot(app.filesDir)
        val noBackup=checkedRestoreRoot(app.noBackupFilesDir)
        assertEquals(data.toPath(),files.parent)
        assertEquals(data.toPath(),noBackup.parent)
        requireDisjointRestoreRoots(files,noBackup)
        assertFalse(inspectRestoreJournalPaths(files).anyPresent)
        val prefsRoot=File(data,"shared_prefs").canonicalFile
        assertEquals(data,prefsRoot.parentFile)
        assertTrue(prefsRoot.isDirectory || prefsRoot.mkdir())
        assertFalse(Files.isSymbolicLink(prefsRoot.toPath()))
        val names=setOf(SharedPreferencesGearStorage.PREFERENCES_NAME,SharedPreferencesPlannerStorage.PREFERENCES_NAME)
        val prefix="primary_admission_${UUID.randomUUID().toString().replace("-","")}_"
        fun ownedFile(name:String)=File(prefsRoot,prefix+name+".xml").also {
            check(name in names && it.canonicalFile==it.absoluteFile)
        }
        for(name in names) {
            assertFalse(ownedFile(name).exists())
            assertFalse(File(prefsRoot,name+".xml").exists())
        }
        fun disk(name:String):List<Byte> {
            val file=ownedFile(name)
            assertTrue(Files.isRegularFile(file.toPath(),LinkOption.NOFOLLOW_LINKS))
            assertTrue(file.length() in 1..131072L)
            return file.readBytes().toList()
        }
        var edits=0
        val context=object:ContextWrapper(app) {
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
        assertSame(context,context.applicationContext)
        val item=GearItem("admission-item","Synthetic bag",GearCategory.CAMPING,GearDirection.UNIVERSAL,
            null,null,null,null,GearCondition.GOOD,null,2,"Fixture only","",1L,2L)
        val inventory=GearSnapshot(listOf(item),listOf(GearKit("admission-kit","Synthetic kit",listOf(item.id),false)))
        val plans=listOf(PlannerPlan("admission-plan","Synthetic outing",PlannerTripType.REST,1000L,1,
            null,"Synthetic note","",PlannerStatus.PREPARING,listOf("admission-kit"),emptyList(),emptyList(),1L,2L))
        val barrier=LocalRestoreWriteBarrier.instance
        assertEquals(0,barrier.state().writers);assertFalse(barrier.state().exclusive)
        val gear=SharedPreferencesGearStorage(context)
        val planner=SharedPreferencesPlannerStorage(context)
        assertTrue(gear.update { inventory } is GearUpdateResult.Updated)
        assertTrue(planner.update { plans } is PlannerUpdateResult.Updated)
        assertEquals(2,edits)
        val before=names.associateWith(::disk)
        assertEquals(inventory,(gear.load() as GearLoadResult.Success).snapshot)
        assertEquals(plans,(planner.load() as PlannerLoadResult.Success).plans)

        val journal=RestoreOperationJournal(app.filesDir)
        val prepared=journal.transitionForRecovery(journal.begin(),RestoreJournalPhase.PREPARED)
        val applying=journal.transitionForRecovery(prepared,RestoreJournalPhase.APPLYING)
        val journalFile=File(app.filesDir,"restore-operation.state")
        assertTrue(Files.isRegularFile(journalFile.toPath(),LinkOption.NOFOLLOW_LINKS))
        val journalBytes=journalFile.readBytes().toList()
        assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED,RestoreStartupPolicy.inspect(journal).decision)

        var transforms=0
        // Actual held exclusive admission is today's working control. No forged grant.
        requireNotNull(barrier.tryExclusive()).use { lease ->
            assertTrue(lease.isHeld())
            assertTrue(gear.update { transforms++;it } is GearUpdateResult.Rejected)
            assertTrue(planner.update { transforms++;it } is PlannerUpdateResult.Rejected)
            assertEquals(0,transforms);assertEquals(2,edits)
        }
        assertFalse(barrier.state().exclusive)
        assertEquals(0,barrier.state().writers)
        assertEquals(before,names.associateWith(::disk))

        // Persisted nonterminal evidence survives a released in-process lease.
        // Reopen actual handles in this synthetic process; not a process-death claim.
        val reopened=RestoreOperationJournal(app.filesDir)
        assertEquals(applying,reopened.readForRecovery())
        assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED,RestoreStartupPolicy.inspect(reopened).decision)
        val gearResult=SharedPreferencesGearStorage(context).update { old ->
            transforms++
            old.copy(items=old.items.map { it.copy(quantity=3) })
        }
        val plannerResult=SharedPreferencesPlannerStorage(context).update { old ->
            transforms++
            old.map { it.copy(title="Synthetic altered outing") }
        }
        val after=names.associateWith(::disk)
        val changed=names.count { before.getValue(it)!=after.getValue(it) }
        assertEquals(journalBytes,journalFile.readBytes().toList())
        assertEquals(applying,reopened.readForRecovery())
        assertFalse(barrier.state().exclusive);assertEquals(0,barrier.state().writers)
        for(name in names) assertFalse(File(prefsRoot,name+".xml").exists())
        println("PRIMARY_PERSISTED_ADMISSION_OBSERVED seeded=2 exclusiveControl=true persistedApplying=true transforms=$transforms extraEdits=${edits-2} changed=$changed gear=${gearResult.javaClass.simpleName} planner=${plannerResult.javaClass.simpleName} journalUnchanged=true syntheticOnly=true")
        assertTrue("PRIMARY_PERSISTED_ADMISSION_UNAVAILABLE",
            gearResult is GearUpdateResult.Rejected && plannerResult is PlannerUpdateResult.Rejected &&
                transforms==0 && edits==2 && changed==0)
    }
}
