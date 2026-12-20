package ru.dikora.app.data.backup

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.SharedPreferencesGearStorage

/** Isolated internal GEAR payload only; not public ZIP restore or a test of archive-wide rollback. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GearKitMembershipRestoreTest {
    private val app: Context get() = RuntimeEnvironment.getApplication()

    // Seed valid, nonempty old state. Expose only fresh synthetic preferences, and count
    // edit() calls as well as comparing content, so an identical rewrite cannot pass.
    private class Fixture(private val app: Context) {
        private val prefix = "synthetic_gear_members_" + UUID.randomUUID()
        val gear = app.getSharedPreferences(prefix + "_gear", Context.MODE_PRIVATE)
        val maintenance = app.getSharedPreferences(prefix + "_maintenance", Context.MODE_PRIVATE)
        var edits = 0
        val context = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                val pref = when (name) {
                    "dikora_gear" -> gear
                    "dikora_gear_maintenance" -> maintenance
                    else -> error("Unexpected store: $name")
                }
                return object : SharedPreferences by pref {
                    override fun edit(): SharedPreferences.Editor {
                        edits++
                        return pref.edit()
                    }
                }
            }
        }
    }

    private fun snapshot(ids: List<String>, kitId: String, members: Any?): JSONObject {
        val items = JSONArray()
        for (id in ids) items.put(JSONObject().put("id", id).put("name", "Item $id")
            .put("category", "OTHER").put("direction", "UNIVERSAL").put("condition", "GOOD")
            .put("quantity", 1).put("description", "").put("notes", "")
            .put("createdAt", 1L).put("updatedAt", 1L))
        val kit = JSONObject().put("id", kitId).put("name", kitId).put("isBuiltIn", false)
        if (members != null) kit.put("itemIds", members)
        return JSONObject().put("items", items).put("kits", JSONArray().put(kit))
    }

    private fun payload(members: Any?, wrapped: Boolean): Map<String, String> {
        val snap = snapshot(listOf("7", "9"), "incoming-kit", members)
        fun field(value: String) = JSONObject().put("value", value)
        val gear = JSONObject().put("favorite_item_ids_v1", field("""["7"]"""))
        val maintenance = JSONObject().put("events_v1", field("""[{"id":"new-event","gearItemId":"7"}]"""))
        val root = JSONObject().put("stores", JSONObject().put("dikora_gear", gear)
            .put("dikora_gear_maintenance", maintenance))
        if (wrapped) gear.put("snapshot_v1", field(snap.toString())) else root.put("snapshot", snap)
        return mapOf("data/gear.json" to root.toString())
    }

    @Test fun malformedMembershipDoesNotOpenAnyGearEditorOrCountRestores() = runBlocking {
        val f = Fixture(app)
        val old = snapshot(listOf("old"), "old-kit", JSONArray().put("old")).toString()
        assertTrue(f.gear.edit().putString("snapshot_v1", old)
            .putString("favorite_item_ids_v1", """["old"]""").commit())
        assertTrue(f.maintenance.edit().putString("events_v1", """[{"id":"old-event","gearItemId":"old"}]""").commit())
        val existing = SharedPreferencesGearStorage(f.context).load()
        assertTrue("The seeded inventory must be readable before restore", existing is GearLoadResult.Success)
        assertEquals(listOf("old"), (existing as GearLoadResult.Success).snapshot.kits.single().itemIds)
        val gearBefore = f.gear.all.toMap()
        val maintenanceBefore = f.maintenance.all.toMap()
        val invalid = listOf(null, JSONObject.NULL, "7", 7, false, JSONObject(),
            JSONArray().put("9").put(7), JSONArray().put(JSONObject.NULL), JSONArray().put(JSONObject()))
        val manager = BackupArchiveManager(f.context)
        for (mode in listOf(BackupRestoreMode.MERGE_ADD_NEW, BackupRestoreMode.FULL_REPLACE)) {
            for (wrapped in listOf(false, true)) for ((index, bad) in invalid.withIndex()) {
                val label = "$mode wrapped=$wrapped invalidCase=$index"
                val result = manager.applyPayload(payload(bad, wrapped), emptyList(), mode, null)
                assertEquals(label, BackupRestoreExecutionStatus.PARTIAL, result.status)
                assertTrue(label, result.warnings.any { it.startsWith("Ошибка восстановления снаряжения:") })
                assertEquals(label, 0, result.gearItemsRestored)
                assertEquals(label, 0, result.gearKitsRestored)
                assertEquals(label, 0, f.edits)
                assertEquals(label, gearBefore, f.gear.all)
                assertEquals(label, maintenanceBefore, f.maintenance.all)
            }
        }
    }

    @Test fun validMembershipAcceptsEmptyArrayAndPreservesOrderedStringIds() = runBlocking {
        for (ids in listOf(emptyList<String>(), listOf("9", "7"))) {
            val f = Fixture(app)
            val result = BackupArchiveManager(f.context).applyPayload(payload(JSONArray(ids), true),
                emptyList(), BackupRestoreMode.FULL_REPLACE, null)
            assertEquals(result.warnings.toString(), BackupRestoreExecutionStatus.SUCCESS, result.status)
            assertEquals(2, result.gearItemsRestored)
            assertEquals(1, result.gearKitsRestored)
            val saved = JSONObject(requireNotNull(f.gear.getString("snapshot_v1", null)))
                .getJSONArray("kits").getJSONObject(0).getJSONArray("itemIds")
            assertEquals(ids, List(saved.length()) { saved.getString(it) })
            assertEquals("""["7"]""", f.gear.getString("favorite_item_ids_v1", null))
            assertEquals("""[{"id":"new-event","gearItemId":"7"}]""", f.maintenance.getString("events_v1", null))
        }
    }
}
