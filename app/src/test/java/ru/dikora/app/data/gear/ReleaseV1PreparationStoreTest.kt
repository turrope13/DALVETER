package ru.dikora.app.data.gear

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ReleaseV1PreparationStoreTest {
    private fun withStore(block: (SharedPreferences, ReleaseV1PreparationStore) -> Unit) {
        val app = RuntimeEnvironment.getApplication()
        val name = "prep_test_" + UUID.randomUUID()
        val prefs = app.getSharedPreferences(name, Context.MODE_PRIVATE)
        try { block(prefs, ReleaseV1PreparationStore(prefs)) }
        finally { assertTrue(app.deleteSharedPreferences(name)) }
    }

    @Test fun customItemsAndTakenStatePersistAcrossInstances() = withStore { prefs, store ->
        assertTrue(store.load().getOrThrow().isEmpty())
        val first = store.add("  Термос  ").getOrThrow().single()
        val second = store.add("Фонарь").getOrThrow().last()
        assertEquals("Термос", first.title)
        assertFalse(first.taken)
        assertNotEquals(first.id, second.id)
        val marked = ReleaseV1PreparationStore(prefs).setTaken(first.id, true).getOrThrow()
        assertEquals(listOf(first.copy(taken = true), second), marked)
        assertEquals(marked, ReleaseV1PreparationStore(prefs).load().getOrThrow())
        assertEquals(listOf(first, second), store.setTaken(first.id, false).getOrThrow())
    }

    @Test fun deletionRetainsOtherItemsAndTheirProgress() = withStore { prefs, store ->
        val first = store.add("Вода").getOrThrow().single()
        val second = store.add("Карта").getOrThrow().last()
        store.setTaken(second.id, true).getOrThrow()
        assertEquals(listOf(second.copy(taken = true)), store.delete(first.id).getOrThrow())
        assertEquals(listOf(second.copy(taken = true)), ReleaseV1PreparationStore(prefs).load().getOrThrow())
    }

    @Test fun invalidChangesDoNotOverwriteStoredDocument() = withStore { prefs, store ->
        val current = store.add("Аптечка").getOrThrow()
        val raw = prefs.getString("items_v1", null)
        assertTrue(store.add(" ").isFailure)
        assertTrue(store.add("x".repeat(101)).isFailure)
        assertTrue(store.add("строка\nстрока").isFailure)
        assertTrue(store.setTaken(UUID.randomUUID().toString(), true).isFailure)
        assertTrue(store.delete(UUID.randomUUID().toString()).isFailure)
        assertEquals(raw, prefs.getString("items_v1", null))
        assertEquals(current, store.load().getOrThrow())
    }

    @Test fun malformedOrUnknownFieldsAreNotSilentlyReplaced() = withStore { prefs, store ->
        val id = UUID.randomUUID().toString()
        for (raw in listOf("[broken", "[{\"id\":\"$id\",\"title\":\"X\",\"taken\":\"true\"}]", "[{\"id\":\"$id\",\"title\":\"X\",\"taken\":false,\"extra\":true}]")) {
            assertTrue(prefs.edit().putString("items_v1", raw).commit())
            assertTrue(store.load().isFailure)
            assertTrue(store.add("Новая запись").isFailure)
            assertEquals(raw, prefs.getString("items_v1", null))
        }
    }

    @Test fun itemCountLimitPreservesExistingChecklist() = withStore { prefs, store ->
        val raw = JSONArray().apply {
            repeat(100) { index -> put(JSONObject().put("id", UUID.randomUUID().toString()).put("title", "Предмет $index").put("taken", false)) }
        }.toString()
        assertTrue(prefs.edit().putString("items_v1", raw).commit())
        assertEquals(100, store.load().getOrThrow().size)
        assertTrue(store.add("Ещё").isFailure)
        assertEquals(raw, prefs.getString("items_v1", null))
    }

    @Test fun renamePreservesIdentityCheckmarksAndOrder() = withStore { prefs, store ->
        val first = store.add("Термос").getOrThrow().single()
        val second = store.add("Карта").getOrThrow().last()
        store.setTaken(first.id, true).getOrThrow()
        val expected = listOf(first.copy(title = "Термос с водой", taken = true), second)
        assertEquals(expected, store.rename(first.id, first.title, " Термос с водой ").getOrThrow())
        assertEquals(expected, ReleaseV1PreparationStore(prefs).load().getOrThrow())
        val json = JSONArray(prefs.getString("items_v1", null)!!)
        assertEquals(setOf("id", "title", "taken"), json.getJSONObject(0).keys().asSequence().toSet())
    }

    @Test fun renameRejectsInvalidMissingAndStaleTitlesWithoutChangingBytes() = withStore { prefs, store ->
        val item = store.add("Вода").getOrThrow().single()
        val renamed = store.rename(item.id, item.title, "Термос").getOrThrow()
        val raw = prefs.getString("items_v1", null)
        assertTrue(store.rename(item.id, item.title, "Другое").isFailure)
        for (invalid in listOf(" ", "x".repeat(101), "Строка\nСтрока")) {
            assertTrue(store.rename(item.id, "Термос", invalid).isFailure)
        }
        assertTrue(store.rename(UUID.randomUUID().toString(), "Термос", "Вода").isFailure)
        assertEquals(raw, prefs.getString("items_v1", null))
        assertEquals(renamed, store.load().getOrThrow())
    }
}
