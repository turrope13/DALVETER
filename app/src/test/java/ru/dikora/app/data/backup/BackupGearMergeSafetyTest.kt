package ru.dikora.app.data.backup

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearSnapshot
import ru.dikora.app.data.gear.GearUpdateResult
import ru.dikora.app.data.gear.SharedPreferencesGearStorage

/** Exercises the internal merge only; the public restore gate stays closed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupGearMergeSafetyTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val localItem = item("same-item", "Synthetic local item", 4)
    private val localKit = kit("same-kit", "Synthetic local kit", localItem.id)
    private val archiveConflict = item(localItem.id, "Synthetic archived conflict", 1)
    private val archiveOnly = item("added-item", "Synthetic archive-only item", 2)
    private val archiveKitConflict = kit(localKit.id, "Synthetic archived kit conflict", archiveOnly.id)
    private val archiveKit = kit("added-kit", "Synthetic archive-only kit", archiveOnly.id)
    private val gearPrefs
        get() = context.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)

    @Before fun clearBefore() { assertTrue(gearPrefs.edit().clear().commit()) }
    @After fun clearAfter() { assertTrue(gearPrefs.edit().clear().commit()) }

    @Test
    fun mergeKeepsARealLocalWriteAtItsAuthoritativeRead() = runBlocking {
        val storage = seedLocalGear()
        val concurrentItem = item("local-between", "Synthetic concurrent local item", 3)
        val revisedItem = localItem.copy(quantity = 7, updatedAt = 2_000L)
        val revisedKit = localKit.copy(itemIds = listOf(localItem.id, concurrentItem.id))
        val scheduled = AtomicBoolean(false)
        val localWrite = AtomicReference<GearUpdateResult>()
        assertEquals(0, LocalRestoreWriteBarrier.instance.state().writers)

        // Put a real storage writer immediately before the merge transaction reads its
        // authoritative snapshot. In the old split read/write path, the earlier ordinary
        // read has already returned stale data. Reentrant monitor/lease entry makes the
        // interleaving deterministic without sleeps or manipulating a returned snapshot.
        val interleaved = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                val actual = super.getSharedPreferences(name, mode)
                if (name != SharedPreferencesGearStorage.PREFERENCES_NAME) return actual
                return object : SharedPreferences by actual {
                    override fun getString(key: String?, defValue: String?): String? {
                        if (key == "snapshot_v1" && LocalRestoreWriteBarrier.instance.state().writers > 0 &&
                            scheduled.compareAndSet(false, true)
                        ) {
                            // Use the unwrapped context: the real independent store commits and reads back.
                            localWrite.set(storage.update { before ->
                                assertEquals(listOf(localItem), before.items)
                                assertEquals(listOf(localKit), before.kits)
                                GearSnapshot(listOf(revisedItem, concurrentItem), listOf(revisedKit))
                            })
                        }
                        return actual.getString(key, defValue)
                    }
                }
            }
        }

        val result = merge(BackupArchiveManager(interleaved))
        assertTrue("The real local writer was not interleaved", scheduled.get())
        assertEquals(
            GearUpdateResult.Updated(GearSnapshot(listOf(revisedItem, concurrentItem), listOf(revisedKit))),
            localWrite.get()
        )
        assertEquals(BackupRestoreExecutionStatus.SUCCESS, result.status)
        assertContents(
            GearSnapshot(listOf(revisedItem, concurrentItem, archiveOnly), listOf(revisedKit, archiveKit)),
            readGear(storage)
        )
        assertEquals("Both writer leases must have closed", 0, LocalRestoreWriteBarrier.instance.state().writers)
    }

    @Test
    fun mergeReceiptsCountOnlyNewItemsAndKitsAndCountZeroOnReplay() = runBlocking {
        val storage = seedLocalGear()
        val manager = BackupArchiveManager(context)
        val first = merge(manager)
        val afterFirst = readGear(storage)
        val replay = merge(manager)
        val afterReplay = readGear(storage)

        assertEquals(BackupRestoreExecutionStatus.SUCCESS, first.status)
        assertEquals(BackupRestoreExecutionStatus.SUCCESS, replay.status)
        assertTrue(first.warnings.isEmpty())
        assertTrue(replay.warnings.isEmpty())
        assertContents(GearSnapshot(listOf(localItem, archiveOnly), listOf(localKit, archiveKit)), afterFirst)
        assertEquals("Replaying an archive cannot change its already-merged records", afterFirst, afterReplay)
        assertEquals(
            "Existing item/kit IDs are not restored a second time",
            listOf(1 to 1, 0 to 0),
            listOf(first.gearItemsRestored to first.gearKitsRestored, replay.gearItemsRestored to replay.gearKitsRestored)
        )
    }

    private fun seedLocalGear(): SharedPreferencesGearStorage {
        val storage = SharedPreferencesGearStorage(context)
        val snapshot = GearSnapshot(listOf(localItem), listOf(localKit))
        assertEquals(GearUpdateResult.Updated(snapshot), storage.update { snapshot })
        assertEquals(snapshot, readGear(storage))
        return storage
    }

    private fun readGear(storage: SharedPreferencesGearStorage): GearSnapshot =
        (storage.load() as GearLoadResult.Success).snapshot

    private fun assertContents(expected: GearSnapshot, actual: GearSnapshot) {
        assertEquals(expected.items.size, actual.items.size)
        assertEquals(expected.items.associateBy { it.id }, actual.items.associateBy { it.id })
        assertEquals(expected.kits.size, actual.kits.size)
        assertEquals(expected.kits.associateBy { it.id }, actual.kits.associateBy { it.id })
    }

    private suspend fun merge(manager: BackupArchiveManager): BackupRestoreOutcome {
        val items = JSONArray()
        for (row in listOf(archiveConflict, archiveOnly)) {
            items.put(JSONObject().put("id", row.id).put("name", row.name)
                .put("category", row.category.name).put("direction", row.direction.name)
                .put("condition", row.condition.name).put("quantity", row.quantity)
                .put("createdAt", row.createdAt).put("updatedAt", row.updatedAt))
        }
        val kits = JSONArray()
        for (row in listOf(archiveKitConflict, archiveKit)) {
            kits.put(JSONObject().put("id", row.id).put("name", row.name)
                .put("itemIds", JSONArray(row.itemIds)).put("isBuiltIn", row.isBuiltIn))
        }
        val archived = JSONObject().put("snapshot", JSONObject().put("items", items).put("kits", kits))
        return manager.applyPayload(
            mapOf("data/gear.json" to archived.toString()), emptyList(), BackupRestoreMode.MERGE_ADD_NEW, null
        )
    }

    private fun item(id: String, name: String, quantity: Int) = GearItem(
        id = id, name = name, category = GearCategory.CAMPING, direction = GearDirection.UNIVERSAL,
        photoFileName = null, brand = null, model = null, purchasedAt = null, condition = GearCondition.GOOD,
        cost = null, quantity = quantity, description = "", notes = "", createdAt = 1_000L, updatedAt = 1_000L
    )

    private fun kit(id: String, name: String, memberId: String) = GearKit(id, name, listOf(memberId), false)
}
