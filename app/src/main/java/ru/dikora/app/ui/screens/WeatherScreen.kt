package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.dvTestTag
import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.ui.theme.DalveterGlassChrome
import ru.dikora.app.ui.theme.DalveterGlassFinish
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.isDalveterPremiumAppearance
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.GpsFixPolicy
import ru.dikora.app.data.GpsLocationProvider
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.weather.MetRegionCenters
import ru.dikora.app.data.weather.WeatherDataStatus
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.nearbySample
import ru.dikora.app.data.weather.forecastPointHasData
import ru.dikora.app.data.weather.resolveWeatherObservationTime
import ru.dikora.app.data.map.matchesWeatherPlace
import ru.dikora.app.data.map.weatherStartId
import ru.dikora.app.data.weather.forecastPage
import ru.dikora.app.data.weather.WeatherForecastResult
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherLocation
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.weather.WeatherObservationKind
import ru.dikora.app.data.weather.NotConfiguredWeatherProvider
import ru.dikora.app.data.weather.WeatherGpsPlaceWrite
import ru.dikora.app.data.weather.weatherGpsCoordinate
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.weather.WeatherSnapshot
import ru.dikora.app.data.weather.WeatherWriteResult
import ru.dikora.app.data.weather.WeatherPilotTimeLabels
import ru.dikora.app.ui.theme.DikoraErrorState
import ru.dikora.app.ui.theme.DikoraLoadingState
import ru.dikora.app.ui.theme.DikoraExpeditionHeader
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraIllustratedEmptyState
import ru.dikora.app.ui.theme.DikoraSecondaryButton
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

internal enum class WeatherSection(val title: String) {
    NOW("Сейчас"), FORECAST("Прогноз"), HOURLY("Почасовая"), DIARY("Дневник"), OUTINGS("На выездах"), PLACES("Места"), HISTORY("История")
}

/** Fractional position and width of the actual visible horizontal rail viewport. */
internal data class WeatherSectionScrollThumb(val startFraction: Float, val widthFraction: Float)

internal fun weatherSectionScrollThumb(
    viewportWidthPx: Float,
    maxScrollPx: Int,
    scrollPx: Int,
    rtl: Boolean
): WeatherSectionScrollThumb? {
    if (!viewportWidthPx.isFinite() || viewportWidthPx <= 0f || maxScrollPx <= 0 || maxScrollPx == Int.MAX_VALUE) return null
    val width = viewportWidthPx / (viewportWidthPx + maxScrollPx.toFloat())
    val progress = scrollPx.coerceIn(0, maxScrollPx).toFloat() / maxScrollPx.toFloat()
    return WeatherSectionScrollThumb(
        startFraction = (1f - width) * (if (rtl) (1f - progress) else progress),
        widthFraction = width
    )
}

/** Existing section selection and horizontal scroll; the thin position cue is decorative. */
@Composable
internal fun WeatherSectionRail(selectedSection: WeatherSection, onSelect: (WeatherSection) -> Unit) {
    val canonicalChrome=weatherSwissCanonicalChromeOrNull()
    val railScroll = rememberScrollState()
    Row(
        Modifier.fillMaxWidth().horizontalScroll(railScroll).dvTestTag("dv_weather_sections")
            .padding(horizontal = DikoraTokens.pageGutter),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        WeatherSection.entries.forEach { section ->
            if (canonicalChrome != null) WeatherSwissCanonicalTab(section, selectedSection == section, canonicalChrome) { onSelect(section) }
            else FilterChip(
                selected = selectedSection == section,
                onClick = { onSelect(section) },
                // The visual chip itself, not only Material's surrounding touch padding,
                // must meet the 48dp target while retaining the original selectable Surface.
                modifier = Modifier.sizeIn(minWidth = DikoraTokens.touchTarget, minHeight = DikoraTokens.touchTarget)
                    .dvTestTag("dv_weather_${section.name.lowercase(java.util.Locale.ROOT)}"),
                label = { Text(section.title) }
            )
        }
    }

    val trackColor = canonicalChrome?.rule ?: MaterialTheme.colorScheme.outlineVariant
    val thumbColor = canonicalChrome?.muted ?: MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(5.dp).dvTestTag("dv_weather_scroll_indicator")) {
        val thumb = weatherSectionScrollThumb(
            size.width, railScroll.maxValue, railScroll.value,
            rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
        ) ?: return@Canvas
        val inset = DikoraTokens.pageGutter.toPx()
        val trackWidth = size.width - 2f * inset
        if (trackWidth <= 0f) return@Canvas
        val y = size.height / 2f
        val start = inset + trackWidth * thumb.startFraction
        val end = start + trackWidth * thumb.widthFraction
        drawLine(trackColor, Offset(inset, y), Offset(inset + trackWidth, y),
            strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(thumbColor, Offset(start, y), Offset(end, y),
            strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable
fun WeatherScreen(
    repository: WeatherRepository,
    mapPlaces: List<PlaceEntry>,
    mapLoadError: String?,
    outings: List<OutingEntity>,
    plans: List<PlannerPlan>,
    initialOutingId: String? = null,
    initialMapPlaceId: String? = null,
    initialPlanId: String? = null,
    initialObservationId: String? = null,
    onInitialObservationConsumed: () -> Unit = {},
    initialForecastLocationId: String? = null,
    onInitialForecastConsumed: () -> Unit = {},
    onOpenMapPlace: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val confirmedMapPlaces = remember(mapPlaces) { ru.dikora.app.data.map.weatherMapPlaces(mapPlaces) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var snapshot by remember(repository) { mutableStateOf<WeatherSnapshot?>(null) }
    var loadError by remember(repository) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var selectedLocationId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSection by rememberSaveable { mutableStateOf(WeatherSection.NOW) }
    var search by rememberSaveable { mutableStateOf("") }
    var diaryLimit by rememberSaveable { mutableIntStateOf(30) }
    var focusedObservationId by rememberSaveable { mutableStateOf<String?>(null) }
    var historyFrom by remember { mutableStateOf<LocalDate?>(null) }
    var historyTo by remember { mutableStateOf<LocalDate?>(null) }
    var historyLocationId by rememberSaveable { mutableStateOf<String?>(null) }
    var favoriteHistoryOnly by rememberSaveable { mutableStateOf(false) }
    var historyPlaceMenu by remember { mutableStateOf(false) }
    var outingFilter by rememberSaveable { mutableStateOf(initialOutingId) }
    var planFilter by rememberSaveable { mutableStateOf(initialPlanId) }
    var observationToEdit by remember { mutableStateOf<WeatherObservation?>(null) }
    var observationPhoto by remember { mutableStateOf<String?>(null) }
    var showObservationForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<WeatherObservation?>(null) }
    var deleteLocationTarget by remember { mutableStateOf<WeatherLocation?>(null) }
    var showNamedPlaceForm by remember { mutableStateOf(false) }
    var gpsError by remember { mutableStateOf<String?>(null) }
    var gpsRequesting by remember { mutableStateOf(false) }
    var gpsWritingPlaceId by remember(repository) { mutableStateOf<String?>(null) }
    val gpsSelection = remember(repository) { AtomicReference(Any()) }
    fun supersedeGpsSelection() { gpsSelection.set(Any()) }
    DisposableEffect(gpsSelection) { onDispose { supersedeGpsSelection() } }
    var gpsJob by remember { mutableStateOf<Job?>(null) }
    var permissionDenied by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    fun resetDiaryFilters() {
        search = ""
        historyFrom = null
        historyTo = null
        historyLocationId = null
        favoriteHistoryOnly = false
        diaryLimit = 30
    }

    LaunchedEffect(initialMapPlaceId) {
        if (initialMapPlaceId != null) supersedeGpsSelection()
    }
    LaunchedEffect(repository, retry, confirmedMapPlaces, initialMapPlaceId) {
        val snapshotAtStart = snapshot
        val (result, loadedSnapshot) = withContext(Dispatchers.IO) {
            val loaded = repository.load()
            val weather = (loaded as? WeatherLoadResult.Success)?.let {
                WeatherSnapshot(it.locations, it.observations, it.forecasts)
            }
            val linked = if (weather != null && initialMapPlaceId != null &&
                weather.locations.none { it.mapPlaceId == initialMapPlaceId }
            ) {
                confirmedMapPlaces.singleOrNull { it.id == initialMapPlaceId }?.let { place ->
                    repository.saveMapPlace(place.name, place.id, place.latitude, place.longitude)
                } as? WeatherWriteResult.Updated
            } else null
            loaded to (linked?.snapshot ?: weather)
        }
        if (snapshot !== snapshotAtStart) return@LaunchedEffect
        when (result) {
            is WeatherLoadResult.Success -> {
                val current = checkNotNull(loadedSnapshot)
                snapshot = current
                loadError = null
                selectedLocationId = weatherStartId(current.locations, initialForecastLocationId, initialMapPlaceId, selectedLocationId)
            }
            is WeatherLoadResult.Failure -> loadError = result.message
        }
    }
    LaunchedEffect(initialOutingId) { if (initialOutingId != null) { outingFilter = initialOutingId; selectedSection = WeatherSection.OUTINGS } }
    LaunchedEffect(initialPlanId) { if (initialPlanId != null) { planFilter = initialPlanId; selectedSection = WeatherSection.OUTINGS } }
    LaunchedEffect(initialObservationId, snapshot, loadError) {
        val target = initialObservationId ?: return@LaunchedEffect
        val rows = snapshot?.observations ?: return@LaunchedEffect
        if (loadError != null) return@LaunchedEffect
        val matches = rows.filter { it.id == target }
        val row = matches.singleOrNull()
        if (row == null) {
            snackbar.showSnackbar("Наблюдение WEATHER больше не найдено. Исходная запись не изменена.")
            onInitialObservationConsumed()
            return@LaunchedEffect
        }
        resetDiaryFilters()
        focusedObservationId = row.id
        selectedSection = WeatherSection.DIARY
        onInitialObservationConsumed()
    }
    LaunchedEffect(initialForecastLocationId, snapshot, loadError) {
        val target = initialForecastLocationId ?: return@LaunchedEffect
        val loaded = snapshot ?: return@LaunchedEffect
        if (loadError != null) return@LaunchedEffect
        supersedeGpsSelection()
        selectedLocationId = weatherStartId(loaded.locations, target, null, null)
        selectedSection = WeatherSection.NOW
        onInitialForecastConsumed()
        if (selectedLocationId == null) snackbar.showSnackbar("Место из прогноза недоступно или встречается несколько раз.")
    }
    BackHandler(enabled = true, onBack = onBack)

    val places = snapshot?.locations.orEmpty()
    val rows = snapshot?.observations.orEmpty()
    val selectedLocation = places.singleOrNull { it.id == selectedLocationId }
    val showsForecast = selectedSection == WeatherSection.NOW ||
        selectedSection == WeatherSection.FORECAST || selectedSection == WeatherSection.HOURLY
    val forecastClockTick = produceState(repository.forecastTimeNow(), repository, showsForecast) {
        if (showsForecast) while (true) { value = repository.forecastTimeNow(); delay(30_000L) }
    }
    val mapMismatch = selectedLocation?.let { location ->
        location.mapPlaceId != null && confirmedMapPlaces.singleOrNull { it.id == location.mapPlaceId }
            ?.let { matchesWeatherPlace(location, it) } != true
    } == true
    var forecastRefresh by remember(repository, selectedLocation?.id, selectedLocation?.mapPlaceId,
        selectedLocation?.latitude, selectedLocation?.longitude, selectedLocation?.name,
        showsForecast, mapMismatch, loadError, initialForecastLocationId) { mutableIntStateOf(0) }
    val forecastRead = if (showsForecast && selectedLocation != null && loadError == null && initialForecastLocationId == null) {
        if (mapMismatch) ForecastRead(WeatherForecastResult.Unavailable("Связанная точка недоступна или её координаты изменились. Выбери место заново на вкладке «Сейчас»."))
        else rememberForecast(repository, selectedLocation, forecastRefresh)
    } else ForecastRead(null)
    // Recheck the held result against the same clock used for cache admission.
    val forecastClock = forecastClockTick.value.let { repository.forecastTimeNow() }
    val forecast = when (val held = forecastRead.result) {
        is WeatherForecastResult.Available -> if (held.forecast.fetchedAt > forecastClock) {
            WeatherForecastResult.Unavailable(
                "Время получения прогноза ещё не наступило по часам устройства. Проверь дату и время."
            )
        } else held
        else -> held
    }

    val forecastSourceConfigured = repository.forecastProvider !is NotConfiguredWeatherProvider
    val showForecastRefresh = forecastSourceConfigured && selectedLocation != null &&
        forecast != WeatherForecastResult.NotConfigured
    val canRefreshForecast = showForecastRefresh && !mapMismatch && forecast != null && !forecastRead.refreshing

    fun recheckForecast() {
        // Compare with the live counter: a second tap before recomposition must not start another request.
        if (canRefreshForecast && forecastRead.completedRefresh == forecastRefresh) forecastRefresh++
    }

    fun applyWrite(result: WeatherWriteResult?, onSuccess: (WeatherSnapshot) -> Unit = {}) {
        when (result) {
            is WeatherWriteResult.Updated -> onSuccess(result.snapshot)
            is WeatherWriteResult.Failure -> {
                scope.launch { snackbar.showSnackbar(result.message) }
                retry++
            }
            null -> Unit
        }
    }
    fun openObservationEditor(row: WeatherObservation? = null) {
        observationToEdit = row
        observationPhoto = row?.photoFileName
        showObservationForm = true
    }
    val selectedOuting = outings.singleOrNull { it.id == outingFilter }
    val selectedPlan = plans.singleOrNull { it.id == planFilter }
    val gpsLifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(gpsLifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            // The one-shot request never follows the Activity into the background or restarts on resume.
            if (event == Lifecycle.Event.ON_STOP) gpsJob?.cancel()
        }
        gpsLifecycle.addObserver(observer)
        onDispose {
            gpsLifecycle.removeObserver(observer)
            gpsJob?.cancel()
        }
    }
    fun requestGpsPlace() {
        if (gpsRequesting || !gpsLifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        val selection = gpsSelection.get()
        val requestedAt = System.currentTimeMillis()
        val expectedHead = snapshot?.locations?.firstOrNull()?.let { it.id to it.lastUsedAt }
        gpsRequesting = true
        gpsError = null
        gpsJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                val fix = withTimeoutOrNull(30_000L) { GpsLocationProvider(context).requestSingleFix() }
                    ?: error("Не удалось получить новую GPS-позицию за 30 секунд.")
                require(GpsFixPolicy.isAcceptableAccuracy(fix.accuracy)) { "Точность GPS недостаточна. Место не сохранено." }
                if (!gpsLifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@launch
                val beforeWrite = snapshot
                gpsWritingPlaceId = beforeWrite?.locations?.singleOrNull {
                    it.mapPlaceId == null && it.latitude == weatherGpsCoordinate(fix.latitude) &&
                        it.longitude == weatherGpsCoordinate(fix.longitude)
                }?.id
                val write = withContext(Dispatchers.IO) {
                    ensureActive()
                    repository.saveGpsFix(fix.latitude, fix.longitude, requestedAt, expectedHead) {
                        gpsSelection.get() === selection
                    }
                }
                when (write) {
                    is WeatherGpsPlaceWrite.Saved -> {
                        val current = snapshot
                        if (current === beforeWrite) {
                            snapshot = write.result.snapshot
                            if (gpsSelection.get() === selection) {
                                write.promotedLocationId?.let { selectedLocationId = it }
                            }
                        } else {
                            // A later foreground write may have published after the GPS transaction.
                            val fresh = withContext(Dispatchers.IO) { repository.load() }
                            if (fresh is WeatherLoadResult.Success) {
                                val latest = snapshot
                                val authoritative = when {
                                    latest === current -> WeatherSnapshot(fresh.locations, fresh.observations, fresh.forecasts)
                                        .also { snapshot = it }
                                    // A newer UI write already published its confirmed snapshot.
                                    loadError == null -> latest
                                    else -> null
                                }
                                val promotedId = write.promotedLocationId
                                if (authoritative != null && promotedId != null && gpsSelection.get() === selection &&
                                    weatherStartId(authoritative.locations, null, null, null) == promotedId
                                ) {
                                    selectedLocationId = promotedId
                                }
                            }
                        }
                    }
                    is WeatherGpsPlaceWrite.Rejected -> {
                        gpsError = write.result.message
                        retry++
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                gpsError = error.message ?: "Не удалось получить одноразовую GPS-позицию."
            } finally {
                gpsWritingPlaceId = null
                gpsRequesting = false
            }
        }
    }

    val forecastPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val preciseGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        permissionDenied = !preciseGranted
        if (preciseGranted) requestGpsPlace()
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) { repository.copyPhoto(uri) }
                result.onSuccess { copied ->
                    observationPhoto = copied
                }.onFailure { snackbar.showSnackbar(it.message ?: "Не удалось сохранить фотографию.") }
            }
        }
    }

    val canonicalChrome=weatherSwissCanonicalChromeOrNull()
    val weatherSubtitle = if (selectedSection == WeatherSection.NOW && metCityPilotEnabled()) ""
        else "Погода и личные наблюдения · локально"
    Column(Modifier.fillMaxSize().then(if (canonicalChrome!=null)
        Modifier.background(canonicalChrome.canvas).testTag("weather-swiss-canonical-shell") else Modifier)) {
        if (canonicalChrome!=null) WeatherSwissCanonicalHeader(canonicalChrome, weatherSubtitle,onBack)
        else DikoraExpeditionHeader(
            title = "Погода",
            assetPath = "visual/bg_overcast_mountain_river.webp",
            subtitle = weatherSubtitle,
            icon = Icons.Rounded.Cloud,
            onBack = onBack
        )
        WeatherSectionRail(selectedSection) { selectedSection = it }
        val weatherReadError = loadError
        if (weatherReadError != null) {
            DikoraErrorState(
                message = weatherReadError,
                onRetry = { retry++ },
                modifier = Modifier.padding(DikoraTokens.pageGutter)
            )
        } else if (snapshot == null) {
            DikoraLoadingState(label = "Читаем сохранённые погодные данные…")
        }
        val canonicalNow=canonicalChrome?.takeIf{selectedSection==WeatherSection.NOW}
        if (snapshot != null && weatherReadError == null) Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal=if(canonicalNow==null) DikoraTokens.pageGutter else 0.dp)) {
            // The original generic source warning remains before decorative art when applicable.
            if(canonicalNow!=null && !forecastSourceConfigured && !metCityPilotEnabled()) {
                Column(Modifier.fillMaxWidth().padding(horizontal=DikoraTokens.pageGutter)) {
                    StatusCard(WeatherDataStatus.NOT_CONFIGURED,"Онлайн-прогноз не подключён. Погодный дневник работает без интернета.")
                    Spacer(Modifier.height(8.dp))
                }
            }
            if(canonicalNow!=null) WeatherSwissNowHero(canonicalNow)
            Column(Modifier.fillMaxWidth().padding(horizontal=if(canonicalNow!=null) DikoraTokens.pageGutter else 0.dp)) {
            if (canonicalNow==null && showsForecast && !forecastSourceConfigured &&
                !(selectedSection == WeatherSection.NOW && metCityPilotEnabled())) {
                StatusCard(WeatherDataStatus.NOT_CONFIGURED, "Онлайн-прогноз не подключён. Погодный дневник работает без интернета.")
                Spacer(Modifier.height(8.dp))
            }
            when (selectedSection) {
                WeatherSection.NOW -> {
                    if (!metCityPilotEnabled()) WeatherSectionHeading("Погода сейчас", "Здесь показываются только данные, реально полученные от подключённого источника.")
                    MetCityPilotForecast { available, center ->
                        // A pilot result can arrive before this parent recomposes or its next tick fires.
                        val pilotNow = forecastClockTick.value.let { repository.forecastTimeNow() }
                        PilotForecastReadings(available, pilotNow, center)
                    }
                    CurrentLocationCard(
                        places = places,
                        selectedLocation = selectedLocation,
                        menuOpen = menuOpen,
                        onMenu = { menuOpen = true },
                        onMenuDismiss = { menuOpen = false },
                        onSelect = { location ->
                            supersedeGpsSelection()
                            menuOpen = false
                            val linkedPlace = confirmedMapPlaces.singleOrNull { it.id == location.mapPlaceId }
                            if (location.mapPlaceId != null && linkedPlace == null) {
                                selectedLocationId = location.id
                                scope.launch { snackbar.showSnackbar("Связанное место недоступно. Прогноз временно скрыт.") }
                            } else {
                                val write = when {
                                    linkedPlace != null -> repository.saveMapPlace(linkedPlace.name, linkedPlace.id, linkedPlace.latitude, linkedPlace.longitude)
                                    location.latitude != null && location.longitude != null -> repository.saveGpsPlace(location.latitude, location.longitude)
                                    else -> repository.saveNamedPlace(location.name)
                                }
                                applyWrite(write) { updated -> snapshot = updated; selectedLocationId = updated.locations.singleOrNull { saved -> location.mapPlaceId != null && saved.mapPlaceId == location.mapPlaceId }?.id ?: location.id }
                            }
                        }
                    )
                    if (confirmedMapPlaces.isNotEmpty()) {
                        Text("СОХРАНЁННЫЕ МЕСТА MAP", modifier = Modifier.padding(top = 8.dp, bottom = 3.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            confirmedMapPlaces.forEach { place ->
                                FilterChip(
                                    selected = selectedLocation?.mapPlaceId == place.id,
                                    onClick = {
                                        supersedeGpsSelection()
                                        applyWrite(repository.saveMapPlace(place.name, place.id, place.latitude, place.longitude)) { updated ->
                                            snapshot = updated
                                            selectedLocationId = updated.locations.singleOrNull { it.mapPlaceId == place.id }?.id
                                        }
                                    },
                                    label = { Text(place.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (selectedLocation == null) {
                        if (forecastSourceConfigured) StatusCard(
                            WeatherDataStatus.UNAVAILABLE,
                            "Выбери сохранённое место на карте или используй GPS. Ручное название не даёт координаты для прогноза."
                        )
                    } else when (val current = forecast) {
                        is WeatherForecastResult.Available -> {
                            val status = current.forecast.status(forecastClock)
                            StatusCard(status, forecastStatusDetail(current, status, forecastClock), canonicalCurrent=canonicalNow!=null)
                            val sample = remember(current.forecast, forecastClock, status) {
                                current.forecast.nearbySample(forecastClock).takeIf { status == WeatherDataStatus.CURRENT }
                            }
                            val lastKnown = remember(current.forecast, forecastClock, sample) {
                                if (sample != null) null else sequenceOf(current.forecast.current)
                                    .filterNotNull().plus(current.forecast.hourly.asSequence())
                                    .filter { it.time in 1L..forecastClock && forecastPointHasData(it) }
                                    .maxByOrNull { it.time }
                            }
                            when {
                                sample != null -> {
                                    Text(if (sample.upcoming) "Ближайший почасовой прогноз" else "Расчёт на указанное время",
                                        style = MaterialTheme.typography.titleSmall)
                                    if(canonicalNow!=null) WeatherSwissNowEditorial(
                                        sample.point,current.forecast,forecastClock,canonicalNow,::formatNumber,
                                        timestamp={formatWeatherForecastTime(it)},
                                        onOpenHours={selectedSection=WeatherSection.HOURLY},
                                        onOpenDays={selectedSection=WeatherSection.FORECAST})
                                    else WeatherForecastPointCard(sample.point)
                                }
                                lastKnown != null -> {
                                    Text("Последние сохранённые значения · не текущая погода",
                                        modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
                                    WeatherForecastPointCard(lastKnown)
                                }
                                else -> Text("Нет сохранённых значений, которые можно показать как текущие или предыдущие.",
                                    modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        null -> if (forecastSourceConfigured) Text("Читаем сохранённый прогноз…") else Unit
                        WeatherForecastResult.NotConfigured -> if (forecastSourceConfigured) {
                            StatusCard(WeatherDataStatus.NOT_CONFIGURED, "Источник прогноза не подключён. Погодные значения не запрашиваются и не подставляются автоматически.")
                        } else Unit
                        is WeatherForecastResult.Unavailable -> StatusCard(WeatherDataStatus.UNAVAILABLE, current.message)
                        is WeatherForecastResult.Failure -> StatusCard(WeatherDataStatus.ERROR, current.message)
                    }
                    if (showForecastRefresh) {
                        OutlinedButton(onClick = ::recheckForecast, enabled = canRefreshForecast,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Text(if (forecastRead.refreshing) "Проверяем обновление…" else "Проверить обновление прогноза")
                        }
                    }
                    // Solar events, like forecasts, need the currently confirmed MAP coordinates.
                    OfflineAstronomyPanel(selectedLocation.takeUnless { mapMismatch })
                    OutlinedButton(onClick = { showNamedPlaceForm = true }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        DalveterAssetIcon(R.drawable.dv_action_add); Spacer(Modifier.width(6.dp)); Text("Добавить населённый пункт вручную")
                    }
                    OutlinedButton(
                        onClick = {
                            gpsError = null
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                permissionDenied = false
                                requestGpsPlace()
                            } else {
                                forecastPermission.launch(arrayOf(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                ))
                            }
                        },
                        enabled = !gpsRequesting,
                        modifier = Modifier.fillMaxWidth().padding(top = 7.dp)
                    ) { DalveterAssetIcon(R.drawable.dv_action_location_target); Spacer(Modifier.width(6.dp)); Text(if (gpsRequesting) "Получаем свежую GPS-позицию…" else "Определить место по GPS один раз") }
                    gpsError?.let { Text(it, modifier = Modifier.padding(top = 5.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    if (permissionDenied) Text("Точная геопозиция не разрешена. Можно выбрать место на карте или ввести название вручную.", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("GPS используется только после явного нажатия. Запрашивается новая позиция; фоновое отслеживание и последнее известное местоположение не используются.", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    selectedLocation?.let { location ->
                        TextButton(onClick = { selectedSection = WeatherSection.PLACES }) { Text("Избранные и недавние места · ${places.size}") }
                        val localCount = rows.count { it.mapPlaceId == location.mapPlaceId && location.mapPlaceId != null }
                        Text("Сохранённых пользовательских наблюдений для выбранного MAP ID: $localCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (mapLoadError != null) Text("MAP сейчас недоступен: $mapLoadError. Существующие записи WEATHER не изменены.", modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                WeatherSection.FORECAST, WeatherSection.HOURLY -> {
                    WeatherSectionHeading(if (selectedSection == WeatherSection.FORECAST) "Прогноз" else "Почасовая погода", "Сохранённые наблюдения пользователя не являются прогнозом.")
                    if (selectedLocation == null) {
                        if (forecastSourceConfigured) StatusCard(WeatherDataStatus.UNAVAILABLE, "Выбери место, чтобы проверить доступность источника.")
                    } else when (val result = forecast) {
                        is WeatherForecastResult.Available -> {
                            val status = result.forecast.status(forecastClock)
                            StatusCard(status, forecastStatusDetail(result, status, forecastClock), canonicalCurrent=canonicalChrome!=null)
                            val points = if (selectedSection == WeatherSection.HOURLY) result.forecast.hourly else result.forecast.daily
                            WeatherTemperatureChart(points)
                            WindIndicatorCard(points)
                            var pageIndex by remember(selectedSection, result.forecast) { mutableIntStateOf(0) }
                            val page = remember(points, pageIndex) { forecastPage(points, pageIndex) }
                            if (page.total == 0) Text("Для выбранного периода нет значений от источника.", modifier = Modifier.padding(top = 8.dp))
                            if (page.pages > 1) {
                                Text("Страница ${page.number} из ${page.pages} · всего значений ${page.total}", style = MaterialTheme.typography.labelLarge)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    OutlinedButton(onClick = { pageIndex = page.number - 2 }, enabled = page.number > 1) { Text("Назад") }
                                    OutlinedButton(onClick = { pageIndex = page.number }, enabled = page.number < page.pages) { Text("Далее") }
                                }
                            }
                            page.points.forEach { WeatherForecastPointCard(it) }
                        }
                        null -> if (forecastSourceConfigured) Text("Читаем сохранённый прогноз…") else Unit
                        WeatherForecastResult.NotConfigured -> if (forecastSourceConfigured) {
                            StatusCard(WeatherDataStatus.NOT_CONFIGURED, "Прогноз пока недоступен. Ни один источник не подключён; данные не запрашиваются и не имитируются.")
                        } else Unit
                        is WeatherForecastResult.Unavailable -> StatusCard(WeatherDataStatus.UNAVAILABLE, result.message)
                        is WeatherForecastResult.Failure -> StatusCard(WeatherDataStatus.ERROR, result.message)
                    }
                    if (showForecastRefresh) {
                        OutlinedButton(onClick = ::recheckForecast, enabled = canRefreshForecast,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Text(if (forecastRead.refreshing) "Проверяем обновление…" else "Проверить обновление прогноза")
                        }
                    }
                    Text("Погодные данные не предназначены для решений, связанных с безопасностью. Сверяйся с официальными службами.", modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // Visual ornament only for the existing no-source state, never a forecast.
                    if (selectedLocation == null && !forecastSourceConfigured && !showForecastRefresh) WeatherV2ForecastDecoration()
                }
                WeatherSection.DIARY -> {
                    WeatherSectionHeading("Погодный дневник", "Ручные заметки работают офлайн и всегда помечаются как пользовательские записи.")
                    Button(onClick = { openObservationEditor() }, modifier = Modifier.fillMaxWidth()) { DalveterAssetIcon(R.drawable.dv_action_add); Spacer(Modifier.width(6.dp)); Text("Записать наблюдение") }
                    OutlinedTextField(value = search, onValueChange = { search = it.take(256) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, label = { Text("Поиск по месту и заметке") }, leadingIcon = { Icon(Icons.Rounded.Search, null) })
                    WeatherDiaryDateControls(
                        fromLabel = historyFrom?.let { "С ${it}" } ?: "Дата с",
                        toLabel = historyTo?.let { "По ${it}" } ?: "Дата по",
                        onFrom = {
                            val date = historyFrom ?: LocalDate.now()
                            DatePickerDialog(context, { _, year, month, day -> historyFrom = LocalDate.of(year, month + 1, day) }, date.year, date.monthValue - 1, date.dayOfMonth).show()
                        },
                        onTo = {
                            val date = historyTo ?: LocalDate.now()
                            DatePickerDialog(context, { _, year, month, day -> historyTo = LocalDate.of(year, month + 1, day) }, date.year, date.monthValue - 1, date.dayOfMonth).show()
                        },
                        onReset = ::resetDiaryFilters
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(selected = favoriteHistoryOnly, onClick = { favoriteHistoryOnly = !favoriteHistoryOnly }, label = { Text("Избранное") })
                        Box {
                            TextButton(onClick = { historyPlaceMenu = true }) { Text("Место: ${places.singleOrNull { it.id == historyLocationId }?.name ?: if (historyLocationId == null) "любое" else "недоступно"}") }
                            DropdownMenu(expanded = historyPlaceMenu, onDismissRequest = { historyPlaceMenu = false }) {
                                DropdownMenuItem(text = { Text("Любое место") }, onClick = { historyLocationId = null; historyPlaceMenu = false })
                                places.forEach { place -> DropdownMenuItem(text = { Text(place.name) }, onClick = { historyLocationId = place.id; historyPlaceMenu = false }) }
                            }
                        }
                    }
                    val visible = remember(rows, places, search, historyLocationId, historyFrom, historyTo, favoriteHistoryOnly) {
                        ru.dikora.app.data.weather.filterWeatherDiary(rows, places, search, historyLocationId, historyFrom, historyTo, favoriteHistoryOnly, ZoneId.systemDefault())
                    }
                    LaunchedEffect(search, historyLocationId, historyFrom, historyTo, favoriteHistoryOnly) { diaryLimit = 30 }
                    if (historyLocationId != null && places.count { it.id == historyLocationId } != 1) {
                        Text("Выбранное место недоступно. Сбрось фильтр.", color = MaterialTheme.colorScheme.error)
                    }
                    val from = historyFrom
                    val to = historyTo
                    if (from != null && to != null && from.isAfter(to)) {
                        Text("Начальная дата позже конечной.", color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = {
                            historyFrom = to
                            historyTo = from
                        }) { Text("Поменять даты местами") }
                    } else {
                        WeatherDiaryStats(visible)
                        if (visible.isEmpty()) {
                            if (rows.isEmpty()) {
                                WeatherEmptyState("Наблюдений пока нет", "Добавь личную запись. Приложение не подставит температуру или другие показатели автоматически.")
                            } else {
                                WeatherEmptyState("Наблюдения не найдены", "Поиск или фильтры скрывают сохранённые записи.") {
                                    DikoraSecondaryButton(onClick = ::resetDiaryFilters) { Text("Сбросить поиск и фильтры") }
                                }
                            }
                        }
                        val focusedRow = visible.singleOrNull { it.id == focusedObservationId }
                        focusedRow?.let { Text("Открыто из DALVETER AI · ${formatWeatherTime(it.observedAt)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                        visible.sortedBy { if (it.id == focusedObservationId) 0 else 1 }.take(diaryLimit).forEach { row ->
                            WeatherObservationCard(row, onEdit = { openObservationEditor(row) }, onDelete = { deleteTarget = row }, onFavorite = {
                                applyWrite(repository.setObservationFavorite(row.id, !row.isFavorite, row), { snapshot = it })
                            }, onOpenOuting = { row.outingId?.let { outingFilter = it; selectedSection = WeatherSection.OUTINGS } })
                        }
                        if (visible.size > diaryLimit) {
                            TextButton(onClick = { diaryLimit += 30 }) { Text("Показать ещё · ${visible.size - diaryLimit}") }
                        }
                    }
                }
                WeatherSection.OUTINGS -> {
                    WeatherSectionHeading("Погода на выездах", "Связь хранится отдельно от JOURNAL и использует стабильный ID выезда.")
                    val outingMenu = remember { mutableStateOf(false) }
                    OutlinedButton(onClick = { outingMenu.value = true }, modifier = Modifier.fillMaxWidth()) { Text(selectedOuting?.let { "Выезд: ${it.title}" } ?: "Выбрать выезд") }
                    DropdownMenu(expanded = outingMenu.value, onDismissRequest = { outingMenu.value = false }) {
                        DropdownMenuItem(text = { Text("Все выезды") }, onClick = { outingFilter = null; outingMenu.value = false })
                        outings.forEach { outing -> DropdownMenuItem(text = { Text("${outing.title} · ${outing.status.label}", maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { outingFilter = outing.id; outingMenu.value = false }) }
                    }
                    val outingRows = rows.filter { outingFilter == null || it.outingId == outingFilter }
                    if (selectedOuting != null) Text("${selectedOuting.kind.label} · ${formatWeatherTime(selectedOuting.startedAt)} · ${selectedOuting.status.label}", modifier = Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { openObservationEditor() }, enabled = selectedOuting != null, modifier = Modifier.fillMaxWidth()) { DalveterAssetIcon(R.drawable.dv_action_add); Spacer(Modifier.width(6.dp)); Text("Добавить наблюдение к выезду") }
                    if (outingRows.isEmpty()) WeatherEmptyState("Связанных погодных записей нет", "Погода не добавляется в выезд автоматически. Создай запись вручную, чтобы она получила этот ID выезда.")
                    outingRows.forEach { row -> WeatherObservationCard(row, onEdit = { openObservationEditor(row) }, onDelete = { deleteTarget = row }, onFavorite = { applyWrite(repository.setObservationFavorite(row.id, !row.isFavorite, row), { snapshot = it }) }, onOpenOuting = {}) }
                    selectedPlan?.let { plan ->
                        Spacer(Modifier.height(14.dp))
                        WeatherSectionHeading("Наблюдения по плану", "Только пользовательские записи с тем же MAP ID и в интервале плана")
                        val end = plan.startsAt + plan.durationMinutes * 60_000L
                        val planRows = rows.filter { row -> plan.placeId != null && row.mapPlaceId == plan.placeId && row.observedAt in plan.startsAt..end }
                        if (planRows.isEmpty()) Text("Для этого места и периода сохранённых наблюдений нет. Прогноз не подключён.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        planRows.forEach { WeatherObservationCard(it, onEdit = { openObservationEditor(it) }, onDelete = { deleteTarget = it }, onFavorite = { applyWrite(repository.setObservationFavorite(it.id, !it.isFavorite, it), { snapshot = it }) }, onOpenOuting = { it.outingId?.let { id -> outingFilter = id } }) }
                    }
                }
                WeatherSection.PLACES -> {
                    WeatherSectionHeading("Избранные и недавние места", "MAP-связи хранят stable ID отдельно; приватность и запись MAP не меняются.")
                    if (places.isEmpty()) WeatherEmptyState("Места не выбраны", "Выбери место из MAP, введи населённый пункт вручную или запроси GPS по нажатию.")
                    if (mapLoadError != null) Text("Не удалось загрузить MAP: $mapLoadError", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    if (confirmedMapPlaces.size != mapPlaces.size) Text("Некоторые записи MAP исключены из выбора: повторяющиеся ID или неверные координаты.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    if (confirmedMapPlaces.isNotEmpty()) {
                        Text("СОХРАНЁННЫЕ МЕСТА MAP", modifier = Modifier.padding(top = 8.dp, bottom = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        confirmedMapPlaces.forEach { mapPlace ->
                            OutlinedButton(onClick = {
                                supersedeGpsSelection()
                                applyWrite(repository.saveMapPlace(mapPlace.name, mapPlace.id, mapPlace.latitude, mapPlace.longitude)) { updated ->
                                    snapshot = updated
                                    selectedLocationId = updated.locations.singleOrNull { it.mapPlaceId == mapPlace.id }?.id
                                }
                            }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) { Text("${mapPlace.name} · выбрать", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                    val observationCounts = remember(rows, places) {
                        ru.dikora.app.data.weather.weatherDiaryLocationCounts(rows, places)
                    }
                    places.sortedWith(compareByDescending<WeatherLocation> { it.isFavorite }.thenByDescending { it.lastUsedAt }).forEach { location ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.padding(13.dp)) {
                                Text(location.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(location.mapPlaceId?.let { "Связь с MAP ID: $it" } ?: if (location.latitude != null) "Одноразовая GPS-точка · координаты только в WEATHER" else "Ручное название · без геокодирования", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Наблюдений: ${observationCounts[location.id] ?: 0} · последнее использование: ${formatWeatherTime(location.lastUsedAt)}", style = MaterialTheme.typography.labelSmall)
                                Row {
                                    TextButton(onClick = {
                                        supersedeGpsSelection()
                                        applyWrite(repository.selectSavedLocation(
                                            location, allowGpsRecencyAdvance = gpsWritingPlaceId == location.id
                                        )) { updated ->
                                            snapshot = updated
                                            selectedLocationId = location.id
                                            selectedSection = WeatherSection.NOW
                                        }
                                    }) { Text("Выбрать") }
                                    TextButton(onClick = { applyWrite(repository.setLocationFavorite(location.id, !location.isFavorite, location), { snapshot = it }) }) { Text(if (location.isFavorite) "Убрать из избранного" else "В избранное") }
                                    TextButton(onClick = { deleteLocationTarget = location }) { Text("Забыть") }
                                    location.mapPlaceId?.let { id -> TextButton(onClick = { onOpenMapPlace(id) }) { Text("Открыть MAP") } }
                                }
                            }
                        }
                    }
                    Text("Места, выбранные для WEATHER, не создают MAP-точек и не меняют их приватность.", modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                WeatherSection.HISTORY -> {
                    WeatherSectionHeading("История наблюдений", "Аналитика только по пользовательским записям; пропущенные поля не считаются нулями.")
                    WeatherDiaryStats(rows)
                    WeatherObservationAnalyticsPanel(rows)
                    val monthCounts = rows.groupBy { Instant.ofEpochMilli(it.observedAt).atZone(ZoneId.systemDefault()).toLocalDate().withDayOfMonth(1) }.toSortedMap()
                    if (monthCounts.isEmpty()) WeatherEmptyState("История пока пуста", "Когда появятся записи, здесь будут только счётчики сохранённых наблюдений.")
                    monthCounts.forEach { (month, monthRows) ->
                        val temps = monthRows.mapNotNull(WeatherObservation::temperatureC)
                        Card(Modifier.fillMaxWidth().padding(vertical = 3.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.padding(12.dp)) {
                                Text(month.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))).replaceFirstChar { it.titlecase(Locale("ru")) }, fontWeight = FontWeight.Bold)
                                Text("Записей: ${monthRows.size} · температур введено: ${temps.size}${if (temps.isEmpty()) "" else " · диапазон ${formatNumber(temps.minOrNull())}…${formatNumber(temps.maxOrNull())} °C"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Записей с осадками: ${monthRows.count { it.precipitationMm != null }} · наблюдений с ветром: ${monthRows.count { it.windSpeedMps != null }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.CenterHorizontally))
    }

    if (showNamedPlaceForm) NamedWeatherPlaceDialog(
        onDismiss = { showNamedPlaceForm = false },
        onSave = { name ->
            supersedeGpsSelection()
            applyWrite(repository.saveNamedPlace(name)) { updated ->
                snapshot = updated
                selectedLocationId = updated.locations.firstOrNull {
                    it.mapPlaceId == null && it.latitude == null && it.name.equals(name.trim(), true)
                }?.id
                showNamedPlaceForm = false
            }
        }
    )
    if (showObservationForm) WeatherObservationDialog(
        initial = observationToEdit,
        locations = places,
        mapPlaces = confirmedMapPlaces,
        outings = outings,
        initialOutingId = selectedOuting?.id ?: initialOutingId?.takeIf { id -> outings.any { it.id == id } },
        defaultLocation = selectedLocation,
        photoFileName = observationPhoto,
        onPhotoChange = { observationPhoto = it },
        onPickPhoto = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onDiscardPhoto = { file -> repository.discardPhoto(file) },
        onDismiss = {
            showObservationForm = false
            observationPhoto?.takeIf { it != observationToEdit?.photoFileName }?.let(repository::discardPhoto)
            observationToEdit = null
            observationPhoto = null
        },
        onSave = { draft ->
            val result = repository.saveObservation(draft, expectedUpdatedAt = observationToEdit?.updatedAt)
            when (result) {
                is WeatherWriteResult.Updated -> {
                    snapshot = result.snapshot
                    showObservationForm = false
                    observationToEdit = null
                    observationPhoto = null
                    null
                }
                is WeatherWriteResult.Failure -> result.message
            }
        }
    )
    deleteLocationTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteLocationTarget = null },
            title = { Text("Забыть место WEATHER?") },
            text = { Text("Локальная карточка места и кэш прогноза будут удалены. Сохранённые наблюдения защищены и не будут удалены.") },
            confirmButton = {
                TextButton(onClick = {
                    supersedeGpsSelection()
                    applyWrite(repository.forgetLocation(target.id, target)) {
                        snapshot = it
                        if (selectedLocationId == target.id) selectedLocationId = null
                        deleteLocationTarget = null
                    }
                }) { Text("Забыть") }
            },
            dismissButton = { TextButton(onClick = { deleteLocationTarget = null }) { Text("Отмена") } }
        )
    }
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Удалить погодную запись?") },
            text = { Text("Личная запись будет удалена с устройства. Это действие нельзя отменить.") },
            confirmButton = { TextButton(onClick = { applyWrite(repository.deleteObservation(target.id, target), { snapshot = it; deleteTarget = null }) }) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Отмена") } }
        )
    }
}

private fun forecastStatusDetail(
    result: WeatherForecastResult.Available,
    status: WeatherDataStatus,
    now: Long,
    pilotTime: WeatherPilotTimeLabels? = null,
): String = buildString {
    result.fallback?.let { appendLine(it.label) }
    if (result.fromCache) append("Локальный кэш · ")
    append("Источник: ${result.forecast.sourceName} · получено ${forecastTimestampLabel(result.forecast.fetchedAt, pilotTime)}")
    append(" · ${forecastValidityLabel(result.forecast, status, now, pilotTime)} · ${result.forecast.attribution}")
}

@Composable
internal fun PilotForecastReadings(
    available: WeatherForecastResult.Available,
    pilotNow: Long,
    center: MetRegionCenters.Center? = null,
    deviceZone: ZoneId = ZoneId.systemDefault(),
) {
    if (available.forecast.fetchedAt > pilotNow) {
        StatusCard(WeatherDataStatus.UNAVAILABLE,
            "Время получения прогноза ещё не наступило по часам устройства. Проверь дату и время.")
    } else {
        val status = available.forecast.status(pilotNow)
        if (status == WeatherDataStatus.STALE) {
            Text(WeatherDataStatus.STALE.label, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold)
        }
        val pilotTime = WeatherPilotTimeLabels.forPilotCity(center, available.forecast, deviceZone)
        Text(pilotTime.basis.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val sample = available.forecast.nearbySample(pilotNow)
        val point = sample?.point
            ?: available.forecast.hourly.lastOrNull { it.time <= pilotNow && forecastPointHasData(it) }
        val canonicalChrome=weatherSwissCanonicalChromeOrNull()
        if(sample!=null && canonicalChrome!=null) {
            WeatherSwissNowEditorial(sample.point,available.forecast,pilotNow,canonicalChrome,::formatNumber,
                timestamp=pilotTime::formatCompact,tagPrefix="weather-swiss-pilot-now-")
        } else point?.let { WeatherForecastPointCard(it, fullWidthTemperature = true, pilotTime = pilotTime) }
        PilotForecastSource(available, status, pilotNow, pilotTime)
    }
}

@Composable
private fun PilotForecastSource(
    result: WeatherForecastResult.Available,
    status: WeatherDataStatus,
    now: Long,
    pilotTime: WeatherPilotTimeLabels,
) {
    var expanded by remember(result.forecast.locationId) { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
        val action = if (expanded) "Скрыть детали" else "Сроки и лицензия"
        Text("Источник: MET Norway / CC BY 4.0 · $action")
    }
    if (expanded) {
        Text(forecastStatusDetail(result, status, now, pilotTime), style = MaterialTheme.typography.bodyMedium)
    }
}

private data class ForecastRead(val result: WeatherForecastResult?, val refreshing: Boolean = false, val completedRefresh: Int? = null)

@Composable
private fun rememberForecast(repository: WeatherRepository, location: WeatherLocation, refresh: Int): ForecastRead {
    val requestKey = listOf(location.id, location.mapPlaceId, location.latitude, location.longitude, location.name)
    // Keep the current place's last result while it refreshes, never across a location change.
    var completed by remember(repository, requestKey) { mutableStateOf<Pair<Int, WeatherForecastResult>?>(null) }
    LaunchedEffect(repository, requestKey, refresh) {
        val result = withContext(Dispatchers.IO) {
            // A new place/entry always starts at zero; only the refresh button advances it.
            if (refresh == 0) repository.readStoredForecast(location)
            else repository.fetchForecast(location, explicitRecheck = true)
        }
        completed = refresh to result
    }
    return ForecastRead(completed?.second, refreshing = completed?.first != refresh, completedRefresh = completed?.first)
}

/** Paired date filters keep symmetric controls; compact text uses a readable vertical stack. */
@Composable
private fun WeatherDiaryDateControls(
    fromLabel: String,
    toLabel: String,
    onFrom: () -> Unit,
    onTo: () -> Unit,
    onReset: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale
        val stacked = maxWidth < 320.dp || !fontScale.isFinite() || fontScale <= 0f || fontScale >= 1.3f
        if (stacked) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WeatherDiaryDateButton(fromLabel, onFrom, Modifier.fillMaxWidth())
                WeatherDiaryDateButton(toLabel, onTo, Modifier.fillMaxWidth())
                TextButton(onClick = onReset, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)) {
                    Text("Сбросить", textAlign = TextAlign.Center)
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                WeatherDiaryDateButton(fromLabel, onFrom, Modifier.weight(1f).fillMaxHeight())
                WeatherDiaryDateButton(toLabel, onTo, Modifier.weight(1f).fillMaxHeight())
                TextButton(onClick = onReset, modifier = Modifier.fillMaxHeight().heightIn(min = DikoraTokens.touchTarget)) {
                    Text("Сбросить", textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun WeatherDiaryDateButton(label: String, onClick: () -> Unit, modifier: Modifier) {
    OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = DikoraTokens.touchTarget)) {
        Text(label, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CurrentLocationCard(
    places: List<WeatherLocation>,
    selectedLocation: WeatherLocation?,
    menuOpen: Boolean,
    onMenu: () -> Unit,
    onMenuDismiss: () -> Unit,
    onSelect: (WeatherLocation) -> Unit
) {
    Box {
        OutlinedButton(onClick = onMenu, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            DalveterAssetIcon(R.drawable.dv_action_location_target); Spacer(Modifier.width(7.dp)); Text(selectedLocation?.name ?: "Выбрать место", modifier = Modifier.weight(1f))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = onMenuDismiss) {
            places.forEach { place -> DropdownMenuItem(text = { Text(place.name) }, onClick = { onSelect(place) }) }
            if (places.isEmpty()) DropdownMenuItem(text = { Text("Сначала выбери или добавь место ниже") }, onClick = {}, enabled = false)
        }
    }
}

@Composable
private fun weatherCardShape() = if (LocalDalveterAppearanceSettings.current.cardShape == AppearanceCardShape.ROUNDED) {
    DikoraTokens.cardRadiusLarge
} else {
    DikoraTokens.cardRadius
}

@Composable
private fun weatherPanelPadding(normal: Dp): Dp =
    if (LocalDalveterAppearanceSettings.current.density == AppearanceDensity.COMPACT) normal - 2.dp else normal

/** Read-only visual chrome. Semantic status panels and diary actions stay on opaque solid cards. */
@Composable
private fun WeatherPresentationCard(
    modifier: Modifier,
    allowGlass: Boolean = true,
    swissForecastPanel: Boolean = false,
    canonicalAnalysisPanel: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val appearance = LocalDalveterAppearanceSettings.current
    val colors = MaterialTheme.colorScheme
    val shape = weatherCardShape()
    // Only read-only presentation panels opt into the new finish. Editable
    // diary cards keep their original, explicit control boundaries.
    val premiumPanel = allowGlass && isDalveterPremiumAppearance(appearance)
    val finish = when (appearance.glassMode) {
        AppearanceGlassMode.OFF -> DalveterGlassFinish.OFF
        AppearanceGlassMode.FROST -> DalveterGlassFinish.FROST
        AppearanceGlassMode.CLEAR -> DalveterGlassFinish.CLEAR
    }
    val swiss = if (allowGlass && swissForecastPanel) weatherSwissEditorialTokensOrNull() else null
    val canonicalAnalysis = if (allowGlass && canonicalAnalysisPanel) weatherSwissCanonicalChromeOrNull() else null
    if (canonicalAnalysis != null) {
        Card(
            modifier = modifier,
            shape = RoundedCornerShape(0.dp),
            colors = CardDefaults.cardColors(containerColor = canonicalAnalysis.canvas, contentColor = canonicalAnalysis.ink),
            border = BorderStroke(1.dp, canonicalAnalysis.rule),
            content = content,
        )
    } else if (swiss != null) {
        Card(
            modifier = modifier.testTag("weather-swiss-real-point"),
            shape = RoundedCornerShape(0.dp),
            colors = CardDefaults.cardColors(containerColor = swiss.panel, contentColor = swiss.ink),
            border = BorderStroke(1.dp, swiss.divider),
            content = content,
        )
    } else if (allowGlass && finish != DalveterGlassFinish.OFF && appearance.glassIntensity > 0) {
        DalveterGlassChrome(
            modifier = modifier,
            shape = shape,
            containerColor = colors.surface,
            // Neutral secondary text is the limiting text role on these read-only cards.
            contentColor = colors.onSurfaceVariant,
            outlineColor = colors.outlineVariant,
            backdropColor = colors.background,
            glassMode = finish,
            intensity = appearance.glassIntensity,
            softDecorativeRim = premiumPanel
        ) {
            CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
                Column(Modifier.fillMaxWidth(), content = content)
            }
        }
    } else if (premiumPanel) {
        // A quiet tonal rim is decorative, not a clickable/control boundary.
        // Keep all text on the same opaque surface and reserve no extra space
        // for the shadow; the existing outer card spacing remains unchanged.
        Card(
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = colors.surface, contentColor = colors.onSurface),
            border = BorderStroke(1.dp, colors.surfaceContainerHighest),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            content = content
        )
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = colors.surface, contentColor = colors.onSurface),
            border = BorderStroke(1.dp, colors.outlineVariant),
            content = content
        )
    }
}

@Composable
private fun StatusCard(status: WeatherDataStatus, detail: String, canonicalCurrent:Boolean=false) {
    val colors = MaterialTheme.colorScheme
    val unavailable = status == WeatherDataStatus.ERROR || status == WeatherDataStatus.UNAVAILABLE || status == WeatherDataStatus.NOT_CONFIGURED
    val canonicalChrome=weatherSwissCanonicalChromeOrNull()?.takeIf{unavailable || (canonicalCurrent && status==WeatherDataStatus.CURRENT)}
    val (container, textColor) = if (canonicalChrome!=null) canonicalChrome.canvas to canonicalChrome.ink else when (status) {
        WeatherDataStatus.CURRENT -> colors.secondaryContainer to colors.onSecondaryContainer
        WeatherDataStatus.STALE -> colors.tertiaryContainer to colors.onTertiaryContainer
        WeatherDataStatus.ERROR, WeatherDataStatus.UNAVAILABLE, WeatherDataStatus.NOT_CONFIGURED ->
            colors.errorContainer to colors.onErrorContainer
    }
    Card(Modifier.fillMaxWidth(), shape = if(canonicalChrome!=null) RoundedCornerShape(0.dp) else weatherCardShape(),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = textColor),
        border = canonicalChrome?.let { BorderStroke(1.dp,if(unavailable)it.functionalRed else it.rule) }) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DalveterAssetIcon(if (unavailable || status == WeatherDataStatus.STALE) R.drawable.dv_action_warning else R.drawable.dv_action_info, tint = if(canonicalChrome!=null && unavailable)canonicalChrome.functionalRed else textColor)
                Text(status.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = textColor, modifier = Modifier.weight(1f))
            }
            Text(detail, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = textColor)
        }
    }
}

@Composable
private fun WeatherSectionHeading(title: String, subtitle: String) {
    val swiss = weatherSwissEditorialTokensOrNull()
    if (swiss != null) {
        WeatherSwissSectionHeading(title, subtitle, swiss)
        return
    }
    Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp)) {
        Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WeatherEmptyState(title: String, body: String, action: (@Composable () -> Unit)? = null) = DikoraIllustratedEmptyState(
    title = title,
    body = body,
    assetPath = "visual/dv_state_empty_weather.webp",
    fallbackIcon = Icons.Rounded.Cloud,
    modifier = Modifier.padding(vertical = DikoraTokens.spaceSmall),
    action = action
)

@Composable
internal fun WeatherForecastPointCard(
    point: ru.dikora.app.data.weather.WeatherForecastPoint,
    fullWidthTemperature: Boolean = false,
    pilotTime: WeatherPilotTimeLabels? = null,
) {
    val swiss = weatherSwissEditorialTokensOrNull()
    val temperatureStyle = if (swiss != null) MaterialTheme.typography.headlineMedium.copy(
        fontSize = if (fullWidthTemperature) 54.sp else 32.sp,
        lineHeight = if (fullWidthTemperature) 60.sp else 38.sp,
    ) else MaterialTheme.typography.headlineMedium
    val temperatureWeight = if (swiss != null) FontWeight.Black else FontWeight.Bold
    WeatherPresentationCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), swissForecastPanel = true) {
        Column(Modifier.padding(weatherPanelPadding(12.dp))) {
            Text(forecastTimestampLabel(point.time, pilotTime), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            point.temperatureC?.let { temperature ->
                if (fullWidthTemperature) {
                    Text("Температура", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${formatNumber(temperature)} °C",
                        modifier = Modifier.fillMaxWidth(),
                        style = temperatureStyle,
                        fontWeight = temperatureWeight,
                        color = swiss?.ink ?: MaterialTheme.colorScheme.onSurface,
                    )
                } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WeatherMetricBadge(R.drawable.dv_weather_metric_temperature)
                    Column(Modifier.weight(1f)) {
                        Text("${formatNumber(temperature)} °C", modifier = Modifier.fillMaxWidth(), style = temperatureStyle, fontWeight = temperatureWeight, color = swiss?.ink ?: MaterialTheme.colorScheme.onSurface)
                        Text("Температура", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            val known = buildList {
                point.feelsLikeC?.let { add(R.drawable.dv_weather_metric_feels_like to "Ощущается как: ${formatNumber(it)} °C") }
                point.precipitationProbabilityPercent?.let { add(R.drawable.dv_weather_metric_precipitation to "Вероятность осадков: $it%") }
                point.precipitationMm?.let { add(R.drawable.dv_weather_metric_precipitation to "Осадки: ${formatNumber(it)} мм") }
                point.precipitationNext6hMm?.let { add(R.drawable.dv_weather_metric_precipitation to weatherSixHourPrecipitationLabel(it)) }
                point.windSpeedMps?.let { add(R.drawable.dv_weather_condition_wind to "Ветер: ${formatNumber(it)} м/с${point.windDirectionDegrees?.let { angle -> " · $angle°" }.orEmpty()}") }
                if (point.windSpeedMps == null) point.windDirectionDegrees?.let { add(R.drawable.dv_weather_condition_wind to "Направление ветра: $it°") }
                point.windGustMps?.let { add(R.drawable.dv_weather_condition_gusts to "Порывы: ${formatNumber(it)} м/с") }
                point.humidityPercent?.let { add(R.drawable.dv_weather_metric_humidity to "Влажность: $it%") }
                point.pressureHpa?.let { add(R.drawable.dv_weather_metric_pressure to "Давление: ${formatNumber(it)} гПа") }
                point.cloudCoverPercent?.let { add(R.drawable.dv_weather_metric_cloud_cover to "Облачность: $it%") }
                point.visibilityKm?.let { add(R.drawable.dv_weather_metric_visibility to "Видимость: ${formatNumber(it)} км") }
                point.sunriseAt?.let { add(R.drawable.dv_weather_condition_sunrise to "Восход: ${forecastTimestampLabel(it, pilotTime)}") }
                point.sunsetAt?.let { add(R.drawable.dv_weather_condition_sunset to "Закат: ${forecastTimestampLabel(it, pilotTime)}") }
            }
            if (known.isEmpty() && point.temperatureC == null) Text("Источник не предоставил значений для этой точки времени.", modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else known.forEach { (icon, label) -> WeatherMetricRow(icon, label) }
        }
    }
}

@Composable
private fun WeatherMetricBadge(icon: Int) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.primaryContainer, shape = DikoraTokens.controlRadius, modifier = Modifier.size(32.dp)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            DalveterAssetIcon(icon, Modifier.size(20.dp), tint = colors.onPrimaryContainer)
        }
    }
}

@Composable
private fun WeatherMetricRow(icon: Int, label: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WeatherMetricBadge(icon)
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WeatherTemperatureChart(points: List<ru.dikora.app.data.weather.WeatherForecastPoint>) {
    // index-aware: null temperature/missing rows must break the line, not be bridged (§13).
    val series = remember(points) {
        points.mapIndexedNotNull { index, point ->
            val t = point.temperatureC ?: return@mapIndexedNotNull null
            Triple(index, point.time, t)
        }
    }
    if (series.size < 2) return
    val segments = remember(series) {
        val out = mutableListOf<List<Triple<Int, Long, Double>>>()
        var current = mutableListOf(series.first())
        for (i in 1 until series.size) {
            val prev = series[i - 1]
            val now = series[i]
            val indexGap = now.first - prev.first
            val timeGapMs = now.second - prev.second
            val expectedGapMs = (series.getOrNull(1)!!.second - series[0].second).coerceAtLeast(60_000L)
            if (indexGap > 1 || timeGapMs > expectedGapMs * 3) {
                out.add(current)
                current = mutableListOf(now)
            } else {
                current.add(now)
            }
        }
        out.add(current)
        out.filter { it.size >= 2 }
    }
    if (segments.none { it.size >= 2 }) return
    val temps = series.map { it.third }
    val minTemp = temps.min()
    val maxTemp = temps.max()
    val range = (maxTemp - minTemp).coerceAtLeast(1.0)
    val color = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.surfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
    WeatherPresentationCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), canonicalAnalysisPanel = true) {
        Column(Modifier.padding(weatherPanelPadding(12.dp))) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeatherMetricBadge(R.drawable.dv_weather_metric_temperature)
                Text("Температура", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f))
            }
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .padding(top = 6.dp)
                    .clip(DikoraTokens.controlRadius)
                    .semantics { contentDescription = "График температуры: от ${"%.1f".format(minTemp)} до ${"%.1f".format(maxTemp)} градусов, ${series.size} значений" }
            ) {
                drawRect(background)
                val left = 8.dp.toPx()
                val usableWidth = size.width - left * 2
                val usableHeight = size.height - 12.dp.toPx()
                // Unlabelled guides are a visual aid, not additional forecast samples.
                listOf(0f, 0.5f, 1f).forEach { fraction ->
                    val y = 6.dp.toPx() + usableHeight * fraction
                    drawLine(grid, Offset(left, y), Offset(size.width - left, y), strokeWidth = 1.dp.toPx())
                }
                val tMin = series.first().second
                val tMax = series.last().second
                val span = (tMax - tMin).coerceAtLeast(1L)
                segments.forEach { segment ->
                    val path = Path()
                    segment.forEachIndexed { index, (_, millis, temperature) ->
                        val fraction = ((millis - tMin).toDouble() / span.toDouble()).toFloat().coerceIn(0f, 1f)
                        val x = left + usableWidth * fraction
                        val y = 6.dp.toPx() + usableHeight * (1f - ((temperature - minTemp) / range).toFloat())
                        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        if (series.size <= 16) drawCircle(color, radius = 2.5.dp.toPx(), center = Offset(x, y))
                    }
                    drawPath(path, color = color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                }
            }
            // Give each range label the entire card width, including at 200% font scale.
            Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("мин ${"%.1f".format(minTemp)}°C", modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("макс ${"%.1f".format(maxTemp)}°C", modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("График по данным источника; пропуски не восполняются.", modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun windFromLabel(degrees: Int): String {
    val d = ((degrees % 360) + 360) % 360
    return when (d) {
        in 338..360, in 0..22 -> "с С"
        in 23..67 -> "с СВ"
        in 68..112 -> "с В"
        in 113..157 -> "с ЮВ"
        in 158..202 -> "с Ю"
        in 203..247 -> "с ЮЗ"
        in 248..292 -> "с З"
        else -> "с СЗ"
    }
}

@Composable
private fun WindIndicatorCard(points: List<ru.dikora.app.data.weather.WeatherForecastPoint>) {
    val current = remember(points) {
        points.firstOrNull { it.windSpeedMps != null }
    }
    if (current == null) {
        WeatherPresentationCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), canonicalAnalysisPanel = true) {
            Column(Modifier.padding(weatherPanelPadding(12.dp))) {
                Text("Ветер", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Нет данных о ветре в этом прогнозе — значение не подставляется.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        return
    }
    val speed = current.windSpeedMps
    val from = current.windDirectionDegrees
    val gust = current.windGustMps
    // Метеорологическое направление = откуда дует (wind_from_direction);
    // стрелка показывает КУДА дует (from + 180°).
    val towardDegrees = from?.let { ((it + 180) % 360 + 360) % 360 }
    val color = MaterialTheme.colorScheme.primary
    val compass = MaterialTheme.colorScheme.surfaceVariant
    val compassRim = MaterialTheme.colorScheme.outlineVariant
    val textColor = MaterialTheme.colorScheme.onSurface
    val description = buildString {
        append("Ветер ")
        if (from != null) append("с ${windFromLabel(from).removePrefix("с ")} (${from}°), ") else append("направление неизвестно, ")
        if (speed != null) append("${"%.1f".format(speed)} м/с") else append("скорость неизвестна")
        if (gust != null) append(", порывы до ${"%.1f".format(gust)} м/с")
    }
    WeatherPresentationCard(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.padding(weatherPanelPadding(12.dp)), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Canvas(Modifier.size(64.dp)) {
                drawCircle(compass, radius = size.minDimension / 2f)
                drawCircle(compassRim, radius = size.minDimension / 2f - 0.5.dp.toPx(), style = Stroke(width = 1.dp.toPx()))
                if (towardDegrees != null) {
                    val angle = Math.toRadians(towardDegrees.toDouble())
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val len = size.minDimension / 2f - 6.dp.toPx()
                    // Стрелка «куда дует»: 0° = север сверху, поворот по часовой.
                    val dx = (Math.sin(angle) * len).toFloat()
                    val dy = -(Math.cos(angle) * len).toFloat()
                    drawLine(color, Offset(cx, cy), Offset(cx + dx, cy + dy), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(color, radius = 4.dp.toPx(), center = Offset(cx + dx, cy + dy))
                } else {
                    drawCircle(color.copy(alpha = 0.35f), radius = 6.dp.toPx(), center = Offset(size.width / 2f, size.height / 2f))
                }
            }
            Column(Modifier.weight(1f)) {
                Text("Ветер", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(description, style = MaterialTheme.typography.bodyMedium, color = textColor)
                Text(
                    if (from != null) "Стрелка — направление движения; румб — откуда дует."
                    else "Направление отсутствует — не отображается.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WeatherObservationCard(
    row: WeatherObservation,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onFavorite: () -> Unit,
    onOpenOuting: () -> Unit
) {
    WeatherPresentationCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), allowGlass = false) {
        Column(Modifier.padding(weatherPanelPadding(13.dp))) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(row.locationName.ifBlank { "Место не указано" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(formatWeatherTime(row.observedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onFavorite, modifier = Modifier.size(DikoraTokens.touchTarget)) { Icon(if (row.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = if (row.isFavorite) "Убрать из избранного" else "В избранное") }
            }
            val metrics = buildList {
                row.temperatureC?.let { add(R.drawable.dv_weather_metric_temperature to "Температура: ${formatNumber(it)} °C") }
                row.feelsLikeC?.let { add(R.drawable.dv_weather_metric_feels_like to "Ощущается: ${formatNumber(it)} °C") }
                row.windSpeedMps?.let { add(R.drawable.dv_weather_condition_wind to "Ветер: ${formatNumber(it)} м/с${row.windDirectionDegrees?.let { angle -> " · $angle°" }.orEmpty()}") }
                row.precipitationMm?.let { add(R.drawable.dv_weather_metric_precipitation to "Осадки: ${formatNumber(it)} мм") }
                row.cloudCoverPercent?.let { add(R.drawable.dv_weather_metric_cloud_cover to "Облачность: $it%") }
                row.pressureHpa?.let { add(R.drawable.dv_weather_metric_pressure to "Давление: ${formatNumber(it)} гПа") }
                row.humidityPercent?.let { add(R.drawable.dv_weather_metric_humidity to "Влажность: $it%") }
                row.visibilityKm?.let { add(R.drawable.dv_weather_metric_visibility to "Видимость: ${formatNumber(it)} км") }
            }
            if (metrics.isEmpty()) Text("Показатели не заполнены", style = MaterialTheme.typography.bodySmall)
            else metrics.forEach { (icon, label) -> WeatherMetricRow(icon, label) }
            if (row.comment.isNotBlank()) Text(row.comment, modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodyMedium)
            Text("${row.kind.label} · не официальное измерение и не прогноз", modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            row.photoFileName?.let { Text("Прикреплено локальное фото", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onEdit, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { DalveterAssetIcon(R.drawable.dv_action_edit); Spacer(Modifier.width(6.dp)); Text("Изменить") }
                TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { DalveterAssetIcon(R.drawable.dv_action_trash); Spacer(Modifier.width(6.dp)); Text("Удалить") }
                if (row.outingId != null) TextButton(onClick = onOpenOuting, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { Text("Связанный выезд") }
            }
        }
    }
}

@Composable
private fun WeatherDiaryStats(rows: List<WeatherObservation>) {
    val temperatures = rows.mapNotNull(WeatherObservation::temperatureC)
    WeatherPresentationCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Column(Modifier.padding(weatherPanelPadding(12.dp))) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeatherMetricBadge(R.drawable.dv_action_calendar)
                Text("Только сохранённые пользовательские данные", style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
            Text("Записей: ${rows.size} · температур: ${temperatures.size} · с указанными осадками: ${rows.count { it.precipitationMm != null }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (temperatures.isNotEmpty()) Text("Диапазон введённых температур: ${formatNumber(temperatures.minOrNull())}…${formatNumber(temperatures.maxOrNull())} °C", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun NamedWeatherPlaceDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Населённый пункт") },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it.take(180) }, label = { Text("Название") }, singleLine = true)
                Text("Название сохраняется локально и не геокодируется. Без координат прогноз недоступен.", modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onSave(name) }, enabled = name.isNotBlank()) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeatherObservationDialog(
    initial: WeatherObservation?,
    locations: List<WeatherLocation>,
    mapPlaces: List<PlaceEntry>,
    outings: List<OutingEntity>,
    initialOutingId: String?,
    defaultLocation: WeatherLocation?,
    photoFileName: String?,
    onPhotoChange: (String?) -> Unit,
    onPickPhoto: () -> Unit,
    onDiscardPhoto: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (WeatherObservation) -> String?
) {
    val now = remember(initial?.id) { initial?.observedAt ?: System.currentTimeMillis() }
    var observedAt by remember(initial?.id) { mutableStateOf(now) }
    // A missing link in an existing observation is saved data, not a request to use context defaults.
    var mapPlaceId by remember(initial?.id, initial?.mapPlaceId, defaultLocation?.id) {
        mutableStateOf(if (initial == null) defaultLocation?.mapPlaceId else initial.mapPlaceId)
    }
    var locationName by remember(initial?.id, defaultLocation?.id) { mutableStateOf(initial?.locationName ?: defaultLocation?.name.orEmpty()) }
    var outingId by remember(initial?.id, initialOutingId) {
        mutableStateOf(if (initial == null) initialOutingId else initial.outingId)
    }
    var kind by remember(initial?.id, initialOutingId) { mutableStateOf(initial?.kind ?: if (initialOutingId != null) WeatherObservationKind.OUTING_ACTUAL else WeatherObservationKind.MANUAL) }
    var kindMenu by remember { mutableStateOf(false) }
    var temperature by remember(initial?.id) { mutableStateOf(initial?.temperatureC?.toString().orEmpty()) }
    var feelsLike by remember(initial?.id) { mutableStateOf(initial?.feelsLikeC?.toString().orEmpty()) }
    var wind by remember(initial?.id) { mutableStateOf(initial?.windSpeedMps?.toString().orEmpty()) }
    var windDirection by remember(initial?.id) { mutableStateOf(initial?.windDirectionDegrees?.toString().orEmpty()) }
    var precipitation by remember(initial?.id) { mutableStateOf(initial?.precipitationMm?.toString().orEmpty()) }
    var cloud by remember(initial?.id) { mutableStateOf(initial?.cloudCoverPercent?.toString().orEmpty()) }
    var pressure by remember(initial?.id) { mutableStateOf(initial?.pressureHpa?.toString().orEmpty()) }
    var humidity by remember(initial?.id) { mutableStateOf(initial?.humidityPercent?.toString().orEmpty()) }
    var visibility by remember(initial?.id) { mutableStateOf(initial?.visibilityKm?.toString().orEmpty()) }
    var comment by remember(initial?.id) { mutableStateOf(initial?.comment.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var placeMenu by remember { mutableStateOf(false) }
    var outingMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var invalidObservationTime by remember(initial?.id) { mutableStateOf(false) }
    fun applyObservationTime(selected: LocalDateTime, zone: ZoneId) {
        val resolved = resolveWeatherObservationTime(observedAt, selected, zone)
        invalidObservationTime = resolved == null
        resolved?.let { observedAt = it }
    }
    fun optionalDouble(value: String, label: String): Double? {
        val trimmed = value.trim()
        if (value.length > WEATHER_NUMBER_INPUT_LIMIT) throw IllegalArgumentException("Поле «$label» слишком длинное.")
        if (trimmed.isEmpty()) return null
        return trimmed.takeIf(weatherDecimalInput::matches)?.replace(',', '.')?.toDoubleOrNull()?.takeIf(Double::isFinite)
            ?: throw IllegalArgumentException("Поле «$label» должно быть числом.")
    }
    fun optionalInt(value: String, label: String): Int? {
        if (value.length > WEATHER_NUMBER_INPUT_LIMIT) throw IllegalArgumentException("Поле «$label» слишком длинное.")
        if (value.isBlank()) return null
        return value.trim().toIntOrNull() ?: throw IllegalArgumentException("Поле «$label» должно быть целым числом.")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null || initial.id.isBlank()) "Новое погодное наблюдение" else "Изменить наблюдение") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Личная запись · не официальное измерение", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        val zone = ZoneId.systemDefault()
                        val local = Instant.ofEpochMilli(observedAt).atZone(zone)
                        DatePickerDialog(context, { _, y, m, d ->
                            applyObservationTime(LocalDateTime.of(y, m + 1, d, local.hour, local.minute), zone)
                        }, local.year, local.monthValue - 1, local.dayOfMonth).show()
                    }, modifier = Modifier.weight(1f)) { DalveterAssetIcon(R.drawable.dv_action_calendar); Spacer(Modifier.width(6.dp)); Text(formatWeatherDate(observedAt)) }
                    OutlinedButton(onClick = {
                        val zone = ZoneId.systemDefault()
                        val local = Instant.ofEpochMilli(observedAt).atZone(zone)
                        TimePickerDialog(context, { _, h, m ->
                            applyObservationTime(local.toLocalDate().atTime(h, m), zone)
                        }, local.hour, local.minute, true).show()
                    }, modifier = Modifier.weight(1f)) { Text(Instant.ofEpochMilli(observedAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))) }
                }
                if (invalidObservationTime) Text(
                    "Это местное время отсутствует или повторяется. Выбери другое время.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall
                )
                Box {
                    OutlinedButton(onClick = { placeMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(mapPlaceId?.let { id -> mapPlaces.firstOrNull { it.id == id }?.name } ?: "Связать с местом MAP (необязательно)") }
                    DropdownMenu(expanded = placeMenu, onDismissRequest = { placeMenu = false }) {
                        DropdownMenuItem(text = { Text("Без связи с MAP") }, onClick = { mapPlaceId = null; placeMenu = false })
                        mapPlaces.forEach { place -> DropdownMenuItem(text = { Text(place.name) }, onClick = { mapPlaceId = place.id; locationName = place.name; placeMenu = false }) }
                        if (mapPlaces.isEmpty()) DropdownMenuItem(text = { Text("Сохранённых мест MAP нет") }, onClick = { placeMenu = false })
                    }
                }
                OutlinedTextField(value = locationName, onValueChange = { locationName = it.take(180) }, label = { Text("Место или населённый пункт · необязательно") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Box {
                    OutlinedButton(onClick = { outingMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(outingId?.let { id -> outings.firstOrNull { it.id == id }?.title } ?: "Связать с выездом (необязательно)") }
                    DropdownMenu(expanded = outingMenu, onDismissRequest = { outingMenu = false }) {
                        DropdownMenuItem(text = { Text("Без связи с выездом") }, onClick = { outingId = null; if (kind == WeatherObservationKind.OUTING_ACTUAL) kind = WeatherObservationKind.MANUAL; outingMenu = false })
                        outings.forEach { outing -> DropdownMenuItem(text = { Text("${outing.title} · ${outing.status.label}") }, onClick = { outingId = outing.id; outingMenu = false }) }
                    }
                }
                if (outingId != null) {
                    Box {
                        OutlinedButton(onClick = { kindMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("Тип записи: ${kind.label}") }
                        DropdownMenu(expanded = kindMenu, onDismissRequest = { kindMenu = false }) {
                            WeatherObservationKind.entries.forEach { option ->
                                DropdownMenuItem(text = { Text(option.label) }, onClick = { kind = option; kindMenu = false })
                            }
                        }
                    }
                    Text("Данные выезда — личная запись участника, а не официальный замер.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                WeatherNumberField(temperature, { temperature = it }, "Температура, °C", decimal = true)
                WeatherNumberField(feelsLike, { feelsLike = it }, "Ощущается как, °C", decimal = true)
                WeatherNumberField(wind, { wind = it }, "Ветер, м/с", decimal = true)
                WeatherNumberField(windDirection, { windDirection = it }, "Направление ветра, 0–359°", decimal = false)
                WeatherNumberField(precipitation, { precipitation = it }, "Осадки, мм", decimal = true)
                WeatherNumberField(cloud, { cloud = it }, "Облачность, %", decimal = false)
                WeatherNumberField(pressure, { pressure = it }, "Давление, гПа", decimal = true)
                WeatherNumberField(humidity, { humidity = it }, "Влажность, %", decimal = false)
                WeatherNumberField(visibility, { visibility = it }, "Видимость, км", decimal = true)
                OutlinedTextField(value = comment, onValueChange = { comment = it.take(2000) }, label = { Text("Комментарий") }, minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = onPickPhoto) { DalveterAssetIcon(R.drawable.dv_action_gallery); Spacer(Modifier.width(6.dp)); Text(if (photoFileName == null) "Добавить фото" else "Заменить фото") }
                    if (photoFileName != null) TextButton(onClick = { photoFileName?.let(onDiscardPhoto); onPhotoChange(null) }) { Text("Убрать") }
                }
                photoFileName?.let { WeatherPhotoPreview(it) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(enabled = !invalidObservationTime, onClick = {
                try {
                    val draft = (initial ?: WeatherObservation()).copy(
                        observedAt = observedAt,
                        locationName = locationName,
                        mapPlaceId = mapPlaceId,
                        outingId = outingId,
                        kind = kind,
                        temperatureC = optionalDouble(temperature, "Температура"),
                        feelsLikeC = optionalDouble(feelsLike, "Ощущаемая температура"),
                        windSpeedMps = optionalDouble(wind, "Ветер"),
                        windDirectionDegrees = optionalInt(windDirection, "Направление ветра"),
                        precipitationMm = optionalDouble(precipitation, "Осадки"),
                        cloudCoverPercent = optionalInt(cloud, "Облачность"),
                        pressureHpa = optionalDouble(pressure, "Давление"),
                        humidityPercent = optionalInt(humidity, "Влажность"),
                        visibilityKm = optionalDouble(visibility, "Видимость"),
                        comment = comment,
                        photoFileName = photoFileName
                    )
                    error = onSave(draft)
                } catch (failure: Exception) { error = failure.message ?: "Проверь введённые значения." }
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

private const val WEATHER_NUMBER_INPUT_LIMIT = 64
private val weatherDecimalInput = Regex("""[+-]?(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)(?:[eE][+-]?[0-9]+)?""")

@Composable
private fun WeatherNumberField(value: String, onValueChange: (String) -> Unit, label: String, decimal: Boolean) {
    OutlinedTextField(
        value = value,
        // Keep an overflow marker character so a truncated paste cannot become a valid reading.
        onValueChange = { input -> onValueChange(input.take(WEATHER_NUMBER_INPUT_LIMIT + 1)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun WeatherPhotoPreview(fileName: String) {
    val context = LocalContext.current
    val preview = localPreviewState(fileName, 1024) { ru.dikora.app.data.weather.WeatherPhotoStore(context).file(fileName) }
    when (val image = preview) {
        is LocalPreview.Ready -> Image(image.bitmap.asImageBitmap(), contentDescription = "Фотография погодного наблюдения",
            modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        LocalPreview.Loading -> Text("Загружаем фото…", style = MaterialTheme.typography.labelSmall)
        LocalPreview.Unavailable -> Text("Не удалось открыть фотографию", color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall)
    }
}

private fun formatWeatherTime(timestamp: Long): String = DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm", Locale("ru")).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(timestamp))
private val forecastTimeLabel = DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm", Locale("ru"))
private val forecastOffsetLabel = DateTimeFormatter.ofPattern("xxx", Locale.ROOT)

internal fun formatWeatherForecastTime(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val time = Instant.ofEpochMilli(timestamp).atZone(zone)
    val label = forecastTimeLabel.format(time)
    return if (zone.rules.getValidOffsets(time.toLocalDateTime()).size > 1) {
        "$label UTC${forecastOffsetLabel.format(time)}"
    } else label
}

private fun forecastTimestampLabel(timestamp: Long, pilotTime: WeatherPilotTimeLabels?): String =
    pilotTime?.formatCompact(timestamp) ?: formatWeatherForecastTime(timestamp)

private fun forecastValidityLabel(
    forecast: WeatherForecast,
    status: WeatherDataStatus,
    now: Long,
    pilotTime: WeatherPilotTimeLabels?,
): String {
    val until = forecast.validUntil ?: return "срок действия не указан"
    val label = forecastTimestampLabel(until, pilotTime)
    return when {
        until <= now -> "срок действия истёк: $label"
        status == WeatherDataStatus.CURRENT -> "действует до $label"
        else -> "указанный источником срок: $label"
    }
}
private fun formatWeatherDate(timestamp: Long): String = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale("ru")).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(timestamp))
private fun formatNumber(number: Double?): String = number?.let { String.format(Locale.ROOT, "%.1f", it).trimEnd('0').trimEnd('.') } ?: "—"

/** A separate six-hour accumulation. Do not round a small amount into a false zero. */
internal fun weatherSixHourPrecipitationAmount(value: Double): String =
    if (value > 0.0 && value < 0.001) "< 0,001"
    else java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().replace('.', ',')

internal fun weatherSixHourPrecipitationLabel(value: Double): String =
    "Осадки за следующие 6 часов: ${weatherSixHourPrecipitationAmount(value)} мм"
