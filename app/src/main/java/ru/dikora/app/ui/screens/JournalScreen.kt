package ru.dikora.app.ui.screens

import ru.dikora.app.R
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterStyledIcon
import ru.dikora.app.ui.theme.DalveterStyledActionCalendarIcon
import androidx.compose.ui.res.painterResource
import ru.dikora.app.ui.theme.DikoraStateKind
import ru.dikora.app.ui.theme.DikoraStateView
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraPageHeading
import ru.dikora.app.ui.theme.dikoraTileColumns
import ru.dikora.app.ui.theme.showDikoraContainerIllustration
import ru.dikora.app.ui.theme.DikoraSecondaryButton
import ru.dikora.app.ui.theme.DikoraAssetImage

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLinkChange
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.journal.HuntOutcome
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.journal.JournalEventDraft
import ru.dikora.app.data.journal.JournalDashboardPeriod
import ru.dikora.app.data.journal.selectJournalDashboard
import ru.dikora.app.data.journal.journalDurationSummary
import ru.dikora.app.data.journal.JournalCalendarEntry
import ru.dikora.app.data.journal.journalCalendarAnalytics
import ru.dikora.app.data.journal.journalPlanCoverage
import ru.dikora.app.data.planner.PlannerOutingSummary
import ru.dikora.app.data.planner.summarizeTripDurations
import ru.dikora.app.data.journal.personalActivitySummary
import ru.dikora.app.data.journal.recentJournalCalendarMonths
import ru.dikora.app.data.journal.calculateJournalStatistics
import ru.dikora.app.data.journal.JournalActivityPeriod
import ru.dikora.app.data.journal.compareJournalActivity
import ru.dikora.app.data.journal.journalActivitySource
import ru.dikora.app.data.journal.calculateHuntingJournalSummary
import ru.dikora.app.data.journal.selectJournalEvents
import ru.dikora.app.data.journal.unambiguousJournalOutings
import ru.dikora.app.data.journal.calculateFishingAnalytics
import ru.dikora.app.data.journal.JournalEventEntity
import ru.dikora.app.data.journal.JournalEventType
import ru.dikora.app.data.journal.JournalEventWithPhotos
import ru.dikora.app.data.journal.JournalGearListResult
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalHistoryPeriod
import ru.dikora.app.data.journal.sortJournalHistory
import ru.dikora.app.data.journal.JournalDateRangeResolution
import ru.dikora.app.data.journal.JournalHistoryIndex
import ru.dikora.app.data.journal.resolveJournalDateRange
import ru.dikora.app.data.journal.JournalGearExpectation
import ru.dikora.app.data.journal.summarizeJournalGearUsage
import ru.dikora.app.data.core.LocalTextQuery
import ru.dikora.app.data.journal.JournalGearSelection
import ru.dikora.app.data.journal.JournalFavoriteStore
import ru.dikora.app.data.journal.JournalPhotoEntity
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.export.prepareJournalExport
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeCollectionRepository
import ru.dikora.app.data.planner.PlannerJournalLaunch
import ru.dikora.app.ui.PlannerJournalLaunchSaver
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private typealias JournalAction = suspend () -> Unit

@Composable
fun JournalScreen(
    repository: JournalRepository,
    gearRepository: GearRepository,
    journalGearRepository: JournalGearRepository,
    placeRepository: PlaceRepository,
    placeVisitStore: PlaceVisitStore,
    favoriteStore: JournalFavoriteStore,
    plannerRepository: PlannerRepository,
    onOpenPlan: (String) -> Unit,
    onOpenGearCatalog: () -> Unit,
    initialOutingId: String? = null,
    onInitialOutingConsumed: () -> Unit = {},
    plannerLaunch: PlannerJournalLaunch? = null,
    onPlannerLaunchConsumed: () -> Unit = {},
    initialStartRequest: Int = 0,
    initialStartPlaceId: String? = null,
    onInitialStartConsumed: () -> Unit = {},
    onOpenPlace: (String) -> Unit = {},
    onPlannerOutingCreated: suspend (String, String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    knowledgeRepository: KnowledgeRepository? = null,
    knowledgeCollectionsRepository: KnowledgeCollectionRepository? = null,
    pendingCollectionCreateRetry: KnowledgeCollectionCreateRetry? = null,
    onPendingCollectionCreateRetryChange: (KnowledgeCollectionCreateRetry?) -> Unit = {},
    weatherRepository: WeatherRepository? = null,
    onOpenWeather: (String?) -> Unit = {},
    onOpenCommunity: (String) -> Unit = {},
    onOpenFieldMode: (String) -> Unit = {},
    onInitialOutingBack: () -> Unit = {}
) {
    val outings by remember(repository) { repository.observeOutings() }.collectAsState(initial = emptyList())
    val savedPlacesResult = remember(placeRepository) { placeRepository.loadPlaces() }
    val savedPlaces = (savedPlacesResult as? PlaceLoadResult.Success)?.places.orEmpty()
    var selectedOutingId by rememberSaveable { mutableStateOf<String?>(null) }
    var initialSearchOutingId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(initialOutingId) {
        if (initialOutingId != null) {
            selectedOutingId = initialOutingId
            initialSearchOutingId = initialOutingId
            onInitialOutingConsumed()
        }
    }
    fun closeOutingDetail() {
        val returnToSearch = selectedOutingId != null && selectedOutingId == initialSearchOutingId
        selectedOutingId = null
        initialSearchOutingId = null
        if (returnToSearch) onInitialOutingBack()
    }
    BackHandler(enabled = selectedOutingId != null, onBack = ::closeOutingDetail)
    val openOuting by remember(repository) { repository.observeOpenOuting() }.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var gearRecordsResult by remember(journalGearRepository) { mutableStateOf<JournalGearListResult?>(null) }
    var gearReload by remember(journalGearRepository) { mutableLongStateOf(0L) }
    var favoriteIds by remember(favoriteStore) { mutableStateOf<Set<String>?>(null) }
    var favoriteLoadError by remember(favoriteStore) { mutableStateOf<String?>(null) }
    var favoriteBusy by remember(favoriteStore) { mutableStateOf(false) }
    var favoriteReload by remember(favoriteStore) { mutableStateOf(0) }
    var showAnalytics by rememberSaveable { mutableStateOf(false) }
    var analyticsPeriod by rememberSaveable { mutableStateOf(JournalDashboardPeriod.ALL) }
    var analyticsKind by rememberSaveable { mutableStateOf<OutingKind?>(null) }
    var analyticsSnapshot by remember(repository) { mutableStateOf<ru.dikora.app.data.journal.JournalReadSnapshot?>(null) }
    var analyticsLoadError by remember { mutableStateOf<String?>(null) }
    var analyticsReloadRequest by remember { mutableLongStateOf(0L) }
    var visitLinksResult by remember(placeVisitStore) { mutableStateOf<PlaceVisitLoadResult?>(null) }
    var plannerLoadResult by remember(plannerRepository) { mutableStateOf<PlannerLoadResult?>(null) }
    LaunchedEffect(journalGearRepository, gearReload) {
        gearRecordsResult = null
        gearRecordsResult = withContext(Dispatchers.IO) { journalGearRepository.loadAll() }
    }
    LaunchedEffect(favoriteStore, favoriteReload) {
        favoriteBusy = true
        try {
            val result = withContext(Dispatchers.IO) { favoriteStore.load() }
            favoriteIds = result.getOrNull()
            favoriteLoadError = if (result.isFailure) result.exceptionOrNull()?.message ?: "Не удалось прочитать избранное." else null
        } finally { favoriteBusy = false }
    }
    LaunchedEffect(plannerRepository, selectedOutingId, showAnalytics) {
        plannerLoadResult = null
        plannerLoadResult = withContext(Dispatchers.IO) { plannerRepository.load() }
    }
    LaunchedEffect(placeVisitStore) {
        visitLinksResult = withContext(Dispatchers.IO) { placeVisitStore.load() }
    }
    LaunchedEffect(showAnalytics, repository, analyticsReloadRequest) {
        if (showAnalytics) {
            analyticsSnapshot = null
            analyticsLoadError = null
            try {
                repository.observeReadSnapshot().collect { snapshot ->
                    analyticsSnapshot = snapshot
                    analyticsLoadError = null
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                analyticsSnapshot = null
                analyticsLoadError = error.message ?: "Не удалось загрузить сохранённые события для аналитики."
            }
        }
    }
    val linkedPlaceNamesByOutingId = remember(outings, savedPlaces, visitLinksResult, placeVisitStore) {
        val links = (visitLinksResult as? PlaceVisitLoadResult.Success)?.links.orEmpty()
        val placesById = ru.dikora.app.data.search.uniqueSearchRecords(savedPlaces, PlaceEntry::id)
        val linksByOuting = links.groupBy { it.outingId }
        unambiguousJournalOutings(outings).mapNotNull { outing ->
            placeVisitStore.effectivePlaceId(linksByOuting[outing.id].orEmpty(), outing.id, outing.updatedAt)
                ?.let(placesById::get)?.name?.let { outing.id to it }
        }.toMap()
    }
    val reloadGearHistory: () -> Unit = {
        gearRecordsResult = null
        gearReload++
    }
    // Refresh the complete sidecar rather than merging one update into an outdated screen snapshot.
    val updateGearHistory: (String, JournalGearSelection?) -> Unit = { _, _ -> reloadGearHistory() }
    var selectedKind by rememberSaveable { mutableStateOf<OutingKind?>(null) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedPeriod by rememberSaveable { mutableStateOf(JournalHistoryPeriod.ALL_DATES) }
    var customStartDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var customEndDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var plannerLaunchForForm by rememberSaveable(stateSaver = PlannerJournalLaunchSaver) { mutableStateOf<PlannerJournalLaunch?>(null) }
    var startOutingSaving by remember { mutableStateOf(false) }
    var showStartForm by rememberSaveable { mutableStateOf(false) }
    var showKnowledgeReference by remember { mutableStateOf(false) }
    var startPlaceIdForForm by rememberSaveable { mutableStateOf<String?>(null) }
    val startPlaceForForm = savedPlaces.singleOrNull { it.id == startPlaceIdForForm }
    LaunchedEffect(initialStartRequest, initialStartPlaceId) {
        if (initialStartRequest > 0) {
            plannerLaunchForForm = null
            val place = savedPlaces.singleOrNull { it.id == initialStartPlaceId }
            startPlaceIdForForm = place?.id
            place?.let { selectedKind = it.category.toJournalOutingKind() }
            showStartForm = true
            onInitialStartConsumed()
            if (initialStartPlaceId != null && place == null) {
                snackbar.showSnackbar("Место больше недоступно. Выезд можно создать без связи с ним.")
            }
        }
    }
    LaunchedEffect(plannerLaunch?.planId) {
        plannerLaunch?.let { launch ->
            startPlaceIdForForm = null
            plannerLaunchForForm = launch
            selectedKind = launch.type.toJournalKind()
            showStartForm = true
            onPlannerLaunchConsumed()
        }
    }

    val perform: (JournalAction, (() -> Unit)?) -> Unit = { action, onSuccess ->
        scope.launch {
            try {
                action()
                onSuccess?.invoke()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbar.showSnackbar(error.message ?: "Не удалось сохранить изменения.")
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (selectedOutingId == null) {
            if (showAnalytics) {
                JournalAnalyticsScreen(
                    outings = analyticsSnapshot?.outings.orEmpty(),
                    period = analyticsPeriod,
                    onPeriodChange = { analyticsPeriod = it },
                    kindFilter = analyticsKind,
                    onKindFilterChange = { analyticsKind = it },
                    analyticsEvents = analyticsSnapshot?.events,
                    analyticsLoadError = analyticsLoadError,
                    onRetryAnalytics = { analyticsReloadRequest++ },
                    gearRecords = (gearRecordsResult as? JournalGearListResult.Success)?.records.orEmpty(),
                    gearLoadError = (gearRecordsResult as? JournalGearListResult.Failure)?.message,
                    gearReady = gearRecordsResult is JournalGearListResult.Success,
                    plannerLoadResult = plannerLoadResult,
                    onOpenOuting = { selectedOutingId = it },
                    savedPlaces = savedPlaces,
                    visitLinksResult = visitLinksResult,
                    placeVisitStore = placeVisitStore,
                    onBackToHistory = { showAnalytics = false }
                )
            } else JournalListScreen(
                repository = repository,
                journalGearRepository = journalGearRepository,
                outings = outings,
                openOuting = openOuting,
                favoriteIds = favoriteIds.orEmpty(),
                favoriteLoadError = favoriteLoadError,
                favoritesReady = favoriteIds != null && favoriteLoadError == null && !favoriteBusy,
                onReloadFavorites = { if (!favoriteBusy) { favoriteBusy = true; favoriteReload++ } },
                linkedPlaceNames = linkedPlaceNamesByOutingId,
                favoritesOnly = favoritesOnly && favoriteIds != null && favoriteLoadError == null,
                onFavoritesOnlyChange = { favoritesOnly = it },
                onToggleFavorite = { outingId, isFavorite ->
                    if (!favoriteBusy && favoriteIds != null && favoriteLoadError == null) {
                        favoriteBusy = true
                        scope.launch {
                            try {
                                val result = withContext(Dispatchers.IO) { favoriteStore.setFavorite(outingId, isFavorite, expected = !isFavorite) }
                                result.onSuccess { favoriteIds = it; favoriteLoadError = null }
                                    .onFailure { favoriteIds = null; favoritesOnly = false; favoriteLoadError = it.message ?: "Не удалось сохранить избранное." }
                            } finally { favoriteBusy = false }
                        }
                    }
                },
                onShowAnalytics = { showAnalytics = true },
                gearRecords = (gearRecordsResult as? JournalGearListResult.Success)?.records.orEmpty(),
                gearLoadError = (gearRecordsResult as? JournalGearListResult.Failure)?.message,
                onReloadGear = reloadGearHistory,
                selectedKind = selectedKind,
                onKindSelected = { selectedKind = it },
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                selectedPeriod = selectedPeriod,
                onPeriodSelected = { selectedPeriod = it },
                customStartDate = customStartDate,
                onCustomStartDateChange = { customStartDate = it },
                customEndDate = customEndDate,
                onCustomEndDateChange = { customEndDate = it },
                onResetFilters = {
                    searchQuery = ""
                    selectedKind = null
                    favoritesOnly = false
                    selectedPeriod = JournalHistoryPeriod.ALL_DATES
                    customStartDate = null
                    customEndDate = null
                },
                onStart = { showStartForm = true },
                onOpen = { selectedOutingId = it.id },
                onPauseResume = { outing ->
                    perform({
                        if (outing.status == OutingStatus.ACTIVE) repository.pauseOuting(outing.id)
                        else repository.resumeOuting(outing.id)
                    }, null)
                },
                onComplete = { outing ->
                    selectedOutingId = outing.id
                }
            )
        } else {
            JournalDetailScreen(
                outingId = selectedOutingId!!,
                repository = repository,
                gearRepository = gearRepository,
                journalGearRepository = journalGearRepository,
                gearRecordsResult = gearRecordsResult,
                onReloadGear = reloadGearHistory,
                onGearSaved = updateGearHistory,
                savedPlaces = savedPlaces,
                placeVisitStore = placeVisitStore,
                linkedPlans = (plannerLoadResult as? PlannerLoadResult.Success)?.plans.orEmpty().filter { selectedOutingId in it.linkedOutingIds },
                onOpenPlace = onOpenPlace,
                onOpenPlan = onOpenPlan,
                onOpenGearCatalog = onOpenGearCatalog,
                knowledgeAvailable = knowledgeRepository != null && knowledgeCollectionsRepository != null,
                knowledgeReferenceOpen = showKnowledgeReference,
                onOpenKnowledge = { showKnowledgeReference = true },
                weatherRepository = weatherRepository,
                onOpenWeather = onOpenWeather,
                onOpenCommunity = onOpenCommunity,
                onOpenFieldMode = onOpenFieldMode,
                onBack = ::closeOutingDetail,
                perform = perform
            )
        }

        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }

    if (showStartForm) {
        val creationId = rememberSaveable { UUID.randomUUID().toString() }
        var linkRetryMessage by rememberSaveable { mutableStateOf<String?>(null) }
        OutingFormDialog(
            initial = null,
            defaultKind = selectedKind ?: OutingKind.FISHING,
            savedPlaces = savedPlaces,
            initialPlaceId = plannerLaunchForForm?.placeId ?: startPlaceForForm?.id,
            initialLinkKnown = true,
            initialPlaceName = plannerLaunchForForm?.placeName ?: startPlaceForForm?.name,
            prefill = plannerLaunchForForm,
            knowledgeAvailable = knowledgeRepository != null && knowledgeCollectionsRepository != null,
            knowledgeReferenceOpen = showKnowledgeReference,
            onOpenKnowledge = { showKnowledgeReference = true },
            onDismiss = { showStartForm = false; plannerLaunchForForm = null; startPlaceIdForForm = null },
            saving = startOutingSaving,
            linkRetryMessage = linkRetryMessage,
            onSave = { values ->
                if (!startOutingSaving) {
                    startOutingSaving = true
                    val launch = plannerLaunchForForm
                    scope.launch {
                        try {
                            val outing = repository.startOuting(
                                values.kind, values.title, values.startedAt, values.place, values.note,
                                values.savedPlaceId, UUID.fromString(creationId)
                            )
                            if (launch != null) {
                                val linked = onPlannerOutingCreated(launch.planId, outing.id)
                                if (linked.isFailure) {
                                    linkRetryMessage = "Выезд сохранён. Повтори сохранение связи с планом: ${linked.exceptionOrNull()?.message ?: "ошибка записи"}"
                                    return@launch
                                }
                            }
                            selectedOutingId = outing.id
                            showStartForm = false
                            plannerLaunchForForm = null
                            startPlaceIdForForm = null
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            snackbar.showSnackbar(error.message ?: "Не удалось сохранить изменения.")
                        } finally {
                            startOutingSaving = false
                        }
                    }
                }
            }
        )
    }
    val inlineKnowledgeRepository = knowledgeRepository
    val inlineCollectionsRepository = knowledgeCollectionsRepository
    if (showKnowledgeReference && inlineKnowledgeRepository != null && inlineCollectionsRepository != null) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            KnowledgeScreen(
                repository = inlineKnowledgeRepository,
                collectionsRepository = inlineCollectionsRepository,
                pendingCreateRetry = pendingCollectionCreateRetry,
                onPendingCreateRetryChange = onPendingCollectionCreateRetryChange,
                onBack = { showKnowledgeReference = false }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JournalListScreen(
    repository: JournalRepository,
    journalGearRepository: JournalGearRepository,
    outings: List<OutingEntity>,
    openOuting: OutingEntity?,
    favoriteIds: Set<String>,
    favoriteLoadError: String?,
    favoritesReady: Boolean,
    onReloadFavorites: () -> Unit,
    linkedPlaceNames: Map<String, String>,
    favoritesOnly: Boolean,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onShowAnalytics: () -> Unit,
    gearRecords: Map<String, JournalGearSelection>,
    gearLoadError: String?,
    onReloadGear: () -> Unit,
    selectedKind: OutingKind?,
    onKindSelected: (OutingKind?) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedPeriod: JournalHistoryPeriod,
    onPeriodSelected: (JournalHistoryPeriod) -> Unit,
    customStartDate: LocalDate?,
    onCustomStartDateChange: (LocalDate?) -> Unit,
    customEndDate: LocalDate?,
    onCustomEndDateChange: (LocalDate?) -> Unit,
    onResetFilters: () -> Unit,
    onStart: () -> Unit,
    onOpen: (OutingEntity) -> Unit,
    onPauseResume: (OutingEntity) -> Unit,
    onComplete: (OutingEntity) -> Unit
) {
    var showPeriodMenu by remember { mutableStateOf(false) }
    var oldestFirst by rememberSaveable { mutableStateOf(false) }
    var datePickerTarget by remember { mutableStateOf<HistoryDatePickerTarget?>(null) }
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val rangeResolution = resolveJournalDateRange(selectedPeriod, today, customStartDate, customEndDate)
    val dateRange = (rangeResolution as? JournalDateRangeResolution.Valid)?.range
    val historyIndex = remember(outings, zone, linkedPlaceNames) { JournalHistoryIndex(outings, zone, linkedPlaceNames) }
    val visible = remember(historyIndex, selectedKind, searchQuery, rangeResolution, favoritesOnly, favoriteIds) {
        if (rangeResolution is JournalDateRangeResolution.Invalid) {
            emptyList()
        } else {
            historyIndex.filter(selectedKind, searchQuery, dateRange, if (favoritesOnly) favoriteIds else null)
        }
    }
    val filtersActive = searchQuery.isNotBlank() || selectedKind != null || selectedPeriod != JournalHistoryPeriod.ALL_DATES || favoritesOnly
    val selectedPeriodLabel = selectedPeriod.label
    val dateError = (rangeResolution as? JournalDateRangeResolution.Invalid)?.message
    val excludedIdentities = historyIndex.excludedIdentities
    val historyItems = remember(visible, openOuting?.id, oldestFirst) {
        sortJournalHistory(visible.filter { it.id != openOuting?.id && it.status == OutingStatus.COMPLETED }, oldestFirst)
    }
    val monthGroups = remember(historyItems, zone, oldestFirst) {
        historyItems.groupBy { outing ->
            YearMonth.from(Instant.ofEpochMilli(outing.startedAt).atZone(zone))
        }.toSortedMap(if (oldestFirst) compareBy<YearMonth> { it } else compareByDescending<YearMonth> { it })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = DikoraTokens.pageGutter, vertical = DikoraTokens.spaceSmall),
        verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)
    ) {
        item(key = "journal-heading") {
            JournalCatalogueHeading()
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            JournalModeTabs(analyticsSelected = false, onShowHistory = {}, onShowAnalytics = onShowAnalytics)
        }
        if (gearLoadError != null) {
            item(key = "gear-load-error") {
                Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(gearLoadError, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = onReloadGear) { Text("Повторить") }
                    }
                }
            }
        }
        if (favoriteLoadError != null) {
            item(key = "favorite-load-error") {
                Text("Избранное недоступно: $favoriteLoadError", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onReloadFavorites) { Text("Обновить избранное") }
            }
        }
        openOuting?.let { outing ->
            item(key = "active-outing-${outing.id}") {
                ActiveOutingCard(
                    outing = outing,
                    gear = gearRecords[outing.id],
                    onOpen = { onOpen(outing) },
                    onPauseResume = { onPauseResume(outing) },
                    onFinish = { onComplete(outing) }
                )
            }
        }
        if (openOuting == null) item(key = "start-outing") {
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight),
                shape = DikoraTokens.controlRadius
            ) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.width(DikoraTokens.spaceSmall))
                Text("Начать выезд", fontWeight = FontWeight.SemiBold)
            }
        }
        item(key = "outing-kind-filter") {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                FilterChip(
                    selected = selectedKind == null,
                    onClick = { onKindSelected(null) },
                    label = { Text("Все") }
                )
                OutingKind.entries.forEach { kind ->
                    FilterChip(
                        selected = selectedKind == kind,
                        onClick = { onKindSelected(if (selectedKind == kind) null else kind) },
                        label = { Text(kind.label) },
                        leadingIcon = if (selectedKind == kind) ({ Icon(painterResource(journalKindDrawable(kind)), null, Modifier.size(18.dp)) }) else null
                    )
                }
                FilterChip(
                    selected = favoritesOnly,
                    onClick = { onFavoritesOnlyChange(!favoritesOnly) },
                    enabled = favoritesReady,
                    label = { Text(if (favoritesReady) "Избранное" else if (favoriteLoadError != null) "Недоступно" else "Загрузка…") },
                    leadingIcon = { Icon(Icons.Rounded.Favorite, null, Modifier.size(16.dp)) }
                )
            }
        }
        item(key = "journal-search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = DikoraTokens.controlRadius,
                label = { Text("Поиск по выездам") },
                placeholder = { Text("Например: озеро щука") },
                supportingText = { Text(if (searchQuery.length > 256) "Запрос не должен превышать 256 символов" else "Все слова могут быть в разных полях выезда") },
                isError = searchQuery.length > 256,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Очистить поиск")
                        }
                    }
                } else null
            )
        }
        item(key = "journal-date-filter") {
            Column(verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) {
                Box {
                    OutlinedButton(
                        onClick = { showPeriodMenu = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget),
                        shape = DikoraTokens.controlRadius
                    ) {
                        DalveterStyledActionCalendarIcon(contentDescription = null)
                        Spacer(Modifier.width(DikoraTokens.spaceSmall))
                        Text(selectedPeriodLabel, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = showPeriodMenu, onDismissRequest = { showPeriodMenu = false }) {
                        JournalHistoryPeriod.entries.forEach { period ->
                            DropdownMenuItem(
                                text = { Text(period.label) },
                                onClick = {
                                    onPeriodSelected(period)
                                    showPeriodMenu = false
                                }
                            )
                        }
                    }
                }
                if (selectedPeriod == JournalHistoryPeriod.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                        OutlinedButton(
                            onClick = { datePickerTarget = HistoryDatePickerTarget.START },
                            modifier = Modifier.weight(1f).heightIn(min = DikoraTokens.touchTarget),
                            shape = DikoraTokens.controlRadius
                        ) {
                            Text(customStartDate?.format(historyDateFormatter)?.let { "С $it" } ?: "Начало даты")
                        }
                        OutlinedButton(
                            onClick = { datePickerTarget = HistoryDatePickerTarget.END },
                            modifier = Modifier.weight(1f).heightIn(min = DikoraTokens.touchTarget),
                            shape = DikoraTokens.controlRadius
                        ) {
                            Text(customEndDate?.format(historyDateFormatter)?.let { "По $it" } ?: "Конец даты")
                        }
                    }
                }
                if (dateError != null) {
                    Text(dateError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (filtersActive) {
                    TextButton(onClick = onResetFilters, modifier = Modifier.align(Alignment.End)) {
                        Text("Сбросить фильтры")
                    }
                }
            }
        }
        item(key = "history-count") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Завершённые выезды · ${historyItems.size}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (filtersActive) TextButton(onClick = onResetFilters) { Text("Сбросить") }
            }
        }
        item(key = "history-sort") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !oldestFirst, onClick = { oldestFirst = false }, label = { Text("Сначала новые") })
                    FilterChip(selected = oldestFirst, onClick = { oldestFirst = true }, label = { Text("Сначала старые") })
                }
                if (excludedIdentities > 0) Text("Неоднозначных записей: $excludedIdentities. Исходные данные сохранены, записи скрыты из истории.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (historyItems.isEmpty()) {
            item(key = "history-empty") {
                when {
                    outings.isEmpty() && dateError == null -> JournalEmptyState(OutingKind.FISHING)
                    visible.isEmpty() || dateError != null -> JournalFilteredEmptyState(
                        message = if (dateError != null) "Исправь диапазон дат, чтобы показать выезды." else "Попробуй изменить запрос, период или фильтры избранного.",
                        onReset = onResetFilters
                    )
                    else -> JournalFilteredEmptyState(
                        message = "Завершённых выездов пока нет. Активный выезд, если он есть, показан отдельной карточкой выше.",
                        onReset = onResetFilters
                    )
                }
            }
        } else {
            monthGroups.forEach { (month, outingsInMonth) ->
                item(key = "month-${month}") {
                    Text(
                        month.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))).replaceFirstChar { it.titlecase(Locale("ru")) },
                        modifier = Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                outingsInMonth.groupBy { outing -> Instant.ofEpochMilli(outing.startedAt).atZone(zone).toLocalDate() }
                    .toSortedMap(if (oldestFirst) compareBy<LocalDate> { it } else compareByDescending<LocalDate> { it })
                    .forEach { (date, outingsInDay) ->
                        item(key = "day-${date}") {
                            Text(
                                date.format(historyDateFormatter),
                                modifier = Modifier.padding(top = 3.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(items = outingsInDay, key = { outing -> "outing-${outing.id}" }) { outing ->
                            OutingListCard(
                                outing = outing,
                                gear = gearRecords[outing.id],
                                repository = repository,
                                journalGearRepository = journalGearRepository,
                                isFavorite = outing.id in favoriteIds,
                                favoriteAvailable = favoritesReady,
                                onToggleFavorite = { onToggleFavorite(outing.id, outing.id !in favoriteIds) },
                                onOpen = { onOpen(outing) }
                            )
                        }
                    }
            }
        }
        item(key = "history-bottom-space") { Spacer(Modifier.height(DikoraTokens.spaceMedium)) }
    }

    datePickerTarget?.let { target ->
        val currentDate = if (target == HistoryDatePickerTarget.START) customStartDate else customEndDate
        JournalHistoryDatePickerDialog(
            initialDate = currentDate,
            onDismiss = { datePickerTarget = null },
            onDateSelected = { selectedDate ->
                if (target == HistoryDatePickerTarget.START) onCustomStartDateChange(selectedDate)
                else onCustomEndDateChange(selectedDate)
                datePickerTarget = null
            }
        )
    }
}

@Composable
private fun JournalAnalyticsScreen(
    outings: List<OutingEntity>,
    period: JournalDashboardPeriod,
    onPeriodChange: (JournalDashboardPeriod) -> Unit,
    kindFilter: OutingKind?,
    onKindFilterChange: (OutingKind?) -> Unit,
    analyticsEvents: List<JournalEventEntity>?,
    analyticsLoadError: String?,
    onRetryAnalytics: () -> Unit,
    gearRecords: Map<String, JournalGearSelection>,
    gearLoadError: String?,
    gearReady: Boolean,
    plannerLoadResult: PlannerLoadResult?,
    onOpenOuting: (String) -> Unit,
    savedPlaces: List<PlaceEntry>,
    visitLinksResult: PlaceVisitLoadResult?,
    placeVisitStore: PlaceVisitStore,
    onBackToHistory: () -> Unit
) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val dashboard = remember(outings, period, kindFilter, today, zone) { selectJournalDashboard(outings, period, kindFilter, today, zone) }
    val confirmedOutings = dashboard.outings
    val duration = remember(confirmedOutings) { journalDurationSummary(confirmedOutings) }
    val calendar = remember(confirmedOutings, today, zone) {
        journalCalendarAnalytics(confirmedOutings.map { JournalCalendarEntry(it.startedAt, it.status == OutingStatus.COMPLETED) }, today, zone)
    }
    val activity = remember(outings, kindFilter, today, zone) {
        personalActivitySummary(selectJournalDashboard(outings, JournalDashboardPeriod.ALL, kindFilter, today, zone).outings, today, zone)
    }
    val planCoverage = remember(confirmedOutings, plannerLoadResult) {
        (plannerLoadResult as? PlannerLoadResult.Success)?.let { journalPlanCoverage(confirmedOutings, it.plans) }
    }
    val tripDurationSummary = remember(outings, confirmedOutings, plannerLoadResult) {
        (plannerLoadResult as? PlannerLoadResult.Success)?.let { result ->
            summarizeTripDurations(result.plans, outings.map { outing ->
                PlannerOutingSummary(outing.id, outing.title, outing.startedAt, outing.status.label, completedAt = outing.completedAt)
            }, confirmedOutings.mapTo(hashSetOf()) { it.id })
        }
    }
    val eventSelection = remember(confirmedOutings, analyticsEvents) {
        selectJournalEvents(analyticsEvents.orEmpty(), confirmedOutings.mapTo(hashSetOf()) { it.id })
    }
    val loadedEvents = eventSelection.events
    val journalStats = remember(confirmedOutings, analyticsEvents, zone) { calculateJournalStatistics(confirmedOutings, analyticsEvents.orEmpty(), zone) }
    val fishingStats = remember(confirmedOutings, analyticsEvents) { calculateFishingAnalytics(confirmedOutings, analyticsEvents.orEmpty()) }
    val outingKinds = confirmedOutings.associate { it.id to it.kind }
    val fishingEvents = loadedEvents.filter { it.type == JournalEventType.FISHING_RESULT && outingKinds[it.outingId] == OutingKind.FISHING }
    val recordedFishCounts = fishingEvents.mapNotNull { it.fishCount?.takeIf { count -> count >= 0 }?.toLong() }
    val recordedFishWeights = fishingEvents.mapNotNull { it.fishWeight?.takeIf { weight -> weight.isFinite() && weight >= 0.0 } }
    val fishSpeciesUsage = remember(journalStats) {
        journalStats.species.sortedWith(compareByDescending<ru.dikora.app.data.journal.JournalSpeciesStatistics> { it.resultEntries }.thenBy { it.species }).take(5)
    }
    val huntingSummary = remember(confirmedOutings, analyticsEvents) {
        calculateHuntingJournalSummary(confirmedOutings, analyticsEvents.orEmpty())
    }
    val visitLinks = (visitLinksResult as? PlaceVisitLoadResult.Success)?.links
    val placeById = remember(savedPlaces) { ru.dikora.app.data.search.uniqueSearchRecords(savedPlaces, PlaceEntry::id) }
    val livePlaceIds = placeById.keys
    val linksByOuting = remember(visitLinks) { visitLinks.orEmpty().groupBy { it.outingId } }
    val visitsByPlace = if (visitLinks != null) {
        confirmedOutings.mapNotNull { outing ->
            placeVisitStore.effectivePlaceId(linksByOuting[outing.id].orEmpty(), outing.id, outing.updatedAt)
                ?.takeIf { it in livePlaceIds }
        }.groupingBy { it }.eachCount()
    } else emptyMap()
    val topPlaces = visitsByPlace.entries.sortedByDescending { it.value }.take(5)
    val liveOutingIds = confirmedOutings.mapTo(mutableSetOf(), OutingEntity::id)
    val gearSelections = gearRecords.values.filter { it.outingId in liveOutingIds }
    val gearUsage = remember(gearRecords, confirmedOutings) {
        summarizeJournalGearUsage(gearRecords, confirmedOutings.associate { it.id to it.startedAt })
    }
    val recentMonths = journalStats.outingsByMonth.entries.toList().takeLast(6).asReversed()
    val busiestMonthCount = recentMonths.maxOfOrNull { it.value } ?: 1
    val calendarMonths = remember(outings, kindFilter, today, zone) { recentJournalCalendarMonths(outings, kindFilter, today, zone) }
    val calendarMax = (calendarMonths.values.maxOrNull() ?: 0).coerceAtLeast(1)
    var comparisonYear by rememberSaveable { mutableStateOf(today.year.coerceIn(2, 9998)) }
    var comparisonPeriod by rememberSaveable { mutableStateOf(JournalActivityPeriod.YEAR) }
    val comparisonSource = remember(outings, kindFilter, zone, today) {
        journalActivitySource(outings, kindFilter, today, zone)
    }
    val comparison = remember(comparisonSource, comparisonYear, comparisonPeriod, today) {
        compareJournalActivity(comparisonSource.counts, comparisonSource.firstRecordedMonth, comparisonYear, comparisonPeriod, today)
    }
    val fishResultsByMonth = fishingEvents.groupBy { event ->
        YearMonth.from(Instant.ofEpochMilli(event.occurredAt).atZone(zone).toLocalDate())
    }.toSortedMap(compareByDescending<YearMonth> { it })

    Column(Modifier.fillMaxSize()) {
        DikoraPageHeading("Статистика выездов", "Локальная статистика по сохранённым записям", modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter))
        JournalModeTabs(
            analyticsSelected = true,
            onShowHistory = onBackToHistory,
            onShowAnalytics = {},
            modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter)
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JournalDashboardPeriod.entries.forEach { option ->
                FilterChip(selected = period == option, onClick = { onPeriodChange(option) }, label = { Text(option.label) })
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = kindFilter == null, onClick = { onKindFilterChange(null) }, label = { Text("Все виды") })
            OutingKind.entries.forEach { option -> FilterChip(selected = kindFilter == option, onClick = { onKindFilterChange(option) }, label = { Text(option.label) }) }
        }
        when {
            analyticsLoadError != null -> DikoraStateView(
                kind = DikoraStateKind.ERROR,
                title = "Аналитику не удалось загрузить: $analyticsLoadError",
                modifier = Modifier.weight(1f).fillMaxWidth().padding(DikoraTokens.pageGutter),
                actionText = "Повторить",
                onAction = onRetryAnalytics,
            )
            analyticsEvents == null -> DikoraStateView(
                kind = DikoraStateKind.LOADING,
                title = "Загружаем аналитику выездов…",
                modifier = Modifier.weight(1f).fillMaxWidth().padding(DikoraTokens.pageGutter),
            )
            else -> LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = DikoraTokens.pageGutter, vertical = DikoraTokens.spaceMedium),
            verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)
        ) {
            item {
                JournalAnalyticsCard(title = "Выезды") {
                    Text("Всего записей: ${journalStats.totalOutings}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Завершено: ${journalStats.completedOutings}", style = MaterialTheme.typography.bodyMedium)
                    if (eventSelection.ambiguousIds.isNotEmpty() || dashboard.excludedIdentities > 0) {
                        Text("Неоднозначные записи исключены из статистики, в том числе конфликты за пределами выбранного периода. Итоги могут быть неполными.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    OutingKind.entries.forEach { kind ->
                        val count = journalStats.outingsByKind[kind] ?: 0
                        if (count > 0) Text("${kind.label}: $count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                JournalAnalyticsCard(title = "Время выездов") {
                    if (duration.validCount == 0) {
                        Text("Недостаточно завершённых записей с корректной датой окончания.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Суммарный интервал: ${duration.totalMillis?.let(::formatJournalDuration) ?: "слишком велик для отображения"}")
                        duration.averageMillis?.let { Text("Средний интервал: ${formatJournalDuration(it)}") }
                        duration.longestMillis?.let { Text("Самый длинный выезд: ${formatJournalDuration(it)}") }
                        Text("Интервал включает паузы; число учтённых выездов: ${duration.validCount}.", style = MaterialTheme.typography.labelSmall)
                    }
                    if (duration.invalidCount > 0) Text("Исключено некорректных или неполных интервалов: ${duration.invalidCount}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                JournalAnalyticsCard(title = "Дни недели") {
                    if (calendar.totalOutings == 0) Text("Нет записей с датой начала не позднее сегодняшней.", style = MaterialTheme.typography.bodySmall)
                    else {
                        Text("Дней с выездами: ${calendar.activeDates} · записей: ${calendar.totalOutings}", style = MaterialTheme.typography.titleSmall)
                        val maximum = (calendar.byWeekday.values.maxOfOrNull { it.outings } ?: 0).coerceAtLeast(1)
                        calendar.byWeekday.forEach { (day, bucket) ->
                            val name = day.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.forLanguageTag("ru-RU"))
                            Text("$name: ${bucket.outings} · завершено: ${bucket.completed}", style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(progress = { bucket.outings.toFloat() / maximum }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    if (calendar.excludedFutureDates > 0) Text("Записей с будущей датой исключено: ${calendar.excludedFutureDates}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Text("По дате начала, с учётом выбранных фильтров. Шкала относительно самого активного дня недели.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                JournalAnalyticsCard(title = "Время начала выездов") {
                    if (calendar.totalOutings == 0) Text("Недостаточно записей.", style = MaterialTheme.typography.bodySmall)
                    else {
                        calendar.byStartPeriod.forEach { (startPeriod, bucket) ->
                            Text("${startPeriod.label} · ${bucket.outings} · завершено: ${bucket.completed}", style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(progress = { bucket.outings.toFloat() / calendar.totalOutings }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    Text("Доли от числа учтённых выездов, часовой пояс устройства: ${zone.id}. Не отражает время пребывания на природе.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                JournalAnalyticsCard(title = "Ритм выездов · 28 дней") {
                    Text("Последние 28 дней: ${activity.currentOutings} · предыдущие 28: ${activity.previousOutings}")
                    Text("Дней с выездами: ${activity.activeDays} из 28 · завершено: ${activity.currentCompleted}")
                    val weeks = remember(activity, today) { ru.dikora.app.data.journal.activityWeeks(activity, today) }
                    val maxWeek = (weeks.maxOfOrNull { it.outings } ?: 0).coerceAtLeast(1)
                    val weekFormat = java.time.format.DateTimeFormatter.ofPattern("dd.MM")
                    weeks.forEach { week ->
                        Text("${week.start.format(weekFormat)}–${week.end.format(weekFormat)} · ${week.outings} выездов · ${week.activeDays} активных дней", style = MaterialTheme.typography.bodySmall)
                        LinearProgressIndicator(progress = { week.outings.toFloat() / maxWeek }, modifier = Modifier.fillMaxWidth())
                    }
                    Text("Шкала относительно самого активного из четырёх интервалов.", style = MaterialTheme.typography.labelSmall)
                    Text("Сравнение фиксированных периодов по выбранному виду, независимо от фильтра дат выше.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                JournalAnalyticsCard(title = "Связь с планировщиком") {
                    when {
                        plannerLoadResult is PlannerLoadResult.Failure -> Text("Планы недоступны: ${plannerLoadResult.message}", color = MaterialTheme.colorScheme.error)
                        planCoverage == null -> Text("Загрузка планов…")
                        else -> {
                            Text("Выездов со связью: ${planCoverage.linkedOutings} · без связи: ${planCoverage.unlinkedOutings}")
                            Text("Завершённых связанных выездов: ${planCoverage.linkedCompletedOutings} · планов: ${planCoverage.plansWithEvidence}")
                            if (planCoverage.multiplePlanOutings > 0) Text("Выездов с несколькими планами: ${planCoverage.multiplePlanOutings}")
                            if (planCoverage.excludedPlanIdentities > 0) Text("Неоднозначных планов: ${planCoverage.excludedPlanIdentities}; выездов с неопределённой связью: ${planCoverage.uncertainOutings}", color = MaterialTheme.colorScheme.error)
                            Text("Связь с планом не подтверждает выполнение его целей.", style = MaterialTheme.typography.bodySmall)
                            tripDurationSummary?.let { summary ->
                                if (summary.compared == 0) Text("Нет однозначных завершённых выездов для сравнения времени.", style = MaterialTheme.typography.bodySmall)
                                else {
                                    Text("Сравнение времени · ${summary.compared} выездов", fontWeight = FontWeight.SemiBold)
                                    Text("Дольше плана: ${summary.longer} · короче: ${summary.shorter} · совпало: ${summary.equal}")
                                    Text("Только однозначные связи одного плана с одним завершённым выездом; сравнение с текущей длительностью плана, включая паузы.", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
            item {
                JournalAnalyticsCard(title = "Последние записи") {
                    if (confirmedOutings.isEmpty()) Text("Нет выездов в выбранном диапазоне.")
                    confirmedOutings.take(5).forEach { outing ->
                        TextButton(onClick = { onOpenOuting(outing.id) }, modifier = Modifier.fillMaxWidth()) {
                            Text("${outing.title} · ${outing.status.label} · ${formatDateTime(outing.startedAt)}")
                        }
                    }
                }
            }
            item {
                JournalAnalyticsCard(title = "Активность по месяцам") {
                    if (recentMonths.isEmpty()) Text("Сохранённых выездов пока нет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    recentMonths.forEach { (month, count) ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${formatJournalMonth(month)} · $count ${pluralJournal(count, "выезд", "выезда", "выездов")}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Box(
                                Modifier.fillMaxWidth().height(6.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                            ) {
                                Box(
                                    Modifier.fillMaxWidth(count.toFloat() / busiestMonthCount).height(6.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
            item {
                JournalAnalyticsCard(title = "Последние 6 календарных месяцев") {
                    Text("По выбранному виду выездов, независимо от фильтра дат. Месяцы без записей показаны как 0.", style = MaterialTheme.typography.bodySmall)
                    calendarMonths.forEach { (month, count) ->
                        Text("${formatJournalMonth(month)} · $count", style = MaterialTheme.typography.bodyMedium)
                        Box(Modifier.fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)) {
                            Box(Modifier.fillMaxWidth(count.toFloat() / calendarMax).height(6.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                        }
                    }
                }
            }
            item {
                JournalAnalyticsCard(title = "Сравнение годовой и сезонной активности") {
                    Text("По выбранному виду выездов за всю загруженную историю, независимо от фильтра дат. Только завершённые месяцы в часовом поясе устройства.", style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(enabled = comparisonYear > 2, onClick = { comparisonYear-- }) { Text("Раньше") }
                        Text(comparisonPeriod.labelFor(comparisonYear), style = MaterialTheme.typography.titleSmall)
                        TextButton(enabled = comparisonYear < today.year.coerceIn(2, 9998), onClick = { comparisonYear++ }) { Text("Позже") }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        JournalActivityPeriod.entries.forEach { option ->
                            FilterChip(selected = comparisonPeriod == option, onClick = { comparisonPeriod = option }, label = { Text(option.label) })
                        }
                    }
                    Text("Сравнение с: ${comparisonPeriod.labelFor(comparisonYear - 1)}", style = MaterialTheme.typography.bodySmall)
                    Text(comparison.summaryRu(), style = MaterialTheme.typography.bodyMedium)
                    comparison.months.forEach { entry ->
                        Text("${formatJournalMonth(entry.month)}: ${entry.recorded?.toString() ?: "—"} · ${formatJournalMonth(entry.previousMonth)}: ${entry.previousRecorded?.toString() ?: "—"}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("0 — нет сохранённых записей в доступном диапазоне; — нет истории. Не показатель фактического числа поездок.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                JournalAnalyticsCard(title = "Рыбалка · сохранённые результаты") {
                    if (recordedFishCounts.isEmpty() && recordedFishWeights.isEmpty()) {
                        Text("Нет сохранённых значений количества или веса. Пустые поля не считаются нулевым уловом.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        if (recordedFishCounts.isNotEmpty()) Text("Количество рыб по заполненным событиям: ${recordedFishCounts.sum()}", style = MaterialTheme.typography.bodyMedium)
                        if (recordedFishWeights.isNotEmpty()) Text("Сумма заполненных весов: ${formatDecimal(recordedFishWeights.sum())} кг", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (fishSpeciesUsage.isNotEmpty()) {
                        Text("Записи по видам · число событий", modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        fishSpeciesUsage.forEach { row ->
                            Text(buildString {
                                append("${row.species} · событий: ${row.resultEntries}")
                                row.recordedCountOrNull?.let { append(" · записано: $it шт.") }
                                if (row.uncountedResultEntries > 0) append(" · без количества: ${row.uncountedResultEntries}")
                            }, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    val monthsWithResults = fishResultsByMonth.entries.take(6)
                    if (monthsWithResults.isNotEmpty()) {
                        Text("Динамика по месяцам", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        monthsWithResults.forEach { (month, monthEvents) ->
                            val count = monthEvents.mapNotNull { it.fishCount?.takeIf { count -> count >= 0 }?.toLong() }.takeIf { it.isNotEmpty() }?.sum()
                            val weight = monthEvents.mapNotNull { it.fishWeight?.takeIf { weight -> weight.isFinite() && weight >= 0.0 } }.takeIf { it.isNotEmpty() }?.sum()
                            Text(buildList {
                                add(formatJournalMonth(month))
                                count?.let { add("$it шт.") }
                                weight?.let { add("${formatDecimal(it)} кг") }
                            }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                JournalAnalyticsCard(title = "Рыбалка · результативность и приманки") {
                    Text("Завершённые рыбалки: ${fishingStats.completedOutings}")
                    Text("С зарегистрированным уловом: ${fishingStats.outingsWithRecordedCatch}")
                    Text("Явно указан нулевой улов: ${fishingStats.outingsWithExplicitZeroCatch}")
                    Text("Результат неизвестен: ${fishingStats.outingsWithUnknownResult}")
                    Text("Количество рыб по журналу: ${journalStats.recordedFishCountOrNull?.toString() ?: "неизвестно"}")
                    if (journalStats.catchPartial) Text("Итоги неполные. Учтены только сохранённые корректные количества.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    if (journalStats.ambiguousFishingResultIds > 0) Text("Исключено неоднозначных ID улова: ${journalStats.ambiguousFishingResultIds}", style = MaterialTheme.typography.bodySmall)
                    if (journalStats.fishingOutingsWithoutKnownCount > 0) Text("Рыбалок без корректного количества: ${journalStats.fishingOutingsWithoutKnownCount}", style = MaterialTheme.typography.bodySmall)
                    Text("Записей без корректного количества: ${journalStats.fishingResultsWithoutValidCount}")
                    if (journalStats.excludedFishingResults > 0) Text("Исключено записей улова в выездах другого типа: ${journalStats.excludedFishingResults}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    fishingStats.lures.take(10).forEach { lure ->
                        Text(buildString {
                            append("${lure.lure} · ${lure.recordedFish} шт. по заполненным записям · ${lure.outingCount} выезд(ов)")
                            if (lure.uncountedResultEntries > 0) append(" · без количества: ${lure.uncountedResultEntries}")
                        }, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (fishingStats.luresWithoutKnownCount > 0) Text("Приманок без корректного количества улова: ${fishingStats.luresWithoutKnownCount}", style = MaterialTheme.typography.bodySmall)
                    Text("Статистика записей не доказывает эффективность приманки.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                JournalAnalyticsCard(title = "Охота · сохранённые события") {
                    if (huntingSummary.totalEvents == 0) {
                        Text("Нет однозначных сохранённых событий охоты.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        if (huntingSummary.observations > 0) Text("События наблюдения: ${huntingSummary.observations}", style = MaterialTheme.typography.bodyMedium)
                        if (huntingSummary.harvestEvents > 0) Text("События добычи: ${huntingSummary.harvestEvents}", style = MaterialTheme.typography.bodyMedium)
                        if (huntingSummary.unknownOutcome > 0) Text("События без указанного результата: ${huntingSummary.unknownOutcome}", style = MaterialTheme.typography.bodyMedium)
                        Text("Это число записей-событий, не количество животных.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (huntingSummary.wrongOutingKind > 0 || huntingSummary.ambiguousEventIds > 0) {
                        Text("Исключено: неверный тип выезда — ${huntingSummary.wrongOutingKind}, неоднозначные ID — ${huntingSummary.ambiguousEventIds}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            item {
                JournalAnalyticsCard(title = "Часто посещаемые места") {
                    when {
                        visitLinksResult == null -> Text("Загружаем историю мест…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        visitLinksResult is PlaceVisitLoadResult.Failure -> Text("История MAP временно недоступна: ${visitLinksResult.message}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        topPlaces.isEmpty() -> Text("Нет сохранённых связей выездов с существующими местами MAP.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else -> topPlaces.forEach { (id, count) -> Text("${placeById[id]?.name ?: return@forEach} · $count посещ.", style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
            item {
                JournalAnalyticsCard(title = "Использованное снаряжение · исторические снимки") {
                    when {
                        gearLoadError != null -> Text("История снаряжения недоступна: $gearLoadError", color = MaterialTheme.colorScheme.error)
                        !gearReady -> Text("Загрузка истории снаряжения…")
                        gearSelections.isEmpty() -> Text("Снимков снаряжения пока нет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    gearUsage.kits.forEach { usage -> Text("Комплект ${usage.name} · ${usage.outingCount} выезд(ов)", style = MaterialTheme.typography.bodyMedium) }
                    gearUsage.items.forEach { usage -> Text("${usage.name} · ${usage.outingCount} выезд(ов)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            item { Spacer(Modifier.height(DikoraTokens.pageGutter)) }
            }
        }
    }
}

@Composable
private fun JournalAnalyticsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

private fun formatJournalDuration(millis: Long): String {
    val totalMinutes = (millis.coerceAtLeast(0L) / 60_000L)
    val days = totalMinutes / (24 * 60)
    val hours = (totalMinutes % (24 * 60)) / 60
    val minutes = totalMinutes % 60
    return when {
        days > 0 -> "$days дн. $hours ч."
        hours > 0 -> "$hours ч. $minutes мин."
        else -> "$minutes мин."
    }
}

private fun formatJournalMonth(month: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))).replaceFirstChar { it.titlecase(Locale("ru")) }

private fun formatDecimal(value: Double): String = String.format(Locale.ROOT, "%.2f", value).trimEnd('0').trimEnd('.')

private fun pluralJournal(value: Int, one: String, few: String, many: String): String = when {
    value % 100 in 11..14 -> many
    value % 10 == 1 -> one
    value % 10 in 2..4 -> few
    else -> many
}

private enum class HistoryDatePickerTarget { START, END }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JournalHistoryDatePickerDialog(
    initialDate: LocalDate?,
    onDismiss: () -> Unit,
    onDateSelected: (LocalDate) -> Unit
) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = pickerState.selectedDateMillis != null,
                onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        onDateSelected(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                }
            ) { Text("Выбрать") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    ) {
        DatePicker(state = pickerState)
    }
}

/** Keep diary typography on a theme surface; a decorative photo appears only when there is room. */
@Composable
private fun JournalCatalogueHeading() {
    val colors = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val showPhoto = showDikoraContainerIllustration(maxWidth.value, fontScale)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = DikoraTokens.heroRadius,
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = BorderStroke(1.dp, colors.outlineVariant),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = DikoraTokens.controlRadius, color = colors.primaryContainer) {
                    DalveterStyledIcon(key = DalveterIconKey.BOOK, contentDescription = null,
                        tint = colors.onPrimaryContainer, modifier = Modifier.padding(10.dp).size(DikoraTokens.iconMedium))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Дневник", modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                        color = colors.onSurface)
                    Text("Выезды, наблюдения и воспоминания", style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant)
                }
                if (showPhoto) {
                    DikoraAssetImage("images/planner_hero.jpg", null, Modifier.size(width = 112.dp, height = 88.dp), maxEdge = 640)
                }
            }
        }
    }
}

/** Real actions retain their callbacks and become full-width when labels need extra room. */
@Composable
private fun JournalAdaptivePair(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
    showSecond: Boolean = true,
) {
    val gap = DikoraTokens.spaceSmall
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (!showSecond) {
            first(Modifier.fillMaxWidth())
        } else if (dikoraTileColumns(maxWidth.value, fontScale, 2, 164f, gap.value) == 1) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                first(Modifier.weight(1f))
                second(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ActiveOutingCard(
    outing: OutingEntity,
    gear: JournalGearSelection?,
    onOpen: () -> Unit,
    onPauseResume: () -> Unit,
    onFinish: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = colors.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(journalKindDrawable(outing.kind)), null, tint = colors.onPrimaryContainer)
                Text(
                    if (outing.status == OutingStatus.PAUSED) "  ВЫЕЗД НА ПАУЗЕ" else "  АКТИВНЫЙ ВЫЕЗД",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onPrimaryContainer,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(outing.title, style = MaterialTheme.typography.headlineSmall, color = colors.onPrimaryContainer, fontWeight = FontWeight.Bold)
            Text("${outing.kind.label} · ${formatDateTime(outing.startedAt)}", color = colors.onPrimaryContainer.copy(alpha = 0.82f), style = MaterialTheme.typography.bodySmall)
            outing.place?.let { Text("⌖  $it", color = colors.onPrimaryContainer.copy(alpha = 0.82f), style = MaterialTheme.typography.bodySmall) }
            gearSummary(gear)?.let { summary ->
                Text(
                    summary,
                    color = colors.onPrimaryContainer.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(14.dp))
            ActiveOutingActions(outing.status == OutingStatus.ACTIVE, onPauseResume, onOpen)
            DikoraSecondaryButton(onClick = onFinish, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Icon(painterResource(R.drawable.dv_action_success), null)
                Spacer(Modifier.width(6.dp))
                Text("Завершить выезд")
            }
        }
    }
}

@Composable
private fun ActiveOutingActions(active: Boolean, onPauseResume: () -> Unit, onOpen: () -> Unit) {
    val pauseLabel = "Пауза"
    val resumeLabel = "Продолжить"
    val detailsLabel = "Подробнее"
    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val padding = ButtonDefaults.ContentPadding
    val horizontalPadding = padding.calculateLeftPadding(direction) + padding.calculateRightPadding(direction)
    val toggleLabelWidth = with(density) {
        maxOf(
            measurer.measure(AnnotatedString(pauseLabel), style, maxLines = 1, softWrap = false).size.width,
            measurer.measure(AnnotatedString(resumeLabel), style, maxLines = 1, softWrap = false).size.width
        ).toDp()
    }
    val detailsLabelWidth = with(density) {
        measurer.measure(AnnotatedString(detailsLabel), style, maxLines = 1, softWrap = false).size.width.toDp()
    }
    val gap = 8.dp
    val iconSize = 24.dp
    val iconGap = 4.dp
    val minimumWidth = horizontalPadding + maxOf(toggleLabelWidth + iconSize + iconGap, detailsLabelWidth)
    val toggle: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedButton(onClick = onPauseResume, modifier = modifier.heightIn(min = 56.dp),
            contentPadding = padding, shape = DikoraTokens.controlRadius) {
            Icon(if (active) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null,
                modifier = Modifier.size(iconSize))
            Spacer(Modifier.width(iconGap))
            Text(if (active) pauseLabel else resumeLabel)
        }
    }
    val details: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedButton(onClick = onOpen, modifier = modifier.heightIn(min = 56.dp),
            contentPadding = padding, shape = DikoraTokens.controlRadius) {
            Text(detailsLabel)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Reserve room for either status, so pausing cannot move the other action.
        if ((maxWidth - gap) / 2 < minimumWidth + 1.dp) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
                toggle(Modifier.fillMaxWidth())
                details(Modifier.fillMaxWidth())
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                toggle(Modifier.weight(1f))
                details(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun OutingListCard(
    outing: OutingEntity,
    gear: JournalGearSelection?,
    repository: JournalRepository,
    journalGearRepository: JournalGearRepository,
    isFavorite: Boolean,
    favoriteAvailable: Boolean,
    onToggleFavorite: () -> Unit,
    onOpen: () -> Unit
) {
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column {
            Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp)
                        .shadow(1.dp, DikoraTokens.controlRadius, clip = false)
                        .background(MaterialTheme.colorScheme.primaryContainer, DikoraTokens.controlRadius),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(journalKindDrawable(outing.kind)), null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Column(Modifier.padding(start = 13.dp).weight(1f)) {
                    Text(outing.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = if (LocalDensity.current.fontScale >= 1.3f) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
                    Text("${outing.kind.label} · ${outing.status.label}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(formatDateTime(outing.startedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    outing.place?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    gearSummary(gear)?.let { summary ->
                        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = if (LocalDensity.current.fontScale >= 1.3f) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                IconButton(onClick = onToggleFavorite, enabled = favoriteAvailable, modifier = Modifier.size(DikoraTokens.touchTarget)) {
                    Icon(if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = if (isFavorite) "Убрать из избранного" else "Добавить в избранное", tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            LocalExportButton(
                request = ru.dikora.app.data.export.LocalExportRequest("JOURNAL", "OUTING", outing.id, "JOURNAL-${outing.title}")
            )
        }
    }
}

@Composable
private fun JournalEmptyState(kind: OutingKind) {
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            DikoraAssetImage(
                assetPath = "visual/dv_state_empty_diary.webp",
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                contentDescription = "Дневник выездов",
                modifier = Modifier.fillMaxWidth().height(110.dp),
                shape = DikoraTokens.cardRadius,
                fallbackIcon = kindIcon(kind)
            )
            Spacer(Modifier.height(12.dp))
            Text("Записей выездов пока нет", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Начни выезд, чтобы сохранить его ход, трофеи и результат.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun JournalFilteredEmptyState(message: String, onReset: () -> Unit) {
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            Text("Выезды не найдены", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onReset) { Text("Сбросить поиск и фильтры") }
        }
    }
}

@Composable
private fun JournalDetailScreen(
    outingId: String,
    repository: JournalRepository,
    gearRepository: GearRepository,
    journalGearRepository: JournalGearRepository,
    gearRecordsResult: JournalGearListResult?,
    onReloadGear: () -> Unit,
    onGearSaved: (String, JournalGearSelection?) -> Unit,
    savedPlaces: List<PlaceEntry>,
    placeVisitStore: PlaceVisitStore,
    linkedPlans: List<PlannerPlan>,
    onOpenPlace: (String) -> Unit,
    onOpenPlan: (String) -> Unit,
    onOpenGearCatalog: () -> Unit,
    knowledgeAvailable: Boolean,
    knowledgeReferenceOpen: Boolean,
    onOpenKnowledge: () -> Unit,
    weatherRepository: WeatherRepository?,
    onOpenWeather: (String?) -> Unit,
    onOpenCommunity: (String) -> Unit,
    onOpenFieldMode: (String) -> Unit,
    onBack: () -> Unit,
    perform: (JournalAction, (() -> Unit)?) -> Unit
) {
    val detail by remember(repository, outingId) { repository.observeOutingWithEvents(outingId) }.collectAsState(initial = null)
    var editingOuting by rememberSaveable(outingId) { mutableStateOf(false) }
    var finishingComment by key(outingId) {
        rememberSaveable(stateSaver = FinishOutingDraftSaver) { mutableStateOf<String?>(null) }
    }
    var showDeleteOuting by remember { mutableStateOf(false) }
    val eventEditor = rememberJournalEventEditorSelection(outingId)
    var editingEvent by eventEditor.editingEvent
    var creatingEvent by eventEditor.creatingEvent
    var deletingEvent by remember { mutableStateOf<JournalEventWithPhotos?>(null) }
    var viewingPhoto by remember { mutableStateOf<JournalPhotoEntity?>(null) }
    var showGearPicker by remember(outingId) { mutableStateOf(false) }
    var gearExpected by remember(outingId) { mutableStateOf<JournalGearExpectation?>(null) }
    var gearCatalogResult by remember { mutableStateOf<GearLoadResult?>(null) }
    var gearCatalogLoading by remember { mutableStateOf(false) }
    var gearCatalogRetry by remember { mutableLongStateOf(0L) }
    var savingGear by remember { mutableStateOf(false) }
    val gearSelection = (gearRecordsResult as? JournalGearListResult.Success)?.records?.get(outingId)

    LaunchedEffect(showGearPicker, gearRepository, gearCatalogRetry) {
        if (showGearPicker) {
            gearCatalogLoading = true
            gearCatalogResult = try {
                withContext(Dispatchers.IO) { gearRepository.load() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                GearLoadResult.Failure(error.message ?: "Не удалось открыть инвентарь DALVETER GEAR.")
            } finally {
                gearCatalogLoading = false
            }
        }
    }

    val outing = detail?.outing
    val weatherLoadResult = weatherRepository?.load()
    val weatherLoadError = (weatherLoadResult as? WeatherLoadResult.Failure)?.message
    val weatherRows = (weatherLoadResult as? WeatherLoadResult.Success)?.observations.orEmpty()
        .filter { it.outingId == outingId }
        .sortedByDescending(WeatherObservation::observedAt)
    val outingLinkResult = remember(outing?.id, outing?.updatedAt, placeVisitStore) {
        outing?.let { current ->
            when (val loaded = placeVisitStore.load()) {
                is PlaceVisitLoadResult.Success -> Pair(true, placeVisitStore.effectivePlaceId(loaded.links, current.id, current.updatedAt))
                is PlaceVisitLoadResult.Failure -> Pair(false, null)
            }
        }
    }
    val linkedPlace = outingLinkResult?.second?.let { id -> savedPlaces.firstOrNull { it.id == id } }
    if (outing == null) {
        Column(Modifier.fillMaxSize().padding(DikoraTokens.pageGutter)) {
            TextButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null); Text("  К дневнику") }
            Text("Запись не найдена.", style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null); Text("  Дневник")
            }
            Text(outing.status.label.uppercase(Locale("ru")), modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
        }
        Text(outing.title, modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("${outing.kind.label} · ${formatDateTime(outing.startedAt)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = { onOpenFieldMode(outing.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight).padding(top = 6.dp), shape = DikoraTokens.controlRadius) {
            Text("Открыть поездку в FIELD MODE")
        }
        if (knowledgeAvailable) TextButton(onClick = onOpenKnowledge, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null); Text("  Открыть офлайн-справочник, не закрывая выезд")
        }
        if (weatherRepository != null) TextButton(onClick = { onOpenWeather(outing.id) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Cloud, contentDescription = null)
            Text("  Погодные записи выезда · ${weatherRows.size}")
        }
        TextButton(onClick = { onOpenCommunity(outing.id) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Person, contentDescription = null)
            Text("  Подготовить личный черновик COMMUNITY из этого выезда")
        }
        val intervalEnd = when (outing.status) {
            OutingStatus.ACTIVE -> System.currentTimeMillis()
            OutingStatus.PAUSED -> outing.pausedAt ?: System.currentTimeMillis()
            OutingStatus.COMPLETED -> outing.completedAt ?: outing.updatedAt
        }
        DetailLine(Icons.Rounded.Timer, "Календарный интервал: ${formatJournalDuration(intervalEnd - outing.startedAt)} · паузы входят")
        LocalExportButton(
            request = ru.dikora.app.data.export.LocalExportRequest("JOURNAL", "OUTING", outing.id, "JOURNAL-${outing.title}")
        )
        outing.place?.let { DetailLine(Icons.Rounded.Place, it) }
        linkedPlace?.let { place ->
            if (outing.place != place.name) DetailLine(Icons.Rounded.Place, "Сохранённое место: ${place.name}")
            if (place.latitude != null && place.longitude != null) {
                DetailLine(Icons.Rounded.Place, "Координаты: ${place.latitude}, ${place.longitude} · только на устройстве")
            }
            TextButton(onClick = { onOpenPlace(place.id) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Place, contentDescription = null)
                Text("  Место и история посещений")
            }
        }
        outing.note?.let { DetailLine(Icons.Rounded.Edit, it) }
        if (weatherRepository != null) {
            Text("ПОГОДНЫЙ ДНЕВНИК", modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text("Записи хранятся отдельно от JOURNAL и связаны стабильным ID выезда. Все показанные значения внесены пользователем.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (weatherLoadError != null) Text("Не удалось прочитать погодный дневник: $weatherLoadError", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            else if (weatherRows.isEmpty()) Text("Погодных записей к этому выезду пока нет.", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            weatherRows.forEach { row ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(11.dp)) {
                        Text("${formatDateTime(row.observedAt)} · ${row.locationName.ifBlank { "место не указано" }}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        val facts = listOfNotNull(
                            row.temperatureC?.let { "${it} °C" },
                            row.windSpeedMps?.let { "ветер ${it} м/с" },
                            row.precipitationMm?.let { "осадки ${it} мм" },
                            row.pressureHpa?.let { "${it} гПа" }
                        )
                        if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        if (row.comment.isNotBlank()) Text(row.comment, style = MaterialTheme.typography.bodySmall)
                        Text("${row.kind.label} · пользовательская запись, не официальный прогноз", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            TextButton(onClick = { onOpenWeather(outing.id) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть погодные записи и дневник") }
        }
        outing.completedAt?.let { DetailLine(Icons.Rounded.CheckCircle, "Завершён ${formatDateTime(it)}") }
        outing.finalComment?.let {
            Spacer(Modifier.height(8.dp))
            Text("ИТОГ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.1.sp)
            Text(it, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(14.dp))
        JournalGearSection(
            selection = gearSelection,
            loading = gearRecordsResult == null,
            loadError = (gearRecordsResult as? JournalGearListResult.Failure)?.message,
            editable = outing.status != OutingStatus.COMPLETED,
            onChoose = {
                if (gearRecordsResult is JournalGearListResult.Success) {
                    gearExpected = JournalGearExpectation(gearSelection)
                    gearCatalogResult = null
                    showGearPicker = true
                }
            },
            onRetry = onReloadGear,
            onOpenGearCatalog = onOpenGearCatalog
        )
        if (linkedPlans.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("СВЯЗАННЫЕ ПЛАНЫ · ${linkedPlans.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            linkedPlans.forEach { plan ->
                TextButton(onClick = { onOpenPlan(plan.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text("${plan.title} · открыть PLANNER", modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Start)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        JournalAdaptivePair(
            showSecond = outing.status != OutingStatus.COMPLETED,
            first = { actionModifier ->
                DikoraSecondaryButton(onClick = { editingOuting = true }, modifier = actionModifier) {
                    Icon(painterResource(R.drawable.dv_action_edit), null); Spacer(Modifier.width(5.dp)); Text("Редактировать")
                }
            },
            second = { actionModifier ->
                if (outing.status == OutingStatus.ACTIVE) {
                    DikoraSecondaryButton(onClick = { perform({ repository.pauseOuting(outing.id) }, null) }, modifier = actionModifier) {
                        Icon(painterResource(R.drawable.dv_action_pause), null); Spacer(Modifier.width(5.dp)); Text("Пауза")
                    }
                } else if (outing.status == OutingStatus.PAUSED) {
                    DikoraSecondaryButton(onClick = { perform({ repository.resumeOuting(outing.id) }, null) }, modifier = actionModifier) {
                        Icon(painterResource(R.drawable.dv_action_play), null); Spacer(Modifier.width(5.dp)); Text("Продолжить")
                    }
                }
            },
        )
        if (outing.status != OutingStatus.COMPLETED) {
            Button(onClick = { creatingEvent = true }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).heightIn(min = DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) {
                Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(7.dp)); Text("Добавить событие")
            }
            DikoraSecondaryButton(onClick = {
                if (outing.id == outingId) finishingComment = outing.finalComment.orEmpty()
            }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Icon(painterResource(R.drawable.dv_action_success), null); Spacer(Modifier.width(7.dp)); Text("Завершить выезд")
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("ХРОНОЛОГИЯ · ${detail?.events?.size ?: 0}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.1.sp)
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        if (detail?.events.isNullOrEmpty()) {
            Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Text("События выезда появятся здесь. Добавляй заметки, результаты и фотографии.", modifier = Modifier.padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            detail!!.events.sortedBy { it.event.occurredAt }.forEach { eventWithPhotos ->
                JournalEventCard(
                    item = eventWithPhotos,
                    onEdit = { editingEvent = eventWithPhotos.event },
                    onDelete = { deletingEvent = eventWithPhotos },
                    onPhotoClick = { viewingPhoto = it }
                )
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
            }
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
        TextButton(onClick = { showDeleteOuting = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.dv_action_trash), null, tint = MaterialTheme.colorScheme.error)
            Text("  Удалить выезд", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
    }

    if (editingOuting) OutingFormDialog(
        initial = outing,
        defaultKind = outing.kind,
        savedPlaces = savedPlaces,
        initialPlaceId = outingLinkResult?.second,
        initialLinkKnown = outingLinkResult?.first == true,
        knowledgeAvailable = knowledgeAvailable,
        knowledgeReferenceOpen = knowledgeReferenceOpen,
        onOpenKnowledge = onOpenKnowledge,
        onDismiss = { editingOuting = false },
        onSave = { values ->
            perform({ repository.updateOuting(outing.id, values.kind, values.title, values.startedAt, values.place, values.note, values.finalComment, values.placeLinkChange) }) { editingOuting = false }
        },
        onAutoSave = { values ->
            perform({ repository.updateOuting(outing.id, values.kind, values.title, values.startedAt, values.place, values.note, values.finalComment, values.placeLinkChange) }, null)
        }
    )
    finishingComment?.takeIf { outing.id == outingId && outing.status != OutingStatus.COMPLETED }?.let { comment ->
        FinishOutingDialog(
            comment = comment,
            onCommentChange = { finishingComment = it },
            onDismiss = { finishingComment = null }
        ) {
            repository.completeOuting(outing.id, comment)
            finishingComment = null
        }
    }
    if (showDeleteOuting) ConfirmDeleteDialog(
        title = "Удалить выезд?",
        body = "Выезд, события и связанные фотографии будут удалены с устройства. Это действие нельзя отменить.",
        onDismiss = { showDeleteOuting = false }
    ) {
        perform({
            repository.deleteOuting(outing.id)
            journalGearRepository.removeOuting(outing.id).getOrElse { cleanupError ->
                throw IllegalStateException(
                    "Выезд удалён, но не удалось очистить его локальную связь со снаряжением: ${cleanupError.message}"
                )
            }
            onGearSaved(outing.id, null)
        }) { showDeleteOuting = false; onBack() }
    }
    if (creatingEvent || editingEvent != null) {
        EventEditorDialog(
            kind = outing.kind,
            event = editingEvent,
            existingPhotoCount = detail?.events?.firstOrNull { it.event.id == editingEvent?.id }?.photos?.size ?: 0,
            onDismiss = { creatingEvent = false; editingEvent = null }
        ) { draft, photoUris ->
            val existing = editingEvent
            if (existing == null) {
                perform({ repository.addEvent(outing.id, draft, photoUris) }) { creatingEvent = false }
            } else {
                val updated = draft.toEntity(existing)
                perform({ repository.updateEvent(updated, photoUris, expectedEvent = existing) }) { editingEvent = null }
            }
        }
    }
    deletingEvent?.let { observed ->
        ConfirmDeleteDialog(
            title = "Удалить событие?",
            body = "Событие и прикреплённые к нему фотографии будут удалены.",
            onDismiss = { deletingEvent = null }
        ) {
            deletingEvent = null
            perform({ repository.deleteEvent(observed.event.id, expected = observed) }, null)
        }
    }
    viewingPhoto?.let { photo ->
        val context = LocalContext.current
        val store = remember(context) { InternalJournalPhotoStore(context) }
        PhotoViewerDialog(store.file(photo.localFileName), onDismiss = { viewingPhoto = null })
    }
    if (showGearPicker) {
        JournalGearPickerDialog(
            current = gearExpected?.selection,
            catalogResult = gearCatalogResult,
            loading = gearCatalogLoading,
            saving = savingGear,
            onRetry = { gearCatalogRetry++ },
            onDismiss = { if (!savingGear) showGearPicker = false },
            onSave = { selectedItemIds, selectedKitId ->
                val catalog = (gearCatalogResult as? GearLoadResult.Success)?.snapshot
                val expected = gearExpected
                if (catalog != null && expected != null && !savingGear) {
                    savingGear = true
                    perform({
                        try {
                            val saved = journalGearRepository.saveSelection(
                                outingId = outing.id,
                                selectedItemIds = selectedItemIds,
                                selectedKitId = selectedKitId,
                                catalog = catalog,
                                expected = expected
                            ).getOrThrow()
                            onGearSaved(outing.id, saved)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            showGearPicker = false
                            onReloadGear()
                            throw error
                        } finally {
                            savingGear = false
                        }
                    }) { showGearPicker = false }
                }
            }
        )
    }
}

@Composable
private fun JournalGearSection(
    selection: JournalGearSelection?,
    loading: Boolean,
    loadError: String?,
    editable: Boolean,
    onChoose: () -> Unit,
    onRetry: () -> Unit,
    onOpenGearCatalog: () -> Unit
) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("СНАРЯЖЕНИЕ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.1.sp)
            Spacer(Modifier.height(8.dp))
            when {
                loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("  Загружаем историю снаряжения…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                loadError != null -> {
                    Text(loadError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRetry) { Text("Повторить загрузку") }
                }
                selection == null -> Text(
                    "Снаряжение не выбрано. Это необязательно — выезд можно продолжить без него.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> {
                    selection.kit?.let { kit ->
                        Text("Комплект: ${kit.name}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        if (kit.items.isEmpty()) {
                            Text("В комплекте не было предметов.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            kit.items.forEach { item -> JournalGearItemLine(item, prefix = "В комплекте") }
                        }
                    }
                    val kitItemIds = selection.kit?.items?.mapTo(mutableSetOf()) { it.id }.orEmpty()
                    selection.items.filterNot { it.id in kitItemIds }
                        .forEach { item -> JournalGearItemLine(item, prefix = "Предмет") }
                }
            }
            if (editable && loadError == null && !loading) {
                OutlinedButton(
                    onClick = onChoose,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    shape = DikoraTokens.controlRadius
                ) {
                    Text(if (selection == null) "Добавить снаряжение" else "Изменить снаряжение")
                }
            }
            if (selection != null) {
                TextButton(onClick = onOpenGearCatalog, modifier = Modifier.fillMaxWidth()) {
                    Text("Открыть текущий каталог GEAR")
                }
            }
        }
    }
}

@Composable
private fun JournalGearItemLine(item: ru.dikora.app.data.journal.JournalGearItemSnapshot, prefix: String) {
    Text(
        "$prefix · ${item.name} · ${item.category} · ${item.brandModel}",
        modifier = Modifier.padding(top = 4.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun JournalGearPickerDialog(
    current: JournalGearSelection?,
    catalogResult: GearLoadResult?,
    loading: Boolean,
    saving: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (Set<String>, String?) -> Unit
) {
    var selectedItemIds by remember(current) { mutableStateOf(current?.items?.map { it.id }?.toSet().orEmpty()) }
    var selectedKitId by remember(current) { mutableStateOf(current?.kit?.id) }
    var query by remember { mutableStateOf("") }
    val catalog = (catalogResult as? GearLoadResult.Success)?.snapshot
    val catalogValid = catalog != null && catalog.items.all { it.id.isNotBlank() } &&
        catalog.items.map { it.id }.distinct().size == catalog.items.size &&
        catalog.kits.all { it.id.isNotBlank() } && catalog.kits.map { it.id }.distinct().size == catalog.kits.size

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Снаряжение выезда") },
        text = {
            when {
                loading -> Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                catalogResult is GearLoadResult.Failure -> Column {
                    Text(catalogResult.message, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRetry) { Text("Повторить") }
                }
                catalog != null && !catalogValid -> Text("В каталоге неоднозначные идентификаторы. Обнови данные GEAR.", color = MaterialTheme.colorScheme.error)
                catalog != null -> {
                    val normalized = LocalTextQuery(query)
                    val visibleItems = catalog.items.filter { item ->
                        normalized.matches(sequenceOf(item.name, item.brand.orEmpty(), item.model.orEmpty(), item.category.label))
                    }.sortedBy { it.name.lowercase(Locale.ROOT) }
                    val liveIds = catalog.items.mapTo(mutableSetOf()) { it.id }
                    val archivedItems = current?.items.orEmpty().filter { it.id in selectedItemIds && it.id !in liveIds }
                        .filter { item ->
                            normalized.matches(sequenceOf(item.name, item.brand.orEmpty(), item.model.orEmpty(), item.category))
                        }
                    val archivedKit = current?.kit?.takeIf { kit -> catalog.kits.none { it.id == kit.id } && selectedKitId == kit.id }
                    Column(Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
                        Text("Готовый комплект", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyColumn(Modifier.heightIn(max = 110.dp)) {
                            item(key = "kit-none") {
                                Row(
                                    Modifier.fillMaxWidth().clickable { selectedKitId = null }.padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selectedKitId == null, onClick = null)
                                    Text("Без комплекта", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            items(catalog.kits, key = { "catalog-kit-${it.id}" }) { kit ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { selectedKitId = kit.id }.padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selectedKitId == kit.id, onClick = null)
                                    Column {
                                        Text(kit.name, style = MaterialTheme.typography.bodyMedium)
                                        Text("${kit.itemIds.size} предмет(ов)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            archivedKit?.let { kit ->
                                item(key = "saved-kit-${kit.id}") {
                                    Row(
                                        Modifier.fillMaxWidth().clickable { selectedKitId = kit.id }.padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = true, onClick = null)
                                        Column {
                                            Text(kit.name, style = MaterialTheme.typography.bodyMedium)
                                            Text("Сохранённый снимок · комплект удалён из GEAR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                        Text("Предметы инвентаря", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it.take(LocalTextQuery.MAX_LENGTH) },
                            label = { Text("Поиск по инвентарю") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        LazyColumn(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 220.dp)) {
                            if (visibleItems.isEmpty() && archivedItems.isEmpty()) {
                                item(key = "gear-empty") {
                                    Text(
                                        if (catalog.items.isEmpty()) "Инвентарь пуст. Можно сохранить выезд без снаряжения или выбрать комплект."
                                        else "По запросу ничего не найдено.",
                                        modifier = Modifier.padding(12.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            items(visibleItems, key = { "item-${it.id}" }) { item ->
                                GearItemChoice(
                                    name = item.name,
                                    details = "${item.category.label} · ${listOfNotNull(item.brand, item.model).joinToString(" ").ifBlank { "Без бренда и модели" }}",
                                    checked = item.id in selectedItemIds,
                                    onCheckedChange = { checked ->
                                        selectedItemIds = if (checked) selectedItemIds + item.id else selectedItemIds - item.id
                                    }
                                )
                            }
                            items(archivedItems, key = { "archived-${it.id}" }) { item ->
                                GearItemChoice(
                                    name = item.name,
                                    details = "${item.category} · ${item.brandModel} · снимок из истории",
                                    checked = true,
                                    onCheckedChange = { checked -> if (!checked) selectedItemIds = selectedItemIds - item.id }
                                )
                            }
                        }
                    }
                }
                else -> Text("Каталог GEAR пока не загружен.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(selectedItemIds, selectedKitId) },
                enabled = catalogValid && !loading && !saving
            ) { Text(if (saving) "Сохраняем…" else "Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text("Отмена") }
        }
    )
}

@Composable
private fun GearItemChoice(name: String, details: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(details, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun gearSummary(selection: JournalGearSelection?): String? {
    if (selection == null) return null
    return buildList {
        selection.kit?.let { kit ->
            val memberNames = kit.items.joinToString { it.name }
            add(if (memberNames.isBlank()) "Комплект: ${kit.name}" else "Комплект: ${kit.name} ($memberNames)")
        }
        val kitItemIds = selection.kit?.items?.mapTo(mutableSetOf()) { it.id }.orEmpty()
        val extraItems = selection.items.filterNot { it.id in kitItemIds }
        if (extraItems.isNotEmpty()) add("Предметы: ${extraItems.joinToString { it.name }}")
    }.joinToString(" · ").ifBlank { "Снаряжение не выбрано" }
}

@Composable
private fun DetailLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Text("  $text", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun JournalEventCard(
    item: JournalEventWithPhotos,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPhotoClick: (JournalPhotoEntity) -> Unit
) {
    val event = item.event
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Text(event.type.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(formatDateTime(event.occurredAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(5.dp))
            Text(event.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            eventSummary(event).forEach { line -> Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            event.comment?.let { Text(it, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium) }
            if (item.photos.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                val fontScale = LocalDensity.current.fontScale
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = dikoraTileColumns(maxWidth.value, fontScale, 2, 132f, 7f)
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        item.photos.withIndex().toList().chunked(columns).forEach { group ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                group.forEach { (index, photo) ->
                                    Surface(
                                        onClick = { onPhotoClick(photo) },
                                        modifier = Modifier.weight(1f).heightIn(min = DikoraTokens.touchTarget),
                                        shape = DikoraTokens.subtleRadius,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    ) {
                                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(painterResource(R.drawable.dv_action_gallery), null,
                                                modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                            Text(" Фото ${index + 1}", style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSecondaryContainer)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            JournalAdaptivePair(
                first = { actionModifier ->
                    TextButton(onClick = onEdit, modifier = actionModifier.heightIn(min = DikoraTokens.touchTarget)) {
                        Text("Изменить")
                    }
                },
                second = { actionModifier ->
                    TextButton(onClick = onDelete, modifier = actionModifier.heightIn(min = DikoraTokens.touchTarget)) {
                        Text("Удалить", color = MaterialTheme.colorScheme.error)
                    }
                },
            )
        }
    }
}

private fun eventSummary(event: JournalEventEntity): List<String> = buildList {
    event.fishSpecies?.let { add("Вид рыбы: $it") }
    event.fishCount?.let { add("Количество: $it") }
    event.fishWeight?.let { add("Вес: $it кг") }
    event.fishLength?.let { add("Длина: $it см") }
    event.lure?.let { add("Приманка: $it") }
    event.tackle?.let { add("Снасти: $it") }
    event.animalSpecies?.let { add("Вид животного: $it") }
    event.huntOutcome?.let { add("Тип: ${it.label}") }
    event.placeName?.let { add("Место: $it") }
}

private fun plannerLaunchJournalNote(launch: PlannerJournalLaunch): String = buildString {
    if (launch.goals.isNotBlank()) {
        append("Цели из плана:\n")
        append(launch.goals.trim())
    }
    if (launch.notes.isNotBlank()) {
        if (isNotEmpty()) append("\n\n")
        append("Заметки из плана:\n")
        append(launch.notes.trim())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OutingFormDialog(
    initial: OutingEntity?,
    defaultKind: OutingKind,
    savedPlaces: List<PlaceEntry>,
    initialPlaceId: String?,
    initialLinkKnown: Boolean,
    initialPlaceName: String? = null,
    prefill: PlannerJournalLaunch? = null,
    onDismiss: () -> Unit,
    onSave: (OutingFormValues) -> Unit,
    onAutoSave: ((OutingFormValues) -> Unit)? = null,
    saving: Boolean = false,
    linkRetryMessage: String? = null,
    knowledgeAvailable: Boolean = false,
    knowledgeReferenceOpen: Boolean = false,
    onOpenKnowledge: () -> Unit = {}
) {
    var kind by rememberSaveable(initial?.id, prefill?.planId) { mutableStateOf(initial?.kind ?: prefill?.type?.toJournalKind() ?: defaultKind) }
    var title by rememberSaveable(initial?.id, prefill?.planId) { mutableStateOf(initial?.title ?: prefill?.title.orEmpty()) }
    var place by rememberSaveable(initial?.id, prefill?.planId, initialPlaceName) { mutableStateOf(initial?.place ?: prefill?.placeName ?: initialPlaceName.orEmpty()) }
    var note by rememberSaveable(initial?.id, prefill?.planId) { mutableStateOf(initial?.note ?: prefill?.let(::plannerLaunchJournalNote).orEmpty()) }
    var finalComment by rememberSaveable(initial?.id) { mutableStateOf(initial?.finalComment.orEmpty()) }
    var startedAt by rememberSaveable(initial?.id) { mutableLongStateOf(initial?.startedAt ?: System.currentTimeMillis()) }
    var selectedSavedPlaceId by rememberSaveable(initial?.id, initialPlaceId) { mutableStateOf(initialPlaceId) }
    var savedPlaceTouched by rememberSaveable(initial?.id) { mutableStateOf(false) }
    var showSavedPlaceMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    fun currentValues() = OutingFormValues(
        kind, title.trim(), startedAt, place, note, finalComment, selectedSavedPlaceId,
        if (initial == null || savedPlaceTouched) PlaceLinkChange.Set(selectedSavedPlaceId) else PlaceLinkChange.Keep
    )
    fun openKnowledgeReference() {
        showDatePicker = false
        showTimePicker = false
        onOpenKnowledge()
    }

    LaunchedEffect(initial?.id, kind, title, startedAt, place, note, finalComment, selectedSavedPlaceId) {
        if (initial != null && initial.status != OutingStatus.COMPLETED && title.isNotBlank()) {
            delay(700)
            onAutoSave?.invoke(currentValues())
        }
    }

    if (!knowledgeReferenceOpen) AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (initial == null) "Начать выезд" else "Редактировать выезд", fontWeight = FontWeight.Bold) },
        text = {
            if (linkRetryMessage != null) Text(linkRetryMessage) else Column(Modifier.heightIn(max = 540.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutingKind.entries.forEach { option ->
                        FilterChip(selected = kind == option, onClick = { kind = option }, label = { Text(option.label) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название выезда *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    DalveterStyledActionCalendarIcon(contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Начало: ${formatDateTime(startedAt)}")
                }
                OutlinedButton(onClick = { showTimePicker = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    DalveterStyledIcon(key = DalveterIconKey.CLOCK, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Изменить время")
                }
                OutlinedTextField(value = place, onValueChange = { place = it }, label = { Text("Место (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Box {
                    OutlinedButton(onClick = { showSavedPlaceMenu = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                        Text(
                            selectedSavedPlaceId?.let { id ->
                                savedPlaces.firstOrNull { it.id == id }?.name ?: "Сохранённое место недоступно"
                            } ?: "Без связи с сохранённым местом",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(expanded = showSavedPlaceMenu, onDismissRequest = { showSavedPlaceMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Без связи с сохранённым местом") },
                            onClick = {
                                selectedSavedPlaceId = null
                                savedPlaceTouched = true
                                showSavedPlaceMenu = false
                            }
                        )
                        savedPlaces.forEach { savedPlace ->
                            DropdownMenuItem(
                                text = { Text(savedPlace.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                onClick = {
                                    selectedSavedPlaceId = savedPlace.id
                                    savedPlaceTouched = true
                                    showSavedPlaceMenu = false
                                }
                            )
                        }
                    }
                }
                Text("Связь с местом хранится отдельно от дневника и остаётся на устройстве.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (initial != null && !initialLinkKnown) {
                    Text("Хранилище связей не читается. Текущая связь будет сохранена без изменений.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Заметка (необязательно)") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
                if (knowledgeAvailable) OutlinedButton(onClick = ::openKnowledgeReference, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, null); Spacer(Modifier.width(7.dp)); Text("Открыть справочник, не закрывая форму")
                }
                if (initial?.status == OutingStatus.COMPLETED) {
                    OutlinedTextField(value = finalComment, onValueChange = { finalComment = it }, label = { Text("Итоговый комментарий") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (!saving && title.isNotBlank()) onSave(currentValues()) }, enabled = !saving && title.isNotBlank()) { Text(if (saving) "Сохранение…" else if (linkRetryMessage != null) "Повторить связь" else "Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Отмена") } }
    )

    if (showDatePicker) {
        val zone = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { selected ->
                        val selectedDate = Instant.ofEpochMilli(selected).atZone(ZoneOffset.UTC).toLocalDate()
                        startedAt = ru.dikora.app.data.journal.applyJournalStartDate(startedAt, selectedDate, zone)
                    }
                    showDatePicker = false
                }) { Text("Готово") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Отмена") } }
        ) { DatePicker(state = pickerState) }
    }

    if (showTimePicker) {
        val zone = ZoneId.systemDefault()
        val localTime = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalTime()
        val state = rememberTimePickerState(initialHour = localTime.hour, initialMinute = localTime.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Время начала") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    startedAt = ru.dikora.app.data.journal.applyJournalStartMinute(startedAt, state.hour, state.minute, zone)
                    showTimePicker = false
                }) { Text("Готово") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Отмена") } }
        )
    }
}

private data class OutingFormValues(
    val kind: OutingKind,
    val title: String,
    val startedAt: Long,
    val place: String,
    val note: String,
    val finalComment: String,
    val savedPlaceId: String?,
    val placeLinkChange: PlaceLinkChange
)

// Keep the saved-instance text bounded without changing what can be explicitly saved to Room.
private const val MAX_RESTORED_FINISH_COMMENT_CHARS = 16 * 1024
private val FinishOutingDraftSaver = Saver<String?, String>(
    save = { draft -> draft?.takeIf { it.length <= MAX_RESTORED_FINISH_COMMENT_CHARS } },
    restore = { it }
)

@Composable
private fun FinishOutingDialog(
    comment: String,
    onCommentChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onFinish: JournalAction
) {
    val scope = rememberCoroutineScope()
    var submitting by remember { mutableStateOf(false) }
    var submissionError by rememberSaveable { mutableStateOf<String?>(null) }
    val bodyScroll = rememberScrollState()
    val dismissIfIdle: () -> Unit = { if (!submitting) onDismiss() }
    LaunchedEffect(submissionError) {
        if (submissionError != null) bodyScroll.scrollTo(0)
    }
    AlertDialog(
        onDismissRequest = dismissIfIdle,
        title = { Text("Завершить выезд?", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(bodyScroll)) {
                submissionError?.let { message ->
                    Text(
                        text = message,
                        modifier = Modifier.padding(bottom = DikoraTokens.spaceSmall)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Text("Запись и события останутся в дневнике. Добавь итог, если хочешь.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
                OutlinedTextField(
                    value = comment, onValueChange = { if (!submitting) onCommentChange(it) }, enabled = !submitting,
                    label = { Text("Итоговый комментарий") },
                    modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4,
                    supportingText = if (comment.length > MAX_RESTORED_FINISH_COMMENT_CHARS) {
                        { Text("Этот длинный черновик не восстановится при пересоздании экрана.") }
                    } else null
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !submitting,
                onClick = {
                    // The click can arrive again before the disabled state is recomposed.
                    if (!submitting) {
                        submitting = true
                        submissionError = null
                        scope.launch {
                            try {
                                onFinish()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                submissionError = error.message ?: "Не удалось завершить выезд."
                            } finally {
                                submitting = false
                            }
                        }
                    }
                }
            ) { Text(if (submitting) "Сохраняем…" else "Завершить") }
        },
        dismissButton = { TextButton(enabled = !submitting, onClick = dismissIfIdle) { Text("Продолжить выезд") } }
    )
}

@Composable
private fun EventEditorDialog(
    kind: OutingKind,
    event: JournalEventEntity?,
    existingPhotoCount: Int,
    onDismiss: () -> Unit,
    onSave: (JournalEventDraft, List<Uri>) -> Unit
) {
    val options = when (kind) {
        OutingKind.FISHING -> listOf(JournalEventType.NOTE, JournalEventType.PHOTO, JournalEventType.FISHING_RESULT, JournalEventType.PLACE)
        OutingKind.HUNTING -> listOf(JournalEventType.NOTE, JournalEventType.PHOTO, JournalEventType.HUNT_OBSERVATION, JournalEventType.PLACE)
        OutingKind.REST -> listOf(JournalEventType.NOTE, JournalEventType.PHOTO, JournalEventType.PLACE)
    }
    val textDraft = rememberJournalEventTextDraft(event)
    var type by textDraft.type
    var title by textDraft.title
    var comment by textDraft.comment
    var fishSpecies by textDraft.fishSpecies
    var fishCount by textDraft.fishCount
    var fishWeight by textDraft.fishWeight
    var fishLength by textDraft.fishLength
    var lure by textDraft.lure
    var tackle by textDraft.tackle
    var animalSpecies by textDraft.animalSpecies
    var outcome by textDraft.outcome
    var placeName by textDraft.placeName
    var photoUris by remember(event?.id) { mutableStateOf(emptyList<Uri>()) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { selected ->
        // Picker cancellation returns an empty list; keep the form's current attachments unchanged.
        if (selected.isNotEmpty()) photoUris = (photoUris + selected).distinct().take(5)
    }
    val photoReady = type != JournalEventType.PHOTO || photoUris.isNotEmpty() || existingPhotoCount > 0
    val measurements = parseJournalFishMeasurements(fishCount, fishWeight, fishLength, event)
    val canSave = photoReady && (type != JournalEventType.FISHING_RESULT || measurements.isValid)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (event == null) "Добавить событие" else "Изменить событие", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { option ->
                    FilterChip(selected = type == option, onClick = { type = option }, label = { Text(option.label) })
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                when (type) {
                    JournalEventType.FISHING_RESULT -> {
                        OutlinedTextField(value = fishSpecies, onValueChange = { fishSpecies = it }, label = { Text("Вид рыбы") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fishCount, onValueChange = { fishCount = journalFishCountInput(it) }, label = { Text("Количество") },
                            isError = measurements.invalidCount,
                            supportingText = if (measurements.invalidCount) { { Text("Введите целое число от 0 до 2 147 483 647.") } } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fishWeight, onValueChange = { fishWeight = journalFishMetricInput(it) }, label = { Text("Вес, кг") },
                            isError = measurements.invalidWeight,
                            supportingText = if (measurements.invalidWeight) { { Text("Введите неотрицательное число, например 2,5.") } } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fishLength, onValueChange = { fishLength = journalFishMetricInput(it) }, label = { Text("Длина, см") },
                            isError = measurements.invalidLength,
                            supportingText = if (measurements.invalidLength) { { Text("Введите неотрицательное число, например 40,5.") } } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = lure, onValueChange = { lure = it }, label = { Text("Приманка") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tackle, onValueChange = { tackle = it }, label = { Text("Снасти") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    JournalEventType.HUNT_OBSERVATION -> {
                        OutlinedTextField(value = animalSpecies, onValueChange = { animalSpecies = it }, label = { Text("Вид животного") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HuntOutcome.entries.forEach { option -> FilterChip(selected = outcome == option, onClick = { outcome = option }, label = { Text(option.label) }) }
                        }
                    }
                    JournalEventType.PLACE -> OutlinedTextField(value = placeName, onValueChange = { placeName = it }, label = { Text("Место") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    else -> Unit
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = {
                        Text(when {
                            kind == OutingKind.REST && type == JournalEventType.NOTE -> "Наблюдение природы / погода / заметка"
                            kind == OutingKind.HUNTING && type == JournalEventType.HUNT_OBSERVATION -> "Экипировка и комментарий"
                            else -> "Комментарий / заметка"
                        })
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
                OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(painterResource(R.drawable.dv_action_gallery), null); Spacer(Modifier.width(8.dp)); Text("Добавить фотографии")
                }
                val totalPhotos = existingPhotoCount + photoUris.size
                if (totalPhotos > 0) Text("Фотографий прикреплено: $totalPhotos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                photoUris.forEach { uri ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(uri.lastPathSegment ?: "Изображение", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { photoUris = photoUris - uri }) { Text("Убрать") }
                    }
                }
                if (!photoReady) Text("Для события «Фотография» выбери хотя бы одно изображение.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val draft = JournalEventDraft(
                        type = type,
                        title = title.trim(),
                        occurredAt = event?.occurredAt ?: System.currentTimeMillis(),
                        comment = comment,
                        fishSpecies = fishSpecies,
                        fishCount = measurements.count,
                        fishWeight = measurements.weight,
                        fishLength = measurements.length,
                        lure = lure,
                        tackle = tackle,
                        animalSpecies = animalSpecies,
                        huntOutcome = if (type == JournalEventType.HUNT_OBSERVATION) outcome else null,
                        placeName = placeName
                    )
                    onSave(draft, photoUris)
                }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun ConfirmDeleteDialog(title: String, body: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Удалить", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun PhotoViewerDialog(file: File, onDismiss: () -> Unit) {
    val preview = localPreviewState(file, 1800) { file }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(0.94f).heightIn(max = 680.dp), shape = DikoraTokens.cardRadius, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Закрыть") }
                when (preview) {
                    is LocalPreview.Ready -> Image(bitmap = preview.bitmap.asImageBitmap(),
                        contentDescription = "Фотография выезда", modifier = Modifier.fillMaxWidth().weight(1f, fill = false))
                    LocalPreview.Loading -> Text("Открываем фотографию…", modifier = Modifier.padding(24.dp))
                    LocalPreview.Unavailable -> Text("Не удалось открыть фотографию выезда.", modifier = Modifier.padding(24.dp))
                }
            }
        }
    }
}

private fun PlaceCategory.toJournalOutingKind(): OutingKind = when (this) {
    PlaceCategory.FISHING -> OutingKind.FISHING
    PlaceCategory.HUNTING -> OutingKind.HUNTING
    else -> OutingKind.REST
}

private fun journalKindDrawable(kind: OutingKind) = when (kind) {
    OutingKind.FISHING -> R.drawable.dv_rework_fish
    OutingKind.HUNTING -> R.drawable.dv_outdoor_hunting_observation
    OutingKind.REST -> R.drawable.dv_outdoor_hiking_boots
}

private fun kindIcon(kind: OutingKind) = when (kind) {
    OutingKind.FISHING -> Icons.Rounded.Water
    OutingKind.HUNTING -> Icons.Rounded.Terrain
    OutingKind.REST -> Icons.Rounded.Place
}
private val dateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale("ru"))
private val historyDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("ru"))
private fun formatDateTime(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateTimeFormatter)

private fun JournalEventDraft.toEntity(original: JournalEventEntity) = JournalEventEntity(
    id = original.id,
    outingId = original.outingId,
    type = type,
    title = title.ifBlank { type.label },
    occurredAt = occurredAt,
    comment = comment?.trim()?.takeIf(String::isNotEmpty),
    fishSpecies = fishSpecies?.trim()?.takeIf(String::isNotEmpty),
    fishCount = fishCount,
    fishWeight = fishWeight,
    fishLength = fishLength,
    lure = lure?.trim()?.takeIf(String::isNotEmpty),
    tackle = tackle?.trim()?.takeIf(String::isNotEmpty),
    animalSpecies = animalSpecies?.trim()?.takeIf(String::isNotEmpty),
    huntOutcome = huntOutcome,
    placeName = placeName?.trim()?.takeIf(String::isNotEmpty)
)

@Composable
internal fun JournalModeTabs(
    analyticsSelected: Boolean,
    onShowHistory: () -> Unit,
    onShowAnalytics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().then(modifier)) {
        if (dikoraTileColumns(maxWidth.value, fontScale, 2, 130f, 8f) == 2) {
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JournalModeTab("История", !analyticsSelected, onShowHistory, Modifier.weight(1f))
                JournalModeTab("Аналитика", analyticsSelected, onShowAnalytics, Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                JournalModeTab("История", !analyticsSelected, onShowHistory, Modifier.fillMaxWidth())
                JournalModeTab("Аналитика", analyticsSelected, onShowAnalytics, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun JournalModeTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = DikoraTokens.controlRadius
    Box(
        modifier = modifier.heightIn(min = DikoraTokens.controlHeight)
            .clip(shape)
            .background(if (selected) colors.primaryContainer else colors.surface)
            .border(1.dp, if (selected) colors.primary else colors.outlineVariant, shape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(vertical = DikoraTokens.spaceSmall, horizontal = DikoraTokens.spaceMedium),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            color = if (selected) colors.onPrimaryContainer else colors.onSurface, textAlign = TextAlign.Center)
    }
}
