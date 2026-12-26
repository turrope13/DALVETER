package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterStyledIcon
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.LocalAppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceBadgeStyle
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DikoraNatureMark
import ru.dikora.app.ui.theme.DikoraScrimTokens
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraPalette
import ru.dikora.app.ui.theme.DikoraPrimaryButton
import ru.dikora.app.ui.theme.DikoraSecondaryButton
import ru.dikora.app.ui.theme.DikoraCard
import ru.dikora.app.ui.theme.DikoraClickableCard
import ru.dikora.app.data.core.SmartTaskKind
import ru.dikora.app.data.core.WorkspaceShortcut
import ru.dikora.app.ui.theme.DikoraSectionHeading
import ru.dikora.app.ui.theme.DikoraEmptyState
import ru.dikora.app.ui.theme.DikoraStateKind
import ru.dikora.app.ui.theme.dikoraEntrance
import ru.dikora.app.ui.theme.DikoraQuickAction
import ru.dikora.app.ui.theme.DikoraQuickActionsRow
import ru.dikora.app.ui.theme.DikoraStateView
import ru.dikora.app.ui.theme.DikoraPageHeading
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.StatusBadge
import ru.dikora.app.ui.theme.ActionCard
import ru.dikora.app.ui.theme.AppHeader
import ru.dikora.app.ui.theme.SectionHeader
import ru.dikora.app.ui.theme.ModuleCard
import ru.dikora.app.ui.theme.InformationBanner
import ru.dikora.app.ui.theme.PineTreeIcon
import ru.dikora.app.ui.theme.LeafIcon
import ru.dikora.app.ui.theme.StatusBadgeTone
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import java.util.Calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import ru.dikora.app.data.core.HomeAction
import ru.dikora.app.data.core.requiresAttention
import ru.dikora.app.data.core.visibleHomePriorities
import ru.dikora.app.ui.theme.dikoraTileColumns
import ru.dikora.app.ui.theme.stackDikoraSection
import ru.dikora.app.data.core.HomeContext
import ru.dikora.app.data.core.HomeOutingMode
import ru.dikora.app.data.core.homeOutingMode
import ru.dikora.app.ui.theme.DikoraStatusPanel
import ru.dikora.app.ui.theme.DikoraStatusTone
import ru.dikora.app.data.core.prioritizeHome
import ru.dikora.app.data.core.WorkspaceHealth
import ru.dikora.app.data.core.WorkspaceModule
import ru.dikora.app.data.core.workspaceState
import ru.dikora.app.data.core.reviewOfflineRecords
import ru.dikora.app.data.core.homeEvidenceCount
import ru.dikora.app.data.core.homeSafetySignal
import ru.dikora.app.data.core.homeFieldPlanTarget
import ru.dikora.app.data.planner.plannedExpeditionEnd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.AppTab
import ru.dikora.app.LogoMark
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.ai.AiAnswer
import ru.dikora.app.data.ai.AiRepository
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.community.CommunityDraftStatus
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.TripEntry
import ru.dikora.app.data.TripKind
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.weather.WeatherPreviewGap
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.planner.PlannerGearPreparationLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyPlan
import ru.dikora.app.data.safety.SafetyPlanStatus
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.weather.WeatherRepository
import kotlinx.coroutines.Dispatchers
import androidx.compose.material3.AssistChip
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale


/** §5 Premium Home: real geolocation status — permission + GPS provider, never invented. */
internal fun homeGeoStatusText(granted: Boolean, gpsEnabled: Boolean): String = when {
    !granted -> "Нет GPS-доступа"
    gpsEnabled -> "GPS готов"
    else -> "GPS выключен"
}

internal fun homeDataStatusText(issueCount: Int): String =
    if (issueCount <= 0) "Данные: ок" else "Замечаний: $issueCount"

internal fun resolveHomeGeoStatus(context: android.content.Context): String {
    val granted = ContextCompat.checkSelfPermission(
        context, android.Manifest.permission.ACCESS_FINE_LOCATION
    ) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    if (!granted) return homeGeoStatusText(granted = false, gpsEnabled = false)
    val manager = context.getSystemService(android.content.Context.LOCATION_SERVICE)
        as? android.location.LocationManager
    val gpsEnabled = runCatching {
        manager?.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) == true
    }.getOrDefault(false)
    return homeGeoStatusText(granted = true, gpsEnabled = gpsEnabled)
}

@Composable
internal fun HomeStatusRow(geoStatus: String, dataStatus: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AssistChip(
            onClick = {},
            label = { Text(geoStatus, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("home-geo-status"),
        )
        AssistChip(
            onClick = {},
            label = { Text(dataStatus, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("home-data-status"),
        )
    }
}

/** Drawer artwork is selected by destination, never by ImageVector equality. */
private data class HomeDrawerDestination(
    val id: String,
    val label: String,
    val glyph: androidx.compose.ui.graphics.vector.ImageVector,
    val open: () -> Unit,
    val iconKey: DalveterIconKey? = null,
    val originalAsset: Int? = null,
)

@Composable
fun HomeScreen(
    journalRepository: JournalRepository,
    placeRepository: PlaceRepository,
    placeVisitStore: PlaceVisitStore,
    gearRepository: GearRepository,
    plannerRepository: PlannerRepository,
    gearPreparationStore: PlannerGearPreparationStore,
    safetyRepository: SafetyRepository,
    knowledgeRepository: KnowledgeRepository,
    weatherRepository: WeatherRepository,
    communityRepository: CommunityRepository,
    aiRepository: AiRepository,
    refreshKey: Int,
    onNavigate: (AppTab) -> Unit,
    onOpenOuting: (String) -> Unit,
    onOpenPlace: (String) -> Unit,
    onCreateOuting: () -> Unit,
    onOpenPlan: (String) -> Unit,
    onOpenPlannerSection: (PlannerWorkspaceSection) -> Unit,
    onCreatePlan: () -> Unit,
    onCreatePlace: () -> Unit = { onNavigate(AppTab.PLACES) },
    onOpenCatalog: () -> Unit,
    onOpenGear: () -> Unit,
    onCreateGearItem: () -> Unit = { onOpenGear() },
    onOpenGearKit: (String) -> Unit = { onOpenGear() },
    onOpenKnowledge: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenWeather: () -> Unit = {},
    onOpenCommunity: () -> Unit = {},
    onOpenCommunityDraft: (String) -> Unit = {},
    onOpenAi: () -> Unit = {},
    onOpenFieldMode: (String?, String?) -> Unit = { _, _ -> },
    onOpenSearch: (String) -> Unit = {},
    onOpenOfflineCenter: () -> Unit = {}
) {
    var journalRetry by remember(journalRepository, refreshKey) { mutableStateOf(0) }
    val journal = androidx.compose.runtime.key(journalRepository, refreshKey, journalRetry) {
        val source = remember { homeJournalStates { journalRepository.observeOutings() } }
        source.collectAsState(initial = HomeJournalState.Loading).value
    }
    val outings = (journal as? HomeJournalState.Ready)?.records.orEmpty()
    val journalFlowLoaded = journal !is HomeJournalState.Loading
    val journalUnavailable = journal is HomeJournalState.Unavailable
    var placesResult by remember(placeRepository, refreshKey) { mutableStateOf<PlaceLoadResult?>(null) }
    var gearResult by remember(gearRepository, refreshKey) { mutableStateOf<GearLoadResult?>(null) }
    var plannerResult by remember(plannerRepository, refreshKey) { mutableStateOf<PlannerLoadResult?>(null) }
    var prepResult by remember(gearPreparationStore, refreshKey) { mutableStateOf<PlannerGearPreparationLoadResult?>(null) }
    var visitsResult by remember(placeVisitStore, refreshKey) { mutableStateOf<PlaceVisitLoadResult?>(null) }
    var safetyResult by remember(safetyRepository, refreshKey) { mutableStateOf<SafetyLoadResult?>(null) }
    var knowledgeResult by remember(knowledgeRepository, refreshKey) { mutableStateOf<KnowledgeLoadResult?>(null) }
    var weatherResult by remember(weatherRepository, refreshKey) { mutableStateOf<WeatherLoadResult?>(null) }
    var communityResult by remember(communityRepository, refreshKey) { mutableStateOf<CommunityLoadResult?>(null) }
    var intelligenceAnswers by remember(aiRepository, refreshKey) { mutableStateOf<List<AiAnswer>>(emptyList()) }
    var intelligenceWarnings by remember(aiRepository, refreshKey) { mutableStateOf<List<String>>(emptyList()) }
    var intelligenceLoaded by remember(aiRepository, refreshKey) { mutableStateOf(false) }

    LaunchedEffect(refreshKey, communityRepository) {
        communityResult = withContext(Dispatchers.IO) {
            try { communityRepository.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                CommunityLoadResult.Failure(error.message ?: "Не удалось прочитать материалы COMMUNITY.")
            }
        }
    }
    LaunchedEffect(refreshKey, aiRepository) {
        intelligenceLoaded = false
        val result = withContext(Dispatchers.IO) {
            try { Result.success(aiRepository.loadInsights()) }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { Result.failure(error) }
        }
        result.onSuccess { (answers, warnings) ->
            intelligenceAnswers = answers
            intelligenceWarnings = warnings
        }.onFailure { error ->
            intelligenceAnswers = emptyList()
            intelligenceWarnings = listOf(error.message ?: "Локальная аналитика временно недоступна.")
        }
        intelligenceLoaded = true
    }

    LaunchedEffect(refreshKey, placeRepository) {
        placesResult = withContext(Dispatchers.IO) {
            try { placeRepository.loadPlaces() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                PlaceLoadResult.Failure(error.message ?: "Не удалось прочитать места.")
            }
        }
    }

    LaunchedEffect(refreshKey, gearRepository) {
        gearResult = withContext(Dispatchers.IO) {
            try { gearRepository.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                GearLoadResult.Failure(error.message ?: "Не удалось прочитать снаряжение.")
            }
        }
    }

    LaunchedEffect(refreshKey, plannerRepository) {
        plannerResult = withContext(Dispatchers.IO) {
            try { plannerRepository.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                PlannerLoadResult.Failure(error.message ?: "Не удалось прочитать планы.")
            }
        }
    }

    LaunchedEffect(refreshKey, placeVisitStore) {
        visitsResult = withContext(Dispatchers.IO) {
            try { placeVisitStore.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                PlaceVisitLoadResult.Failure(error.message ?: "Не удалось прочитать историю мест.")
            }
        }
    }

    LaunchedEffect(refreshKey, gearPreparationStore) {
        prepResult = withContext(Dispatchers.IO) {
            try { gearPreparationStore.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                PlannerGearPreparationLoadResult.Failure(error.message ?: "Не удалось прочитать подготовку к выездам.")
            }
        }
    }

    LaunchedEffect(refreshKey, safetyRepository) {
        safetyResult = withContext(Dispatchers.IO) {
            try { safetyRepository.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                SafetyLoadResult.Failure(error.message ?: "Не удалось прочитать планы SAFETY.")
            }
        }
    }

    LaunchedEffect(refreshKey, knowledgeRepository) {
        knowledgeResult = withContext(Dispatchers.IO) {
            try { knowledgeRepository.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                KnowledgeLoadResult.Failure(error.message ?: "Не удалось прочитать библиотеку KNOWLEDGE.")
            }
        }
    }

    LaunchedEffect(refreshKey, weatherRepository) {
        weatherResult = withContext(Dispatchers.IO) {
            try { weatherRepository.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                WeatherLoadResult.Failure(error.message ?: "Не удалось прочитать погодный дневник.")
            }
        }
    }

    val outingReview = remember(outings) { reviewOfflineRecords(outings) { it.id } }
    val placeReview = remember(placesResult) { reviewOfflineRecords((placesResult as? PlaceLoadResult.Success)?.places.orEmpty()) { it.id } }
    val planReview = remember(plannerResult) { reviewOfflineRecords((plannerResult as? PlannerLoadResult.Success)?.plans.orEmpty()) { it.id } }
    val plans = remember(planReview) { planReview.records.filter { plannedExpeditionEnd(it.startsAt, it.durationMinutes) != null } }
    val planIssues = planReview.hasIssues || plans.size != planReview.records.size
    val rawGear = (gearResult as? GearLoadResult.Success)?.snapshot
    val gearIssues = remember(rawGear) { rawGear?.let { reviewOfflineRecords(it.items) { item -> item.id }.hasIssues ||
        reviewOfflineRecords(it.kits) { kit -> kit.id }.hasIssues ||
        it.items.map { item -> item.id }.distinct().size != it.items.size ||
        it.kits.map { kit -> kit.id }.distinct().size != it.kits.size } ?: false }
    val safetyReview = remember(safetyResult) { reviewOfflineRecords((safetyResult as? SafetyLoadResult.Success)?.snapshot?.plans.orEmpty()) { it.id } }
    val knowledgeIssues = remember(knowledgeResult) { (knowledgeResult as? KnowledgeLoadResult.Success)?.entries?.let { rows ->
        ru.dikora.app.data.knowledge.unambiguousKnowledgeEntries(rows).size != rows.distinct().size
    } ?: false }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(15_000L)
        }
    }
    val weatherIssues = remember(weatherResult, now) {
        (weatherResult as? WeatherLoadResult.Success)?.let {
            ru.dikora.app.data.weather.homeWeatherHasIssues(it, now)
        } ?: false
    }
    val communityReview = remember(communityResult) { reviewOfflineRecords((communityResult as? CommunityLoadResult.Success)?.snapshot?.drafts.orEmpty()) { it.id } }
    val confirmedOutings = outingReview.records
    val places = placeReview.records
    val gear = rawGear.takeUnless { gearIssues }
    val workspaceHealth = WorkspaceHealth(mapOf(
        WorkspaceModule.JOURNAL to workspaceState(journalFlowLoaded, journalUnavailable, outingReview.hasIssues),
        WorkspaceModule.PLACES to workspaceState(placesResult != null, placesResult is PlaceLoadResult.Failure, placeReview.hasIssues),
        WorkspaceModule.GEAR to workspaceState(gearResult != null, gearResult is GearLoadResult.Failure, gearIssues),
        WorkspaceModule.PLANNER to workspaceState(plannerResult != null, plannerResult is PlannerLoadResult.Failure, planIssues),
        WorkspaceModule.PREPARATION to workspaceState(prepResult != null, prepResult is PlannerGearPreparationLoadResult.Failure),
        WorkspaceModule.VISITS to workspaceState(visitsResult != null, visitsResult is PlaceVisitLoadResult.Failure),
        WorkspaceModule.SAFETY to workspaceState(safetyResult != null, safetyResult is SafetyLoadResult.Failure, safetyReview.hasIssues),
        WorkspaceModule.KNOWLEDGE to workspaceState(knowledgeResult != null, knowledgeResult is KnowledgeLoadResult.Failure, knowledgeIssues),
        WorkspaceModule.WEATHER to workspaceState(weatherResult != null, weatherResult is WeatherLoadResult.Failure, weatherIssues),
        WorkspaceModule.COMMUNITY to workspaceState(communityResult != null, communityResult is CommunityLoadResult.Failure, communityReview.hasIssues),
        WorkspaceModule.AI to workspaceState(intelligenceLoaded, false, intelligenceWarnings.isNotEmpty())
    ))

    val preparationStates = (prepResult as? PlannerGearPreparationLoadResult.Success)?.states
    val incompletePreparationPlans = remember(plans, preparationStates, gear) {
        if (preparationStates != null && gear != null) {
            val index = PlannerPreparationIndex(gear.kits, gear.items, preparationStates)
            plans.filter { plan -> plan.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) &&
                index.progress(plan).hasIncomplete }.sortedBy { it.startsAt }
        } else emptyList()
    }
    val localToday = LocalDate.now(ZoneId.systemDefault())
    val todayPlans = remember(plans, localToday, ZoneId.systemDefault()) { plans.filter { plan ->
        plan.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) &&
            Instant.ofEpochMilli(plan.startsAt).atZone(ZoneId.systemDefault()).toLocalDate() == localToday
    }.sortedBy { it.startsAt } }
    val safetyDeadlines = remember(safetyResult, safetyReview, now) {
        if (safetyResult is SafetyLoadResult.Success) safetyReview.records
            .groupingBy { ru.dikora.app.data.safety.classifySafetyDeadline(it, now) }.eachCount() else null
    }
    val safetyComplete = workspaceHealth.canUse(WorkspaceModule.SAFETY)
    val overdueCount = safetyDeadlines?.let { homeEvidenceCount(safetyComplete, it[ru.dikora.app.data.safety.SafetyDeadlineStatus.DUE_OR_OVERDUE] ?: 0) }
    val approachingReturns = safetyDeadlines?.let { homeEvidenceCount(safetyComplete, it[ru.dikora.app.data.safety.SafetyDeadlineStatus.APPROACHING] ?: 0) }
    val missingReturnTimes = safetyDeadlines?.let { homeEvidenceCount(safetyComplete, it[ru.dikora.app.data.safety.SafetyDeadlineStatus.NOT_SET] ?: 0) }
    val openOuting = if (workspaceHealth.canUse(WorkspaceModule.JOURNAL)) confirmedOutings.singleOrNull { it.status == OutingStatus.ACTIVE || it.status == OutingStatus.PAUSED } else null
    val upcomingPlan = plans.asSequence().takeIf { workspaceHealth.canUse(WorkspaceModule.PLANNER) }
        ?.filter { it.startsAt >= now && it.status in setOf(PlannerStatus.DRAFT, PlannerStatus.PLANNED, PlannerStatus.PREPARING) }
        ?.minWithOrNull(compareBy<PlannerPlan> { it.startsAt }.thenBy { it.id })
    val placeById = remember(places) { places.associateBy(PlaceEntry::id) }
    val links = (visitsResult as? PlaceVisitLoadResult.Success)?.links.orEmpty()
    val sortedOutings = remember(confirmedOutings) { confirmedOutings.sortedByDescending(OutingEntity::startedAt) }
    val recentlyUsedIds = remember(sortedOutings, visitsResult, links, placeById, placeVisitStore) { if (visitsResult is PlaceVisitLoadResult.Success) {
        val linksByOuting = links.groupBy { it.outingId }
        sortedOutings.asSequence().mapNotNull { outing ->
            placeVisitStore.effectivePlaceId(linksByOuting[outing.id].orEmpty(), outing.id, outing.updatedAt)
        }.distinct().filter { it in placeById }.take(3).toList()
    } else emptyList() }
    val favoritePlaces = remember(places) { places.filter(PlaceEntry::isFavorite).sortedByDescending(PlaceEntry::createdAt).take(3) }
    val recentOutings = remember(sortedOutings) { sortedOutings.take(3) }
    val completedCount = remember(confirmedOutings) { confirmedOutings.count { it.status == OutingStatus.COMPLETED } }
    val activeSafetyPlan = safetyReview.records
        .filter { it.status == SafetyPlanStatus.ACTIVE }
        .minByOrNull { it.returnAt ?: Long.MAX_VALUE }
    val knowledgeMaterialCount = (knowledgeResult as? KnowledgeLoadResult.Success)?.entries
        ?.let { ru.dikora.app.data.knowledge.knowledgeBrowseScope(it).size }
        ?.let { homeEvidenceCount(!knowledgeIssues, it) }
    val safetyChecklistPending = (safetyResult as? SafetyLoadResult.Success)?.snapshot?.checklists
        ?.sumOf { group -> group.items.count { !it.checked } }
    val communityDrafts = communityReview.records
        .filter { it.status != CommunityDraftStatus.PUBLISHED }
        .sortedByDescending { it.updatedAt }
    val homeInsight = intelligenceAnswers.firstOrNull { it.insightKey != "intelligence:coverage" }
    val activeOutingIds = remember(confirmedOutings) { confirmedOutings.filter { it.status == OutingStatus.ACTIVE || it.status == OutingStatus.PAUSED }.map { it.id } }
    val fieldPlanId = homeFieldPlanTarget(workspaceHealth.canUse(WorkspaceModule.JOURNAL, WorkspaceModule.PLANNER), activeOutingIds,
        upcomingPlan?.id, plans.filter { openOuting != null && openOuting.id in it.linkedOutingIds && it.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) }.map { it.id })
    val homePriorities = prioritizeHome(HomeContext(workspaceHealth, overdueCount, activeOutingIds,
        incompletePreparationPlans.map { it.id }, todayPlans.map { it.id }, upcomingPlan?.id,
        approachingReturns = approachingReturns, missingReturnTimes = missingReturnTimes))
    val urgentHomePriorities = homePriorities.filter { it.action.requiresAttention() }
    val outingMode = homeOutingMode(workspaceHealth.state(WorkspaceModule.JOURNAL), activeOutingIds)
    val fieldOutingId = openOuting?.id.takeIf { outingMode == HomeOutingMode.RESUME }


    val drawer = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    var overviewOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var routeMode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Boolean?>(null) }
    var toolsExpanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val homeScrollState = rememberLazyListState()
    val overviewScrollState = rememberLazyListState()
    routeMode?.let { create -> RouteStudioDialog(places, startNew = create) { routeMode = null } }
    androidx.activity.compose.BackHandler(enabled = overviewOpen) { overviewOpen = false }
    LaunchedEffect(overviewOpen) {
        if (overviewOpen) overviewScrollState.scrollToItem(0)
    }
    val overviewItems: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { overviewOpen = false },
                        modifier = Modifier.size(DikoraTokens.touchTarget)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = MaterialTheme.colorScheme.primary)
                    }
                    Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Уведомления и обзор", modifier = Modifier.weight(1f).padding(start = 6.dp),
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { overviewOpen = false; onNavigate(AppTab.PROFILE) }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Настройки")
                    }
                }
                Text("Локальная сводка · не журнал доставки уведомлений", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                SectionHeader(title = "Ближайшие поездки", actionText = "Все",
                    onActionClick = { overviewOpen = false; onOpenPlannerSection(PlannerWorkspaceSection.ALL) })
                Spacer(Modifier.height(6.dp))
                if (upcomingPlan != null) {
                    Card(onClick = { overviewOpen = false; onOpenPlan(upcomingPlan.id) }, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = DikoraPalette.ForestGreen)) {
                        Box(Modifier.fillMaxWidth().heightIn(min = 142.dp), contentAlignment = Alignment.BottomStart) {
                            DikoraAssetImage("images/planner_hero.jpg", null, Modifier.matchParentSize(), maxEdge = 640)
                            Box(Modifier.matchParentSize().background(Brush.verticalGradient(DikoraTokens.heroScrimColors)))
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(color = DikoraPalette.ForestGreen, shape = RoundedCornerShape(7.dp)) {
                                    Text(formatHomeDateRange(upcomingPlan.startsAt, upcomingPlan.startsAt + upcomingPlan.durationMinutes * 60_000L),
                                        Modifier.padding(horizontal = 8.dp, vertical = 5.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(Modifier.height(24.dp))
                                Text(upcomingPlan.title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text("Открыть план", color = Color.White, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                else HomeReferenceMini("Нет подтверждённого ближайшего плана", "Открыть планировщик", Icons.Rounded.CalendarMonth,
                    { overviewOpen = false; onOpenPlannerSection(PlannerWorkspaceSection.ALL) }, Modifier.fillMaxWidth())
            }
            item {
                SectionHeader(title = "Подготовка и контроль")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HomeReferenceMini("Проверить снаряжение", if (incompletePreparationPlans.isEmpty()) "Открыть подготовку" else "Планов с незавершённой подготовкой: ${incompletePreparationPlans.size}",
                        Icons.Rounded.Backpack, { overviewOpen = false; onOpenGear() }, Modifier.fillMaxWidth())
                    HomeReferenceMini("Офлайн-карты", "Проверить локальные ресурсы", Icons.Rounded.Download,
                        { overviewOpen = false; onOpenOfflineCenter() }, Modifier.fillMaxWidth())
                    HomeReferenceMini("Проверить прогноз погоды", "Сверить сохранённые данные", Icons.Rounded.Cloud,
                        { overviewOpen = false; onOpenWeather() }, Modifier.fillMaxWidth())
                    HomeReferenceMini("Контроль возвращения",
                        if (overdueCount == null) "Данные неполные или недоступны" else "${if (safetyComplete) "Наступило" else "Подтверждённый минимум"}: $overdueCount · приближается: ${approachingReturns?.toString() ?: "—"}",
                        Icons.Rounded.Security, { overviewOpen = false; onOpenSafety() }, Modifier.fillMaxWidth())
                }
            }
            item {
                SectionHeader(title = "Сохранённые места", actionText = "На карте",
                    onActionClick = { overviewOpen = false; onNavigate(AppTab.PLACES) })
                val preview = places.groupBy { it.id }.values.mapNotNull { it.singleOrNull() }
                    .filter { it.id.isNotBlank() && it.name.isNotBlank() }
                    .sortedWith(compareByDescending<PlaceEntry> { it.isFavorite }.thenByDescending { it.createdAt }).take(3)
                when {
                    placesResult !is PlaceLoadResult.Success -> DikoraStateView(
                        DikoraStateKind.LOADING, "Данные мест ещё не подтверждены",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    preview.isEmpty() -> DikoraStateView(
                        DikoraStateKind.EMPTY, "Нет сохранённых мест",
                        detail = "Сохранённые точки появятся здесь после первого посещения",
                        icon = Icons.Rounded.Place,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    else -> androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val columns = dikoraTileColumns(maxWidth.value, androidx.compose.ui.platform.LocalDensity.current.fontScale, 3, 102f, 8f)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            preview.chunked(columns).forEach { group ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    group.forEach { place -> HomeReferencePlace(place, placeRepository,
                                        { overviewOpen = false; onOpenPlace(place.id) }, Modifier.weight(1f)) }
                                    repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
            item {
                HomeReferenceMini("Офлайн-режим", "Доступно модулей: ${workspaceHealth.readyCount} из ${WorkspaceModule.entries.size}. Проверить карты и ресурсы",
                    Icons.Rounded.CloudOff, { overviewOpen = false; onOpenOfflineCenter() }, Modifier.fillMaxWidth())
            }
    }
    androidx.activity.compose.BackHandler(enabled = drawer.isOpen) {
        drawerScope.launch { drawer.close() }
    }
    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = drawer.isOpen,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.background, modifier = Modifier.widthIn(max = 320.dp).testTag("home-drawer")) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Меню", modifier = Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { drawerScope.launch { drawer.close() } },
                            modifier = Modifier.size(DikoraTokens.touchTarget)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Закрыть меню")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    HomeDrawerCatalogEntry(onClick = { drawerScope.launch { drawer.close(); onOpenCatalog() } })
                    HomeDrawerAssistantEntry(onClick = { drawerScope.launch { drawer.close(); onOpenAi() } })
                    // ЭТАП006 §4: grouped drawer — navigation / tools / system scannable sections.
                    val navigationDestinations = listOf(
                        HomeDrawerDestination("home", "Главная", Icons.Rounded.Explore, { onNavigate(AppTab.HOME) },
                            originalAsset = R.drawable.dv_trail3d_home),
                        HomeDrawerDestination("map", "Карта и места", Icons.Rounded.Map, { onNavigate(AppTab.PLACES) }),
                        HomeDrawerDestination("knowledge", "Знания", Icons.AutoMirrored.Rounded.MenuBook, onOpenKnowledge,
                            originalAsset = R.drawable.dv_trail3d_knowledge),
                        HomeDrawerDestination("plan", "План", Icons.Rounded.CalendarMonth, { onOpenPlannerSection(PlannerWorkspaceSection.ALL) },
                            iconKey = DalveterIconKey.CALENDAR),
                        HomeDrawerDestination("diary", "Дневник", Icons.Rounded.EditNote, { onNavigate(AppTab.DIARY) },
                            iconKey = DalveterIconKey.NOTES)
                    )
                    val toolDestinations = listOf(
                        HomeDrawerDestination("gear", "Снаряжение", Icons.Rounded.Backpack, onOpenGear,
                            originalAsset = R.drawable.dv_trail3d_gear),
                        HomeDrawerDestination("routes", "Маршруты", Icons.Rounded.Map, { routeMode = false }),
                        HomeDrawerDestination("season", "Сезоны", Icons.Rounded.Terrain, { onOpenSearch("сезон") }),
                        HomeDrawerDestination("offline", "Офлайн-центр", Icons.Rounded.Download, onOpenOfflineCenter)
                    )
                    val systemDestinations = listOf(
                        HomeDrawerDestination("overview", "Уведомления и обзор", Icons.Rounded.Notifications, { overviewOpen = true }),
                        HomeDrawerDestination("settings", "Настройки", Icons.Rounded.Settings, { onNavigate(AppTab.PROFILE) },
                            iconKey = DalveterIconKey.SETTINGS)
                    )
                    val drawerGroups = listOf(
                        Pair("Навигация", navigationDestinations),
                        Pair("Инструменты", toolDestinations),
                        Pair("Системное", systemDestinations)
                    )
                    drawerGroups.forEach { (groupTitle, destinations) ->
                        Text(
                            groupTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 2.dp)
                        )
                        destinations.forEach { destination ->
                            NavigationDrawerItem(
                                label = { Text(destination.label) }, selected = false,
                                modifier = Modifier.testTag("home-drawer-destination-${destination.id}"),
                                icon = {
                                    val glyphModifier = Modifier.testTag("home-drawer-icon-${destination.id}")
                                    when {
                                        destination.originalAsset != null -> TrailShortcutIcon(
                                            destination.originalAsset, glyphModifier.size(30.dp))
                                        destination.iconKey != null -> DalveterStyledIcon(
                                            key = destination.iconKey, contentDescription = null,
                                            modifier = glyphModifier.size(24.dp))
                                        else -> Icon(destination.glyph, contentDescription = null,
                                            modifier = glyphModifier.size(24.dp))
                                    }
                                },
                                onClick = { drawerScope.launch { drawer.close(); destination.open() } }
                            )
                        }
                    }
                }
            }
        }
    ) {
    val swissHome = ru.dikora.app.ui.theme.LocalDalveterVisualGrammar.current == ru.dikora.app.ui.theme.DalveterVisualGrammar.SWISS
    val referenceConfig=androidx.compose.ui.platform.LocalConfiguration.current
    val referenceFont=androidx.compose.ui.platform.LocalDensity.current.fontScale
    val referenceAppearance=LocalDalveterAppearanceSettings.current
    val referenceWeather=weatherResult as? WeatherLoadResult.Success
    val referencePreview=remember(referenceWeather,now){referenceWeather?.let{ru.dikora.app.data.weather.selectHomeWeatherPreview(it,now)}}
    val createOutingDescription = "Подготовка, планирование и запись"
    val exactReference=swissHome && referenceAppearance.basePalette==ru.dikora.app.data.appearance.AppearanceBasePalette.SWISS &&
        referenceConfig.screenWidthDp>=390 && referenceConfig.screenHeightDp>=800 && referenceFont>0f && referenceFont<=1.05f &&
        outingMode==HomeOutingMode.CREATE && !journalUnavailable && urgentHomePriorities.isEmpty() &&
        referenceWeather!=null && !weatherIssues && referencePreview?.forecast==null && referencePreview?.observation==null &&
        referencePreview?.gap!=WeatherPreviewGap.INVALID_CACHE && referencePreview?.gap!=WeatherPreviewGap.STALE &&
        referencePreview?.gap!=WeatherPreviewGap.NO_TEMPERATURE
    val exactShortcuts: @Composable () -> Unit = {
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                    val minimumShortcutCell = if (swissHome && fontScale >= 1.2f) 100f else 92f
                    val horizontal = dikoraTileColumns(maxWidth.value, fontScale, 3, minimumShortcutCell, 4f) == 3 && fontScale < 1.3f
                    val plan: () -> Unit = { onOpenPlannerSection(PlannerWorkspaceSection.ALL) }
                    val diary: () -> Unit = { onNavigate(AppTab.DIARY) }
                    if (horizontal) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            HomeDashboardShortcut("План", "plan", R.drawable.dv_rework_checklist, plan, Modifier.weight(1f), stacked = false, iconKey = DalveterIconKey.CALENDAR)
                            HomeDashboardShortcut("Снаряжение", "gear", R.drawable.dv_rework_backpack, onOpenGear, Modifier.weight(1f), stacked = false, iconKey = DalveterIconKey.NAV_OUTING)
                            HomeDashboardShortcut("Дневник", "diary", R.drawable.dv_rework_book, diary, Modifier.weight(1f), stacked = false, iconKey = DalveterIconKey.BOOK)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HomeDashboardShortcut("План", "plan", R.drawable.dv_rework_checklist, plan, Modifier.fillMaxWidth(), stacked = true, iconKey = DalveterIconKey.CALENDAR)
                            HomeDashboardShortcut("Снаряжение", "gear", R.drawable.dv_rework_backpack, onOpenGear, Modifier.fillMaxWidth(), stacked = true, iconKey = DalveterIconKey.NAV_OUTING)
                            HomeDashboardShortcut("Дневник", "diary", R.drawable.dv_rework_book, diary, Modifier.fillMaxWidth(), stacked = true, iconKey = DalveterIconKey.BOOK)
                        }
                    }
                }
    }
    Box(Modifier.fillMaxSize()) {
        if (!overviewOpen && !swissHome) HomeV2Wallpaper(Modifier.matchParentSize())
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag(
            if (overviewOpen) "home-detailed-overview" else "home-journal-${outingMode.name}"
        ),
        state = if (overviewOpen) overviewScrollState else homeScrollState,
        contentPadding = if (overviewOpen) {
            androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp)
        } else if (swissHome) {
            androidx.compose.foundation.layout.PaddingValues(bottom = 14.dp)
        } else {
            // At 390dp the three cards have a 354dp width, with equal 18dp gutters.
            androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 18.dp, bottom = 14.dp)
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (overviewOpen) 10.dp else if (swissHome) 0.dp else 12.dp)
    ) {
        if (!overviewOpen) {
        item(key = "home-header") {
            if (swissHome) {
                androidx.compose.runtime.CompositionLocalProvider(LocalHomeSwissExactReference provides exactReference) {
                    SwissHomeMasthead(onOpenMenu = { drawerScope.launch { drawer.open() } },onOpenOverview = { overviewOpen = true })
                }
            } else {
            val colors = MaterialTheme.colorScheme
            val appearance = LocalDalveterAppearanceSettings.current
            val finish = when (appearance.glassMode) {
                ru.dikora.app.data.appearance.AppearanceGlassMode.OFF -> ru.dikora.app.ui.theme.DalveterGlassFinish.OFF
                ru.dikora.app.data.appearance.AppearanceGlassMode.FROST -> ru.dikora.app.ui.theme.DalveterGlassFinish.FROST
                ru.dikora.app.data.appearance.AppearanceGlassMode.CLEAR -> ru.dikora.app.ui.theme.DalveterGlassFinish.CLEAR
            }
            val headerAction: @Composable (androidx.compose.ui.graphics.vector.ImageVector, String, String, () -> Unit) -> Unit =
                { icon, description, key, action ->
                    // Keep the 48dp IconButton as the sole touch target and ripple owner.
                    // The smaller decorative circle leaves room for the badge shadow.
                    IconButton(onClick = action, modifier = Modifier.size(48.dp).testTag("home-header-$key")) {
                        val chromeModifier = Modifier.size(44.dp).testTag("home-header-glass-$key")
                        val chromeShape = RoundedCornerShape(16.dp)
                        if (appearance.glassMode == AppearanceGlassMode.OFF || appearance.glassIntensity == 0) {
                            Surface(modifier = chromeModifier, shape = chromeShape, color = colors.surface,
                                contentColor = colors.onSurface, shadowElevation = 2.dp) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(icon, contentDescription = description, modifier = Modifier.size(24.dp))
                                }
                            }
                        } else {
                            ru.dikora.app.ui.theme.DalveterGlassChrome(
                                modifier = chromeModifier, shape = chromeShape,
                                containerColor = colors.surface, contentColor = colors.onSurface,
                                outlineColor = colors.outlineVariant, effectsEnabled = true,
                                depth = ru.dikora.app.ui.theme.DalveterGlassDepth.BADGE,
                                backdropColor = colors.background, glassMode = finish,
                                intensity = appearance.glassIntensity,
                            ) {
                                Icon(icon, contentDescription = description,
                                    modifier = Modifier.align(Alignment.Center).size(24.dp),
                                    tint = androidx.compose.material3.LocalContentColor.current)
                            }
                        }
                    }
                }
            // The actual header backdrop is explicit, opaque and theme-matched;
            // the dock/other screens do not inherit this local chrome treatment.
            Row(Modifier.fillMaxWidth().background(colors.background).testTag("home-header-chrome"),
                verticalAlignment = Alignment.CenterVertically) {
                headerAction(Icons.Rounded.Menu, "Открыть меню", "menu") {
                    drawerScope.launch { drawer.open() }
                }
                Text("DALVETER", modifier = Modifier.weight(1f).testTag("home-header-title"),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, lineHeight = 24.sp), fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp, textAlign = TextAlign.Center)
                headerAction(Icons.Rounded.Notifications, "Уведомления и обзор", "overview") {
                    overviewOpen = true
                }
            }
            }
        }
        item(key = "home-dashboard-weather") {
            val weather = weatherResult as? WeatherLoadResult.Success
            val preview = remember(weather, now) {
                weather?.let { ru.dikora.app.data.weather.selectHomeWeatherPreview(it, now) }
            }
            val forecast = preview?.forecast
            val observation = preview?.observation
            val temperature = preview?.forecastPoint?.temperatureC ?: observation?.temperatureC
            val wind = (preview?.forecastPoint?.windSpeedMps ?: observation?.windSpeedMps)
                ?.takeIf { it.isFinite() && it in 0.0..150.0 }
            val detail = when {
                forecast != null -> "Сохранённый прогноз ${if (preview?.isUpcoming == true) "на" else "за"} ${formatHomeDate(preview?.forecastPoint?.time ?: forecast.fetchedAt)} · ${preview?.locationName.orEmpty()}"
                observation != null -> "Наблюдение · ${formatHomeObservationDate(observation.observedAt)} · ${observation.locationName.ifBlank { "Место не указано" }}"
                weatherResult == null -> "Загружаем локальные данные"
                weatherResult is WeatherLoadResult.Failure -> "Локальные данные недоступны"
                weatherIssues || preview?.gap == WeatherPreviewGap.INVALID_CACHE -> "Проверьте сохранённые данные"
                preview?.gap == WeatherPreviewGap.STALE -> "Сохранённый прогноз устарел"
                preview?.gap == WeatherPreviewGap.NO_TEMPERATURE -> "Нет подходящих данных о температуре"
                else -> "Нет сохранённых данных"
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalHomeSwissExactReference provides exactReference) {
            HomeDashboardBlock(
                tag = "weather",
                title = "Погода",
                iconKey = DalveterIconKey.WEATHER,
                actionLabel = "Подробнее о погоде",
                onAction = onOpenWeather,
                subtitle = if (temperature != null) "${formatHomeNumber(temperature)} °C" else detail,
            ) {
                HomeDashboardInfoPanel(DalveterIconKey.WEATHER) {
                    if (temperature != null) {
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        wind?.let {
                            Text("Ветер: ${formatHomeNumber(it)} м/с", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (weatherIssues) Text("Часть сохранённых данных требует проверки",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    } else {
                        Text("Прогноз и журнал наблюдений", style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            }
        }
        item(key = "home-dashboard-outing") {
            val active = openOuting.takeIf { outingMode == HomeOutingMode.RESUME }
            val description = when (outingMode) {
                HomeOutingMode.LOADING -> "Проверяем локальный дневник"
                HomeOutingMode.REVIEW -> if (activeOutingIds.size > 1) "Несколько незавершённых выездов. Проверьте дневник."
                    else "Состояние дневника не подтверждено"
                HomeOutingMode.RESUME -> active?.let {
                    "${if (it.status == OutingStatus.PAUSED) "На паузе" else "Активный выезд"} · ${it.title}"
                } ?: "Проверьте текущий выезд в дневнике"
                HomeOutingMode.CREATE -> createOutingDescription
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalHomeSwissExactReference provides exactReference) {
            HomeDashboardBlock(
                tag = "outing",
                title = "Выезд",
                iconKey = DalveterIconKey.NAV_OUTING,
                actionLabel = when (outingMode) {
                    HomeOutingMode.LOADING -> "Загрузка"
                    HomeOutingMode.REVIEW -> "Открыть дневник"
                    HomeOutingMode.RESUME -> "Продолжить выезд"
                    HomeOutingMode.CREATE -> "Начать выезд"
                },
                primary = true,
                actionEnabled = outingMode != HomeOutingMode.LOADING,
                onAction = {
                    when (outingMode) {
                        HomeOutingMode.LOADING -> Unit
                        HomeOutingMode.REVIEW -> onNavigate(AppTab.DIARY)
                        HomeOutingMode.RESUME -> if (active != null) {
                            if (fieldPlanId != null) onOpenFieldMode(fieldPlanId, active.id)
                            else onOpenOuting(active.id)
                        } else onNavigate(AppTab.DIARY)
                        HomeOutingMode.CREATE -> onCreateOuting()
                    }
                },
                subtitle = description,
            ) {
                // Never hide the verified urgent safety warning behind the detail feed.
                val safetyReasons = urgentHomePriorities.mapNotNull { priority ->
                    when (priority.action) {
                        HomeAction.CHECK_RETURN -> "Контрольное время наступило: ${priority.count}"
                        HomeAction.CHECK_RETURN_APPROACHING -> "Приближается контрольное время: ${priority.count}"
                        HomeAction.CHECK_RETURN_TIME_MISSING -> "Нет контрольного времени: ${priority.count}"
                        HomeAction.CHECK_SAFETY_SOURCE -> "Данные безопасности требуют проверки"
                        else -> null
                    }
                }
                if (safetyReasons.isNotEmpty()) {
                    Surface(
                        onClick = onOpenSafety,
                        modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget).testTag("home-outing-safety"),
                        shape = DikoraTokens.controlRadius,
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(22.dp))
                            Text(safetyReasons.joinToString(" · "), modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (journalUnavailable) {
                    TextButton(onClick = { journalRetry++ }, modifier = Modifier.fillMaxWidth()
                        .heightIn(min = DikoraTokens.touchTarget).testTag("home-outing-retry")) {
                        Text("Повторить загрузку дневника")
                    }
                }
                if(!exactReference) exactShortcuts()
            }
            }
        }
        item(key = "home-dashboard-community") {
            val detail = when {
                communityResult == null -> "Загружаем локальные материалы"
                communityResult is CommunityLoadResult.Failure -> "Локальные данные недоступны"
                communityReview.hasIssues -> "Локальные материалы требуют проверки"
                communityDrafts.isEmpty() -> "Нет локальных черновиков"
                else -> "Черновики и подготовленные материалы: ${communityDrafts.size}"
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalHomeSwissExactReference provides exactReference) {
            HomeDashboardBlock(
                tag = "community",
                title = "Сообщество",
                iconKey = DalveterIconKey.PROFILE,
                actionLabel = "Открыть сообщество",
                onAction = onOpenCommunity,
                subtitle = "Мои материалы",
            ) {
                HomeDashboardInfoPanel {
                    Text(detail, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Сетевые функции пока не подключены", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            }
        }
        if(exactReference) item(key="home-secondary-outing-shortcuts") {
            Column(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=10.dp).testTag("home-secondary-outing"),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(createOutingDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                exactShortcuts()
            }
        }
        } else {
        // The three-card dashboard is deliberately brief. Keep the previous
        // operational content accessible in the existing overview, not deleted.
        overviewItems.invoke(this)
        item(key = "home-status") {
            val context = LocalContext.current
            val geoStatus = remember(context) { resolveHomeGeoStatus(context) }
            val dataIssues = (outingReview.conflictCount + outingReview.blankCount) +
                (planReview.conflictCount + planReview.blankCount) +
                (if (gearIssues) 1 else 0)
            HomeStatusRow(
                geoStatus = geoStatus,
                dataStatus = homeDataStatusText(dataIssues),
                modifier = Modifier.fillMaxWidth().testTag("home-status"),
            )
        }

        if (urgentHomePriorities.isNotEmpty()) {
            item(key = "home-attention") {
                val safetyAttention = urgentHomePriorities.any { it.action in setOf(HomeAction.CHECK_RETURN,
                    HomeAction.CHECK_RETURN_APPROACHING, HomeAction.CHECK_RETURN_TIME_MISSING, HomeAction.CHECK_SAFETY_SOURCE) }
                val journalAttention = urgentHomePriorities.any { it.action == HomeAction.CHECK_JOURNAL_SOURCE || it.action == HomeAction.RESOLVE_ACTIVE_OUTINGS }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DikoraStatusPanel("Требует внимания", "Проверь важные рекомендации перед выездом.", DikoraStatusTone.ATTENTION)
                    if (safetyAttention) HomeReferenceMini("Контроль возвращения", "Сроки и данные безопасности", Icons.Rounded.Security, onOpenSafety, Modifier.fillMaxWidth())
                    if (journalAttention) HomeReferenceMini("Проверить дневник", "Активные выезды и состояние записей", Icons.Rounded.EditNote, { onNavigate(AppTab.DIARY) }, Modifier.fillMaxWidth())
                }
            }
        }
        item(key = "home-primary") {
            SectionHeader(title = "Куда сегодня?")
            Spacer(Modifier.height(6.dp))
            val weather = weatherResult as? WeatherLoadResult.Success
            val preview = remember(weather, now) {
                weather?.let { ru.dikora.app.data.weather.selectHomeWeatherPreview(it, now) }
            }
            val forecast = preview?.forecast
            val observation = preview?.observation
            val temperature = preview?.forecastPoint?.temperatureC ?: observation?.temperatureC
            val weatherDetail = when {
                forecast != null -> "${if (preview?.isUpcoming == true) "Прогноз на" else "Прогноз за"} ${formatHomeDate(preview?.forecastPoint?.time ?: forecast.fetchedAt)} · ${preview?.locationName.orEmpty()}"
                observation != null -> "Запись · ${formatHomeObservationDate(observation.observedAt)} · ${observation.locationName.ifBlank { "Место не указано" }}"
                weatherResult == null -> "Загрузка данных"
                weatherResult is WeatherLoadResult.Failure -> "Данные недоступны"
                weatherIssues || preview?.gap == WeatherPreviewGap.INVALID_CACHE -> "Проверьте сохранённые данные"
                preview?.gap == WeatherPreviewGap.STALE -> "Прогноз устарел"
                preview?.gap == WeatherPreviewGap.NO_TEMPERATURE -> "Нет подходящих данных о температуре"
                else -> "Нет сохранённых данных"
            }
            val weatherSummary = if (temperature == null) weatherDetail
                else "${formatHomeNumber(temperature)} °C · $weatherDetail"
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HomeShortcut("Карта", "Маршруты и места", R.drawable.dv_trail3d_map,
                    { onNavigate(AppTab.PLACES) }, Modifier.testTag("home-primary-map").dikoraEntrance(0), emphasized = true)
                HomeShortcut("Погода", weatherSummary, R.drawable.dv_trail3d_weather,
                    onOpenWeather, Modifier.testTag("home-primary-weather").dikoraEntrance(1))
                HomeShortcut("Полевой режим", "Инструменты выезда", R.drawable.dv_trail3d_field,
                    { onOpenFieldMode(fieldPlanId.takeIf { outingMode == HomeOutingMode.RESUME || outingMode == HomeOutingMode.CREATE }, fieldOutingId) },
                    Modifier.testTag("home-primary-field").dikoraEntrance(2))
                HomeShortcut("Офлайн-карты", "Проверить карты и данные", R.drawable.dv_tabler_download,
                    onOpenOfflineCenter, Modifier.testTag("home-primary-offline").dikoraEntrance(3))
            }
        }
        item(key = "home-search") {
            HomeShortcut("Поиск по приложению", "Места, знания, планы и записи", R.drawable.dv_tabler_search,
                { onOpenSearch("") }, Modifier.testTag("home-search"))
        }
        item(key = "home-tools-toggle") {
            TextButton(onClick = { toolsExpanded = !toolsExpanded },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("home-all-tools")) {
                Text(if (toolsExpanded) "Свернуть инструменты" else "Все инструменты")
            }
        }
        if (toolsExpanded) item(key = "home-quick-actions") {
            // Design Lab 4/5 §3.4 — system Quick Actions: every entry maps to a
            // real working feature; GPS track / compass live in Field Mode and
            // are not duplicated here (no dead buttons).
            val quickActions = listOf(
                DikoraQuickAction("route", "Создать маршрут", R.drawable.dv_tabler_route) { routeMode = true },
                DikoraQuickAction("place", "Отметить место", R.drawable.dv_tabler_map_pin) { onCreatePlace() },
                DikoraQuickAction(
                    "journal",
                    if (outingMode == HomeOutingMode.CREATE) "Создать выезд" else "Открыть дневник",
                    R.drawable.dv_tabler_notebook,
                ) { if (outingMode == HomeOutingMode.CREATE) onCreateOuting() else onNavigate(AppTab.DIARY) },
                DikoraQuickAction("plan", "Создать план", R.drawable.dv_tabler_calendar) { onCreatePlan() },
                DikoraQuickAction("gear", "Снаряжение", R.drawable.dv_outdoor_gear_backpack) { onOpenGear() },
                DikoraQuickAction("safety", "Безопасность", R.drawable.dv_tabler_shield_check) { onOpenSafety() },
                DikoraQuickAction("ai", "ИИ-помощник", R.drawable.dv_tabler_book) { onOpenAi() },
            )
            DikoraQuickActionsRow(quickActions, testTagPrefix = "home-quick")
        }
        if (journalUnavailable) {
            item(key = "journal-retry") {
                HomeReferenceMini("Не удалось прочитать дневник", "Повторить загрузку",
                    Icons.Rounded.EditNote, { journalRetry++ }, Modifier.fillMaxWidth(),
                    R.drawable.dv_tabler_notebook)
            }
        }
        item(key = "home-personal-overview") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(title = "Мой обзор", actionText = "Подробнее",
                    onActionClick = { drawerScope.launch { overviewScrollState.scrollToItem(0) } })
                val (outingTitle, outingDetail) = when (outingMode) {
                    HomeOutingMode.LOADING -> "Проверяем выезды" to "Ожидаем чтения локального дневника"
                    HomeOutingMode.REVIEW -> "Проверить дневник" to "Состояние выездов требует проверки"
                    HomeOutingMode.RESUME -> "Текущий выезд" to (openOuting?.title ?: "Открыть дневник")
                    HomeOutingMode.CREATE -> "Нет незавершённых выездов" to "Создать новый выезд"
                }
                HomeReferenceMini(outingTitle, outingDetail, Icons.Rounded.EditNote,
                    {
                        when (outingMode) {
                            HomeOutingMode.CREATE -> onCreateOuting()
                            HomeOutingMode.RESUME -> {
                                val id = openOuting?.id
                                if (id != null) onOpenOuting(id) else onNavigate(AppTab.DIARY)
                            }
                            else -> onNavigate(AppTab.DIARY)
                        }
                    },
                    Modifier.fillMaxWidth(), R.drawable.dv_tabler_notebook)
                val plan = upcomingPlan
                HomeReferenceMini(
                    if (plan != null) "Ближайший план" else "Планы выездов",
                    if (plan != null) "${plan.title} · ${formatHomeDate(plan.startsAt)}" else
                        if (workspaceHealth.canUse(WorkspaceModule.PLANNER)) "Нет подтверждённого ближайшего плана" else "Данные планов не подтверждены",
                    Icons.Rounded.CalendarMonth,
                    { if (plan != null) onOpenPlan(plan.id) else onOpenPlannerSection(PlannerWorkspaceSection.ALL) },
                    Modifier.fillMaxWidth(), R.drawable.dv_tabler_calendar)
            }
        }
        item(key = "home-modules") {
            val modules = listOf(
                HomeModule("Карта", "Места и маршруты", Icons.Rounded.Map, { onNavigate(AppTab.PLACES) }, "images/map_landscape.jpg"),
                HomeModule("Знания", "Природа России", Icons.AutoMirrored.Rounded.MenuBook, onOpenKnowledge, "images/knowledge_hero.jpg"),
                HomeModule("Снаряжение", "Инвентарь и комплекты", Icons.Rounded.Backpack, onOpenGear, "images/gear_hero.jpg"),
                HomeModule("Планировщик", "Планы выездов", Icons.Rounded.CalendarMonth, { onOpenPlannerSection(PlannerWorkspaceSection.ALL) }, "images/planner_hero.jpg")
            )
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                val columns = dikoraTileColumns(maxWidth.value, fontScale, 2, 145f, 8f)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    modules.chunked(columns).forEach { group ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.forEach { module ->
                                HomeFeatureTile(module.title, module.subtitle, module.icon, module.onClick, Modifier.weight(1f), module.asset)
                            }
                            repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    HomeFeatureTile("Дневник", "Твои выезды и находки", Icons.Rounded.EditNote,
                        { onNavigate(AppTab.DIARY) }, Modifier.fillMaxWidth(), "images/fishing_hero.jpg")

                }
            }
        }
        item(key = "reference-recommendations") {
            var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(title = "Умные рекомендации", actionText = if (expanded) "Свернуть" else "Смотреть все",
                    onActionClick = { expanded = !expanded })
                val urgent = urgentHomePriorities
                val visible = visibleHomePriorities(homePriorities, expanded)
                if (visible.isEmpty()) HomeReferenceRecommendation("Подготовка выезда", "Открыть планировщик", "images/planner_hero.jpg") {
                    onOpenPlannerSection(PlannerWorkspaceSection.ALL)
                }
                visible.forEach { priority ->
                    val (title, detail, action) = when (priority.action) {
                        HomeAction.CHECK_RETURN -> Triple("Проверь возвращение", "Контрольное время наступило: ${priority.count}", onOpenSafety)
                        HomeAction.CHECK_RETURN_APPROACHING -> Triple("Приближается контрольное время", "Планов: ${priority.count}", onOpenSafety)
                        HomeAction.CHECK_RETURN_TIME_MISSING -> Triple("Укажи контрольное время", "Планов без срока: ${priority.count}", onOpenSafety)
                        HomeAction.CHECK_SAFETY_SOURCE -> Triple("Проверь данные безопасности", "Сроки не подтверждены", onOpenSafety)
                        HomeAction.CHECK_JOURNAL_SOURCE -> Triple("Дневник недоступен", "Проверь локальные записи", { onNavigate(AppTab.DIARY) })
                        HomeAction.RESOLVE_ACTIVE_OUTINGS -> Triple("Несколько активных выездов", "Проверь дневник: ${priority.count}", { onNavigate(AppTab.DIARY) })
                        HomeAction.RESUME_OUTING -> Triple("Продолжить выезд", openOuting?.title.orEmpty(), { priority.targetId?.let(onOpenOuting); Unit })
                        HomeAction.PREPARE_TRIP -> Triple("Завершить подготовку", "Планов: ${priority.count}", { priority.targetId?.let(onOpenPlan); Unit })
                        HomeAction.OPEN_TODAY_PLAN, HomeAction.OPEN_NEXT_PLAN -> Triple(
                            if (priority.action == HomeAction.OPEN_TODAY_PLAN) "План на сегодня" else "Следующий выезд",
                            plans.firstOrNull { it.id == priority.targetId }?.title.orEmpty(), { priority.targetId?.let(onOpenPlan); Unit })
                        HomeAction.CREATE_PLAN -> Triple("Запланировать выезд", "Маршрут и подготовка", onCreatePlan)
                    }
                    HomeReferenceRecommendation(title, detail,
                        if (priority in urgent) "images/safety_hero.jpg" else "images/planner_hero.jpg",
                        urgent = priority in urgent, onClick = action)
                }
                if (expanded || workspaceHealth.attentionModules.isNotEmpty()) {
                    val attention = workspaceHealth.attentionModules.size
                    DikoraStatusPanel(title = if (attention > 0) "Данные требуют внимания" else "Локальные данные",
                        subtitle = "Доступно: ${workspaceHealth.readyCount} из ${WorkspaceModule.entries.size} · Загружается: ${workspaceHealth.loadingCount} · Требует внимания: $attention",
                        tone = if (attention > 0) DikoraStatusTone.ATTENTION else DikoraStatusTone.NEUTRAL)
                    if (attention > 0) FeatureRow("Проверить локальные данные", "Состояние источников", Icons.Rounded.Security) { onNavigate(AppTab.PROFILE) }
                }
            }
        }
        item(key = "reference-places") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(title = "Сохранённые места", actionText = "На карте", onActionClick = { onNavigate(AppTab.PLACES) })
                when (placesResult) {
                    null -> Text("Загрузка мест…", style = MaterialTheme.typography.bodySmall)
                    is PlaceLoadResult.Failure -> Text("Не удалось прочитать сохранённые места.", color = MaterialTheme.colorScheme.error)
                    is PlaceLoadResult.Success -> {
                        val uniquePlaces = places.groupBy { it.id }.values.mapNotNull { it.distinct().singleOrNull() }
                            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
                        val preview = uniquePlaces.sortedWith(compareByDescending<PlaceEntry> { it.isFavorite }.thenByDescending { it.createdAt }).take(3)
                        if (preview.isEmpty() && placeReview.hasIssues) Text("Нет подтверждённых мест. Проверьте локальную библиотеку.", color = MaterialTheme.colorScheme.error)
                        else if (preview.isEmpty()) HomeSummaryCard(Icons.Rounded.Place, "Отметь любимое место",
                            "Сохрани точку для следующего выезда.", "Добавить место", onCreatePlace)
                        else androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val columns = dikoraTileColumns(maxWidth.value, androidx.compose.ui.platform.LocalDensity.current.fontScale, 3, 102f, 8f)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                preview.chunked(columns).forEach { group ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        group.forEach { place ->
                                            HomeReferencePlace(place, placeRepository, { onOpenPlace(place.id) }, Modifier.weight(1f))
                                        }
                                        repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "reference-seasons") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeading("Сезоны в природе")
                val seasons = listOf(Triple("Весна", "Пробуждение", "spring"), Triple("Лето", "Походы", "summer"),
                    Triple("Осень", "Грибы и краски", "autumn"), Triple("Зима", "Снег и маршруты", "winter"))
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = dikoraTileColumns(maxWidth.value, androidx.compose.ui.platform.LocalDensity.current.fontScale, 4, 90f, 6f)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        seasons.chunked(columns).forEach { group ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                group.forEach { (name, description, asset) -> HomeSeasonTile(name, description, asset, { onOpenSearch(name) }, Modifier.weight(1f)) }
                                repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val contextTools = remember(workspaceHealth, overdueCount, approachingReturns, missingReturnTimes, activeOutingIds.size, upcomingPlan, todayPlans, incompletePreparationPlans) { ru.dikora.app.data.core.deriveWorkspaceContext(
                    workspaceHealth.canUse(WorkspaceModule.SAFETY), homeSafetySignal(overdueCount, approachingReturns, missingReturnTimes),
                    workspaceHealth.canUse(WorkspaceModule.JOURNAL), activeOutingIds.size,
                    workspaceHealth.canUse(WorkspaceModule.PLANNER, WorkspaceModule.GEAR, WorkspaceModule.PREPARATION), upcomingPlan != null || todayPlans.isNotEmpty(),
                    incompletePreparationPlans.isNotEmpty()
                ) }
                val inventory = remember(gear) { gear?.let { ru.dikora.app.data.gear.analyzeGearInventory(it) } }
                val gearDates = remember(gear, localToday) { gear?.let { snapshot ->
                    ru.dikora.app.data.gear.reviewGearAttention(snapshot.items, snapshot.items.map { it.id }, localToday.plusDays(30)).count { line ->
                        ru.dikora.app.data.gear.GearAttentionReason.EXPIRY in line.reasons || ru.dikora.app.data.gear.GearAttentionReason.SERVICE in line.reasons
                    }
                } }
                val tasks = remember(workspaceHealth, safetyReview.hasIssues, safetyResult, overdueCount, activeOutingIds.size, incompletePreparationPlans.size, preparationStates, gear, inventory, approachingReturns, missingReturnTimes, gearDates) { ru.dikora.app.data.core.smartTasks(
                    overdueCount,
                    activeOutingIds.size.takeIf { workspaceHealth.canUse(WorkspaceModule.JOURNAL) },
                    incompletePreparationPlans.size.takeIf { workspaceHealth.canUse(WorkspaceModule.PLANNER, WorkspaceModule.PREPARATION, WorkspaceModule.GEAR) && preparationStates != null && gear != null },
                    inventory?.repairItems?.size, inventory?.wornItems?.size, approachingReturns, missingReturnTimes, gearDates, safetyPartial = safetyReview.hasIssues && safetyResult is SafetyLoadResult.Success
                ) }
                var showAllTasks by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                SectionHeading("Список действий", if (tasks.isEmpty()) "Локальные записи" else "Всего: ${tasks.size}")
                val visibleTasks = if (showAllTasks) tasks else tasks.take(3)
                if (tasks.isEmpty()) Text("По проверенным показателям задач нет.")
                visibleTasks.forEach { task ->
                    val (label, action) = when (task.kind) {
                        SmartTaskKind.RETURN_CHECK -> "Проверить возвращение" to onOpenSafety
                        SmartTaskKind.RETURN_APPROACHING -> "Приближается контрольное время" to onOpenSafety
                        SmartTaskKind.RETURN_TIME_MISSING -> "Указать контрольное время" to onOpenSafety
                        SmartTaskKind.SAFETY_UNAVAILABLE -> "Проверить доступность SAFETY" to onOpenSafety
                        SmartTaskKind.JOURNAL_UNAVAILABLE -> "Проверить дневник" to { onNavigate(AppTab.DIARY) }
                        SmartTaskKind.ACTIVE_OUTINGS -> "Незавершённые выезды" to { onNavigate(AppTab.DIARY) }
                        SmartTaskKind.PREPARATION -> "Завершить подготовку" to { onOpenPlannerSection(PlannerWorkspaceSection.ALL) }
                        SmartTaskKind.PREPARATION_UNAVAILABLE -> "Проверить данные подготовки" to { onOpenPlannerSection(PlannerWorkspaceSection.ALL) }
                        SmartTaskKind.GEAR_REPAIR -> "Снаряжение требует ремонта" to onOpenGear
                        SmartTaskKind.GEAR_DATES -> "Проверить сроки снаряжения (30 дней)" to onOpenGear
                        SmartTaskKind.GEAR_WORN -> "Проверить изношенное снаряжение" to onOpenGear
                        SmartTaskKind.GEAR_UNAVAILABLE -> "Проверить доступность GEAR" to onOpenGear
                    }
                    val urgent = task.kind in setOf(SmartTaskKind.RETURN_CHECK, SmartTaskKind.SAFETY_UNAVAILABLE, SmartTaskKind.RETURN_APPROACHING, SmartTaskKind.RETURN_TIME_MISSING)
                    val colors = MaterialTheme.colorScheme
                    androidx.compose.material3.Surface(
                        onClick = action,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = if (urgent) colors.errorContainer else colors.surfaceVariant,
                        contentColor = if (urgent) colors.onErrorContainer else colors.onSurfaceVariant
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f)) {
                                if (urgent) Text("Приоритет безопасности", style = MaterialTheme.typography.labelMedium)
                                Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                task.count?.let { Text("Количество: $it", style = MaterialTheme.typography.bodySmall) }
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                        }
                    }
                }
                if (tasks.size > 3) {
                    TextButton(onClick = { showAllTasks = !showAllTasks }) {
                        Text(if (showAllTasks) "Свернуть список" else "Все действия (${tasks.size})")
                    }
                }
                var showRecommendations by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                SectionHeading("Рекомендации по ситуации")
                Text(when (contextTools.mode) {
                    ru.dikora.app.data.core.WorkspaceMode.SAFETY_REVIEW -> "Проверь контрольные сроки и доступность SAFETY"
                    ru.dikora.app.data.core.WorkspaceMode.ACTIVE_OUTING -> "Инструменты текущего выезда"
                    ru.dikora.app.data.core.WorkspaceMode.PREPARATION -> "Заверши подготовку"
                    ru.dikora.app.data.core.WorkspaceMode.PLANNING -> "Подготовь следующий выезд"
                    ru.dikora.app.data.core.WorkspaceMode.EXPLORE -> "Исследуй места и материалы"
                    ru.dikora.app.data.core.WorkspaceMode.UNKNOWN -> "Недостаточно данных для рекомендаций"
                }, style = MaterialTheme.typography.bodyMedium)
                val urgentContext = contextTools.mode == ru.dikora.app.data.core.WorkspaceMode.SAFETY_REVIEW
                if (!urgentContext && contextTools.shortcuts.isNotEmpty()) {
                    TextButton(onClick = { showRecommendations = !showRecommendations }) {
                        Text(if (showRecommendations) "Скрыть инструменты" else "Показать инструменты")
                    }
                }
                if (showRecommendations || urgentContext) contextTools.shortcuts.forEach { shortcut ->
                    OutlinedButton(onClick = {
                        when (shortcut) {
                            WorkspaceShortcut.SAFETY -> onOpenSafety()
                            WorkspaceShortcut.FIELD -> onOpenFieldMode(fieldPlanId, openOuting?.id)
                            WorkspaceShortcut.MAP -> onNavigate(AppTab.PLACES)
                            WorkspaceShortcut.PLANNER -> onOpenPlannerSection(PlannerWorkspaceSection.ALL)
                            WorkspaceShortcut.GEAR -> onOpenGear()
                            WorkspaceShortcut.OFFLINE -> onOpenOfflineCenter()
                            WorkspaceShortcut.WEATHER -> onOpenWeather()
                            WorkspaceShortcut.KNOWLEDGE -> onOpenKnowledge()
                            WorkspaceShortcut.AI -> onOpenAi()
                            WorkspaceShortcut.SEARCH -> onOpenSearch("")
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(shortcut.label) }
                }
                SectionHeading("Мои инструменты")
                WorkspaceShortcutPanel { shortcut ->
                    when (shortcut) {
                        WorkspaceShortcut.PLANNER -> onOpenPlannerSection(PlannerWorkspaceSection.ALL)
                        WorkspaceShortcut.FIELD -> onOpenFieldMode(fieldPlanId, openOuting?.id)
                        WorkspaceShortcut.AI -> onOpenAi()
                        WorkspaceShortcut.SEARCH -> onOpenSearch("")
                        WorkspaceShortcut.MAP -> onNavigate(AppTab.PLACES)
                        WorkspaceShortcut.GEAR -> onOpenGear()
                        WorkspaceShortcut.SAFETY -> onOpenSafety()
                        WorkspaceShortcut.KNOWLEDGE -> onOpenKnowledge()
                        WorkspaceShortcut.WEATHER -> onOpenWeather()
                        WorkspaceShortcut.OFFLINE -> onOpenOfflineCenter()
                    }
                }
            }
        }

        if (!journalFlowLoaded || plannerResult == null) {
            item {
                Text("Загрузка выездов и планов…", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (journalUnavailable || plannerResult is PlannerLoadResult.Failure || outingReview.hasIssues || planIssues || safetyReview.hasIssues || gearIssues || placeReview.hasIssues || knowledgeIssues || weatherIssues || communityReview.hasIssues) {
            item {
                Text("Часть локальных данных недоступна или неоднозначна. Проверьте соответствующие разделы; автоматический выбор ограничен.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }

        // Show the actual state of the journal, not a generic readiness claim.
        item {
            val outing = openOuting.takeIf { outingMode == HomeOutingMode.RESUME }
            val effectivePlace = outing?.let {
                val linkedPlaceId = placeVisitStore.effectivePlaceId(links, it.id, it.updatedAt)?.takeIf { id -> id in placeById }
                linkedPlaceId?.let { id -> placeById[id]?.name } ?: it.place
            }
            val heading = when (outingMode) {
                HomeOutingMode.LOADING -> "Проверяем выезды"
                HomeOutingMode.REVIEW -> "Проверь дневник"
                HomeOutingMode.RESUME -> outing?.title ?: "Продолжить выезд"
                HomeOutingMode.CREATE -> "Начать новый выезд"
            }
            val detail = when (outingMode) {
                HomeOutingMode.LOADING -> "Дождись чтения журнала перед созданием выезда."
                HomeOutingMode.REVIEW -> if (activeOutingIds.size > 1) "Найдено несколько незавершённых выездов." else "Состояние журнала не подтверждено."
                HomeOutingMode.RESUME -> if (outing?.status == OutingStatus.PAUSED) "Выезд на паузе" else "Активный выезд"
                HomeOutingMode.CREATE -> "В журнале нет незавершённых выездов."
            }
            Card(shape = DikoraTokens.cardRadiusLarge, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(104.dp)) {
                    DikoraAssetImage("images/planner_hero.jpg", null, Modifier.fillMaxSize(), shape = DikoraTokens.cardRadiusLarge)
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, DikoraScrimTokens.scrimDashboardOverlay))))
                }
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(heading, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (outing != null) {
                        Text(formatHomeDateRange(outing.startedAt, outing.completedAt ?: outing.startedAt), style = MaterialTheme.typography.bodySmall)
                        Text(effectivePlace?.takeIf { it.isNotBlank() } ?: "Место не указано", style = MaterialTheme.typography.bodySmall)
                    }
                    if (outingMode == HomeOutingMode.LOADING) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        DikoraPrimaryButton(modifier = Modifier.fillMaxWidth(), onClick = {
                            when (outingMode) {
                                HomeOutingMode.LOADING -> Unit
                                HomeOutingMode.REVIEW -> onNavigate(AppTab.DIARY)
                                HomeOutingMode.RESUME -> outing?.let {
                                    if (fieldPlanId != null) onOpenFieldMode(fieldPlanId, it.id) else onOpenOuting(it.id)
                                }
                                HomeOutingMode.CREATE -> onCreateOuting()
                            }
                        }) {
                            Text(when (outingMode) {
                                HomeOutingMode.LOADING -> "Загрузка"
                                HomeOutingMode.REVIEW -> "Открыть дневник"
                                HomeOutingMode.RESUME -> "Продолжить выезд"
                                HomeOutingMode.CREATE -> "Создать выезд"
                            })
                        }
                    }
                }
            }
        }

        // 4. Блок «Мои планы»
        item {
            SectionHeader(
                title = "Мои планы",
                actionText = "Все планы →",
                onActionClick = { onOpenPlannerSection(PlannerWorkspaceSection.ALL) }
            )
            Spacer(Modifier.height(8.dp))

            val plan = upcomingPlan ?: plans.filter { it.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) }.minWithOrNull(compareBy<PlannerPlan> { it.startsAt }.thenBy { it.id })
            if (plan != null) {
                val planEndsAt = plan.startsAt + plan.durationMinutes * 60_000L
                val days = maxOf(1, ((plan.durationMinutes.toLong().coerceAtLeast(0L) + 1439L) / 1440L).toInt())
                val daysText = "$days ${pluralRu(days, "день", "дня", "дней")}"

                Card(
                    onClick = { onOpenPlan(plan.id) },
                    shape = DikoraTokens.cardRadius,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val compact = stackDikoraSection(maxWidth.value, androidx.compose.ui.platform.LocalDensity.current.fontScale)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!compact) {
                                Box(Modifier.size(64.dp).clip(RoundedCornerShape(14.dp))) {
                                    DikoraAssetImage(
                                        assetPath = "images/planner_hero.jpg",
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f).padding(
                                    start = if (compact) 0.dp else 12.dp,
                                    end = if (compact) 8.dp else 12.dp,
                                )
                            ) {
                                Text(
                                    plan.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = if (compact) Int.MAX_VALUE else 1,
                                    overflow = if (compact) TextOverflow.Clip else TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(4.dp))

                                val date: @Composable () -> Unit = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.CalendarMonth,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            formatHomeDateRange(plan.startsAt, planEndsAt),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                val duration: @Composable () -> Unit = {
                                    Surface(shape = CircleShape, color = DikoraPalette.SageBadge) {
                                        Text(
                                            daysText,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = DikoraPalette.ForestGreen,
                                        )
                                    }
                                }
                                if (compact) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        date()
                                        duration()
                                    }
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        date()
                                        Spacer(Modifier.width(8.dp))
                                        duration()
                                    }
                                }
                            }

                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            } else if (workspaceHealth.canUse(WorkspaceModule.PLANNER)) {
                Card(
                    onClick = onCreatePlan,
                    shape = DikoraTokens.cardRadius,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            DikoraAssetImage(
                                assetPath = "images/planner_hero.jpg",
                                contentDescription = "Создать план",
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(14.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        ) {
                            Text(
                                "Создать первый план",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Маршрут, даты, список снаряжения",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // 7. Все возможности DALVETER — переход ко всем разделам
        item {
            SectionHeader(title = "Все возможности")
            Spacer(Modifier.height(8.dp))
            DikoraClickableCard(
                onClick = onOpenCatalog,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DikoraAssetImage(
                        assetPath = "images/map_landscape.jpg",
                        contentDescription = "Все возможности",
                        modifier = Modifier.size(52.dp),
                        shape = DikoraTokens.controlRadius,
                        fallbackIcon = Icons.Rounded.Explore
                    )
                    Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text("Все разделы DALVETER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Карта, дневник, снаряжение, планы, погода, безопасность, AI-помощник, сообщество",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Открыть каталог", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(DikoraTokens.pageGutter))
        }
        }
    }
    }
    }
}
