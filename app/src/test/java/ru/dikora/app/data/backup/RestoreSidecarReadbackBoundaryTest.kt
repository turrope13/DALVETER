package ru.dikora.app.data.backup

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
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
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestoreSidecarReadbackBoundaryTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun logicalReadbackCanMatchTwoSidecarsWhoseWritesWereRejected() {
        val fixture = Fixture()
        assertTrue(fixture.gearFavoriteResult.isFailure)
        assertTrue(fixture.plannerFavoriteResult.isFailure)
        assertEquals(setOf("fixture-gear"), fixture.gearFavorites.load().getOrThrow())
        assertEquals(setOf("fixture-plan"), fixture.planFavorites.load().getOrThrow())
        assertEquals(listOf("[]", "[]"), fixture.fixtureBackingFavorites())

        // Intentional negative example: byte equality is not receipt or durability evidence.
        // The production verifier is read-only and is not given any successful sidecar receipt.
        val logicalOnly = fixture.verify(readback = fixture::unsafeFavoriteReadbackForTest)
        assertTrue(logicalOnly.reason.orEmpty(), logicalOnly.verified)
        assertEquals(listOf("[]", "[]"), fixture.fixtureBackingFavorites())
        assertEquals(2, fixture.failedCommits)
        val completeLooking = BackupValidationReport(
            status = BackupValidationStatus.VALID,
            archiveCompleteness = PortableDataStatus.COMPLETE,
            consistency = BackupConsistencyStatus.CONSISTENT
        )
        val gate = BackupArchiveManager(fixture.context).assessRestoreSafety(completeLooking)
        assertNotEquals("Matching readback must not authorize public restore", PortableDataStatus.COMPLETE, gate.status)
        assertTrue(gate.reasons.any { it.contains("rollback", ignoreCase = true) })
    }

    @Test fun staleOrMovedOperationEvidenceNeverOpensLogicalReadbackSources() {
        val fixture = Fixture()
        val other = RestoreOperationJournal.Record(UUID.randomUUID(), RestoreJournalPhase.APPLYING)
        fun neverRead(): List<RestoreSnapshotSource> = error("An unrelated or stale operation must not access logical sources")
        val stale = fixture.verify(
            current = fixture.operation.copy(state = RestoreJournalPhase.ROLLING_BACK),
            readback = ::neverRead
        )
        assertEquals("Readback operation or isolation changed", stale.reason)

        val unrelated = fixture.verify(current = other, readback = ::neverRead)
        assertEquals("Readback operation or isolation changed", unrelated.reason)

        val missingReference = fixture.verify(expected = other, current = other, readback = ::neverRead)
        assertFalse(missingReference.verified)
        fixture.copyPinnedRecordUnderWrongId(other.id)
        val movedReference = fixture.verify(expected = other, current = other, readback = ::neverRead)
        assertFalse(movedReference.verified)
        val commitsBefore = fixture.failedCommits
        assertTrue(fixture.verify(readback = fixture::unsafeFavoriteReadbackForTest).verified)
        assertEquals(commitsBefore, fixture.failedCommits)
    }

    private inner class Fixture {
        private val app = ApplicationProvider.getApplicationContext<Context>()
        private val prefix = "restore_sidecar_boundary_${UUID.randomUUID()}_"
        private val gearPrefsName = SharedPreferencesGearStorage.PREFERENCES_NAME
        private val planPrefsName = SharedPreferencesPlannerStorage.PREFERENCES_NAME
        private val planFavoritePrefsName = "dikora_planner_favorites"
        private val gearFavoriteKey = "favorite_item_ids_v1"
        private val planFavoriteKey = "favorite_plan_ids_v1"
        private val sidecarKeys: Set<Pair<String, String?>> = setOf(gearPrefsName to gearFavoriteKey, planFavoritePrefsName to planFavoriteKey)
        private val seenInMemoryOnly = mutableMapOf<Pair<String, String?>, String?>()
        private var editsForbidden = false
        var failedCommits = 0
            private set

        private fun rawPrefs(name: String) = app.getSharedPreferences(prefix + name, Context.MODE_PRIVATE)
        val context: Context = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                check(name == gearPrefsName || name == planPrefsName || name == planFavoritePrefsName)
                val actual = rawPrefs(name)
                return object : SharedPreferences by actual {
                    override fun getString(key: String?, defValue: String?): String? =
                        if ((name to key) in seenInMemoryOnly) seenInMemoryOnly[name to key]
                        else actual.getString(key, defValue)

                    override fun edit(): SharedPreferences.Editor {
                        check(!editsForbidden) { "Verification attempted to edit preferences" }
                        val editor = actual.edit()
                        var memoryOnlyUpdate: Pair<Pair<String, String?>, String?>? = null
                        return object : SharedPreferences.Editor by editor {
                            override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                                val target = name to key
                                if (target in sidecarKeys) memoryOnlyUpdate = target to value else editor.putString(key, value)
                                return this
                            }

                            override fun commit(): Boolean {
                                val pending = memoryOnlyUpdate ?: return editor.commit()
                                seenInMemoryOnly[pending.first] = pending.second
                                failedCommits++
                                return false
                            }
                        }
                    }
                }
            }
        }
        private val planner = SharedPreferencesPlannerStorage(context)
        private val gear = SharedPreferencesGearStorage(context)
        val gearFavorites = GearFavoriteStore(context)
        val planFavorites = PlannerFavoriteStore(context)
        val gearFavoriteResult: Result<Set<String>>
        val plannerFavoriteResult: Result<Set<String>>
        private val primary = RestorePrimaryReadbackSources(gear, planner)
        private val gearReceipt: GearUpdateResult.Updated
        private val plannerReceipt: PlannerUpdateResult.Updated
        private val snapshotRoot = folder.newFolder()
        private val referenceRoot = folder.newFolder()
        private val snapshots = RestoreSnapshotStore(snapshotRoot, 65_536L)
        private val references = RestoreSnapshotReferenceStore(referenceRoot)
        private val verifier = RestoreLiveReadbackVerifier(references, snapshots)
        val operation: RestoreOperationJournal.Record
        private val gearFavoritesName = "gear.favorites-v1.json"
        private val plannerFavoritesName = "planner.favorites-v1.json"

        init {
            assertTrue(rawPrefs(gearPrefsName).edit().putString(gearFavoriteKey, "[]").commit())
            assertTrue(rawPrefs(planFavoritePrefsName).edit().putString(planFavoriteKey, "[]").commit())
            val item = GearItem("fixture-gear", "Synthetic backpack", GearCategory.CAMPING, GearDirection.UNIVERSAL,
                null, null, null, null, GearCondition.GOOD, null, 1, "", "", 1L, 1L)
            gearReceipt = gear.update { GearSnapshot(listOf(item), emptyList()) } as GearUpdateResult.Updated
            val plan = PlannerPlan("fixture-plan", "Synthetic plan", PlannerTripType.REST, 1000L, 60,
                null, "", "", PlannerStatus.PREPARING, emptyList(), emptyList(), emptyList(), 1L, 1L)
            plannerReceipt = planner.update { listOf(plan) } as PlannerUpdateResult.Updated

            val journal = RestoreOperationJournal(folder.newFolder())
            val before = primary.forReadback(gearReceipt, plannerReceipt) + listOf(
                fixed(gearFavoritesName, "[]"), fixed(plannerFavoritesName, "[]")
            )
            val target = primary.forReadback(gearReceipt, plannerReceipt) + listOf(
                fixed(gearFavoritesName, canonicalFavorites(setOf(item.id))),
                fixed(plannerFavoritesName, canonicalFavorites(setOf(plan.id)))
            )
            val prepared = RestorePreparationCoordinator(journal, snapshots, references)
                .prepare(before, target, isolationStillHeld = { true })
            operation = journal.transition(prepared, RestoreJournalPhase.APPLYING)

            // These are synthetic attempts before verification, not a production restore adapter.
            gearFavoriteResult = gearFavorites.setFavorite(item.id, true)
            plannerFavoriteResult = planFavorites.setFavorite(plan.id, true)
            editsForbidden = true
        }

        private fun fixed(name: String, value: String) =
            RestoreSnapshotSource(name) { ByteArrayInputStream(value.toByteArray()) }

        private fun canonicalFavorites(ids: Set<String>) = JSONArray(ids.sorted()).toString()

        fun unsafeFavoriteReadbackForTest(): List<RestoreSnapshotSource> =
            primary.forReadback(gearReceipt, plannerReceipt) + listOf(
                fixed(gearFavoritesName, canonicalFavorites(gearFavorites.load().getOrThrow())),
                fixed(plannerFavoritesName, canonicalFavorites(planFavorites.load().getOrThrow()))
            )

        fun fixtureBackingFavorites(): List<String?> = listOf(
            rawPrefs(gearPrefsName).getString(gearFavoriteKey, null),
            rawPrefs(planFavoritePrefsName).getString(planFavoriteKey, null)
        )

        fun copyPinnedRecordUnderWrongId(otherId: UUID) {
            File(referenceRoot, "${operation.id}.refs").copyTo(File(referenceRoot, "$otherId.refs"))
        }

        fun verify(
            expected: RestoreOperationJournal.Record = operation,
            current: RestoreOperationJournal.Record = operation,
            readback: () -> List<RestoreSnapshotSource>
        ): RestoreCheckpointVerification = verifier.verify(
            expected, RestoreCheckpointRole.CANDIDATE, { current }, { true }, readback
        )
    }
}
