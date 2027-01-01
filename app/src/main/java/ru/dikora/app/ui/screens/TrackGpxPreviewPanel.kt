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
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.map.GpxTrackDocument
import ru.dikora.app.data.map.previewTrackGpx
import ru.dikora.app.data.map.readRouteDocument
import java.util.Locale

@Composable
internal fun TrackGpxPreviewPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<GpxTrackDocument?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(0) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy) {
            busy = true; result = null; error = null; page = 0
            scope.launch {
                try {
                    result = withContext(Dispatchers.IO) {
                        val operation = currentCoroutineContext()
                        val bytes = context.contentResolver.openInputStream(uri)?.use {
                            readRouteDocument(it) { operation.ensureActive() }
                        } ?: throw IllegalStateException("Не удалось открыть GPX.")
                        previewTrackGpx(bytes) { operation.ensureActive() }
                    }
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { error = "Не удалось прочитать GPX 1.1. Проверьте формат и ограничения файла." }
                finally { busy = false }
            }
        }
    }
    Text("Предпросмотр геометрии GPX 1.1. До 4 МиБ, 100 треков и 10 000 точек.", style = MaterialTheme.typography.bodyMedium)
    OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(if (busy) "Чтение…" else "Выбрать файл GPX")
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    result?.let { doc ->
        Text("Треков: ${doc.tracks.size} · точек: ${doc.pointCount}", style = MaterialTheme.typography.titleMedium)
        Text(String.format(Locale.getDefault(), "Приблизительная длина: %.2f км", doc.estimatedMeters / 1000))
        Text("Не прочитаны как треки: маршрутов ${doc.ignoredRoutes}, отдельных меток ${doc.ignoredWaypoints}.")
        doc.tracks.drop(page * 10).take(10).forEach { track ->
            HorizontalDivider()
            Text(track.name.take(120), style = MaterialTheme.typography.titleSmall)
            Text("Сегментов: ${track.segments.size} · пустых: ${track.emptySegments} · точек: ${track.pointCount}")
            Text(String.format(Locale.getDefault(), "%.2f км без соединения разрывов", track.estimatedMeters / 1000))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = { page-- }, enabled = page > 0) { Text("Назад") }
            OutlinedButton(onClick = { page++ }, enabled = (page + 1) * 10 < doc.tracks.size) { Text("Далее") }
        }
        OutlinedButton(onClick = { result = null; page = 0 }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Очистить просмотр") }
    }
    Text("Это проверка поддерживаемой геометрии, не полная проверка схемы. Высоты, время и расширения не импортируются. Файл не изменяется и не записывается в библиотеку; геометрия не гарантирует проходимость.", style = MaterialTheme.typography.bodySmall)
}
