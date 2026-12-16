package ru.dikora.app.data.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.gear.GearFavoriteStore
import ru.dikora.app.data.planner.PlannerFavoriteStore
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestoreFavoriteReceiptAdmissionTest {
    private fun fixtures() = listOf(
        Fixture("favorite_item_ids_v1", gear = true),
        Fixture("favorite_plan_ids_v1", gear = false)
    )

    @Test fun bothCanonicalFavoriteWritersRejectExclusiveAdmissionBeforeChangingMissingKeys() {
        val stores = fixtures()
        assertTrue(stores.all { !it.preferences.contains(it.key) })
        checkNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use { lease ->
            assertTrue(lease.isHeld())
            for (store in stores) {
                val saved = store.set("fixture", true)
                assertTrue(saved.isFailure)
                assertEquals("Запись временно заблокирована.", saved.exceptionOrNull()?.message)
                assertFalse(store.preferences.contains(store.key))
            }
            assertTrue(lease.isHeld())
        }
        for (store in stores) {
            assertEquals(setOf("fixture"), store.set("fixture", true).getOrThrow())
            assertEquals("[\"fixture\"]", store.preferences.getString(store.key, null))
        }
    }

    @Test fun ordinaryFavoriteReadCollapsesMissingAndExplicitEmptyButNeverRepairsInvalidInput() {
        for (store in fixtures()) {
            assertFalse(store.preferences.contains(store.key))
            assertEquals(emptySet<String>(), store.load().getOrThrow())
            assertEquals(emptySet<String>(), store.set("fixture", false).getOrThrow())
            assertTrue(store.preferences.contains(store.key))
            assertEquals("[]", store.preferences.getString(store.key, null))
            assertEquals(emptySet<String>(), store.load().getOrThrow())

            for (invalid in listOf("null", "[null]", "[\"duplicate\",\"duplicate\"]")) {
                assertTrue(store.preferences.edit().putString(store.key, invalid).commit())
                assertTrue(store.load().isFailure)
                assertTrue(store.set("fixture", true).isFailure)
                assertEquals(invalid, store.preferences.getString(store.key, null))
            }
        }
    }

    private class Fixture(val key: String, gear: Boolean) {
        val preferences = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("favorite_receipt_admission_${UUID.randomUUID()}", Context.MODE_PRIVATE)
        private val gearStore = if (gear) GearFavoriteStore(preferences) else null
        private val plannerStore = if (gear) null else PlannerFavoriteStore(preferences)
        fun set(id: String, value: Boolean) =
            gearStore?.setFavorite(id, value) ?: checkNotNull(plannerStore).setFavorite(id, value)
        fun load() = gearStore?.load() ?: checkNotNull(plannerStore).load()
    }
}
