package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraBottomSheet
import ru.dikora.app.ui.theme.DikoraSwipeCommit
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.stackDikoraSection
import ru.dikora.app.ui.theme.DikoraNatureMark
import ru.dikora.app.ui.theme.DikoraPalette
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.foundation.BorderStroke
import ru.dikora.app.ui.theme.DikoraSearchField
import ru.dikora.app.ui.theme.DikoraPageHeading
import ru.dikora.app.ui.theme.DikoraErrorState
import ru.dikora.app.ui.theme.DikoraLoadingState
import ru.dikora.app.ui.theme.DikoraAssetImage

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.R
import androidx.compose.ui.res.painterResource
import ru.dikora.app.data.CoordinateDisplayFormat
import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.map.OfflineGeodesy
import ru.dikora.app.data.PlaceCoordinateFormatter
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.GpsFixPolicy
import ru.dikora.app.data.GpsLocationProvider
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceDraft
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceSaveOutcome
import ru.dikora.app.data.PlaceDeleteOutcome
import ru.dikora.app.data.PlaceVisitHistoryOuting
import ru.dikora.app.data.PlaceVisitHistorySource
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.export.mapExportRecord
import ru.dikora.app.data.map.OfflineMapCatalog
import ru.dikora.app.data.map.OfflineMapCatalogEntry
import ru.dikora.app.data.map.OfflineMapImportResult
import ru.dikora.app.data.map.OfflineMapCatalogSnapshot
import ru.dikora.app.data.map.OfflineMapState
import ru.dikora.app.data.map.OfflineMapVerificationResult
import ru.dikora.app.data.map.MapViewportStore
import ru.dikora.app.data.map.mapViewportStorageKey
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.ui.map.MapBasemapAvailability
import ru.dikora.app.ui.map.selectMapBasemapProvider
import ru.dikora.app.ui.map.MapSourceReadState
import ru.dikora.app.ui.map.mapSourceBlockReason
import ru.dikora.app.ui.map.mapSourceSummary
import ru.dikora.app.ui.map.MapBasemapProvider
import ru.dikora.app.ui.map.MapPlacePoint
import ru.dikora.app.ui.map.MapHistoricalDogPoint
import ru.dikora.app.ui.map.MapLiveDogPoint
import ru.dikora.app.ui.map.dogTrailColor
import ru.dikora.app.data.connect.*
import ru.dikora.app.ui.map.MapViewRequest
import ru.dikora.app.ui.map.MapCameraCommand
import ru.dikora.app.ui.map.MapUserPosition
import ru.dikora.app.ui.map.MapViewport
import ru.dikora.app.ui.map.OnlineRasterBasemapProvider
import ru.dikora.app.ui.map.MapsforgeBasemapProvider
import ru.dikora.app.ui.map.StarterBasemapOverview
import ru.dikora.app.ui.map.BundledPlace
import ru.dikora.app.ui.map.BundledChukotkaDetail
import ru.dikora.app.ui.map.BundledPilotPresentation
import ru.dikora.app.ui.map.BundledPlaceSearchPanel
import ru.dikora.app.ui.map.MapOnlinePrivacyNotice
import ru.dikora.app.ui.map.MapScaleBar
import ru.dikora.app.ui.map.MapCompass
import ru.dikora.app.ui.map.PlaceOverlayProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Diagnostic branch only. With no observer the original component keeps its original modifier.
internal class MapToolbarTouchDiagnostics(
    val searchModifier: Modifier,
    val onSearchClick: (Boolean, Boolean) -> Unit,
    val onOtherClick: (String) -> Unit,
)

internal val LocalMapToolbarTouchDiagnostics = staticCompositionLocalOf<MapToolbarTouchDiagnostics?> { null }

private enum class PlaceHistoryFilter(val label: String) {
    ALL("Вся история"), VISITED("Есть посещения"), NEVER_VISITED("Нет связанной истории")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlacesScreen(
    repository: PlaceRepository,
    historySource: PlaceVisitHistorySource,
    placeVisitStore: PlaceVisitStore,
    onOpenOuting: (String) -> Unit,
    onCreateOutingAtPlace: (String) -> Unit = {},
    initialPlaceId: String? = null,
    onInitialPlaceConsumed: () -> Unit = {},
    initialCreateRequest: Int = 0,
    onInitialCreateConsumed: () -> Unit = {},
    basemapProvider: MapBasemapProvider? = null,
    onOpenWeather: (String) -> Unit = {},
    onOpenFieldMode: (String, String) -> Unit = { _, _ -> },
    onInitialPlaceBack: () -> Unit = {},
    onlineBasemapProvider: MapBasemapProvider? = null,
    networkMapsEnabled: Boolean = false,
    homeRegionId: String? = null,
) {
    val outings by remember(historySource) { historySource.observeOutings() }.collectAsState(initial = emptyList())
    var visitLinks by remember(placeVisitStore) { mutableStateOf<PlaceVisitLoadResult?>(null) }
    LaunchedEffect(placeVisitStore, outings) {
        visitLinks = withContext(Dispatchers.IO) { placeVisitStore.load() }
    }
    var loadResult by remember(repository) { mutableStateOf<PlaceLoadResult?>(null) }
    var isLoadingPlaces by remember(repository) { mutableStateOf(true) }
    var searchText by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<PlaceCategory?>(null) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var coordinatesOnly by rememberSaveable { mutableStateOf(false) }
    var historyFilter by rememberSaveable { mutableStateOf(PlaceHistoryFilter.ALL) }
    var sortOption by rememberSaveable { mutableStateOf(PlaceSortOption.NEWEST) }
    var compactCards by rememberSaveable { mutableStateOf(false) }
    var showMapOverview by rememberSaveable { mutableStateOf(true) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var showRoutes by remember { mutableStateOf(false) }
    var showPlaceSearch by remember { mutableStateOf(false) }
    val touchDiagnostics = LocalMapToolbarTouchDiagnostics.current
    var foundBundledPlace by remember { mutableStateOf<BundledPlace?>(null) }
    var showConnectDevices by rememberSaveable { mutableStateOf(false) }
    var editingPlace by remember { mutableStateOf<PlaceEntry?>(null) }
    var selectedPlaceId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedPlace = selectedPlaceId?.let { id ->
        (loadResult as? PlaceLoadResult.Success)?.places?.singleOrNull { it.id == id }
    }
    var initialSearchPlaceId by rememberSaveable { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val offlineMapCatalog = remember(context) { OfflineMapCatalog(context) }
    val mapViewportStore = remember(context) { MapViewportStore(context) }
    var mapCatalog by remember { mutableStateOf(OfflineMapCatalogSnapshot(emptyList(), null, 0L)) }
    var catalogReadState by remember(offlineMapCatalog) { mutableStateOf(MapSourceReadState.LOADING) }
    var catalogGeneration by remember(offlineMapCatalog) { mutableIntStateOf(0) }
    var activeMapFile by remember(mapCatalog.activeMap, mapCatalog.requestedActiveMapId, catalogGeneration) { mutableStateOf<java.io.File?>(null) }
    var activeFileReadState by remember(mapCatalog.activeMap, mapCatalog.requestedActiveMapId, catalogGeneration) { mutableStateOf(MapSourceReadState.LOADING) }
    var mapImportMessage by remember { mutableStateOf<String?>(null) }
    var importingMap by remember { mutableStateOf(false) }
    var recoveryScan by remember { mutableStateOf<ru.dikora.app.data.map.MapRecoveryScan?>(null) }
    var recoveryMessage by remember { mutableStateOf<String?>(null) }
    var mapPendingDeletion by remember { mutableStateOf<OfflineMapCatalogEntry?>(null) }
    var mapPendingActivation by remember { mutableStateOf<OfflineMapCatalogEntry?>(null) }
    var mapPendingVerification by remember { mutableStateOf<OfflineMapCatalogEntry?>(null) }
    var showMapCatalog by remember { mutableStateOf(false) }
    var showLayerControls by remember { mutableStateOf(false) }
    var nearbyOrigin by remember { mutableStateOf<PlaceCoordinates?>(null) }
    var nearbyOriginLabel by remember { mutableStateOf("") }
    var showPlaceLayer by rememberSaveable { mutableStateOf(true) }
    var showUserLayer by rememberSaveable { mutableStateOf(true) }
    var mapUserPosition by remember { mutableStateOf<MapUserPosition?>(null) }
    var mapGpsMessage by remember { mutableStateOf<String?>(null) }
    var mapRendererMessage by remember { mutableStateOf<String?>(null) }
    var mapGpsBusy by remember { mutableStateOf(false) }
    var mapSelectedClusterIndex by remember { mutableIntStateOf(0) }
    var editingInitialCoordinates by remember { mutableStateOf<PlaceCoordinates?>(null) }
    var showPlaceDetail by rememberSaveable { mutableStateOf(false) }
    suspend fun refreshMapCatalog() {
        catalogReadState = MapSourceReadState.LOADING
        try {
            mapCatalog = offlineMapCatalog.snapshot()
            catalogGeneration++
            catalogReadState = MapSourceReadState.READY
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) {
            catalogReadState = MapSourceReadState.FAILED
            throw failure
        }
    }
    fun retryMapSource() {
        if (catalogReadState == MapSourceReadState.LOADING || importingMap) return
        catalogReadState = MapSourceReadState.LOADING
        scope.launch {
            try {
                refreshMapCatalog()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mapImportMessage = failure.message ?: "Не удалось прочитать каталог карт."
            }
        }
    }
    val mapFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            importingMap = true
            try {
                when (val result = offlineMapCatalog.import(uri)) {
                    is OfflineMapImportResult.Imported -> {
                        refreshMapCatalog()
                        mapImportMessage = "Проверяем ${result.entry.displayName} движком Mapsforge…"
                        when (val checked = offlineMapCatalog.verify(result.entry.id)) {
                            is OfflineMapVerificationResult.Opened -> mapImportMessage = "Mapsforge прочитал заголовок карты. Открытая карта может содержать повреждённые блоки; выберите её для просмотра."
                            is OfflineMapVerificationResult.Failed -> mapImportMessage = checked.reason
                        }
                    }
                    is OfflineMapImportResult.Rejected -> mapImportMessage = result.reason
                }
                refreshMapCatalog()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mapImportMessage = failure.message ?: "Не удалось прочитать каталог карт."
            } finally {
                importingMap = false
            }
        }
    }
    LaunchedEffect(offlineMapCatalog) {
        try {
            refreshMapCatalog()
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) {
            catalogReadState = MapSourceReadState.FAILED
            mapImportMessage = failure.message ?: "Не удалось прочитать каталог карт."
        }
    }
    LaunchedEffect(mapCatalog.activeMap, mapCatalog.requestedActiveMapId, catalogGeneration) {
        val active = mapCatalog.activeMap
        activeMapFile = null
        activeFileReadState = MapSourceReadState.LOADING
        if (active == null) {
            activeFileReadState = if (mapCatalog.requestedActiveMapId == null) MapSourceReadState.READY else MapSourceReadState.FAILED
        } else {
            try {
                activeMapFile = offlineMapCatalog.fileFor(active.id)
                activeFileReadState = if (activeMapFile != null) MapSourceReadState.READY else MapSourceReadState.FAILED
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) {
                activeFileReadState = MapSourceReadState.FAILED
                mapImportMessage = failure.message ?: "Не удалось открыть выбранную офлайн-карту."
            }
        }
    }
    val mapNetworkPreferences = remember(context) { context.applicationContext.getSharedPreferences("map_network", 0) }
    var allowOnlineMap by rememberSaveable { mutableStateOf(mapNetworkPreferences.getBoolean("enabled", networkMapsEnabled)) }
    val defaultOnlineProvider = remember { OnlineRasterBasemapProvider() }
    val hasSelectedOffline = mapCatalog.requestedActiveMapId != null
    val canRetryMapSource = !importingMap && (catalogReadState == MapSourceReadState.FAILED ||
        (catalogReadState == MapSourceReadState.READY && hasSelectedOffline && activeFileReadState == MapSourceReadState.FAILED))
    val blockedSourceReason = mapSourceBlockReason(catalogReadState, hasSelectedOffline, activeFileReadState)
    val mapProvider = remember(basemapProvider, mapCatalog.activeMap, activeMapFile, onlineBasemapProvider, allowOnlineMap, blockedSourceReason, hasSelectedOffline) {
        val suppliedOnline = basemapProvider?.takeIf { (it.availability as? MapBasemapAvailability.Available)?.offlineCapable == false }
        val offline = basemapProvider?.takeUnless { it === suppliedOnline } ?: MapsforgeBasemapProvider(mapCatalog.activeMap, activeMapFile)
        selectMapBasemapProvider(offline, suppliedOnline ?: onlineBasemapProvider ?: defaultOnlineProvider, allowOnlineMap, blockedSourceReason, hasSelectedOffline)
    }
    fun setOnlineMapEnabled(enabled: Boolean) {
        mapRendererMessage = null
        allowOnlineMap = enabled
        mapNetworkPreferences.edit().putBoolean("enabled", enabled).apply()
    }
    var showDogHistoryLayer by rememberSaveable { mutableStateOf(false) }
    var dogHistoryPositions by remember { mutableStateOf<List<HistoricalDogPosition>>(emptyList()) }
    var dogHistoryMessage by remember { mutableStateOf<String?>(null) }
    val dogHistoryOffline = (mapProvider.availability as? MapBasemapAvailability.Available)?.offlineCapable == true
    val connectStore = remember(context) { privateConnectStore(context) }
    val connectBackground by ConnectBackground.state.collectAsState()
    LaunchedEffect(showDogHistoryLayer, showConnectDevices, dogHistoryOffline,connectBackground.dogId) {
        dogHistoryPositions = emptyList(); dogHistoryMessage = null
        if (!showDogHistoryLayer || showConnectDevices || !dogHistoryOffline) return@LaunchedEffect
        dogHistoryMessage = "Читаем локальную историю собак…"
        try {
            val result = withContext(Dispatchers.IO) {
                var failures = 0
                val positions = connectStore.profiles().mapNotNull { dog ->
                    coroutineContext.ensureActive()
                    try { connectStore.latestPosition(dog) { coroutineContext.ensureActive() } }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { failures++; null }
                }.filter { CoordinateValidator.isValid(it.point.latitude,it.point.longitude) }
                positions to failures
            }
            dogHistoryPositions = result.first
            dogHistoryMessage = if (result.second > 0) "Не удалось прочитать историю ${result.second} профилей" else if (result.first.isEmpty()) "Нет исторических координат собак" else null
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { dogHistoryMessage = "Не удалось прочитать локальные профили" }
    }
    val showLocalDogs = showDogHistoryLayer && dogHistoryOffline && !showConnectDevices
    val visibleLiveDogs = remember(showLocalDogs,connectBackground.samples.keys.toList(),connectBackground.samples) { if(showLocalDogs) connectBackground.samples.entries.mapIndexedNotNull { index,(id,sample) ->
        val value=sample ?: return@mapIndexedNotNull null
        val p=value.fix.point
        if(!CoordinateValidator.isValid(p.latitude,p.longitude)) return@mapIndexedNotNull null
        MapLiveDogPoint(id,PlaceCoordinates(p.latitude,p.longitude),value.status==FixStatus.FRESH && value.sourceOpen,index+1)
    } else emptyList() }
    val visibleDogPositions = remember(showLocalDogs,dogHistoryPositions,visibleLiveDogs) {
        val liveIds=visibleLiveDogs.mapTo(hashSetOf()) { it.dogId }
        if(showLocalDogs) dogHistoryPositions.filter { it.dog.id !in liveIds } else emptyList()
    }
    val visibleDogTrails=remember(showLocalDogs,connectBackground.samples.keys.toList(),connectBackground.recording?.trails) {
        if(showLocalDogs) backgroundDogTrails(connectBackground) else emptyList()
    }
    val viewportKey = (mapProvider.availability as? MapBasemapAvailability.Available)?.let {
        mapViewportStorageKey(it.offlineCapable, mapCatalog.activeMapId)
    }
    // A renderer and its pending callbacks may only access their own camera state.
    var mapViewport by remember(viewportKey) { mutableStateOf<MapViewport?>(null) }
    var viewportReady by remember(viewportKey) { mutableStateOf(viewportKey == null) }
    var viewportSaveWarning by remember(viewportKey) { mutableStateOf<String?>(null) }
    val viewportWriteMutex = remember { Mutex() }
    var mapCameraCommandId by remember(viewportKey) { mutableLongStateOf(0L) }
    var mapCameraCommand by remember(viewportKey) { mutableStateOf<MapCameraCommand?>(null) }
    LaunchedEffect(viewportKey) {
        val key = viewportKey ?: return@LaunchedEffect
        mapViewport = withContext(Dispatchers.IO) { mapViewportStore.load(key) }
        viewportReady = true
    }
    LaunchedEffect(viewportKey, viewportReady, mapViewport) {
        val key = viewportKey ?: return@LaunchedEffect
        val current = mapViewport ?: return@LaunchedEffect
        if (!viewportReady) return@LaunchedEffect
        kotlinx.coroutines.delay(600L)
        val result = withContext(Dispatchers.IO) {
            viewportWriteMutex.withLock {
                ensureActive()
                mapViewportStore.save(key, current)
            }
        }
        viewportSaveWarning = when (result) {
            PreferenceWriteResult.CONFIRMED -> null
            PreferenceWriteResult.BLOCKED -> "Положение карты не сохранено: запись отклонена."
            PreferenceWriteResult.UNCERTAIN -> "Сохранение положения карты не подтверждено."
        }
    }
    val mapGpsProvider = remember(context) { GpsLocationProvider(context) }
    fun requestMapGps() {
        if (mapGpsBusy) return
        mapGpsBusy = true
        mapUserPosition = null
        scope.launch {
            mapGpsMessage = "Ожидаем свежую позицию GPS с точностью до 100 м…"
            try {
                val fix = withTimeout(30_000L) { mapGpsProvider.requestSingleFix() }
                if (!CoordinateValidator.isValid(fix.latitude, fix.longitude)) {
                    mapGpsMessage = "GPS вернул некорректные координаты."
                } else if (!GpsFixPolicy.isAcceptableAccuracy(fix.accuracy.takeIf { fix.hasAccuracy() })) {
                    mapGpsMessage = "Точность хуже допустимых ±100 м; позиция не принята."
                } else {
                    val position = MapUserPosition(PlaceCoordinates(fix.latitude, fix.longitude), fix.accuracy, fix.time)
                    mapUserPosition = position
                    val fixDetails = buildString {
                        append("Разовый GPS-фикс от ")
                        append(SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(fix.time)))
                        if (fix.hasAccuracy()) append(" · ±${fix.accuracy.toInt()} м")
                        if (fix.hasAltitude()) append(" · высота ${"%.0f".format(fix.altitude)} м")
                        if (fix.hasSpeed() && fix.speed > 0.5f) append(" · ${"%.1f".format(fix.speed * 3.6f)} км/ч")
                        if (fix.hasBearing()) append(" · курс ${"%.0f".format(fix.bearing)}°")
                        append("; не отслеживается")
                    }
                    mapGpsMessage = fixDetails
                    mapCameraCommandId++
                    mapCameraCommand = MapCameraCommand(mapCameraCommandId, MapViewport(position.coordinates, mapViewport?.zoom ?: 14))
                }
            } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
                mapGpsMessage = "Нет свежего GPS-фикса за 30 секунд. Попробуйте снова на открытом месте."
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: SecurityException) {
                mapGpsMessage = error.message ?: "Разрешение точной геолокации не выдано."
            } catch (error: Exception) {
                mapGpsMessage = error.message ?: "GPS сейчас недоступен. Проверьте, включена ли геолокация устройства."
            } finally {
                mapGpsBusy = false
            }
        }
    }
    fun centerMapAt(coordinates: PlaceCoordinates, zoom: Int = mapViewport?.zoom ?: 14) {
        mapCameraCommandId += 1
        mapCameraCommand = MapCameraCommand(
            mapCameraCommandId,
            MapViewport(coordinates, zoom, mapViewport?.rotationDegrees ?: 0f)
        )
    }
    val mapGpsPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        ) requestMapGps() else {
            mapUserPosition = null
            mapGpsMessage = "Разрешение точной геолокации не выдано. Положение не запрашивалось."
        }
    }

    fun requestOrCenterMapGps() {
        val position = mapUserPosition
        if (position != null) {
            centerMapAt(position.coordinates)
        } else {
            val fineGranted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
            if (fineGranted) requestMapGps()
            else mapGpsPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),
            )
        }
    }

    LaunchedEffect(repository) {
        isLoadingPlaces = true
        try {
            loadResult = loadPlacesOnIo(repository)
        } finally {
            isLoadingPlaces = false
        }
    }
    LaunchedEffect(initialPlaceId, loadResult) {
        val targetId = initialPlaceId ?: return@LaunchedEffect
        val loadedPlaces = (loadResult as? PlaceLoadResult.Success)?.places ?: return@LaunchedEffect
        selectedPlaceId = loadedPlaces.singleOrNull { it.id == targetId }?.id
        initialSearchPlaceId = selectedPlaceId
        showPlaceDetail = false
        showMapOverview = true
        if (selectedPlaceId == null) message = "Место MAP больше не найдено или его ID неоднозначен. Запись и связи не изменены."
        onInitialPlaceConsumed()
    }
    fun closePlaceDetail() {
        val returnToSearch = selectedPlaceId != null && selectedPlaceId == initialSearchPlaceId
        showPlaceDetail = false
        selectedPlaceId = null
        initialSearchPlaceId = null
        if (returnToSearch) onInitialPlaceBack()
    }
    BackHandler(enabled = showPlaceDetail || selectedPlaceId != null || showEditor) {
        when {
            showEditor -> {
                showEditor = false
                editingPlace = null
                editingInitialCoordinates = null
            }
            else -> closePlaceDetail()
        }
    }
    LaunchedEffect(initialCreateRequest, loadResult) {
        if (initialCreateRequest > 0 && loadResult is PlaceLoadResult.Success) {
            showMapOverview = false
            editingPlace = null
            editingInitialCoordinates = null
            selectedPlaceId = null
            showEditor = true
            onInitialCreateConsumed()
        }
    }

    fun reload() {
        scope.launch {
            isLoadingPlaces = true
            try {
                loadResult = loadPlacesOnIo(repository)
            } finally {
                isLoadingPlaces = false
            }
        }
    }

    val places = (loadResult as? PlaceLoadResult.Success)?.places.orEmpty()
    val uniqueLivePlaceIds = places.groupingBy(PlaceEntry::id).eachCount()
        .filterValues { it == 1 }.keys
    val successfulLinks = (visitLinks as? PlaceVisitLoadResult.Success)?.links
    val historyAvailable = successfulLinks != null
    LaunchedEffect(visitLinks) {
        if (visitLinks is PlaceVisitLoadResult.Failure) historyFilter = PlaceHistoryFilter.ALL
    }
    val lastVisitedAtByPlaceId = remember(outings, places, visitLinks, placeVisitStore) {
        if (successfulLinks == null) emptyMap<String, Long>() else outings.mapNotNull { outing ->
            placeVisitStore.effectivePlaceId(successfulLinks, outing.id, outing.updatedAt)
                ?.takeIf { it in uniqueLivePlaceIds }
                ?.let { placeId -> placeId to outing.startedAt }
        }.groupBy({ it.first }, { it.second }).mapValues { (_, timestamps) -> timestamps.maxOrNull() ?: 0L }
    }
    val normalizedSearch = searchText.trim().lowercase(Locale.ROOT)
    val visible = places.filter { place ->
        (normalizedSearch.isBlank() || place.name.lowercase(Locale.ROOT).contains(normalizedSearch) ||
            place.description.lowercase(Locale.ROOT).contains(normalizedSearch)) &&
            (selectedCategory == null || place.category == selectedCategory) &&
            (!favoritesOnly || place.isFavorite) &&
            (!coordinatesOnly || (place.latitude != null && place.longitude != null)) &&
            (historyFilter == PlaceHistoryFilter.ALL || !historyAvailable || when (historyFilter) {
                PlaceHistoryFilter.ALL -> true
                PlaceHistoryFilter.VISITED -> place.id in lastVisitedAtByPlaceId
                PlaceHistoryFilter.NEVER_VISITED -> place.id !in lastVisitedAtByPlaceId
            })
    }.let { filtered ->
        when (sortOption) {
            PlaceSortOption.NEWEST -> filtered.sortedWith(compareByDescending<PlaceEntry> { it.createdAt }.thenBy { it.name.lowercase(Locale.ROOT) })
            PlaceSortOption.NAME -> filtered.sortedBy { it.name.lowercase(Locale.ROOT) }
            PlaceSortOption.LAST_VISITED -> filtered.sortedWith(
                compareByDescending<PlaceEntry> { lastVisitedAtByPlaceId[it.id] ?: Long.MIN_VALUE }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
        }
    }
    val quickFavorites = places.filter(PlaceEntry::isFavorite).sortedByDescending(PlaceEntry::createdAt).take(3)
    val quickRecent = lastVisitedAtByPlaceId.entries.sortedByDescending { it.value }.take(3)
        .mapNotNull { (id, _) -> places.singleOrNull { it.id == id } }
    val pointsForMap = places.mapNotNull { place ->
        val lat = place.latitude
        val lon = place.longitude
        if (lat != null && lon != null && CoordinateValidator.isValid(lat, lon) && place.id in uniqueLivePlaceIds) {
            MapPlacePoint(place.id, place.name, PlaceCoordinates(lat, lon), place.category, place.isFavorite)
        } else null
    }
    var measurement by remember { mutableStateOf(MapMeasureDraft()) }
    val measurePoints = measurement.points
    val mapRequest = MapViewRequest(
        externalZoomControls = true,
        points = pointsForMap.filter { showPlaceLayer },
        selectedPlaceId = selectedPlace?.id?.takeIf { showPlaceLayer && it in uniqueLivePlaceIds },
        initialCenter = pointsForMap.firstOrNull { it.placeId == selectedPlace?.id && it.placeId in uniqueLivePlaceIds }?.coordinates,
        userPosition = mapUserPosition.takeIf { showUserLayer },
        viewport = mapViewport,
        cameraCommand = mapCameraCommand,
        historicalDogs = visibleDogPositions.mapIndexed { i, dog -> MapHistoricalDogPoint(dog.dog.id,i+1,PlaceCoordinates(dog.point.latitude,dog.point.longitude)) },
        liveDogs = visibleLiveDogs,
        dogTrails = visibleDogTrails,
        measureActive = measurement.active,
        measurePoints = measurePoints,
    )

    val showStarterOverview = !isLoadingPlaces && loadResult is PlaceLoadResult.Success && viewportReady &&
        blockedSourceReason == null && !hasSelectedOffline && !allowOnlineMap &&
        mapProvider.availability is MapBasemapAvailability.Unavailable
    val starterDisplayed = showMapOverview && showStarterOverview
    val bundledPresentation = remember(homeRegionId, foundBundledPlace, starterDisplayed) {
        BundledPilotPresentation()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = DikoraTokens.pageGutter, vertical = DikoraTokens.spaceSmall),
        verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)
    ) {
        item {
            Surface(color = DikoraPalette.ForestGreen, shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        showMapCatalog = true
                        touchDiagnostics?.onOtherClick?.invoke("catalog")
                    }) { Icon(painterResource(R.drawable.dv_action_layers), contentDescription = "Карты и офлайн", tint = Color.White) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        DikoraNatureMark(Modifier.size(width = 94.dp, height = 30.dp), Color.White)
                        Text("DALVETER", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    IconButton(
                        onClick = {
                            val before = showPlaceSearch
                            showPlaceSearch = true
                            touchDiagnostics?.onSearchClick?.invoke(before, showPlaceSearch)
                        },
                        modifier = touchDiagnostics?.searchModifier ?: Modifier,
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "Поиск населённого пункта", tint = Color.White)
                    }
                    IconButton(onClick = {
                        showLayerControls = true
                        touchDiagnostics?.onOtherClick?.invoke("layers")
                    }) { Icon(Icons.Rounded.Place, contentDescription = "Слои карты", tint = Color.White) }
                }
            }
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
                    FilterChip(selected = showMapOverview, onClick = { showMapOverview = true }, label = { Text("Карта") })
                    TextButton(onClick = { showRoutes = true }, enabled = loadResult is PlaceLoadResult.Success) { Text("Маршруты") }
                    TextButton(onClick = { showConnectDevices = true }) { Text("Устройства") }
                    FilterChip(selected = !showMapOverview, onClick = { showMapOverview = false }, label = { Text("Сохранённое") })
                }
            }
        }

        if (showPlaceSearch) item(key = "bundled-place-search") {
            BundledPlaceSearchPanel(
                onDismiss = { showPlaceSearch = false },
                onSelect = { hit ->
                    showPlaceSearch = false
                    showMapOverview = true
                    foundBundledPlace = hit
                    if (viewportReady && mapProvider.availability is MapBasemapAvailability.Available) {
                        centerMapAt(hit.coordinates, 12)
                    }
                },
            )
        }

        if (showMapOverview) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                    val selectedMapPlace = selectedPlace
                    val viewportHeight = (LocalConfiguration.current.screenHeightDp.dp - 220.dp).coerceIn(240.dp, 640.dp)
                    if (showStarterOverview) {
                        BundledChukotkaDetail(homeRegionId, foundBundledPlace, hasSelectedOffline, bundledPresentation) {
                            StarterBasemapOverview(
                                foundPlace = foundBundledPlace,
                                gpsBusy = mapGpsBusy,
                                onRequestCoordinates = ::requestOrCenterMapGps,
                                onEnableOnline = { setOnlineMapEnabled(true) },
                                onOpenOfflineMaps = { showMapCatalog = true },
                            )
                        }
                    } else {
                        val availability = mapProvider.availability
                        // Camera restore can finish without a saved position. Content entry is not a frame-drawn signal.
                        val showSurface = !isLoadingPlaces && loadResult is PlaceLoadResult.Success &&
                            viewportReady && availability is MapBasemapAvailability.Available
                        MapViewportPanel(
                            showSurface = showSurface, viewportHeight = viewportHeight, viewport = mapViewport,
                            gpsBusy = mapGpsBusy, onGps = ::requestOrCenterMapGps,
                            onLayers = { showLayerControls = true },
                            onZoom = { delta -> mapViewport?.let { centerMapAt(it.center, it.zoom + delta) } },
                            onResetNorth = {
                                mapViewport?.let { current ->
                                    mapCameraCommandId++
                                    mapCameraCommand = MapCameraCommand(mapCameraCommandId, current.copy(rotationDegrees = 0f))
                                }
                            },
                            measureActive = measurement.active,
                            measureSummary = when {
                                measurePoints.size < 2 -> "Измерение: коснитесь карты, чтобы добавить точки"
                                measurement.closed && measurePoints.size >= 3 -> {
                                    val area = OfflineGeodesy.polygonAreaMeters2(measurePoints)
                                    val perimeter = OfflineGeodesy.closedPerimeterMeters(measurePoints)
                                    "Контур: ${measurePoints.size} точек · площадь " +
                                        (area?.let { formatArea(it) } ?: "—") +
                                        " · периметр " + (perimeter?.let { formatMapDistance(it) } ?: "—")
                                }
                                else -> {
                                    val total = OfflineGeodesy.waypointDistance(measurePoints)
                                    val lastSegment = if (measurePoints.size >= 2) {
                                        OfflineGeodesy.leg(
                                            measurePoints[measurePoints.size - 2],
                                            measurePoints[measurePoints.size - 1],
                                        )?.meters
                                    } else null
                                    "Измерение: ${measurePoints.size} точек · " +
                                        (total?.let { formatMapDistance(it) } ?: "—") +
                                        (lastSegment?.let { " · последний ${formatMapDistance(it)}" } ?: "")
                                }
                            },
                            measureCanCopy = measurement.canCopy,
                            onMeasureToggle = { measurement = measurement.toggle() },
                            onMeasureClear = { measurement = measurement.clear() },
                            onMeasureUndo = { measurement = measurement.undo() },
                            measureCanClose = measurement.canClose,
                            measureClosed = measurement.closed,
                            onMeasureClose = { measurement = measurement.close() },
                            onMeasurePinGps = { mapUserPosition?.let { measurement = measurement.pin(it.coordinates) } },
                            measureGpsReady = mapUserPosition != null,
                        ) {
                            when {
                                isLoadingPlaces || loadResult == null -> DikoraLoadingState(label = "Подготавливаем сохранённые точки")
                                loadResult is PlaceLoadResult.Failure -> ErrorCard((loadResult as PlaceLoadResult.Failure).message) { reload() }
                                !viewportReady -> DikoraLoadingState(label = "Восстанавливаем положение карты")
                                availability is MapBasemapAvailability.Unavailable -> MapUnavailableCard(
                                    pointsForMap.size, selectedMapPlace?.name, availability.explanation,
                                    onRetrySource = if (canRetryMapSource) ::retryMapSource else null,
                                )
                                else -> androidx.compose.runtime.key(viewportKey) {
                                    mapProvider.Content(
                                        request = mapRequest,
                                        modifier = Modifier.fillMaxSize(),
                                        onPlaceSelected = { placeId ->
                                            val place = places.singleOrNull { it.id == placeId }
                                            if (place != null && place.id in uniqueLivePlaceIds) {
                                                selectedPlaceId = place.id
                                                showPlaceDetail = false
                                                val lat = place.latitude
                                                val lon = place.longitude
                                                if (lat != null && lon != null) centerMapAt(PlaceCoordinates(lat, lon))
                                            }
                                        },
                                        onViewportChanged = { mapViewport = it },
                                        onRendererError = { mapRendererMessage = it.takeIf(String::isNotBlank) },
                                        onMeasureTap = { coordinate ->
                                            if (CoordinateValidator.isValid(coordinate.latitude, coordinate.longitude)) {
                                                measurement = measurement.add(coordinate)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (showDogHistoryLayer) {
                        Text("Собаки · Т — свежая GPS, П — последняя, И — история.",style=MaterialTheme.typography.titleSmall)
                        if (!dogHistoryOffline) Text("Слой доступен только на локальной офлайн-карте.",style=MaterialTheme.typography.bodySmall)
                        dogHistoryMessage?.let { Text(it,style=MaterialTheme.typography.bodySmall) }
                        visibleLiveDogs.forEach { dog ->
                            val outside=mapCatalog.activeMap?.coverage?.let { !it.contains(dog.coordinates.latitude,dog.coordinates.longitude) }==true
                            OutlinedButton(onClick={centerMapAt(dog.coordinates)},modifier=Modifier.fillMaxWidth(),enabled=!outside) { Text("${if(dog.fresh) "Т" else "П"}${dog.number} · ${if(dog.fresh) "Свежая позиция" else "Последняя позиция"}${if(outside) " · вне покрытия" else ""}",color=androidx.compose.ui.graphics.Color(dogTrailColor(dog.number))) }
                        }
                        visibleDogPositions.forEachIndexed { index, dog ->
                            val outside = mapCatalog.activeMap?.coverage?.let { !it.contains(dog.point.latitude,dog.point.longitude) } == true
                            OutlinedButton(onClick={centerMapAt(PlaceCoordinates(dog.point.latitude,dog.point.longitude))},modifier=Modifier.fillMaxWidth(),enabled=!outside) {
                                Text("И${index+1} · ${dog.dog.name} · ${dog.point.time ?: "время неизвестно"}${if(outside) " · вне покрытия" else ""}")
                            }
                        }
                    }
                    mapCatalog.activeMap?.let { active -> Text("Активная карта: ${active.displayName}", style = MaterialTheme.typography.labelMedium) }
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Рядом с вами", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(if (mapUserPosition == null) "Для расчёта расстояний нужна GPS-позиция." else "Расстояния по прямой от последней GPS-позиции.", style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = {
                                nearbyOrigin = mapUserPosition?.coordinates
                                nearbyOriginLabel = "Последний GPS-фикс"
                            }, enabled = mapUserPosition != null && loadResult is PlaceLoadResult.Success) { Text("Ближайшие сохранённые места") }
                            OutlinedButton(onClick = { showMapOverview = false }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Search, null); Spacer(Modifier.width(6.dp)); Text("Поиск по сохранённым местам") }
                        }
                    }
                    selectedMapPlace?.let { place ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = DikoraTokens.cardRadiusLarge,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        place.photoFileNames.firstOrNull()?.let { photo ->
                                            PlacePhoto(repository.photoFile(photo), Modifier.size(56.dp))
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(place.name.ifBlank { "Место без названия" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${place.category.label}${if (place.isFavorite) " · ★ Избранное" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = ::closePlaceDetail) {
                                            Icon(painterResource(R.drawable.dv_action_close), contentDescription = "Закрыть карточку места")
                                        }
                                    }
                                    if (place.description.isNotBlank()) Text(place.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    val latitude = place.latitude
                                    val longitude = place.longitude
                                    if (latitude != null && longitude != null) {
                                        Text("${"%.5f".format(Locale.ROOT, latitude)}, ${"%.5f".format(Locale.ROOT, longitude)} · посещения: ${if (place.id in lastVisitedAtByPlaceId) formatPlaceDate(lastVisitedAtByPlaceId[place.id]!!) else "нет связанных записей"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        val user = mapUserPosition
                                        if (user != null) {
                                            ru.dikora.app.data.map.OfflineGeodesy.leg(user.coordinates, PlaceCoordinates(latitude, longitude))?.let { leg ->
                                                val direction = leg.bearingDegrees?.let { degrees ->
                                                    " · ${ru.dikora.app.data.map.OfflineGeodesy.cardinalDirection(degrees)} ${"%.0f".format(Locale.ROOT, degrees)}°"
                                                }.orEmpty()
                                                Text("${PlaceOverlayProvider.formatDistance(leg.meters)} по прямой$direction · не маршрут", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        androidx.compose.material3.OutlinedButton(
                                            onClick = { showPlaceDetail = true },
                                            modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)
                                        ) { Text("Карточка") }
                                        if (latitude != null && longitude != null) {
                                            androidx.compose.material3.OutlinedButton(
                                                onClick = { centerMapAt(PlaceCoordinates(latitude, longitude), 16) },
                                                modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)
                                            ) { Text("В центр") }
                                        }
                                        androidx.compose.material3.OutlinedButton(
                                            onClick = {
                                                selectedPlaceId = null
                                                editingPlace = place
                                                editingInitialCoordinates = null
                                                showEditor = true
                                            },
                                            modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)
                                        ) { Text("Изменить") }
                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    repository.setFavorite(place.id, !place.isFavorite)
                                                        .onSuccess { reload() }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                if (place.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = if (place.isFavorite) "Убрать из избранного" else "В избранное",
                                                tint = if (place.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        androidx.compose.material3.OutlinedButton(
                                            onClick = { showPlaceDetail = true },
                                            modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)
                                        ) { Text("История") }
                                    }
                                }
                            }
                        }
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = { showMapCatalog = true }) { Text("Карты · ${mapCatalog.entries.size}") }
                        TextButton(onClick = {
                            val center = mapViewport?.center ?: selectedMapPlace?.let { place ->
                                if (place.latitude != null && place.longitude != null) PlaceCoordinates(place.latitude, place.longitude) else null
                            }
                            if (center != null) {
                                val current = mapViewport ?: MapViewport(center, 14)
                                mapCameraCommandId++
                                mapCameraCommand = MapCameraCommand(mapCameraCommandId, current.copy(center = center, rotationDegrees = current.rotationDegrees + 45f))
                            }
                        }, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget), enabled = mapCatalog.activeMap != null) { Text("Поворот") }
                        androidx.compose.material3.OutlinedButton(
                            onClick = {
                                editingPlace = null
                                editingInitialCoordinates = mapUserPosition?.coordinates
                                showEditor = true
                            },
                            enabled = !mapGpsBusy && mapUserPosition != null && loadResult is PlaceLoadResult.Success,
                            modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)
                        ) { Text("Сохранить GPS") }
                    }
                    Text(
                        when {
                            mapGpsMessage != null -> mapGpsMessage.orEmpty()
                            mapUserPosition != null -> "Текущая GPS-позиция · ±${mapUserPosition!!.accuracyMeters.toInt()} м · ${pointsForMap.size} сохранённых точек"
                            else -> "${pointsForMap.size} мест с координатами · нет фонового отслеживания"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (mapGpsMessage != null && mapUserPosition == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    (mapProvider.availability as? MapBasemapAvailability.Available)?.let { available ->
                        Text(mapSourceSummary(available), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (!showStarterOverview) {
                        TextButton(onClick = { setOnlineMapEnabled(!allowOnlineMap) }) {
                            Text(if (allowOnlineMap) "Отключить онлайн-карту" else "Включить онлайн-карту")
                        }
                        if (!allowOnlineMap) MapOnlinePrivacyNotice()
                    }
                    if (!showStarterOverview && mapProvider.availability is MapBasemapAvailability.Unavailable) {
                        Text("Подложка пока недоступна. GPS и сохранённые места работают без неё.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    mapRendererMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    viewportSaveWarning?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    mapImportMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    OutlinedButton(onClick = {
                        nearbyOrigin = mapViewport?.center
                        nearbyOriginLabel = "Центр карты"
                    }, enabled = mapViewport != null && loadResult is PlaceLoadResult.Success, modifier = Modifier.fillMaxWidth()) { Text("Ближайшие места к центру карты") }
                    mapUserPosition?.let { position ->
                        OutlinedButton(onClick = {
                            nearbyOrigin = position.coordinates
                            nearbyOriginLabel = "Последний GPS-фикс · " + SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(position.capturedAtEpochMillis))
                        }, enabled = loadResult is PlaceLoadResult.Success, modifier = Modifier.fillMaxWidth()) { Text("Ближайшие места к GPS-позиции") }
                    }
                    if (mapUserPosition != null) {
                        TextButton(onClick = {
                            val position = mapUserPosition ?: return@TextButton
                            editingPlace = null
                            editingInitialCoordinates = position.coordinates
                            showEditor = true
                        }, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)) { Text("Сохранить текущую позицию как место…") }
                    }
                }
            }
        } else {
            item {
                DikoraSearchField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    label = "Поиск по названию и описанию"
                )
                Spacer(Modifier.height(4.dp))
                Text("Места по категориям", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("Все · ${places.size}") })
                    PlaceCategory.entries.forEach { category ->
                        val count = places.count { it.category == category }
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = if (selectedCategory == category) null else category },
                            label = { Text("${category.label} · $count") }
                        )
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        label = { Text("Избранное") },
                        leadingIcon = { Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(17.dp)) }
                    )
                    FilterChip(
                        selected = coordinatesOnly,
                        onClick = { coordinatesOnly = !coordinatesOnly },
                        label = { Text("Есть координаты") },
                        leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(17.dp)) }
                    )
                    PlaceHistoryFilter.entries.forEach { option ->
                        FilterChip(
                            selected = historyFilter == option,
                            enabled = historyAvailable,
                            onClick = { historyFilter = option },
                            label = { Text(option.label) }
                        )
                    }
                }
                if (visitLinks is PlaceVisitLoadResult.Failure) {
                    Text("История посещений недоступна: ${(visitLinks as PlaceVisitLoadResult.Failure).message}. Фильтр по истории отключён.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        androidx.compose.material3.OutlinedButton(onClick = { showSortMenu = true }, shape = DikoraTokens.controlRadius) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("  ${sortOption.label}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        androidx.compose.material3.DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            PlaceSortOption.entries.forEach { option ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = { sortOption = option; showSortMenu = false }
                                )
                            }
                        }
                    }
                    FilterChip(selected = !compactCards, onClick = { compactCards = false }, label = { Text("Карточки") })
                    FilterChip(selected = compactCards, onClick = { compactCards = true }, label = { Text("Компактно") })
                }
                Button(
                    onClick = { editingPlace = null; showEditor = true },
                    enabled = loadResult is PlaceLoadResult.Success && !isLoadingPlaces,
                    modifier = Modifier.fillMaxWidth().height(DikoraTokens.controlHeight),
                    shape = DikoraTokens.controlRadius
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Добавить место", fontWeight = FontWeight.SemiBold)
                }
                (visitLinks as? PlaceVisitLoadResult.Failure)?.let { failure ->
                    Text("История посещений временно недоступна: ${failure.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (quickFavorites.isNotEmpty()) {
                    Text("ИЗБРАННОЕ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        quickFavorites.forEach { place ->
                            PlaceQuickChip(place, "Избранное") {
                                scope.launch {
                                    visitLinks = withContext(Dispatchers.IO) { placeVisitStore.load() }
                                    selectedPlaceId = place.id
                                    showPlaceDetail = true
                                }
                            }
                        }
                    }
                }
                if (quickRecent.isNotEmpty()) {
                    Text("НЕДАВНО ПОСЕЩАЛИСЬ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        quickRecent.forEach { place ->
                            PlaceQuickChip(place, "${formatPlaceDate(lastVisitedAtByPlaceId[place.id] ?: place.createdAt)}") {
                                scope.launch {
                                    visitLinks = withContext(Dispatchers.IO) { placeVisitStore.load() }
                                    selectedPlaceId = place.id
                                    showPlaceDetail = true
                                }
                            }
                        }
                    }
                }
                Text("МЕСТА · ${visible.size} из ${places.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            when (val result = loadResult) {
                null -> item { DikoraLoadingState(label = "Загружаем места") }
                is PlaceLoadResult.Failure -> item { ErrorCard(result.message) { reload() } }
                is PlaceLoadResult.Success -> when {
                    places.isEmpty() -> item { EmptyPlacesState { editingPlace = null; showEditor = true } }
                    visible.isEmpty() -> item {
                        Text("По этим условиям места не найдены.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> itemsIndexed(visible, key = { index, place -> "${place.id}-$index" }) { _, place ->
                        PlaceCard(
                            place = place,
                            photoFile = place.photoFileNames.firstOrNull()?.let(repository::photoFile),
                            repository = repository,
                            compact = compactCards,
                            lastVisitedAt = lastVisitedAtByPlaceId[place.id],
                            onOpen = {
                                scope.launch {
                                    visitLinks = withContext(Dispatchers.IO) { placeVisitStore.load() }
                                    selectedPlaceId = place.id
                                    showPlaceDetail = true
                                }
                            },
                            onFavorite = {
                                scope.launch {
                                    repository.setFavorite(place.id, !place.isFavorite)
                                        .onSuccess { reload() }
                                        .onFailure { message = it.message ?: "Не удалось изменить избранное." }
                                }
                            }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(DikoraTokens.pageGutter)) }
    }

    if (showConnectDevices) ConnectDevicesDialog(mapProvider, mapUserPosition, onRefreshGps = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) requestMapGps()
        else mapGpsPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
    }, gpsBusy = mapGpsBusy, gpsMessage = mapGpsMessage) { showConnectDevices = false }
    if (showRoutes) RouteStudioDialog((loadResult as? PlaceLoadResult.Success)?.places.orEmpty()) { showRoutes = false }
    if (showEditor) {
        PlaceEditorDialog(
            repository = repository,
            initial = editingPlace,
            initialCoordinates = editingInitialCoordinates,
            onDismiss = { showEditor = false; editingInitialCoordinates = null },
            onSaved = { outcome ->
                showEditor = false
                editingInitialCoordinates = null
                reload()
                selectedPlaceId = outcome.place.id
                showPlaceDetail = true
                if (outcome.photosLeftBehind > 0) {
                    message = "Место сохранено, но ${outcome.photosLeftBehind} старых фото не удалось удалить. Они остались в закрытом хранилище приложения."
                }
            }
        )
    }
    nearbyOrigin?.let { origin ->
        NearbySavedPlacesDialog(origin, nearbyOriginLabel, places, onDismiss = { nearbyOrigin = null }) { place ->
            nearbyOrigin = null
            selectedPlaceId = place.id
            showPlaceDetail = true
            scope.launch { visitLinks = withContext(Dispatchers.IO) { placeVisitStore.load() } }
        }
    }
    if (showLayerControls) {
        AlertDialog(
            onDismissRequest = { showLayerControls = false },
            title = { Text("Доступные слои") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Слои мест и GPS используют локальные данные. Подложка зависит от выбранной карты и разрешения на онлайн-карту.", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { showPlaceLayer = !showPlaceLayer }, modifier = Modifier.fillMaxWidth()) { Text("${if (showPlaceLayer) "☑" else "☐"} Сохранённые места (${pointsForMap.size})") }
                    TextButton(onClick = { showUserLayer = !showUserLayer }, modifier = Modifier.fillMaxWidth(), enabled = mapUserPosition != null) { Text("${if (showUserLayer) "☑" else "☐"} Текущая GPS-позиция${if (mapUserPosition == null) " · запросите GPS" else ""}") }
                    TextButton(onClick = { showDogHistoryLayer = !showDogHistoryLayer }, modifier = Modifier.fillMaxWidth()) { Text("${if (showDogHistoryLayer) "☑" else "☐"} Собаки · GPS и история (только офлайн)") }
                    val pilotSource = if (starterDisplayed) bundledPresentation.currentSource else null
                    val configuredSource = mapSourceSummary(mapProvider.availability)
                    Text("Источник: ${pilotSource ?: configuredSource}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (pilotSource != null) {
                        Text("Настроенная подложка: $configuredSource", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Онлайн-запросы: ${if (allowOnlineMap) "разрешены при отсутствии выбранной офлайн-карты" else "отключены"}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showLayerControls = false }) { Text("Готово") } }
        )
    }
    var rasterUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val rasterPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            showMapCatalog = false
            rasterUri = uri
        }
    }
    rasterUri?.let { uri ->
        ru.dikora.app.ui.map.MbTilesViewer(uri, mapRequest, { rasterUri = null }) { id ->
            if (id in uniqueLivePlaceIds) {
                selectedPlaceId = id
                showPlaceDetail = true
                rasterUri = null
            }
        }
    }
    if (showMapCatalog) {
        AlertDialog(
            onDismissRequest = { showMapCatalog = false },
            title = { Text("Локальный каталог карт") },
            text = {
                Column(Modifier.heightIn(max = dialogContentMaxHeight(520.dp)).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { rasterPicker.launch(arrayOf("*/*")) }, enabled = !importingMap) {
                        Text("Открыть MBTiles офлайн")
                    }
                    Text("Временный просмотр до 1 ГиБ · PNG, JPEG или WebP 256 × 256. Исходный файл останется на месте.", style = MaterialTheme.typography.bodySmall)
                    Text("${mapCatalog.entries.size} файлов · ${formatMapBytes(mapCatalog.totalBytes)}. Только Mapsforge .map; источник и права могут быть неизвестны.", style = MaterialTheme.typography.bodySmall)
                    TextButton(enabled = !importingMap, onClick = {
                        scope.launch {
                            importingMap = true
                            try { refreshMapCatalog() }
                            catch (cancelled: CancellationException) { throw cancelled }
                            catch (failure: Exception) { mapImportMessage = failure.message ?: "Не удалось обновить каталог." }
                            finally { importingMap = false }
                        }
                    }) { Text("Обновить каталог") }
                    if (mapCatalog.requestedActiveMapId != null) {
                        TextButton(enabled = !importingMap, onClick = {
                            scope.launch {
                                importingMap = true
                                try {
                                    offlineMapCatalog.deactivate().getOrThrow()
                                    refreshMapCatalog()
                                    mapImportMessage = "Выбор офлайн-карты снят. Файл сохранён."
                                } catch (cancelled: CancellationException) { throw cancelled }
                                catch (failure: Exception) { mapImportMessage = failure.message ?: "Не удалось снять выбор карты." }
                                finally { importingMap = false }
                            }
                        }) { Text("Снять выбор офлайн-карты (без удаления)") }
                    }
                    OutlinedButton(enabled = !importingMap, onClick = {
                        scope.launch {
                            importingMap = true
                            recoveryScan = null
                            recoveryMessage = null
                            try {
                                recoveryScan = offlineMapCatalog.scanRecoveryCandidates()
                            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                            catch (failure: Exception) { recoveryMessage = failure.message ?: "Поиск не завершён." }
                            finally { importingMap = false }
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Найти карты вне каталога") }
                    recoveryMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    recoveryScan?.let { scan ->
                        Text("Файлы могли остаться после прерванного импорта или удаления. Восстанавливайте только нужные карты. Автоматического удаления и активации нет.", style = MaterialTheme.typography.bodySmall)
                        if (scan.candidates.isEmpty()) Text("Подходящие файлы не найдены.", style = MaterialTheme.typography.bodySmall)
                        if (scan.limited) Text("Показана часть файлов. После восстановления повторите поиск.", style = MaterialTheme.typography.bodySmall)
                        scan.candidates.forEach { candidate ->
                            Text("${candidate.id.take(8)}.map · ${formatMapBytes(candidate.byteCount)}", style = MaterialTheme.typography.bodySmall)
                            TextButton(enabled = !importingMap, onClick = {
                                scope.launch {
                                    importingMap = true
                                    try {
                                        offlineMapCatalog.recoverCandidate(candidate)
                                        refreshMapCatalog()
                                        recoveryScan = offlineMapCatalog.scanRecoveryCandidates()
                                        recoveryMessage = "Запись восстановлена. Перед использованием проверьте карту."
                                    } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                                    catch (failure: Exception) { recoveryMessage = failure.message ?: "Восстановление не подтверждено." }
                                    finally { importingMap = false }
                                }
                            }) { Text("Вернуть в каталог") }
                        }
                    }
                    mapCatalog.entries.forEach { entry ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(entry.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${formatMapBytes(entry.byteCount)} · ${mapStateLabel(entry.state)}${if (mapCatalog.activeMapId == entry.id) " · АКТИВНА" else if (mapCatalog.requestedActiveMapId == entry.id) " · ВЫБРАНА, НЕДОСТУПНА" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text("Дата импорта: ${SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(entry.importedAtEpochMillis))}", style = MaterialTheme.typography.bodySmall)
                                entry.formatVersion?.let { Text("Формат: Mapsforge binary v$it (поддерживается движком)", style = MaterialTheme.typography.bodySmall) }
                                entry.coverage?.let { bounds -> Text("Покрытие: ${"%.3f".format(Locale.ROOT, bounds.minLatitude)}, ${"%.3f".format(Locale.ROOT, bounds.minLongitude)} — ${"%.3f".format(Locale.ROOT, bounds.maxLatitude)}, ${"%.3f".format(Locale.ROOT, bounds.maxLongitude)}", style = MaterialTheme.typography.bodySmall) }
                                Text("SHA-256: ${entry.sha256}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Источник/атрибуция: ${entry.attribution ?: entry.sourceComment ?: "не указаны"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                entry.stateMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        enabled = !importingMap && entry.state != OfflineMapState.VERIFYING,
                                        onClick = {
                                            mapPendingVerification = entry
                                            scope.launch {
                                                importingMap = true
                                                mapCatalog = mapCatalog.copy(entries = mapCatalog.entries.map { if (it.id == entry.id) it.copy(state = OfflineMapState.VERIFYING, stateMessage = "Проверяем движком Mapsforge…") else it })
                                                try {
                                                    when (val result = offlineMapCatalog.verify(entry.id)) {
                                                        is OfflineMapVerificationResult.Opened -> mapImportMessage = "Заголовок Mapsforge прочитан: ${entry.displayName}. Полная целостность всех блоков не гарантируется."
                                                        is OfflineMapVerificationResult.Failed -> mapImportMessage = result.reason
                                                    }
                                                    refreshMapCatalog()
                                                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                                    throw cancelled
                                                } catch (failure: Exception) {
                                                    mapImportMessage = failure.message ?: "Проверка файла не завершена."
                                                } finally {
                                                    mapPendingVerification = null
                                                    importingMap = false
                                                }
                                            }
                                        }
                                    ) { Text(if (entry.state == OfflineMapState.VERIFYING) "Проверка…" else "Проверить") }
                                    TextButton(
                                        enabled = !importingMap && (entry.state == OfflineMapState.RENDERER_OPENED || entry.state == OfflineMapState.RENDER_VERIFIED) && mapCatalog.activeMapId != entry.id,
                                        onClick = { mapPendingActivation = entry }
                                    ) { Text(if (mapCatalog.activeMapId == entry.id) "Используется" else "Выбрать") }
                                    IconButton(onClick = { mapPendingDeletion = entry }, enabled = !importingMap) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Удалить только этот файл карты")
                                    }
                                }
                            }
                        }
                    }
                    if (mapCatalog.entries.isEmpty()) Text("Каталог пуст. Импортируйте файл через SAF.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (importingMap) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Импортируем…", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = { mapFilePicker.launch(arrayOf("*/*")) }, enabled = !importingMap) { Text("Импорт .map") }
                }
            },
            dismissButton = { TextButton(onClick = { showMapCatalog = false }) { Text("Готово") } }
        )
    }
    mapPendingActivation?.let { entry ->
        AlertDialog(
            onDismissRequest = { mapPendingActivation = null },
            title = { Text("Переключить офлайн-карту?") },
            text = { Text("Будет активирован файл ${entry.displayName}. Предыдущая карта перестанет использоваться; места и их координаты не изменятся.") },
            confirmButton = {
                TextButton(onClick = {
                    mapPendingActivation = null
                    scope.launch {
                        importingMap = true
                        try {
                            offlineMapCatalog.activate(entry.id)
                                .onSuccess { refreshMapCatalog(); mapImportMessage = "Активна карта ${entry.displayName}." }
                                .onFailure { mapImportMessage = it.message ?: "Не удалось активировать карту." }
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            mapImportMessage = failure.message ?: "Не удалось активировать карту."
                        } finally {
                            importingMap = false
                        }
                    }
                }) { Text("Переключить") }
            },
            dismissButton = { TextButton(onClick = { mapPendingActivation = null }) { Text("Отмена") } }
        )
    }
    mapPendingDeletion?.let { entry ->
        AlertDialog(
            onDismissRequest = { mapPendingDeletion = null },
            title = { Text("Удалить импортированный файл?") },
            text = { Text(if (mapCatalog.activeMapId == entry.id) "Активная карта будет отключена. Будет удалён только этот app-private файл; места, фотографии, JOURNAL, GEAR и PLANNER не затрагиваются." else "Будет удалён только этот app-private файл. Места, фотографии и записи других разделов не затрагиваются.") },
            confirmButton = {
                TextButton(onClick = {
                    mapPendingDeletion = null
                    scope.launch {
                        importingMap = true
                        try {
                            if (mapCatalog.activeMapId == entry.id) {
                                offlineMapCatalog.deactivate().getOrThrow()
                                refreshMapCatalog()
                                androidx.compose.runtime.withFrameNanos { }
                            }
                            offlineMapCatalog.remove(entry.id).getOrThrow()
                            refreshMapCatalog()
                            mapImportMessage = "Файл удалён из локального каталога."
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            mapImportMessage = failure.message ?: "Не удалось удалить карту."
                            try { refreshMapCatalog() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { /* Preserve the last snapshot, keep network blocked. */ }
                        } finally {
                            importingMap = false
                        }
                    }
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { mapPendingDeletion = null }) { Text("Отмена") } }
        )
    }
    if (showPlaceDetail) selectedPlace?.let { place ->
        DikoraBottomSheet(
            visible = true,
            onDismissRequest = ::closePlaceDetail,
            title = place.name,
            initiallyExpanded = true,
            toggleContentDescription = "Развернуть или свернуть карточку места",
        ) {
        PlaceDetailSheetContent(
            place = place,
            repository = repository,
            visitLinks = visitLinks,
            placeVisitStore = placeVisitStore,
            outings = outings,
            livePlaceIds = uniqueLivePlaceIds,
            onOpenOuting = onOpenOuting,
            onCreateOutingAtPlace = { onCreateOutingAtPlace(place.id) },
            onOpenWeather = { onOpenWeather(place.id) },
            onOpenFieldMode = { outingId -> onOpenFieldMode(place.id, outingId) },
            onFavorite = {
                val currentFavorite = places.singleOrNull { it.id == place.id }?.isFavorite ?: place.isFavorite
                scope.launch {
                    repository.setFavorite(place.id, !currentFavorite)
                        .onSuccess { reload() }
                        .onFailure { message = it.message ?: "Не удалось изменить избранное." }
                }
            },
            onDismiss = ::closePlaceDetail,
            onEdit = { latest ->
                showPlaceDetail = false
                selectedPlaceId = null
                editingPlace = latest
                editingInitialCoordinates = null
                showEditor = true
            },
            onDeleted = { outcome ->
                showPlaceDetail = false
                selectedPlaceId = null
                reload()
                if (outcome.photosLeftBehind > 0) {
                    message = "Место удалено, но ${outcome.photosLeftBehind} фото не удалось удалить. Файлы остались в закрытом хранилище приложения."
                }
            },
            onFailure = { message = it }
        )
        }
    }
    message?.let { text ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("Сообщение MAP") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("Понятно") } }
        )
    }
}

private suspend fun loadPlacesOnIo(repository: PlaceRepository): PlaceLoadResult = withContext(Dispatchers.IO) {
    try {
        repository.loadPlaces()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        PlaceLoadResult.Failure(error.message ?: "Не удалось прочитать сохранённые места.")
    }
}

private fun formatArea(squareMeters: Double): String = when {
    squareMeters >= 1_000_000.0 -> String.format(java.util.Locale.US, "%.2f км²", squareMeters / 1_000_000.0)
    else -> String.format(java.util.Locale.US, "%.0f м²", squareMeters)
}

private fun formatMapDistance(meters: Double): String =
    if (meters < 1000.0) "%.0f м".format(Locale.ROOT, meters)
    else "%.2f км".format(Locale.ROOT, meters / 1000.0)

@Composable
private fun PlaceQuickChip(place: PlaceEntry, hint: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.width(176.dp).clickable(onClick = onClick),
        shape = DikoraTokens.controlRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(11.dp)) {
            Text(place.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PlaceCard(
    place: PlaceEntry,
    photoFile: java.io.File?,
    repository: PlaceRepository,
    compact: Boolean,
    lastVisitedAt: Long?,
    onOpen: () -> Unit,
    onFavorite: () -> Unit
) {
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column {
            if (!compact) {
                PlacePhoto(photoFile, Modifier.fillMaxWidth().height(196.dp).clickable(onClick = onOpen))
                Row(Modifier.fillMaxWidth().padding(start = 15.dp, end = 8.dp, top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable(onClick = onOpen)) {
                        Text(place.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(place.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    FavoritePlaceButton(place, onFavorite)
                }
                Column(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 15.dp, vertical = 5.dp)) {
                    Text(place.description.ifBlank { "Описание пока не добавлено." }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    PlaceMetadata(place, lastVisitedAt)
                }
            } else {
                Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlacePhoto(photoFile, Modifier.size(width = 70.dp, height = 64.dp))
                    Column(Modifier.padding(start = 10.dp).weight(1f)) {
                        Text(place.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(place.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(place.description.ifBlank { if (place.latitude != null) "Координаты сохранены" else "Без описания" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FavoritePlaceButton(place, onFavorite)
                }
                Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    PlaceMetadata(place, lastVisitedAt)
                }
            }
            LocalExportButton(
                request = ru.dikora.app.data.export.LocalExportRequest("MAP", "PLACE", place.id, "MAP-${place.name}")
            )
        }
    }
}

@Composable
private fun FavoritePlaceButton(place: PlaceEntry, onFavorite: () -> Unit) {
    IconButton(onClick = onFavorite) {
        Icon(
            if (place.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (place.isFavorite) "Убрать из избранного" else "Добавить в избранное",
            tint = if (place.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceMetadata(place: PlaceEntry, lastVisitedAt: Long?) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("Создано ${formatPlaceDate(place.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        lastVisitedAt?.let { Text("Посещено ${formatPlaceDate(it)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
        if (place.latitude != null && place.longitude != null) {
            Icon(Icons.Rounded.LocationOn, contentDescription = "Координаты сохранены", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
internal fun PlacePhoto(file: java.io.File?, modifier: Modifier = Modifier) {
    val preview = localPreviewState(file, 512) { requireNotNull(file) }
    Box(
        modifier.clip(DikoraTokens.controlRadius).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        if (preview is LocalPreview.Ready) {
            Image(preview.bitmap.asImageBitmap(), contentDescription = "Фотография места", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun EmptyPlacesState(onAdd: () -> Unit) {
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            DikoraAssetImage(
                assetPath = "visual/dv_state_empty_waypoints.webp",
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                contentDescription = "Сохранённые места",
                modifier = Modifier.fillMaxWidth().height(110.dp),
                shape = DikoraTokens.cardRadius,
                fallbackIcon = Icons.Rounded.Place
            )
            Spacer(Modifier.height(12.dp))
            Text("Каталог мест пока пуст", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Добавь первое место — название можно дополнить описанием, координатами и фотографиями.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onAdd) { Text("Добавить первое место") }
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    DikoraErrorState(message = message, retryLabel = "Повторить чтение", onRetry = onRetry)
}

@Composable
internal fun MapUnavailableCard(
    pointCount: Int,
    selectedPlaceName: String?,
    explanation: String? = null,
    onRetrySource: (() -> Unit)? = null,
) {
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Text("Настоящая карта пока не подключена", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                explanation ?: "В проекте нет картографического источника. Мы не показываем фиктивную карту и не загружаем публичные тайлы. Сохранённые места и их координаты остаются в личной библиотеке.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                if (pointCount == 0) "Сохранённых мест с координатами: 0" else "Точек с сохранёнными координатами для будущей карты: $pointCount",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            selectedPlaceName?.let { Text("Выбрано место: $it", style = MaterialTheme.typography.bodySmall) }
            onRetrySource?.let { retry -> TextButton(onClick = retry) { Text("Повторить чтение офлайн-карты") } }
            Text("Координаты не отправляются внешним сервисам. Открыть внешнюю карту можно только вручную из карточки места.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlaceDetailSheetContent(
    place: PlaceEntry,
    repository: PlaceRepository,
    visitLinks: PlaceVisitLoadResult?,
    placeVisitStore: PlaceVisitStore,
    outings: List<PlaceVisitHistoryOuting>,
    livePlaceIds: Set<String>,
    onOpenOuting: (String) -> Unit,
    onCreateOutingAtPlace: () -> Unit,
    onOpenWeather: () -> Unit,
    onOpenFieldMode: (String) -> Unit,
    onFavorite: () -> Unit,
    onDismiss: () -> Unit,
    onEdit: (PlaceEntry) -> Unit,
    onDeleted: (PlaceDeleteOutcome) -> Unit,
    onFailure: (String) -> Unit
) {
    var confirmDelete by remember(place.id) { mutableStateOf(false) }
    var coordinateFormat by remember(place.id) { mutableStateOf(CoordinateDisplayFormat.DECIMAL) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val visitHistory = (visitLinks as? PlaceVisitLoadResult.Success)?.let { result ->
        val liveVersions = outings.associate { it.id to it.updatedAt }
        val linkedIds = placeVisitStore.linkedOutingIds(result.links, place.id, livePlaceIds, liveVersions).toSet()
        outings.filter { it.id in linkedIds }.sortedByDescending(PlaceVisitHistoryOuting::startedAt)
    }.orEmpty()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(place.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = onFavorite) {
                Icon(if (place.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (place.isFavorite) "Убрать из избранного" else "Добавить в избранное",
                    tint = if (place.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { onEdit(place) }) { Icon(Icons.Rounded.Edit, contentDescription = "Редактировать место") }
        }
                Text("ОБЗОР", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                place.photoFileNames.firstOrNull()?.let { mainPhoto ->
                    PlacePhoto(repository.photoFile(mainPhoto), Modifier.fillMaxWidth().height(166.dp))
                }
                Text(place.category.label, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Text(place.description.ifBlank { "Описание не добавлено." }, color = if (place.description.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Text(" Создано ${formatPlaceDate(place.createdAt)}", style = MaterialTheme.typography.bodySmall)
                }
                when (val historyResult = visitLinks) {
                    null -> Text("Проверяем дату последнего посещения…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    is PlaceVisitLoadResult.Failure -> Text("Дата посещения недоступна: ${historyResult.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    is PlaceVisitLoadResult.Success -> visitHistory.firstOrNull()?.let { recent ->
                        Text("Последнее посещение · ${formatPlaceDate(recent.startedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    } ?: Text("Посещения ещё не зарегистрированы.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(" Личное · хранится на устройстве", style = MaterialTheme.typography.bodySmall)
                }

                if (place.latitude != null && place.longitude != null) {
                    Spacer(Modifier.height(4.dp))
                    Text("КООРДИНАТЫ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CoordinateDisplayFormat.entries.forEach { format ->
                            FilterChip(selected = coordinateFormat == format, onClick = { coordinateFormat = format }, label = {
                                Text(when (format) {
                                    CoordinateDisplayFormat.DECIMAL -> "DD"
                                    CoordinateDisplayFormat.DEGREES_MINUTES -> "DDM"
                                    CoordinateDisplayFormat.DEGREES_MINUTES_SECONDS -> "DMS"
                                })
                            })
                        }
                    }
                    Text(
                        PlaceCoordinateFormatter.format(place.latitude, place.longitude, coordinateFormat),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text("Широта ${place.latitude} · Долгота ${place.longitude}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString("${place.latitude}, ${place.longitude}"))
                        }) { Icon(painterResource(R.drawable.dv_action_copy), contentDescription = null); Text("Копировать DD") }
                        TextButton(onClick = {
                            val lat = place.latitude
                            val lon = place.longitude
                            val uri = android.net.Uri.parse("geo:$lat,$lon?q=$lat,$lon(${android.net.Uri.encode(place.name)})")
                            val intent = Intent(Intent.ACTION_VIEW, uri)
                            if (intent.resolveActivity(context.packageManager) == null) {
                                onFailure("На устройстве не найдено приложение, которое может открыть координаты.")
                            } else {
                                runCatching { context.startActivity(Intent.createChooser(intent, "Открыть координаты")) }
                                    .onFailure { onFailure("Не удалось открыть внешнее картографическое приложение.") }
                            }
                        }) { Icon(Icons.Rounded.Place, contentDescription = null); Text("Открыть карту") }
                    }
                } else {
                    Text("Координаты не сохранены.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Text("ЗАМЕТКИ И ФОТОГРАФИИ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                if (place.photoFileNames.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        place.photoFileNames.forEach { name ->
                            PlacePhoto(repository.photoFile(name), Modifier.size(width = 150.dp, height = 110.dp))
                        }
                    }
                } else Text("Фотографий нет. Добавь их через редактирование места.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onCreateOutingAtPlace, enabled = place.id in livePlaceIds, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text("  Начать выезд с этим местом")
                }
                TextButton(onClick = onOpenWeather, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Cloud, contentDescription = null)
                    Text("  Погодная история для этого места")
                }
                if (place.id !in livePlaceIds) {
                    Text("Связь с выездом недоступна: ID места неоднозначен.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(5.dp))
                Text("ИСТОРИЯ ПОСЕЩЕНИЙ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                when (val result = visitLinks) {
                    null -> Text("Загружаем историю…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    is PlaceVisitLoadResult.Failure -> Text(
                        "${result.message} История временно недоступна; дневник и места не изменены.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    is PlaceVisitLoadResult.Success -> if (visitHistory.isEmpty()) {
                        Text(
                            "Связанных выездов пока нет.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        visitHistory.forEach { outing ->
                            Card(
                                onClick = { onOpenOuting(outing.id) },
                                modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
                                shape = DikoraTokens.controlRadius,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(formatPlaceDate(outing.startedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    Text(outing.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(outing.kindLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Открыть выезд", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            TextButton(onClick = { onOpenFieldMode(outing.id) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Открыть связанную поездку в FIELD MODE")
                            }
                        }
                    }
                }
            }
        // §3.5 Swipe Commit: gesture path commits directly (66% threshold +
        // armed feedback), while the regular button keeps the confirmation
        // dialog — the gesture is never the only way to delete.
        DikoraSwipeCommit(
            label = "Удалить место",
            hint = "Свайпните вправо",
            commitButtonLabel = "Удалить…",
            onCommit = {
                scope.launch {
                    repository.deletePlace(place.id)
                        .onSuccess(onDeleted)
                        .onFailure { onFailure(it.message ?: "Не удалось удалить место.") }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("place-detail-swipe-delete"),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            TextButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Rounded.Delete, contentDescription = null)
                Text("Удалить")
            }
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить место?") },
            text = { Text("Запись и её локальные фотографии будут удалены. Это действие нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        repository.deletePlace(place.id)
                            .onSuccess(onDeleted)
                            .onFailure { onFailure(it.message ?: "Не удалось удалить место.") }
                    }
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceEditorDialog(
    repository: PlaceRepository,
    initial: PlaceEntry?,
    initialCoordinates: PlaceCoordinates?,
    onDismiss: () -> Unit,
    onSaved: (PlaceSaveOutcome) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gps = remember(context) { GpsLocationProvider(context) }
    val contentMaxHeight = dialogContentMaxHeight(510.dp)
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: PlaceCategory.OTHER) }
    var latitude by remember(initial?.id, initialCoordinates) { mutableStateOf(initial?.latitude?.toString() ?: initialCoordinates?.latitude?.toString().orEmpty()) }
    var longitude by remember(initial?.id, initialCoordinates) { mutableStateOf(initial?.longitude?.toString() ?: initialCoordinates?.longitude?.toString().orEmpty()) }
    var gpsAccuracyMeters by remember(initial?.id) { mutableStateOf<Float?>(null) }
    var favorite by remember(initial?.id) { mutableStateOf(initial?.isFavorite ?: false) }
    val creationPreview = remember(initial?.id) { initial?.createdAt ?: System.currentTimeMillis() }
    val retainedPhotos = remember(initial?.id) { mutableStateListOf<String>().apply { addAll(initial?.photoFileNames.orEmpty()) } }
    val newPhotoUris = remember { mutableStateListOf<Uri>() }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    fun requestGps() {
        if (loading) return
        loading = true
        scope.launch {
            errorMessage = null
            try {
                val fix: Location = withTimeout(30_000) { gps.requestSingleFix() }
                val parsed = CoordinateValidator.parse(fix.latitude.toString(), fix.longitude.toString())
                if (parsed !is CoordinateInputResult.Valid || parsed.coordinates == null) {
                    errorMessage = "GPS вернул некорректные координаты."
                } else if (!GpsFixPolicy.isAcceptableAccuracy(fix.accuracy.takeIf { fix.hasAccuracy() })) {
                    errorMessage = "GPS-сигнал недостаточно точный (предел ±${GpsFixPolicy.MAX_ACCEPTED_ACCURACY_METERS.toInt()} м). Координаты не подставлены."
                } else {
                    latitude = fix.latitude.toString()
                    longitude = fix.longitude.toString()
                    gpsAccuracyMeters = fix.accuracy
                }
            } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
                errorMessage = "Не удалось получить GPS-координаты за 30 секунд. Попробуй на открытом месте."
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                errorMessage = "Нет разрешения на точную геолокацию. Разреши доступ и повтори попытку."
            } catch (error: Throwable) {
                errorMessage = error.message ?: "Не удалось определить местоположение."
            } finally {
                loading = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fineGranted) requestGps()
        else errorMessage = "Для получения координат требуется разрешение на точную геолокацию. Приблизительное местоположение не используется."
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val room = 6 - retainedPhotos.size - newPhotoUris.size
        if (uris.size > room) errorMessage = "Для одного места можно сохранить не более 6 фотографий."
        else newPhotoUris.addAll(uris)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новое место" else "Редактировать место", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = contentMaxHeight).verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Описание") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
                Text("Категория", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    PlaceCategory.entries.forEach { option ->
                        FilterChip(selected = category == option, onClick = { category = option }, label = { Text(option.label) })
                    }
                }
                OutlinedTextField(
                    value = latitude,
                    onValueChange = { latitude = it; gpsAccuracyMeters = null },
                    label = { Text("Широта") },
                    placeholder = { Text("−90 … 90") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = longitude,
                    onValueChange = { longitude = it; gpsAccuracyMeters = null },
                    label = { Text("Долгота") },
                    placeholder = { Text("−180 … 180") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = {
                        val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fineGranted) requestGps()
                        else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                    },
                    enabled = !loading
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null)
                    Text(if (loading) "Определяем GPS…" else "Определить моё местоположение")
                }
                Text("Разрешение запрашивается только после нажатия. Используется разовый GPS-запрос.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                gpsAccuracyMeters?.let { accuracy ->
                    Text("Точность последнего GPS-фикса: ±${accuracy.toInt()} м", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { photoPicker.launch("image/*") }, enabled = retainedPhotos.size + newPhotoUris.size < 6) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text("Добавить фото (${retainedPhotos.size + newPhotoUris.size}/6)")
                }
                if (retainedPhotos.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        retainedPhotos.toList().forEach { fileName ->
                            Box {
                                PlacePhoto(repository.photoFile(fileName), Modifier.size(86.dp))
                                IconButton(
                                    onClick = { retainedPhotos.remove(fileName) },
                                    modifier = Modifier.align(Alignment.TopEnd).size(28.dp).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), CircleShape)
                                ) { Icon(Icons.Rounded.Close, contentDescription = "Убрать фото", modifier = Modifier.size(18.dp)) }
                            }
                        }
                    }
                }
                if (newPhotoUris.isNotEmpty()) {
                    Text("Выбрано новых фото: ${newPhotoUris.size}. Они будут скопированы в закрытый каталог приложения при сохранении.", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = favorite, onClick = { favorite = !favorite }, label = { Text("Избранное") }, leadingIcon = { Icon(Icons.Rounded.Favorite, null, modifier = Modifier.size(16.dp)) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(" Личное · хранится на устройстве и не публикуется", style = MaterialTheme.typography.bodySmall)
                }
                Text("Создано: ${formatPlaceDate(creationPreview)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !loading && name.isNotBlank(),
                onClick = {
                    val coordinateResult = CoordinateValidator.parse(latitude, longitude)
                    if (coordinateResult is CoordinateInputResult.Invalid) {
                        errorMessage = coordinateResult.message
                    } else {
                        val coordinates = (coordinateResult as CoordinateInputResult.Valid).coordinates
                        loading = true
                        scope.launch {
                            val result = repository.savePlace(
                                PlaceDraft(
                                    id = initial?.id,
                                    name = name,
                                    description = description,
                                    category = category,
                                    latitude = coordinates?.latitude,
                                    longitude = coordinates?.longitude,
                                    createdAt = initial?.createdAt,
                                    photoFileNames = retainedPhotos.toList(),
                                    isFavorite = favorite,
                                    isPrivate = true
                                ),
                                newPhotoUris.toList()
                            )
                            loading = false
                            result.onSuccess(onSaved).onFailure {
                                errorMessage = it.message ?: "Не удалось сохранить место."
                            }
                        }
                    }
                }
            ) { Text(if (loading) "Сохраняем…" else "Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text("Отмена") } }
    )
}

@Composable
private fun dialogContentMaxHeight(preferred: Dp): Dp {
    val available = (LocalConfiguration.current.screenHeightDp.dp - 220.dp).coerceAtLeast(180.dp)
    return minOf(preferred, available)
}

@Composable
private fun ScreenHeading(title: String, subtitle: String) {
    DikoraPageHeading(title, subtitle)
}

private fun formatDirectDistance(from: PlaceCoordinates, to: PlaceCoordinates): String {
    val earthRadiusMeters = 6_371_008.8
    val lat1 = Math.toRadians(from.latitude)
    val lat2 = Math.toRadians(to.latitude)
    val deltaLat = lat2 - lat1
    val deltaLon = Math.toRadians(to.longitude - from.longitude)
    val a = kotlin.math.sin(deltaLat / 2).let { it * it } +
        kotlin.math.cos(lat1) * kotlin.math.cos(lat2) * kotlin.math.sin(deltaLon / 2).let { it * it }
    val distanceMeters = 2 * earthRadiusMeters * kotlin.math.asin(kotlin.math.sqrt(a.coerceIn(0.0, 1.0)))
    return if (distanceMeters < 1000) "${distanceMeters.toInt()} м" else "%.1f км".format(Locale.ROOT, distanceMeters / 1000)
}

private fun mapStateLabel(state: OfflineMapState): String = when (state) {
    OfflineMapState.CANDIDATE -> "импортирован (ожидает проверки)"
    OfflineMapState.VERIFYING -> "проверяется…"
    OfflineMapState.HEADER_VALID -> "сигнатура проверена"
    OfflineMapState.RENDERER_OPENED -> "заголовок открыт"
    OfflineMapState.RENDER_VERIFIED -> "блоки данных проверены"
    OfflineMapState.OPEN_FAILED -> "ошибка открытия"
}

private fun formatMapBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.2f ГиБ".format(Locale.ROOT, bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f МиБ".format(Locale.ROOT, bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.1f КиБ".format(Locale.ROOT, bytes / 1024.0)
    else -> "$bytes Б"
}

private fun formatPlaceDate(millis: Long): String = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(millis))

/**
 * Camera controls belong to the screen, not to the renderer. Keep them out of the map rectangle:
 * the provider can display status, attribution and retry UI at any edge. Only the map itself
 * has a fixed height; the outer list scrolls through a blocking card of any text height.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MapViewportPanel(
    showSurface: Boolean,
    viewportHeight: Dp,
    viewport: MapViewport?,
    gpsBusy: Boolean,
    onGps: () -> Unit,
    onLayers: () -> Unit,
    onZoom: (Int) -> Unit,
    onResetNorth: () -> Unit,
    measureActive: Boolean = false,
    measureSummary: String = "",
    onMeasureToggle: () -> Unit = {},
    onMeasureClear: () -> Unit = {},
    onMeasureUndo: () -> Unit = {},
    onMeasureClose: () -> Unit = {},
    onMeasurePinGps: () -> Unit = {},
    measureGpsReady: Boolean = false,
    measureCanClose: Boolean = false,
    measureClosed: Boolean = false,
    measureCanCopy: Boolean = false,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (showSurface) {
                MapCompass(
                    rotationDegrees = viewport?.rotationDegrees ?: 0f,
                    onResetNorth = onResetNorth, enabled = viewport != null,
                )
                Spacer(Modifier.width(8.dp))
            }
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MapReferenceControl(Icons.Rounded.Layers, "Слои карты", true, onLayers)
                if (showSurface) {
                    MapReferenceControl(Icons.Rounded.Remove, "Отдалить", viewport != null) { onZoom(-1) }
                    MapReferenceControl(Icons.Rounded.Add, "Приблизить", viewport != null) { onZoom(1) }
                }
                MapReferenceControl(Icons.Rounded.MyLocation, if (gpsBusy) "GPS…" else "Моё местоположение", !gpsBusy, onGps)
                MapReferenceControl(
                    Icons.Rounded.Straighten,
                    if (measureActive) "Измерение включено" else "Измерить расстояние",
                    true,
                    onClick = onMeasureToggle,
                )
            }
        }
        if (measureActive) {
            Text(
                text = measureSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(),
            )
            val measureClipboard = LocalClipboardManager.current
            val actions: @Composable (Boolean) -> Unit = { stacked ->
                if (measureCanClose) {
                    MapMeasureAction(
                        if (measureClosed) "Контур ✓" else "Замкнуть", stacked,
                        enabled = !measureClosed, onClick = onMeasureClose,
                    )
                }
                MapMeasureAction("1-я от GPS", stacked, enabled = measureGpsReady && !measureClosed, onClick = onMeasurePinGps)
                MapMeasureAction("− точка", stacked, onClick = onMeasureUndo)
                MapMeasureAction("Сбросить", stacked, onClick = onMeasureClear)
                MapMeasureAction(
                    "Копировать", stacked, enabled = measureCanCopy,
                    onClick = { measureClipboard.setText(AnnotatedString(measureSummary)) },
                )
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val fontScale = LocalDensity.current.fontScale
                if (fontScale >= 1.3f && stackDikoraSection(maxWidth.value, fontScale)) {
                    // Let every label wrap against the full available width; the outer list
                    // scrolls through the controls and the unchanged map rectangle.
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        actions(true)
                    }
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        actions(false)
                    }
                }
            }
        }
        if (showSurface) {
            Box(Modifier.fillMaxWidth().height(viewportHeight).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)) { content() }
            MapScaleBar(viewport = viewport)
        } else {
            content()
        }
    }
}

@Composable
private fun MapMeasureAction(
    label: String,
    stacked: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val actionSize = Modifier.heightIn(min = 48.dp)
    TextButton(onClick = onClick, enabled = enabled, modifier = if (stacked) actionSize.fillMaxWidth() else actionSize) {
        if (stacked) {
            Text(label, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        } else {
            Text(label)
        }
    }
}

@Composable
private fun MapReferenceControl(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) { Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp)) }
    }
}
