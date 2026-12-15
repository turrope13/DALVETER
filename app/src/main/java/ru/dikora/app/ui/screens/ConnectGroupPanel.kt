package ru.dikora.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.connect.*
import ru.dikora.app.ui.map.*
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ConnectGroupPanel(profiles: List<DogProfile>, provider: MapBasemapProvider, user: MapUserPosition?, enabled: Boolean) {
    val context=LocalContext.current
    val background by ConnectBackground.state.collectAsState()
    var endpoint by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var record by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val preferencesStore=remember(context) { privateConnectStore(context) }
    val preferencesScope=rememberCoroutineScope()
    var preferencesBusy by remember { mutableStateOf(false) }
    var cadence by remember { mutableStateOf(ConnectCadence.STANDARD) }
    val devices=remember { mutableStateMapOf<String,String>() }
    val zones=remember { mutableStateMapOf<String,ConnectZone>() }
    val owner=remember(context) { context.connectLifecycleOwner() }
    var resumed by remember(owner) { mutableStateOf(owner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED)==true) }
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver { _, event ->
            when(event) {
                Lifecycle.Event.ON_RESUME -> resumed=true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> { resumed=false; token=""; consent=false }
                else -> Unit
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    LaunchedEffect(enabled) { if(!enabled) { token=""; consent=false } }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> message=if(granted) "Разрешение получено. Введите токен заново." else "Уведомления недоступны" }
    Text("Группа собак · Traccar",style=MaterialTheme.typography.titleMedium)
    if(background.dogId!=null) {
        Text(background.message)
        val points=mutableListOf<MapLiveDogPoint>()
        background.samples.entries.forEachIndexed { index,(id,sample) ->
            val profile=profiles.firstOrNull { it.id==id }
            val p=sample?.fix?.point
            val fresh=sample?.let { it.status==FixStatus.FRESH && it.sourceOpen }==true
            Text("${index+1}. ${profile?.name ?: "Профиль недоступен"} · ${if(fresh) "Свежая позиция" else if(p!=null) "Последняя известная" else "Нет координат"}")
            if(id in background.recording?.failedDogs.orEmpty()) Text("Запись остановлена: лимит или ошибка хранилища",color=MaterialTheme.colorScheme.error)
            if(id in background.recording?.fullDogs.orEmpty()) Text("Достигнут лимит точек записи")
            if(p!=null) Text("GPS: ${p.time} · заряд: ${sample?.fix?.batteryPercent?.let { "$it%" } ?: "нет данных"}")
            p?.let { points.add(MapLiveDogPoint(id,PlaceCoordinates(it.latitude,it.longitude),fresh,index+1)) }
        }
        if(points.isNotEmpty() && (provider.availability as? MapBasemapAvailability.Available)?.offlineCapable==true) {
            var centerId by remember { mutableStateOf<String?>(null) }
            points.forEach { point -> TextButton(onClick={centerId=point.dogId}) { Text("Показать собаку ${point.number}",color=androidx.compose.ui.graphics.Color(dogTrailColor(point.number))) } }
            val center=points.firstOrNull { it.dogId==centerId } ?: points.first()
            val trails=remember(background.samples.keys.toList(),background.recording?.trails) { backgroundDogTrails(background) }
            key(center.dogId) {
                val initial=remember { center.coordinates }
                provider.Content(MapViewRequest(points=emptyList(),initialCenter=initial,liveDogs=points, dogTrails=trails),Modifier.fillMaxWidth().height(260.dp),onRendererError={message="Офлайн-карта недоступна"})
            }
            Text("Т — свежая точка, П — последняя известная; цифра соответствует номеру собаки.")
        }
        OutlinedButton(onClick={ConnectBackground.stop(context)}) { Text("Остановить всю группу") }
        if(message.isNotEmpty()) Text(message)
        return
    }
    val editable=enabled && !preferencesBusy
    Text("Один HTTPS-сервер и токен. Заполните ID только нужных собак. Сессия до 2 часов; не подтверждает радиосвязь с ошейниками.")
    OutlinedTextField(endpoint,{endpoint=it.take(512); consent=false; token=""; devices.clear() },label={Text("https://ваш-сервер")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=editable)
    OutlinedTextField(token,{token=it.take(4096); consent=false},label={Text("Токен доступа")},singleLine=true,visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),modifier=Modifier.fillMaxWidth(),enabled=editable)
    ConnectCadenceSelector(cadence,editable) { cadence=it; consent=false }
    Text("Группа использует один общий интервал. Загрузка настроек заменяет текущие ID только для совпадающего HTTPS-адреса; повторяющиеся ID исключаются.")
    OutlinedButton(enabled=editable && resumed && endpoint.isNotBlank(),onClick={
        val requestedOrigin=endpoint
        val ids=profiles.map { it.id }
        preferencesBusy=true; consent=false; token=""
        preferencesScope.launch {
            try {
                val saved=withContext(Dispatchers.IO) {
                    val candidates=ids.mapNotNull { id -> preferencesStore.devicePreferences(id)?.let { id to it } }.toMap()
                    compatibleDevicePreferences(requestedOrigin,candidates)
                }
                if(resumed && enabled && endpoint==requestedOrigin) {
                    devices.clear(); saved.forEach { (id,p) -> devices[id]=p.deviceId.toString() }
                    saved.values.minByOrNull { it.cadence.seconds }?.let { cadence=it.cadence }
                    message="Загружено уникальных ID: ${saved.size}. Введите токен заново."
                }
            } catch(e: CancellationException) { throw e } catch(_: Exception) { message="Не удалось загрузить настройки группы; проверьте адрес и профили" }
            finally { preferencesBusy=false }
        }
    }) { Text("Загрузить сохранённые ID для этого сервера") }
    profiles.forEach { dog ->
        Text(dog.name,style=MaterialTheme.typography.titleSmall)
        OutlinedTextField(devices[dog.id].orEmpty(),{devices[dog.id]=it.take(19); consent=false; token=""},label={Text("ID устройства (необязательно)")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=editable)
        key(dog.id) {
        var radius by remember { mutableIntStateOf(300) }
        Row { listOf(100,300,500).forEach { meters -> FilterChip(selected=radius==meters,onClick={radius=meters},enabled=editable,label={Text("$meters м")}) } }
        OutlinedButton(enabled=editable && user!=null,onClick={
            val now=Instant.now().toEpochMilli()
            if(user!=null && user.capturedAtEpochMillis in (now-60_000)..now && CoordinateValidator.isValid(user.coordinates.latitude,user.coordinates.longitude)) {
                zones[dog.id]=ConnectZone("group",ConnectPoint(user.coordinates.latitude,user.coordinates.longitude),radius.toDouble()); consent=false; message="Геозона установлена"
            } else message="Нужна свежая GPS-позиция телефона"
        }) { Text("Установить индивидуальную геозону") }
        zones[dog.id]?.let { zone -> Text("Радиус: ${zone.radiusMeters.toInt()} м · фиксированный центр"); TextButton(enabled=editable,onClick={zones.remove(dog.id); consent=false}) { Text("Удалить геозону") } }
        }
    }
    val configured=profiles.mapNotNull { dog -> devices[dog.id]?.takeIf{it.isNotBlank()}?.let { it to dog.id } }
    val bindings=configured.mapNotNull { (id,dog) -> id.toLongOrNull()?.takeIf{it>0}?.let { it to dog } }.toMap()
    val valid=bindings.isNotEmpty() && bindings.size==configured.size
    if(configured.isNotEmpty() && !valid) Text("Каждый ID должен быть положительным целым числом и уникальным.",color=MaterialTheme.colorScheme.error)
    Row { Checkbox(record,{record=it},enabled=editable); Text("Сохранять GPS-маршруты локально (без шифрования)") }
    Row { Checkbox(consent,{consent=it},enabled=editable); Text("Разрешаю запрос к указанному серверу") }
    if(Build.VERSION.SDK_INT>=33) OutlinedButton(enabled=editable && resumed,onClick={permission.launch(Manifest.permission.POST_NOTIFICATIONS)}) { Text("Разрешить уведомления") }
    Button(enabled=editable && resumed && valid && consent && endpoint.isNotBlank() && token.isNotBlank(),onClick={
        val group=ConnectGroup(bindings,zones.filterKeys { it in bindings.values })
        if(ConnectBackground.startGroup(context,endpoint,token,group,record,cadence)) { token=""; consent=false; record=false; message="" }
        else message="Не удалось запустить группу. Проверьте сервер, токен и уведомления."
    }) { Text("Запустить отслеживание (${bindings.size})") }
    if(message.isNotEmpty()) Text(message)
}
