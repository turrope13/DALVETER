package ru.dikora.app.ui.screens

import ru.dikora.app.R
import androidx.compose.ui.res.painterResource
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterStyledIcon
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.isDalveterPremiumAppearance
import ru.dikora.app.ui.theme.DikoraAssetImage
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DikoraSearchField
import ru.dikora.app.ui.theme.DikoraIllustratedEmptyState

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.uniqueGearKitsById
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.planner.PlannerTripLink
import ru.dikora.app.data.planner.TripScheduleIndex
import ru.dikora.app.data.planner.TripScheduleInsight
import ru.dikora.app.data.planner.PlannerTripLinkType
import ru.dikora.app.data.planner.PlannerTripLinksLoadResult
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.PlannerTripLinksWriteResult
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyPlan
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.planner.PlannerChecklistEntry
import ru.dikora.app.data.planner.PlannerChecklistKind
import ru.dikora.app.data.planner.PlannerJournalLaunch
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerOutingSummary
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.TripResourceProfile
import ru.dikora.app.data.planner.plannedExpeditionEnd
import ru.dikora.app.data.planner.PlannerGearPreparationKey
import ru.dikora.app.data.planner.PlannerGearPreparationLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationState
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerFavoriteStore
import ru.dikora.app.data.planner.PlannerPlanDraft
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.export.plannerExportRecord
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.ExpeditionTemplate
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.activePlannerGearItems
import ru.dikora.app.data.planner.visiblePlannerOutings
import ru.dikora.app.data.planner.plannerPreparationNotice
import ru.dikora.app.data.planner.reviewChecklist
import ru.dikora.app.data.planner.compareTripDuration
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import ru.dikora.app.data.planner.plannerPickedCalendarDate
import ru.dikora.app.data.planner.plannerInitialCalendarSelection
import ru.dikora.app.data.planner.resolvePlannerLocalStart
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun PlannerScreen(
    repository: PlannerRepository,
    placeRepository: PlaceRepository,
    gearRepository: GearRepository,
    gearPreparationStore: PlannerGearPreparationStore,
    tripLinksStore: PlannerTripLinksStore,
    safetyRepository: SafetyRepository,
    knowledgeRepository: KnowledgeRepository,
    favoriteStore: PlannerFavoriteStore,
    liveOutings: List<PlannerOutingSummary>,
    onBack: () -> Unit,
    onStartOuting: (PlannerJournalLaunch) -> Unit,
    onOpenMapPlace: (String) -> Unit = {},
    onOpenJournalOuting: (String) -> Unit = {},
    onOpenGearItem: (String) -> Unit = {},
    weatherObservations: List<WeatherObservation> = emptyList(),
    weatherLoadError: String? = null,
    weatherLoading: Boolean = false,
    onOpenWeather: (String?) -> Unit = {},
    onOpenSafetyPlan: (String, String) -> Unit = { _, _ -> },
    onCreateSafetyPlan: (PlannerPlan, String?) -> Unit = { _, _ -> },
    onOpenSafety: (String) -> Unit = {},
    onOpenKnowledgeArticle: (String, String) -> Unit = { _, _ -> },
    onAskAiAboutPlan: (PlannerPlan) -> Unit = {},
    onOpenFieldMode: (String) -> Unit = {},
    initialPlanId: String? = null,
    onInitialPlanConsumed: () -> Unit = {},
    initialCreateRequest: Int = 0,
    onInitialCreateConsumed: () -> Unit = {},
    initialGearKitId: String? = null,
    onInitialGearKitConsumed: () -> Unit = {},
    initialWorkspaceSection: PlannerWorkspaceSection? = null,
    onInitialWorkspaceSectionConsumed: () -> Unit = {}
) {
    var plans by remember(repository) { mutableStateOf<List<PlannerPlan>?>(null) }
    var loadError by remember(repository) { mutableStateOf<String?>(null) }
    var places by remember { mutableStateOf<List<PlaceEntry>>(emptyList()) }
    var placesError by remember { mutableStateOf<String?>(null) }
    var gearKits by remember { mutableStateOf<List<GearKit>>(emptyList()) }
    var gearItems by remember { mutableStateOf<List<ru.dikora.app.data.gear.GearItem>>(emptyList()) }
    var gearPreparation by remember(gearPreparationStore) { mutableStateOf<Map<PlannerGearPreparationKey, PlannerGearPreparationState>>(emptyMap()) }
    var gearPreparationError by remember(gearPreparationStore) { mutableStateOf<String?>(null) }
    var favoritePlanIds by remember(favoriteStore) { mutableStateOf<Set<String>>(emptySet()) }
    var favoriteStoreError by remember(favoriteStore) { mutableStateOf<String?>(null) }
    var favoriteReady by remember(favoriteStore) { mutableStateOf(false) }
    var favoriteBusy by remember(favoriteStore) { mutableStateOf(false) }
    var favoriteRevision by remember(favoriteStore) { mutableStateOf(0L) }
    var linkedSafetyPlans by remember { mutableStateOf<List<SafetyPlan>?>(null) }
    var linkedSafetyLoadError by remember { mutableStateOf<String?>(null) }
    var knowledgeEntries by remember { mutableStateOf<List<KnowledgeEntry>?>(null) }
    var knowledgeLoadError by remember { mutableStateOf<String?>(null) }
    var knowledgeWarnings by remember { mutableStateOf<List<String>>(emptyList()) }
    var tripLinks by remember { mutableStateOf<List<PlannerTripLink>?>(null) }
    var tripLinksLoadError by remember { mutableStateOf<String?>(null) }
    var tripLinkWriteInProgress by remember { mutableStateOf(false) }
    var tripLinksRevision by remember { mutableIntStateOf(0) }
    var gearError by remember { mutableStateOf<String?>(null) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editingPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    var gearKitFilterId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingPlan by remember { mutableStateOf<PlannerPlan?>(null) }
    var startingPlan by remember { mutableStateOf<PlannerPlan?>(null) }
    var checklistEditor by remember { mutableStateOf<Pair<String, PlannerChecklistEntry>?>(null) }
    var creatingChecklistDraft by rememberSaveable(stateSaver = checklistStringListSaver) {
        mutableStateOf<List<String>>(emptyList())
    }
    var deletingChecklistEntry by remember { mutableStateOf<Pair<String, PlannerChecklistEntry>?>(null) }
    var typeFilter by rememberSaveable { mutableStateOf<PlannerTripType?>(null) }
    var statusFilter by rememberSaveable { mutableStateOf<PlannerStatus?>(null) }
    var showStatusFilter by remember { mutableStateOf(false) }
    var workspaceSection by rememberSaveable { mutableStateOf(PlannerWorkspaceSection.UPCOMING) }
    var query by rememberSaveable { mutableStateOf("") }
    var period by rememberSaveable { mutableStateOf(PlannerPeriod.ANY) }
    var sort by rememberSaveable { mutableStateOf(PlannerPlanSort.DATE) }
    var groupByMonth by rememberSaveable { mutableStateOf(true) }
    var advancedFiltersOpen by rememberSaveable { mutableStateOf(false) }
    var summaryExpanded by rememberSaveable { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showPeriodMenu by remember { mutableStateOf(false) }
    var calendarMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedCalendarDate by remember { mutableStateOf(LocalDate.now()) }
    var mutationInProgress by remember { mutableStateOf(false) }
    var reloadInProgress by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    suspend fun refreshFavorites() {
        if (favoriteBusy) return
        val generation = ++favoriteRevision
        favoriteReady = false
        val result = withContext(Dispatchers.IO) { favoriteStore.load() }
        if (generation != favoriteRevision) return
        result.onSuccess { favoritePlanIds = it; favoriteStoreError = null; favoriteReady = true }
            .onFailure { favoritePlanIds = emptySet(); favoriteStoreError = it.message ?: "Не удалось прочитать избранные планы." }
    }

    suspend fun refresh() {
        val loaded = withContext(Dispatchers.IO) {
            (repository.load() to placeRepository.loadPlaces() to gearRepository.load()) to gearPreparationStore.load()
        }
        val plannerResult = loaded.first.first.first
        val placesResult = loaded.first.first.second
        when (plannerResult) {
            is PlannerLoadResult.Success -> { plans = plannerResult.plans; loadError = null }
            is PlannerLoadResult.Failure -> loadError = plannerResult.message
        }
        when (placesResult) {
            is PlaceLoadResult.Success -> { places = placesResult.places; placesError = null }
            is PlaceLoadResult.Failure -> { places = emptyList(); placesError = placesResult.message }
        }
        when (val result = loaded.first.second) {
            is GearLoadResult.Success -> { gearKits = result.snapshot.kits; gearItems = result.snapshot.items; gearError = null }
            is GearLoadResult.Failure -> { gearKits = emptyList(); gearItems = emptyList(); gearError = result.message }
        }
        when (val result = loaded.second) {
            is PlannerGearPreparationLoadResult.Success -> { gearPreparation = result.states; gearPreparationError = null }
            is PlannerGearPreparationLoadResult.Failure -> gearPreparationError = result.message
        }
        refreshFavorites()
    }

    fun reload() {
        if (reloadInProgress || mutationInProgress) return
        reloadInProgress = true
        scope.launch {
            try {
                refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                loadError = error.message ?: "Не удалось обновить Planner."
            } finally {
                reloadInProgress = false
            }
        }
    }

    fun clearPreparationFilters() {
        query = ""
        gearKitFilterId = null
        typeFilter = null
        statusFilter = null
        period = PlannerPeriod.ANY
    }

    fun mutate(action: suspend () -> Unit, onSuccess: (() -> Unit)? = null) {
        if (mutationInProgress || reloadInProgress) return
        mutationInProgress = true
        scope.launch {
            try {
                action()
                refresh()
                onSuccess?.invoke()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // An unsuccessful confirmation can still mean the underlying storage changed.
                try { refresh() } catch (cancelled: CancellationException) { throw cancelled }
                catch (refreshError: Exception) { loadError = refreshError.message ?: "Не удалось обновить Planner." }
                snackbar.showSnackbar(error.message ?: "Не удалось сохранить план.")
            } finally {
                mutationInProgress = false
            }
        }
    }
    fun toggleFavorite(planId: String) {
        if (!favoriteReady || favoriteBusy || favoriteStoreError != null) return
        val expected = planId in favoritePlanIds
        favoriteBusy = true
        favoriteRevision++
        scope.launch {
            try {
                withContext(Dispatchers.IO) { favoriteStore.setFavorite(planId, !expected, expected) }
                    .onSuccess { favoritePlanIds = it; favoriteStoreError = null; favoriteReady = true }
                    .onFailure { favoritePlanIds = emptySet(); favoriteReady = false; favoriteStoreError = it.message ?: "Не удалось сохранить избранное." }
            } finally { favoriteBusy = false }
        }
    }
    fun changeTripLink(planId: String, type: PlannerTripLinkType, targetId: String, linked: Boolean) {
        if (tripLinkWriteInProgress) return
        val snapshot = tripLinks ?: return
        val expected = ru.dikora.app.data.planner.TripLinkIndex(snapshot).targets(planId, type)
        tripLinkWriteInProgress = true
        scope.launch {
            try {
                when (val result = withContext(Dispatchers.IO) { tripLinksStore.setLinkedForExistingPlan(planId, type, targetId, linked, expected) }) {
                    is PlannerTripLinksWriteResult.Saved -> { tripLinksRevision++ }
                    is PlannerTripLinksWriteResult.Failure -> { tripLinksRevision++; snackbar.showSnackbar(result.message) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbar.showSnackbar(error.message ?: "Не удалось сохранить связь. Исходные записи не изменены.")
            } finally {
                tripLinkWriteInProgress = false
            }
        }
    }

    LaunchedEffect(repository, placeRepository, gearRepository, gearPreparationStore, favoriteStore) {
        runCatching { refresh() }.onFailure { loadError = it.message ?: "Не удалось открыть Planner." }
    }
    LaunchedEffect(initialCreateRequest, plans) {
        if (initialCreateRequest > 0 && plans != null) {
            editingPlanId = null
            showEditor = true
            onInitialCreateConsumed()
        }
    }
    LaunchedEffect(initialGearKitId) {
        if (initialGearKitId != null) {
            gearKitFilterId = initialGearKitId
            workspaceSection = PlannerWorkspaceSection.ALL
            onInitialGearKitConsumed()
        }
    }
    LaunchedEffect(initialWorkspaceSection) {
        if (initialWorkspaceSection != null) {
            workspaceSection = initialWorkspaceSection
            onInitialWorkspaceSectionConsumed()
        }
    }
    val currentPlans = plans.orEmpty()
    LaunchedEffect(initialPlanId, plans) {
        val targetId = initialPlanId ?: return@LaunchedEffect
        val loadedPlans = plans ?: return@LaunchedEffect
        if (loadedPlans.any { it.id == targetId }) selectedPlanId = targetId
        else snackbar.showSnackbar("План PLANNER не найден. Сохранённые связи не изменены.")
        onInitialPlanConsumed()
    }
    LaunchedEffect(selectedPlanId, safetyRepository, knowledgeRepository, tripLinksStore, tripLinksRevision) {
        if (selectedPlanId == null) {
            linkedSafetyPlans = null
            linkedSafetyLoadError = null
            knowledgeEntries = null
            knowledgeLoadError = null
            knowledgeWarnings = emptyList()
            tripLinks = null
            tripLinksLoadError = null
            return@LaunchedEffect
        }
        linkedSafetyPlans = null
        linkedSafetyLoadError = null
        knowledgeEntries = null
        knowledgeLoadError = null
        knowledgeWarnings = emptyList()
        tripLinks = null
        tripLinksLoadError = null
        val loaded = withContext(Dispatchers.IO) {
            Triple(
                runCatching { safetyRepository.load() }.getOrElse { SafetyLoadResult.Failure(it.message ?: "Не удалось прочитать SAFETY.") },
                runCatching { knowledgeRepository.load() }.getOrElse { KnowledgeLoadResult.Failure(it.message ?: "Не удалось прочитать KNOWLEDGE.") },
                runCatching { tripLinksStore.load() }.getOrElse { PlannerTripLinksLoadResult.Failure(it.message ?: "Не удалось прочитать связи поездок.") }
            )
        }
        when (val result = loaded.first) {
            is SafetyLoadResult.Success -> { linkedSafetyPlans = result.snapshot.plans; linkedSafetyLoadError = null }
            is SafetyLoadResult.Failure -> linkedSafetyLoadError = result.message
        }
        when (val result = loaded.second) {
            is KnowledgeLoadResult.Success -> {
                knowledgeEntries = result.entries
                knowledgeWarnings = listOfNotNull(result.catalogWarning, result.personalWarning).distinct()
                knowledgeLoadError = null
            }
            is KnowledgeLoadResult.Failure -> knowledgeLoadError = result.message
        }
        when (val result = loaded.third) {
            is PlannerTripLinksLoadResult.Success -> { tripLinks = result.links; tripLinksLoadError = null }
            is PlannerTripLinksLoadResult.Failure -> tripLinksLoadError = result.message
        }
    }
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val now = System.currentTimeMillis()
    val basePlans = currentPlans.filter { gearKitFilterId == null || gearKitFilterId in it.gearKitIds }
        .filter { period == PlannerPeriod.ANY || plannerMatchesPeriod(it, period, today, zone) }
        .filter { typeFilter == null || it.type == typeFilter }
        .filter { statusFilter == null || it.status == statusFilter }
        .filter { plan -> plannerMatchesQuery(plan, plan.placeId?.let { id -> places.firstOrNull { it.id == id }?.name }, query) }
    val filteredPlans = when (sort) {
        PlannerPlanSort.DATE -> basePlans.sortedWith(compareBy<PlannerPlan> { it.startsAt }.thenBy { it.title.lowercase(Locale.ROOT) })
        PlannerPlanSort.TITLE -> basePlans.sortedWith(compareBy<PlannerPlan> { it.title.lowercase(Locale.ROOT) }.thenBy { it.startsAt })
        PlannerPlanSort.UPDATED -> basePlans.sortedWith(compareByDescending<PlannerPlan> { it.updatedAt }.thenBy { it.title.lowercase(Locale.ROOT) })
    }
    val preparationDataAvailable = gearError == null && gearPreparationError == null
    val uniqueGearKits = uniqueGearKitsById(gearKits)
    val progressByPlanId = remember(preparationDataAvailable, currentPlans, gearKits, gearItems, gearPreparation, zone, today) {
        if (preparationDataAvailable) {
            val index = PlannerPreparationIndex(gearKits, gearItems, gearPreparation, zone, today)
            currentPlans.groupBy { it.id }.mapNotNull { (id, rows) ->
                rows.singleOrNull()?.takeIf { id.isNotBlank() }?.let { id to index.progress(it) }
            }.toMap()
        } else emptyMap()
    }
    LaunchedEffect(favoriteStoreError, workspaceSection) {
        if (favoriteStoreError != null && workspaceSection == PlannerWorkspaceSection.FAVORITES) workspaceSection = PlannerWorkspaceSection.ALL
    }
    val sectionPlans = plannerWorkspacePlans(
        filteredPlans, workspaceSection, now,
        favoritePlanIds.takeIf { favoriteReady }, progressByPlanId, preparationDataAvailable
    )
    val plansByStatus = PlannerStatus.entries.associateWith { status -> currentPlans.count { it.status == status } }
    val currentAndUpcomingCount = currentPlans.count { plannerVisibleInUpcomingWorkspace(it, now) }
    val completedWithOutings = currentPlans.count { it.status == PlannerStatus.COMPLETED && plannerFactualOutingCount(it, liveOutings) > 0 }
    val plansWithoutPlace = currentPlans.count { it.placeId == null }
    val plansWithIncompletePrep: Int? = if (plans != null && loadError == null && preparationDataAvailable) currentPlans.count { it.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) && progressByPlanId[it.id]?.hasIncomplete != false } else null
    val preparationFiltersActive = query.isNotBlank() || gearKitFilterId != null ||
        period != PlannerPeriod.ANY || typeFilter != null || statusFilter != null
    val preparationNotice = plannerPreparationNotice(
        visible = sectionPlans.size,
        unfilteredCount = plansWithIncompletePrep.takeUnless { placesError != null && query.isNotBlank() },
    )
    val scheduleIndex = remember(currentPlans) { TripScheduleIndex(currentPlans) }
    val selectedPlan = currentPlans.singleOrNull { it.id == selectedPlanId }

    Column(Modifier.fillMaxSize()) {
        DikoraModuleHeader(
            title = "План",
            subtitle = "Путешествия и подготовка к выездам",
            icon = Icons.Rounded.CalendarMonth,
            onBack = onBack,
            fullWidthTitle = true
        )
        PlannerSectionSelector(
            current = workspaceSection,
            favoriteEnabled = favoriteReady && !favoriteBusy,
            countLabel = { section ->
                val count = when (section) {
                    PlannerWorkspaceSection.UPCOMING -> currentAndUpcomingCount
                    PlannerWorkspaceSection.ALL -> currentPlans.size
                    PlannerWorkspaceSection.CALENDAR -> currentPlans.size
                    PlannerWorkspaceSection.PREPARATION -> plansWithIncompletePrep?.toString() ?: "?"
                    PlannerWorkspaceSection.COMPLETED -> plansByStatus[PlannerStatus.COMPLETED] ?: 0
                    PlannerWorkspaceSection.CANCELLED -> plansByStatus[PlannerStatus.CANCELLED] ?: 0
                    PlannerWorkspaceSection.FAVORITES -> if (favoriteReady) currentPlans.count { it.id in favoritePlanIds }.toString() else "?"
                }
                count.toString()
            },
            onSelect = { workspaceSection = it },
        )
        DikoraSearchField(value = query, onValueChange = { query = it }, label = "Название, место, цели или заметки", modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter, vertical = 4.dp))
        val activeFilterCount = listOf(typeFilter != null, statusFilter != null, period != PlannerPeriod.ANY,
            sort != PlannerPlanSort.DATE, !groupByMonth).count { it }
        Row(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter), verticalAlignment = Alignment.CenterVertically) {
            Text("Найдено: ${if (plans == null) "—" else sectionPlans.size.toString()}",
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { advancedFiltersOpen = !advancedFiltersOpen }) {
                Text((if (advancedFiltersOpen) "Скрыть фильтры" else "Фильтры") +
                    (if (activeFilterCount > 0) " ($activeFilterCount)" else ""))
            }
        }
        if (advancedFiltersOpen) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = typeFilter == null, onClick = { typeFilter = null }, label = { Text("Все направления") })
            PlannerTripType.entries.forEach { kind -> FilterChip(selected = typeFilter == kind, onClick = { typeFilter = if (typeFilter == kind) null else kind }, label = { Text(kind.label) }) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { showPeriodMenu = true }) { Text(period.label) }
            DropdownMenu(expanded = showPeriodMenu, onDismissRequest = { showPeriodMenu = false }) {
                PlannerPeriod.entries.forEach { option -> DropdownMenuItem(text = { Text(option.label) }, onClick = { period = option; showPeriodMenu = false }) }
            }
            TextButton(onClick = { showStatusFilter = true }) { Text("Статус: ${statusFilter?.label ?: "любой"}") }
            DropdownMenu(expanded = showStatusFilter, onDismissRequest = { showStatusFilter = false }) {
                DropdownMenuItem(text = { Text("Все статусы") }, onClick = { statusFilter = null; showStatusFilter = false })
                PlannerStatus.entries.forEach { status -> DropdownMenuItem(text = { Text("${status.label} · ${plansByStatus[status] ?: 0}") }, onClick = { statusFilter = if (statusFilter == status) null else status; showStatusFilter = false }) }
            }
            TextButton(onClick = { showSortMenu = true }) { Text(sort.label) }
            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                PlannerPlanSort.entries.forEach { option -> DropdownMenuItem(text = { Text(option.label) }, onClick = { sort = option; showSortMenu = false }) }
            }
            FilterChip(selected = groupByMonth, onClick = { groupByMonth = !groupByMonth }, label = { Text(if (groupByMonth) "По месяцам" else "Без групп") })
        }
        if (activeFilterCount > 0) {
            TextButton(onClick = {
                typeFilter = null; statusFilter = null; period = PlannerPeriod.ANY
                sort = PlannerPlanSort.DATE; groupByMonth = true
            }, modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter)) { Text("Сбросить фильтры") }
        }
        }
        when {
            plans == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (loadError == null) CircularProgressIndicator() else Column(Modifier.padding(DikoraTokens.pageGutter)) {
                    Text(loadError.orEmpty(), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = ::reload, enabled = !reloadInProgress) { Text("Повторить") }
                }
            }
            else -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
                if (loadError != null || placesError != null || gearError != null || gearPreparationError != null) {
                    Text("${loadError ?: placesError ?: gearError ?: gearPreparationError}. Подготовка может быть показана не полностью; исходные записи не перезаписаны.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp))
                }
                gearKitFilterId?.let { kitId ->
                    val kitName = uniqueGearKits[kitId]?.name ?: "выбранным комплектом"
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Связанные планы · $kitName", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        TextButton(onClick = { gearKitFilterId = null }) { Text("Сбросить") }
                    }
                }
                val availableProgress = currentPlans.mapNotNull { plan -> progressByPlanId[plan.id] }
                val averageProgress = averagePlannerPreparationProgress(availableProgress)
                val evaluatedPlans = availableProgress.count { it.percent != null }
                val factualOutingIds = currentPlans.flatMap { plan -> visiblePlannerOutings(plan, liveOutings).map { it.id } }.distinct()
                PlannerWorkspaceSummaryFrame(expanded = summaryExpanded, onToggle = { summaryExpanded = !summaryExpanded }) {
                        if (!summaryExpanded) {
                            Text("Планов: ${currentPlans.size} · Текущие и ближайшие: $currentAndUpcomingCount",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (summaryExpanded) {
                            val metrics = listOf("Всего планов" to currentPlans.size.toString(), "Текущие и ближайшие" to currentAndUpcomingCount.toString(),
                                "Завершённые" to (plansByStatus[PlannerStatus.COMPLETED] ?: 0).toString(), "Подготовка" to (averageProgress?.let { "$it%" } ?: "—"))
                            PlannerWorkspaceSummaryMetrics(metrics)
                        }
                        if (summaryExpanded) {
                        Text("${currentPlans.size} планов · текущие и ближайшие: $currentAndUpcomingCount · запланировано ${plansByStatus[PlannerStatus.PLANNED] ?: 0} · завершено ${plansByStatus[PlannerStatus.COMPLETED] ?: 0} · отменено ${plansByStatus[PlannerStatus.CANCELLED] ?: 0}", style = MaterialTheme.typography.bodySmall)
                        Text("Черновики ${plansByStatus[PlannerStatus.DRAFT] ?: 0} · подготовка ${plansByStatus[PlannerStatus.PREPARING] ?: 0} · в процессе ${plansByStatus[PlannerStatus.IN_PROGRESS] ?: 0}", style = MaterialTheme.typography.bodySmall)
                        Text("${completedWithOutings} завершённых планов связаны с фактическими выездами · выездов JOURNAL: ${factualOutingIds.size}", style = MaterialTheme.typography.bodySmall)
                        Text("Без места: $plansWithoutPlace · ${plansWithIncompletePrep?.let { "с незавершённой подготовкой: $it" } ?: "прогресс подготовки неизвестен (GEAR или локальные отметки недоступны)"}${averageProgress?.let { " · средний прогресс: $it% (оценено $evaluatedPlans/${currentPlans.size})" }.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                        Text("Рыбалка ${currentPlans.count { it.type == PlannerTripType.FISHING }} · охота ${currentPlans.count { it.type == PlannerTripType.HUNTING }} · отдых ${currentPlans.count { it.type == PlannerTripType.REST }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                }
                favoriteStoreError?.let { Text("Избранное недоступно: $it.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall); TextButton(onClick = { scope.launch { refreshFavorites() } }, enabled = !favoriteBusy) { Text("Обновить избранное") } }
                if (workspaceSection == PlannerWorkspaceSection.PREPARATION) {
                    PlannerPreparationFeedback(
                        notice = preparationNotice,
                        canClearFilters = preparationFiltersActive,
                        updating = reloadInProgress,
                        canRetry = !mutationInProgress,
                        onClearFilters = ::clearPreparationFilters,
                        onRetry = ::reload,
                        onAllPlans = { clearPreparationFilters(); workspaceSection = PlannerWorkspaceSection.ALL },
                    )
                }
                if (workspaceSection == PlannerWorkspaceSection.CALENDAR) {
                    PlannerMonthCalendar(
                        month = calendarMonth,
                        plans = filteredPlans,
                        selectedDate = selectedCalendarDate,
                        onMonthChange = { month -> calendarMonth = month; selectedCalendarDate = month.atDay(1) },
                        onDateSelected = { selectedCalendarDate = it }
                    )
                    val dayPlans = filteredPlans.filter { plan ->
                        Instant.ofEpochMilli(plan.startsAt).atZone(zone).toLocalDate() == selectedCalendarDate
                    }
                    Text("${formatPlannerDay(selectedCalendarDate)} · ${dayPlans.size} планов", modifier = Modifier.padding(top = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (dayPlans.isEmpty()) PlannerEmptyState("На эту дату планов нет", "Измени фильтры, выбери другой день или создай план.")
                    dayPlans.forEach { plan ->
                        PlannerPlanCard(plan, places, liveOutings, progressByPlanId[plan.id], plan.id in favoritePlanIds, conflictCount = scheduleIndex.conflictCount(plan.id),
                            favoriteAvailable = favoriteReady && !favoriteBusy, onFavorite = { toggleFavorite(plan.id) }, onOpen = { selectedPlanId = plan.id })
                        Spacer(Modifier.height(8.dp))
                    }
                } else if (sectionPlans.isEmpty() && workspaceSection != PlannerWorkspaceSection.PREPARATION) {
                    val (title, body) = when (workspaceSection) {
                        PlannerWorkspaceSection.UPCOMING -> "Нет текущих и ближайших планов" to "Создай план и начни подготовку заранее."
                        PlannerWorkspaceSection.ALL -> "Планов пока нет" to "Создай первую поездку — её можно будет подготовить и связать с фактическим выездом."
                        PlannerWorkspaceSection.CALENDAR -> "На эту дату планов нет" to "Выбери день в календаре."
                        PlannerWorkspaceSection.PREPARATION -> "Подготовка" to ""
                        PlannerWorkspaceSection.COMPLETED -> "Завершённых планов пока нет" to "Статус плана меняется вручную; фактические выезды JOURNAL не меняют его автоматически."
                        PlannerWorkspaceSection.CANCELLED -> "Отменённых планов пока нет" to "Здесь отображаются отменённые планы поездок."
                        PlannerWorkspaceSection.FAVORITES -> "Избранных планов пока нет" to "Добавляй планы в избранное значком сердца на карточке."
                    }
                    PlannerEmptyState(title, body)
                } else if (sectionPlans.isNotEmpty()) {
                    if (workspaceSection == PlannerWorkspaceSection.PREPARATION) {
                        Text("РАБОЧАЯ ПОДГОТОВКА · ${sectionPlans.size} планов", modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(if (preparationDataAvailable) "Открой план, чтобы отмечать задачи, отдельные предметы и состав комплекта." else "Показаны активные планы: полный прогресс неизвестен, пока локальные данные GEAR и подготовки недоступны.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val monthGroups = sectionPlans.groupBy { YearMonth.from(Instant.ofEpochMilli(it.startsAt).atZone(zone)) }.toSortedMap()
                    if (groupByMonth) {
                        monthGroups.forEach { (month, groupedPlans) ->
                            Text(month.atDay(1).format(java.time.format.DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))).replaceFirstChar { it.titlecase(Locale("ru")) }, modifier = Modifier.padding(top = 13.dp, bottom = 7.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            groupedPlans.forEach { plan ->
                                PlannerPlanCard(plan, places, liveOutings, progressByPlanId[plan.id], plan.id in favoritePlanIds, conflictCount = scheduleIndex.conflictCount(plan.id),
                                    favoriteAvailable = favoriteReady && !favoriteBusy, onFavorite = { toggleFavorite(plan.id) }, onOpen = { selectedPlanId = plan.id })
                                Spacer(Modifier.height(9.dp))
                            }
                        }
                    } else sectionPlans.forEach { plan ->
                        PlannerPlanCard(plan, places, liveOutings, progressByPlanId[plan.id], plan.id in favoritePlanIds, conflictCount = scheduleIndex.conflictCount(plan.id),
                            favoriteAvailable = favoriteReady && !favoriteBusy, onFavorite = { toggleFavorite(plan.id) }, onOpen = { selectedPlanId = plan.id })
                        Spacer(Modifier.height(9.dp))
                    }
                }
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
            }
        }
        Button(onClick = { editingPlanId = null; showEditor = true }, enabled = plans != null && !mutationInProgress && !reloadInProgress, modifier = Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 10.dp).heightIn(min = DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) {
            Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(7.dp)); Text("Создать план")
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.CenterHorizontally))
    }

    val editingPlan = currentPlans.singleOrNull { it.id == editingPlanId }
    LaunchedEffect(showEditor, editingPlanId, plans) {
        if (showEditor && editingPlanId != null && plans != null && editingPlan == null) {
            showEditor = false
            snackbar.showSnackbar("План для редактирования больше недоступен.")
        }
    }
    if (showEditor && plans != null && (editingPlanId == null || editingPlan != null)) {
        val creationId = rememberSaveable { UUID.randomUUID().toString() }
        val draftScope = plannerDraftScopeKey(editingPlanId, creationId)
        var saveError by rememberScopedPlannerDraftValue<String?>(draftScope) { null }
        PlannerPlanEditorDialog(
            initial = editingPlan,
            places = places,
            kits = gearKits,
            gearCatalogReady = gearError == null,
            initialStatus = editingPlan?.status ?: PlannerStatus.DRAFT,
            draftScope = draftScope,
            onDismiss = { if (!mutationInProgress) showEditor = false },
            saving = mutationInProgress || reloadInProgress,
            saveError = saveError,
            onSave = { draft ->
                saveError = null
                var savedId: String? = null
                mutate({
                    try {
                        savedId = repository.save(draft, UUID.fromString(creationId)).getOrThrow().id
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        saveError = error.message ?: "Не удалось сохранить план."
                        throw error
                    }
                }) {
                    showEditor = false
                    selectedPlanId = savedId
                }
            }
        )
    }
    selectedPlan?.takeIf { !showEditor }?.let { plan ->
        PlannerPlanDetailsDialog(
            plan = plan,
            places = places,
            kits = gearKits,
            items = gearItems,
            gearError = gearError,
            preparation = gearPreparation.filterKeys { it.planId == plan.id },
            preparationError = gearPreparationError,
            progress = progressByPlanId[plan.id],
            scheduleInsight = remember(scheduleIndex, plan.id) { scheduleIndex.details(plan.id) },
            favorite = plan.id in favoritePlanIds,
            favoriteAvailable = favoriteReady && !favoriteBusy,
            liveOutings = liveOutings,
            weatherObservations = weatherObservations,
            weatherLoadError = weatherLoadError,
            weatherLoading = weatherLoading,
            linkedSafetyPlans = linkedSafetyPlans,
            safetyLoadError = linkedSafetyLoadError,
            knowledgeEntries = knowledgeEntries,
            knowledgeLoadError = knowledgeLoadError,
            knowledgeWarnings = knowledgeWarnings,
            tripLinks = tripLinks,
            tripLinksLoadError = tripLinksLoadError,
            tripLinkWriteInProgress = tripLinkWriteInProgress,
            onOpenSafetyPlan = { safetyId -> onOpenSafetyPlan(plan.id, safetyId) },
            onCreateSafetyPlan = { onCreateSafetyPlan(plan, places.singleOrNull { it.id == plan.placeId }?.name) },
            onOpenSafety = { onOpenSafety(plan.id) },
            onOpenKnowledgeArticle = { articleId -> onOpenKnowledgeArticle(plan.id, articleId) },
            onAskAi = { onAskAiAboutPlan(plan) },
            onSetTripLink = { type, targetId, linked -> changeTripLink(plan.id, type, targetId, linked) },
            onOpenWeather = { onOpenWeather(plan.id) },
            mutationInProgress = mutationInProgress || reloadInProgress,
            onDismiss = { selectedPlanId = null },
            onFavorite = { toggleFavorite(plan.id) },
            onOpenMapPlace = onOpenMapPlace,
            onOpenJournalOuting = onOpenJournalOuting,
            onUnlinkOuting = { outingId -> mutate({ repository.unlinkOuting(plan, outingId).getOrThrow() }) },
            onOpenGearItem = onOpenGearItem,
            onOpenFieldMode = { onOpenFieldMode(plan.id) },
            onEdit = { editingPlanId = plan.id; showEditor = true },
            onStatus = { status -> mutate({ repository.setStatus(plan.id, status, plan.status).getOrThrow() }) },
            onSaveResources = { profile, expected -> mutate({ repository.setResourceProfile(plan.id, profile, expected).getOrThrow() }) },
            onStart = { startingPlan = plan },
            onDelete = { deletingPlan = plan },
            onAddEntry = { kind -> creatingChecklistDraft = listOf(plan.id, kind.name, UUID.randomUUID().toString()) },
            onToggleEntry = { entry, checked -> mutate({ repository.setChecklistCompleted(plan.id, entry.id, checked, entry).getOrThrow() }) },
            onEditEntry = { checklistEditor = plan.id to it },
            onDeleteEntry = { deletingChecklistEntry = plan.id to it },
            onGearPreparation = { item, expectedState, updatedState ->
                mutate({
                    try {
                        gearPreparation = withContext(Dispatchers.IO) {
                            gearPreparationStore.setState(plan.id, item.id, updatedState, expectedState).getOrThrow()
                        }
                        gearPreparationError = null
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        when (val fresh = withContext(Dispatchers.IO) { gearPreparationStore.load() }) {
                            is PlannerGearPreparationLoadResult.Success -> gearPreparation = fresh.states
                            is PlannerGearPreparationLoadResult.Failure -> gearPreparationError = fresh.message
                        }
                        throw failure
                    }
                })
            }
        )
    }
    creatingChecklistDraft.takeIf { it.size == 3 }?.let { (ownerId, kindName, creationId) ->
        val kind = PlannerChecklistKind.entries.singleOrNull { it.name == kindName }
        if (kind != null && currentPlans.count { it.id == ownerId } == 1) {
            androidx.compose.runtime.key(creationId) {
                ChecklistEntryDialog(null, kind, onDismiss = { creatingChecklistDraft = emptyList() }) { title ->
                    mutate({ repository.addChecklistEntry(ownerId, title, kind, creationId).getOrThrow() }) {
                        creatingChecklistDraft = emptyList()
                    }
                }
            }
        }
    }
    checklistEditor?.let { (ownerId, entry) ->
        ChecklistEntryDialog(entry, entry.kind, onDismiss = { checklistEditor = null }) { title ->
            mutate({ repository.renameChecklistEntry(ownerId, entry.id, title, entry).getOrThrow() }) { checklistEditor = null }
        }
    }
    deletingChecklistEntry?.let { (ownerId, entry) ->
        AlertDialog(
            onDismissRequest = { deletingChecklistEntry = null },
            title = { Text("Удалить пункт?") },
            text = { Text("«${entry.title}» будет удалён из чек-листа.") },
            confirmButton = { TextButton(onClick = { mutate({ repository.deleteChecklistEntry(ownerId, entry.id, entry).getOrThrow() }) { deletingChecklistEntry = null } }) { Text("Удалить", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deletingChecklistEntry = null }) { Text("Отмена") } }
        )
    }
    startingPlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { startingPlan = null },
            title = { Text("Создать фактический выезд?") },
            text = {
                val prep = progressByPlanId[plan.id]
                val openTasks = plan.checklist.count { !it.isCompleted }
                val selectedKitRows = plan.gearKitIds.mapNotNull { kitId -> uniqueGearKits[kitId] }
                val selectedKitItemIds = selectedKitRows.flatMap { kit -> activePlannerGearItems(kit, gearItems) }.mapTo(mutableSetOf()) { it.id }
                val selectedExtraGear = gearPreparation.filter { (key, state) -> key.planId == plan.id && state.isSelected }
                    .keys.mapNotNull { key -> gearItems.firstOrNull { it.id == key.gearItemId } }.filterNot { it.id in selectedKitItemIds }
                Text(buildString {
                    append("Выезд будет создан только после твоего подтверждения формы JOURNAL; план сам по себе выездом не становится.")
                    if (selectedKitRows.isNotEmpty()) append("\n\nПодготовленные комплекты: ${selectedKitRows.joinToString { it.name }}.")
                    if (selectedExtraGear.isNotEmpty()) append("\nОтдельно выбрано снаряжение: ${selectedExtraGear.take(5).joinToString { it.name }}${if (selectedExtraGear.size > 5) " и ещё ${selectedExtraGear.size - 5}" else ""}.")
                    prep?.let { append("\nОтметки: взято ${it.packedGear}/${it.selectedGear}, проверено ${it.checkedGear}/${it.selectedGear}.") }
                    append("\nПодготовительный список не записывается как фактически использованное снаряжение; снимок GEAR для JOURNAL выбирается отдельно.")
                    if (!preparationDataAvailable) append("\nПолный статус подготовки сейчас неизвестен: локальные данные GEAR или отметки не прочитаны.")
                    prep?.let {
                        if (it.missingGearCount > 0 || it.unresolvedKitCount > 0)
                            append("\nНедоступные предметы: ${it.missingGearCount}; недоступные или неоднозначные комплекты: ${it.unresolvedKitCount}.")
                        if (it.repairGearCount > 0)
                            append("\nТребуют ремонта: ${it.repairGearCount}.")
                        if (it.wornGearCount > 0)
                            append("\nПроверить изношенное снаряжение: ${it.wornGearCount}.")
                        if (it.dateReviewGearCount > 0)
                            append("\nПроверить сроки годности или обслуживания: ${it.dateReviewGearCount}.")
                    }
                    if (openTasks > 0 || prep?.hasIncomplete == true) {
                        append("\n\nПодготовка ещё не завершена: $openTasks пунктов чек-листа не выполнено")
                        prep?.let { append("; снаряжение взято ${it.packedGear}/${it.selectedGear}, проверено ${it.checkedGear}/${it.selectedGear}") }
                        append(". Можно продолжить к выезду или вернуться к подготовке.")
                    } else append("\n\nФорма JOURNAL получит название, тип, сохранённое место, цели и заметки плана.")
                })
            },
            confirmButton = {
                TextButton(onClick = {
                    val place = places.firstOrNull { it.id == plan.placeId }
                    val launch = PlannerJournalLaunch(
                        planId = plan.id,
                        title = plan.title,
                        type = plan.type,
                        placeId = place?.id,
                        placeName = place?.name,
                        goals = plan.goals,
                        notes = plan.notes
                    )
                    startingPlan = null
                    onStartOuting(launch)
                }) { Text("Продолжить в JOURNAL") }
            },
            dismissButton = { TextButton(onClick = { startingPlan = null }) { Text("Отмена") } }
        )
    }
    deletingPlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { deletingPlan = null },
            title = { Text("Удалить план?") },
            text = { Text("План «${plan.title}» и его чек-лист будут удалены. Связанные фактические выезды JOURNAL останутся.") },
            confirmButton = { TextButton(onClick = { mutate({ repository.deletePlan(plan.id, plan).getOrThrow() }) { deletingPlan = null; selectedPlanId = null } }) { Text("Удалить", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deletingPlan = null }) { Text("Отмена") } }
        )
    }
}

/** Presentation only: preserve the caller-owned expansion flag and all saved-plan metrics. */
@Composable
internal fun PlannerWorkspaceSummaryFrame(
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val presentation = ru.dikora.app.ui.theme.resolveDalveterV2Presentation(appearance, colors)
    val decorate = presentation != null && presentation.strength > 0f && LocalDensity.current.fontScale < 1.3f
    val compact = appearance.density == AppearanceDensity.COMPACT
    val radius = if (appearance.cardShape == AppearanceCardShape.ROUNDED) 32.dp else 24.dp
    val premium = isDalveterPremiumAppearance(appearance)
    val dark = colors.background.luminance() < 0.5f
    val top = if (dark) colors.surfaceContainerHigh else colors.surface
    val bottom = if (dark) colors.surface else colors.surfaceContainerLow
    // Canonical light Swiss gets an independent, authored decorative illustration.
    // It never represents a saved trip, current conditions or a personal photo.
    // The existing seven legacy presentations, custom accents and enlarged/compact
    // layouts retain their previous summary, metrics and disclosure geometry.
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val font = LocalDensity.current.fontScale
    val swiss = if (ru.dikora.app.ui.theme.LocalDalveterVisualGrammar.current ==
        ru.dikora.app.ui.theme.DalveterVisualGrammar.SWISS)
        ru.dikora.app.ui.theme.resolveDalveterSwissPresentation(colors, appearance) else null
    val swissArt = swiss?.takeIf {
        appearance.basePalette == ru.dikora.app.data.appearance.AppearanceBasePalette.SWISS &&
            appearance.accentHex == null && appearance.navigationAccentHex == null &&
            !compact && !dark && it.canvas == Color.White && it.panel.alpha == 1f && it.mutedInk.alpha == 1f &&
            ru.dikora.app.ui.theme.dalveterSwissContrast(it.mutedInk, top) >= 4.5f &&
            ru.dikora.app.ui.theme.dalveterSwissContrast(it.mutedInk, bottom) >= 4.5f &&
            config.screenWidthDp >= 390 && config.screenHeightDp >= 844 &&
            font.isFinite() && font > 0f && font <= 1.15f
    }
    Card(modifier = Modifier.fillMaxWidth().testTag("planner-summary"),
        shape = RoundedCornerShape(radius),
        colors = CardDefaults.cardColors(containerColor = if (premium) colors.surface else colors.surfaceContainerHigh, contentColor = colors.onSurface),
        border = BorderStroke(1.dp, if (premium) colors.outlineVariant.copy(alpha = if (dark) 0.30f else 0.14f) else colors.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = if (premium) 3.dp else 2.dp)) {
        Column(Modifier.fillMaxWidth().then(if (premium) Modifier.background(Brush.verticalGradient(listOf(top, bottom))) else Modifier)
            .padding(if (compact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
            // Give the heading the whole row. The disclosure action has its own hit target,
            // never stealing the title's text width on a phone or with accessibility fonts.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(modifier = Modifier.size(48.dp).testTag("planner-summary-badge"),
                    shape = CircleShape, color = colors.primaryContainer) {
                    Box(contentAlignment = Alignment.Center) {
                        DalveterStyledIcon(DalveterIconKey.CALENDAR, modifier = Modifier.size(28.dp), tint = colors.onPrimaryContainer)
                    }
                }
                Text("Мои путешествия", modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.onSurface)
            }
            if (decorate) {
                Row(Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight().testTag("planner-v2-photo")) {
                        DikoraAssetImage("images/planner_hero.jpg", null, Modifier.matchParentSize(),
                            shape = RoundedCornerShape(14.dp), maxEdge = 640)
                    }
                    Box(Modifier.width(28.dp).fillMaxHeight().testTag("planner-v2-motif")) {
                        ru.dikora.app.ui.theme.DalveterV2DecorativeMotif(Modifier.matchParentSize(), appearance, colors)
                    }
                }
            }
            if (swissArt != null) {
                Text("Иллюстрация · не текущие условия",
                    modifier = Modifier.fillMaxWidth().testTag("planner-swiss-summary-photo-caption"),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = swissArt.mutedInk)
                DikoraAssetImage(assetPath = "images/dalveter/themes-v2/stone.webp", contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(72.dp).background(swissArt.panel)
                        .testTag("planner-swiss-summary-photo"),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    shape = androidx.compose.ui.graphics.RectangleShape, maxEdge = 384)
            }
            if (premium) FilledTonalButton(onClick = onToggle,
                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget).testTag("planner-summary-toggle"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer)) {
                Text(if (expanded) "Свернуть" else "Подробнее", modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            } else TextButton(onClick = onToggle,
                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget).testTag("planner-summary-toggle")) {
                Text(if (expanded) "Свернуть" else "Подробнее", modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            content()
        }
    }
}

@Composable
internal fun PlannerWorkspaceSummaryMetrics(metrics: List<Pair<String, String>>) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val compact = appearance.density == AppearanceDensity.COMPACT
    val fontScale = LocalDensity.current.fontScale
    val premium = isDalveterPremiumAppearance(appearance)
    val dark = colors.background.luminance() < 0.5f
    val metricSurface = if (premium) { if (dark) colors.surfaceContainerHighest else colors.surfaceContainerHigh } else colors.surface
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (fontScale >= 1.3f) 1 else ru.dikora.app.ui.theme.dikoraGridColumns(maxWidth.value, fontScale, 2)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            metrics.chunked(columns).forEachIndexed { rowIndex, group ->
                // All cards in a row share the naturally required height; no fixed clipping cap.
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.forEachIndexed { columnIndex, (label, value) ->
                        Surface(modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 88.dp)
                            .testTag("planner-summary-metric-${rowIndex * columns + columnIndex}"),
                            shape = RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 20.dp else 14.dp),
                            color = metricSurface,
                            contentColor = colors.onSurface,
                            border = BorderStroke(1.dp, if (premium) colors.outlineVariant.copy(alpha = if (dark) 0.24f else 0.12f) else colors.outlineVariant)) {
                            Column(Modifier.fillMaxWidth().padding(if (compact) 10.dp else 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(value, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = colors.primary)
                                Text(label, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    style = if (premium) MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp) else MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant)
                            }
                        }
                    }
                    repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
internal fun PlannerPlanCard(
    plan: PlannerPlan,
    places: List<PlaceEntry>,
    liveOutings: List<PlannerOutingSummary>,
    progress: PlannerPreparationProgress?,
    favorite: Boolean,
    favoriteAvailable: Boolean,
    conflictCount: Int?,
    onFavorite: () -> Unit,
    onOpen: () -> Unit
) {
    val placeName = plan.placeId?.let { id -> places.firstOrNull { it.id == id }?.name ?: "Место больше недоступно" }
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().clickable(
                    onClickLabel = "Открыть план",
                    role = Role.Button,
                    onClick = onOpen
                )
            ) {
                DikoraAssetImage(assetPath = "images/planner_hero.jpg", contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(96.dp), shape = DikoraTokens.cardRadiusLarge, maxEdge = 640)
                Column(Modifier.fillMaxWidth().padding(start = 14.dp, top = 14.dp, end = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(plan.type.label.uppercase(Locale("ru")), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                        Text(plan.status.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        IconButton(onClick = onFavorite, enabled = favoriteAvailable, modifier = Modifier.size(DikoraTokens.touchTarget)) {
                            Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = if (favorite) "Убрать из избранного" else "В избранное", tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(plan.title, modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${formatPlannerDate(plan.startsAt)} · ${formatDuration(plan.durationMinutes)}", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    placeName?.let {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    PlannerPreparationPanel(progress)
                    PlannerInsightsPanel(plan, conflictCount)
                    val outingCount = visiblePlannerOutings(plan, liveOutings).size
                    if (outingCount > 0) Text("Фактических выездов: $outingCount", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Box(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                LocalExportButton(
                    request = ru.dikora.app.data.export.LocalExportRequest("PLANNER", "PLAN", plan.id, "PLANNER-${plan.title}")
                )
            }
        }
    }
}

@Composable
private fun PlannerSectionSelector(
    current: PlannerWorkspaceSection,
    favoriteEnabled: Boolean,
    countLabel: (PlannerWorkspaceSection) -> String,
    onSelect: (PlannerWorkspaceSection) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter)) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()
            .heightIn(min = DikoraTokens.touchTarget).testTag("planner-section-trigger"), shape = DikoraTokens.controlRadius) {
            Text("Раздел: ${current.label} · ${countLabel(current)}", modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ExpandMore, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            PlannerWorkspaceSection.entries.forEach { section ->
                DropdownMenuItem(
                    text = { Text("${section.label} · ${countLabel(section)}") },
                    modifier = Modifier.testTag("planner-section-option-${section.name}"),
                    enabled = section != PlannerWorkspaceSection.FAVORITES || favoriteEnabled,
                    onClick = { expanded = false; onSelect(section) },
                )
            }
        }
    }
}

@Composable
private fun PlannerEmptyState(title: String, body: String) = DikoraIllustratedEmptyState(
    title = title,
    body = body,
    assetPath = "visual/dv_state_empty_trips.webp",
    fallbackIcon = Icons.Rounded.CalendarMonth
)

@Composable
private fun PlannerPlanDetailsDialog(
    plan: PlannerPlan,
    places: List<PlaceEntry>,
    kits: List<GearKit>,
    items: List<ru.dikora.app.data.gear.GearItem>,
    gearError: String?,
    preparation: Map<PlannerGearPreparationKey, PlannerGearPreparationState>,
    preparationError: String?,
    progress: PlannerPreparationProgress?,
    scheduleInsight: TripScheduleInsight?,
    favorite: Boolean,
    favoriteAvailable: Boolean,
    liveOutings: List<PlannerOutingSummary>,
    weatherObservations: List<WeatherObservation>,
    weatherLoadError: String? = null,
    weatherLoading: Boolean,
    linkedSafetyPlans: List<SafetyPlan>?,
    safetyLoadError: String?,
    knowledgeEntries: List<KnowledgeEntry>?,
    knowledgeLoadError: String?,
    knowledgeWarnings: List<String>,
    tripLinks: List<PlannerTripLink>?,
    tripLinksLoadError: String?,
    tripLinkWriteInProgress: Boolean,
    onOpenSafetyPlan: (String) -> Unit,
    onCreateSafetyPlan: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenKnowledgeArticle: (String) -> Unit,
    onAskAi: () -> Unit,
    onSetTripLink: (PlannerTripLinkType, String, Boolean) -> Unit,
    onOpenWeather: () -> Unit,
    mutationInProgress: Boolean,
    onDismiss: () -> Unit,
    onFavorite: () -> Unit,
    onOpenMapPlace: (String) -> Unit,
    onOpenJournalOuting: (String) -> Unit,
    onUnlinkOuting: (String) -> Unit,
    onOpenGearItem: (String) -> Unit,
    onOpenFieldMode: () -> Unit,
    onEdit: () -> Unit,
    onStatus: (PlannerStatus) -> Unit,
    onSaveResources: (TripResourceProfile?, TripResourceProfile?) -> Unit,
    onStart: () -> Unit,
    onDelete: () -> Unit,
    onAddEntry: (PlannerChecklistKind) -> Unit,
    onToggleEntry: (PlannerChecklistEntry, Boolean) -> Unit,
    onEditEntry: (PlannerChecklistEntry) -> Unit,
    onDeleteEntry: (PlannerChecklistEntry) -> Unit,
    onGearPreparation: (ru.dikora.app.data.gear.GearItem, PlannerGearPreparationState, PlannerGearPreparationState) -> Unit
) {
    var showStatusMenu by remember { mutableStateOf(false) }
    var onlyUnfinishedChecklist by remember(plan.id) { mutableStateOf(false) }
    var checklistSearch by remember(plan.id) { mutableStateOf("") }
    var gearSearch by remember(plan.id) { mutableStateOf("") }
    var showTripPacking by remember(plan.id) { mutableStateOf(false) }
    var unlinkOutingId by remember(plan) { mutableStateOf<String?>(null) }
    val tripPacking = ru.dikora.app.data.planner.plannerTripGearSelection(plan, kits, preparation)
    val uniqueKits = uniqueGearKitsById(kits)
    val place = plan.placeId?.let { id -> places.firstOrNull { it.id == id } }
    val linkedOutings = visiblePlannerOutings(plan, liveOutings)
    val checklistReview = remember(plan.checklist, checklistSearch, onlyUnfinishedChecklist) {
        reviewChecklist(plan.checklist, checklistSearch, onlyUnfinishedChecklist)
    }
    val taskEntries = checklistReview.valid.filter { it.kind == PlannerChecklistKind.TASK }
    val requiredEntries = checklistReview.valid.filter { it.kind == PlannerChecklistKind.REQUIRED_ITEM }
    val displayedTaskEntries = checklistReview.shown.filter { it.kind == PlannerChecklistKind.TASK }
    val displayedRequiredEntries = checklistReview.shown.filter { it.kind == PlannerChecklistKind.REQUIRED_ITEM }
    val durationComparison = remember(plan, liveOutings) { compareTripDuration(plan, liveOutings) }
    val selectedKitItemIdsForProgress = plan.gearKitIds.mapNotNull { kitId -> uniqueKits[kitId] }
        .flatMap { activePlannerGearItems(it, items) }.mapTo(mutableSetOf()) { it.id }
    val selectedGearIdsForProgress = selectedKitItemIdsForProgress + preparation.filter { (key, state) -> key.planId == plan.id && state.isSelected }.keys.map { it.gearItemId }
    val filteredGearItems = remember(items, gearSearch) {
        ru.dikora.app.data.gear.filterGear(ru.dikora.app.data.gear.confirmedGearById(items).values.toList(), query = gearSearch)
    }
    val gearZone = ZoneId.systemDefault()
    val gearToday = LocalDate.now(gearZone)
    val gearReviewDate = ru.dikora.app.data.gear.gearTripReviewDate(plan.startsAt, plan.durationMinutes, gearZone)
    val gearReviewThrough = maxOf(gearToday, gearReviewDate ?: gearToday)
    val tripGearAttention = remember(items, tripPacking, gearReviewThrough) {
        ru.dikora.app.data.gear.reviewGearAttention(items, tripPacking.itemIds, gearReviewThrough)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(plan.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${plan.type.label} · ${plan.status.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onFavorite, enabled = favoriteAvailable) {
                    Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = if (favorite) "Убрать из избранного" else "В избранное", tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(Modifier.heightIn(max = 590.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlannerPreparationPanel(if (gearError == null && preparationError == null) progress else null)
                Text("Процент отражает отметки подготовки, а не безопасность выезда.", style = MaterialTheme.typography.bodySmall)
                PlannerInsightsPanel(plan, scheduleInsight?.conflictCount, scheduleInsight, expanded = true)
                Text("ОСНОВНАЯ ИНФОРМАЦИЯ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("Начало: ${formatPlannerDate(plan.startsAt)} · ${formatDuration(plan.durationMinutes)}", style = MaterialTheme.typography.bodyMedium)
                PlannerResourcePanel(plan, mutationInProgress, onSaveResources)
                TextButton(onClick = onOpenFieldMode, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Explore, contentDescription = null)
                    Text("  Открыть поездку в FIELD MODE")
                }
                Text("МЕСТО · MAP", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (plan.placeId != null) {
                    if (place == null) {
                        PlannerDetailLine("MAP · сохранённый ID", "Место больше недоступно · ${plan.placeId}")
                    } else {
                        PlannerDetailLine("MAP · ${place.category.label}", place.name)
                        if (place.latitude != null && place.longitude != null) {
                            PlannerDetailLine("Координаты", String.format(Locale.ROOT, "%.5f, %.5f", place.latitude, place.longitude))
                        }
                        TextButton(onClick = { onOpenMapPlace(place.id) }) { Icon(Icons.Rounded.Place, null); Text("Открыть место в MAP") }
                    }
                } else Text("Место не выбрано", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PlanRoutePanel(plan.id, editable = true, planMinutes = plan.durationMinutes)
                Text("ПОГОДНЫЕ НАБЛЮДЕНИЯ", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("Только ручные записи WEATHER с тем же MAP ID и внутри интервала плана. Прогноз не подключён.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val planEnd = plannedExpeditionEnd(plan.startsAt, plan.durationMinutes)
                if (planEnd == null) Text("Период плана некорректен. Наблюдения не сопоставлены.", color = MaterialTheme.colorScheme.error)
                val weatherRows = if (plan.placeId == null || planEnd == null) emptyList() else weatherObservations.filter { it.mapPlaceId == plan.placeId && it.observedAt in plan.startsAt..planEnd }.sortedBy(WeatherObservation::observedAt)
                val expedition = ru.dikora.app.data.core.reviewExpedition(
                    ru.dikora.app.data.core.ExpeditionReviewInput(
                        destinationSelected = plan.placeId != null,
                        destinationResolved = place != null && places.count { it.id == plan.placeId } == 1,
                        coordinatesValid = place?.latitude?.let { lat -> place.longitude?.let { lon -> lat in -90.0..90.0 && lon in -180.0..180.0 } } == true,
                        checklistTotal = plan.checklist.size,
                        checklistDone = plan.checklist.count { it.isCompleted },
                        equipmentConfigured = plan.gearKitIds.isNotEmpty() || selectedGearIdsForProgress.isNotEmpty(),
                        equipmentReady = ru.dikora.app.data.core.reviewEquipmentReferences(
                            plan.gearKitIds, kits.map { it.id },
                            selectedGearIdsForProgress, items.map { it.id },
                            progress?.let { it.selectedGear > 0 && it.packedGear == it.selectedGear && it.checkedGear == it.selectedGear }
                        ),
                        safetyLinked = if (safetyLoadError != null || tripLinksLoadError != null) null else
                            ru.dikora.app.data.planner.confirmedSafetyLink(plan.id, tripLinks, linkedSafetyPlans?.map { it.id }),
                        weatherRecorded = if (weatherLoading || weatherLoadError != null) null else weatherRows.isNotEmpty()
                    )
                )
                Card(shape = DikoraTokens.cardRadius, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("ЦЕНТР ЭКСПЕДИЦИИ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Заполнено разделов: ${expedition.readyCount} из ${expedition.areas.size}", style = MaterialTheme.typography.bodyMedium)
                        expedition.areas.forEach { (area, state) ->
                            val label = when (area) {
                                ru.dikora.app.data.core.ExpeditionArea.DESTINATION -> "Место"
                                ru.dikora.app.data.core.ExpeditionArea.COORDINATES -> "Координаты"
                                ru.dikora.app.data.core.ExpeditionArea.CHECKLIST -> "Задачи"
                                ru.dikora.app.data.core.ExpeditionArea.EQUIPMENT -> "Снаряжение"
                                ru.dikora.app.data.core.ExpeditionArea.SAFETY -> "Связь с SAFETY"
                                ru.dikora.app.data.core.ExpeditionArea.WEATHER -> "Погодные записи"
                            }
                            val status = when (state) {
                                ru.dikora.app.data.core.ReviewState.READY -> "Заполнено"
                                ru.dikora.app.data.core.ReviewState.ACTION_NEEDED -> "Требует внимания"
                                ru.dikora.app.data.core.ReviewState.UNKNOWN -> "Нет подтверждения"
                                ru.dikora.app.data.core.ReviewState.NOT_CONFIGURED -> "Не задано"
                            }
                            ru.dikora.app.ui.theme.DikoraStatusPanel(label, status, when (state) {
                                ru.dikora.app.data.core.ReviewState.READY -> ru.dikora.app.ui.theme.DikoraStatusTone.POSITIVE
                                ru.dikora.app.data.core.ReviewState.ACTION_NEEDED -> ru.dikora.app.ui.theme.DikoraStatusTone.ATTENTION
                                else -> ru.dikora.app.ui.theme.DikoraStatusTone.NEUTRAL
                            })
                        }
                        Text("Это обзор заполненности данных, а не разрешение на выезд или оценка безопасности.", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (weatherLoadError != null) Text("Не удалось прочитать погодный дневник: $weatherLoadError", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                else if (weatherLoading) Text("Загружаем погодный дневник…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else if (weatherRows.isEmpty()) Text("Для выбранного места и периода погодных наблюдений нет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                weatherRows.forEach { row ->
                    val values = listOfNotNull(
                        row.temperatureC?.let { "${it} °C" },
                        row.windSpeedMps?.let { "ветер ${it} м/с" },
                        row.precipitationMm?.let { "осадки ${it} мм" },
                        row.pressureHpa?.let { "${it} гПа" }
                    )
                    PlannerDetailLine("${row.kind.label} · ${formatPlannerDate(row.observedAt)}", values.ifEmpty { listOf("показатели не заполнены") }.joinToString(" · ") + row.comment.takeIf(String::isNotBlank)?.let { " · $it" }.orEmpty())
                }
                TextButton(onClick = onOpenWeather) { Icon(Icons.Rounded.Cloud, null); Text("Открыть WEATHER") }
                if (plan.goals.isNotBlank()) PlannerDetailLine("Цели", plan.goals)
                if (plan.notes.isNotBlank()) PlannerDetailLine("Заметки", plan.notes)
                Text("Участники и онлайн-приглашения не поддерживаются в локальной модели Planner.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("ПОДГОТОВКА И ЗАДАЧИ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Статус", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                    Box {
                        TextButton(onClick = { showStatusMenu = true }, enabled = !mutationInProgress) { Text(plan.status.label) }
                        DropdownMenu(expanded = showStatusMenu, onDismissRequest = { showStatusMenu = false }) {
                            PlannerStatus.entries.forEach { status -> DropdownMenuItem(text = { Text(status.label) }, onClick = { showStatusMenu = false; if (status != plan.status) onStatus(status) }) }
                        }
                    }
                }
                Text("КОМПЛЕКТЫ GEAR · ${plan.gearKitIds.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (plan.gearKitIds.isEmpty()) Text("Комплекты не выбраны.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                plan.gearKitIds.forEach { kitId ->
                    val kit = uniqueKits[kitId]
                    if (kit == null) Text("Комплект недоступен в GEAR", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else {
                        Text(kit.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        val activeItems = activePlannerGearItems(kit, items)
                        if (activeItems.isEmpty()) Text("В комплекте нет доступных предметов.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        activeItems.forEach { item -> Text("• ${item.name}", style = MaterialTheme.typography.bodySmall) }
                    }
                }
                TextButton(onClick = { showTripPacking = true }, enabled = gearError == null && preparationError == null && (tripPacking.itemIds.isNotEmpty() || tripPacking.unresolvedKitIds.isNotEmpty())) {
                    Text("Общий вес и комплектность выезда · ${tripPacking.itemIds.size} поз.")
                }
                if (gearError == null && preparationError == null && (tripPacking.itemIds.isNotEmpty() || tripPacking.unresolvedKitIds.isNotEmpty())) {
                    Text("Проверка снаряжения к завершению поездки", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (gearReviewDate == null) Text("Дата завершения не определена; сроки проверены только на сегодня.", color = MaterialTheme.colorScheme.error)
                    if (tripPacking.unresolvedKitIds.isNotEmpty()) Text("Недоступные комплекты: ${tripPacking.unresolvedKitIds.size}", color = MaterialTheme.colorScheme.error)
                    if (tripGearAttention.isEmpty() && gearReviewDate != null && tripPacking.unresolvedKitIds.isEmpty()) Text("По сохранённым данным замечаний нет; это не подтверждает исправность.", style = MaterialTheme.typography.bodySmall)
                    tripGearAttention.take(8).forEach { line ->
                        Text("${line.item?.name ?: "Недоступная позиция"}: ${line.reasons.joinToString { it.label }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (tripGearAttention.size > 8) Text("И ещё ${tripGearAttention.size - 8} поз. — откройте снаряжение.", style = MaterialTheme.typography.bodySmall)
                }
                val selectedKitItemIds = plan.gearKitIds.mapNotNull { kitId -> uniqueKits[kitId] }
                    .flatMap { activePlannerGearItems(it, items) }.mapTo(mutableSetOf()) { it.id }
                if (items.isNotEmpty()) {
                    Text("ПОДГОТОВКА СНАРЯЖЕНИЯ · ТОЛЬКО ДЛЯ ЭТОГО ПЛАНА", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("Состав комплекта уже включён. Можно добавить предметы по отдельности; отметки не меняют общий инвентарь.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    DikoraSearchField(value = gearSearch, onValueChange = { gearSearch = it }, label = "Найти предмет GEAR")
                    filteredGearItems.forEach { item ->
                        val key = PlannerGearPreparationKey(plan.id, item.id)
                        val state = preparation[key] ?: PlannerGearPreparationState()
                        val inSelectedKit = item.id in selectedKitItemIds
                        val included = inSelectedKit || state.isSelected
                        Column(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = included,
                                    enabled = !inSelectedKit && !mutationInProgress && preparationError == null,
                                    onCheckedChange = { selected ->
                                        onGearPreparation(item, state, state.copy(isSelected = selected, isPacked = if (selected) state.isPacked else false, isChecked = if (selected) state.isChecked else false))
                                    }
                                )
                                Column {
                                    Text(item.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(if (inSelectedKit) "В выбранном комплекте · ${item.category.label}" else item.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (included) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = state.isPacked, enabled = !mutationInProgress && preparationError == null, onCheckedChange = { onGearPreparation(item, state, state.copy(isSelected = state.isSelected || !inSelectedKit, isPacked = it)) })
                                        Text("Взято", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = state.isChecked, enabled = !mutationInProgress && preparationError == null, onCheckedChange = { onGearPreparation(item, state, state.copy(isSelected = state.isSelected || !inSelectedKit, isChecked = it)) })
                                        Text("Проверено", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                TextButton(onClick = { onOpenGearItem(item.id) }) { Text("Открыть предмет в GEAR") }
                            }
                        }
                    }
                } else if (gearError == null) {
                    Text("Добавь или выбери комплект с предметами в GEAR, либо составь текстовый чек-лист.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                preparationError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                gearError?.let { Text("GEAR сейчас недоступен: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                DikoraSearchField(value = checklistSearch, onValueChange = { checklistSearch = it }, label = "Поиск по чек-листу")
                Text(if (checklistSearch.length > 256) "Запрос не должен превышать 256 символов" else "Все слова в любом порядке · показано ${checklistReview.shown.size} из ${checklistReview.valid.size}", style = MaterialTheme.typography.labelSmall)
                if (checklistReview.invalidCount > 0) Text("Неоднозначных или повреждённых пунктов: ${checklistReview.invalidCount}. Они сохранены, но скрыты из списка редактирования.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                FilterChip(selected = onlyUnfinishedChecklist, onClick = { onlyUnfinishedChecklist = !onlyUnfinishedChecklist }, label = { Text(if (onlyUnfinishedChecklist) "Только незавершённые" else "Показать только незавершённые") })
                Text("НУЖНО СДЕЛАТЬ · ${taskEntries.count { !it.isCompleted }} осталось", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (displayedTaskEntries.isEmpty()) Text(if (taskEntries.isEmpty()) "Нет корректных задач." else if (checklistSearch.isNotBlank()) "Нет задач по этому фильтру." else "Все задачи выполнены.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                displayedTaskEntries.forEach { entry -> PlannerChecklistRow(entry, mutationInProgress, onToggleEntry, onEditEntry, onDeleteEntry) }
                Text("НУЖНО ВЗЯТЬ · ${requiredEntries.count { !it.isCompleted }} осталось", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (displayedRequiredEntries.isEmpty()) Text(if (requiredEntries.isEmpty()) "Нет корректных пунктов списка вещей." else if (checklistSearch.isNotBlank()) "Нет вещей по этому фильтру." else "Все пункты списка вещей отмечены.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                displayedRequiredEntries.forEach { entry -> PlannerChecklistRow(entry, mutationInProgress, onToggleEntry, onEditEntry, onDeleteEntry) }
                val preparedGear = selectedGearIdsForProgress.mapNotNull { gearId -> items.firstOrNull { it.id == gearId } }
                Text("ПРОВЕРЕНО · ${preparedGear.count { preparation[PlannerGearPreparationKey(plan.id, it.id)]?.isChecked == true }}/${preparedGear.size} предметов", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (preparedGear.isEmpty()) Text("Сначала выбери предметы или комплект снаряжения ниже.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TextButton(onClick = { onAddEntry(PlannerChecklistKind.TASK) }, enabled = !mutationInProgress) { Icon(Icons.Rounded.Add, null); Text("Задача") }
                    TextButton(onClick = { onAddEntry(PlannerChecklistKind.REQUIRED_ITEM) }, enabled = !mutationInProgress) { Icon(Icons.Rounded.Add, null); Text("Вещь") }
                }
                PlannerEcosystemSection(
                    plan = plan,
                    safetyPlans = linkedSafetyPlans,
                    safetyLoadError = safetyLoadError,
                    knowledgeEntries = knowledgeEntries,
                    knowledgeLoadError = knowledgeLoadError,
                    knowledgeWarnings = knowledgeWarnings,
                    tripLinks = tripLinks,
                    tripLinksLoadError = tripLinksLoadError,
                    linkWriteInProgress = tripLinkWriteInProgress,
                    onOpenSafetyPlan = onOpenSafetyPlan,
                    onCreateSafetyPlan = onCreateSafetyPlan,
                    onOpenSafety = onOpenSafety,
                    onOpenKnowledgeArticle = onOpenKnowledgeArticle,
                    onAskAi = onAskAi,
                    onSetTripLink = onSetTripLink
                )
                Text("ФАКТИЧЕСКИЕ ВЫЕЗДЫ JOURNAL · ${linkedOutings.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (linkedOutings.isEmpty()) Text("Связанных фактических выездов нет. План не является выездом.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val unavailableOutingLinks = plan.linkedOutingIds.distinct().size - linkedOutings.map { it.id }.distinct().size
                if (unavailableOutingLinks > 0) Text("Недоступных связанных записей JOURNAL: $unavailableOutingLinks · ID плана сохранены.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                linkedOutings.forEach { outing ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text("${outing.title} · ${formatPlannerDate(outing.startedAt)} · ${outing.status}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        outing.finalComment?.takeIf(String::isNotBlank)?.let { PlannerDetailLine("Фактический итог", it) }
                        outing.note?.takeIf(String::isNotBlank)?.let { PlannerDetailLine("Заметка выезда", it) }
                        TextButton(onClick = { onOpenJournalOuting(outing.id) }) { Text("Открыть запись JOURNAL") }
                        TextButton(enabled = !mutationInProgress, onClick = { unlinkOutingId = outing.id }) { Text("Убрать связь") }
                    }
                }
                val unavailableIds = plan.linkedOutingIds.distinct().filter { id -> id.isNotBlank() && linkedOutings.none { it.id == id } }
                unavailableIds.take(10).forEach { id ->
                    TextButton(enabled = !mutationInProgress, onClick = { unlinkOutingId = id }) { Text("Убрать недоступную связь: $id") }
                }
                if (unavailableIds.size > 10) Text("Показаны первые 10 недоступных связей.", style = MaterialTheme.typography.labelSmall)
                durationComparison?.let { comparison ->
                    val actualSeconds = comparison.actualMillis / 1000L
                    val deltaSeconds = kotlin.math.abs(comparison.deltaMillis) / 1000L
                    Text("Время: план ${formatDuration(plan.durationMinutes)} · факт ${actualSeconds / 3600L} ч ${(actualSeconds % 3600L) / 60L} мин ${actualSeconds % 60L} с", style = MaterialTheme.typography.bodyMedium)
                    val direction = when { comparison.deltaMillis > 0L -> "Дольше плана"; comparison.deltaMillis < 0L -> "Короче плана"; else -> "Совпадает с планом" }
                    Text("$direction · ${deltaSeconds / 3600L} ч ${(deltaSeconds % 3600L) / 60L} мин ${deltaSeconds % 60L} с", style = MaterialTheme.typography.bodySmall)
                    Text("Сравнение одной записи с текущим планом; паузы входят в фактический интервал.", style = MaterialTheme.typography.labelSmall)
                }
                Text("Фактические расходы в модели Planner не записываются. История переходов статуса плана не ведётся; показан только текущий статус.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("План создан ${formatPlannerDate(plan.createdAt)} · последнее изменение ${formatPlannerDate(plan.updatedAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = onStart, enabled = !mutationInProgress) { Icon(painterResource(R.drawable.dv_action_play), null); Text("Начать выезд") }
                TextButton(onClick = onDismiss) { Text("Закрыть") }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete, enabled = !mutationInProgress) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onEdit, enabled = !mutationInProgress) { Text("Изменить") }
            }
        }
    )
    unlinkOutingId?.let { id ->
        AlertDialog(onDismissRequest = { unlinkOutingId = null },
            title = { Text("Убрать связь с выездом?") },
            text = { Text("Запись JOURNAL не удаляется. Изменяется только список связей этого плана.") },
            confirmButton = { TextButton(enabled = !mutationInProgress, onClick = { unlinkOutingId = null; onUnlinkOuting(id) }) { Text("Убрать связь") } },
            dismissButton = { TextButton(onClick = { unlinkOutingId = null }) { Text("Отмена") } })
    }
    if (showTripPacking && gearError == null && preparationError == null) {
        GearPackCalculatorDialog(GearKit("trip:${plan.id}", plan.title, tripPacking.itemIds, false), items,
            unresolvedKitCount = tripPacking.unresolvedKitIds.size,
            initialParticipants = plan.resourceProfile?.participants,
            reviewThrough = plannedExpeditionEnd(plan.startsAt, plan.durationMinutes)?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }) { showTripPacking = false }
    }
}

@Composable
private fun PlannerEcosystemSection(
    plan: PlannerPlan,
    safetyPlans: List<SafetyPlan>?,
    safetyLoadError: String?,
    knowledgeEntries: List<KnowledgeEntry>?,
    knowledgeLoadError: String?,
    knowledgeWarnings: List<String>,
    tripLinks: List<PlannerTripLink>?,
    tripLinksLoadError: String?,
    linkWriteInProgress: Boolean,
    onOpenSafetyPlan: (String) -> Unit,
    onCreateSafetyPlan: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenKnowledgeArticle: (String) -> Unit,
    onAskAi: () -> Unit,
    onSetTripLink: (PlannerTripLinkType, String, Boolean) -> Unit
) {
    var showSafetyChoices by remember(plan.id) { mutableStateOf(false) }
    var safetyChoiceQuery by remember(plan.id) { mutableStateOf("") }
    var safetyChoiceLimit by remember(plan.id, safetyChoiceQuery) { mutableIntStateOf(30) }
    val selectableSafety = safetyPlans.orEmpty().groupBy { it.id }.values.mapNotNull { it.singleOrNull() }.filter { it.id.isNotBlank() }
    val safetyQuery = ru.dikora.app.data.core.LocalTextQuery(safetyChoiceQuery)
    val matchingSafety = selectableSafety.filter { safetyQuery.matches(sequenceOf(it.title, it.type.label, it.status.label)) }
    val planLinks = tripLinks.orEmpty().filter { it.planId == plan.id }
    val safetyLink = planLinks.singleOrNull { it.type == PlannerTripLinkType.SAFETY_PLAN }
    val linkedSafety = safetyLink?.let { link -> safetyPlans?.singleOrNull { it.id == link.targetId } }
    val categoryFilter = when (plan.type) {
        PlannerTripType.FISHING -> setOf(KnowledgeCategory.FISH, KnowledgeCategory.GEAR, KnowledgeCategory.GUIDES, KnowledgeCategory.SEASONAL, KnowledgeCategory.SAFETY, KnowledgeCategory.REGULATIONS)
        PlannerTripType.HUNTING -> setOf(KnowledgeCategory.MAMMALS, KnowledgeCategory.BIRDS, KnowledgeCategory.TRACKS, KnowledgeCategory.GEAR, KnowledgeCategory.GUIDES, KnowledgeCategory.SEASONAL, KnowledgeCategory.SAFETY, KnowledgeCategory.REGULATIONS)
        PlannerTripType.REST -> setOf(KnowledgeCategory.PLANTS, KnowledgeCategory.BIRDS, KnowledgeCategory.MAMMALS, KnowledgeCategory.TRACKS, KnowledgeCategory.GUIDES, KnowledgeCategory.SEASONAL, KnowledgeCategory.SAFETY)
    }
    val linkedArticleIds = planLinks.filter { it.type == PlannerTripLinkType.KNOWLEDGE_ARTICLE }.mapTo(mutableSetOf()) { it.targetId }
    val uniqueArticles = knowledgeEntries.orEmpty().groupBy { it.article.id }.values.mapNotNull { it.singleOrNull() }.filter { it.article.id.isNotBlank() && !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }.associateBy { it.article.id }
    val linkedArticles = linkedArticleIds.mapNotNull(uniqueArticles::get)
    val unavailableArticleIds = linkedArticleIds - linkedArticles.mapTo(mutableSetOf()) { it.article.id }
    val suggestedArticles = uniqueArticles.values.filter { entry ->
        !entry.article.isArchived && entry.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN &&
            entry.article.category in categoryFilter && entry.article.id !in linkedArticleIds
    }

    Spacer(Modifier.height(4.dp))
    Text("ПОЛЕЗНЫЕ МАТЕРИАЛЫ · KNOWLEDGE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    when {
        knowledgeLoadError != null -> Text("Библиотека недоступна: $knowledgeLoadError. Материалы не подменены пустым списком.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        knowledgeEntries == null -> Text("Загружаем материалы библиотеки…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else -> {
            knowledgeWarnings.forEach { warning -> Text("Предупреждение KNOWLEDGE: $warning", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            Text("Показаны существующие статьи по категории плана; регион и сезон не предполагаются. Статус проверки и источник не меняются.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            linkedArticles.forEach { entry ->
                PlannerKnowledgeArticleRow(entry, onOpen = { onOpenKnowledgeArticle(entry.article.id) })
                TextButton(onClick = { onSetTripLink(PlannerTripLinkType.KNOWLEDGE_ARTICLE, entry.article.id, false) }, enabled = !linkWriteInProgress && tripLinksLoadError == null && tripLinks != null) { Text("Убрать связь с планом") }
            }
            unavailableArticleIds.forEach { articleId ->
                Text("Связанный материал недоступен · ID сохранён: $articleId", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { onSetTripLink(PlannerTripLinkType.KNOWLEDGE_ARTICLE, articleId, false) }, enabled = !linkWriteInProgress && tripLinksLoadError == null && tripLinks != null) { Text("Удалить только связь") }
            }
            if (suggestedArticles.isEmpty() && linkedArticles.isEmpty() && unavailableArticleIds.isEmpty()) {
                Text("В доступном каталоге нет материалов по категории этого плана.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            suggestedArticles.take(8).forEach { entry ->
                PlannerKnowledgeArticleRow(entry, onOpen = { onOpenKnowledgeArticle(entry.article.id) })
                TextButton(onClick = { onSetTripLink(PlannerTripLinkType.KNOWLEDGE_ARTICLE, entry.article.id, true) }, enabled = !linkWriteInProgress && tripLinksLoadError == null && tripLinks != null) { Text("Связать с планом") }
            }
        }
    }

    Spacer(Modifier.height(4.dp))
    Text("БЕЗОПАСНОСТЬ · SAFETY", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    when {
        tripLinksLoadError != null -> Text("Связи поездки не прочитаны: $tripLinksLoadError. Новая связь не создаётся.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        tripLinks == null -> Text("Загружаем связи поездки…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        safetyLoadError != null -> Text("SAFETY недоступен: $safetyLoadError. Существующие планы не изменены.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        safetyPlans == null -> Text("Загружаем планы SAFETY…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        safetyLink != null && linkedSafety != null -> {
            Text("Связанный план: ${linkedSafety.title} · ${linkedSafety.status.label}", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { onOpenSafetyPlan(linkedSafety.id) }) { Text("Открыть безопасность этой поездки") }
            TextButton(onClick = { onSetTripLink(PlannerTripLinkType.SAFETY_PLAN, safetyLink.targetId, false) }, enabled = !linkWriteInProgress) { Text("Убрать связь") }
        }
        safetyLink != null -> {
            Text("Связанный SAFETY-план недоступен · ID сохранён: ${safetyLink.targetId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { onSetTripLink(PlannerTripLinkType.SAFETY_PLAN, safetyLink.targetId, false) }, enabled = !linkWriteInProgress) { Text("Удалить только связь") }
        }
        else -> {
            Text("План SAFETY не связан. Связь хранит только стабильные ID и не копирует поля.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (selectableSafety.isEmpty()) Text("Нет однозначно доступных планов безопасности.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else {
                TextButton(onClick = { showSafetyChoices = true }, enabled = !linkWriteInProgress) { Text("Связать существующий план SAFETY") }
                DropdownMenu(expanded = showSafetyChoices, onDismissRequest = { showSafetyChoices = false }) {
                    OutlinedTextField(value = safetyChoiceQuery, onValueChange = { safetyChoiceQuery = it }, label = { Text("Поиск плана") }, singleLine = true)
                    matchingSafety.take(safetyChoiceLimit).forEach { safety -> DropdownMenuItem(
                        text = { Text("${safety.title} · ${safety.status.label}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        onClick = { showSafetyChoices = false; onSetTripLink(PlannerTripLinkType.SAFETY_PLAN, safety.id, true) }
                    ) }
                    if (matchingSafety.size > safetyChoiceLimit) DropdownMenuItem(text = { Text("Показать ещё") }, onClick = { safetyChoiceLimit += 30 })
                }
            }
            TextButton(onClick = onCreateSafetyPlan, enabled = !linkWriteInProgress) { Text("Создать план SAFETY для этой поездки") }
        }
    }
    TextButton(onClick = onOpenSafety) { Text("Открыть модуль SAFETY") }

    Spacer(Modifier.height(4.dp))
    Text("AI-ПОМОЩНИК", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    Text("Вопрос будет подготовлен по этому плану. AI читает только модули, разрешённые в настройках приватности; отправка не выполняется автоматически.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    TextButton(onClick = onAskAi) { Text("Спросить локальный AI об этом плане") }
}

@Composable
private fun PlannerKnowledgeArticleRow(entry: KnowledgeEntry, onOpen: () -> Unit) {
    val article = entry.article
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        TextButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth()) {
                Text(article.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${article.category.label} · ${article.sourceStatus.label}", style = MaterialTheme.typography.labelSmall, color = if (article.sourceStatus == KnowledgeSourceStatus.VERIFIED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            }
        }
        Text("Источник: ${article.sourceTitle.ifBlank { "не указан" }} · личная отметка: ${if (entry.personal.isSavedOffline) "сохранено офлайн" else "не сохранено офлайн"}${if (entry.personal.isFavorite) " · избранное" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (article.regionalNotes.isNotBlank()) Text("Региональные заметки: ${article.regionalNotes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (article.seasonalNotes.isNotBlank()) Text("Сезонные заметки: ${article.seasonalNotes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PlannerMonthCalendar(
    month: YearMonth,
    plans: List<PlannerPlan>,
    selectedDate: LocalDate,
    onMonthChange: (YearMonth) -> Unit,
    onDateSelected: (LocalDate) -> Unit
) {
    val firstDay = month.atDay(1)
    val mondayOffset = firstDay.dayOfWeek.value - 1
    val calendarCells: List<LocalDate?> = List(mondayOffset) { null } + (1..month.lengthOfMonth()).map(month::atDay)
    val plansByDate = plans.groupBy { Instant.ofEpochMilli(it.startsAt).atZone(ZoneId.systemDefault()).toLocalDate() }
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) { Icon(Icons.Rounded.ChevronLeft, "Предыдущий месяц") }
                Text(
                    SimpleDateFormat("LLLL yyyy", Locale("ru")).format(Date(firstDay.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())),
                    modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { onMonthChange(month.plusMonths(1)) }) { Icon(Icons.Rounded.ChevronRight, "Следующий месяц") }
            }
            Row(Modifier.fillMaxWidth()) {
                listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { day ->
                    Text(day, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            calendarCells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        if (date == null) {
                            Box(Modifier.weight(1f).height(42.dp))
                        } else {
                            val isSelected = date == selectedDate
                            val dayPlanCount = plansByDate[date].orEmpty().size
                            val hasPlans = dayPlanCount > 0
                            Surface(
                                onClick = { onDateSelected(date) },
                                modifier = Modifier.weight(1f).padding(2.dp),
                                shape = CircleShape,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                            ) {
                                Column(Modifier.height(42.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Text(date.dayOfMonth.toString(), color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
                                    if (hasPlans) Text(dayPlanCount.toString(), color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall, lineHeight = 8.sp)
                                }
                            }
                        }
                    }
                    repeat((7 - week.size).coerceAtLeast(0)) { Box(Modifier.weight(1f).height(42.dp)) }
                }
            }
        }
    }
}

@Composable
private fun PlannerDetailLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlannerPlanEditorDialog(
    initial: PlannerPlan?,
    places: List<PlaceEntry>,
    kits: List<GearKit>,
    gearCatalogReady: Boolean,
    initialStatus: PlannerStatus,
    draftScope: String,
    saving: Boolean,
    saveError: String?,
    onDismiss: () -> Unit,
    onSave: (PlannerPlanDraft) -> Unit
) {
    val expectedRevision by rememberScopedPlannerDraftValue(draftScope) { initial?.updatedAt ?: 0L }
    val expectedUpdatedAt = expectedRevision.takeIf { it > 0L }
    val fields = rememberPlannerPlanEditorFields(initial, initialStatus, draftScope)
    var title by fields.title
    var type by fields.type
    var startsAt by fields.startsAt
    var durationMinutes by fields.durationMinutes
    var placeId by fields.placeId
    var notes by fields.notes
    var goals by fields.goals
    var status by fields.status
    var selectedKitIds by fields.selectedKitIds
    var selectedTemplate by fields.selectedTemplate
    var showPlaceMenu by remember { mutableStateOf(false) }
    var showStatusMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val parsedMinutes = durationMinutes.takeIf { raw ->
        raw.length in 1..6 && raw.all { it in '0'..'9' }
    }?.toIntOrNull()?.takeIf { it in 1..525_600 }
    val valid = title.isNotBlank() && parsedMinutes != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (initial == null) "Новый план" else "Редактировать план", fontWeight = FontWeight.Bold)
                saveError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
        },
        text = {
            Column(Modifier.heightIn(max = 590.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (initial == null) {
                    Text("Быстрый старт", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExpeditionTemplate.entries.forEach { template ->
                            FilterChip(selected = selectedTemplate == template, onClick = {
                                selectedTemplate = template
                                type = template.type
                                durationMinutes = template.minutes.toString()
                                if (title.isBlank()) title = template.label
                            }, label = { Text(template.label) })
                        }
                    }
                    selectedTemplate?.let { template ->
                        Text("Будут добавлены задачи и необходимые вещи: ${template.tasks.size + template.items.size}. Тип и длительность можно изменить.")
                        TextButton(onClick = { selectedTemplate = null }) { Text("Без шаблона чек-листа") }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlannerTripType.entries.forEach { option -> FilterChip(selected = type == option, onClick = { type = option }, label = { Text(option.label) }) }
                }
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(painterResource(R.drawable.dv_action_calendar), null); Spacer(Modifier.width(6.dp)); Text(formatPlannerDate(startsAt))
                }
                OutlinedButton(onClick = { showTimePicker = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(painterResource(R.drawable.dv_action_clock), null); Spacer(Modifier.width(6.dp)); Text("Изменить время")
                }
                OutlinedTextField(
                    value = durationMinutes,
                    // Keep invalid pasted input and one overflow character rather than changing its value.
                    onValueChange = { durationMinutes = it.take(7) },
                    label = { Text("Продолжительность, минут") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = durationMinutes.isNotEmpty() && parsedMinutes == null,
                    supportingText = if (durationMinutes.isNotEmpty() && parsedMinutes == null) {
                        { Text("Введите целое число от 1 до 525 600 без знаков и дробной части.") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Box {
                    OutlinedButton(onClick = { showPlaceMenu = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                        Icon(Icons.Rounded.Place, null); Spacer(Modifier.width(6.dp)); Text(placeId?.let { id -> places.firstOrNull { it.id == id }?.name ?: "Место недоступно" } ?: "Выбрать место (необязательно)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = showPlaceMenu, onDismissRequest = { showPlaceMenu = false }) {
                        DropdownMenuItem(text = { Text("Без места") }, onClick = { placeId = null; showPlaceMenu = false })
                        places.forEach { place ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(place.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            buildString {
                                                append(place.category.label)
                                                if (place.latitude != null && place.longitude != null) append(" · ${String.format(Locale.ROOT, "%.4f, %.4f", place.latitude, place.longitude)}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                onClick = { placeId = place.id; showPlaceMenu = false }
                            )
                        }
                    }
                }
                OutlinedTextField(value = goals, onValueChange = { goals = it }, label = { Text("Цели") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 3)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Заметки") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 3)
                Box {
                    OutlinedButton(onClick = { showStatusMenu = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) { Text("Статус: ${status.label}") }
                    DropdownMenu(expanded = showStatusMenu, onDismissRequest = { showStatusMenu = false }) {
                        PlannerStatus.entries.forEach { option -> DropdownMenuItem(text = { Text(option.label) }, onClick = { status = option; showStatusMenu = false }) }
                    }
                }
                PlannerKitLinkEditor(kits, selectedKitIds, catalogReady = gearCatalogReady, saving = saving) {
                    selectedKitIds = ArrayList(it)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid && !saving, onClick = savePlan@{
                val minutes = parsedMinutes ?: return@savePlan
                onSave(PlannerPlanDraft(
                    id = initial?.id, title = title, type = type, startsAt = startsAt,
                    durationMinutes = minutes, placeId = placeId,
                    notes = notes, goals = goals, status = status, gearKitIds = selectedKitIds.toSet(),
                    checklist = initial?.checklist ?: selectedTemplate?.newChecklist().orEmpty(),
                    expectedUpdatedAt = expectedUpdatedAt
                ))
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Отмена") } }
    )
    if (showDatePicker) {
        val zone = remember { ZoneId.systemDefault() }
        val localStart = Instant.ofEpochMilli(startsAt).atZone(zone)
        val yearRange = DatePickerDefaults.YearRange
        val initialDate = plannerInitialCalendarSelection(localStart.toLocalDate(), yearRange)
        val state = rememberDatePickerState(initialSelectedDateMillis = initialDate, yearRange = yearRange)
        var rejectedDate by remember { mutableStateOf<Long?>(null) }
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = { TextButton(onClick = {
                val selected = state.selectedDateMillis ?: return@TextButton
                val resolved = resolvePlannerLocalStart(plannerPickedCalendarDate(selected), localStart.toLocalTime(), zone, startsAt)
                if (resolved == null) {
                    rejectedDate = selected
                } else {
                    startsAt = resolved
                    showDatePicker = false
                }
            }, enabled = state.selectedDateMillis != null) { Text("Готово") } },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Отмена") } }
        ) {
            DatePicker(state = state)
            if (initialDate == null && state.selectedDateMillis == null) {
                Text("Сохранённая дата вне диапазона календаря. Выберите другую дату.",
                    modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error)
            }
            if (rejectedDate != null && rejectedDate == state.selectedDateMillis) {
                Text("Такого времени в выбранную дату нет из-за перевода часов. Выберите другую дату или сначала измените время.",
                    modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (showTimePicker) {
        val zone = remember { ZoneId.systemDefault() }
        val localStart = Instant.ofEpochMilli(startsAt).atZone(zone)
        val state = rememberTimePickerState(initialHour = localStart.hour, initialMinute = localStart.minute, is24Hour = true)
        val pickedMinute = state.hour * 60 + state.minute
        var rejectedMinute by remember { mutableStateOf<Int?>(null) }
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Время начала") },
            text = {
                Column {
                    TimePicker(state = state)
                    if (rejectedMinute == pickedMinute) {
                        Text("Это время не существует в выбранном часовом поясе или выходит за допустимый диапазон. Выберите другое время.",
                            color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = { TextButton(onClick = {
                // The picker only displays minutes. Confirming the shown minute is not a timestamp edit.
                if (state.hour == localStart.hour && state.minute == localStart.minute) {
                    showTimePicker = false
                    return@TextButton
                }
                val time = java.time.LocalTime.of(state.hour, state.minute)
                val resolved = resolvePlannerLocalStart(localStart.toLocalDate(), time, zone, startsAt)
                if (resolved == null) {
                    rejectedMinute = pickedMinute
                } else {
                    startsAt = resolved
                    showTimePicker = false
                }
            }) { Text("Готово") } },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Отмена") } }
        )
    }
}

// Extracted so the equipment controls can be verified without Robolectric's dialog window.
@Composable
internal fun PlannerKitLinkEditor(
    kits: List<GearKit>,
    selectedKitIds: List<String>,
    catalogReady: Boolean,
    saving: Boolean,
    onSelectionChanged: (List<String>) -> Unit
) {
    Text("Комплекты GEAR", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    if (!catalogReady) {
        Text("Комплекты не проверены. Связи не сброшены.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    // Duplicate catalog IDs stay unselectable even when the rows match.
    val rowsById = kits.filter { it.id.isNotBlank() }.groupBy { it.id }
    val available = uniqueGearKitsById(kits).values.toList()
    if (available.isEmpty()) Text("Доступных комплектов GEAR нет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    available.forEach { kit ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = kit.id in selectedKitIds,
                enabled = !saving,
                onCheckedChange = { checked -> onSelectionChanged(if (checked) selectedKitIds + kit.id else selectedKitIds - kit.id) }
            )
            Text("${kit.name} · ${kit.itemIds.size} предметов", style = MaterialTheme.typography.bodySmall)
        }
    }
    selectedKitIds.distinct().filter { rowsById[it]?.size != 1 }.forEach { id ->
        val status = if (id in rowsById) "Комплект неоднозначен" else "Комплект недоступен"
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$status · $id",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = { onSelectionChanged(selectedKitIds - id) }, enabled = !saving) {
                Icon(Icons.Rounded.Close, contentDescription = "Убрать связь с комплектом $id")
            }
        }
    }
}

private val checklistStringListSaver = listSaver<List<String>, String>(
    save = { it },
    restore = { it.toList() }
)

@Composable
private fun ChecklistEntryDialog(initial: PlannerChecklistEntry?, kind: PlannerChecklistKind, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val maxDraftLength = 1024
    // Only new titles go into the Activity Bundle. Existing titles remain readable.
    var savedDraft by rememberSaveable(stateSaver = checklistStringListSaver) {
        mutableStateOf(listOf("", "accepted"))
    }
    var editedTitle by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    val newTitle = savedDraft[0]
    val inputRejected = initial == null && savedDraft[1] == "rejected"
    val title = if (initial == null) newTitle else editedTitle
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) if (kind == PlannerChecklistKind.TASK) "Новая задача" else "Нужная вещь" else "Изменить пункт") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { input ->
                    if (initial != null) editedTitle = input
                    else if (input.length > maxDraftLength) {
                        savedDraft = listOf(newTitle, "rejected")
                    } else if (input != newTitle) {
                        savedDraft = listOf(input, "accepted")
                    }
                },
                label = { Text("Название") },
                isError = inputRejected,
                supportingText = if (inputRejected) {
                    { Text("Слишком длинный текст (максимум 1024). Он не принят. Измени название.") }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(enabled = title.isNotBlank() && !inputRejected, onClick = { onSave(title.trim()) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

private fun formatPlannerDate(millis: Long): String = SimpleDateFormat("EEE, d MMM yyyy · HH:mm", Locale("ru")).format(Date(millis))
private fun formatPlannerDay(date: LocalDate): String = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("ru")).format(Date(date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()))
private fun formatDuration(minutes: Int): String = if (minutes % 60 == 0) "${minutes / 60} ч" else "${minutes / 60} ч ${minutes % 60} мин"
