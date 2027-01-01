package ru.dikora.app

import android.content.Context
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.withContext
import ru.dikora.app.data.weather.*
import ru.dikora.app.data.news.MchsNewsAccess
import ru.dikora.app.data.news.MchsNewsRepository
import ru.dikora.app.data.news.MchsNewsSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.ui.map.V1FieldMapScreen
import ru.dikora.app.ui.map.V1MapGroundSelection
import ru.dikora.app.ui.screens.*
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.ui.theme.DalveterBackAction
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Next pilot only. Retains the V1 package and local stores without initializing unrelated modules. */
@Composable
internal fun ReleaseV102App(context: Context, store: LocalStore, gearRepositoryOverride: GearRepository? = null,
    routeStoreOverride: RouteStore? = null, routeWriterOverride: LocalRouteWriter? = null,
    routeImeInsetsOverride: WindowInsets? = null, weatherNowOverride: Long? = null,
    weatherGatewayFetchOverride: ((String, () -> Unit) -> WeatherGatewayHttpResult)? = null,
    gpsTestHooks: V154GpsTestHooks? = null,
    directGfsTestTransport: DynamicalPointTransport? = null,
    directGfsGpsTestEnabled: Boolean = false,
    mchsNewsAccessOverride: MchsNewsAccess? = null,
    mchsRegionalAccessOverride: MchsNewsAccess? = null) {
    val appContext = context.applicationContext
    val repository = remember(appContext) {
        KnowledgeRepository(
            SharedPreferencesKnowledgeCatalogStorage(appContext),
            SharedPreferencesKnowledgePersonalStorage(appContext),
            AssetKnowledgeCatalogProvider(appContext),
        )
    }
    val settings = rememberReleaseV102SettingsState(appContext, store)
    val gearRepository = remember(appContext, gearRepositoryOverride) {
        gearRepositoryOverride ?: GearRepository(SharedPreferencesGearStorage(appContext), InternalGearPhotoStorage(appContext))
    }
    val gearWriteBusy = remember { mutableStateOf(false) }
    val routeStore = remember(appContext, routeStoreOverride) { routeStoreOverride ?: RouteStore(appContext) }
    val routeWriter = remember(routeStoreOverride, routeWriterOverride) {
        routeWriterOverride ?: if (routeStoreOverride == null) processLocalRouteWriter else LocalRouteWriter()
    }
    val journalWriter = processLocalJournalWriter
    // Mutations lock all destinations and child write/back actions. Dirty local edits
    // lock only shell destination changes, not editor actions or explicit discard.
    val navigationLock = remember(routeWriter, journalWriter) { derivedStateOf {
        gearWriteBusy.value || routeWriter.busy.value || journalWriter.busy.value
    } }
    val routeDraftDirty = remember { mutableStateOf(false) }
    val diaryDraftDirty = remember { mutableStateOf(false) }
    val shellNavigationLock = remember(navigationLock) { derivedStateOf {
        navigationLock.value || routeDraftDirty.value || diaryDraftDirty.value
    } }
    val gearNotice = rememberSaveable { mutableStateOf<String?>(null) }
    var selectedGround by remember { mutableStateOf<V1MapGroundSelection?>(null) }
    var weatherOpen by rememberSaveable { mutableStateOf(false) }
    // Intentionally not saved: only a new explicit Home action may mount the live feed.
    var mchsNewsOpen by remember { mutableStateOf(false) }
    var weatherDiaryOpen by rememberSaveable { mutableStateOf(false) }
    var weatherRegion by rememberSaveable(settings.homeRegionId) { mutableStateOf(settings.homeRegionId) }
    var weatherRetry by remember { mutableIntStateOf(0) }
    val weatherStorage = remember(appContext) { SharedPreferencesWeatherStorage(appContext) }
    val weatherRepository = remember(appContext, weatherStorage) {
        WeatherRepository(weatherStorage, WeatherPhotoStore(appContext))
    }
    val directGfs = BuildConfig.DALVETER_WEATHER_DIRECT_GFS_ENABLED || directGfsTestTransport != null
    val directGfsGps = directGfs && (BuildConfig.DALVETER_WEATHER_DIRECT_GFS_GPS_ENABLED ||
        (directGfsTestTransport != null && directGfsGpsTestEnabled))
    val weatherTransport = remember(directGfs) {
        val host = BuildConfig.DALVETER_WEATHER_GATEWAY_HOST
        if (directGfs || host.isBlank()) null else WeatherGatewayTransport("https://$host/v1/weather", host)
    }
    val directClient = remember(appContext, directGfs, directGfsTestTransport, weatherNowOverride) {
        if (!directGfs) null else DynamicalPointClient(
            DynamicalRequestGate(appContext), directGfsTestTransport ?: DynamicalPointTransport(),
        ) { weatherNowOverride ?: System.currentTimeMillis() }
    }
    val weatherBridge = remember(weatherStorage, weatherGatewayFetchOverride, weatherNowOverride, weatherTransport, directClient) {
        if (directClient != null) WeatherGatewayRepositoryBridge.forDynamicalPoint(
            weatherStorage, { region, check -> directClient.get(region, check) },
        ) { weatherNowOverride ?: System.currentTimeMillis() }
        else {
            val fetch = weatherGatewayFetchOverride ?: weatherTransport?.let { t ->
                { region: String, check: () -> Unit -> t.get(region, check) }
            }
            fetch?.let { WeatherGatewayRepositoryBridge(weatherStorage, it) { weatherNowOverride ?: System.currentTimeMillis() } }
        }
    }
    val gpsBridge: GpsForecastBridge? = remember(appContext, gpsTestHooks, weatherTransport, weatherNowOverride, directGfs, directGfsGps, directClient) {
        if (directGfsGps && directClient != null) {
            GfsRussiaCoverage.load(appContext)?.let { coverage ->
                GfsGpsForecastBridge(coverage, SharedPreferencesWeatherStorage.gfsGpsForecastCache(appContext),
                    { cell, check -> directClient.getGps(cell, check) }) { weatherNowOverride ?: System.currentTimeMillis() }
            }
        } else if (directGfs) null else {
            val fetch = gpsTestHooks?.fetchCell ?: weatherTransport?.takeIf { BuildConfig.DALVETER_WEATHER_GATEWAY_GPS_ENABLED }?.let { t ->
                { cell: WeatherGpsCell, check: () -> Unit -> t.getGpsCell(cell, check) }
            }
            fetch?.let { WeatherGpsGatewayBridge(SharedPreferencesWeatherStorage.gpsForecastCache(appContext), it) {
                weatherNowOverride ?: System.currentTimeMillis()
            } }
        }
    }
    // Region and approximate GPS transfer are distinct session-only choices.
    var weatherConsent by remember { mutableStateOf(false) }
    var gpsConsent by remember { mutableStateOf(false) }
    var gpsPermissionTick by remember { mutableIntStateOf(0) }
    val gpsSession = remember { V154GpsSession() }
    var weatherCancelled by remember(weatherRegion) { mutableStateOf(false) }
    val weatherEpoch = remember { AtomicLong(0L) }
    val gpsPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        gpsSession.invalidate(); weatherEpoch.incrementAndGet(); gpsPermissionTick++
    }
    BackHandler(enabled = weatherOpen) {
        weatherEpoch.incrementAndGet()
        if (weatherDiaryOpen) {
            weatherDiaryOpen = false
            weatherRetry++
        } else weatherOpen = false
    }
    DikoraAppearanceTheme(settings.darkTheme, settings.appearance) {
        if (weatherOpen && weatherDiaryOpen) {
            // Existing local repository and actual diary UI, provider remains NotConfigured.
            WeatherScreen(
                repository = weatherRepository,
                mapPlaces = emptyList(),
                mapLoadError = null,
                outings = emptyList(),
                plans = emptyList(),
                onOpenMapPlace = {},
                onBack = { weatherEpoch.incrementAndGet(); weatherDiaryOpen = false; weatherRetry++ },
            )
        } else if (weatherOpen) {
            // A new region or consent/cancellation decision invalidates the mounted request.
            key(weatherRegion, weatherRetry, weatherConsent, weatherCancelled, weatherBridge) {
                val region = weatherRegion
                val lifecycle = LocalLifecycleOwner.current.lifecycle
                val clock by produceState(System.currentTimeMillis(), lifecycle) {
                    lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                        while (true) {
                            value = System.currentTimeMillis()
                            delay(5_000L)
                        }
                    }
                }
                val now = weatherNowOverride ?: clock
                val gpsUi = rememberV154GpsUi(appContext, gpsBridge, gpsTestHooks, gpsSession, gpsConsent,
                    region, weatherCancelled, weatherRetry, gpsPermissionTick) { weatherEpoch.incrementAndGet() }
                val gpsPresentation = gpsUi.presentation(now)
                val state by if (weatherBridge == null) {
                    produceState<WeatherUiState>(WeatherUiState.Loading(region?.let(MetRegionCenters::find)), region, weatherRetry) {
                        value = withContext(Dispatchers.IO) {
                            readOfflineWeatherRegion(weatherStorage, region, now)
                        }
                    }
                } else key(gpsUi.regionNetworkAllowed) {
                    rememberV149RegionWeather(weatherStorage, weatherBridge, region, weatherConsent && gpsUi.regionNetworkAllowed,
                        weatherCancelled, weatherRetry, weatherEpoch, weatherNowOverride)
                }
                WeatherHubScreen(
                    uiState = state,
                    nowMs = now,
                    selectedRegionId = weatherRegion,
                    consentGranted = weatherConsent,
                    gatewayConfigured = weatherBridge != null,
                    directPublicSource = directGfs,
                    onSelectRegion = {
                        gpsSession.toggle(false); gpsConsent = false; weatherEpoch.incrementAndGet()
                        weatherCancelled = false; weatherRegion = it
                    },
                    onToggleConsent = { weatherEpoch.incrementAndGet(); weatherCancelled = false; weatherConsent = it },
                    onRefresh = { gpsSession.invalidate(); weatherEpoch.incrementAndGet(); weatherCancelled = false; weatherRetry++ },
                    onCancelRefresh = { gpsSession.invalidate(); weatherEpoch.incrementAndGet(); weatherCancelled = true },
                    onOpenDiary = { gpsSession.invalidate(); weatherEpoch.incrementAndGet(); weatherDiaryOpen = true },
                    onBack = { weatherEpoch.incrementAndGet(); weatherOpen = false },
                    gpsWeather = gpsPresentation,
                    gpsConfigured = gpsBridge != null,
                    gpsConsent = gpsConsent,
                    gpsLocating = gpsUi.locating,
                    gpsDeviceReady = gpsUi.deviceReady,
                    onToggleGpsConsent = { enabled ->
                        gpsSession.toggle(enabled); gpsConsent = enabled
                        weatherEpoch.incrementAndGet(); weatherCancelled = false; weatherRetry++
                        if (enabled && gpsTestHooks == null && !readV154GpsDevice(appContext).permission) {
                            gpsPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                        }
                    },
                )
            }
        } else if (mchsNewsOpen) {
            val access = remember(appContext, mchsNewsAccessOverride) {
                mchsNewsAccessOverride ?: MchsNewsRepository(appContext)
            }
            val profileRegion = settings.homeRegionId
            val regionSource = MchsNewsSource.forSelectedRegion(profileRegion)
            val regionalAccess = remember(appContext, regionSource, mchsRegionalAccessOverride) {
                regionSource?.let { source ->
                    mchsRegionalAccessOverride ?: MchsNewsRepository(appContext, source = source)
                }
            }
            MchsNewsHubRoute(profileRegion, access, regionalAccess, onBack = { mchsNewsOpen = false })
        } else ReleaseV102Shell(
            profileRegionId = settings.homeRegionId,
            navigationLock = shellNavigationLock,
            homeContent = { _ ->
                // Region-only gateway uses the same durable cache as the weather hub.
                // With no configured endpoint the original local-only behavior is retained.
                val homeNow = if (weatherNowOverride != null) weatherNowOverride else {
                    val lifecycle = LocalLifecycleOwner.current.lifecycle
                    val now by produceState(System.currentTimeMillis(), lifecycle) {
                        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                            while (true) {
                                value = System.currentTimeMillis()
                                delay(5_000L)
                            }
                        }
                    }
                    now
                }
                // Reset the mounted snapshot on region changes/retry, not just its IO task.
                key(weatherRegion, weatherRetry, weatherConsent, weatherCancelled, weatherBridge) {
                    val region = weatherRegion
                    val gpsUi = rememberV154GpsUi(appContext, gpsBridge, gpsTestHooks, gpsSession, gpsConsent,
                        region, weatherCancelled, weatherRetry, gpsPermissionTick) { weatherEpoch.incrementAndGet() }
                    val cached by if (weatherBridge == null) {
                        produceState<WeatherUiState>(
                            if (region == null) WeatherUiState.FirstEmpty
                            else WeatherUiState.Loading(MetRegionCenters.find(region)),
                        ) {
                            value = withContext(Dispatchers.IO) {
                                readOfflineWeatherRegion(weatherStorage, region, homeNow)
                            }
                        }
                    } else key(gpsUi.regionNetworkAllowed) {
                        rememberV149RegionWeather(weatherStorage, weatherBridge, region, weatherConsent && gpsUi.regionNetworkAllowed,
                            weatherCancelled, weatherRetry, weatherEpoch, weatherNowOverride)
                    }
                    val state = remember(cached, region, homeNow) {
                        revalidateMountedWeatherState(cached, region, homeNow)
                    }
                    ReleaseV2HomeScreen(
                        onOpenWeather = { weatherEpoch.incrementAndGet(); weatherOpen = true },
                        weatherUiState = state,
                        weatherRegionId = region,
                        newsRegionId = settings.homeRegionId,
                        weatherNowMs = homeNow,
                        gpsWeather = gpsUi.presentation(homeNow),
                        gpsLocating = gpsUi.locating,
                        onOpenMchsNews = { mchsNewsOpen = true },
                    )
                }
            },
            mapContent = { openGrounds, openTools, openRoutes ->
                V1FieldMapScreen(selectedGround = selectedGround, onOpenGrounds = openGrounds,
                    onOpenTools = openTools, onOpenRoutes = openRoutes)
            },
            routesContent = { close ->
                ReleaseV111LocalRouteScreen(routeStore, routeWriter, navigationLock, close,
                    onDraftDirtyChanged = { routeDraftDirty.value = it }, imeInsetsOverride = routeImeInsetsOverride)
            },
            groundsContent = { openMap ->
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        DalveterBackAction(label = "К карте", onClick = openMap)
                    }
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        ReleaseV1HuntingGroundsScreen(onOpenMap = { name, coordinates ->
                            selectedGround = V1MapGroundSelection(
                                name,
                                PlaceCoordinates(coordinates.latitude, coordinates.longitude),
                                coordinates.kind,
                            )
                            openMap()
                        })
                    }
                }
            },
            communityContent = { goHome -> ReleaseV102CommunityTab(repository, onBack = goHome) },
            referenceContent = { section, onBackToHub ->
                when (section) {
                    ReleaseV102Reference.ANIMALS -> ReleaseV102SpeciesBrowser(
                        repository = repository,
                        tab = ReleaseV1Tab.ANIMALS,
                        profileRegionId = settings.homeRegionId,
                        onBack = onBackToHub,
                    ) { article -> ReleaseV1HuntingRules(article, settings.homeRegionId) }
                    ReleaseV102Reference.FISH -> ReleaseV102SpeciesBrowser(
                        repository = repository,
                        tab = ReleaseV1Tab.FISH,
                        profileRegionId = settings.homeRegionId,
                        onBack = onBackToHub,
                    ) { article -> ReleaseV1FishingRules(article, settings.homeRegionId) }
                    ReleaseV102Reference.GENERAL -> ReleaseV102GeneralReference(onBack = onBackToHub)
                    ReleaseV102Reference.NATURE -> ReleaseV109NatureLibrary(onBackToHub)
                }
            },
            settingsContent = { ReleaseV102SettingsScreen(settings) },
            preparationContent = { close ->
                var gearOpen by remember { mutableStateOf(false) }
                var diaryOpen by rememberSaveable { mutableStateOf(false) }
                if (diaryOpen) {
                    val diary = remember(appContext) { JournalRepository(JournalDatabase.get(appContext), NoDiaryPhotoAccess, PlaceVisitStore(appContext)) }
                    ReleaseV111LocalJournalScreen(diary, journalWriter, navigationLock,
                        onDraftDirtyChanged = { diaryDraftDirty.value = it },
                        // Existing synthetic test seam is shared by the two actual local editors.
                        imeInsetsOverride = routeImeInsetsOverride) {
                        if (!navigationLock.value) diaryOpen = false
                    }
                } else if (gearOpen) {
                    ReleaseV110OrdinaryGearScreen(gearRepository, gearWriteBusy, gearNotice,
                        onBack = { if (!gearWriteBusy.value) gearOpen = false })
                } else Column(Modifier.fillMaxSize()) {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        DalveterBackAction(label = "К инструментам", onClick = close)
                    }
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        ReleaseV1PreparationScreen(
                            onOpenGear = { if (!navigationLock.value) gearOpen = true },
                            onOpenJournal = { if (!navigationLock.value) diaryOpen = true },
                        )
                    }
                }
            },
        )
    }
}

/**
 * Region-only foreground weather. The lease is invalidated synchronously by the root on
 * select/revoke/cancel/back, and by disposal plus coroutine cancellation on tab/lifecycle changes.
 * Valid cache short-circuits the bridge; no background polling is installed.
 */
@Composable
private fun rememberV149RegionWeather(
    storage: WeatherStorage,
    bridge: WeatherGatewayRepositoryBridge,
    region: String?,
    consent: Boolean,
    cancelled: Boolean,
    retry: Int,
    epoch: AtomicLong,
    nowOverride: Long?,
): State<WeatherUiState> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val expectedEpoch = remember(region, consent, cancelled, retry, bridge) { epoch.get() }
    val mounted = remember(region, consent, cancelled, retry, bridge) { AtomicBoolean(true) }
    DisposableEffect(mounted) { onDispose { mounted.set(false) } }
    val initial = if (region == null) WeatherUiState.FirstEmpty else WeatherUiState.Loading(MetRegionCenters.find(region))
    return produceState<WeatherUiState>(initial, region, consent, cancelled, retry, bridge, lifecycle) {
        if (region == null) {
            value = WeatherUiState.FirstEmpty
            return@produceState
        }
        if (cancelled) {
            val cached = withContext(Dispatchers.IO) {
                readOfflineWeatherRegion(storage, region, nowOverride ?: System.currentTimeMillis())
            }
            value = if (cached is WeatherUiState.ProviderUnavailable || cached is WeatherUiState.Loading)
                WeatherUiState.Cancelled(MetRegionCenters.find(region)) else cached
            return@produceState
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val result = withContext(Dispatchers.IO) {
                val scope = currentCoroutineContext()
                fun current() = mounted.get() && epoch.get() == expectedEpoch && scope.isActive
                bridge.refreshRegion(
                    region,
                    isConsentGranted = { consent && current() },
                    isSelectionStillCurrent = ::current,
                    checkCancellation = { scope.ensureActive(); check(current()) },
                )
            }
            if (mounted.get() && epoch.get() == expectedEpoch) value = result
            // A single attempt per resume or explicit decision. Cache TTL/expiry remains authoritative.
            awaitCancellation()
        }
    }
}
