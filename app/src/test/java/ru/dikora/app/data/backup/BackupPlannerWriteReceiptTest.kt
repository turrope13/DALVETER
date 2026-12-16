package ru.dikora.app.data.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerUpdateResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupPlannerWriteReceiptTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val stores = listOf(
        Triple("dikora_planner_favorites", "favorite_plan_ids_v1", """["existing-plan"]"""),
        Triple("dikora_planner_gear_prep", "item_states_v1", """[{"planItemId":"existing-plan_item","checked":true}]"""),
        Triple("dikora_planner_trip_links", "trip_links_v1", """{"links":[{"planId":"existing-plan","outingId":"existing-outing"}]}""")
    )

    @Before fun setUp() = clearFixtures()

    @After fun tearDown() = clearFixtures()

    private fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    private fun clearFixtures() {
        prefs(SharedPreferencesPlannerStorage.PREFERENCES_NAME).edit().clear().commit()
        stores.forEach { (name, _, _) -> prefs(name).edit().clear().commit() }
    }

    @Test fun rejectedPlanSnapshotCannotBeCountedOrOverwriteRelatedPlannerRecords() = runBlocking {
        val original = "[synthetic invalid existing plan document"
        val planPrefs = prefs(SharedPreferencesPlannerStorage.PREFERENCES_NAME)
        assertTrue(planPrefs.edit().putString("plans_v1", original).commit())
        stores.forEach { (name, key, saved) -> assertTrue(prefs(name).edit().putString(key, saved).commit()) }
        val storage = SharedPreferencesPlannerStorage(context)
        assertTrue(storage.load() is PlannerLoadResult.Failure)
        var transformed = false
        assertTrue(storage.update { existing -> transformed = true; existing } is PlannerUpdateResult.Rejected)
        assertFalse(transformed)

        // Test the dormant internal helper, not public restore. All preferences above are synthetic.
        val result = BackupArchiveManager(context).applyPayload(
            plannerPayload(), emptyList(), BackupRestoreMode.FULL_REPLACE, null
        )

        assertEquals("Rejected PLANNER persistence cannot report success", BackupRestoreExecutionStatus.PARTIAL, result.status)
        assertEquals(0, result.plannerPlansRestored)
        assertTrue(result.warnings.any { it.contains("PLANNER") })
        assertEquals(original, planPrefs.getString("plans_v1", null))
        stores.forEach { (name, key, saved) -> assertEquals(name, saved, prefs(name).getString(key, null)) }
    }

    private fun plannerPayload(): Map<String, String> {
        val plan = JSONObject().put("id", "fixture-plan").put("title", "Synthetic trip")
            .put("type", "FISHING").put("status", "PLANNED")
            .put("startsAt", 1000L).put("durationMinutes", 60)
            .put("createdAt", 1000L).put("updatedAt", 1000L)
        val replacements = listOf(
            """["fixture-plan"]""",
            """[{"planItemId":"fixture-plan_item","checked":true}]""",
            """{"links":[{"planId":"fixture-plan","outingId":"fixture-outing"}]}"""
        )
        val sidecars = JSONObject()
        stores.zip(replacements).forEach { (store, source) ->
            val (name, key) = store
            sidecars.put(name, JSONObject().put(key, JSONObject().put("value", source)))
        }
        return mapOf("data/planner.json" to JSONObject()
            .put("plans", JSONArray().put(plan)).put("stores", sidecars).toString())
    }
}
