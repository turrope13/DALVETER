package ru.dikora.app.ui.screens

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.withLock
import ru.dikora.app.MainActivity
import ru.dikora.app.data.connect.BACKGROUND_LAUNCH_WINDOW_MS
import ru.dikora.app.data.connect.ConnectBackgroundLease
import ru.dikora.app.data.connect.ConnectCadence
import ru.dikora.app.data.connect.ConnectGroup
import ru.dikora.app.data.connect.ConnectGroupMonitor
import ru.dikora.app.data.connect.ConnectLiveRecorder
import ru.dikora.app.data.connect.ConnectMonitor
import ru.dikora.app.data.connect.ConnectRetry
import ru.dikora.app.data.connect.ConnectZone
import ru.dikora.app.data.connect.TelemetrySnapshot
import ru.dikora.app.data.connect.TraccarDecoder
import ru.dikora.app.data.connect.TraccarEndpoint
import java.time.Instant

private const val RUN_CHANNEL="dalveter_connect_run_v1"
private const val ALERT_CHANNEL="dalveter_connect_alert_v1"
private const val RUN_NOTIFICATION=61450
private const val ALERT_NOTIFICATION=61500
private const val ACTION_START="ru.dikora.app.connect.START"
private const val ACTION_STOP="ru.dikora.app.connect.STOP"
private const val SESSION="session"
private const val ALERT_NOTIFICATION_COUNT=50
private const val MONITOR_TICK_MS=1000L
private const val MILLIS_PER_SECOND=1000L

/** Main-thread-only Android bridge. Secrets are never placed in an Intent, notification or disk. */
internal object ConnectBackground {
    data class State(val dogId: String?=null, val message: String="", val samples: Map<String,TelemetrySnapshot?> = emptyMap(), val recording: ConnectLiveRecorder.Result? = null)
    internal class Config(val client: TraccarEndpoint,val group: ConnectGroup,val record: Boolean,val cadence: ConnectCadence)
    private val lease=ConnectBackgroundLease()
    private val mainHandler=Handler(Looper.getMainLooper())
    private var pending: Config?=null
    private val _state=MutableStateFlow(State())
    val state=_state.asStateFlow()
    fun occupied(): Boolean=lease.current()!=null
    fun prepareNotifications(context: Context) {
        val manager=requireNotNull(context.getSystemService(NotificationManager::class.java))
        manager.createNotificationChannel(NotificationChannel(RUN_CHANNEL,"Отслеживание DALVETER",NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel(ALERT_CHANNEL,"Предупреждения DALVETER CONNECT",NotificationManager.IMPORTANCE_DEFAULT))
    }
    fun notificationsAvailable(context: Context): Boolean {
        val manager=requireNotNull(context.getSystemService(NotificationManager::class.java))
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permissionGranted && manager.areNotificationsEnabled() &&
            channelEnabled(manager, RUN_CHANNEL) && channelEnabled(manager, ALERT_CHANNEL)
    }
    private fun channelEnabled(manager: NotificationManager, id: String): Boolean =
        (manager.getNotificationChannel(id)?.importance ?: NotificationManager.IMPORTANCE_NONE) !=
            NotificationManager.IMPORTANCE_NONE

    fun start(context: Context, dogId: String, endpoint: String, token: String, device: Long, zone: ConnectZone?, record: Boolean = false, cadence: ConnectCadence = ConnectCadence.STANDARD): Boolean {
        val group=runCatching { ConnectGroup(mapOf(device to dogId),zone?.let { mapOf(dogId to it) }.orEmpty()) }.getOrNull() ?: return false
        return startGroup(context,endpoint,token,group,record,cadence)
    }
    fun startGroup(context: Context, endpoint: String, token: String, group: ConnectGroup, record: Boolean = false, cadence: ConnectCadence = ConnectCadence.STANDARD): Boolean {
        if(occupied()) return false
        val config=runCatching { prepareNotifications(context); require(notificationsAvailable(context)); Config(TraccarEndpoint(endpoint,token),group,record,cadence) }.getOrNull() ?: return false
        val dogId=group.dogs.first()
        val v=lease.reserve(dogId,SystemClock.elapsedRealtime()) ?: return false
        pending=config; _state.value=State(dogId,"Запуск фоновой сессии…",group.dogs.associateWith { null })
        return try {
            context.startForegroundService(Intent(context,ConnectBackgroundService::class.java).setAction(ACTION_START).putExtra(SESSION,v.id))
            mainHandler.postDelayed({
                if(lease.expireUnclaimed(v.id,SystemClock.elapsedRealtime())) {
                    pending=null
                    _state.value=State(message="Запуск фоновой сессии не подтверждён")
                }
            },BACKGROUND_LAUNCH_WINDOW_MS)
            true
        } catch (_: Exception) { finish(v.id,"Не удалось запустить фоновую сессию"); false }
    }
    fun claim(id: String): Pair<String,Config>? {
        val config=pending ?: return null
        if(!lease.claim(id,SystemClock.elapsedRealtime())) return null
        pending=null; return requireNotNull(lease.current()).dogId to config
    }
    fun rejectStart(id: String) {
        if(lease.discardUnclaimed(id)) {
            pending=null
            _state.value=State(message="Запуск отменён или просрочен")
        }
    }
    fun active(id: String)=lease.active(id,SystemClock.elapsedRealtime())
    fun publish(id: String,state: State) { if(active(id)) _state.value=state }
    fun stop(context: Context) {
        val v=lease.current() ?: return
        if(!lease.stop(v.id)) return
        pending=null; _state.value=State(v.dogId,"Остановка…")
        // If still pending, let onStartCommand consume the cancelled start, without using credentials.
        if(v.phase==ConnectBackgroundLease.Phase.RUNNING) {
            // A false stopService result does not prove that outstanding IO has stopped.
            // Retain admission until the claimed service confirms worker completion.
            try {
                context.stopService(Intent(context,ConnectBackgroundService::class.java))
            } catch (_: Exception) {
                _state.value=State(v.dogId,"Остановка не подтверждена; ожидаем завершения сессии")
            }
        }
    }
    fun markingStop(id: String) {
        if(lease.stop(id)) { pending=null; _state.value=State(lease.current()?.dogId,"Остановка…") }
    }
    fun finish(id: String,message: String) {
        if(lease.release(id)) { pending=null; _state.value=State(message=message) }
    }
}

class ConnectBackgroundService: Service() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var session: String?=null
    private var monitor: ConnectGroupMonitor?=null
    private var reason="Фоновая сессия завершена"
    private val manager get()=requireNotNull(getSystemService(NotificationManager::class.java))
    override fun onBind(intent: Intent?): IBinder?=null
    override fun onStartCommand(intent: Intent?, flags: Int,startId: Int): Int {
        val id=intent?.getStringExtra(SESSION)
        if(intent?.action==ACTION_STOP) {
            if(id!=null && id==session) halt("Сессия остановлена пользователем")
            else if(session==null) stopSelf(startId)
            return START_NOT_STICKY
        }
        if(session!=null) return START_NOT_STICKY
        if(id==null || intent?.action!=ACTION_START) { stopSelf(startId); return START_NOT_STICKY }
        val claimed=ConnectBackground.claim(id)
        if(claimed==null) {
            // Stale start intents must not take ownership of a newer reservation.
            ConnectBackground.rejectStart(id)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        session=id
        val (dog,config)=claimed
        try {
            require(ConnectBackground.notificationsAvailable(this))
            val notification=runningNotification(id,"Ожидание координат GPS")
            if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q) startForeground(RUN_NOTIFICATION,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else startForeground(RUN_NOTIFICATION,notification)
        } catch(_: Exception) { halt("Фоновая сессия недоступна"); return START_NOT_STICKY }
        val m: ConnectGroupMonitor
        val recorder: ConnectLiveRecorder?
        try {
            m=ConnectGroupMonitor(config.group)
            monitor=m
            recorder=if(config.record) ConnectLiveRecorder(privateConnectStore(this),id,config.group.dogs.toSet()) else null
        } catch (_: Exception) {
            halt("Не удалось подготовить фоновую сессию")
            return START_NOT_STICKY
        }
        var recording: ConnectLiveRecorder.Result?=null
        // Main-thread accumulator; only the polling coroutine mutates the recorder on IO.
        val pendingRecordingGaps=mutableSetOf<String>()
        val retry=ConnectRetry(config.cadence)
        var networkError=false
        var lastText=""
        fun publish(result: ConnectGroupMonitor.Result) {
            if(!ConnectBackground.active(id)) return
            if(recorder!=null) result.alerts.filter { it.event==ConnectMonitor.Event.FIX_LOST }.forEach { pendingRecordingGaps.add(it.dogId) }
            val baseText=if(networkError) retry.decision.safeText() else "Свежие координаты: ${result.freshCount}/${config.group.dogs.size}"
            val text=baseText + if(recorder==null) "" else " · запись" + (recording?.let { if(it.failedDogs.isNotEmpty() || it.fullDogs.isNotEmpty()) " (не пишутся: ${(it.failedDogs+it.fullDogs).size})" else "" } ?: "")
            ConnectBackground.publish(id,ConnectBackground.State(dog,text,result.snapshots,recording))
            if(text!=lastText) { manager.notify(RUN_NOTIFICATION,runningNotification(id,text)); lastText=text }
            result.alerts.groupBy { it.dogId }.forEach { (dogId,alerts) ->
                val index=config.group.dogs.indexOf(dogId)
                if(index<0) return@forEach
                val message=alerts.joinToString("; ") { when(it.event) {
                    ConnectMonitor.Event.FIX_LOST -> "Нет свежих координат GPS"
                    ConnectMonitor.Event.FIX_RESTORED -> "Свежие координаты восстановлены"
                    ConnectMonitor.Event.ZONE_EXIT -> "Подтверждён выход за геозону"
                    ConnectMonitor.Event.ZONE_ENTER -> "Подтверждено возвращение в геозону"
                } }
                manager.notify(ALERT_NOTIFICATION+index,Notification.Builder(this,ALERT_CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("DALVETER CONNECT · собака ${index+1}").setContentText(message).setStyle(Notification.BigTextStyle().bigText(message)).setVisibility(Notification.VISIBILITY_SECRET).setAutoCancel(true).setContentIntent(openApp()).build())
            }
        }
        scope.launch {
            try {
                while(ConnectBackground.active(id)) {
                    if(!ConnectBackground.notificationsAvailable(this@ConnectBackgroundService)) { halt("Уведомления отключены"); return@launch }
                    publish(m.tick(Instant.now())); delay(MONITOR_TICK_MS)
                }
                halt("Срок фоновой сессии истёк")
            } catch(e: CancellationException) { throw e } catch(_: Exception) { halt("Фоновая проверка остановлена") }
        }
        scope.launch {
            try {
                val decoder=TraccarDecoder(config.group.bindings)
                while(ConnectBackground.active(id)) {
                    var failure: Exception?=null
                    val rows=try { connectRequestMutex.withLock { withContext(Dispatchers.IO) { readTraccarRows(config.client.fetch { coroutineContext.ensureActive() },config.group.bindings.keys,decoder) } } }
                    catch(e: CancellationException) { throw e } catch(e: Exception) { failure=e; null }
                    if(!ConnectBackground.active(id)) break
                    networkError=rows==null
                    val now=Instant.now()
                    val decision=if(rows==null) retry.fail(requireNotNull(failure),now) else retry.success()
                    val result=if(rows==null) m.failed(now) else m.received(rows,now)
                    publish(result)
                    if(recorder!=null) {
                        val gaps=pendingRecordingGaps.toSet(); pendingRecordingGaps.clear()
                        recording=withContext(Dispatchers.IO) {
                            recorder.markGaps(gaps)
                            recorder.observe(result.snapshots,now) { coroutineContext.ensureActive() }
                        }
                        publish(m.tick(Instant.now()))
                    }
                    if(decision.stopped) { halt(decision.safeText()); return@launch }
                    delay(requireNotNull(decision.delaySeconds)*MILLIS_PER_SECOND)
                }
            } catch(e: CancellationException) { throw e } catch(_: Exception) { halt("Фоновая синхронизация остановлена") }
        }
        return START_NOT_STICKY
    }
    private fun openApp(): PendingIntent=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    private fun runningNotification(id:String,text:String): Notification {
        val stop=PendingIntent.getService(this,0,Intent(this,ConnectBackgroundService::class.java).setAction(ACTION_STOP).setData(android.net.Uri.parse("dalveter-connect://stop/$id")).putExtra(SESSION,id),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this,RUN_CHANNEL).setSmallIcon(android.R.drawable.ic_menu_mylocation).setContentTitle("DALVETER CONNECT · фоновое отслеживание").setContentText(text).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_SECRET).setContentIntent(openApp()).addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),"Остановить",stop).build()).build()
    }
    private fun halt(message:String) {
        reason=message; session?.let { ConnectBackground.markingStop(it) }; monitor?.stop(); scope.cancel(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
    }
    override fun onTimeout(startId:Int,fgsType:Int) { halt("Лимит фоновой службы Android") }
    override fun onTaskRemoved(rootIntent: Intent?) { halt("Приложение удалено из списка задач") }
    override fun onDestroy() {
        val id=session
        val finalReason=reason
        if(id!=null) {
            ConnectBackground.markingStop(id)
            // Cancellation is not completion. The parent job waits for all its children,
            // including blocking IO. Publish idle state only after that completion.
            requireNotNull(scope.coroutineContext[Job]).invokeOnCompletion {
                Handler(Looper.getMainLooper()).post { ConnectBackground.finish(id,finalReason) }
            }
        }
        try {
            scope.cancel()
            monitor?.stop()
            repeat(ALERT_NOTIFICATION_COUNT) { manager.cancel(ALERT_NOTIFICATION+it) }
        } finally {
            super.onDestroy()
        }
    }
}

/** Shared offline overlay; stable session numbering and no third-party online map payload. */
internal fun backgroundDogTrails(state: ConnectBackground.State): List<ru.dikora.app.ui.map.MapDogTrail> =
    state.samples.keys.mapIndexedNotNull { i,id ->
        val segments=state.recording?.trails?.get(id) ?: return@mapIndexedNotNull null
        ru.dikora.app.ui.map.MapDogTrail(id,i+1,segments.map { segment -> segment.filter { ru.dikora.app.data.CoordinateValidator.isValid(it.latitude,it.longitude) }.map { ru.dikora.app.data.PlaceCoordinates(it.latitude,it.longitude) } }.filter { it.isNotEmpty() })
    }
