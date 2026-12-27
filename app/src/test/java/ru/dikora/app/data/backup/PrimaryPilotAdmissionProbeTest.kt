package ru.dikora.app.data.backup

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import java.io.File
import java.util.UUID
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.planner.*

/** Synthetic admission decision contract ONLY. No writer capability or restoration. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PrimaryPilotAdmissionProbeTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun freshActualAdmissionAndPinnedOperationShouldBeEligibleOnlyForProbe() {
        Fixture().use { f ->
            val request = f.enterApplying()
            f.assertActualEvidence(request)
            val observed = f.probe.assess(request)
            println("PRIMARY_PROBE_VALID_OBSERVED $observed actualExclusive=true pinnedPair=true phase=APPLYING syntheticOnly=true noMutation=true")
            // Sole intentional behavioral RED: valid case must eventually be eligible for a probe.
            assertEquals(PrimaryPilotAdmissionProbe.Decision.ELIGIBLE_FOR_PROBE, observed)
        }
    }

    @Test fun ordinaryPrimaryUpdatesAndSecondAdmissionRemainBlocked() {
        Fixture().use { f ->
            val request = f.enterApplying()
            f.assertActualEvidence(request)
            assertNull(PrimaryPilotAdmissionProbe.open(f.journal, f.snapshots, f.refs, f.target))
            assertTrue(f.baseline.gear.update { throw AssertionError("ordinary GEAR transform ran") } is GearUpdateResult.Rejected)
            assertTrue(f.baseline.planner.update { throw AssertionError("ordinary PLANNER transform ran") } is PlannerUpdateResult.Rejected)
            assertEquals(f.baseline.editsBefore, f.baseline.edits)
            assertEquals(f.baseline.gearReceipt.snapshot, (f.baseline.gear.load() as GearLoadResult.Success).snapshot)
            assertEquals(f.baseline.plannerReceipt.plans, (f.baseline.planner.load() as PlannerLoadResult.Success).plans)
        }
    }

    @Test fun wrongOperationPhaseRoleAndReferenceRemainDenied() {
        Fixture().use { f ->
            val request = f.enterApplying()
            f.assertActualEvidence(request)
            val wrongReference = f.refs.read(request.operationId).baseline
            for (bad in listOf(request.copy(operationId = UUID.randomUUID()), request.copy(phase = RestoreJournalPhase.PREPARED),
                request.copy(role = RestoreCheckpointRole.BASELINE), request.copy(selectedReference = wrongReference))) {
                assertEquals(PrimaryPilotAdmissionProbe.Decision.DENIED, f.probe.assess(bad))
            }
            f.assertActualEvidence(request)
        }
    }

    @Test fun foreignTargetAndActualRollingBackRejectCandidateProbe() {
        Fixture().use { f ->
            val request = f.enterApplying()
            f.assertActualEvidence(request)
            assertEquals(PrimaryPilotAdmissionProbe.Decision.DENIED,
                f.probe.assess(request.copy(targetRoot = checkedRestoreRoot(folder.newFolder()))))
            val rolling = f.journal.transitionForRecovery(requireNotNull(f.journal.readForRecovery()), RestoreJournalPhase.ROLLING_BACK)
            assertEquals(rolling, f.journal.readForRecovery())
            assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, RestoreStartupPolicy.inspect(f.journal).decision)
            assertEquals(PrimaryPilotAdmissionProbe.Decision.DENIED, f.probe.assess(request))
            assertEquals(PrimaryPilotAdmissionProbe.Decision.DENIED, f.probe.assess(request.copy(phase = rolling.state)))
        }
    }

    @Test fun releasedAdmissionCannotAuthorizeEvenPinnedOperation() {
        Fixture().use { f ->
            val request = f.enterApplying()
            f.assertActualEvidence(request)
            f.probe.close()
            assertFalse(f.probe.isHeld())
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { successor ->
                assertTrue(successor.isHeld())
                assertEquals(PrimaryPilotAdmissionProbe.Decision.DENIED, f.probe.assess(request))
                assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, RestoreStartupPolicy.inspect(f.journal).decision)
            }
        }
    }

    @Test fun exactPrimaryClosureSupportsPlannerAndRejectsMissingOrExtraVerifiedModules() {
        Fixture().use { f ->
            val request = f.enterApplying()
            f.assertActualEvidence(request)
            assertEquals(PrimaryPilotAdmissionProbe.Decision.ELIGIBLE_FOR_PROBE,
                f.probe.assess(request.copy(module = PrimaryPilotAdmissionProbe.Module.PLANNER)))
        }
        val transforms: List<(List<RestoreSnapshotSource>) -> List<RestoreSnapshotSource>> = listOf(
            { sources -> sources.filter { it.name == RestorePrimaryReadbackSources.GEAR_PRIMARY_NAME } },
            { sources -> sources + RestoreSnapshotSource("gear.favorites-v1.json") { "[]".byteInputStream() } }
        )
        for (transform in transforms) {
            Fixture().use { f ->
                val request = f.enterApplying(transform)
                f.assertActualEvidence(request) // Both snapshots genuinely verified, but wrong exact module closure.
                assertEquals(PrimaryPilotAdmissionProbe.Decision.DENIED, f.probe.assess(request))
            }
        }
    }

    @Test fun existingApplyingCannotAcquireFreshCandidateProbe() {
        Fixture().use { f ->
            val request = f.enterApplying()
            f.assertActualEvidence(request)
            f.probe.close()
            assertFalse(f.probe.isHeld())
            assertNull(PrimaryPilotAdmissionProbe.open(f.journal, f.snapshots, f.refs, f.target))
            assertEquals(RestoreJournalPhase.APPLYING, f.journal.readForRecovery()?.state)
            assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, RestoreStartupPolicy.inspect(f.journal).decision)
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { successor -> assertTrue(successor.isHeld()) }
        }
    }

    private inner class Fixture : AutoCloseable {
        val target = folder.newFolder()
        val journal = RestoreOperationJournal(folder.newFolder())
        val snapshots = RestoreSnapshotStore(folder.newFolder(), 65536L)
        val refs = RestoreSnapshotReferenceStore(folder.newFolder())
        val baseline = OwnedPrimary("baseline")
        private val candidate = OwnedPrimary("candidate")
        val probe = requireNotNull(PrimaryPilotAdmissionProbe.open(journal, snapshots, refs, target))
        private var applying: RestoreOperationJournal.Record? = null

        fun enterApplying(transform: (List<RestoreSnapshotSource>) -> List<RestoreSnapshotSource> = { it }): PrimaryPilotAdmissionProbe.Request {
            check(probe.isHeld())
            val prepared = RestorePreparationCoordinator(journal, snapshots, refs).prepare(
                transform(baseline.sources()), transform(candidate.sources()), isolationStillHeld = probe::isHeld)
            val record = journal.transitionForRecovery(prepared, RestoreJournalPhase.APPLYING)
            applying = record
            val pair = refs.read(record.id)
            return PrimaryPilotAdmissionProbe.Request(record.id, record.state, RestoreCheckpointRole.CANDIDATE,
                PrimaryPilotAdmissionProbe.Module.GEAR, pair.candidate, checkedRestoreRoot(target))
        }

        fun assertActualEvidence(request: PrimaryPilotAdmissionProbe.Request) {
            assertTrue(probe.isHeld())
            assertEquals(applying, journal.readForRecovery())
            assertEquals(request.operationId, applying?.id)
            assertEquals(RestoreJournalPhase.APPLYING, request.phase)
            assertEquals(RestoreCheckpointRole.CANDIDATE, request.role)
            assertEquals(checkedRestoreRoot(target), request.targetRoot)
            val pair = refs.read(request.operationId)
            assertEquals(pair.candidate, request.selectedReference)
            assertTrue(snapshots.verify(pair.baseline).verified && snapshots.verify(pair.candidate).verified)
            assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, RestoreStartupPolicy.inspect(journal).decision)
            assertTrue(target.listFiles()!!.isEmpty()) // Probe target is an empty synthetic scope, NOT a live store.
            assertEquals(baseline.editsBefore, baseline.edits)
            assertEquals(candidate.editsBefore, candidate.edits)
        }

        override fun close() {
            probe.close()
            assertEquals(baseline.editsBefore, baseline.edits)
            assertEquals(candidate.editsBefore, candidate.edits)
            assertTrue(target.listFiles()!!.isEmpty())
        }
    }

    private class OwnedPrimary(label: String) {
        private val app = RuntimeEnvironment.getApplication()
        private val prefix = "primary_probe_${UUID.randomUUID()}_"
        var edits = 0
        private val context = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                check(name in setOf(SharedPreferencesGearStorage.PREFERENCES_NAME, SharedPreferencesPlannerStorage.PREFERENCES_NAME))
                val prefs = app.getSharedPreferences(prefix + name, mode)
                return object : SharedPreferences by prefs {
                    override fun edit(): SharedPreferences.Editor { edits++; return prefs.edit() }
                }
            }
        }
        val gear = SharedPreferencesGearStorage(context)
        val planner = SharedPreferencesPlannerStorage(context)
        val gearReceipt: GearUpdateResult.Updated
        val plannerReceipt: PlannerUpdateResult.Updated
        val editsBefore: Int
        init {
            val item = GearItem("probe-item", "Synthetic $label", GearCategory.CAMPING, GearDirection.UNIVERSAL,
                null, null, null, null, GearCondition.GOOD, null, 1, "", "", 1L, 2L)
            gearReceipt = gear.update { GearSnapshot(listOf(item), listOf(GearKit("probe-kit", "Synthetic kit", listOf(item.id), false))) } as GearUpdateResult.Updated
            val plan = PlannerPlan("probe-plan", "Synthetic $label", PlannerTripType.REST, 1000L, 1, null, "", "",
                PlannerStatus.PREPARING, listOf("probe-kit"), emptyList(), emptyList(), 1L, 2L)
            plannerReceipt = planner.update { listOf(plan) } as PlannerUpdateResult.Updated
            editsBefore = edits
            check(editsBefore == 2)
        }
        fun sources() = RestorePrimaryReadbackSources(gear, planner).forReadback(gearReceipt, plannerReceipt)
    }
}
