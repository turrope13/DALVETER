package ru.dikora.app.ui.screens
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DalveterAssetIcon

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.BatteryManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.core.*
import java.util.Locale

private data class FieldDeviceReport(val sensors: List<Pair<String, Boolean?>>, val battery: FieldBatteryReading?)

private fun readFieldDevice(context: Context): FieldDeviceReport {
    val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    val sensors = listOf("Магнитометр" to Sensor.TYPE_MAGNETIC_FIELD,
        "Акселерометр" to Sensor.TYPE_ACCELEROMETER, "Гироскоп" to Sensor.TYPE_GYROSCOPE,
        "Вектор вращения" to Sensor.TYPE_ROTATION_VECTOR, "Барометр" to Sensor.TYPE_PRESSURE,
        "Освещённость" to Sensor.TYPE_LIGHT, "Температура воздуха" to Sensor.TYPE_AMBIENT_TEMPERATURE,
        "Влажность воздуха" to Sensor.TYPE_RELATIVE_HUMIDITY).map { (name, type) ->
        name to runCatching { manager?.let { it.getDefaultSensor(type) != null } }.getOrNull()
    }
    val battery = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let(::parseFieldBatteryIntent)
    }.getOrNull()
    return FieldDeviceReport(sensors, battery)
}

internal fun parseFieldBatteryIntent(it: Intent): FieldBatteryReading? {
    // An omitted presence flag is not the same as explicit absence.
    if (!it.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)) return null
    return fieldBatteryReading(
        it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
        it.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
        it.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
    )
}

@Composable
internal fun FieldDevicePanel() {
    val context = LocalContext.current
    var report by remember { mutableStateOf<FieldDeviceReport?>(null) }
    var earlier by rememberSaveable { mutableStateOf("") }
    var current by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("") }
    var reserve by rememberSaveable { mutableStateOf("20") }
    var confirmed by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { report = readFieldDevice(context.applicationContext) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { DalveterAssetIcon(R.drawable.dv_tabler_device_mobile); Spacer(Modifier.width(8.dp)); Text("Проверить устройство") }
    report?.let { data ->
        data.sensors.forEach { (name, available) ->
            Text("$name: " + when (available) { true -> "Обнаружен"; false -> "Не обнаружен"; null -> "Неизвестно" })
        }
        Text("Наличие датчика не подтверждает точность, калибровку или получение показаний.", style = MaterialTheme.typography.bodySmall)
        val battery = data.battery
        if (battery == null) Text("Заряд неизвестен.")
        else {
            Text("При последней проверке: ${battery.percent}% · " + when (battery.plugged) {
                true -> "Внешнее питание подключено"; false -> "Без внешнего питания"; null -> "Питание неизвестно"
            })
            if (battery.plugged == false) OutlinedButton(onClick = {
                current = battery.percent.toString(); confirmed = false
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { DalveterAssetIcon(R.drawable.dv_phosphor_battery_high_bold); Spacer(Modifier.width(8.dp)); Text("Использовать проверенный заряд") }
        }
    }
    Text("Расчёт времени до резерва", style = MaterialTheme.typography.titleSmall)
    FieldNumericInput(earlier, { earlier = it; confirmed = false }, "Заряд в начале, %")
    FieldNumericInput(current, { current = it; confirmed = false }, "Заряд в конце, %")
    FieldNumericInput(minutes, { minutes = it; confirmed = false }, "Интервал измерения, мин")
    FieldNumericInput(reserve, { reserve = it }, "Резерв заряда, %")
    val a = earlier.toIntOrNull(); val b = current.toIntOrNull(); val t = minutes.toIntOrNull()
    // Reserve is a what-if threshold, not part of the observed discharge interval.
    val preflight = fieldManualBatteryForecast(a, b, t ?: -1, 0, true)
    val canConfirm = preflight is FieldBatteryForecast.Available
    FieldBatteryConfirmation(enabled = canConfirm, confirmed = confirmed, onConfirm = { confirmed = it })
    val forecast = fieldManualBatteryForecast(a, b, t ?: -1, reserve.toIntOrNull() ?: -1, confirmed && canConfirm)
    when (forecast) {
        is FieldBatteryForecast.Unavailable -> Text(
            if (!canConfirm) {
                (preflight as? FieldBatteryForecast.Unavailable)?.reason?.message ?: forecast.reason.message
            } else forecast.reason.message
        )
        is FieldBatteryForecast.Available -> {
            val estimate = forecast.estimate
            Text(String.format(Locale.getDefault(), "Расчётный расход с поправкой: %.1f %%/ч", estimate.drainPercentPerHour))
            Text(if (estimate.alreadyAtReserve) "Резерв уже достигнут." else "Оценка до резерва: ${estimate.minutesToReserve / 60} ч ${estimate.minutesToReserve % 60} мин")
        }
    }
    Text("Это приблизительный расчёт, не гарантия времени работы. Холод, GPS, экран и связь меняют расход. Датчики не опрашиваются в фоне.", style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun FieldBatteryConfirmation(enabled: Boolean, confirmed: Boolean, onConfirm: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = enabled && confirmed, enabled = enabled, role = Role.Checkbox, onValueChange = onConfirm)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = enabled && confirmed, enabled = enabled, onCheckedChange = null)
        Spacer(Modifier.width(8.dp))
        Text("Весь интервал без зарядки, с сопоставимой нагрузкой", modifier = Modifier.weight(1f))
    }
}
