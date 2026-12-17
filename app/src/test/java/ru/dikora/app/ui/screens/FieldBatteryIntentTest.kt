package ru.dikora.app.ui.screens

import android.content.Intent
import android.os.BatteryManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.core.FieldBatteryReading

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35])
class FieldBatteryIntentTest {
    @Test fun explicitAbsenceOverridesNumericExtras() {
        assertNull(parseFieldBatteryIntent(snapshot().putExtra(BatteryManager.EXTRA_PRESENT, false)))
    }

    @Test fun positiveAndOmittedPresenceRetainValidReadings() {
        assertEquals(FieldBatteryReading(50, false), parseFieldBatteryIntent(
            snapshot().putExtra(BatteryManager.EXTRA_PRESENT, true)
        ))
        assertEquals(FieldBatteryReading(50, false), parseFieldBatteryIntent(snapshot()))
    }

    @Test fun missingLevelOrPluggedExtrasStayUnknown() {
        assertNull(parseFieldBatteryIntent(Intent(Intent.ACTION_BATTERY_CHANGED)
            .putExtra(BatteryManager.EXTRA_PRESENT, true)))
        assertEquals(FieldBatteryReading(50, null), parseFieldBatteryIntent(
            snapshot().apply { removeExtra(BatteryManager.EXTRA_PLUGGED) }
        ))
    }

    private fun snapshot() = Intent(Intent.ACTION_BATTERY_CHANGED)
        .putExtra(BatteryManager.EXTRA_LEVEL, 25)
        .putExtra(BatteryManager.EXTRA_SCALE, 50)
        .putExtra(BatteryManager.EXTRA_PLUGGED, 0)
}
