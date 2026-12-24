package ru.dikora.app.data.backup

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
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
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearUpdateResult
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import java.util.concurrent.atomic.AtomicInteger

/** Internal test seam only: nothing here calls public restore or relaxes its safety gate. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupGearWriteReceiptTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val gearPrefs get() = context.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val maintenancePrefs get() = context.getSharedPreferences("dikora_gear_maintenance", Context.MODE_PRIVATE)

    @Before fun setUp() = clearFixtures()

    @After fun tearDown() = clearFixtures()

    private fun clearFixtures() {
        gearPrefs.edit().clear().commit()
        maintenancePrefs.edit().clear().commit()
    }

    @Test fun rejectedGearSnapshotIsNotAReportedRollbackSuccessOrCountedAsRestored() = runBlocking {
        val unreadable = "{synthetic invalid existing snapshot"
        assertTrue(gearPrefs.edit().putString("snapshot_v1", unreadable).commit())
        assertTrue(gearPrefs.edit().putString("favorite_item_ids_v1", "[]").commit())
        assertTrue(maintenancePrefs.edit().putString("events_v1", "[]").commit())
        val storage = SharedPreferencesGearStorage(context)
        assertTrue(storage.load() is GearLoadResult.Failure)
        val transformed = AtomicInteger()
        assertTrue(storage.update { inherited -> transformed.incrementAndGet(); inherited } is GearUpdateResult.Rejected)
        assertEquals(0, transformed.get())

        val result = BackupArchiveManager(context).applyPayload(
            payload(withRelatedRecords = true), emptyList(), BackupRestoreMode.FULL_REPLACE, null
        )

        assertEquals("Rejected GEAR persistence cannot report success", BackupRestoreExecutionStatus.PARTIAL, result.status)
        assertEquals(0, result.gearItemsRestored)
        assertEquals(0, result.gearKitsRestored)
        assertTrue(result.warnings.any { it.contains("GEAR") })
        assertEquals(unreadable, gearPrefs.getString("snapshot_v1", null))
        assertEquals("[]", gearPrefs.getString("favorite_item_ids_v1", null))
        assertEquals("[]", maintenancePrefs.getString("events_v1", null))
    }

    @Test fun unconfirmedGearCommitIsNotCountedEvenWhenNoExceptionEscapesStorage() = runBlocking {
        val writes = AtomicInteger()
        val wrapped = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                val actual = super.getSharedPreferences(name, mode)
                if (name != SharedPreferencesGearStorage.PREFERENCES_NAME) return actual
                return object : SharedPreferences by actual {
                    override fun edit(): SharedPreferences.Editor {
                        val editor = actual.edit()
                        return object : SharedPreferences.Editor by editor {
                            override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                                editor.putString(key, value)
                                return this
                            }
                            override fun commit(): Boolean {
                                writes.incrementAndGet()
                                return false
                            }
                        }
                    }
                }
            }
        }

        val result = BackupArchiveManager(wrapped).applyPayload(
            payload(), emptyList(), BackupRestoreMode.FULL_REPLACE, null
        )

        assertEquals(1, writes.get())
        assertEquals("Unconfirmed GEAR persistence cannot report success", BackupRestoreExecutionStatus.PARTIAL, result.status)
        assertEquals(0, result.gearItemsRestored)
        assertEquals(0, result.gearKitsRestored)
        assertTrue(result.warnings.any { it.contains("GEAR") })
        assertNull(gearPrefs.getString("snapshot_v1", null))
    }

    @Test fun confirmedGearWriteKeepsTheExistingSuccessCounts() = runBlocking {
        val result = BackupArchiveManager(context).applyPayload(
            payload(), emptyList(), BackupRestoreMode.FULL_REPLACE, null
        )
        assertEquals(BackupRestoreExecutionStatus.SUCCESS, result.status)
        assertEquals(1, result.gearItemsRestored)
        assertEquals(1, result.gearKitsRestored)
        val stored = (SharedPreferencesGearStorage(context).load() as GearLoadResult.Success).snapshot
        assertEquals("fixture-item", stored.items.single().id)
        assertEquals(listOf("fixture-item"), stored.kits.single().itemIds)
    }

    @Test fun invalidIncomingQuantityCannotReplaceValidLocalGear() = runBlocking {
        val manager = BackupArchiveManager(context)
        val snapshot = JSONObject(payload(quantity = 7).getValue("data/gear.json")).getJSONObject("snapshot")
        val item = snapshot.getJSONArray("items").getJSONObject(0)
            .put("brand", "Synthetic brand").put("model", "Synthetic model")
            .put("description", "").put("notes", "")
        suspend fun restore(): BackupRestoreOutcome {
            val wrapped = JSONObject().put("type", "string").put("value", snapshot.toString())
            val gearStore = JSONObject().put("snapshot_v1", wrapped)
            val archive = JSONObject().put("schemaVersion", 1)
                .put("stores", JSONObject().put("dikora_gear", gearStore))
            return manager.applyPayload(
                mapOf("data/gear.json" to archive.toString()), emptyList(), BackupRestoreMode.FULL_REPLACE, null
            )
        }
        fun storedQuantity(): Int = (SharedPreferencesGearStorage(context).load() as GearLoadResult.Success)
            .snapshot.items.single().quantity

        assertEquals(BackupRestoreExecutionStatus.SUCCESS, restore().status)
        assertEquals(7, storedQuantity())
        val before = requireNotNull(gearPrefs.getString("snapshot_v1", null))

        for (invalid in listOf<Number>(1.5, -1)) {
            item.put("quantity", invalid)
            val result = restore()

            assertEquals("An invalid quantity must not replace the valid local quantity", 7, storedQuantity())
            assertEquals(before, gearPrefs.getString("snapshot_v1", null))
            assertEquals(BackupRestoreExecutionStatus.PARTIAL, result.status)
            assertEquals(0, result.gearItemsRestored)
            assertEquals(0, result.gearKitsRestored)
            assertEquals(listOf("Ошибка восстановления снаряжения: Некорректное количество предмета GEAR."), result.warnings)
        }
    }

    @Test fun exhaustedGearQuantityFromLocalStoreCanBeRestored() = runBlocking {
        val manager = BackupArchiveManager(context)
        val storage = SharedPreferencesGearStorage(context)
        assertEquals(BackupRestoreExecutionStatus.SUCCESS, manager.applyPayload(
            payload(quantity = 7), emptyList(), BackupRestoreMode.FULL_REPLACE, null
        ).status)
        assertTrue(storage.update { current ->
            current.copy(items = current.items.map { it.copy(quantity = 0) })
        } is GearUpdateResult.Updated)
        val zeroSnapshot = requireNotNull(gearPrefs.getString("snapshot_v1", null))
        assertTrue(storage.update { current ->
            current.copy(items = current.items.map { it.copy(quantity = 7) })
        } is GearUpdateResult.Updated)

        val wrapper = JSONObject().put("type", "string").put("value", zeroSnapshot)
        val archive = JSONObject().put("schemaVersion", 1).put(
            "stores", JSONObject().put("dikora_gear", JSONObject().put("snapshot_v1", wrapper))
        )
        val result = manager.applyPayload(
            mapOf("data/gear.json" to archive.toString()), emptyList(), BackupRestoreMode.FULL_REPLACE, null
        )
        assertEquals(BackupRestoreExecutionStatus.SUCCESS, result.status)
        assertEquals(1, result.gearItemsRestored)
        assertEquals(1, result.gearKitsRestored)
        val stored = (storage.load() as GearLoadResult.Success).snapshot
        assertEquals(0, stored.items.single().quantity)
        assertEquals(listOf("fixture-item"), stored.kits.single().itemIds)
    }

    private fun payload(withRelatedRecords: Boolean = false, quantity: Int = 1): Map<String, String> {
        val item = JSONObject().put("id", "fixture-item").put("name", "Synthetic gear")
            .put("category", "CAMPING").put("direction", "UNIVERSAL").put("condition", "GOOD")
            .put("quantity", quantity).put("createdAt", 1000L).put("updatedAt", 1000L)
        val kit = JSONObject().put("id", "fixture-kit").put("name", "Synthetic kit")
            .put("itemIds", JSONArray(listOf("fixture-item"))).put("isBuiltIn", false)
        val root = JSONObject().put("snapshot", JSONObject().put("items", JSONArray().put(item)).put("kits", JSONArray().put(kit)))
        if (withRelatedRecords) {
            val favorite = JSONObject().put("value", JSONArray(listOf("fixture-item")).toString())
            val event = JSONObject().put("id", "fixture-maintenance")
            val maintenance = JSONObject().put("value", JSONArray().put(event).toString())
            root.put("stores", JSONObject()
                .put("dikora_gear", JSONObject().put("favorite_item_ids_v1", favorite))
                .put("dikora_gear_maintenance", JSONObject().put("events_v1", maintenance)))
        }
        return mapOf("data/gear.json" to root.toString())
    }
}
