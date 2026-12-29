package ru.dikora.app.ui.screens

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.BuildConfig
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.weather.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

// Sole activation switch; update only after the human owner accepts this MET terms revision
// and approves the named contact and closed pilot. Never enable automatically or in release.
private val OWNER_ACCEPTED_MET_TERMS: String? = MetPilotCity.TERMS_REVISION
internal fun metCityPilotEnabled() = BuildConfig.DEBUG &&
    (BuildConfig.APPLICATION_ID == "ru.dikora.app.weatherpilot" ||
        BuildConfig.APPLICATION_ID == "ru.dikora.app.acceptancepilot") &&
    OWNER_ACCEPTED_MET_TERMS == MetPilotCity.TERMS_REVISION
private const val MET_CONTACT = "https://github.com/turrope13/DALVETER"
private class MetCityGrant

internal fun metCityLiveAccess(inUse: () -> Boolean, allowed: () -> Boolean, online: () -> Boolean): () -> MetForegroundAccess =
    { MetForegroundAccess(inUse(), online(), publicCityConsent = allowed()) }

@Composable
internal fun MetCityPilotForecast(render: @Composable (WeatherForecastResult.Available, MetRegionCenters.Center) -> Unit) {
    if (!metCityPilotEnabled()) return
    val context = LocalContext.current
    var readComplete by remember(context) { mutableStateOf(false) }
    var selectedRegion by remember(context) { mutableStateOf<String?>(null) }
    // Read only the saved administrative region when this screen enters composition.
    LaunchedEffect(context) {
        selectedRegion = withContext(Dispatchers.IO) { LocalStore(context.applicationContext).homeRegionId }
        readComplete = true
    }
    if (!readComplete) return
    val center = MetRegionCenters.find(selectedRegion)
    if (center == null) {
        Text(if (selectedRegion == null) "Выбери регион в настройках." else "Для этого региона нет проверенного центра прогноза.")
        return
    }
    key(center.regionId) {
        MetCityPilotForCenter(center) { available -> render(available, center) }
    }
}

@Composable
private fun MetCityPilotForCenter(
    center: MetRegionCenters.Center,
    render: @Composable (WeatherForecastResult.Available) -> Unit
) {
    val context = LocalContext.current
    val owner = remember(context) { context.connectLifecycleOwner() }
    val scope = rememberCoroutineScope()
    val inUse = remember { AtomicBoolean(false) }
    val grantedCity = remember { AtomicReference<MetCityGrant?>(null) }
    var foreground by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf<WeatherForecastResult.Available?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    DisposableEffect(owner) {
        fun update() {
            foreground = owner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true
            inUse.set(foreground)
            if (!foreground) grantedCity.set(null)
        }
        val observer = LifecycleEventObserver { _, _ -> update() }
        owner?.lifecycle?.addObserver(observer)
        update()
        onDispose {
            inUse.set(false)
            grantedCity.set(null)
            owner?.lifecycle?.removeObserver(observer)
        }
    }

    val location = center.location()
    fun readCityCache(): WeatherForecast? {
        val storage = SharedPreferencesWeatherStorage.cityPilot(context)
        val snapshot = storage.load() as? WeatherLoadResult.Success ?: return null
        return snapshot.forecasts.singleOrNull { it.belongsTo(location) &&
            forecastCacheUsable(it, System.currentTimeMillis()) }
    }
    // Opening this screen may read existing local data, never dispatch a network request.
    LaunchedEffect(context, center.regionId) {
        val cached = withContext(Dispatchers.IO) { readCityCache() }
        if (!isRefreshing && loaded == null && cached != null) {
            loaded = WeatherForecastResult.Available(cached, fromCache = true)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Прогноз · ${center.label}",
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge
        )
        loaded?.let { render(it) }
        Text("Нажатие передаст MET Norway IP-адрес и координаты этого населённого пункта, не GPS.")
        OutlinedButton(enabled = foreground && !isRefreshing, onClick = click@{
            if (isRefreshing || !inUse.get()) return@click
            val grant = MetCityGrant()
            grantedCity.set(grant)
            isRefreshing = true
            message = null
            scope.launch {
                try {
                    val (fresh, cached) = withContext(Dispatchers.IO) {
                        val worker = coroutineContext
                        val settings = LocalStore(context.applicationContext)
                        val allowed = { inUse.get() && grantedCity.get() === grant && metCityPilotEnabled() &&
                            runCatching { settings.homeRegionId == center.regionId }.getOrDefault(false) }
                        val manager = context.getSystemService(ConnectivityManager::class.java)
                        val online = { runCatching {
                            manager?.let { it.getNetworkCapabilities(it.activeNetwork)
                                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) } == true
                        }.getOrDefault(false) }
                        val storage = SharedPreferencesWeatherStorage.cityPilot(context)
                        val existing = storage.load() as? WeatherLoadResult.Success
                        val prepared = existing != null && (location in existing.locations ||
                            (allowed() && storage.updateGuarded(allowed) { state ->
                                check(allowed())
                                check(state.locations.none { it.id == location.id })
                                state.copy(locations = state.locations + location)
                            } is WeatherWriteResult.Updated))
                        if (!prepared) return@withContext WeatherForecastResult.Failure("Кэш города недоступен") to null
                        val session = MetRequestSession(
                            MetRequestCoordinator(MetRetryStore(context.filesDir.resolve("met-city-pilot/retry"))),
                            MetHttpsTransport()
                        )
                        val result = MetRefreshPipeline(session, storage::load, storage::updateGuarded).refresh(
                            location, System::currentTimeMillis, ::metCityPilotEnabled, allowed, MET_CONTACT,
                            checkCancellation = { worker.ensureActive() },
                            access = metCityLiveAccess(inUse::get, allowed, online)
                        )
                        result to readCityCache()
                    }
                    if (inUse.get() && grantedCity.get() === grant) {
                        loaded = fresh as? WeatherForecastResult.Available
                            ?: cached?.let { WeatherForecastResult.Available(it, fromCache = true) }
                        message = when (fresh) {
                            is WeatherForecastResult.Unavailable -> fresh.message
                            is WeatherForecastResult.Failure -> fresh.message
                            WeatherForecastResult.NotConfigured -> "Источник не подключён"
                            is WeatherForecastResult.Available -> null
                        }
                    }
                } finally {
                    grantedCity.compareAndSet(grant, null)
                    isRefreshing = false
                }
            }
        }) { Text(if (isRefreshing) "Получаем прогноз…" else "Получить прогноз") }
        message?.let { Text(it) }
    }
}
