package ru.dikora.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.connect.*
import java.util.Locale

@Composable
internal fun ConnectAnalyticsPanel(dogId: String, entry: ConnectHistoryEntry, entries: List<ConnectHistoryEntry>,
    profiles: List<DogProfile>, store: ConnectStore, enabled: Boolean) {
    var expanded by remember(dogId) { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Скрыть аналитику" else "Аналитика и сравнение маршрутов") }
    if (!expanded) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var compareDog by remember(dogId, entry.key) { mutableStateOf<String?>(null) }
    var otherKey by remember(dogId, entry.key, compareDog) { mutableStateOf<String?>(null) }
    val otherProfiles = profiles.filter { it.id != dogId }
    val selectedCompare = compareDog?.takeIf { id -> id == dogId || otherProfiles.any { it.id == id } }
    var loaded by remember(selectedCompare, entry.key, entries) { mutableStateOf<List<ConnectHistoryEntry>?>(null) }
    var loadFailed by remember(selectedCompare, entry.key, entries) { mutableStateOf(false) }
    LaunchedEffect(selectedCompare, entry.key, entries) {
        loaded = null; loadFailed = false
        try {
            loaded = when (selectedCompare) {
                null -> emptyList()
                dogId -> entries.filter { it.key != entry.key }
                else -> withContext(Dispatchers.IO) { store.entries(selectedCompare) { coroutineContext.ensureActive() } }
            }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { loadFailed = true }
    }
    val other = loaded?.firstOrNull { it.key == otherKey }
    var statsA by remember(entry) { mutableStateOf<TrackActivity?>(null) }
    var statsB by remember(other) { mutableStateOf<TrackActivity?>(null) }
    LaunchedEffect(entry) { statsA = withContext(Dispatchers.Default) { analyzeTrackActivity(entry.tracks) { coroutineContext.ensureActive() } } }
    LaunchedEffect(other) { statsB = other?.let { withContext(Dispatchers.Default) { analyzeTrackActivity(it.tracks) { coroutineContext.ensureActive() } } } }
    var pendingReport by remember { mutableStateOf<String?>(null) }
    var reportStatus by remember { mutableStateOf("") }
    var exporting by remember { mutableStateOf(false) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val report = pendingReport; pendingReport = null
        if (uri != null && report != null) {
            exporting = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { requireNotNull(context.contentResolver.openOutputStream(uri)).use { it.write(report.toByteArray(Charsets.UTF_8)) } }
                    reportStatus = "Отчёт сохранён"
                } catch (e: CancellationException) { throw e } catch (_: Exception) { reportStatus = "Не удалось сохранить отчёт" }
                finally { exporting = false }
            }
        }
    }
    Text("Маршрут A — выбранный GPX", style = MaterialTheme.typography.titleSmall)
    statsA?.let { ActivitySummary(it) } ?: LinearProgressIndicator(Modifier.fillMaxWidth())
    Text("Маршрут B — сравнение (необязательно)", style = MaterialTheme.typography.titleSmall)
    var menu by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { menu = true }, enabled = enabled) {
            Text(when (selectedCompare) { null -> "Без сравнения"; dogId -> "Другой файл этой собаки"; else -> otherProfiles.firstOrNull { it.id == selectedCompare }?.name ?: "Другой профиль" })
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Без сравнения") }, onClick = { compareDog = null; otherKey = null; menu = false })
            DropdownMenuItem(text = { Text("Другой файл этой собаки") }, onClick = { compareDog = dogId; otherKey = null; menu = false })
            otherProfiles.forEach { dog -> DropdownMenuItem(text = { Text(dog.name) }, onClick = { compareDog = dog.id; otherKey = null; menu = false }) }
        }
    }
    if (selectedCompare != null) {
        when {
            loadFailed -> Text("Не удалось загрузить историю для сравнения")
            loaded == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            loaded?.isEmpty() == true -> Text("Нет другого GPX для сравнения")
            else -> {
                loaded.orEmpty().forEachIndexed { index, candidate ->
                    FilterChip(selected = otherKey == candidate.key, onClick = { otherKey = candidate.key }, enabled = enabled,
                        label = { Text("Файл B${index + 1} · ${candidate.tracks.sumOf { it.pointCount }} точек") })
                }
                if (other != null) statsB?.let { ActivitySummary(it) } ?: LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
    }
    val a = statsA; val b = statsB
    if (a != null && b != null && other != null) {
        val delta = compareActivity(a, b)
        Text("Разница A − B: ${activityNumber(delta.distanceDeltaMeters?.div(1000), "км")}; ${activityNumber(delta.activityDeltaPercentagePoints, "п.п.")}; ${activityNumber(delta.speedDeltaKmh, "км/ч")}")
    }
    Text("Анализ: разрывы >120 с и скорость >70 км/ч исключаются. Движение от 1,5 км/ч; вероятная остановка — от 60 с низкой скорости. Это оценка, а не подтверждение состояния. Перекрывающиеся треки могут учитываться повторно.", style = MaterialTheme.typography.bodySmall)
    OutlinedButton(onClick = {
        if (a != null) { pendingReport = activityReport(a, if (other != null) b else null); reportStatus = ""; exporter.launch("dalveter-activity.txt") }
    }, enabled = enabled && a != null && (other == null || b != null) && !exporting && pendingReport == null) { Text("Сохранить отчёт без координат") }
    if (reportStatus.isNotEmpty()) Text(reportStatus)
}

private fun activityNumber(n: Double?, unit: String): String = n?.let { String.format(Locale.getDefault(), "%.1f %s", it, unit) } ?: "нет данных"

@Composable
private fun ActivitySummary(s: TrackActivity) {
    val available = s.validEdges > 0
    Text("Геометрическая дистанция: ${activityNumber(s.rawDistanceMeters / 1000, "км")}; оценённая: ${activityNumber(s.assessedDistanceMeters.takeIf { available }?.div(1000), "км")}")
    Text("Оценённые интервалы: ${s.validEdges}/${s.totalEdges} · ${activityNumber(s.edgeCoveragePercent, "%")}")
    Text("Движение: ${activityNumber(s.movingSeconds.takeIf { available }?.div(60), "мин")} · ${activityNumber(s.activityPercent, "%")}; низкая скорость: ${activityNumber(s.lowSpeedSeconds.takeIf { available }?.div(60), "мин")}")
    Text("Вероятные остановки: ${if (available) s.probableStops.toString() else "нет данных"} · ${activityNumber(s.probableStopSeconds.takeIf { available }?.div(60), "мин")}")
    Text("Средняя: ${activityNumber(s.meanSpeedKmh, "км/ч")}; в движении: ${activityNumber(s.meanMovingSpeedKmh, "км/ч")}; максимальная интервальная: ${activityNumber(s.peakSpeedKmh, "км/ч")}")
    Text("Исключено: нет времени ${s.missingTimeEdges}; порядок времени ${s.nonIncreasingEdges}; разрыв ${s.gapEdges}; выброс скорости ${s.implausibleEdges}", style = MaterialTheme.typography.bodySmall)
}
