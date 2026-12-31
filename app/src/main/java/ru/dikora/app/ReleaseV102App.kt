package ru.dikora.app

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.withContext
import ru.dikora.app.data.weather.*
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
    weatherGatewayFetchOverride: ((String, () -> Unit) -> WeatherGatewayHttpResult)? = null) {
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
    var weatherDiaryOpen by rememberSaveable { mutableStateOf(false) }
    var weatherRegion by rememberSaveable(settings.homeRegionId) { mutableStateOf(settings.homeRegionId) }
    var weatherRetry by remember { mutableIntStateOf(0) }
    val weatherStorage = remember(appContext) { SharedPreferencesWeatherStorage(appContext) }
    val weatherRepository = remember(appContext, weatherStorage) {
        WeatherRepository(weatherStorage, WeatherPhotoStore(appContext))
    }
    BackHandler(enabled = weatherOpen) {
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
                onBack = { weatherDiaryOpen = false; weatherRetry++ },
            )
        } else if (weatherOpen) {
            // No endpoint is activated: only read the durable local cache.
            // A keyed composition cannot display a prior region's delayed read.
            key(weatherRegion) {
                val state by produceState<WeatherUiState>(WeatherUiState.Loading(weatherRegion?.let(MetRegionCenters::find)), weatherRegion, weatherRetry) {
                    val region = weatherRegion
                    value = withContext(Dispatchers.IO) {
                        readOfflineWeatherRegion(weatherStorage, region, System.currentTimeMillis())
                    }
                }
                val lifecycle = LocalLifecycleOwner.current.lifecycle
                val now by produceState(System.currentTimeMillis(), lifecycle) {
                    lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                        while (true) {
                            value = System.currentTimeMillis()
                            delay(5_000L)
                        }
                    }
                }
                WeatherHubScreen(
                    uiState = state,
                    nowMs = now,
                    selectedRegionId = weatherRegion,
                    consentGranted = false,
                    gatewayConfigured = false,
                    onSelectRegion = { weatherRegion = it },
                    onToggleConsent = {},
                    onRefresh = { weatherRetry++ },
                    onOpenDiary = { weatherDiaryOpen = true },
                    onBack = { weatherOpen = false },
                )
            }
        } else ReleaseV102Shell(
            profileRegionId = settings.homeRegionId,
            navigationLock = shellNavigationLock,
            homeContent = { _ ->
                // Local cache only, exactly as in the weather hub. Tick only while this
                // destination is mounted and resumed; never refresh or send region/GPS data.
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
                key(weatherRegion, weatherRetry) {
                    val region = weatherRegion
                    val cached by produceState<WeatherUiState>(
                        if (region == null) WeatherUiState.FirstEmpty
                        else WeatherUiState.Loading(MetRegionCenters.find(region)),
                    ) {
                        value = withContext(Dispatchers.IO) {
                            readOfflineWeatherRegion(weatherStorage, region, homeNow)
                        }
                    }
                    val state = remember(cached, region, homeNow) {
                        revalidateMountedWeatherState(cached, region, homeNow)
                    }
                    ReleaseV2HomeScreen(
                        onOpenWeather = { weatherOpen = true },
                        weatherUiState = state,
                        weatherRegionId = region,
                        weatherNowMs = homeNow,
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
