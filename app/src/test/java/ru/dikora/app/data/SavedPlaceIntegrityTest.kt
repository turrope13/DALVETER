package ru.dikora.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SavedPlaceIntegrityTest {
    private val key = "saved_places"
    private val prefs: SharedPreferences
        get() = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("saved-place-integrity", Context.MODE_PRIVATE)

    private fun seed(raw: String): LocalStore {
        check(prefs.edit().clear().putString(key, raw).commit())
        return LocalStore(prefs)
    }

    private fun assertRejectedUnchanged(raw: String) {
        val store = seed(raw)
        assertTrue(store.updatePlaces { emptyList() } is PlaceUpdateResult.Rejected)
        assertEquals(raw, prefs.getString(key, null))
    }

    @Test fun unknownFieldIsReadableButNotDestructivelyRewritten() {
        val raw = """[{"id":"a","name":"old","note":"","createdAt":1,"future":{"precision":1.200}}]"""
        val store = seed(raw)
        assertTrue(store.loadPlaces() is PlaceLoadResult.Success)
        assertTrue(store.updatePlaces { rows -> rows.map { it.copy(name = "new") } }
            is PlaceUpdateResult.Rejected)
        assertEquals(raw, prefs.getString(key, null))
    }

    @Test fun rejectsDuplicateObjectKeyAndTrailingContent() {
        assertRejectedUnchanged("""[{"id":"a","id":"b"}]""")
        assertRejectedUnchanged("""[{"id":"a"}] []""")
        assertRejectedUnchanged("""[{"id":"a"},]""")
    }

    @Test fun rejectsInvalidOrAmbiguousIdentifiers() {
        assertRejectedUnchanged("""[{"id":"a"},{"id":"a"}]""")
        assertRejectedUnchanged("""[{"id":" "}]""")
        assertRejectedUnchanged("""[{"id":12}]""")
        assertRejectedUnchanged("""[{"name":"old"}]""")
    }

    @Test fun rejectsLossyTypeCoercionBeforeMutation() {
        assertRejectedUnchanged("""[{"id":"a","createdAt":1.5}]""")
        assertRejectedUnchanged("""[{"id":"a","name":{"value":"old"}}]""")
    }

    @Test fun acceptsValidLegacyPlaceAndPreservesItsId() {
        val store = seed("""[{"id":"a","name":"old","note":"n","createdAt":1}]""")
        val result = store.updatePlaces { rows -> rows.map { it.copy(name = "new") } }
        assertTrue(result is PlaceUpdateResult.Updated)
        assertEquals("a", store.places().single().id)
        assertEquals("new", store.places().single().name)
    }

    @Test fun validatesNewRowsBeforeCommit() {
        val raw = """[{"id":"a","name":"old","note":"","createdAt":1}]"""
        val store = seed(raw)
        assertTrue(store.updatePlaces { it + it.first() } is PlaceUpdateResult.Rejected)
        assertTrue(store.updatePlaces { it.map { row -> row.copy(isPrivate = false) } }
            is PlaceUpdateResult.Rejected)
        assertTrue(store.updatePlaces { it.map { row -> row.copy(latitude = 90.1, longitude = 0.0) } }
            is PlaceUpdateResult.Rejected)
        assertEquals(raw, prefs.getString(key, null))
    }

    @Test fun exclusiveRestoreAdmissionBlocksWrites() {
        val raw = "[]"
        val store = seed(raw)
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(store.updatePlaces { emptyList() } is PlaceUpdateResult.Rejected)
        }
        assertEquals(raw, prefs.getString(key, null))
    }
}
