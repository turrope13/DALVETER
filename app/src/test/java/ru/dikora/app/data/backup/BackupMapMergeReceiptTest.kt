package ru.dikora.app.data.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceUpdateResult

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupMapMergeReceiptTest {
    @Test fun mergeCountsOnlyNewPlacesAndReplayCountsZero() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val manager = BackupArchiveManager(context)
        val archived = PlaceEntry("same-id", "Архивное название", "", 1000L)
        val added = PlaceEntry("new-id", "Новое место", "", 2000L)
        val local = PlaceEntry("same-id", "Локальное название", "", 1000L)

        // Real serialized place rows, nested exactly as prepareInternal() exports them.
        assertTrue(store.updatePlaces { listOf(archived, added) } is PlaceUpdateResult.Updated)
        val saved = requireNotNull(prefs.getString("saved_places", null))
        val wrapper = JSONObject().put("type", "string").put("value", saved)
        val stores = JSONObject().put("dikora_local", JSONObject().put("saved_places", wrapper))
        val payload = mapOf("data/map.json" to JSONObject().put("schemaVersion", 1).put("stores", stores).toString())
        assertTrue(store.updatePlaces { listOf(local) } is PlaceUpdateResult.Updated)

        fun rows() = (store.loadPlaces() as PlaceLoadResult.Success).places
        val initial = rows()
        val first = manager.applyPayload(payload, emptyList(), BackupRestoreMode.MERGE_ADD_NEW, null)
        val afterFirst = rows()
        val replay = manager.applyPayload(payload, emptyList(), BackupRestoreMode.MERGE_ADD_NEW, null)
        val afterReplay = rows()

        assertEquals(BackupRestoreExecutionStatus.SUCCESS, first.status)
        assertEquals(BackupRestoreExecutionStatus.SUCCESS, replay.status)
        assertEquals(listOf(local), initial)
        assertEquals(listOf(local, added), afterFirst)
        assertEquals(afterFirst, afterReplay)
        assertEquals("A local ID is not a restored place, including when every incoming ID already exists",
            listOf(afterFirst.size - initial.size, afterReplay.size - afterFirst.size),
            listOf(first.placesRestored, replay.placesRestored))
    }
}
