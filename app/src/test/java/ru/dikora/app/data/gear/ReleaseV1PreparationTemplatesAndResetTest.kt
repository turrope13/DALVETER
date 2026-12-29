package ru.dikora.app.data.gear

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ReleaseV1PreparationTemplatesAndResetTest {
    private fun withStore(block: (SharedPreferences, ReleaseV1PreparationStore) -> Unit) {
        val app = RuntimeEnvironment.getApplication()
        val name = "prep_tmpl_test_" + UUID.randomUUID()
        val prefs = app.getSharedPreferences(name, Context.MODE_PRIVATE)
        try {
            block(prefs, ReleaseV1PreparationStore(prefs))
        } finally {
            assertTrue(app.deleteSharedPreferences(name))
        }
    }

    @Test
    fun resetTakenUnchecksAllItemsWithoutDeletingOrReordering() = withStore { prefs, store ->
        val first = store.add("Термос").getOrThrow().single()
        val second = store.add("Компас").getOrThrow().last()
        store.setTaken(first.id, true).getOrThrow()
        store.setTaken(second.id, true).getOrThrow()

        val afterReset = store.resetTaken().getOrThrow()
        assertEquals(listOf(first.copy(taken = false), second.copy(taken = false)), afterReset)
        assertEquals(afterReset, ReleaseV1PreparationStore(prefs).load().getOrThrow())
    }

    @Test
    fun applyTemplateAppendsOnlyMissingItemsAndPreservesExistingTakenState() = withStore { prefs, store ->
        val custom = store.add("фонарь и запас батареек").getOrThrow().single()
        store.setTaken(custom.id, true).getOrThrow()

        val basePreset = ReleaseV1PreparationTemplates.presets.first { it.id == "base" }
        val updated = store.applyTemplate(basePreset.items).getOrThrow()

        // Existing item preserved with taken = true, case-insensitive duplicate skipped
        assertEquals(custom.copy(taken = true), updated.first())
        assertEquals(basePreset.items.size, updated.size)
        assertEquals(1, updated.count { it.taken })

        // Re-applying the same template is a no-op
        val reapplied = store.applyTemplate(basePreset.items).getOrThrow()
        assertEquals(updated, reapplied)
        assertEquals(updated, ReleaseV1PreparationStore(prefs).load().getOrThrow())
    }

    @Test
    fun invalidOrOverflowingTemplateDoesNotMutateStoredDocument() = withStore { prefs, store ->
        val initial = store.add("Аптечка").getOrThrow()
        val rawBefore = prefs.getString("items_v1", null)

        assertTrue(store.applyTemplate(emptyList()).isFailure)
        assertTrue(store.applyTemplate(listOf("Валидный", "   ")).isFailure)
        assertTrue(store.applyTemplate(listOf("строка\nперенос")).isFailure)
        assertTrue(store.applyTemplate(List(100) { "Пункт $it" }).isFailure)

        assertEquals(rawBefore, prefs.getString("items_v1", null))
        assertEquals(initial, store.load().getOrThrow())
    }

    @Test
    fun allBuiltInTemplatesAreValidAndNonEmpty() = withStore { _, store ->
        assertTrue(ReleaseV1PreparationTemplates.presets.isNotEmpty())
        for (preset in ReleaseV1PreparationTemplates.presets) {
            assertTrue("Preset ${preset.id} must have items", preset.items.isNotEmpty())
            val result = store.applyTemplate(preset.items)
            assertTrue("Preset ${preset.id} must apply cleanly", result.isSuccess)
        }
    }
    @Test fun exclusiveRestoreRejectsBothOperationsWithoutChangingStoredBytes() = withStore { prefs, store ->
        val item = store.add("Карта").getOrThrow().single()
        store.setTaken(item.id, true).getOrThrow()
        val raw = prefs.getString("items_v1", null)
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(store.resetTaken().isFailure)
            assertTrue(store.applyTemplate(listOf("Фонарь")).isFailure)
            assertEquals(raw, prefs.getString("items_v1", null))
        }
        assertTrue(store.resetTaken().isSuccess)
    }

    @Test fun malformedStoredDocumentIsNotReplacedByTemplateOrReset() = withStore { prefs, store ->
        val raw = "[broken"
        assertTrue(prefs.edit().putString("items_v1", raw).commit())
        assertTrue(store.resetTaken().isFailure)
        assertTrue(store.applyTemplate(listOf("Фонарь")).isFailure)
        assertEquals(raw, prefs.getString("items_v1", null))
    }

    @Test fun fullListAcceptsOnlyExistingTemplateItemsAndRejectsNewOnes() = withStore { prefs, store ->
        val raw = JSONArray().apply {
            repeat(100) { index -> put(JSONObject().put("id", UUID.randomUUID().toString()).put("title", "Предмет $index").put("taken", index==0)) }
        }.toString()
        assertTrue(prefs.edit().putString("items_v1", raw).commit())
        val initial = store.load().getOrThrow()
        assertEquals(initial, store.applyTemplate(listOf("предмет 0", "Предмет 0", " ПРЕДМЕТ 1 ")).getOrThrow())
        val afterNoop = prefs.getString("items_v1", null)
        assertTrue(store.applyTemplate(listOf("Предмет 1", "Новый")).isFailure)
        assertEquals(afterNoop, prefs.getString("items_v1", null))
    }

}
