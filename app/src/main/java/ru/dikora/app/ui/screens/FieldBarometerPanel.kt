package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ru.dikora.app.data.FieldPressureProvider
import ru.dikora.app.data.FieldPressureReading
import ru.dikora.app.data.core.estimateFieldPressureAltitude
import ru.dikora.app.data.core.estimateFieldPressureAltitudeChange
import java.util.Locale

@Composable
internal fun FieldBarometerPanel(compactLabels: Boolean = false) {
    val context = LocalContext.current
    val provider = remember(context) { FieldPressureProvider(context) }
    val scope = rememberCoroutineScope()
    var reading by remember { mutableStateOf<FieldPressureReading?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var first by rememberSaveable { mutableStateOf("") }
    var second by rememberSaveable { mutableStateOf("") }
    var seaLevel by rememberSaveable { mutableStateOf("1013.25") }
    fun number(text: String): Double? = text.trim().replace(',', '.')
        .takeIf { it.matches(Regex("[0-9]{1,4}([.][0-9]{1,4})?")) }?.toDoubleOrNull()

    Text("Давление на месте, не приведённое к уровню моря.", style = MaterialTheme.typography.bodyMedium)
    OutlinedButton(onClick = {
        busy = true; reading = null; error = null
        scope.launch {
            try { reading = provider.readOnce() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = e.message ?: "Показание недоступно." }
            finally { busy = false }
        }
    }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(if (busy) "Измерение…" else "Получить показание барометра")
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    reading?.let { sample ->
        val value = String.format(Locale.ROOT, "%.2f", sample.hpa)
        Text("Последний замер: $value гПа", style = MaterialTheme.typography.titleMedium)
        Text("Качество по сообщению датчика: " + when (sample.accuracy) {
            1 -> "низкое"; 2 -> "среднее"; 3 -> "высокое"; else -> "неизвестно"
        })
        OutlinedButton(onClick = { first = value }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Использовать как первое измерение")
        }
        OutlinedButton(onClick = { second = value }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Использовать как второе измерение")
        }
    }
    HorizontalDivider()
    FieldNumericInput(first, { first = it }, "Первое давление, гПа", wrapLabel = compactLabels)
    FieldNumericInput(second, { second = it }, "Второе давление, гПа", wrapLabel = compactLabels)
    FieldNumericInput(seaLevel, { seaLevel = it }, "Опорное давление на уровне моря, гПа", wrapLabel = compactLabels)
    val a = number(first); val b = number(second); val ref = number(seaLevel)
    val altitude = if (a != null && ref != null) estimateFieldPressureAltitude(a, ref) else null
    val change = if (a != null && b != null && ref != null) estimateFieldPressureAltitudeChange(a,b,ref) else null
    if (altitude != null) Text(String.format(Locale.getDefault(), "Барометрическая высота по первому замеру: %.0f м", altitude))
    if (change != null) Text(String.format(Locale.getDefault(), "Изменение барометрической высоты: %+.0f м", change))
    if (altitude == null) Text("Введите давление 300–1100 гПа и опорное давление 870–1085 гПа.")
    Text("1013,25 гПа — стандартное, а не измеренное местное давление на уровне моря. Погода, температура и точность датчика влияют на результат. Это не фактическая высота местности и не средство определения безопасного пути.", style = MaterialTheme.typography.bodySmall)
    Text("Алгоритм Sol · Kyle Corry · MIT (адаптирован)", style = MaterialTheme.typography.labelSmall)
}
