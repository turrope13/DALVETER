package ru.dikora.app.data.backup

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.planner.*
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CancellationException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestorePrimaryReadbackSourcesTest {
    @get:Rule val folder = TemporaryFolder()

    private inner class Fixture(val empty: Boolean = false) {
        private val app = ApplicationProvider.getApplicationContext<Context>()
        private val prefix = "restore_primary_fixture_${UUID.randomUUID()}_"
        private val gearName = SharedPreferencesGearStorage.PREFERENCES_NAME
        private val plannerName = SharedPreferencesPlannerStorage.PREFERENCES_NAME
        private fun rawPrefs(name: String) = app.getSharedPreferences(prefix + name, Context.MODE_PRIVATE)
        var editsForbidden = false
        var reads = 0
        var afterRead: () -> Unit = {}
        private val sandbox = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                check(name == gearName || name == plannerName) { "Unexpected test preferences" }
                val pref = rawPrefs(name)
                return object : SharedPreferences by pref {
                    override fun edit(): SharedPreferences.Editor {
                        check(!editsForbidden) { "Readback attempted an edit" }
                        return pref.edit()
                    }

                    override fun getString(key: String?, defValue: String?): String? {
                        val value = pref.getString(key, defValue)
                        reads++
                        afterRead()
                        return value
                    }
                }
            }
        }
        private val gear = SharedPreferencesGearStorage(sandbox)
        private val planner = SharedPreferencesPlannerStorage(sandbox)
        val adapter = RestorePrimaryReadbackSources(gear, planner)
        fun foreignAdapter() = RestorePrimaryReadbackSources(SharedPreferencesGearStorage(sandbox), SharedPreferencesPlannerStorage(sandbox))

        val gearReceipt: GearUpdateResult.Updated
        val plannerReceipt: PlannerUpdateResult.Updated
        val originals: Map<String, String>

        init {
            val item = GearItem("g1", "Fixture bag", GearCategory.CAMPING, GearDirection.UNIVERSAL,
                null, null, null, null, GearCondition.GOOD, null, 1, "", "", 1L, 1L)
            val snapshot = if (empty) GearSnapshot(kits = emptyList())
                else GearSnapshot(listOf(item), listOf(GearKit("k1", "Synthetic kit", listOf("g1"), false)))
            gearReceipt = gear.update { snapshot } as GearUpdateResult.Updated
            val plan = PlannerPlan("p1", "Fixture trip", PlannerTripType.REST, 1000L, 1,
                null, "", "", PlannerStatus.PREPARING, emptyList(), emptyList(), emptyList(), 1L, 1L)
            plannerReceipt = planner.update { if (empty) emptyList() else listOf(plan) } as PlannerUpdateResult.Updated
            originals = rawDocuments().mapValues { checkNotNull(it.value) }
            editsForbidden = true
        }

        fun rawDocuments(): Map<String, String?> = linkedMapOf(
            RestorePrimaryReadbackSources.GEAR_PRIMARY_NAME to rawPrefs(gearName).getString("snapshot_v1", null),
            RestorePrimaryReadbackSources.PLANNER_PRIMARY_NAME to rawPrefs(plannerName).getString("plans_v1", null)
        )

        fun syntheticGear(raw: String?) {
            assertTrue(rawPrefs(gearName).edit().putString("snapshot_v1", raw).commit())
        }

        fun syntheticPlanner(raw: String?) {
            assertTrue(rawPrefs(plannerName).edit().putString("plans_v1", raw).commit())
        }

        fun gearSource(guard: () -> Unit = {}) = adapter.forReadback(gearReceipt, plannerReceipt, guard).first()
        fun plannerSource(guard: () -> Unit = {}) = adapter.forReadback(gearReceipt, plannerReceipt, guard).last()

        fun compare(requireSidecar: Boolean = false): RestoreCheckpointVerification {
            val journal = RestoreOperationJournal(folder.newFolder())
            val snapshots = RestoreSnapshotStore(folder.newFolder(), 65_536L)
            val references = RestoreSnapshotReferenceStore(folder.newFolder())
            val expected = if (requireSidecar) originals + ("gear.favorites-v1.json" to "[]") else originals
            val sources = expected.map { (name, content) -> RestoreSnapshotSource(name) { ByteArrayInputStream(content.toByteArray()) } }
            val record = RestorePreparationCoordinator(journal, snapshots, references)
                .prepare(sources, sources, isolationStillHeld = { true })
            val applying = journal.transition(record, RestoreJournalPhase.APPLYING)
            return RestoreLiveReadbackVerifier(references, snapshots).verify(
                applying, RestoreCheckpointRole.CANDIDATE, { applying }, { true },
                { adapter.forReadback(gearReceipt, plannerReceipt) }
            )
        }
    }

    @Test fun adapterReadsExactWriterDocumentsAndMatchesPinnedPrimaryFingerprintsWithoutEdits() {
        val f = Fixture()
        val docs = f.adapter.forReadback(f.gearReceipt, f.plannerReceipt).associate {
            it.name to it.open().use { source -> source.readBytes().toString(Charsets.UTF_8) }
        }
        assertEquals(f.originals, docs)
        assertTrue(f.compare().verified)
        assertEquals(f.originals, f.rawDocuments())
    }

    @Test fun partialPrimaryAdapterCannotConfirmAnExpectedSidecar() {
        val f = Fixture()
        val readsBefore = f.reads
        val check = f.compare(requireSidecar = true)
        assertFalse(check.verified)
        assertTrue(check.reason.orEmpty().contains("module set"))
        assertEquals(readsBefore, f.reads)
    }

    @Test fun absentDocumentsDoNotCountAsConfirmedExplicitlyEmptyDocuments() {
        val f = Fixture(empty = true)
        assertTrue(f.compare().verified)
        f.syntheticGear(null)
        f.syntheticPlanner(null)
        assertThrows(IOException::class.java) { f.gearSource().open() }
        assertThrows(IOException::class.java) { f.plannerSource().open() }
        assertFalse(f.compare().verified)
        assertTrue(f.rawDocuments().values.all { it == null })
    }

    @Test fun unknownTruncatedNoncanonicalAndDifferentDocumentsAreNotNormalizedIntoEvidence() {
        val f = Fixture()
        val gearRaw = f.originals.getValue(RestorePrimaryReadbackSources.GEAR_PRIMARY_NAME)
        val unknownGear = JSONObject(gearRaw).put("future", true).toString()
        val extraSpaceGear = " " + gearRaw
        for (invalid in listOf(unknownGear, gearRaw.dropLast(2), extraSpaceGear)) {
            f.syntheticGear(invalid)
            assertThrows(IOException::class.java) { f.gearSource().open() }
            assertEquals(invalid, f.rawDocuments()[RestorePrimaryReadbackSources.GEAR_PRIMARY_NAME])
        }
        f.syntheticGear(gearRaw)
        val plannerRaw = f.originals.getValue(RestorePrimaryReadbackSources.PLANNER_PRIMARY_NAME)
        val unknownPlan = JSONArray(plannerRaw).also { it.getJSONObject(0).put("future", true) }.toString()
        f.syntheticPlanner(unknownPlan)
        assertThrows(IOException::class.java) { f.plannerSource().open() }
        assertEquals(unknownPlan, f.rawDocuments()[RestorePrimaryReadbackSources.PLANNER_PRIMARY_NAME])
        val differentPlan = plannerRaw.replace("Fixture trip", "Other trip")
        f.syntheticPlanner(differentPlan)
        assertThrows(IOException::class.java) { f.plannerSource().open() }
        assertFalse(f.compare().verified)
        assertEquals(differentPlan, f.rawDocuments()[RestorePrimaryReadbackSources.PLANNER_PRIMARY_NAME])
    }

    @Test fun rejectedOrUncertainWriteCannotBeUpgradedToConfirmedByReadCache() {
        val f = Fixture()
        val readsBefore = f.reads
        assertThrows(IOException::class.java) { f.adapter.forReadback(GearUpdateResult.Rejected("fixture"), f.plannerReceipt) }
        assertThrows(IOException::class.java) { f.adapter.forReadback(f.gearReceipt, PlannerUpdateResult.WriteFailed("fixture")) }
        assertEquals(readsBefore, f.reads)
        assertEquals(f.originals, f.rawDocuments())
    }

    @Test fun copiedOrForeignReceiptsCannotAuthorizeEvenIdenticalBytes() {
        val f = Fixture()
        val readsBefore = f.reads
        val forged = f.adapter.forReadback(f.gearReceipt.copy(), f.plannerReceipt)
        val foreign = f.foreignAdapter().forReadback(f.gearReceipt, f.plannerReceipt)
        assertThrows(IOException::class.java) { forged.first().open() }
        assertThrows(IOException::class.java) { foreign.first().open() }
        assertThrows(IOException::class.java) { foreign.last().open() }
        assertEquals(readsBefore, f.reads)
        assertEquals(f.originals, f.rawDocuments())
    }

    @Test fun cancellationAfterReadingPreferencesPropagatesWithoutPublishingAStream() {
        val f = Fixture()
        var cancel = false
        val cancellation = CancellationException("synthetic readback cancelled")
        val source = f.gearSource { if (cancel) throw cancellation }
        f.afterRead = { cancel = true }
        val observed = assertThrows(CancellationException::class.java) { source.open() }
        assertSame(cancellation, observed)
        assertEquals(f.originals, f.rawDocuments())
    }
}
