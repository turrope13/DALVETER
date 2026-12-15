package ru.dikora.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.GearMaintenanceLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerGearPreparationLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationState

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SidecarDocumentIntegrityTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun maintenancePreservesUnknownFieldsAndMalformedDocuments() {
        val prefs = context.getSharedPreferences("maintenance-integrity-test", Context.MODE_PRIVATE)
        val store = GearMaintenanceStore(prefs)
        val valid = """[{"id":"a","gearItemId":"g","performedAt":1,"summary":"clean","notes":""}]"""
        val future = valid.replace("\"notes\":\"\"", "\"notes\":\"\",\"future\":{\"x\":1}")
        for (raw in listOf(valid + " trailing", valid.replace("\"id\":\"a\"", "\"id\":\"a\",\"id\":\"b\""), future)) {
            check(prefs.edit().putString("events_v1", raw).commit())
            assertTrue(store.add("g", 2L, "new", "").isFailure)
            assertEquals(raw, prefs.getString("events_v1", null))
        }
        assertTrue(store.load() is GearMaintenanceLoadResult.Success)
        check(prefs.edit().putString("events_v1", valid).commit())
        assertTrue(store.add("g", 2L, "new", "").isSuccess)
    }

    @Test fun plannerPreservesUnknownFieldsAndMalformedDocuments() {
        val prefs = context.getSharedPreferences("prep-integrity-test", Context.MODE_PRIVATE)
        val store = PlannerGearPreparationStore(prefs)
        val valid = """[{"planId":"p","gearItemId":"g","isChecked":true,"isPacked":false}]"""
        val future = valid.replace("\"isPacked\":false", "\"isPacked\":false,\"future\":{\"x\":1}")
        for (raw in listOf(valid + " trailing", valid.replace("\"isPacked\":false", "\"isPacked\":false,\"isPacked\":true"), future)) {
            check(prefs.edit().putString("item_states_v1", raw).commit())
            assertTrue(store.setState("p", "g", PlannerGearPreparationState(isPacked = true)).isFailure)
            assertEquals(raw, prefs.getString("item_states_v1", null))
        }
        assertTrue(store.load() is PlannerGearPreparationLoadResult.Success)
        check(prefs.edit().putString("item_states_v1", valid).commit())
        assertTrue(store.setState("p", "g", PlannerGearPreparationState(isPacked = true)).isSuccess)
    }
}
