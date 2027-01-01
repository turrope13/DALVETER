package ru.dikora.app.ui.screens

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.collectAsState
import ru.dikora.app.data.map.implausibleLiveLeg
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import ru.dikora.app.data.GpsLocationProvider
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.PersonalTrackEntry
import ru.dikora.app.data.map.PersonalTrackFix
import ru.dikora.app.data.map.PersonalTrackSession
import ru.dikora.app.data.map.PersonalTrackSessionState
import ru.dikora.app.data.map.PersonalTrackStore
import ru.dikora.app.data.map.StoredPersonalTrack
import ru.dikora.app.data.map.exportReviewedPersonalTrackGpx
import ru.dikora.app.data.map.isUsableAt
import ru.dikora.app.data.map.selectPersonalTrackId

private const val TRACK_POLL_INTERVAL_MS = 10_000L
private const val TRACK_MAX_ACCURACY_METERS = 50f

// Main-thread gate also covers a blocked provider call after composition disposal.
private var writingPersonalTrackExport by mutableStateOf(false)

private data class TrackDeletion(val id: String, val revision: String, val pointCount: Int)
private data class TrackRequest(val sourceId: String?, val revision: String?, val started: Long)

@Composable
internal fun TrackRecordingPanel(
    nextFix: (suspend () -> android.location.Location)? = null,
    inventoryIo: CoroutineDispatcher = Dispatchers.IO,
    loadStoredTrack: suspend (File, String) -> StoredPersonalTrack? = { dir, id ->
        PersonalTrackStore(dir).load(id)
    },
) {
    val context = LocalContext.current
    val owner = remember(context) { context.connectLifecycleOwner() }
    val folder = remember(context) { File(context.noBackupFilesDir, "personal-tracks") }
    val scope = rememberCoroutineScope()
    val paused = remember { MutableStateFlow(false) }
    val onPause by paused.collectAsState()
    var waiting by remember { mutableStateOf<Job?>(null) }
    var interruption by remember { mutableIntStateOf(0) }
    var active by remember { mutableStateOf<Job?>(null) }
    var message by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    var files by remember { mutableStateOf<List<PersonalTrackEntry>>(emptyList()) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var listing by remember { mutableStateOf(true) }
    var inventoryFailed by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var deletion by remember { mutableStateOf<TrackDeletion?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf<Pair<String, StoredPersonalTrack>?>(null) }
    var exporting by rememberSaveable { mutableStateOf<String?>(null) }
    var exportRevision by rememberSaveable { mutableStateOf<String?>(null) }
    var exportReceipt by rememberSaveable { mutableStateOf("") }
    val idle = active == null && exporting == null && !writingPersonalTrackExport && !deleting && deletion == null
    val index = files.indexOfFirst { it.id == selectedId }
    val selected = files.getOrNull(index)
    val reviewed = loaded?.takeIf { !listing && !reading && !inventoryFailed && it.first == selected?.id }?.second
    fun refresh() {
        loaded = null
        listing = true
        reload++
    }
    fun choose(id: String) {
        loaded = null
        reading = true
        selectedId = id
    }

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) active?.cancel()
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            active?.cancel()
            owner?.lifecycle?.removeObserver(observer)
        }
    }
    LaunchedEffect(reload) {
        loaded = null
        listing = true
        inventoryFailed = false
        try {
            val fresh = withContext(inventoryIo) { PersonalTrackStore(folder).list() }
            files = fresh
            selectedId = selectPersonalTrackId(fresh, selectedId)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            files = emptyList()
            inventoryFailed = true
            message = "Не удалось прочитать список треков. Повторите обновление."
        } finally { listing = false }
    }
    // Capture the selection and permission to read from the same composition as the effect keys.
    // An inventory refresh can finish before an older sibling effect is launched.
    val readInventoryRevision = reload
    val canReadSelection = !listing && !inventoryFailed && !deleting
    LaunchedEffect(selected, canReadSelection, readInventoryRevision) {
        if (!canReadSelection) return@LaunchedEffect
        fun stillCurrent(id: String?) =
            reload == readInventoryRevision && selectedId == id && !listing && !inventoryFailed && !deleting
        val entry = selected
        if (!stillCurrent(entry?.id)) return@LaunchedEffect
        loaded = null
        if (entry == null) {
            reading = false
            return@LaunchedEffect
        }
        reading = true
        try {
            val record = withContext(inventoryIo) { loadStoredTrack(folder, entry.id) }
            if (stillCurrent(entry.id)) {
                if (record != null) loaded = entry.id to record
                else if (message != "Локальный трек удалён.") message = "Файл трека не найден. Обновите список."
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            if (stillCurrent(entry.id)) message = "Не удалось проверить трек. Исходный файл сохранён."
        } finally {
            if (stillCurrent(entry.id)) reading = false
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        message = if (it[ACCESS_FINE_LOCATION] == true) "Доступ получен. Нажмите кнопку записи ещё раз."
            else "Для записи нужна точная геолокация. Просмотр сохранённых треков доступен без неё."
    }
    fun start(request: TrackRequest) {
        if (!idle || listing) return
        if (owner?.lifecycle?.currentState != Lifecycle.State.RESUMED) {
            message = "Вернитесь на активный экран для записи."
            return
        }
        if (ContextCompat.checkSelfPermission(context, ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION))
            return
        }
        paused.value = false
        val task = scope.launch(start = CoroutineStart.LAZY) {
            val recordingLease = PersonalTrackSession.tryAcquireRecordingLease()
            if (recordingLease == null) {
                message = "Запись GPS временно заблокирована."
                active = null
                return@launch
            }
            var session: PersonalTrackSession? = null
            var result = "Запись остановлена."
            try {
                val gps = GpsLocationProvider(context)
                message = "Ожидаем сигнал GPS…"
                fun verifyForegroundAccess() {
                    if (owner?.lifecycle?.currentState != Lifecycle.State.RESUMED) throw CancellationException("Screen not resumed")
                    if (ContextCompat.checkSelfPermission(context, ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
                        throw SecurityException("Fine location permission revoked")
                }
                var boundary = interruption
                var previous: PersonalTrackFix? = null
                while (isActive) {
                    if (boundary != interruption || paused.value) {
                        boundary = interruption
                        val current = session
                        if (current != null) withContext(Dispatchers.IO) { current.pause() }
                        previous = null
                        message = "Пауза. Новые точки не записываются."
                        paused.first { !it }
                        verifyForegroundAccess()
                        if (current != null) withContext(Dispatchers.IO) { current.resume() }
                        message = "Ожидаем свежую позицию GPS…"
                        continue
                    }
                    verifyForegroundAccess()
                    val requestedAt = SystemClock.elapsedRealtimeNanos()
                    val pending = async { nextFix?.invoke() ?: gps.requestSingleFix() }
                    waiting = pending
                    val fix = try {
                        pending.await()
                    } catch (e: CancellationException) {
                        ensureActive()
                        if (boundary != interruption) continue
                        throw e
                    } finally {
                        waiting = null
                    }
                    if (boundary != interruption) continue
                    ensureActive()
                    verifyForegroundAccess()
                    val observation = PersonalTrackFix(PlaceCoordinates(fix.latitude, fix.longitude), fix.elapsedRealtimeNanos, fix.accuracy)
                    if (!fix.hasAccuracy() || fix.accuracy !in 0f..TRACK_MAX_ACCURACY_METERS) {
                        message = "Низкая точность GPS. Ждём сигнал с погрешностью до 50 м."
                        session?.markGap()
                    } else if (!observation.isUsableAt(SystemClock.elapsedRealtimeNanos(), requestedAt)) {
                        message = "GPS-фикс устарел или некорректен. Ожидаем свежий сигнал."
                        session?.markGap()
                    } else {
                        if (implausibleLiveLeg(previous, observation)) {
                            message = "Скачок GPS. Точка пропущена."
                            delay(TRACK_POLL_INTERVAL_MS)
                            continue
                        }
                        val status = withContext(Dispatchers.IO) {
                            ensureActive()
                            val now = SystemClock.elapsedRealtimeNanos()
                            if (!observation.isUsableAt(now, requestedAt)) {
                                session?.markGap()
                                return@withContext null
                            }
                            if (ContextCompat.checkSelfPermission(context, ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
                                throw SecurityException("Fine location permission revoked")
                            val current = session ?: run {
                                val store = PersonalTrackStore(folder)
                                val id = UUID.randomUUID().toString()
                                if (request.sourceId == null) {
                                    ensureActive()
                                    val first = PersonalTrackSession.startWithFirstFix(
                                        store, id, observation, SystemClock.elapsedRealtimeNanos()
                                    ) ?: return@withContext null
                                    session = first
                                    return@withContext first.status()
                                }
                                PersonalTrackSession.continueCopy(store, request.sourceId,
                                    requireNotNull(request.revision), id, request.started).apply { resume() }
                            }.also { session = it }
                            ensureActive()
                            current.observeAndCheckpoint(observation, SystemClock.elapsedRealtimeNanos())
                        }
                        if (status == null) {
                            message = "GPS-фикс устарел. Ожидаем свежий сигнал."
                        } else {
                            val snapshot = status.snapshot
                            previous = snapshot.segments.lastOrNull()?.lastOrNull()
                            message = "Сохранено точек: ${status.savedPointCount}. Примерно ${snapshot.estimatedMeters.toLong()} м. Последний сигнал ±${kotlin.math.ceil(fix.accuracy).toInt()} м."
                            if (snapshot.full) { result = "Достигнут предел точек. Трек сохранён."; break }
                        }
                    }
                    if (boundary == interruption) {
                        kotlinx.coroutines.withTimeoutOrNull(TRACK_POLL_INTERVAL_MS) { paused.first { it } }
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: SecurityException) { result = "Запись остановлена. Проверьте разрешение геолокации." }
            catch (_: Exception) { result = "Запись прервана. Проверьте GPS, свободное место и сохранённые точки." }
            finally {
                // Keep final UI cleanup in the non-cancellable scope, but do storage on IO.
                withContext(NonCancellable) {
                    try {
                        withContext(Dispatchers.IO) {
                            val current = session
                            if (current != null && current.status().state in setOf(PersonalTrackSessionState.ACTIVE, PersonalTrackSessionState.PAUSED)) {
                                try { current.finish() }
                                catch (_: Exception) { result = "Ошибка сохранения. Проверьте последнюю доступную копию." }
                            }
                        }
                    } finally {
                        recordingLease.close()
                    }
                    message = result
                    active = null
                    refresh()
                }
            }
        }
        active = task
        task.invokeOnCompletion { if (active === task) active = null }
        task.start()
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gpx+xml")) { uri ->
        val id = exporting
        val revision = exportRevision
        // Picker state is saveable; an in-flight write is not. A recreated screen must
        // not remain locked if its previous composition's coroutine was cancelled.
        exporting = null
        exportRevision = null
        if (uri == null) {
            if (!writingPersonalTrackExport) message = "Экспорт отменён. Исходный трек сохранён."
        } else if (id == null || revision == null || writingPersonalTrackExport) {
            message = "Не удалось подтвердить выбранную версию трека. Повторите экспорт."
        } else {
            writingPersonalTrackExport = true
            message = ""
            exportReceipt = "Состояние файла GPX неизвестно. Проверьте выбранный файл перед повторным экспортом. Исходный трек сохранён."
            scope.launch(Dispatchers.Main.immediate, start = CoroutineStart.UNDISPATCHED) {
                try {
                    withContext(Dispatchers.IO) {
                        val exportContext = coroutineContext
                        exportReviewedPersonalTrackGpx(PersonalTrackStore(folder), id, revision, { exportContext.ensureActive() }) {
                            context.contentResolver.openOutputStream(uri, "wt")
                        }
                    }
                    exportReceipt = "Данные GPX переданы в выбранное хранилище. Содержимое файла не проверялось."
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) {
                    exportReceipt = "Не удалось записать GPX. Исходный трек сохранён. Проверьте файл назначения и повторите экспорт."
                    refresh()
                } finally { writingPersonalTrackExport = false }
            }
        }
    }

    Text("Запись работает только на этом экране. При сворачивании или выходе она остановится. Треки хранятся на устройстве и не входят в резервную копию приложения.")
    if (message.isNotBlank()) Text(message)
    if (writingPersonalTrackExport) Text("Завершение записи GPX…")
    else if (exportReceipt.isNotBlank()) Text(exportReceipt)
    val button = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    if (active != null) {
        Text(if (onPause) "Трек на паузе" else "Запись GPS активна")
        OutlinedButton(onClick = {
            if (!paused.value) {
                interruption++
                waiting?.cancel()
            }
            paused.value = !paused.value
        }, modifier = button) { Text(if (onPause) "Продолжить запись" else "Пауза") }
        Button(onClick = { active?.cancel() }, modifier = button) { Text("Остановить запись") }
    } else {
        Button(onClick = { start(TrackRequest(null, null, SystemClock.elapsedRealtimeNanos())) },
            enabled = idle && !listing, modifier = button) { Text("Начать запись GPS") }
        OutlinedButton(onClick = { refresh() }, enabled = idle && !listing, modifier = button) { Text("Обновить список треков") }
        if (listing) Text("Загрузка списка треков…")
        else if (!inventoryFailed && files.isEmpty()) Text("Сохранённых треков нет.")
        if (!listing && !inventoryFailed && selected != null) {
            Text("Трек ${index + 1} из ${files.size} · ${DateFormat.getDateTimeInstance().format(Date(selected.modified))}")
            if (index > 0) TextButton({ choose(files[index - 1].id) }, button, enabled = idle) { Text("Новее") }
            if (index < files.lastIndex) TextButton({ choose(files[index + 1].id) }, button, enabled = idle) { Text("Старее") }
            if (reviewed != null) {
                val snapshot = reviewed.snapshot
                val seconds = remember(snapshot) {
                    snapshot.segments.sumOf { segment ->
                        if (segment.size < 2) 0L else segment.last().elapsedNanos - segment.first().elapsedNanos
                    } / 1_000_000_000L
                }
                Text("Точек: ${snapshot.pointCount} · сегментов: ${snapshot.segments.size} · около ${snapshot.estimatedMeters.toLong()} м")
                Text(if (seconds > 0) "Между точками без разрывов: ${seconds / 60} мин ${seconds % 60} с"
                    else "Недостаточно точек для оценки времени.")
                OutlinedButton(onClick = {
                    deletion = TrackDeletion(selected.id, reviewed.revision, snapshot.pointCount)
                }, enabled = idle, modifier = button) { Text("Удалить локальный трек") }
                if (snapshot.pointCount > 0) {
                    if (!snapshot.full) {
                        // Match the recorder's monotonic-clock precondition before asking for GPS.
                        val lastElapsedNanos = snapshot.segments.last().last().elapsedNanos
                        if (lastElapsedNanos <= SystemClock.elapsedRealtimeNanos()) {
                            OutlinedButton(onClick = {
                                start(TrackRequest(selected.id, reviewed.revision, SystemClock.elapsedRealtimeNanos()))
                            }, enabled = idle, modifier = button) { Text("Продолжить в новой копии") }
                        } else {
                            Text("Время последней точки опережает текущий счётчик устройства. Начните новый трек; этот трек можно экспортировать в GPX.")
                        }
                    }
                    Text("GPX содержит точные координаты. Выберите безопасное место для файла. После удаления приложения локальные треки могут быть потеряны.")
                    OutlinedButton(onClick = {
                        exporting = selected.id
                        exportRevision = reviewed.revision
                        try { exporter.launch("DALVETER-${selected.modified}.gpx") }
                        catch (_: Exception) { exporting = null; exportRevision = null; message = "Не удалось открыть выбор файла." }
                    }, enabled = idle, modifier = button) { Text("Сохранить GPX") }
                }
            }
        }
    }
    deletion?.let { request ->
        AlertDialog(onDismissRequest = { deletion = null },
            title = { Text("Удалить локальный трек?") },
            text = { Text("Будет удалена только выбранная копия (${request.pointCount} точек). Экспортированные GPX не изменятся. Действие необратимо.") },
            dismissButton = { TextButton(onClick = { deletion = null }) { Text("Отмена") } },
            confirmButton = { TextButton(onClick = {
                deletion = null
                deleting = true
                loaded = null
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { PersonalTrackStore(folder).deleteReviewed(request.id, request.revision) }
                        message = "Локальный трек удалён."
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { message = "Не удалось удалить проверенную версию. Обновите список и проверьте трек." }
                    finally { deleting = false; refresh() }
                }
            }) { Text("Удалить") } })
    }
}
