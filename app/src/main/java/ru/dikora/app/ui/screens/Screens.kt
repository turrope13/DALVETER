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
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag(
            if (overviewOpen) "home-detailed-overview" else "home-journal-${outingMode.name}"
        ),
        state = if (overviewOpen) overviewScrollState else homeScrollState,
        contentPadding = if (overviewOpen) {
            androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp)
        } else {
            // At 390dp the three cards have a 354dp width, with equal 18dp gutters.
            androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 18.dp, bottom = 14.dp)
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (overviewOpen) 10.dp else 12.dp)
    ) {
        if (!overviewOpen) {
        item(key = "home-header") {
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
        item(key = "home-dashboard-outing") {
            val active = openOuting.takeIf { outingMode == HomeOutingMode.RESUME }
            val description = when (outingMode) {
                HomeOutingMode.LOADING -> "Проверяем локальный дневник"
                HomeOutingMode.REVIEW -> if (activeOutingIds.size > 1) "Несколько незавершённых выездов. Проверьте дневник."
                    else "Состояние дневника не подтверждено"
                HomeOutingMode.RESUME -> active?.let {
                    "${if (it.status == OutingStatus.PAUSED) "На паузе" else "Активный выезд"} · ${it.title}"
                } ?: "Проверьте текущий выезд в дневнике"
                HomeOutingMode.CREATE -> "Подготовка, планирование и запись"
            }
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
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                    val horizontal = dikoraTileColumns(maxWidth.value, fontScale, 3, 92f, 4f) == 3 && fontScale < 1.3f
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
        }
        item(key = "home-dashboard-community") {
            val detail = when {
                communityResult == null -> "Загружаем локальные материалы"
                communityResult is CommunityLoadResult.Failure -> "Локальные данные недоступны"
                communityReview.hasIssues -> "Локальные материалы требуют проверки"
                communityDrafts.isEmpty() -> "Нет локальных черновиков"
                else -> "Черновики и подготовленные материалы: ${communityDrafts.size}"
            }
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
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99102B1C)))))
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

/** Home-only decorative treatment. A card is not itself an action: the existing
 * CTA/shortcuts retain their independent outlines, semantics and touch targets. */
internal data class HomeDashboardChromeTokens(
    val top: Color,
    val center: Color,
    val bottom: Color,
    val rimTop: Color,
    val rimCenter: Color,
    val rimBottom: Color,
)

internal fun homeDashboardChromeTokens(
    colors: androidx.compose.material3.ColorScheme,
    mode: AppearanceGlassMode,
    intensity: Int,
): HomeDashboardChromeTokens {
    val strength = if (mode == AppearanceGlassMode.OFF) 0f else intensity.coerceIn(0, 100) / 100f
    val center = colors.surface
    val bottom = colors.surfaceContainerLow
    fun blend(base: Color, tint: Color, opacity: Float): Color =
        tint.copy(alpha = opacity).compositeOver(base)
    val neutralTop = blend(center, colors.surfaceContainerHigh, 0.28f)
    fun contrast(a: Color, b: Color): Float {
        val x = a.luminance(); val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
    val requestedTint = if (mode == AppearanceGlassMode.CLEAR) 0.70f else 0.35f
    val tinted = blend(neutralTop, colors.primaryContainer, requestedTint * strength)
    // The title, status and error ink retain their existing semantic roles. Reject
    // extra tint if the actual top or internal gradient samples lose contrast.
    val bodyInks = listOf(colors.onSurface, colors.onSurfaceVariant, colors.error)
    val top = if (strength > 0f && (0..8).all { stop ->
            val sample = blend(center, tinted, stop / 8f)
            bodyInks.all { contrast(it, sample) >= 4.55f }
        }) tinted else neutralTop
    val rimInk = blend(colors.outlineVariant, colors.primary, strength * 0.50f)
    return HomeDashboardChromeTokens(
        top, center, bottom,
        blend(top, rimInk, 0.18f + strength * 0.12f),
        blend(center, colors.outlineVariant, 0.14f),
        blend(bottom, colors.outlineVariant, 0.24f),
    )
}

/** Shared actual Home badge renderer; preview callers can explicitly choose the
 * cosmetic mode and palette. Art is decorative, never a click or weather reading. */
@Composable
internal fun HomePremiumBadge(
    iconKey: DalveterIconKey,
    badgeStyle: AppearanceBadgeStyle,
    iconStyle: AppearanceIconStyle,
    colors: ColorScheme,
    modifier: Modifier = Modifier,
) {
    val art = when (iconKey) {
        DalveterIconKey.WEATHER -> R.drawable.dv_premium_home_weather
        DalveterIconKey.NAV_OUTING -> R.drawable.dv_premium_home_outing
        DalveterIconKey.PROFILE -> R.drawable.dv_premium_home_community
        else -> null
    }
    Box(modifier.size(56.dp), contentAlignment = Alignment.Center) {
        if (badgeStyle == AppearanceBadgeStyle.RELIEF && art != null) {
            Image(androidx.compose.ui.res.painterResource(art), contentDescription = null,
                modifier = Modifier.fillMaxSize().testTag("home-relief-art-${iconKey.name}"))
        } else {
            val pair = when (iconKey) {
                DalveterIconKey.WEATHER -> colors.surfaceContainerHigh to colors.primary
                DalveterIconKey.PROFILE -> colors.secondaryContainer to colors.onSecondaryContainer
                else -> colors.primaryContainer to colors.onPrimaryContainer
            }
            Surface(modifier = Modifier.size(52.dp), shape = RoundedCornerShape(18.dp),
                color = pair.first, contentColor = pair.second,
                border = BorderStroke(1.dp, pair.second.copy(alpha = 0.14f)), shadowElevation = 1.dp) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
                    colors.surface.copy(alpha = 0.12f), Color.Transparent,
                ))), contentAlignment = Alignment.Center) {
                    DalveterStyledIcon(key = iconKey, contentDescription = null, modifier = Modifier.size(28.dp),
                        tint = pair.second, style = iconStyle)
                }
            }
        }
    }
}

/** A quiet information strip with no click affordance. Dynamic long/warning text grows. */
@Composable
internal fun HomeDashboardInfoPanel(
    iconKey: DalveterIconKey? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp), shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerHigh, contentColor = colors.onSurface) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (iconKey != null) DalveterStyledIcon(iconKey, modifier = Modifier.size(20.dp), tint = colors.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp), content = content)
        }
    }
}

/** Supply the real allocated header width to Text, instead of its rounded
 * intrinsic width. Reserve actual measured paragraph/line height without a fixed
 * cap; badges and all larger-font/multiline headers retain natural growth. */
@Composable
private fun HomeDashboardMeasuredTitle(title: String) {
    val style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp,
        lineHeight = 28.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold)
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
        val measured = measurer.measure(androidx.compose.ui.text.AnnotatedString(title), style = style,
            constraints = androidx.compose.ui.unit.Constraints(minWidth = widthPx, maxWidth = widthPx))
        val lineBottom = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
        val heightPx = kotlin.math.ceil(maxOf(measured.size.height.toFloat(), measured.multiParagraph.height,
            lineBottom)).toInt()
        val minimumHeight = with(density) { heightPx.toDp() + 2.dp }
        Text(title, modifier = Modifier.fillMaxWidth().heightIn(min = minimumHeight).semantics { heading() },
            style = style)
    }
}

/** Equal 198dp minimum cards for ordinary content, with natural growth for larger
 * fonts, real user text, or warnings. The CTA and shortcuts alone own actions. */
@Composable
internal fun HomeDashboardBlock(
    tag: String,
    title: String,
    iconKey: DalveterIconKey,
    actionLabel: String,
    onAction: () -> Unit,
    primary: Boolean = false,
    actionEnabled: Boolean = true,
    subtitle: String? = null,
    body: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val compact = appearance.density == AppearanceDensity.COMPACT
    val chrome = remember(colors, appearance.glassMode, appearance.glassIntensity) {
        homeDashboardChromeTokens(colors, appearance.glassMode, appearance.glassIntensity)
    }
    val cardShape = if (appearance.cardShape == AppearanceCardShape.ROUNDED) RoundedCornerShape(32.dp)
        else RoundedCornerShape(26.dp)
    val actionShape = RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 20.dp else 16.dp)
    val actionContainer = if (primary) colors.primary else colors.primaryContainer
    val actionInk = if (primary) colors.onPrimary else colors.onPrimaryContainer
    Card(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().testTag("home-block-$tag"),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = colors.surface, contentColor = colors.onSurface),
        border = BorderStroke(1.dp, Brush.verticalGradient(listOf(chrome.rimTop, chrome.rimCenter, chrome.rimBottom))),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 198.dp)
                .background(Brush.verticalGradient(0f to chrome.top, 0.34f to chrome.center, 1f to chrome.bottom))
                .padding(horizontal = 16.dp, vertical = if (compact) 10.dp else 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomePremiumBadge(iconKey, appearance.badgeStyle, LocalAppearanceIconStyle.current, colors,
                        Modifier.testTag("home-expressive-icon-$tag"))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        HomeDashboardMeasuredTitle(title)
                        subtitle?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp, letterSpacing = 0.sp),
                                fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp), content = body)
            }
            Button(onClick = onAction,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    .heightIn(min = DikoraTokens.touchTarget).testTag("home-cta-$tag"),
                enabled = actionEnabled, shape = actionShape,
                colors = ButtonDefaults.buttonColors(containerColor = actionContainer, contentColor = actionInk),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(Modifier.size(ru.dikora.app.ui.theme.DikoraForwardChevronBadgeSize))
                    Text(actionLabel, modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    ru.dikora.app.ui.theme.DikoraForwardChevron(
                        modifier = Modifier.testTag("home-forward-chevron-$tag"),
                        backdropColor = if (actionEnabled) actionContainer else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeDashboardShortcut(
    label: String,
    tag: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier,
    stacked: Boolean,
    iconKey: DalveterIconKey? = null,
) {
    val appearance = LocalDalveterAppearanceSettings.current
    val compact = appearance.density == AppearanceDensity.COMPACT
    val shortcutShape = RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 20.dp else 16.dp)
    val drawIcon: @Composable (Modifier) -> Unit = { iconModifier ->
        HomeDashboardShortcutGlyph(iconRes, iconKey, iconModifier.testTag("home-outing-shortcut-icon-$tag"))
    }
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = DikoraTokens.touchTarget).testTag("home-outing-shortcut-$tag"),
        shape = shortcutShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        if (stacked) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = if (compact) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                drawIcon(Modifier.size(22.dp))
                Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = if (compact) 4.dp else 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                drawIcon(Modifier.size(20.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Keep the existing caller-supplied outline artwork exactly; the optional semantic key
 * selects alternate rounded artwork only. This avoids replacing Plan's original checklist. */
@Composable
internal fun HomeDashboardShortcutGlyph(
    iconRes: Int,
    iconKey: DalveterIconKey?,
    modifier: Modifier = Modifier,
) {
    if (iconKey != null && LocalAppearanceIconStyle.current == AppearanceIconStyle.ROUNDED) {
        DalveterStyledIcon(key = iconKey, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary, modifier = modifier)
    } else {
        Icon(androidx.compose.ui.res.painterResource(iconRes), contentDescription = null,
            tint = MaterialTheme.colorScheme.primary, modifier = modifier)
    }
}

private fun greetingForNow(): String = when (java.time.LocalTime.now().hour) {
    in 5..11 -> "Доброе утро"
    in 12..17 -> "Добрый день"
    in 18..22 -> "Добрый вечер"
    else -> "Хорошего отдыха"
}

private fun homeStatusLine(openOuting: OutingEntity?, plan: PlannerPlan?): String = when {
    openOuting != null -> "${openOuting.status.label} · ${openOuting.title}"
    plan != null -> "Следующий план: ${plan.title}"
    else -> "Твоё личное пространство для выездов · офлайн"
}

private fun formatHomeDateRange(startsAt: Long, endsAt: Long = startsAt): String {
    val calStart = Calendar.getInstance().apply { timeInMillis = startsAt }
    val calEnd = Calendar.getInstance().apply { timeInMillis = endsAt }
    val monthNames = arrayOf("янв.", "февр.", "мар.", "апр.", "мая", "июн.", "июл.", "авг.", "сент.", "окт.", "нояб.", "дек.")
    val startMonth = monthNames[calStart.get(Calendar.MONTH)]
    val year = calStart.get(Calendar.YEAR)
    val startDay = calStart.get(Calendar.DAY_OF_MONTH)
    val endDay = calEnd.get(Calendar.DAY_OF_MONTH)
    return if (endsAt <= startsAt || (calStart.get(Calendar.YEAR) == calEnd.get(Calendar.YEAR) && calStart.get(Calendar.DAY_OF_YEAR) == calEnd.get(Calendar.DAY_OF_YEAR))) {
        "$startDay $startMonth $year"
    } else if (year != calEnd.get(Calendar.YEAR)) {
        "$startDay $startMonth $year – $endDay ${monthNames[calEnd.get(Calendar.MONTH)]} ${calEnd.get(Calendar.YEAR)}"
    } else if (calStart.get(Calendar.MONTH) == calEnd.get(Calendar.MONTH)) {
        "$startDay–$endDay $startMonth $year"
    } else {
        val endMonth = monthNames[calEnd.get(Calendar.MONTH)]
        "$startDay $startMonth – $endDay $endMonth $year"
    }
}

@Composable
private fun HomeOutingCard(outing: OutingEntity, placeName: String?, onClick: () -> Unit, onOpenPlace: (() -> Unit)?) {
    Card(onClick = onClick, shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)) {
                    Icon(if (outing.status == OutingStatus.ACTIVE) Icons.Rounded.Explore else Icons.Rounded.History, contentDescription = null, modifier = Modifier.padding(9.dp).size(20.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.width(8.dp))
                StatusBadge(
                    text = "${outing.status.label.uppercase(Locale("ru"))} · ${outing.kind.label}",
                    containerColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(outing.title, modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${formatHomeDate(outing.startedAt)} · ${placeName ?: "Место не указано"}", modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Открыть JOURNAL  →", modifier = Modifier.weight(1f).padding(top = 12.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                if (onOpenPlace != null) {
                    TextButton(onClick = onOpenPlace) { Text("Место") }
                }
            }
        }
    }
}

@Composable
private fun HomePlannerShortcutCard(plan: PlannerPlan, subtitle: String, onClick: () -> Unit) {
    Card(onClick = onClick, shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                DalveterAssetIcon(R.drawable.dv_action_calendar, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(plan.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$subtitle · ${plan.type.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomeGearKitShortcutCard(name: String, availableItemCount: Int, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick, modifier = Modifier.padding(top = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            DalveterAssetIcon(R.drawable.dv_outdoor_gear_backpack, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.padding(start = 11.dp).weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Комплект GEAR · $availableItemCount доступных предметов по текущему каталогу", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Открыть комплект", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HomePlanCard(plan: PlannerPlan, placeName: String?, gearCount: Int, preparationLabel: String?, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(
                    text = "${plan.type.label} · ${plan.status.label}",
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    formatHomeDate(plan.startsAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(plan.title, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(placeName, preparationLabel, if (gearCount > 0) "$gearCount предметов в выбранных комплектах" else null).joinToString(" · ").ifBlank { "Открой план: детали, чек-лист и комплект" }, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Открыть план и комплект  →", modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HomeSafetyCard(plan: SafetyPlan, pendingChecklistItems: Int?, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                DalveterAssetIcon(R.drawable.dv_outdoor_first_aid_kit, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(text = "${plan.status.label} · ${plan.type.label}")
                }
                Text(plan.title, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    plan.returnAt?.let { "Контрольное возвращение: ${formatSafetyReturnAt(it)}${if (it < System.currentTimeMillis()) " · время прошло" else ""}" }
                        ?: "Контрольное время возвращения не указано",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                pendingChecklistItems?.let { count -> Text("Невыполненных пунктов чек-листов: $count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text("Локальное напоминание · GPS-контроль не выполняется", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeWeatherObservationCard(
    observation: WeatherObservation,
    places: Map<String, PlaceEntry>,
    onClick: () -> Unit
) {
    val location = observation.mapPlaceId?.let(places::get)?.name
        ?: observation.locationName.ifBlank { "Место не указано" }
    val measurements = listOfNotNull(
        observation.temperatureC?.let { "${formatHomeNumber(it)} °C" },
        observation.windSpeedMps?.let { "ветер ${formatHomeNumber(it)} м/с" },
        observation.precipitationMm?.let { "осадки ${formatHomeNumber(it)} мм" },
        observation.pressureHpa?.let { "${formatHomeNumber(it)} гПа" }
    ).joinToString(" · ").ifBlank { "Показатели не заполнены" }
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                DalveterAssetIcon(R.drawable.dv_weather_metric_cloud_cover, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("Последнее сохранённое наблюдение", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("$location · ${formatHomeDate(observation.observedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(measurements, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                Text("Ручная запись · не текущий прогноз", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeSavedForecastCard(forecast: WeatherForecast, locationName: String?, onClick: () -> Unit) {
    val point = forecast.current
    val measurements = listOfNotNull(
        point?.temperatureC?.let { "${formatHomeNumber(it)} °C" },
        point?.windSpeedMps?.let { "ветер ${formatHomeNumber(it)} м/с" },
        point?.precipitationMm?.let { "осадки ${formatHomeNumber(it)} мм" }
    ).joinToString(" · ").ifBlank { "В сохранённом прогнозе нет текущих показателей" }
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                DalveterAssetIcon(R.drawable.dv_weather_metric_cloud_cover, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("Сохранённый прогноз погоды", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("${locationName ?: "Точка прогноза"} · получен ${formatHomeDate(forecast.fetchedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(measurements, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                Text("Локальная копия · не автообновление", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeForecastUnavailableCard(onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(26.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text("Нет доступных сохранённых данных", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("Открой погодный дневник для проверки источника и записей.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun formatHomeNumber(value: Double): String = String.format(Locale.ROOT, "%.1f", value).trimEnd('0').trimEnd('.')

private fun formatSafetyReturnAt(timestamp: Long): String = SimpleDateFormat("d MMM yyyy · HH:mm", Locale("ru")).format(Date(timestamp))

@Composable
private fun HomeEmptyAction(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, actionLabel: String, onClick: () -> Unit) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, modifier = Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(body, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onClick, modifier = Modifier.align(Alignment.End)) { Text(actionLabel) }
        }
    }
}

@Composable
private fun HomeQuietEmpty(message: String) {
    Text(message, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun HomeQuickAction(modifier: Modifier, title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick, modifier = modifier) {
        Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomeOutingRow(outing: OutingEntity, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(if (outing.kind == OutingKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.padding(start = 11.dp).weight(1f)) {
                Text(outing.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${outing.kind.label} · ${formatHomeDate(outing.startedAt)} · ${outing.status.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Открыть запись", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HomePlaceRow(place: PlaceEntry, subtitle: String, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick, modifier = Modifier.padding(top = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(place.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${place.category.label} · $subtitle", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Открыть место", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HomeSummaryCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, action: String, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = action, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HomeStatsCard(
    completed: Int,
    places: Int?,
    gearItems: Int?,
    gearKits: Int?,
    plans: Int?,
    knowledgeMaterials: Int?,
    outings: List<OutingEntity>
) {
    DikoraCard {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                HomeMetric("${outings.size}", "выездов", Modifier.weight(1f))
                places?.let { HomeMetric("$it", "мест", Modifier.weight(1f)) }
                if (gearItems != null && gearKits != null) HomeMetric("$gearItems / $gearKits", "предметов / комплектов", Modifier.weight(1.3f))
            }
            if (plans != null || knowledgeMaterials != null) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    plans?.let { HomeMetric("$it", "планов", Modifier.weight(1f)) }
                    knowledgeMaterials?.let { HomeMetric("$it", "материалов", Modifier.weight(1f)) }
                }
            }
            Text("Завершено выездов: $completed", modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (outings.isNotEmpty()) {
                Text("ВЫЕЗДЫ ПО ТИПАМ", modifier = Modifier.padding(top = 15.dp, bottom = 6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                OutingKind.entries.forEach { kind ->
                    val count = outings.count { it.kind == kind }
                    if (count > 0) Text("${kind.label}  ·  $count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("Последнее изменение: ${formatHomeDate(outings.maxOf(OutingEntity::updatedAt))}", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeMetric(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private fun formatHomeDate(timestamp: Long): String = SimpleDateFormat("d MMM · HH:mm", Locale("ru")).format(Date(timestamp))
private fun formatHomeObservationDate(timestamp: Long): String = SimpleDateFormat("d MMM yyyy · HH:mm", Locale("ru")).format(Date(timestamp))

private fun pluralRu(value: Int, one: String, few: String, many: String): String {
    val lastTwo = value % 100
    val last = value % 10
    return when {
        lastTwo in 11..14 -> many
        last == 1 -> one
        last in 2..4 -> few
        else -> many
    }
}

@Composable
fun FeatureCatalogScreen(
    onBack: () -> Unit,
    onOpenGear: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenKnowledge: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenWeather: () -> Unit = {},
    onOpenCommunity: () -> Unit = {},
    onOpenAi: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenJournal: () -> Unit = {},
    onOpenFieldMode: () -> Unit = {},
    onOpenPlaces: () -> Unit = {},
    onOpenOfflineCenter: () -> Unit = {},
    onOpenBackupCenter: () -> Unit = {},
    onOpenControlCenter: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onSearchPersonalData: (String) -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }

    val capabilities = remember(
        onOpenJournal, onOpenFieldMode, onOpenPlaces, onOpenOfflineCenter,
        onOpenGear, onOpenPlanner, onOpenKnowledge, onOpenAi,
        onOpenWeather, onOpenSafety, onOpenCommunity, onOpenBackupCenter,
        onOpenControlCenter, onOpenProfile
    ) {
        listOf(
            // 1. Выезды и дневник
            CatalogItem(
                title = "Дневник выездов",
                subtitle = "Запись выездов, трофеи, заметки и история",
                moduleTag = "JOURNAL",
                group = "Выезды и дневник",
                icon = Icons.Rounded.Explore,
                imageAssetPath = "visual/fishing.webp",
                keywords = listOf("выезд", "рыбалка", "охота", "дневник", "журнал", "трофеи", "улов", "journal", "начать рыбалку", "запись", "дневник охоты", "дневник рыбалки", "записи выездов"),
                action = onOpenJournal
            ),
            CatalogItem(
                title = "Полевой режим",
                subtitle = "Быстрая фиксация событий прямо на воде или в лесу",
                moduleTag = "FIELD MODE",
                group = "Выезды и дневник",
                icon = Icons.Rounded.Terrain,
                imageAssetPath = "visual/hunting.webp",
                keywords = listOf("полевой режим", "поле", "активный выезд", "field mode", "быстрая запись", "событие"),
                action = onOpenFieldMode
            ),
            CatalogItem(
                title = "История и статистика",
                subtitle = "Все прошлые выезды, хронология и сводка",
                moduleTag = "JOURNAL",
                group = "Выезды и дневник",
                icon = Icons.Rounded.History,
                imageAssetPath = "visual/diary.webp",
                keywords = listOf("история", "статистика", "выезды", "архив", "прошлые выезды", "хронология"),
                action = onOpenJournal
            ),

            // 2. Карта и места
            CatalogItem(
                title = "Карта и личные места",
                subtitle = "Сохранённые точки стоянок, глубин, берегов и троп",
                moduleTag = "MAP",
                group = "Карта и места",
                icon = Icons.Rounded.Place,
                imageAssetPath = "visual/map.webp",
                keywords = listOf("места", "карта", "точка", "координаты", "добавить место", "сохранить точку", "стоянка", "водоем", "map", "gps"),
                action = onOpenPlaces
            ),
            CatalogItem(
                title = "Офлайн-карты",
                subtitle = "Загрузка и проверка пакетов территорий без интернета",
                moduleTag = "OFFLINE",
                group = "Карта и места",
                icon = Icons.Rounded.CloudOff,
                imageAssetPath = "visual/routes.webp",
                keywords = listOf("офлайн карты", "офлайн", "пакеты карт", "загрузка карт", "карты без интернета"),
                action = onOpenOfflineCenter
            ),

            // 3. Снаряжение
            CatalogItem(
                title = "Каталог снаряжения",
                subtitle = "Спиннинги, катушки, приманки, палатки и уход",
                moduleTag = "GEAR",
                group = "Снаряжение",
                icon = Icons.Rounded.Build,
                imageAssetPath = "visual/gear.webp",
                keywords = listOf("снаряжение", "вещи", "спиннинг", "катушка", "блесна", "приманка", "инвентарь", "gear", "посмотреть снаряжение", "что взять с собой", "собрать рюкзак", "рюкзак", "экипировка", "сбор снаряжения", "комплект снаряжения"),
                action = onOpenGear
            ),

            // 4. Планирование
            CatalogItem(
                title = "Планировщик поездок",
                subtitle = "Планы выездов, чек-листы и сбор экипировки",
                moduleTag = "PLANNER",
                group = "Планирование",
                icon = Icons.Rounded.CalendarMonth,
                imageAssetPath = "visual/planner.webp",
                keywords = listOf("план", "поездка", "планирование", "чек-лист", "запланировать поездку", "подготовка", "planner", "задачи", "план поездки", "собрать рюкзак", "сбор экипировки"),
                action = onOpenPlanner
            ),

            // 5. Справочник
            CatalogItem(
                title = "Справочник и определители",
                subtitle = "Виды рыб, птиц, животных, правила ловли и безопасность",
                moduleTag = "KNOWLEDGE",
                group = "Справочник",
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                imageAssetPath = "visual/encyclopedia.webp",
                keywords = listOf("справочник", "энциклопедия", "рыбы", "щука", "окунь", "судак", "птицы", "животные", "следы", "правила", "knowledge", "найти статью о щуке", "справочник рыб", "определитель рыб", "рыбы россии"),
                action = onOpenKnowledge
            ),

            // 6. Погода
            CatalogItem(
                title = "Погода и наблюдения",
                subtitle = "Дневник погодных условий, давление, температура и ветер",
                moduleTag = "WEATHER",
                group = "Погода",
                icon = Icons.Rounded.Cloud,
                imageAssetPath = "visual/weather.webp",
                keywords = listOf("погода", "прогноз", "ветер", "температура", "давление", "осадки", "weather", "открыть прогноз"),
                action = onOpenWeather
            ),

            // 7. Безопасность
            CatalogItem(
                title = "План безопасности",
                subtitle = "Контрольное время возвращения, памятки и чеклисты",
                moduleTag = "SAFETY",
                group = "Безопасность",
                icon = Icons.Rounded.Security,
                imageAssetPath = "visual/safety.webp",
                keywords = listOf("безопасность", "план возвращения", "контрольное время", "памятка", "чеклист безопасности", "safety", "sos"),
                action = onOpenSafety
            ),

            // 8. Помощник
            CatalogItem(
                title = "Локальный помощник",
                subtitle = "Анализ записей устройства и ответы по справочнику",
                moduleTag = "INTELLIGENCE",
                group = "Помощник",
                icon = Icons.Rounded.AutoAwesome,
                imageAssetPath = null,
                keywords = listOf("помощник", "ai", "intelligence", "вопрос", "совет", "что взять на рыбалку", "поиск"),
                action = onOpenAi
            ),

            // 9. Сообщество
            CatalogItem(
                title = "Сообщество и публикации",
                subtitle = "Локальные черновики отчётов и профиль путешественника",
                moduleTag = "COMMUNITY",
                group = "Сообщество",
                icon = Icons.Rounded.Person,
                imageAssetPath = "images/community_hero.jpg",
                keywords = listOf("сообщество", "community", "публикация", "отчет", "черновик", "материалы"),
                action = onOpenCommunity
            ),

            // 10. Управление приложением
            CatalogItem(
                title = "Офлайн-центр",
                subtitle = "Статус локальных данных, кеша и пакетов территорий",
                moduleTag = "OFFLINE",
                group = "Управление приложением",
                icon = Icons.Rounded.CloudOff,
                imageAssetPath = null,
                keywords = listOf("офлайн центр", "offline center", "кеш", "пакеты", "состояние сети"),
                action = onOpenOfflineCenter
            ),
            CatalogItem(
                title = "Резервное копирование",
                subtitle = "Создание локального архива данных и проверка целостности",
                moduleTag = "BACKUP",
                group = "Управление приложением",
                icon = Icons.Rounded.CloudUpload,
                imageAssetPath = null,
                keywords = listOf("бэкап", "резервная копия", "сделать резервную копию", "архив", "экспорт", "backup"),
                action = onOpenBackupCenter
            ),
            CatalogItem(
                title = "Центр управления",
                subtitle = "Единый пульт контроля хранилищ и модулей",
                moduleTag = "CONTROL",
                group = "Управление приложением",
                icon = Icons.Rounded.Settings,
                imageAssetPath = null,
                keywords = listOf("центр управления", "контрольный центр", "control center", "пульт"),
                action = onOpenControlCenter
            ),
            CatalogItem(
                title = "Профиль и приватность",
                subtitle = "Настройки конфиденциальности и локальные согласия",
                moduleTag = "PROFILE",
                group = "Управление приложением",
                icon = Icons.Rounded.Lock,
                imageAssetPath = null,
                keywords = listOf("профиль", "настройки", "приватность", "конфиденциальность", "согласия"),
                action = onOpenProfile
            )
        )
    }

    val groupDescriptions = remember {
        mapOf(
            "Выезды и дневник" to "Запись выездов на охоту и рыбалку, полевой режим и история",
            "Карта и места" to "Личные точки, стоянки, спуски лодок, глубины и координаты",
            "Снаряжение" to "Инвентарь, готовые комплекты и отметки обслуживания",
            "Планирование" to "Подготовка поездок, маршруты, даты и чек-листы экипировки",
            "Справочник" to "Офлайн-энциклопедия: виды рыб, птиц, зверей, следы и правила",
            "Погода" to "Фактические наблюдения на водоёме и сохранённые прогнозы",
            "Безопасность" to "Контрольное время возвращения, памятки ЧС и правила выживания",
            "Помощник" to "Локальный помощник: поиск по записям и справочнику без интернета",
            "Сообщество" to "Личные черновики полевых отчётов и путевые заметки",
            "Управление приложением" to "Резервные копии, автономный режим, хранилища и приватность"
        )
    }

    val cleanQuery = searchQuery.trim().lowercase(Locale.ROOT).replace('ё', 'е')
    val queryWords = cleanQuery.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 3 }
    val filteredCapabilities = if (cleanQuery.isBlank()) capabilities else {
        capabilities.filter { item ->
            val titleNorm = item.title.lowercase(Locale.ROOT).replace('ё', 'е')
            val subNorm = item.subtitle.lowercase(Locale.ROOT).replace('ё', 'е')
            val tagNorm = item.moduleTag.lowercase(Locale.ROOT)
            titleNorm.contains(cleanQuery) || subNorm.contains(cleanQuery) || tagNorm.contains(cleanQuery) ||
                item.keywords.any { kw ->
                    val kwNorm = kw.lowercase(Locale.ROOT).replace('ё', 'е')
                    kwNorm.contains(cleanQuery) || cleanQuery.contains(kwNorm) ||
                        (queryWords.isNotEmpty() && queryWords.any { word -> kwNorm.contains(word) || word.contains(kwNorm) })
                }
        }
    }

    FeatureCatalogChrome(onBack = onBack) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            label = { Text("Найти функцию") },
            placeholder = { Text("Например: добавить место, снаряжение, прогноз…") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (searchQuery.isNotBlank()) ({
                IconButton(onClick = { searchQuery = "" }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                }
            }) else null
        )

        DikoraPrimaryButton(
            onClick = {
                if (searchQuery.isNotBlank()) onSearchPersonalData(searchQuery)
                else onOpenSearch()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null)
            Text(if (searchQuery.isNotBlank()) "  Искать «$searchQuery» в личных записях" else "  Глобальный поиск по всем записям")
        }

        Spacer(Modifier.height(DikoraTokens.spaceMedium))

        if (cleanQuery.isNotBlank()) {
            Text(
                "Найдено функций: ${filteredCapabilities.size}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            if (filteredCapabilities.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = DikoraTokens.cardRadius,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "По запросу «$searchQuery» функция не найдена.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Возможно, это название статьи, трофея, сохранённой точки или снаряжения в твоём личном архиве.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                        )
                        Button(onClick = { onSearchPersonalData(searchQuery) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Search, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Искать в личных записях и дневнике")
                        }
                    }
                }
            } else {
                filteredCapabilities.forEach { item ->
                    CatalogCapabilityCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        moduleTag = item.moduleTag,
                        icon = item.icon,
                        imageAssetPath = item.imageAssetPath,
                        onClick = item.action
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        } else {
            val grouped = capabilities.groupBy { it.group }
            grouped.forEach { (groupName, items) ->
                Column(Modifier.padding(top = 18.dp, bottom = 6.dp)) {
                    Text(
                        groupName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    groupDescriptions[groupName]?.let { desc ->
                        Text(
                            desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                items.forEach { item ->
                    CatalogCapabilityCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        moduleTag = item.moduleTag,
                        icon = item.icon,
                        imageAssetPath = item.imageAssetPath,
                        onClick = item.action
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        Spacer(Modifier.height(DikoraTokens.spaceLarge))
    }
}

private data class CatalogItem(
    val title: String,
    val subtitle: String,
    val moduleTag: String,
    val group: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val imageAssetPath: String? = null,
    val keywords: List<String>,
    val action: () -> Unit
)

@Composable
private fun CatalogCapabilityCard(
    title: String,
    subtitle: String,
    moduleTag: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    imageAssetPath: String? = null,
    onClick: () -> Unit
) {
    DikoraClickableCard(onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (imageAssetPath != null) {
                DikoraAssetImage(
                    assetPath = imageAssetPath,
                    contentDescription = title,
                    modifier = Modifier.size(44.dp),
                    shape = DikoraTokens.subtleRadius,
                    fallbackIcon = icon
                )
            } else {
                Box(
                    Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    ) {
                        Text(
                            moduleTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun OutdoorHero(onStart: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = DikoraTokens.heroMinimumHeight).clip(DikoraTokens.heroRadius)) {
        OutdoorLandscape(Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, DikoraPalette.OverlayInk.copy(alpha = 0.85f)))))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(DikoraTokens.spaceMedium)) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = DikoraPalette.ForestGreen.copy(alpha = 0.75f)
            ) {
                Text(
                    "ПОДГОТОВКА К ВЫЕЗДУ",
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = DikoraPalette.SoftIvory,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
            }
            Spacer(Modifier.height(4.dp))
            Text("Новый выезд", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
            Text("Сохрани детали и вернись к ним позже.", style = MaterialTheme.typography.bodySmall, color = DikoraPalette.SoftIvory)
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            DikoraPrimaryButton(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = DikoraPalette.WarmIvory,
                    contentColor = DikoraPalette.ForestGreen
                )
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(DikoraTokens.spaceSmall))
                Text("Начать выезд", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun OutdoorLandscape(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(DikoraPalette.LandscapeSky, DikoraPalette.LandscapeHorizon, DikoraPalette.NatureGreen)))
        drawCircle(DikoraPalette.LandscapeSun.copy(alpha = 0.82f), radius = 25.dp.toPx(), center = androidx.compose.ui.geometry.Offset(w * 0.77f, h * 0.26f))
        val farRidge = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, h * 0.64f)
            cubicTo(w * 0.20f, h * 0.41f, w * 0.25f, h * 0.58f, w * 0.44f, h * 0.49f)
            cubicTo(w * 0.63f, h * 0.38f, w * 0.76f, h * 0.61f, w, h * 0.42f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(farRidge, Brush.linearGradient(listOf(DikoraPalette.LandscapeRidge, DikoraPalette.NatureGreen), start = androidx.compose.ui.geometry.Offset(0f, h * 0.42f), end = androidx.compose.ui.geometry.Offset(w, h)))
        val nearRidge = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, h * 0.73f)
            cubicTo(w * 0.28f, h * 0.56f, w * 0.43f, h * 0.81f, w * 0.64f, h * 0.65f)
            cubicTo(w * 0.80f, h * 0.54f, w * 0.90f, h * 0.67f, w, h * 0.58f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(nearRidge, Brush.linearGradient(listOf(DikoraPalette.LandscapeForest, DikoraPalette.ForestGreen), start = androidx.compose.ui.geometry.Offset(w * 0.2f, h * 0.55f), end = androidx.compose.ui.geometry.Offset(w * 0.8f, h)))
    }
}

@Composable
fun DiaryScreen(store: LocalStore) {
    var selectedKind by remember { mutableStateOf(TripKind.FISHING) }
    var entries by remember(store) { mutableStateOf(emptyList<TripEntry>()) }
    var showDialog by remember { mutableStateOf(false) }
    var loading by remember(store) { mutableStateOf(true) }
    var saving by remember(store) { mutableStateOf(false) }
    var readConfirmed by remember(store) { mutableStateOf(false) }
    var problem by remember(store) { mutableStateOf<String?>(null) }
    var refresh by remember(store) { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(store, refresh) {
        loading = true
        readConfirmed = false
        try {
            entries = withContext(Dispatchers.IO) { store.trips() }
            readConfirmed = true
            problem = null
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            problem = "Не удалось прочитать историю выездов. Исходные данные не изменены."
        } finally {
            loading = false
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        ScreenHeading("Мои выезды", "Истории, которые хочется сохранить")
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            TripKind.entries.forEach { kind ->
                FilterChip(selected = selectedKind == kind, onClick = { selectedKind = kind }, label = { Text(kind.label) }, leadingIcon = if (selectedKind == kind) ({ Icon(if (kind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain, null, Modifier.size(18.dp)) }) else null)
            }
        }
        Spacer(Modifier.height(18.dp))
        problem?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { refresh++ }, enabled = !loading && !saving) { Text("Перечитать историю") }
        }
        Button(onClick = { showDialog = true }, enabled = readConfirmed && !loading && !saving,
            modifier = Modifier.fillMaxWidth().height(DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) {
            Icon(Icons.Rounded.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Начать выезд", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
        val visibleEntries = entries.filter { it.kind == selectedKind }
        if (loading) {
            Text("Чтение локальной истории…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (!readConfirmed) {
            Text("История требует повторной проверки.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (visibleEntries.isEmpty()) {
            EmptyState(
                icon = if (selectedKind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain,
                title = "Пока здесь тихо",
                body = "Добавь первый выезд — и сохрани его название в своём дневнике."
            )
        } else {
            Text("ЗАПИСИ · ${visibleEntries.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            visibleEntries.forEach { entry ->
                TripCard(entry)
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
            }
        }
        Spacer(Modifier.height(18.dp))
    }
    if (showDialog) {
        AddTripDialog(
            selectedKind = selectedKind,
            saving = saving,
            onDismiss = { if (!saving) showDialog = false },
            onSave = { title, kind ->
                if (!saving && readConfirmed) {
                    saving = true
                    scope.launch {
                        try {
                            entries = withContext(Dispatchers.IO) { store.addTrip(title, kind) }
                            selectedKind = kind
                            showDialog = false
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // A commit may have changed memory/disk. No automatic retry.
                            readConfirmed = false
                            showDialog = false
                            problem = "Сохранение не подтверждено. Перечитай историю перед повтором."
                        } finally {
                            saving = false
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun ProfileScreen(
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenOfflineCenter: () -> Unit,
    onOpenBackupCenter: () -> Unit,
    regionField: @Composable () -> Unit = {},
    onOpenAppearance: (() -> Unit)? = null,
) {
    var showDataNotice by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showLicenses by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (showLicenses) DalveterLicensesDialog(onDismiss = { showLicenses = false })
    if (showDataNotice) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDataNotice = false },
            title = { ProfileDataNoticeTitle() },
            text = { ProfileDataNoticeContent() },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { showDataNotice = false }) { Text("Закрыть") } }
        )
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val narrowLargeText = maxWidth.value <= 400f &&
            androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f
        val colors = MaterialTheme.colorScheme
        val appearance = LocalDalveterAppearanceSettings.current
        val compactDensity = appearance.density == AppearanceDensity.COMPACT
        val premium = ru.dikora.app.ui.theme.isDalveterPremiumAppearance(appearance)
        val rowPadding = if (compactDensity) 12.dp else if (premium) 14.dp else DikoraTokens.spaceMedium
        val rounded = appearance.cardShape == AppearanceCardShape.ROUNDED
        val rowShape = if (rounded) RoundedCornerShape(24.dp) else if (premium) RoundedCornerShape(20.dp) else DikoraTokens.cardRadius
        val heroShape = if (rounded) RoundedCornerShape(32.dp) else if (premium) RoundedCornerShape(24.dp) else DikoraTokens.cardRadius
        val rowBacking = if (premium && colors.background.luminance() < 0.5f) colors.surfaceContainerHigh else colors.surface
        val softRim = colors.outlineVariant.copy(alpha = if (colors.background.luminance() < 0.5f) 0.30f else 0.14f)
        val panelDepth = if (premium) 3.dp else 1.dp
        val rowBadgeSize = if (premium) 48.dp else 44.dp
        val heroBadgeSize = if (premium) 52.dp else 48.dp
        val bodyStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp)
        val controlHeight = ru.dikora.app.ui.theme.dikoraControlHeightDp(
            androidx.compose.ui.platform.LocalDensity.current.fontScale).dp
        val finish = when (appearance.glassMode) {
            ru.dikora.app.data.appearance.AppearanceGlassMode.OFF -> ru.dikora.app.ui.theme.DalveterGlassFinish.OFF
            ru.dikora.app.data.appearance.AppearanceGlassMode.FROST -> ru.dikora.app.ui.theme.DalveterGlassFinish.FROST
            ru.dikora.app.data.appearance.AppearanceGlassMode.CLEAR -> ru.dikora.app.ui.theme.DalveterGlassFinish.CLEAR
        }
        val profileBadge: @Composable (String, androidx.compose.ui.unit.Dp, androidx.compose.ui.graphics.vector.ImageVector, DalveterIconKey?) -> Unit =
            { tag, badgeSize, icon, key ->
                // Decorative glass only, never on a privacy disclosure or text surface.
                ru.dikora.app.ui.theme.DalveterGlassChrome(
                    modifier = Modifier.size(badgeSize).testTag(tag),
                    shape = if (premium && appearance.basePalette != ru.dikora.app.data.appearance.AppearanceBasePalette.PEARL)
                        RoundedCornerShape(16.dp) else CircleShape,
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    outlineColor = colors.primary.copy(alpha = 0.20f),
                    effectsEnabled = true,
                    depth = ru.dikora.app.ui.theme.DalveterGlassDepth.BADGE,
                    backdropColor = rowBacking,
                    glassMode = finish,
                    intensity = appearance.glassIntensity,
                    softDecorativeRim = premium,
                ) {
                    val tint = androidx.compose.material3.LocalContentColor.current
                    val glyphModifier = Modifier.align(Alignment.Center)
                        .size(if (premium) { if (badgeSize == heroBadgeSize) 28.dp else 26.dp }
                            else if (badgeSize == 48.dp) 26.dp else DikoraTokens.iconMedium)
                    if (key != null) DalveterStyledIcon(key = key, contentDescription = null,
                        modifier = glyphModifier, tint = tint)
                    else Icon(icon, contentDescription = null, modifier = glyphModifier, tint = tint)
                }
            }
        val profileShortcut: @Composable (String, String, String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit) -> Unit =
            { tag, title, subtitle, icon, onClick ->
                Card(
                    onClick = onClick,
                    modifier = Modifier.fillMaxWidth().heightIn(min = controlHeight).testTag("profile-row-$tag"),
                    shape = rowShape,
                    colors = CardDefaults.cardColors(containerColor = rowBacking, contentColor = colors.onSurface),
                    border = BorderStroke(1.dp, if (premium) softRim else colors.outline),
                    elevation = CardDefaults.cardElevation(defaultElevation = panelDepth),
                ) {
                    if (narrowLargeText) {
                        // The icon and arrow are decorative; retain the full clickable card and
                        // give long Cyrillic words the available width instead of shrinking text.
                        Column(Modifier.fillMaxWidth().padding(rowPadding),
                            verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) {
                            if (premium) {
                                ProfilePremiumCompleteText(title, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), colors.onSurface)
                                ProfilePremiumCompleteText(subtitle, bodyStyle, colors.onSurfaceVariant)
                            } else {
                                ProfilePremiumCompleteText(title, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), colors.onSurface)
                                ProfilePremiumCompleteText(subtitle, MaterialTheme.typography.bodySmall, colors.onSurfaceVariant)
                            }
                        }
                    } else {
                        // Explicit opaque row backing makes the decorative glass backdrop known.
                        Row(
                            Modifier.fillMaxWidth().background(rowBacking).padding(rowPadding),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val key = when (icon) {
                                Icons.Rounded.Person -> DalveterIconKey.PROFILE
                                Icons.Rounded.Settings -> DalveterIconKey.SETTINGS
                                Icons.Rounded.Security -> DalveterIconKey.SAFETY
                                Icons.Rounded.CloudOff -> DalveterIconKey.OFFLINE
                                Icons.AutoMirrored.Rounded.MenuBook -> DalveterIconKey.BOOK
                                else -> null
                            }
                            profileBadge("profile-row-badge-$tag", rowBadgeSize, icon, key)
                            Column(
                                Modifier.padding(start = if (compactDensity) 8.dp else 12.dp).weight(1f),
                                verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight),
                            ) {
                                if (premium) {
                                    ProfilePremiumCompleteText(title, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), colors.onSurface)
                                    ProfilePremiumCompleteText(subtitle, bodyStyle, colors.onSurfaceVariant)
                                } else {
                                    ProfilePremiumCompleteText(title, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), colors.onSurface)
                                    ProfilePremiumCompleteText(subtitle, MaterialTheme.typography.bodySmall, colors.onSurfaceVariant)
                                }
                            }
                            // Both alignment anchors match; the row still owns every click.
                            Box(Modifier.size(rowBadgeSize), contentAlignment = Alignment.Center) {
                                ru.dikora.app.ui.theme.DikoraForwardChevron(
                                    modifier = Modifier.testTag("profile-row-chevron-$tag"),
                                    tint = if (premium) colors.primary else colors.onSurfaceVariant,
                                    backdropColor = rowBacking,
                                )
                            }
                        }
                    }
                }
            }
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = DikoraTokens.pageGutter, vertical = DikoraTokens.spaceSmall),
            verticalArrangement = Arrangement.spacedBy(if (premium && compactDensity) 6.dp else DikoraTokens.spaceSmall)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("profile-hero"),
                shape = heroShape,
                colors = CardDefaults.cardColors(containerColor = rowBacking, contentColor = colors.onSurface),
                border = BorderStroke(1.dp, if (premium) softRim else colors.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = panelDepth),
            ) {
                Row(
                    Modifier.fillMaxWidth().background(rowBacking).padding(rowPadding),
                    horizontalArrangement = Arrangement.spacedBy(if (compactDensity) 12.dp else DikoraTokens.spaceMedium),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!narrowLargeText) {
                        profileBadge("profile-hero-badge", heroBadgeSize, Icons.Rounded.Person, DalveterIconKey.PROFILE)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) {
                        if (premium) {
                            ProfilePremiumCompleteText("Профиль", MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                colors.onSurface, Modifier.semantics { heading() })
                            ProfilePremiumCompleteText("Личные данные, настройки и резервные копии", bodyStyle, colors.onSurfaceVariant)
                        } else {
                            ProfilePremiumCompleteText("Профиль", MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                colors.onSurface, Modifier.semantics { heading() })
                            ProfilePremiumCompleteText("Личные данные, настройки и резервные копии",
                                MaterialTheme.typography.bodyMedium, colors.onSurfaceVariant)
                        }
                    }
                }
            }
            SectionHeading("Личный кабинет")
            profileShortcut("account", "Мой профиль", "Имя, фото, интересы и видимость", Icons.Rounded.Person, onOpenCommunity)

            regionField()

            SectionHeading("Внешний вид")
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = rowShape,
                colors = CardDefaults.cardColors(containerColor = rowBacking, contentColor = colors.onSurface),
                border = BorderStroke(1.dp, if (premium) softRim else colors.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = panelDepth),
            ) {
                Row(
                    Modifier.fillMaxWidth().background(rowBacking)
                        .heightIn(min = controlHeight)
                        .toggleable(value = darkTheme, role = Role.Switch, onValueChange = onDarkThemeChange)
                        .testTag("profile-theme-toggle")
                        .padding(rowPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!narrowLargeText) {
                        profileBadge("profile-theme-badge", rowBadgeSize,
                            if (darkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode, null)
                    }
                    Column(Modifier.padding(horizontal = DikoraTokens.spaceSmall).weight(1f)) {
                        if (premium) {
                            ProfilePremiumCompleteText("Тёмная тема", MaterialTheme.typography.titleMedium, colors.onSurface)
                            ProfilePremiumCompleteText(if (darkTheme) "Включена" else "Выключена", bodyStyle, colors.onSurfaceVariant)
                        } else {
                            Text("Тёмная тема", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (darkTheme) "Включена" else "Выключена",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(checked = darkTheme, onCheckedChange = null)
                }
            }
            onOpenAppearance?.let { open ->
                profileShortcut("appearance", "Оформление", "Цвета, стекло, формы, значки, плотность и анимации", Icons.Rounded.Settings, open)
            }
            SectionHeading("Конфиденциальность")
            profileShortcut("data-access", "Данные и доступ", "Хранение, разрешения и сетевые запросы", Icons.Rounded.Security) { showDataNotice = true }
            profileShortcut("control", "Центр управления", "Приватность и диагностика хранилищ", Icons.Rounded.Settings, onOpenControlCenter)

            SectionHeading("Данные и офлайн")
            profileShortcut("offline", "Офлайн-центр", "Доступность модулей, данные и фотографии", Icons.Rounded.CloudOff, onOpenOfflineCenter)
            profileShortcut("backup", "Резервное копирование", "Создать или проверить архив", Icons.Rounded.CloudUpload, onOpenBackupCenter)
            if (premium) ProfilePremiumCompleteText("Доступность функций без сети и состояние локальных данных можно проверить в офлайн-центре. Архив помогает сохранить копию данных.", bodyStyle, colors.onSurfaceVariant)
            else Text("Доступность функций без сети и состояние локальных данных можно проверить в офлайн-центре. Архив помогает сохранить копию данных.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            SectionHeading("О приложении")
            profileShortcut("licenses", "Лицензии и авторство", "Шрифты, графика и открытые компоненты", Icons.AutoMirrored.Rounded.MenuBook) { showLicenses = true }
            val versionContent: @Composable () -> Unit = {
                Row(Modifier.fillMaxWidth().padding(if (premium) rowPadding else DikoraTokens.spaceMedium), verticalAlignment = Alignment.CenterVertically) {
                    DikoraNatureMark(Modifier.size(44.dp), MaterialTheme.colorScheme.primary)
                    Column(Modifier.padding(start = DikoraTokens.spaceSmall).weight(1f)) {
                        if (premium) {
                            ProfilePremiumCompleteText("DALVETER", MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), colors.onSurface)
                            ProfilePremiumCompleteText("Версия " + ru.dikora.app.BuildConfig.VERSION_NAME, bodyStyle, colors.onSurfaceVariant)
                        } else {
                            Text("DALVETER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Версия " + ru.dikora.app.BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (premium) Card(modifier = Modifier.fillMaxWidth(), shape = rowShape,
                colors = CardDefaults.cardColors(containerColor = rowBacking, contentColor = colors.onSurface),
                border = BorderStroke(1.dp, softRim), elevation = CardDefaults.cardElevation(defaultElevation = panelDepth)) {
                versionContent()
            } else DikoraCard { versionContent() }
        }
    }
}

/** Profile text measures its actual available width and full paragraph height;
 * legacy labels retain their exact prior typography, without squeezing or truncation. */
@Composable
private fun ProfilePremiumCompleteText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
        val measured = measurer.measure(androidx.compose.ui.text.AnnotatedString(text), style = style,
            constraints = androidx.compose.ui.unit.Constraints(maxWidth = widthPx))
        val lastBottom = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
        val minHeightPx = kotlin.math.ceil(maxOf(measured.size.height.toFloat(), measured.multiParagraph.height, lastBottom)).toInt()
        Text(text = text, style = style, color = color,
            modifier = modifier.fillMaxWidth().heightIn(min = with(density) { minHeightPx.toDp() + 2.dp }))
    }
}

@Composable
internal fun ProfileDataNoticeTitle() {
    Text("Данные и доступ", modifier = Modifier.semantics { heading() })
}

@Composable
internal fun ProfileDataNoticeContent() {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("На устройстве", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text("Дневник, места, снаряжение и планы сохраняются локально. Файлы, которые вы экспортировали, остаются в выбранной папке и после удаления приложения.")
        Text("Геолокация и карта", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text("Для точного положения нужен доступ к геолокации. Разрешение можно отозвать в настройках Android. При просмотре онлайн-карты OpenStreetMap получает IP-адрес и номера тайлов, по которым виден участок карты.")
        Text("Помощник и поиск", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text("В локальном режиме помощник обрабатывает вопросы на устройстве. Уже загруженная модель работает без сети. Её загрузка из приложения обращается к Hugging Face за файлом модели, не передавая переписку.")
        Text("Сетевой поиск отправляет текст запроса внешнему сервису. Если вы разрешили облачные ответы и указали личный API-ключ, помощник может отправить вопрос и ключ в OpenRouter, в том числе в автоматическом режиме. Не вводите личные данные и координаты.")
        Text("Подключение к оборудованию", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text("При включении CONNECT приложение отправляет токен на указанный вами сервер Traccar и получает позиции оборудования. Опрос можно остановить в разделе CONNECT.")
        Text("Передача и резервные копии", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text("Перед отправкой проверьте текст, фотографии и геометки. Доступ к файлу за пределами DALVETER зависит от выбранного приложения и получателя.")
    }
}

@Composable
private fun ScreenHeading(title: String, subtitle: String) {
    DikoraPageHeading(title, subtitle)
}

@Composable
private fun SectionHeading(title: String, caption: String = "") {
    DikoraSectionHeading(title = title, caption = caption)
}

@Composable
private fun FeatureRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
            Column(Modifier.padding(start = 13.dp).weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    DikoraEmptyState(icon = icon, title = title, body = body)
}

@Composable
private fun TripCard(entry: TripEntry) {
    DikoraCard {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) {
                Icon(if (entry.kind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain, null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.padding(start = 13.dp)) {
                Text(entry.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${entry.kind.label} · ${formatDate(entry.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FutureFeatureCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.padding(start = 13.dp).weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = DikoraTokens.subtleRadius, color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)) {
                Text("СКОРО", modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun AddTripDialog(selectedKind: TripKind, saving: Boolean, onDismiss: () -> Unit, onSave: (String, TripKind) -> Unit) {
    var title by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(selectedKind) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый выезд", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Выбери направление и дай записи название.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TripKind.entries.forEach { option ->
                        FilterChip(selected = kind == option, onClick = { kind = option }, enabled = !saving, label = { Text(option.label) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, enabled = !saving, label = { Text("Название выезда") }, placeholder = { Text("Например, выходные у озера") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = { if (title.isNotBlank() && !saving) onSave(title.trim(), kind) },
                enabled = title.isNotBlank() && !saving) { Text(if (saving) "Сохранение…" else "Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Отмена") } }
    )
}

private fun formatDate(millis: Long): String = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(millis))

private data class HomeModule(
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val onClick: () -> Unit,
    val asset: String
)

@Composable
private fun HomeFeatureTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    asset: String
) {
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 76.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = DikoraPalette.ForestGreen)
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 76.dp), contentAlignment = Alignment.BottomStart) {
            if (title == "Карта") HomeDecorativeContours(Modifier.matchParentSize())
            else DikoraAssetImage(asset, null, Modifier.matchParentSize(), shape = RoundedCornerShape(14.dp), maxEdge = 640)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(DikoraTokens.tileScrimColors)))
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val resource = when (title) {
                    "Карта" -> ru.dikora.app.R.drawable.ic_dalveter_map
                    "Знания" -> ru.dikora.app.R.drawable.ic_dalveter_book
                    "Снаряжение" -> ru.dikora.app.R.drawable.ic_dalveter_bag
                    "Планировщик" -> ru.dikora.app.R.drawable.ic_dalveter_calendar
                    "Дневник" -> ru.dikora.app.R.drawable.ic_dalveter_journal
                    else -> null
                }
                if (resource != null) Icon(androidx.compose.ui.res.painterResource(resource), contentDescription = null, modifier = Modifier.size(27.dp), tint = Color.White)
                else Icon(icon, contentDescription = null, modifier = Modifier.size(27.dp), tint = Color.White)
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White)
            }
        }
    }
}

@Composable
private fun TrailShortcutIcon(iconRes: Int, modifier: Modifier) {
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(iconRes),
        contentDescription = null,
        modifier = modifier,
    )
}

@Composable
private fun HomeShortcut(
    title: String,
    detail: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val content = if (emphasized) colors.onPrimaryContainer else colors.onSurface
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = DikoraTokens.controlRadius,
        colors = CardDefaults.cardColors(containerColor = if (emphasized) colors.primaryContainer else colors.surface),
        border = if (emphasized) null else BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (iconRes) {
                R.drawable.dv_trail3d_map, R.drawable.dv_trail3d_weather, R.drawable.dv_trail3d_field ->
                    TrailShortcutIcon(iconRes, Modifier.size(36.dp))
                else -> DalveterAssetIcon(iconRes, modifier = Modifier.size(22.dp),
                    tint = if (emphasized) content else colors.primary)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = content)
                Text(detail, style = MaterialTheme.typography.bodySmall,
                    color = if (emphasized) content else colors.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp), tint = content)
        }
    }
}

@Composable
private fun HomeQuickTile(title: String, iconRes: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = modifier.heightIn(min = 80.dp), shape = DikoraTokens.controlRadius,
        colors = CardDefaults.cardColors(containerColor = colors.surface), border = BorderStroke(1.dp, colors.outline)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DalveterAssetIcon(iconRes, modifier = Modifier.size(24.dp), tint = colors.primary)
            Text(title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun HomeReferenceRecommendation(title: String, detail: String, asset: String, urgent: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius,
        colors = CardDefaults.cardColors(containerColor = if (urgent) colors.errorContainer else colors.surface),
        border = BorderStroke(1.dp, if (urgent) colors.error.copy(alpha = 0.4f) else colors.outlineVariant)) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(6.dp)) {
            val showImage = ru.dikora.app.ui.theme.showDikoraRecommendationPhoto(maxWidth.value, androidx.compose.ui.platform.LocalDensity.current.fontScale)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            if (showImage) DikoraAssetImage(asset, null, Modifier.size(width = 76.dp, height = 60.dp), shape = RoundedCornerShape(9.dp), maxEdge = 320)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    color = if (urgent) colors.onErrorContainer else colors.onSurface)
                if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall,
                    color = if (urgent) colors.onErrorContainer else colors.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun HomeReferenceMini(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit, modifier: Modifier = Modifier, asset: Int? = null) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = modifier.heightIn(min = 64.dp), shape = DikoraTokens.controlRadius,
        colors = CardDefaults.cardColors(containerColor = colors.surface), border = BorderStroke(1.dp, colors.outline)) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (asset != null) ru.dikora.app.ui.theme.DalveterAssetIcon(asset, Modifier.size(24.dp), tint = colors.primary)
            else Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeReferencePlace(place: PlaceEntry, repository: PlaceRepository, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(11.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface), border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(4.dp)) {
            val file = place.photoFileNames.firstOrNull()?.let { runCatching { repository.photoFile(it) }.getOrNull() }
            PlacePhoto(file, Modifier.fillMaxWidth().height(64.dp))
            Column(Modifier.padding(4.dp)) {
                Text(place.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(if (place.isFavorite) "Избранное" else place.category.label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeSeasonTile(name: String, description: String, asset: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onClick, modifier = modifier.heightIn(min = 88.dp), shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = DikoraPalette.ForestGreen)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 88.dp), contentAlignment = Alignment.BottomStart) {
            DikoraAssetImage("images/dalveter/season_$asset.webp", null, Modifier.matchParentSize(),
                shape = RoundedCornerShape(10.dp), maxEdge = 160)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(DikoraTokens.tileScrimColors)))
            Column(Modifier.fillMaxWidth().padding(5.dp)) {
                Text(name, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = Color.White)
            }
        }
    }
}

/** Decorative contour illustration, never cartographic or navigational data. */
@Composable
private fun HomeDecorativeContours(modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier.background(Brush.horizontalGradient(listOf(Color(0xFF3B6552), Color(0xFF1F3D2E))))) {
        val w = size.width
        val h = size.height
        repeat(13) { index ->
            val t = index / 12f
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * (0.25f + t * 0.9f), -h * 0.05f)
                cubicTo(w * (0.12f + t * 0.72f), h * 0.30f, w * (0.94f + t * 0.18f), h * 0.17f, w * (0.60f + t * 0.45f), h * 0.55f)
                cubicTo(w * (0.32f + t * 0.72f), h * 0.86f, w * (1.0f + t * 0.45f), h * 0.76f, w * (0.8f + t * 0.56f), h * 1.07f)
            }
            drawPath(path, Color.White.copy(alpha = 0.12f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8.dp.toPx()))
        }
    }
}
