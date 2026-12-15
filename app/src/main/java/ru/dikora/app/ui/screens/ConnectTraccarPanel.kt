package ru.dikora.app.ui.screens

import android.content.Context
import android.content.ContextWrapper
import android.Manifest
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.dikora.app.data.connect.*
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.ui.map.*
import java.time.Instant

internal fun Context.connectLifecycleOwner(): LifecycleOwner? {
    var current: Context = this
    repeat(20) {
        if (current is LifecycleOwner) return current as LifecycleOwner
        val next = (current as? ContextWrapper)?.baseContext ?: return null
        if (next === current) return null
        current = next
    }
    return null
}

internal val connectRequestMutex=Mutex()

/** Manual/foreground polling is local to this panel; explicit service sessions are independent. */
@Composable
fun ConnectTraccarPanel(dogId: String, mapProvider: MapBasemapProvider, userPosition: MapUserPosition?, operationsEnabled: Boolean, onSearchSample: (TelemetrySnapshot?) -> Unit = {}) {
    val context = LocalContext.current
    val background by ConnectBackground.state.collectAsState()
    var backgroundMessage by remember { mutableStateOf("") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        backgroundMessage=if(granted) "Разрешение получено. Нажмите запуск фонового режима." else "Разрешение не получено; фоновый режим недоступен."
    }
    val owner = remember(context) { context.connectLifecycleOwner() }
    var foreground by remember(owner) { mutableStateOf(owner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true) }
    val preferencesStore=remember(context) { privateConnectStore(context) }
    val preferencesScope=rememberCoroutineScope()
    var preferencesBusy by remember { mutableStateOf(false) }
    var preferencesMessage by remember { mutableStateOf("") }
    var cadence by remember { mutableStateOf(ConnectCadence.STANDARD) }
    var endpoint by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var device by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var record by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var auto by remember { mutableStateOf(false) }
    var request by remember { mutableIntStateOf(0) }
    var generation by remember { mutableIntStateOf(0) }
    var zone by remember { mutableStateOf<ConnectZone?>(null) }
    var radius by remember { mutableIntStateOf(300) }
    var sample by remember { mutableStateOf<TelemetrySnapshot?>(null) }
    SideEffect { onSearchSample(sample) }
    var message by remember { mutableStateOf("") }
    var retryState by remember { mutableStateOf(RetryDecision(null,cadence.seconds,0)) }
    var retryUntil by remember { mutableStateOf(0L) }
    var elapsed by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    var mapError by remember { mutableStateOf(false) }
    var alerts by remember { mutableStateOf<List<String>>(emptyList()) }
    var now by remember { mutableStateOf(Instant.now()) }
    val monitor = remember(dogId,generation,zone) { ConnectMonitor(dogId,zone) }
    val retry=remember(monitor,cadence) { ConnectRetry(cadence) }
    DisposableEffect(monitor) { onDispose { monitor.stop() } }
    fun reset(clearToken: Boolean = false) {
        monitor.stop(); generation++; auto=false; request=0; consent=false; sample=null; alerts=emptyList(); message=""; retryState=RetryDecision(null,cadence.seconds,0); retryUntil=0L; mapError=false; busy=false
        if(clearToken) token=""
    }
    val onPause by rememberUpdatedState { reset(true); foreground=false }
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver { _, event ->
            when(event) {
                Lifecycle.Event.ON_RESUME -> foreground=true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> onPause()
                else -> Unit
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    fun publish(result: ConnectMonitor.Result) {
        sample=result.snapshot
        val newAlerts=result.events.map { event -> when(event) {
            ConnectMonitor.Event.FIX_LOST -> "Нет свежих координат (не подтверждение потери радиосвязи)"
            ConnectMonitor.Event.FIX_RESTORED -> "Свежие координаты восстановлены"
            ConnectMonitor.Event.ZONE_EXIT -> "Подтверждён выход за геозону"
            ConnectMonitor.Event.ZONE_ENTER -> "Подтверждено возвращение в геозону"
        } }
        if(newAlerts.isNotEmpty()) alerts=(alerts+newAlerts).takeLast(10)
    }
    LaunchedEffect(monitor,foreground,operationsEnabled) {
        if(foreground && operationsEnabled) while(true) { now=Instant.now(); elapsed=SystemClock.elapsedRealtime(); publish(monitor.tick(now)); delay(1000) }
    }
    // One coroutine owns all requests. Manual and automatic refresh cannot overlap.
    LaunchedEffect(monitor,foreground,operationsEnabled,consent,auto,request,background.dogId) {
        if(background.dogId!=null || !foreground || !operationsEnabled || !consent || (!auto && request==0)) return@LaunchedEffect
        val runGeneration=generation
        try {
            val id=requireNotNull(device.toLongOrNull()); val client=TraccarEndpoint(endpoint,token)
            val decoder=TraccarDecoder(mapOf(id to dogId))
            do {
                busy=true
                try {
                    val rows=connectRequestMutex.withLock { withContext(Dispatchers.IO) { readTraccarRows(client.fetch { coroutineContext.ensureActive() },id,decoder) } }
                    if(ConnectBackground.occupied() || runGeneration!=generation || !foreground || !operationsEnabled) return@LaunchedEffect
                    now=Instant.now(); retryState=retry.success(); retryUntil=0L; publish(monitor.received(rows,now))
                    message=if(sample?.status==FixStatus.FRESH) "Есть свежая координата GPS с сервера" else "Нет свежей действительной координаты"
                } catch(e: CancellationException) { throw e }
                  catch(e: Exception) { if(ConnectBackground.occupied() || runGeneration!=generation || !foreground || !operationsEnabled) return@LaunchedEffect; now=Instant.now(); retryState=retry.fail(e,now); retryUntil=retryState.delaySeconds?.let { SystemClock.elapsedRealtime()+it*1000 } ?: 0L; publish(monitor.failed(now)); message=retryState.safeText(); if(retryState.stopped) { auto=false; consent=false; token=""; request=0; return@LaunchedEffect } }
                finally { if(runGeneration==generation) busy=false }
                if(auto && runGeneration==generation) delay(requireNotNull(retryState.delaySeconds)*1000)
            } while(auto && runGeneration==generation)
        } catch(e: CancellationException) { throw e }
          catch(_: Exception) { if(runGeneration==generation) { message="Некорректные параметры подключения"; auto=false } }
        finally { if(runGeneration==generation) { busy=false; request=0 } }
    }
    // Suspending other dialog operations (file import/delete) also ends the session.
    LaunchedEffect(operationsEnabled) { if(!operationsEnabled) reset(true) }
    val editable=background.dogId==null && operationsEnabled && !busy && !auto && !preferencesBusy
    val ready=!preferencesBusy && elapsed>=retryUntil && background.dogId==null && foreground && operationsEnabled && consent && endpoint.isNotBlank() && token.isNotBlank() && (device.toLongOrNull() ?: 0L)>0L
    Text("Traccar · экспериментальное чтение координат",style=MaterialTheme.typography.titleMedium)
    if(background.dogId!=null) {
        Text(if(dogId in background.samples) "Фоновая сессия этой собаки" else "Фоновая сессия другой собаки")
        Text(background.message)
        if(dogId in background.recording?.failedDogs.orEmpty()) Text("Запись остановлена: лимит или ошибка хранилища",color=MaterialTheme.colorScheme.error)
        if(dogId in background.recording?.fullDogs.orEmpty()) Text("Достигнут лимит точек записи")
        OutlinedButton(onClick={ConnectBackground.stop(context)}) { Text("Остановить фоновое отслеживание") }
        background.samples[dogId]?.let { value ->
            val p=value.fix.point
            Text("${p.latitude}, ${p.longitude} · GPS: ${p.time}")
            Text(if(value.status==FixStatus.FRESH && value.sourceOpen) "Свежая координата" else "Последняя известная координата")
        }
        return
    }
    if(background.message.isNotBlank()) Text(background.message)
    if(backgroundMessage.isNotBlank()) Text(backgroundMessage)
    Text("Только выбранный ID с вашего HTTPS-сервера. Интервал автоопроса выбирается ниже; при сбоях до 65 с (по указанию сервера до 300 с), только пока открыт раздел и приложение активно. При уходе с экрана токен удаляется. Это не проверка радиосвязи с ошейником.")
    OutlinedTextField(endpoint,{reset(true);endpoint=it.take(512)},label={Text("https://ваш-сервер")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=editable)
    OutlinedTextField(device,{reset(true);device=it.take(19)},label={Text("ID устройства Traccar")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=editable)
    OutlinedTextField(token,{reset();token=it.take(4096)},label={Text("Токен доступа")},singleLine=true,visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),modifier=Modifier.fillMaxWidth(),enabled=editable)
    ConnectCadenceSelector(cadence,editable) { cadence=it; reset(true) }
    Text("Настройки этой собаки сохраняются только локально по кнопке. Без токена, согласия и автоматического запуска; не входят в резервную копию.")
    OutlinedButton(enabled=editable && foreground,onClick={
        preferencesBusy=true
        preferencesScope.launch {
            try {
                val saved=withContext(Dispatchers.IO) { preferencesStore.devicePreferences(dogId) }
                if(saved==null) preferencesMessage="Сохранённых настроек нет"
                else if(foreground && operationsEnabled) {
                    cadence=saved.cadence; reset(true); endpoint=saved.origin; device=saved.deviceId.toString(); preferencesMessage="Настройки загружены. Введите токен и подтвердите подключение."
                }
            } catch(e: CancellationException) { throw e } catch(_: Exception) { preferencesMessage="Не удалось прочитать настройки" }
            finally { preferencesBusy=false }
        }
    }) { Text("Загрузить настройки собаки") }
    OutlinedButton(enabled=editable && foreground && endpoint.isNotBlank() && (device.toLongOrNull() ?: 0L)>0L,onClick={
        val config=runCatching { ConnectDevicePreferences.create(endpoint,device.toLong(),cadence) }.getOrNull()
        if(config==null) preferencesMessage="Проверьте HTTPS-адрес и ID"
        else {
            preferencesBusy=true
            preferencesScope.launch {
                try { withContext(Dispatchers.IO) { preferencesStore.saveDevicePreferences(dogId,config) }; preferencesMessage="Настройки сохранены без токена" }
                catch(e: CancellationException) { throw e } catch(_: Exception) { preferencesMessage="Не удалось сохранить настройки" }
                finally { preferencesBusy=false }
            }
        }
    }) { Text("Сохранить настройки собаки") }
    TextButton(enabled=editable && foreground,onClick={
        preferencesBusy=true
        preferencesScope.launch {
            try { withContext(Dispatchers.IO) { preferencesStore.clearDevicePreferences(dogId) }; preferencesMessage="Сохранённые настройки удалены" }
            catch(e: CancellationException) { throw e } catch(_: Exception) { preferencesMessage="Не удалось удалить настройки" }
            finally { preferencesBusy=false }
        }
    }) { Text("Удалить сохранённые настройки") }
    if(preferencesMessage.isNotBlank()) Text(preferencesMessage)
    Row { Checkbox(consent,{if(it) consent=true else reset(true)},enabled=editable); Text("Разрешаю запрос к указанному серверу") }
    if(owner==null) Text("Не удалось определить жизненный цикл приложения; сетевое подключение отключено.")
    Button(enabled=ready && !busy && !auto,onClick={request++}) { Text(if(busy) "Получение…" else "Запросить координату") }
    if(auto) OutlinedButton(onClick={reset(true)}) { Text("Остановить автоопрос") }
    else OutlinedButton(enabled=ready && !busy,onClick={auto=true}) { Text("Запустить автоопрос") }
    OutlinedButton(onClick={reset(true)}) { Text("Отключить и очистить токен") }
    Text("Фоновый режим · до 2 часов. Опрос продолжается при закрытии раздела или блокировке экрана, если Android разрешает. Токен хранится только в памяти до остановки. Не подтверждает радиосвязь ошейника.")
    if(Build.VERSION.SDK_INT>=33) OutlinedButton(enabled=foreground && editable,onClick={permission.launch(Manifest.permission.POST_NOTIFICATIONS)}) { Text("Разрешить системные уведомления") }
    Row { Checkbox(record,{record=it},enabled=editable); Text("Сохранять GPS-маршрут фоновой сессии локально (без шифрования)") }
    OutlinedButton(enabled=ready && !busy && !auto,onClick={
        val started=ConnectBackground.start(context,dogId,endpoint,token,device.toLong(),zone,record,cadence)
        if(started) { reset(true); record=false; backgroundMessage="" }
        else backgroundMessage="Запуск невозможен. Проверьте адрес, токен, разрешение и каналы уведомлений."
    }) { Text("Начать фоновое отслеживание") }
    Text("Геозона · предупреждения на экране или в системных уведомлениях фоновой сессии")
    Row { listOf(100,300,500).forEach { meters -> FilterChip(selected=radius==meters,onClick={radius=meters; reset();zone=null},enabled=editable,label={Text("$meters м")}) } }
    val origin=userPosition?.takeIf { it.capturedAtEpochMillis in (now.toEpochMilli()-60_000)..now.toEpochMilli() && CoordinateValidator.isValid(it.coordinates.latitude,it.coordinates.longitude) }
    OutlinedButton(enabled=editable && origin!=null,onClick={origin?.let { reset(); zone=ConnectZone("local",ConnectPoint(it.coordinates.latitude,it.coordinates.longitude),radius.toDouble()) }}) { Text("Геозона вокруг свежей GPS-позиции телефона") }
    zone?.let { Text("Фиксированный центр · радиус ${it.radiusMeters.toInt()} м"); TextButton(enabled=editable,onClick={reset();zone=null}) { Text("Удалить геозону") } }
    if(message.isNotBlank()) Text(message)
    alerts.forEach { Text(it,color=MaterialTheme.colorScheme.error) }
    if(auto) Text("Автоопрос: следующий интервал ${retryState.delaySeconds} с")
    else if(elapsed<retryUntil) Text("Повторный запрос доступен через ${(retryUntil-elapsed+999)/1000} с")
    sample?.let { value ->
        val fresh=value.status==FixStatus.FRESH && value.sourceOpen
        val point=value.fix.point
        Text("${point.latitude}, ${point.longitude}")
        Text("GPS: ${point.time} · ${if(fresh) "свежая координата" else "последняя известная, не свежая"}")
        value.fix.batteryPercent?.let { Text("Заряд по данным сервера: $it%") }
        if((mapProvider.availability as? MapBasemapAvailability.Available)?.offlineCapable==true && CoordinateValidator.isValid(point.latitude,point.longitude)) {
            val coords=PlaceCoordinates(point.latitude,point.longitude)
            Text("Т1 — свежая координата; П1 — последняя известная. Карта должна покрывать эту точку.")
            // Keep the initial center stable within this session; subsequent fixes update the marker.
            val initial=remember(monitor) { coords }
            mapProvider.Content(MapViewRequest(points=emptyList(),initialCenter=initial,liveDogs=listOf(MapLiveDogPoint(dogId,coords,fresh))),Modifier.fillMaxWidth().height(240.dp),onRendererError={mapError=true})
            if(mapError) Text("Не удалось отобразить офлайн-карту",color=MaterialTheme.colorScheme.error)
        } else Text("Координата доступна на локальной офлайн-карте; онлайн-провайдеру не передаётся.")
    }
}

@Composable
internal fun ConnectCadenceSelector(cadence: ConnectCadence, enabled: Boolean, onChange: (ConnectCadence)->Unit) {
    Text("Интервал опроса после ответа сервера")
    ConnectCadence.entries.forEach { option ->
        Row {
            RadioButton(selected=cadence==option,onClick={onChange(option)},enabled=enabled)
            Text("${option.label} · ${option.seconds} с")
        }
    }
    Text("Редкий опрос может задержать предупреждения. Свежесть GPS по-прежнему проверяется по времени фикса (30 с).")
}
