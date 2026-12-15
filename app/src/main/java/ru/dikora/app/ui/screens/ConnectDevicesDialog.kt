package ru.dikora.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.connect.*
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.ui.map.*
import java.io.File
import java.time.Instant
import java.util.Locale
import kotlin.math.*

@Composable
fun ConnectDevicesDialog(mapProvider: MapBasemapProvider, userPosition: MapUserPosition? = null, onRefreshGps: () -> Unit = {}, gpsBusy: Boolean = false, gpsMessage: String? = null, onClose: () -> Unit) {
    val context = LocalContext.current
    val background by ConnectBackground.state.collectAsState()
    val store = remember(context) { privateConnectStore(context) }
    val scope = rememberCoroutineScope()
    var profiles by remember { mutableStateOf<List<DogProfile>>(emptyList()) }
    var groupMode by remember { mutableStateOf(false) }
    var backupExpanded by rememberSaveable { mutableStateOf(false) }
    var diagnosticsExpanded by rememberSaveable { mutableStateOf(false) }
    var profileQuery by rememberSaveable { mutableStateOf("") }
    var profilePage by rememberSaveable { mutableIntStateOf(0) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var entries by remember { mutableStateOf<List<ConnectHistoryEntry>>(emptyList()) }
    var selectedEntry by rememberSaveable { mutableStateOf<String?>(null) }
    val tracks = remember(entries) { entries.flatMap { it.tracks } }
    val entry = entries.find { it.key==selectedEntry } ?: entries.lastOrNull()
    var exportKey by rememberSaveable { mutableStateOf<String?>(null) }
    var hardware by remember { mutableStateOf<ConnectHardwareReport?>(null) }
    var paired by remember { mutableStateOf<List<String>?>(null) }
    var bluetoothMessage by remember { mutableStateOf("") }
    val bluetoothPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        paired = if (granted) runCatching { pairedConnectDevices(context) }.getOrNull() else null
        bluetoothMessage = if (paired == null) "Нет доступа к списку Bluetooth" else ""
    }
    var loadedId by remember { mutableStateOf<String?>(null) }
    var profilesReady by remember { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }; var model by rememberSaveable { mutableStateOf("") }
    var familyName by rememberSaveable { mutableStateOf(DeviceFamily.GARMIN.name) }
    var message by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmDeleteEntry by remember { mutableStateOf(false) }
    var importId by rememberSaveable { mutableStateOf<String?>(null) }; var exportId by rememberSaveable { mutableStateOf<String?>(null) }
    var mapError by remember(selected) { mutableStateOf<String?>(null) }
    fun operation(block: suspend () -> Unit) {
        if (busy) return
        busy=true; message=""
        scope.launch { try { block() } catch(e: CancellationException) { throw e } catch(e: Exception) { message="Операция не выполнена. Проверьте файл или локальное хранилище." } finally { busy=false } }
    }
    var protocol by rememberSaveable { mutableStateOf(GpsProtocol.NMEA_RMC.name) }
    var protocolReport by remember { mutableStateOf<ProtocolReport?>(null) }
    var pendingProtocol by rememberSaveable { mutableStateOf<String?>(null) }
    val protocolImporter=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val chosen=pendingProtocol; pendingProtocol=null
        if(uri!=null && chosen!=null) operation {
            protocolReport=null
            protocolReport=withContext(Dispatchers.IO) {
                requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                    inspectProtocol(input,GpsProtocol.valueOf(chosen),Instant.now()) { coroutineContext.ensureActive() }
                }
            }
        }
    }
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id=importId; importId=null
        if(uri!=null && id!=null) operation {
            val result=withContext(Dispatchers.IO) {
                val check = { coroutineContext.ensureActive() }
                val bytes=requireNotNull(context.contentResolver.openInputStream(uri)).use { readConnectBytes(it,check) }
                store.importTrack(id,bytes,check); store.entries(id,check)
            }
            if(selected==id) { entries=result; selectedEntry=result.lastOrNull()?.key }
            message="Файлов в истории: ${result.size}. Повторный файл не дублируется. Это история, не живые координаты."
        }
    }
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gpx+xml")) { uri ->
        val id=exportId; val key=exportKey; exportId=null; exportKey=null
        if(uri!=null && id!=null && key!=null) operation {
            withContext(Dispatchers.IO) {
                val bytes=requireNotNull(store.export(id,key)); requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use { it.write(bytes) }
            }; message="GPX экспортирован"
        }
    }
    var backupPassword by remember { mutableStateOf("") }
    var backupConfirmation by remember { mutableStateOf("") }
    var pendingBackupPassword by remember { mutableStateOf<CharArray?>(null) }
    var backupPickerActive by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { pendingBackupPassword?.fill('\u0000') } }
    fun takePassword(): CharArray? {
        val password=pendingBackupPassword; pendingBackupPassword=null; backupPickerActive=false
        return password
    }
    fun preparePassword() {
        pendingBackupPassword?.fill('\u0000'); pendingBackupPassword=backupPassword.toCharArray()
        backupPassword=""; backupConfirmation=""; backupPickerActive=true
    }
    val backupExporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val password=takePassword()
        if(uri!=null && password!=null && !busy) operation {
            try {
                withContext(Dispatchers.IO) { requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use { out -> store.backupEncrypted(out,password) { coroutineContext.ensureActive() } } }
                message="Зашифрованная резервная копия создана. Сохраните пароль отдельно."
            } finally { password.fill('\u0000') }
        } else password?.fill('\u0000')
    }
    val backupImporter=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val password=takePassword()
        if(uri!=null && password!=null && !busy) operation {
            try {
                profiles=withContext(Dispatchers.IO) { requireNotNull(context.contentResolver.openInputStream(uri)).use { input -> store.restoreEncrypted(input,password) { coroutineContext.ensureActive() } } }
                selected=profiles.firstOrNull()?.id; message="Профили и GPX восстановлены"
            } finally { password.fill('\u0000') }
        } else password?.fill('\u0000')
    }
    var confirmLegacy by remember { mutableStateOf(false) }
    val legacyImporter=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        backupPickerActive=false
        if(uri!=null) operation {
            profiles=withContext(Dispatchers.IO) { requireNotNull(context.contentResolver.openInputStream(uri)).use { input -> store.restore(input) { coroutineContext.ensureActive() } } }
            selected=profiles.firstOrNull()?.id; message="Старая незашифрованная копия восстановлена"
        }
    }
    LaunchedEffect(Unit) {
        try { profiles=withContext(Dispatchers.IO) { store.profiles() }; if(profiles.none { it.id==selected }) selected=profiles.firstOrNull()?.id; profilesReady=true }
        catch(e: CancellationException) { throw e } catch(e: Exception) { message="Не удалось прочитать профили" }
    }
    LaunchedEffect(selected, background.dogId) {
        loadedId=null; entries=emptyList(); val id=selected ?: return@LaunchedEffect
        try { entries=withContext(Dispatchers.IO) { store.entries(id) { coroutineContext.ensureActive() } }; loadedId=id }
        catch(e: CancellationException) { throw e } catch(e: Exception) { message="Не удалось прочитать историю" }
    }
    Dialog(onDismissRequest={ if(!busy && !backupPickerActive) onClose() },properties=DialogProperties(usePlatformDefaultWidth=false,dismissOnBackPress=!busy && !backupPickerActive,dismissOnClickOutside=false)) {
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Text("Устройства",style=MaterialTheme.typography.headlineSmall); TextButton(onClick=onClose,enabled=!busy && !backupPickerActive) { Text("Закрыть") } }
                Text("DALVETER CONNECT · Локальная история")
                if(background.dogId!=null) {
                    Text("Фоновое отслеживание: ${background.message}")
                    OutlinedButton(onClick={ConnectBackground.stop(context)}) { Text("Остановить фоновую сессию") }
                }
                TextButton(onClick={backupExpanded=!backupExpanded; if(!backupExpanded){backupPassword="";backupConfirmation=""}},enabled=!busy && !backupPickerActive) { Text(if(backupExpanded) "Скрыть резервные копии" else "Резервные копии и восстановление") }
                if(backupExpanded) {
                Text("Защищённая копия профилей и GPX (до 64 МиБ). Настройки подключения и токены не входят. Пароль невозможно восстановить; обычный экспорт GPX не шифруется.")
                OutlinedTextField(backupPassword,{backupPassword=it.take(256)},label={Text("Пароль копии (от 12 символов)")},singleLine=true,visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),enabled=!busy && !backupPickerActive,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(backupConfirmation,{backupConfirmation=it.take(256)},label={Text("Повтор пароля для создания")},singleLine=true,visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),enabled=!busy && !backupPickerActive,modifier=Modifier.fillMaxWidth())
                OutlinedButton(onClick={preparePassword(); try { backupExporter.launch("dalveter-connect.dvc2") } catch(_:Exception){takePassword()?.fill('\u0000');message="Не удалось открыть выбор файла"}},enabled=!busy && !backupPickerActive && profilesReady && backupPassword.length>=12 && backupPassword==backupConfirmation) { Text("Создать зашифрованную копию") }
                OutlinedButton(onClick={preparePassword();try {backupImporter.launch(arrayOf("*/*"))} catch(_:Exception){takePassword()?.fill('\u0000');message="Не удалось открыть выбор файла"}},enabled=!busy && !backupPickerActive && profilesReady && profiles.isEmpty() && backupPassword.length>=12) { Text("Восстановить защищённую копию") }
                TextButton(onClick={confirmLegacy=true},enabled=!busy && !backupPickerActive && profilesReady && profiles.isEmpty()) { Text("Импорт старой незашифрованной копии") }
                if(confirmLegacy) AlertDialog(onDismissRequest={confirmLegacy=false},title={Text("Незащищённая копия")},text={Text("Старая копия не подтверждает подлинность источника. Используйте только доверенный файл.")},confirmButton={TextButton(onClick={confirmLegacy=false;backupPassword="";backupConfirmation="";backupPickerActive=true;try {legacyImporter.launch(arrayOf("*/*"))}catch(_:Exception){backupPickerActive=false;message="Не удалось открыть выбор файла"}}){Text("Выбрать файл")}},dismissButton={TextButton(onClick={confirmLegacy=false}){Text("Отмена")}})
                }
                TextButton(onClick={diagnosticsExpanded=!diagnosticsExpanded},enabled=!busy) { Text(if(diagnosticsExpanded) "Скрыть диагностику" else "Диагностика оборудования") }
                if(diagnosticsExpanded) {
                OutlinedButton(onClick={operation { hardware=withContext(Dispatchers.IO){inspectConnectHardware(context)} }},enabled=!busy) { Text("Проверить возможности телефона") }
                hardware?.let { report ->
                    Text("USB Host: ${if(report.usbHost) "поддерживается" else "нет"} · Bluetooth LE: ${if(report.ble) "поддерживается" else "нет"}")
                    Text("USB-устройств: ${report.devices.size}. Обнаружение не подтверждает совместимость.")
                    report.devices.forEach { Text(it) }
                }
                OutlinedButton(onClick={
                    if (android.os.Build.VERSION.SDK_INT >= 31 && context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED) bluetoothPermission.launch(android.Manifest.permission.BLUETOOTH_CONNECT)
                    else { paired = runCatching { pairedConnectDevices(context) }.getOrNull(); bluetoothMessage = if (paired == null) "Не удалось прочитать список Bluetooth" else "" }
                },enabled=!busy) { Text("Показать сопряжённые Bluetooth-устройства") }
                paired?.let { names -> Text("Сопряжено: ${names.size}. Это не подключение к GPS."); names.forEach { Text(it) } }
                if (bluetoothMessage.isNotBlank()) Text(bluetoothMessage)
                OutlinedButton(onClick={ if (runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)) }.isFailure) bluetoothMessage="Настройки Bluetooth недоступны" },enabled=!busy) { Text("Настройки Bluetooth") }
                Text("Диагностика GPS-протоколов",style=MaterialTheme.typography.titleMedium)
                Text("Проверка текстового файла до 1 МиБ. Координаты не сохраняются и не используются для слежения или геозон.")
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    GpsProtocol.entries.forEach { item -> FilterChip(selected=protocol==item.name,onClick={protocol=item.name; protocolReport=null},enabled=!busy,label={Text(if(item==GpsProtocol.NMEA_RMC) "NMEA RMC" else "JSON v1")}) }
                }
                OutlinedButton(onClick={pendingProtocol=protocol; protocolImporter.launch(arrayOf("*/*"))},enabled=!busy) { Text("Проверить GPS-файл") }
                protocolReport?.let { report ->
                    Text("Принято: ${report.accepted} · Отклонено: ${report.rejected} · Пропущено: ${report.ignored}")
                    Text("С меткой времени за последние 30 с: ${report.freshTimestamp}. Это не подтверждает живое подключение.")
                    TextButton(onClick={protocolReport=null},enabled=!busy) { Text("Очистить результат") }
                }
                Text("Garmin: импорт GPX доступен без интернета. Экспериментальный мост через часы Connect IQ находится на этапе испытаний; живые координаты Garmin пока недоступны.",style=MaterialTheme.typography.bodyMedium)
                }
                OutlinedTextField(name,{name=it.take(80)},label={Text("Кличка собаки")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!busy)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) { DeviceFamily.entries.forEach { family -> FilterChip(selected=familyName==family.name,onClick={familyName=family.name},label={Text(family.label)},enabled=!busy) } }
                OutlinedTextField(model,{model=it.take(80)},label={Text("Модель ошейника (необязательно)")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!busy)
                Button(onClick={operation { val dog=withContext(Dispatchers.IO) { store.add(name,DeviceFamily.valueOf(familyName),model) }; profiles=profiles+dog; loadedId=null; selected=dog.id; name=""; model="" }},enabled=!busy && profilesReady && name.isNotBlank()) { Text("Добавить профиль") }
                if(profiles.isNotEmpty()) {
                    Text("Профилей: ${profiles.size}",style=MaterialTheme.typography.titleMedium)
                    profiles.firstOrNull { it.id==selected }?.let { Text("Выбрана: ${it.name}") }
                    OutlinedTextField(profileQuery,{profileQuery=it.take(80);profilePage=0},label={Text("Поиск по кличке и модели")},singleLine=true,modifier=Modifier.fillMaxWidth())
                    val matches=remember(profiles,profileQuery) { filterConnectProfiles(profiles,profileQuery) }
                    val pageCount=((matches.size+7)/8).coerceAtLeast(1)
                    val page=profilePage.coerceIn(0,pageCount-1)
                    if(matches.isEmpty()) Text("Профили не найдены")
                    matches.drop(page*8).take(8).forEach { dog ->
                        key(dog.id) { FilterChip(selected=selected==dog.id,onClick={if(selected!=dog.id) {loadedId=null; selected=dog.id}},enabled=!busy,label={Text("${dog.name} · ${dog.model.ifBlank { dog.family.label }}")},modifier=Modifier.fillMaxWidth()) }
                    }
                    if(pageCount>1) Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        TextButton(onClick={profilePage=page-1},enabled=page>0) { Text("Назад") }
                        Text("${page+1}/$pageCount",modifier=Modifier.weight(1f))
                        TextButton(onClick={profilePage=page+1},enabled=page<pageCount-1) { Text("Далее") }
                    }
                }
                if(profiles.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState())) { FilterChip(selected=!groupMode,onClick={groupMode=false},enabled=!busy,label={Text("Одна собака")}); FilterChip(selected=groupMode,onClick={groupMode=true},enabled=!busy,label={Text("Группа")}) }
                    if(groupMode) ConnectGroupPanel(profiles,mapProvider,userPosition,!busy)
                }
                selected?.takeIf { it==loadedId }?.let { id ->
                    var manualSample by remember(id,groupMode) { mutableStateOf<TelemetrySnapshot?>(null) }
                    if(!groupMode) key(id) { ConnectTraccarPanel(id,mapProvider,userPosition,!busy) { manualSample=it } }
                    val searchDog=profiles.firstOrNull { it.id==id }
                    val searchHistory=remember(searchDog,entries) { searchDog?.let { latestHistoricalPosition(it,entries,Instant.now())?.point } }
                    ConnectSearchPanel(id,if(background.dogId!=null) background.samples[id] else manualSample,searchHistory,userPosition,mapProvider,onRefreshGps,gpsBusy,gpsMessage)
                    Text("История выбранной собаки",style=MaterialTheme.typography.titleMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Button(onClick={ importId=id; importer.launch(arrayOf("*/*")) },enabled=!busy && background.dogId==null && entries.size<CONNECT_MAX_SESSIONS) { Text("Добавить GPX") }
                        OutlinedButton(onClick={exportId=id; exportKey=entry?.key; exporter.launch("dalveter-track.gpx")},enabled=!busy && entry!=null) { Text("Экспорт файла") }
                    }
                    Text("Файлы: ${entries.size}/$CONNECT_MAX_SESSIONS · лимит $CONNECT_MAX_HISTORY_POINTS точек на профиль")
                    if(entry!=null) TextButton(onClick={confirmDeleteEntry=true},enabled=!busy && background.dogId==null) { Text("Удалить выбранный файл",color=MaterialTheme.colorScheme.error) }
                    entries.forEachIndexed { index, item -> FilterChip(selected=entry?.key==item.key,onClick={selectedEntry=item.key},enabled=!busy,label={Text("${if(item.key.startsWith("live-")) "GPS-запись" else "Файл"} ${index+1} · ${item.tracks.sumOf{it.pointCount}} точек")}) }
                    if(tracks.isEmpty()) Text("Нет сохранённых треков") else {
                        val stats by produceState<ConnectHistoryStatistics?>(null,tracks) {
                            value=null
                            value=withContext(Dispatchers.Default) { historyStatistics(tracks) }
                        }
                        val summary=stats
                        if(summary==null) Text("Рассчитываем статистику…") else {
                        Text("${tracks.size} треков · ${summary.points} точек · ${summary.segments} сегментов · ${String.format(Locale.getDefault(),"%.2f",summary.distanceMeters/1000)} км")
                        Text("Расстояния суммируются по файлам: совпадающие участки могут учитываться повторно.",style=MaterialTheme.typography.bodySmall)
                        Text("Скорость на участках с корректным временем: ${summary.meanTimedSpeedKmh?.let{String.format(Locale.getDefault(),"%.1f км/ч",it)} ?: "нет данных"} · ${summary.timedEdges}/${summary.totalEdges} интервалов")
                        }
                        Text("Исторические координаты; не используйте как подтверждение текущего положения.")
                        if (entry != null) key(id, entry.key) { ConnectAnalyticsPanel(id, entry, entries, profiles, store, !busy) }
                        val dog=profiles.firstOrNull{it.id==id}
                        val latest=remember(dog,entries) { dog?.let{latestHistoricalPosition(it,entries)} }
                        key(id,entry?.key) {
                            val available=entry!!.tracks
                            var trackIndex by rememberSaveable { mutableIntStateOf(0) }
                            val selectedTrack=trackIndex.coerceIn(0,available.lastIndex)
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                TextButton(onClick={trackIndex=selectedTrack-1},enabled=selectedTrack>0) { Text("Назад") }
                                Text("Трек ${selectedTrack+1}/${available.size}",modifier=Modifier.weight(1f))
                                TextButton(onClick={trackIndex=selectedTrack+1},enabled=selectedTrack<available.lastIndex) { Text("Вперёд") }
                            }
                            key(selectedTrack) { ConnectPlaybackPanel(available[selectedTrack]) }
                        }
                        if(latest!=null && (mapProvider.availability as? MapBasemapAvailability.Available)?.offlineCapable == true) {
                            Text("Метка И1 — историческая позиция; карта должна покрывать эту точку.",style=MaterialTheme.typography.bodySmall)
                            val point=latest.point; val coordinates=PlaceCoordinates(point.latitude,point.longitude)
                            key(id,point) { mapProvider.Content(MapViewRequest(points=emptyList(),historicalDogs=listOf(MapHistoricalDogPoint(id,1,coordinates)),initialCenter=coordinates),Modifier.fillMaxWidth().height(240.dp),onRendererError={mapError=it}) }
                            mapError?.let { Text("Карта недоступна",color=MaterialTheme.colorScheme.error) }
                        } else Text("Для просмотра точки на карте активируйте локальную офлайн-карту.")
                    }
                    TextButton(onClick={confirmDelete=true},enabled=!busy && background.dogId==null) { Text("Удалить профиль и историю",color=MaterialTheme.colorScheme.error) }
                }
                if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if(message.isNotEmpty()) Text(message)
            }
        }
    }
    if(confirmDeleteEntry) AlertDialog(onDismissRequest={confirmDeleteEntry=false},title={Text("Удалить выбранный GPX?")},text={Text("Этот файл будет удалён из локальной истории. Остальные файлы и профиль сохранятся.")},confirmButton={TextButton(onClick={confirmDeleteEntry=false; val id=selected; val key=entry?.key; if(id!=null && key!=null && !ConnectBackground.occupied()) operation { val result=withContext(Dispatchers.IO){store.deleteEntry(id,key); store.entries(id)}; if(selected==id){entries=result; selectedEntry=result.lastOrNull()?.key}; message="Файл удалён" }}) {Text("Удалить")}},dismissButton={TextButton(onClick={confirmDeleteEntry=false}) {Text("Отмена")}})
    if(confirmDelete) AlertDialog(onDismissRequest={confirmDelete=false},title={Text("Удалить профиль?")},text={Text("Локальная история этой собаки тоже будет удалена.")},confirmButton={TextButton(onClick={confirmDelete=false; val id=selected; if(id!=null && !ConnectBackground.occupied()) operation { withContext(Dispatchers.IO){store.delete(id)}; profiles=profiles.filterNot{it.id==id}; loadedId=null; selected=profiles.firstOrNull()?.id }}) {Text("Удалить")}},dismissButton={TextButton(onClick={confirmDelete=false}) {Text("Отмена")}})
}

@Composable
private fun ConnectTrackPreview(track: DogTrack, frame: ConnectPlayback.Frame) {
    val color=MaterialTheme.colorScheme.primary
    val preview by produceState<ConnectPreview?>(null,track) {
        value=null
        value=withContext(Dispatchers.Default) { buildConnectPreview(track) { coroutineContext.ensureActive() } }
    }
    val model=preview
    if(model==null) { LinearProgressIndicator(Modifier.fillMaxWidth()); return }
    val geometry=model.segments
    val bounds=listOf(model.minX,model.maxX,model.minY,model.maxY)
    fun offset(p: PreviewPoint, width:Float, height:Float):Offset {
        val (minX,maxX,minY,maxY)=bounds
        val scale=min((width-24).coerceAtLeast(1f)/(maxX-minX).coerceAtLeast(.000001),(height-24).coerceAtLeast(1f)/(maxY-minY).coerceAtLeast(.000001))
        return Offset((width/2+(p.x-(minX+maxX)/2)*scale).toFloat(),(height/2-(p.y-(minY+maxY)/2)*scale).toFloat())
    }
    Box(Modifier.fillMaxWidth().height(140.dp)) {
        Spacer(Modifier.matchParentSize().drawWithCache {
            val path=Path(); val singles=mutableListOf<Offset>()
            geometry.forEach { segment ->
                val first=offset(segment.first(),size.width,size.height)
                if(segment.size==1) singles.add(first) else {
                    path.moveTo(first.x,first.y)
                    for(i in 1 until segment.size) { val next=offset(segment[i],size.width,size.height); path.lineTo(next.x,next.y) }
                }
            }
            onDrawBehind { drawPath(path,color,style=Stroke(width=3f)); singles.forEach { drawCircle(color,4f,it) } }
        })
        Canvas(Modifier.matchParentSize()) { drawCircle(color,7f,offset(model.project(frame.point),size.width,size.height)) }
    }
    if(model.drawnPoints<model.originalPoints) Text("Предпросмотр: ${model.drawnPoints} из ${model.originalPoints} точек. Короткие сегменты могут быть пропущены; GPX сохранён полностью.",style=MaterialTheme.typography.labelSmall)
}

@Composable
private fun ConnectPlaybackPanel(track: DogTrack) {
    val playback=remember(track) { ConnectPlayback(track) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    val frame=playback.frame(index)
    LaunchedEffect(playing,playback) {
        while(playing && index<playback.size-1) { delay(250); index=playback.next(index) }
        playing=false
    }
    Text(track.name.ifBlank { "Без названия" },style=MaterialTheme.typography.titleSmall)
    ConnectTrackPreview(track,frame)
    Text("Точка ${index.coerceIn(0,playback.size-1)+1}/${playback.size} · сегмент ${frame.segmentIndex+1} · ${frame.point.time ?: "время неизвестно"}")
    if(playback.size>1) Slider(value=index.coerceIn(0,playback.size-1).toFloat(),onValueChange={playing=false; index=it.toInt()},valueRange=0f..(playback.size-1).toFloat())
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Button(onClick={if(index>=playback.size-1) index=0; playing=!playing},enabled=playback.size>1) { Text(if(playing) "Пауза" else "Воспроизвести") }
        TextButton(onClick={playing=false; index=0}) { Text("В начало") }
    }
    Text("Схема трека без подложки · 4 точки/с, не реальное время. Между сегментами нет интерполяции.",style=MaterialTheme.typography.labelSmall)
}
