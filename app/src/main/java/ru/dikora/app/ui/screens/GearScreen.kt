package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.dvTestTag
import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterStyledIcon
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.dikoraControlHeightDp
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.ui.theme.DalveterGlassChrome
import ru.dikora.app.ui.theme.DalveterGlassDepth
import ru.dikora.app.ui.theme.DalveterGlassFinish
import ru.dikora.app.ui.theme.isDalveterPremiumAppearance
import ru.dikora.app.ui.theme.DikoraPrimaryButton
import ru.dikora.app.ui.theme.dikoraTileColumns
import ru.dikora.app.ui.theme.stackDikoraSection
import ru.dikora.app.ui.theme.DikoraSearchField
import ru.dikora.app.ui.theme.DikoraLoadingState
import ru.dikora.app.ui.theme.DikoraErrorState
import ru.dikora.app.ui.theme.DikoraIllustratedEmptyState
import ru.dikora.app.ui.theme.DikoraSecondaryButton

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearFavoriteStore
import ru.dikora.app.data.gear.GearMaintenanceEntry
import ru.dikora.app.data.gear.GearMaintenanceLoadResult
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.displayedGearMaintenanceDate
import ru.dikora.app.data.gear.gearMaintenanceUtcDay
import ru.dikora.app.data.gear.initialGearMaintenanceDate
import ru.dikora.app.data.gear.GearDraft
import ru.dikora.app.data.gear.parseGearCare
import ru.dikora.app.data.gear.parseGearUnsignedInput
import ru.dikora.app.data.gear.summarizeGearMass
import ru.dikora.app.data.gear.uniqueGearKitsById
import ru.dikora.app.data.gear.gearDueStatus
import ru.dikora.app.data.gear.requiresReview
import java.time.LocalDate
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearKitDraft
import ru.dikora.app.data.gear.GearKitStatus
import ru.dikora.app.ui.theme.StatusBadge
import ru.dikora.app.ui.theme.StatusBadgeTone
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.export.gearKitExportRecord
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.gear.GearSnapshot
import ru.dikora.app.data.gear.GearSort
import ru.dikora.app.data.gear.filterGear
import ru.dikora.app.data.gear.gearPage
import ru.dikora.app.data.gear.reviewGearAttention
import ru.dikora.app.data.gear.GearAttentionReason
import ru.dikora.app.data.gear.matchesGearKitSearch
import ru.dikora.app.data.gear.analyzeGearInventory
import ru.dikora.app.data.gear.summarizeGearValues
import ru.dikora.app.data.gear.formatGearRecordedValue
import ru.dikora.app.data.journal.JournalGearListResult
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerRepository
import java.io.File
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneOffset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun GearScreen(
    repository: GearRepository,
    favoriteStore: GearFavoriteStore,
    maintenanceStore: GearMaintenanceStore,
    plannerRepository: PlannerRepository,
    journalGearRepository: JournalGearRepository,
    onBack: () -> Unit,
    initialItemId: String? = null,
    onInitialItemConsumed: () -> Unit = {},
    initialKitId: String? = null,
    onInitialKitConsumed: () -> Unit = {},
    initialCreateRequest: Int = 0,
    onInitialCreateConsumed: () -> Unit = {},
    onOpenRelatedOuting: (String) -> Unit = {},
    onOpenRelatedPlans: (String) -> Unit = {}
) {
    var snapshot by remember(repository) { mutableStateOf<GearSnapshot?>(null) }
    var favoriteIds by remember(favoriteStore) { mutableStateOf<Set<String>>(emptySet()) }
    var favoriteError by remember(favoriteStore) { mutableStateOf<String?>(null) }
    var favoriteBusy by remember(favoriteStore) { mutableStateOf(false) }
    var favoriteRevision by remember(favoriteStore) { mutableStateOf(0L) }
    var maintenanceEntries by remember(maintenanceStore) { mutableStateOf<List<GearMaintenanceEntry>>(emptyList()) }
    var maintenanceError by remember(maintenanceStore) { mutableStateOf<String?>(null) }
    var plannerLoad by remember(plannerRepository) { mutableStateOf<PlannerLoadResult?>(null) }
    var journalGearLoad by remember(journalGearRepository) { mutableStateOf<JournalGearListResult?>(null) }
    var loadError by remember(repository) { mutableStateOf<String?>(null) }
    var loading by remember(repository) { mutableStateOf(true) }
    var photoBytes by remember(repository) { mutableStateOf<Long?>(null) }
    var showKits by rememberSaveable { mutableStateOf(false) }
    var initialKitQuery by rememberSaveable { mutableStateOf("") }
    var editingItemId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingItem = snapshot?.items?.singleOrNull { it.id == editingItemId }
    var creatingItem by rememberSaveable { mutableStateOf(false) }
    var selectedItemId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedItem = selectedItemId?.let { id -> snapshot?.items?.singleOrNull { it.id == id } }
    var editingKitId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingKit = snapshot?.kits?.singleOrNull { it.id == editingKitId }
    var creatingKit by rememberSaveable { mutableStateOf(false) }
    val kitDraftRetention = rememberGearKitDraftRetention()
    var deletingKit by remember { mutableStateOf<GearKit?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var direction by rememberSaveable { mutableStateOf<GearDirection?>(null) }
    var category by rememberSaveable { mutableStateOf<GearCategory?>(null) }
    var conditionFilter by rememberSaveable { mutableStateOf<GearCondition?>(null) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var recentlyAddedOnly by rememberSaveable { mutableStateOf(false) }
    var attentionOnly by rememberSaveable { mutableStateOf(false) }
    var groupByCategory by rememberSaveable { mutableStateOf(false) }
    var inventoryFiltersOpen by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf(GearSort.NAME) }
    var showSortMenu by remember { mutableStateOf(false) }
    var mutationInProgress by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var reloadGeneration by remember { mutableLongStateOf(0L) }

    fun reload() {
        val generation = ++reloadGeneration
        val favoriteAtStart = favoriteRevision
        loading = true
        scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    Triple(
                        repository.load() to runCatching { repository.photoBytes() }.getOrNull(),
                        runCatching { favoriteStore.load().getOrThrow() },
                        Triple(maintenanceStore.load(), plannerRepository.load(), journalGearRepository.loadAll())
                    )
                }
                if (generation != reloadGeneration) return@launch
                photoBytes = loaded.first.second
                if (favoriteAtStart == favoriteRevision && !favoriteBusy) {
                    loaded.second.onSuccess { favoriteIds = it; favoriteError = null }
                        .onFailure {
                            favoriteIds = emptySet()
                            favoriteError = it.message ?: "Не удалось прочитать избранное."
                            favoritesOnly = false
                        }
                }
                when (val history = loaded.third.first) {
                    is GearMaintenanceLoadResult.Success -> { maintenanceEntries = history.entries; maintenanceError = null }
                    is GearMaintenanceLoadResult.Failure -> maintenanceError = history.message
                }
                plannerLoad = loaded.third.second
                journalGearLoad = loaded.third.third
                when (val result = loaded.first.first) {
                    is GearLoadResult.Success -> {
                        snapshot = result.snapshot
                        loadError = null
                    }
                    is GearLoadResult.Failure -> loadError = result.message
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (generation == reloadGeneration) loadError = error.message ?: "Не удалось открыть DALVETER GEAR."
            } finally {
                if (generation == reloadGeneration) loading = false
            }
        }
    }

    fun toggleFavorite(itemId: String) {
        if (loading || favoriteBusy || favoriteError != null || loadError != null) return
        val expected = itemId in favoriteIds
        favoriteBusy = true
        favoriteRevision++
        scope.launch {
            try {
                withContext(Dispatchers.IO) { favoriteStore.setFavorite(itemId, !expected, expected) }
                    .onSuccess { favoriteIds = it; favoriteError = null }
                    .onFailure { favoriteIds = emptySet(); favoriteError = it.message ?: "Не удалось сохранить избранное."; favoritesOnly = false }
            } finally { favoriteBusy = false; favoriteRevision++ }
        }
    }

    fun runMutation(action: suspend () -> Unit, onSuccess: (() -> Unit)? = null) {
        if (mutationInProgress) return
        if (loading || loadError != null) {
            scope.launch { snackbar.showSnackbar("Сначала дождись успешного обновления каталога.") }
            return
        }
        mutationInProgress = true
        scope.launch {
            try {
                action()
                reload()
                onSuccess?.invoke()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                reload()
                snackbar.showSnackbar(error.message ?: "Не удалось сохранить изменения.")
            } finally {
                mutationInProgress = false
            }
        }
    }

    LaunchedEffect(repository) { reload() }
    LaunchedEffect(initialItemId, snapshot) {
        val targetId = initialItemId ?: return@LaunchedEffect
        val loaded = snapshot ?: return@LaunchedEffect
        selectedItemId = loaded.items.singleOrNull { it.id == targetId }?.id
        if (selectedItemId == null) snackbar.showSnackbar("Предмет GEAR не найден. Данные и связи не изменены.")
        onInitialItemConsumed()
    }
    LaunchedEffect(initialKitId, snapshot) {
        val targetId = initialKitId ?: return@LaunchedEffect
        val loaded = snapshot ?: return@LaunchedEffect
        val target = loaded.kits.singleOrNull { it.id == targetId }
        if (target == null) snackbar.showSnackbar("Комплект GEAR не найден. Данные не изменены.")
        else { showKits = true; initialKitQuery = target.name }
        onInitialKitConsumed()
    }
    LaunchedEffect(initialCreateRequest, snapshot, loadError) {
        if (initialCreateRequest > 0 && snapshot != null && loadError == null) {
            showKits = false
            editingItemId = null
            selectedItemId = null
            creatingItem = true
            onInitialCreateConsumed()
        }
    }

    val items = snapshot?.items.orEmpty()
    val kits = snapshot?.kits.orEmpty()
    val availableCategories = GearCategory.entries.filter { selected ->
        direction == null || selected.isAvailableFor(direction!!)
    }
    val reviewThrough = LocalDate.now().plusDays(30)
    val attention = remember(items, reviewThrough) { reviewGearAttention(items, items.map { it.id }, reviewThrough) }
    val attentionById = remember(attention) { attention.associateBy { it.id } }
    val filteredItems = remember(items, query, direction, category, sort, conditionFilter, favoritesOnly, favoriteIds) { filterGear(
        items = items,
        query = query,
        direction = direction,
        category = category,
        sort = sort,
        condition = conditionFilter,
        favoritesOnly = favoritesOnly,
        favoriteIds = favoriteIds
    ) }
    val recentThreshold = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
    val visibleItems = filteredItems.filter { (!recentlyAddedOnly || it.createdAt >= recentThreshold) && (!attentionOnly || it.id in attentionById) }

    val orderedItems = remember(visibleItems, groupByCategory) {
        if (groupByCategory) visibleItems.groupBy { it.category }.values.flatten() else visibleItems
    }
    var inventoryPage by rememberSaveable(query, direction, category, sort, conditionFilter, favoritesOnly, recentlyAddedOnly, attentionOnly, groupByCategory) { mutableStateOf(0) }
    val inventorySlice = remember(orderedItems, inventoryPage) { gearPage(orderedItems, inventoryPage) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Keep the Back anchor and inventory CTA outside the scroll area.
        // On small/large-text windows, the tabs and status scroll with content
        // so they cannot consume all available space above the primary action.
        val scrollControls = stackDikoraSection(maxWidth.value, LocalDensity.current.fontScale) || maxHeight < 480.dp
        // An independent decorative panel, never a photo of inventory or a
        // statement about equipment condition. Every noncanonical presentation
        // retains the exact previous controls and summary layout.
        val inventoryAppearance = LocalDalveterAppearanceSettings.current
        val inventoryColors = MaterialTheme.colorScheme
        val inventoryConfig = androidx.compose.ui.platform.LocalConfiguration.current
        val inventoryFont = LocalDensity.current.fontScale
        val inventorySwiss = if (ru.dikora.app.ui.theme.LocalDalveterVisualGrammar.current ==
            ru.dikora.app.ui.theme.DalveterVisualGrammar.SWISS)
            ru.dikora.app.ui.theme.resolveDalveterSwissPresentation(inventoryColors, inventoryAppearance) else null
        val inventoryArt = inventorySwiss?.takeIf {
            inventoryAppearance == ru.dikora.app.data.appearance.AppearanceSettings(
                basePalette = ru.dikora.app.data.appearance.AppearanceBasePalette.SWISS) &&
                !scrollControls && it.canvas == Color.White && it.panel.alpha == 1f && it.mutedInk.alpha == 1f &&
                inventoryColors.surface.alpha == 1f &&
                ru.dikora.app.ui.theme.dalveterSwissContrast(it.mutedInk, inventoryColors.surface) >= 4.5f &&
                inventoryConfig.screenWidthDp >= 390 && inventoryConfig.screenHeightDp >= 844 &&
                maxWidth >= 390.dp && maxHeight >= 680.dp &&
                inventoryFont.isFinite() && inventoryFont > 0f && inventoryFont <= 1.15f
        }
        val catalogControls: @Composable (Modifier) -> Unit = { modifier ->
            GearCatalogControls(
                showKits = showKits,
                itemsCount = items.size,
                kitsCount = kits.size,
                status = if (loading) "Обновление…" else if (loadError != null) "Каталог недоступен · изменения заблокированы" else "Локальный каталог",
                hasError = loadError != null,
                refreshEnabled = !loading && !mutationInProgress,
                onInventory = { showKits = false },
                onKits = { showKits = true },
                onRefresh = ::reload,
                modifier = modifier,
            )
        }
    Column(Modifier.fillMaxSize()) {
        DikoraModuleHeader(
            title = "Снаряжение",
            subtitle = "Личный каталог снаряжения",
            icon = Icons.Rounded.Backpack,
            onBack = onBack,
        )
        if (!scrollControls) catalogControls(Modifier.padding(horizontal = DikoraTokens.pageGutter))
        if (loading && snapshot == null) {
            if (scrollControls) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = DikoraTokens.pageGutter)) {
                    catalogControls(Modifier.fillMaxWidth())
                    DikoraLoadingState(label = "Открываем каталог")
                }
            } else {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { DikoraLoadingState(label = "Открываем каталог") }
            }
        } else if (loadError != null) {
            if (scrollControls) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = DikoraTokens.pageGutter)) {
                    catalogControls(Modifier.fillMaxWidth())
                    DikoraErrorState(loadError.orEmpty(), retryLabel = "Повторить чтение", onRetry = ::reload)
                }
            } else {
                Box(Modifier.weight(1f).fillMaxWidth().padding(DikoraTokens.pageGutter)) {
                    DikoraErrorState(loadError.orEmpty(), retryLabel = "Повторить чтение", onRetry = ::reload)
                }
            }
        } else if (showKits) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                GearKitsPanel(
                    kits = kits,
                    items = snapshot?.items.orEmpty(),
                    repository = repository,
                    onCreate = { creatingKit = true },
                    onEdit = { editingKitId = it.id },
                    onDelete = { deletingKit = it },
                    onCopy = { kit -> runMutation({ repository.saveKit(GearKitDraft(null, "${kit.name} — копия", kit.itemIds.toSet())).getOrThrow() }) },
                    onOpenRelatedPlans = onOpenRelatedPlans,
                    initialQuery = initialKitQuery,
                    headerContent = { if (scrollControls) catalogControls(Modifier.fillMaxWidth()) },
                )
            }
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
                if (scrollControls) catalogControls(Modifier.fillMaxWidth())
                val inventory = remember(snapshot, reviewThrough) { snapshot?.let { analyzeGearInventory(it, reviewThrough) } }
                if (inventory != null && !loading && loadError == null) {
                    GearPresentationCard(Modifier.fillMaxWidth().padding(top = DikoraTokens.spaceSmall)) {
                        Column(Modifier.padding(gearPanelPadding(DikoraTokens.spaceMedium)), verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                            GearSectionTitle("Мой инвентарь", R.drawable.dv_rework_backpack, MaterialTheme.colorScheme.surface, "gear-inventory-badge")
                            GearSummaryPair(
                                "Позиций: ${inventory.distinctItems} · Единиц: ${inventory.totalUnits}",
                                "Требуют ремонта: ${inventory.repairItems.size} · Изношены: ${inventory.wornItems.size}",
                                needsAttention = inventory.repairItems.isNotEmpty() || inventory.wornItems.isNotEmpty(),
                            )
                            if (inventory.excludedItemIds.isNotEmpty() || inventory.excludedKitIds.isNotEmpty()) {
                                Text("Исключено из итогов: предметов ${inventory.excludedItemIds.size}, комплектов ${inventory.excludedKitIds.size}. Проверьте неоднозначные или некорректные записи.",
                                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = conditionFilter == GearCondition.REPAIR,
                                    onClick = { conditionFilter = if (conditionFilter == GearCondition.REPAIR) null else GearCondition.REPAIR },
                                    modifier = Modifier.heightIn(min = DikoraTokens.touchTarget), label = { Text("Ремонт") })
                                FilterChip(selected = conditionFilter == GearCondition.WORN,
                                    onClick = { conditionFilter = if (conditionFilter == GearCondition.WORN) null else GearCondition.WORN },
                                    modifier = Modifier.heightIn(min = DikoraTokens.touchTarget), label = { Text("Износ") })
                                FilterChip(selected = attentionOnly, onClick = { attentionOnly = !attentionOnly },
                                    modifier = Modifier.heightIn(min = DikoraTokens.touchTarget), label = { Text("Проверить · ${attention.size}") })
                            }
                            if (attention.isNotEmpty()) Text("Сроки до ${reviewThrough.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))}, наличие и состояние.", style = MaterialTheme.typography.bodySmall)
                            Text("По сохранённым данным, не проверка исправности.", style = MaterialTheme.typography.bodySmall)
                            if (inventoryArt != null) {
                                Text("Иллюстрация · не фото снаряжения",
                                    modifier = Modifier.fillMaxWidth().dvTestTag("gear-swiss-inventory-photo-caption"),
                                    style = MaterialTheme.typography.bodySmall, color = inventoryArt.mutedInk)
                                ru.dikora.app.ui.theme.DikoraAssetImage(
                                    assetPath = "images/dalveter/themes-v2/wood.webp", contentDescription = null,
                                    modifier = Modifier.fillMaxWidth().height(88.dp).background(inventoryArt.panel)
                                        .dvTestTag("gear-swiss-inventory-photo"),
                                    contentScale = ContentScale.Crop,
                                    shape = androidx.compose.ui.graphics.RectangleShape, maxEdge = 384)
                            }
                        }
                    }
                }
                DikoraSearchField(
                    value = query,
                    onValueChange = { query = it },
                    label = "Название, бренд, модель, описание или заметки",
                    modifier = Modifier.padding(top = DikoraTokens.spaceSmall)
                )
                val filterCount = listOf(direction != null, category != null, conditionFilter != null, favoritesOnly, recentlyAddedOnly, attentionOnly).count { it }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                    Box(Modifier.heightIn(min = DikoraTokens.touchTarget), contentAlignment = Alignment.CenterStart) {
                        Text("Найдено: ${visibleItems.size} из ${items.size}", style = MaterialTheme.typography.labelLarge)
                    }
                    TextButton(onClick = { inventoryFiltersOpen = !inventoryFiltersOpen },
                        modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) {
                        Text((if (inventoryFiltersOpen) "Скрыть фильтры" else "Фильтры") + (if (filterCount > 0) " ($filterCount)" else ""))
                    }
                }
                if (inventoryFiltersOpen) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    FilterChip(selected = direction == null, onClick = { direction = null }, label = { Text("Все направления") })
                    GearDirection.entries.forEach { option ->
                        FilterChip(
                            selected = direction == option,
                            onClick = {
                                direction = if (direction == option) null else option
                                if (category != null && direction != null && !category!!.isAvailableFor(direction!!)) category = null
                            },
                            label = { Text(option.label) }
                        )
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    FilterChip(selected = category == null, onClick = { category = null }, label = { Text("Все категории") })
                    availableCategories.forEach { option ->
                        FilterChip(selected = category == option, onClick = { category = if (category == option) null else option }, label = { Text(option.label) })
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    FilterChip(selected = conditionFilter == null, onClick = { conditionFilter = null }, label = { Text("Все состояния") })
                    GearCondition.entries.forEach { option ->
                        FilterChip(selected = conditionFilter == option, onClick = { conditionFilter = if (conditionFilter == option) null else option }, label = { Text(option.label) })
                    }
                    FilterChip(selected = favoritesOnly, enabled = favoriteError == null && !loading && !favoriteBusy, onClick = { favoritesOnly = !favoritesOnly; if (favoritesOnly) recentlyAddedOnly = false }, label = { Text(if (favoriteError == null) "★ Избранное · ${items.count { it.id in favoriteIds }}" else "Избранное недоступно") })
                    FilterChip(selected = recentlyAddedOnly, onClick = { recentlyAddedOnly = !recentlyAddedOnly; if (recentlyAddedOnly) favoritesOnly = false }, label = { Text("Новые · ${items.count { it.createdAt >= recentThreshold }}") })
                }
                if (filterCount > 0) TextButton(onClick = {
                    direction = null; category = null; conditionFilter = null; favoritesOnly = false; recentlyAddedOnly = false; attentionOnly = false
                }) { Text("Сбросить фильтры") }
                }
                val premiumSummary = isDalveterPremiumAppearance(LocalDalveterAppearanceSettings.current)
                val summaryColors = MaterialTheme.colorScheme
                val summaryBackdrop = if (premiumSummary) summaryColors.surfaceContainerHigh else summaryColors.surfaceVariant
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    shape = gearPresentationShape(),
                    colors = CardDefaults.cardColors(containerColor = summaryBackdrop),
                    border = if (premiumSummary) null else BorderStroke(1.dp, summaryColors.outlineVariant),
                    elevation = if (premiumSummary) CardDefaults.cardElevation(defaultElevation = 1.dp) else CardDefaults.cardElevation(),
                ) {
                    Column(Modifier.padding(gearPanelPadding(12.dp)), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        GearSectionTitle("Сводка каталога", R.drawable.dv_rework_checklist, summaryBackdrop, "gear-catalogue-badge")
                        Text(
                            "${items.size} предметов · ${GearCategory.entries.count { c -> items.any { it.category == c } }} категорий · ${GearDirection.entries.count { d -> items.any { it.direction == d } }} направлений",
                            style = MaterialTheme.typography.bodySmall
                        )
                        val values = remember(items) { summarizeGearValues(items) }
                        val mass = remember(items) { summarizeGearMass(items) }
                        val today = LocalDate.now()
                        val upcoming = today.plusDays(30)
                        val dated = items.filter { gearDueStatus(it.care.expiresOn, today, upcoming).requiresReview() || gearDueStatus(it.care.serviceOn, today, upcoming).requiresReview() }
                        Text(
                            "${kits.size} комплектов · ${if (favoriteError == null && !loading) items.count { it.id in favoriteIds }.toString() else "?"} избранных · ${items.count { item -> kits.none { item.id in it.itemIds } }} без комплекта",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            if (values.pricedPositions == 0) "Нет известных сохранённых стоимостей"
                            else "Сумма сохранённых стоимостей: ${formatGearRecordedValue(values.knownCost)} · ${values.pricedPositions} поз.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("Известные записи: ${values.positions} поз. · ${values.units} шт. в наличии", style = MaterialTheme.typography.bodySmall)
                        Text("Известный вес инвентаря: ${mass.knownGrams} г · без полного веса: ${mass.unresolvedIds.size} поз.", style = MaterialTheme.typography.bodySmall)
                        if (dated.isNotEmpty()) Text("Проверить даты в ближайшие 30 дней или раньше: ${dated.size} поз.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        if (values.completeCost == null) Text("Сводка неполная: без стоимости ${values.unknownCostIds.size} поз.; исключено неоднозначных или некорректных записей ${values.excludedIds.size}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
                favoriteError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall); TextButton(onClick = ::reload, enabled = !loading && !favoriteBusy) { Text("Обновить избранное") } }
                maintenanceError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                    Box(Modifier.heightIn(min = DikoraTokens.touchTarget), contentAlignment = Alignment.CenterStart) {
                        Text("Найдено: ${visibleItems.size} из ${items.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilterChip(selected = groupByCategory, onClick = { groupByCategory = !groupByCategory },
                        modifier = Modifier.heightIn(min = DikoraTokens.touchTarget),
                        label = { Text(if (groupByCategory) "По категориям" else "Без групп") })
                    Box {
                        TextButton(onClick = { showSortMenu = true }, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { Text(sort.label) }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            GearSort.entries.forEach { option ->
                                DropdownMenuItem(text = { Text(option.label) }, onClick = { sort = option; showSortMenu = false })
                            }
                        }
                    }
                }
                if (items.isEmpty()) {
                    GearEmptyState(
                        title = "Инвентарь пока пуст",
                        body = "Добавь снаряжение, чтобы собрать комплект для следующего выезда. Записи хранятся на устройстве."
                    )
                } else if (visibleItems.isEmpty()) {
                    GearEmptyState(
                        title = "Ничего не найдено",
                        body = "Поиск или фильтры скрывают сохранённые предметы."
                    ) {
                        DikoraSecondaryButton(onClick = {
                            query = ""
                            direction = null
                            category = null
                            conditionFilter = null
                            favoritesOnly = false
                            recentlyAddedOnly = false
                            attentionOnly = false
                        }) { Text("Сбросить поиск и фильтры") }
                    }
                } else {
                    val sections: Map<GearCategory?, List<GearItem>> = if (groupByCategory) inventorySlice.rows.groupBy { it.category } else mapOf(null to inventorySlice.rows)
                    GearPageControls(inventorySlice.page, inventorySlice.pageCount) { inventoryPage = it }
                    sections.forEach { (section, sectionItems) ->
                        if (section != null) Text("${section.label} · на странице ${sectionItems.size}", modifier = Modifier.padding(top = 8.dp, bottom = 5.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        sectionItems.forEach { item ->
                            GearItemCard(
                                item = item,
                                repository = repository,
                                favorite = item.id in favoriteIds,
                                favoriteAvailable = favoriteError == null && !loading && !favoriteBusy,
                                attention = attentionById[item.id]?.reasons.orEmpty(),
                                onFavorite = { toggleFavorite(item.id) },
                                onClick = { selectedItemId = item.id }
                            )
                            Spacer(Modifier.height(DikoraTokens.spaceSmall))
                        }
                    }
                }
                Text(
                    photoBytes?.let { "Фото: ${formatBytes(it)} из 128 МБ" } ?: "Объём фотографий не проверен",
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DikoraPrimaryButton(
                onClick = { creatingItem = true },
                enabled = snapshot != null && loadError == null && !loading && !mutationInProgress,
                modifier = Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 10.dp)
                    .heightIn(min = DikoraTokens.touchTarget).dvTestTag("dv_gear_add"),
            ) {
                DalveterStyledIcon(DalveterIconKey.ADD, contentDescription = null)
                Spacer(Modifier.width(7.dp))
                Text("Добавить предмет", fontWeight = FontWeight.SemiBold)
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
    }

    if (creatingItem && snapshot != null && loadError == null) {
        GearItemEditorDialog(
            initial = null,
            repository = repository,
            kits = kits,
            initialKitIds = emptySet(),
            onDismiss = { creatingItem = false },
            onSave = { draft, selectedKitIds, newPhotoUri, onPhotoCopied ->
                runMutation({
                    val outcome = repository.saveItem(draft, selectedKitIds, newPhotoUri).getOrThrow()
                    onPhotoCopied()
                    if (outcome.photosLeftBehind > 0) snackbar.showSnackbar("Сохранено, но старое фото не удалось удалить из закрытого хранилища.")
                }) { creatingItem = false }
            }
        )
    }
    editingItem?.takeIf { loadError == null }?.let { item ->
        GearItemEditorDialog(
            initial = item,
            repository = repository,
            kits = kits,
            initialKitIds = uniqueGearKitsById(kits).filterValues { item.id in it.itemIds }.keys.toMutableSet(),
            onDismiss = { editingItemId = null },
            onSave = { draft, selectedKitIds, newPhotoUri, onPhotoCopied ->
                runMutation({
                    val outcome = repository.saveItem(draft, selectedKitIds, newPhotoUri).getOrThrow()
                    onPhotoCopied()
                    if (outcome.photosLeftBehind > 0) snackbar.showSnackbar("Сохранено, но старое фото не удалось удалить из закрытого хранилища.")
                }) { editingItemId = null }
            }
        )
    }
    if (editingItem == null && selectedItem != null && loadError == null) {
        val item = selectedItem
        val uniqueKits = uniqueGearKitsById(kits)
        GearItemDetailsDialog(
            item = item,
            kits = uniqueKits.values.filter { item.id in it.itemIds },
            repository = repository,
            favorite = item.id in favoriteIds,
            favoriteAvailable = favoriteError == null && !loading && !favoriteBusy,
            relatedPlans = (plannerLoad as? PlannerLoadResult.Success)?.plans.orEmpty().filter { plan ->
                plan.gearKitIds.any { kitId -> uniqueKits[kitId]?.itemIds?.contains(item.id) == true }
            },
            journalGearResult = journalGearLoad,
            maintenanceEntries = maintenanceEntries.filter { it.gearItemId == item.id },
            maintenanceLoadError = maintenanceError,
            maintenanceStore = maintenanceStore,
            onFavorite = { toggleFavorite(item.id) },
            onMaintenanceAdded = ::reload,
            onOpenRelatedPlans = onOpenRelatedPlans,
            onOpenRelatedOuting = onOpenRelatedOuting,
            onDismiss = { selectedItemId = null },
            onEdit = { editingItemId = item.id; selectedItemId = null },
            onDelete = { expected, expectedKits ->
                runMutation({
                    val result = repository.deleteItem(expected.id, expected, expectedKits).getOrThrow()
                    if (result.kitsUpdated.isNotEmpty()) {
                        snackbar.showSnackbar("Удалено из комплектов: ${result.kitsUpdated.joinToString()}")
                    }
                    if (result.photosLeftBehind > 0) snackbar.showSnackbar("Фото осталось в закрытом хранилище: не удалось удалить файл.")
                }) { selectedItemId = null }
            }
        )
    }
    kitDraftRetention.Content(GEAR_KIT_NEW_DRAFT_KEY, creatingKit && snapshot != null && loadError == null) {
        fun closeEditor() {
            kitDraftRetention.discard(GEAR_KIT_NEW_DRAFT_KEY)
            creatingKit = false
        }
        GearKitEditorDialog(
            initial = null,
            items = items,
            onDismiss = ::closeEditor,
            onSave = { draft -> runMutation({ repository.saveKit(draft).getOrThrow() }, ::closeEditor) }
        )
    }
    editingKitId?.let { id ->
        val draftKey = gearKitEditDraftKey(id)
        kitDraftRetention.Content(draftKey, editingKit != null && loadError == null) {
            val kit = checkNotNull(editingKit)
            fun closeEditor() {
                kitDraftRetention.discard(draftKey)
                editingKitId = null
            }
            GearKitEditorDialog(
                initial = kit,
                items = items,
                onDismiss = ::closeEditor,
                onSave = { draft -> runMutation({ repository.saveKit(draft).getOrThrow() }, ::closeEditor) }
            )
        }
    }
    deletingKit?.takeIf { loadError == null }?.let { kit ->
        AlertDialog(
            onDismissRequest = { deletingKit = null },
            title = { Text("Удалить комплект?") },
            text = {
                val related = (plannerLoad as? PlannerLoadResult.Success)?.plans.orEmpty().filter { kit.id in it.gearKitIds }
                Text(buildString {
                    append("Комплект «${kit.name}» будет удалён. Предметы останутся в общем инвентаре.")
                    if (related.isNotEmpty()) append("\n\nСсылки на него есть в планах: ${related.joinToString { it.title }}. Исторические снимки JOURNAL останутся без изменений.")
                })
            },
            confirmButton = {
                TextButton(onClick = {
                    runMutation({ repository.deleteKit(kit.id, kit).getOrThrow() }) { deletingKit = null }
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deletingKit = null }) { Text("Отмена") } }
        )
    }

}

/** Catalogue controls use the same commands and labels; their layout alone
 * changes to keep every control within the scrollable viewport. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun GearCatalogControls(
    showKits: Boolean,
    itemsCount: Int,
    kitsCount: Int,
    status: String,
    hasError: Boolean,
    refreshEnabled: Boolean,
    onInventory: () -> Unit,
    onKits: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale
        val swiss = ru.dikora.app.ui.theme.LocalDalveterVisualGrammar.current ==
            ru.dikora.app.ui.theme.DalveterVisualGrammar.SWISS
        val modeRole = if (swiss) Modifier.semantics { role = Role.Tab } else Modifier
        val modeGroup = if (swiss) Modifier.selectableGroup() else Modifier
        val sideBySide = dikoraTileColumns(maxWidth.value, fontScale, 2, 145f, 8f) == 2 && fontScale < 1.3f
        val inventoryTab: @Composable (Modifier) -> Unit = { tabModifier ->
            FilterChip(selected = !showKits, onClick = onInventory,
                modifier = tabModifier.heightIn(min = DikoraTokens.touchTarget).dvTestTag("dv_gear_inventory").then(modeRole),
                label = { Text("Инвентарь · $itemsCount") })
        }
        val kitsTab: @Composable (Modifier) -> Unit = { tabModifier ->
            FilterChip(selected = showKits, onClick = onKits,
                modifier = tabModifier.heightIn(min = DikoraTokens.touchTarget).dvTestTag("dv_gear_kits").then(modeRole),
                label = { Text("Комплекты · $kitsCount") })
        }
        Column(verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) {
            if (sideBySide) {
                Row(Modifier.fillMaxWidth().then(modeGroup), horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                    inventoryTab(Modifier.weight(1f))
                    kitsTab(Modifier.weight(1f))
                }
            } else {
                Column(Modifier.fillMaxWidth().then(modeGroup), verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) {
                    inventoryTab(Modifier.fillMaxWidth())
                    kitsTab(Modifier.fillMaxWidth())
                }
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                Box(Modifier.heightIn(min = DikoraTokens.touchTarget), contentAlignment = Alignment.CenterStart) {
                    Text(status, style = MaterialTheme.typography.labelMedium,
                        color = if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(enabled = refreshEnabled, onClick = onRefresh,
                    modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { Text("Обновить") }
            }
        }
    }
}

/** Gear catalogue styling only. Dense layout changes just interior padding, never hit minima.
 * Status, error, and action surfaces stay opaque, independently of decorative glass settings. */
@Composable
private fun gearPresentationShape(): androidx.compose.ui.graphics.Shape {
    val appearance = LocalDalveterAppearanceSettings.current
    return if (isDalveterPremiumAppearance(appearance)) {
        RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 32.dp else 24.dp)
    } else if (appearance.cardShape == AppearanceCardShape.ROUNDED) DikoraTokens.cardRadiusLarge
    else DikoraTokens.cardRadius
}

@Composable
private fun gearPanelPadding(normal: Dp): Dp =
    if (LocalDalveterAppearanceSettings.current.density == AppearanceDensity.COMPACT) normal - 2.dp else normal

@Composable
private fun GearPresentationCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val premium = isDalveterPremiumAppearance(LocalDalveterAppearanceSettings.current)
    Card(modifier = modifier, shape = gearPresentationShape(),
        colors = CardDefaults.cardColors(containerColor = colors.surface, contentColor = colors.onSurface),
        border = if (premium) null else BorderStroke(1.dp, colors.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = if (premium) 2.dp else 1.dp), content = content)
}

@Composable
private fun GearClickablePresentationCard(onClick: () -> Unit, modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = modifier.heightIn(min = dikoraControlHeightDp(LocalDensity.current.fontScale).dp),
        shape = gearPresentationShape(), colors = CardDefaults.cardColors(containerColor = colors.surface, contentColor = colors.onSurface),
        border = BorderStroke(1.dp, colors.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp), content = content)
}

/** Decorative premium icon only. Its explicit opaque backing follows the actual enclosing card. */
@Composable
private fun GearSectionTitle(title: String, iconRes: Int, backdropColor: Color, badgeTag: String) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val premium = isDalveterPremiumAppearance(appearance)
    val badge: @Composable (Modifier, Color) -> Unit = { modifier, tint ->
        if (iconRes == R.drawable.dv_rework_backpack) {
            DalveterStyledIcon(DalveterIconKey.NAV_OUTING, contentDescription = null, modifier = modifier, tint = tint)
        } else {
            // Specialized checklist artwork keeps its original resource.
            DalveterAssetIcon(iconRes, modifier = modifier, contentDescription = null, tint = tint)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
        if (premium) {
            val finish = when (appearance.glassMode) {
                AppearanceGlassMode.OFF -> DalveterGlassFinish.OFF
                AppearanceGlassMode.FROST -> DalveterGlassFinish.FROST
                AppearanceGlassMode.CLEAR -> DalveterGlassFinish.CLEAR
            }
            DalveterGlassChrome(modifier = Modifier.size(44.dp).dvTestTag(badgeTag),
                shape = RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 16.dp else 13.dp),
                containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
                outlineColor = colors.primary.copy(alpha = 0.18f), effectsEnabled = true,
                depth = DalveterGlassDepth.BADGE, backdropColor = backdropColor,
                glassMode = finish, intensity = appearance.glassIntensity) {
                badge(Modifier.align(Alignment.Center).size(24.dp), androidx.compose.material3.LocalContentColor.current)
            }
        } else {
            Surface(shape = DikoraTokens.controlRadius, color = colors.primaryContainer) {
                Box(Modifier.size(36.dp).dvTestTag(badgeTag), contentAlignment = Alignment.Center) {
                    badge(Modifier.size(22.dp), colors.onPrimaryContainer)
                }
            }
        }
        Text(title, modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GearSummaryPair(first: String, second: String, needsAttention: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale
        val sideBySide = dikoraTileColumns(maxWidth.value, fontScale, 2, 150f, 8f) == 2 && fontScale < 1.3f
        if (sideBySide) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                GearSummaryTile(first, false, Modifier.weight(1f).fillMaxHeight(), "gear-inventory-metric-total")
                GearSummaryTile(second, needsAttention, Modifier.weight(1f).fillMaxHeight(), "gear-inventory-metric-attention")
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                GearSummaryTile(first, false, Modifier.fillMaxWidth(), "gear-inventory-metric-total")
                GearSummaryTile(second, needsAttention, Modifier.fillMaxWidth(), "gear-inventory-metric-attention")
            }
        }
    }
}

@Composable
private fun GearSummaryTile(label: String, attention: Boolean, modifier: Modifier, tag: String) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val premium = isDalveterPremiumAppearance(appearance)
    val shape = if (premium) RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 20.dp else 14.dp)
        else DikoraTokens.controlRadius
    Surface(modifier = modifier.heightIn(min = 72.dp).dvTestTag(tag), shape = shape,
        color = if (attention) colors.tertiaryContainer else if (premium) colors.surfaceContainerHigh else colors.surfaceVariant,
        contentColor = if (attention) colors.onTertiaryContainer else colors.onSurfaceVariant) {
        Box(Modifier.padding(gearPanelPadding(12.dp)), contentAlignment = Alignment.CenterStart) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun GearKitsPanel(
    kits: List<GearKit>,
    items: List<GearItem>,
    repository: GearRepository,
    onCreate: () -> Unit,
    onEdit: (GearKit) -> Unit,
    onDelete: (GearKit) -> Unit,
    onCopy: (GearKit) -> Unit,
    onOpenRelatedPlans: (String) -> Unit,
    initialQuery: String = "",
    headerContent: @Composable () -> Unit = {},
) {
    var query by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    var customOnly by rememberSaveable { mutableStateOf(false) }
    var attentionOnly by rememberSaveable { mutableStateOf(false) }
    var loadKitId by rememberSaveable { mutableStateOf<String?>(null) }
    var compareKits by rememberSaveable { mutableStateOf(false) }
    val confirmedItems = remember(items) {
        items.distinct().groupBy { it.id }.mapNotNull { (id, rows) ->
            rows.singleOrNull()?.takeIf { id.isNotBlank() && it.quantity >= 0 }?.let { id to it }
        }.toMap()
    }
    val reviewThrough = LocalDate.now().plusDays(30)
    val healthById = remember(kits, items, reviewThrough) {
        analyzeGearInventory(GearSnapshot(items, kits), reviewThrough).kits.associateBy { it.kitId }
    }
    val attentionCount = kits.distinctBy { it.id }.count {
        healthById[it.id]?.status != GearKitStatus.NO_RECORDED_ISSUES
    }
    val filteredKits = remember(kits, customOnly, attentionOnly, healthById, confirmedItems, query) { kits.filter { kit ->
        (!customOnly || !kit.isBuiltIn) &&
            (!attentionOnly || healthById[kit.id]?.status != GearKitStatus.NO_RECORDED_ISSUES) &&
            matchesGearKitSearch(kit, confirmedItems, query)
    } }
    var kitPage by rememberSaveable(query, customOnly, attentionOnly) { mutableStateOf(0) }
    val kitSlice = remember(filteredKits, kitPage) { gearPage(filteredKits, kitPage) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        headerContent()
        GearPresentationCard(Modifier.fillMaxWidth().padding(vertical = DikoraTokens.spaceSmall)) {
            Column(Modifier.padding(gearPanelPadding(DikoraTokens.spaceMedium)), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GearSectionTitle("Готовность комплектов", R.drawable.dv_rework_checklist, MaterialTheme.colorScheme.surface, "gear-kits-badge")
                Text(
                    "Без отмеченных проблем: ${healthById.values.count { it.hasNoKnownConditionIssues }} · Проверить: $attentionCount",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text("По записям инвентаря. Перед выездом проверь вещи вручную.", style = MaterialTheme.typography.bodySmall)
            }
        }
        DikoraSecondaryButton(onClick = { compareKits = true }, enabled = kits.groupBy { it.id }.values.count { it.size == 1 && it[0].id.isNotBlank() } >= 2, modifier = Modifier.fillMaxWidth()) { Text("Сравнить два комплекта") }
        DikoraSearchField(value = query, onValueChange = { query = it }, label = "Найти комплект", modifier = Modifier.padding(bottom = 7.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = customOnly, onClick = { customOnly = !customOnly }, label = { Text("Мои комплекты") })
            FilterChip(selected = attentionOnly, onClick = { attentionOnly = !attentionOnly }, label = { Text("Требуют проверки") })
        }
        Text("Найдено комплектов: ${filteredKits.size} из ${kits.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
        GearPageControls(kitSlice.page, kitSlice.pageCount) { kitPage = it }
        kitSlice.rows.forEach { kit ->
            GearPresentationCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = gearPanelPadding(12.dp), vertical = gearPanelPadding(8.dp))) {
                    Surface(onClick = { onEdit(kit) }, color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget),
                        shape = DikoraTokens.controlRadius) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            DalveterAssetIcon(R.drawable.dv_rework_checklist, modifier = Modifier.size(24.dp),
                                contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.padding(start = 11.dp).weight(1f)) {
                                Text(kit.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                val health = healthById[kit.id]
                                val memberNames = kit.itemIds.distinct().mapNotNull { confirmedItems[it]?.name }
                                Text(if (kit.isBuiltIn) "Встроенный комплект" else "Мой комплект",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                when (health?.status) {
                                    GearKitStatus.NO_RECORDED_ISSUES -> StatusBadge("Нет отмеченных проблем", StatusBadgeTone.ACTIVE)
                                    GearKitStatus.NEEDS_ATTENTION -> StatusBadge("Требует проверки", StatusBadgeTone.WARNING)
                                    GearKitStatus.EMPTY -> StatusBadge("Нет предметов", StatusBadgeTone.COMPLETED)
                                    null -> StatusBadge("Данные требуют проверки", StatusBadgeTone.WARNING)
                                }
                                if (health != null && health.totalReferences > 0) {
                                    Text("Позиций без отмеченных проблем: ${health.knownIssueFreeReferences} из ${health.totalReferences}",
                                        style = MaterialTheme.typography.bodySmall)
                                    LinearProgressIndicator(
                                        progress = { health.knownIssueFreeReferences.toFloat() / health.totalReferences },
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                    )
                                    val issues = listOf(
                                        "Запись недоступна" to health.missingItemIds.size,
                                        "Нет в наличии" to health.outOfStockItemIds.size,
                                        "Ремонт" to health.repairItemIds.size,
                                        "Износ" to health.wornItemIds.size,
                                        "Сроки до 30 дней" to health.dateReviewItemIds.size
                                    ).filter { it.second > 0 }
                                    if (issues.isNotEmpty()) Text(
                                        issues.joinToString(" · ") { (label, count) -> "$label: $count" },
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (memberNames.isNotEmpty()) Text(memberNames.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    TextButton(onClick = { loadKitId = kit.id }, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { Text("Вес и комплектность") }
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                        LocalExportButton(request = ru.dikora.app.data.export.LocalExportRequest("GEAR", "KIT", kit.id, "GEAR-${kit.name}"))
                        TextButton(onClick = { onOpenRelatedPlans(kit.id) }, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { Text("Планы") }
                        TextButton(onClick = { onCopy(kit) }, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { Text("Копировать") }
                        if (!kit.isBuiltIn) {
                            TextButton(onClick = { onDelete(kit) }, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) {
                                DalveterAssetIcon(R.drawable.dv_action_trash, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text("Удалить", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
        }
        if (kits.isEmpty()) {
            GearEmptyState("Комплектов пока нет", "Собери первый комплект из предметов инвентаря.")
        } else if (filteredKits.isEmpty()) {
            GearEmptyState("Комплекты не найдены", "Поиск или фильтр скрывают сохранённые комплекты.") {
                DikoraSecondaryButton(onClick = {
                    query = ""
                    customOnly = false
                    attentionOnly = false
                }) { Text("Сбросить поиск и фильтры") }
            }
        }
        DikoraPrimaryButton(onClick = onCreate, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 20.dp)
            .heightIn(min = DikoraTokens.touchTarget).dvTestTag("dv_kit_add")) {
            DalveterStyledIcon(DalveterIconKey.ADD, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Создать комплект")
        }
    }
    if (compareKits) GearKitComparisonDialog(kits, items, onOpenKit = { kit ->
        compareKits = false
        onEdit(kit)
    }) { compareKits = false }
    kits.singleOrNull { it.id == loadKitId }?.let { kit ->
        GearPackCalculatorDialog(kit, items) { loadKitId = null }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun GearPageControls(page: Int, pageCount: Int, onPage: (Int) -> Unit) {
    if (pageCount <= 1) return
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(enabled = page > 0, onClick = { onPage(page - 1) },
            modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { Text("Назад") }
        Box(Modifier.heightIn(min = DikoraTokens.touchTarget), contentAlignment = Alignment.CenterStart) {
            Text("${page + 1} / $pageCount", style = MaterialTheme.typography.labelMedium)
        }
        TextButton(enabled = page + 1 < pageCount, onClick = { onPage(page + 1) },
            modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { Text("Далее") }
    }
}

@Composable
private fun GearItemCard(item: GearItem, repository: GearRepository, favorite: Boolean, favoriteAvailable: Boolean, attention: Set<GearAttentionReason>, onFavorite: () -> Unit, onClick: () -> Unit) {
    GearClickablePresentationCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(gearPanelPadding(12.dp))) {
            val fontScale = LocalDensity.current.fontScale
            val wide = dikoraTileColumns(maxWidth.value, fontScale, 2, 146f, 8f) == 2 && fontScale < 1.3f
            val picture: @Composable (Modifier) -> Unit = { photoModifier ->
                val illustration = if (item.photoFileName == null) gearIllustrations[item.name.trim().lowercase()] else null
                if (illustration != null) {
                    ru.dikora.app.ui.theme.DikoraAssetImage(illustration, null, photoModifier, androidx.compose.ui.layout.ContentScale.Fit, maxEdge = 256)
                } else GearPhotoThumb(item.photoFileName?.let { runCatching { repository.photoFile(it) }.getOrNull() }, photoModifier, item.category, previewEdge = 384)
            }
            val favoriteAction: @Composable () -> Unit = {
                IconButton(onClick = onFavorite, enabled = favoriteAvailable, modifier = Modifier.size(DikoraTokens.touchTarget)) {
                    Icon(
                        if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (!favoriteAvailable) "Избранное недоступно" else if (favorite) "Убрать из избранного" else "В избранное",
                        tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            val details: @Composable () -> Unit = {
                Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${item.category.label} · ${item.direction.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Text(
                    if (item.quantity == 0) "Нет в наличии · ${item.condition.label}" else "В наличии: ${item.quantity} · ${item.condition.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.quantity == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
                item.care.unitGrams?.let { Text("$it г / шт.", style = MaterialTheme.typography.bodySmall) }
                if (attention.isNotEmpty()) Text(attention.joinToString(" · ") { it.label }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                val brandModel = listOfNotNull(item.brand, item.model).joinToString(" · ")
                if (brandModel.isNotBlank()) Text(brandModel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (wide) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    picture(Modifier.size(76.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { details() }
                    favoriteAction()
                }
            } else {
                // In a narrow cell the metadata gets the full width instead of
                // being squeezed between the image and favorite hit target.
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        picture(Modifier.size(64.dp))
                        favoriteAction()
                    }
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) { details() }
                }
            }
        }
    }
}

@Composable
private fun GearEmptyState(title: String, body: String, action: (@Composable () -> Unit)? = null) = DikoraIllustratedEmptyState(
    title = title,
    body = body,
    assetPath = "visual/dv_state_empty_gear.webp",
    fallbackIcon = Icons.Rounded.Build,
    action = action
)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun GearItemDetailsDialog(
    item: GearItem,
    kits: List<GearKit>,
    repository: GearRepository,
    favorite: Boolean,
    favoriteAvailable: Boolean,
    relatedPlans: List<ru.dikora.app.data.planner.PlannerPlan>,
    journalGearResult: JournalGearListResult?,
    maintenanceEntries: List<GearMaintenanceEntry>,
    maintenanceLoadError: String?,
    maintenanceStore: GearMaintenanceStore,
    onFavorite: () -> Unit,
    onMaintenanceAdded: () -> Unit,
    onOpenRelatedPlans: (String) -> Unit,
    onOpenRelatedOuting: (String) -> Unit,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (GearItem, List<GearKit>) -> Unit
) {
    var deletionSnapshot by remember(item.id) { mutableStateOf<Pair<GearItem, List<GearKit>>?>(null) }
    var showMaintenanceEditor by rememberSaveable(item.id) { mutableStateOf(false) }
    var maintenanceSummary by rememberSaveable(item.id) { mutableStateOf("") }
    var maintenanceNotes by rememberSaveable(item.id) { mutableStateOf("") }
    var selectedMaintenanceDate by rememberSaveable(item.id) { mutableLongStateOf(0L) }
    var showMaintenanceDatePicker by rememberSaveable(item.id) { mutableStateOf(false) }
    var maintenanceSaveError by rememberSaveable(item.id) { mutableStateOf<String?>(null) }
    var maintenanceAttemptId by rememberSaveable(item.id) { mutableStateOf<String?>(null) }
    var maintenanceSaving by remember(item.id) { mutableStateOf(false) }
    val relatedOutingIds = remember(journalGearResult, item.id) {
        (journalGearResult as? JournalGearListResult.Success)?.records.orEmpty().entries
            .filter { (key, record) -> key == record.outingId && key.isNotBlank() &&
                (record.items.any { it.id == item.id } || record.kit?.items?.any { it.id == item.id } == true) }
            .map { it.key }.sorted()
    }
    var visibleHistoryCount by remember(item.id, journalGearResult) { mutableStateOf(30) }
    val maintenanceScope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                IconButton(onClick = onFavorite, enabled = favoriteAvailable) {
                    Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = if (!favoriteAvailable) "Избранное недоступно" else if (favorite) "Убрать из избранного" else "В избранное")
                }
                IconButton(onClick = onEdit) { DalveterAssetIcon(R.drawable.dv_action_edit, contentDescription = "Редактировать") }
            }
        },
        text = {
            Column(Modifier.heightIn(max = 570.dp).verticalScroll(rememberScrollState())) {
                item.photoFileName?.let { GearPhotoThumb(runCatching { repository.photoFile(it) }.getOrNull(), Modifier.fillMaxWidth().height(190.dp)) }
                Text("${item.category.label} · ${item.direction.label}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                GearDetailLine("Состояние", item.condition.label)
                GearDetailLine("Количество", "${item.quantity} шт.")
                GearDetailLine("Вес одной единицы", item.care.unitGrams?.let { "$it г" } ?: "Не указан")
                GearDetailLine("Срок годности (дата)", item.care.expiresOn?.toString() ?: "Не указан")
                GearDetailLine("Следующее обслуживание", item.care.serviceOn?.toString() ?: "Не указано")
                val today = LocalDate.now()
                if (gearDueStatus(item.care.expiresOn, today, today).requiresReview() || gearDueStatus(item.care.serviceOn, today, today).requiresReview()) {
                    Text("Проверьте указанные даты перед использованием.", color = MaterialTheme.colorScheme.error)
                }
                item.brand?.let { GearDetailLine("Бренд", it) }
                item.model?.let { GearDetailLine("Модель", it) }
                item.purchasedAt?.let { GearDetailLine("Дата покупки", formatGearDate(it)) }
                item.cost?.let { GearDetailLine("Стоимость", formatCost(it)) }
                if (item.description.isNotBlank()) GearDetailLine("Описание", item.description)
                if (item.notes.isNotBlank()) GearDetailLine("Заметки", item.notes)
                GearDetailLine("Добавлено", formatGearDate(item.createdAt))
                GearDetailLine("Изменено", formatGearDate(item.updatedAt))
                if (kits.isNotEmpty()) GearDetailLine("Комплекты", kits.joinToString { it.name })
                if (relatedPlans.isNotEmpty()) {
                    Text("Связанные планы", modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    relatedPlans.forEach { plan ->
                        TextButton(onClick = { onOpenRelatedPlans(kits.firstOrNull { it.id in plan.gearKitIds }?.id.orEmpty()) }) {
                            Text("${plan.title} · ${plan.status.label}", maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Text("Отметки в исторических выездах JOURNAL", modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                when (journalGearResult) {
                    null -> Text("Загружаем локальную историю GEAR…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    is JournalGearListResult.Failure -> Text("История использования недоступна: ${journalGearResult.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    is JournalGearListResult.Success -> if (relatedOutingIds.isEmpty()) {
                        Text("Предмет не найден в сохранённых снимках выездов. Это не доказывает, что он не использовался.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("Предмет явно отмечен в ${relatedOutingIds.size} исторических снимке(ах). Это отметка JOURNAL, не автоматическое распознавание использования.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        relatedOutingIds.take(visibleHistoryCount).forEach { outingId ->
                            TextButton(onClick = { onOpenRelatedOuting(outingId) }) { Text("Открыть выезд · ${outingId.take(12)}…") }
                        }
                        if (visibleHistoryCount < relatedOutingIds.size) {
                            TextButton(onClick = { visibleHistoryCount += 30 }) { Text("Показать ещё (${relatedOutingIds.size - visibleHistoryCount})") }
                        }
                    }
                }
                Text("Обслуживание", modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                when {
                    maintenanceLoadError != null -> Text("История обслуживания недоступна: $maintenanceLoadError", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    maintenanceEntries.isEmpty() -> Text("В локальном журнале нет событий обслуживания.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> maintenanceEntries.forEach { entry ->
                        GearDetailLine(formatGearMaintenanceDate(entry.performedAt), entry.summary + if (entry.notes.isBlank()) "" else "\n${entry.notes}")
                    }
                }
                maintenanceSaveError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                OutlinedButton(onClick = { showMaintenanceEditor = true }, enabled = maintenanceLoadError == null, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    DalveterAssetIcon(R.drawable.dv_action_add, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Добавить событие обслуживания")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
        dismissButton = {
            TextButton(onClick = { deletionSnapshot = item to kits.toList() }) {
                DalveterAssetIcon(R.drawable.dv_action_trash, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text("Удалить", color = MaterialTheme.colorScheme.error)
            }
        }
    )
    if (showMaintenanceEditor) {
        val maintenanceDate = selectedMaintenanceDate.takeIf { it != 0L }
            ?: initialGearMaintenanceDate(System.currentTimeMillis())
        AlertDialog(
            onDismissRequest = { showMaintenanceEditor = false },
            title = { Text("Записать обслуживание") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Добавляется только новое подтверждённое событие. Заметки предмета не превращаются в историю.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { showMaintenanceDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                        DalveterAssetIcon(R.drawable.dv_action_calendar, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Дата: ${formatGearMaintenanceDate(maintenanceDate)}")
                    }
                    OutlinedTextField(value = maintenanceSummary, onValueChange = { maintenanceSummary = it }, label = { Text("Что сделано *") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    OutlinedTextField(value = maintenanceNotes, onValueChange = { maintenanceNotes = it }, label = { Text("Дополнительные заметки") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    maintenanceSaveError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(enabled = maintenanceSummary.isNotBlank() && !maintenanceSaving, onClick = {
                    val normalizedDate = gearMaintenanceUtcDay(maintenanceDate)
                    selectedMaintenanceDate = normalizedDate
                    val summary = maintenanceSummary
                    val notes = maintenanceNotes
                    val attempt = maintenanceAttemptId?.let { java.util.UUID.fromString(it) }
                        ?: java.util.UUID.randomUUID().also { maintenanceAttemptId = it.toString() }
                    maintenanceSaving = true
                    maintenanceScope.launch {
                        val result = withContext(Dispatchers.IO) { maintenanceStore.add(item.id, normalizedDate, summary, notes, attempt) }
                        result.onSuccess {
                            maintenanceSummary = ""
                            maintenanceNotes = ""
                            selectedMaintenanceDate = 0L
                            maintenanceSaveError = null
                            maintenanceAttemptId = null
                            showMaintenanceEditor = false
                            onMaintenanceAdded()
                        }.onFailure { maintenanceSaveError = it.message ?: "Не удалось сохранить событие обслуживания." }
                        maintenanceSaving = false
                    }
                }) { Text(if (maintenanceSaving) "Сохраняем…" else "Сохранить событие") }
            },
            dismissButton = { TextButton(onClick = { showMaintenanceEditor = false }) { Text("Отмена") } }
        )
        if (showMaintenanceDatePicker) {
            val picker = rememberDatePickerState(initialSelectedDateMillis = maintenanceDate)
            DatePickerDialog(
                onDismissRequest = { showMaintenanceDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        picker.selectedDateMillis?.let { selectedMaintenanceDate = it }
                        showMaintenanceDatePicker = false
                    }) { Text("Готово") }
                },
                dismissButton = { TextButton(onClick = { showMaintenanceDatePicker = false }) { Text("Отмена") } }
            ) { DatePicker(state = picker) }
        }
    }
    deletionSnapshot?.let { (expected, expectedKits) ->
        AlertDialog(
            onDismissRequest = { deletionSnapshot = null },
            title = { Text("Удалить предмет?") },
            text = {
                Text(if (expectedKits.isEmpty()) "Предмет будет удалён из инвентаря. Это действие нельзя отменить. Фото удалится только если больше нигде не используется. Сохранённые снимки JOURNAL останутся без изменений."
                else "Предмет входит в ${expectedKits.size} комплект(а): ${expectedKits.joinToString { it.name }}. Он будет удалён из комплектов и инвентаря; фото удалится только если больше нигде не используется. Сохранённые снимки JOURNAL останутся без изменений.")
            },
            confirmButton = {
                TextButton(onClick = { deletionSnapshot = null; onDelete(expected, expectedKits) }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deletionSnapshot = null }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun GearDetailLine(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GearItemEditorDialog(
    initial: GearItem?,
    repository: GearRepository,
    kits: List<GearKit>,
    initialKitIds: Set<String>,
    onDismiss: () -> Unit,
    onSave: (GearDraft, Set<String>, Uri?, () -> Unit) -> Unit
) {
    val expectedUpdatedAt = rememberSaveable(initial?.id) { initial?.updatedAt ?: 0L }.takeIf { it > 0L }
    val expectedMembership = rememberSaveable(initial?.id, saver = listSaver<Set<String>, String>(
        save = { it.toList() }, restore = { it.toSet() })) { initialKitIds }
    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var direction by rememberSaveable(initial?.id) { mutableStateOf(initial?.direction ?: GearDirection.FISHING) }
    var category by rememberSaveable(initial?.id) { mutableStateOf(initial?.category ?: GearCategory.RODS) }
    var brand by rememberSaveable(initial?.id) { mutableStateOf(initial?.brand.orEmpty()) }
    var model by rememberSaveable(initial?.id) { mutableStateOf(initial?.model.orEmpty()) }
    var condition by rememberSaveable(initial?.id) { mutableStateOf(initial?.condition ?: GearCondition.GOOD) }
    val originalCostText = remember(initial?.cost) {
        initial?.cost?.let { BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() }.orEmpty()
    }
    var costText by rememberSaveable(initial?.id) { mutableStateOf(originalCostText) }
    var quantityText by rememberSaveable(initial?.id) { mutableStateOf(initial?.quantity?.toString() ?: "1") }
    var massText by rememberSaveable(initial?.id) { mutableStateOf(initial?.care?.unitGrams?.toString().orEmpty()) }
    var expiryText by rememberSaveable(initial?.id) { mutableStateOf(initial?.care?.expiresOn?.toString().orEmpty()) }
    var serviceText by rememberSaveable(initial?.id) { mutableStateOf(initial?.care?.serviceOn?.toString().orEmpty()) }
    var description by rememberSaveable(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var notes by rememberSaveable(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }
    var purchasedAt by rememberSaveable(initial?.id) { mutableStateOf(initial?.purchasedAt) }
    var showPurchaseDate by rememberSaveable { mutableStateOf(false) }
    var photoUri by rememberSaveable(initial?.id) { mutableStateOf<Uri?>(null) }
    var photoRemoved by rememberSaveable(initial?.id) { mutableStateOf(false) }
    var selectedKitIds by rememberSaveable(initial?.id, stateSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })) { mutableStateOf(initialKitIds) }
    val resolver = androidx.compose.ui.platform.LocalContext.current.contentResolver
    var ownsPhotoGrant by rememberSaveable(initial?.id) { mutableStateOf(false) }
    fun releasePhotoGrant() {
        val uri = photoUri
        if (ownsPhotoGrant && uri != null) {
            runCatching { resolver.releasePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        ownsPhotoGrant = false
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            if (uri != photoUri) {
                releasePhotoGrant()
                val alreadyGranted = resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
                ownsPhotoGrant = !alreadyGranted && runCatching {
                    resolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }.isSuccess
            }
            photoUri = uri
            photoRemoved = false
        }
    }
    val availableCategories = GearCategory.entries.filter { it.isAvailableFor(direction) }
    // Preserve stored values exactly when the field was not changed, including older long decimals.
    val parsedCost = if (costText == originalCostText) initial?.cost else parseGearEditorCost(costText)
    val costError = costText.isNotEmpty() && parsedCost == null
    val quantity = parseGearUnsignedInput(quantityText, 10, Int.MAX_VALUE.toLong())
        ?.toInt()?.takeIf { it >= 0 }
    val care = parseGearCare(massText, expiryText, serviceText)
    val valid = care != null && name.isNotBlank() && !costError && quantity != null

    AlertDialog(
        onDismissRequest = { releasePhotoGrant(); onDismiss() },
        title = { Text(if (initial == null) "Новое снаряжение" else "Изменить предмет", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 590.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Название *") }, singleLine = true, modifier = Modifier.fillMaxWidth().dvTestTag("dv_gear_name"))
                Text("Направление", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GearDirection.entries.forEach { option ->
                        FilterChip(
                            selected = direction == option,
                            onClick = {
                                direction = option
                                if (!category.isAvailableFor(option)) category = GearCategory.entries.first { it.isAvailableFor(option) }
                            },
                            label = { Text(option.label) }
                        )
                    }
                }
                Text("Категория", style = MaterialTheme.typography.labelMedium)
                Column {
                    availableCategories.chunked(2).forEach { row ->
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { option ->
                                FilterChip(
                                    selected = category == option,
                                    onClick = { category = option },
                                    label = { Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Бренд (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Модель (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Состояние", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GearCondition.entries.forEach { option -> FilterChip(selected = condition == option, onClick = { condition = option }, label = { Text(option.label) }) }
                }
                OutlinedTextField(
                    value = quantityText,
                    // Retain invalid characters and one overflow digit so paste cannot become a different count.
                    onValueChange = { value -> quantityText = value.take(11) },
                    label = { Text("Количество *") },
                    isError = quantity == null || quantity == 0,
                    supportingText = if (quantity == null) {
                        { Text("Введите целое число от 0 до 2 147 483 647 без знаков и дробной части.") }
                    } else if (quantity == 0) {
                        { Text("0 — нет в наличии") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = costText,
                    // Keep malformed input intact and retain one overflow character so an overlong paste cannot become valid.
                    onValueChange = { value -> costText = value.take(MAX_GEAR_COST_INPUT_LENGTH + 1) },
                    label = { Text("Стоимость (необязательно)") },
                    isError = costError,
                    supportingText = if (costError) {
                        { Text("Укажите неотрицательное число (до $MAX_GEAR_COST_INPUT_LENGTH знаков), с точкой или запятой.") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(massText, { massText = it }, label = { Text("Вес одной единицы, г") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(expiryText, { expiryText = it }, label = { Text("Срок годности, ГГГГ-ММ-ДД") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(serviceText, { serviceText = it }, label = { Text("Обслуживание, ГГГГ-ММ-ДД") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Поля необязательны. Укажите даты по маркировке или своему графику обслуживания.", style = MaterialTheme.typography.bodySmall)
                if (care == null) Text("Проверьте целый вес в граммах и календарные даты.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { showPurchaseDate = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    DalveterAssetIcon(R.drawable.dv_action_calendar, contentDescription = null); Spacer(Modifier.width(7.dp)); Text(purchasedAt?.let { "Покупка: ${formatGearDate(it)}" } ?: "Указать дату покупки")
                }
                if (purchasedAt != null) TextButton(onClick = { purchasedAt = null }) { Text("Убрать дату покупки") }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Описание") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Заметки") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
                GearPhotoThumb(
                    if (photoUri != null || photoRemoved) null else initial?.photoFileName?.let { runCatching { repository.photoFile(it) }.getOrNull() },
                    Modifier.fillMaxWidth().height(160.dp), category
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { photoPicker.launch(arrayOf("image/*")) }) { Icon(Icons.Rounded.Image, null); Text(if (photoUri == null) "Выбрать фото" else "Заменить выбранное фото") }
                    if (initial?.photoFileName != null || photoUri != null) TextButton(onClick = { releasePhotoGrant(); photoUri = null; photoRemoved = true }) { Text("Убрать") }
                }
                photoUri?.let { Text("Фото выбрано; оно будет скопировано в закрытое хранилище при сохранении.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text("До 8 МБ на фото, 128 МБ суммарно. Файлы сохраняются приватно.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (kits.isNotEmpty()) {
                    Text("Добавить в комплекты", style = MaterialTheme.typography.labelMedium)
                    kits.forEach { kit ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = kit.id in selectedKitIds, onCheckedChange = { checked ->
                                selectedKitIds = if (checked) selectedKitIds + kit.id else selectedKitIds - kit.id
                            })
                            Text(kit.name, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                modifier = Modifier.dvTestTag("dv_gear_save"),
                onClick = {
                    val draft = GearDraft(
                        id = initial?.id,
                        name = name,
                        category = category,
                        direction = direction,
                        photoFileName = if (photoRemoved) null else initial?.photoFileName,
                        brand = brand,
                        model = model,
                        purchasedAt = purchasedAt,
                        condition = condition,
                        cost = parsedCost,
                        quantity = quantity!!,
                        description = description,
                        notes = notes,
                        expectedUpdatedAt = expectedUpdatedAt,
                        expectedKitIds = expectedMembership.takeIf { initial != null },
                        care = care!!
                    )
                    onSave(draft, selectedKitIds, photoUri, ::releasePhotoGrant)
                }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = { releasePhotoGrant(); onDismiss() }) { Text("Отмена") } }
    )
    if (showPurchaseDate) {
        val initialMillis = purchasedAt?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
        val picker = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPurchaseDate = false },
            confirmButton = {
                TextButton(onClick = {
                    purchasedAt = picker.selectedDateMillis?.let { selected ->
                        Instant.ofEpochMilli(selected).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    }
                    showPurchaseDate = false
                }) { Text("Готово") }
            },
            dismissButton = { TextButton(onClick = { showPurchaseDate = false }) { Text("Отмена") } }
        ) { DatePicker(state = picker) }
    }
}

@Composable
private fun GearKitEditorDialog(
    initial: GearKit?,
    items: List<GearItem>,
    onDismiss: () -> Unit,
    onSave: (GearKitDraft) -> Unit
) {
    val draft = rememberGearKitEditorDraft(initial)
    val expectedToken = draft.expectedToken
    var name by draft.name
    var selectedItemIds by draft.selectedItemIds
    val selectableItems = remember(items) { items.groupBy { it.id }.values.mapNotNull { rows -> rows.singleOrNull()?.takeIf { it.id.isNotBlank() } } }
    val missingSelectedIds = selectedItemIds - selectableItems.mapTo(hashSetOf()) { it.id }
    var itemQuery by rememberSaveable(initial?.id) { mutableStateOf("") }
    var itemPage by rememberSaveable(itemQuery) { mutableStateOf(0) }
    val matches = remember(selectableItems, itemQuery) { filterGear(selectableItems, query = itemQuery) }
    val itemSlice = remember(matches, itemPage) { gearPage(matches, itemPage) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый комплект" else "${initial.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 550.dp).verticalScroll(rememberScrollState())) {
                if (initial?.isBuiltIn != true) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Название комплекта *") }, singleLine = true, modifier = Modifier.fillMaxWidth().dvTestTag("dv_kit_name"))
                } else {
                    Text("Встроенный комплект. Предметы можно свободно добавлять и убирать.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                Text("Выбрано позиций: ${selectedItemIds.size}", style = MaterialTheme.typography.titleSmall)
                if (missingSelectedIds.isNotEmpty()) {
                    Text("Недоступные записи: ${missingSelectedIds.size}. Проверь их перед сохранением.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { selectedItemIds = selectedItemIds - missingSelectedIds }) {
                        Text("Убрать недоступные ссылки из комплекта")
                    }
                }
                DikoraSearchField(value = itemQuery, onValueChange = { itemQuery = it }, label = "Найти предмет", modifier = Modifier.fillMaxWidth())
                GearPageControls(itemSlice.page, itemSlice.pageCount) { itemPage = it }
                if (items.isEmpty()) {
                    Text("Сначала добавь предметы в общий инвентарь.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (matches.isEmpty()) {
                    Text("По этому запросу ничего не найдено.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else itemSlice.rows.forEach { item ->
                    GearKitInventoryCandidateRow(item, selected = item.id in selectedItemIds) { checked ->
                        selectedItemIds = if (checked) selectedItemIds + item.id else selectedItemIds - item.id
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = (initial?.isBuiltIn == true || name.isNotBlank()) && missingSelectedIds.isEmpty(),
                modifier = Modifier.dvTestTag("dv_kit_save"),
                onClick = { onSave(GearKitDraft(initial?.id, if (initial?.isBuiltIn == true) initial.name else name, selectedItemIds, expectedToken)) }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun GearPhotoThumb(file: File?, modifier: Modifier = Modifier, category: GearCategory? = null, previewEdge: Int = 1400) {
    val preview = localPreviewState(file, previewEdge) { requireNotNull(file) }
    Box(modifier.background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) {
        if (preview is LocalPreview.Ready) {
            Image(preview.bitmap.asImageBitmap(), contentDescription = "Фото снаряжения", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            if (category != null) {
                DalveterAssetIcon(gearCategoryResource(category), modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
            } else {
                Icon(Icons.Rounded.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            }
        }
    }
}

private fun formatGearDate(millis: Long): String = SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Date(millis))
private const val MAX_GEAR_COST_INPUT_LENGTH = 15
private val gearEditorCostPattern = Regex("(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)")

private fun parseGearEditorCost(raw: String): Double? {
    if (raw.length !in 1..MAX_GEAR_COST_INPUT_LENGTH || !gearEditorCostPattern.matches(raw)) return null
    return raw.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
}

private fun formatCost(value: Double): String = String.format(Locale.ROOT, "%.2f", value).trimEnd('0').trimEnd('.')
private fun formatBytes(value: Long): String = if (value < 1024L * 1024L) "${value / 1024} КБ" else String.format(Locale.ROOT, "%.1f МБ", value / (1024.0 * 1024.0))

private fun gearCategoryResource(category: GearCategory): Int = when (category) {
    GearCategory.RODS -> R.drawable.dv_outdoor_fishing_rod
    GearCategory.REELS -> R.drawable.dv_outdoor_fishing_reel
    GearCategory.LINES -> R.drawable.dv_outdoor_gear_rope
    GearCategory.LURES -> R.drawable.dv_outdoor_fishing_lure
    GearCategory.HOOKS_RIGS -> R.drawable.dv_outdoor_fishing_hook
    GearCategory.BOATS_MOTORS -> R.drawable.dv_outdoor_fishing_boat
    GearCategory.WEAPON_GEAR -> R.drawable.dv_outdoor_gear_checklist
    GearCategory.OPTICS -> R.drawable.dv_outdoor_hunting_binoculars
    GearCategory.CLOTHING -> R.drawable.dv_outdoor_gear_raincoat
    GearCategory.BAGS -> R.drawable.dv_outdoor_gear_backpack
    GearCategory.TOOLS -> R.drawable.dv_outdoor_gear_headlamp
    GearCategory.CAMPING -> R.drawable.dv_outdoor_camping_tent
    GearCategory.ELECTRONICS -> R.drawable.dv_outdoor_gear_powerbank
    GearCategory.OTHER -> R.drawable.dv_outdoor_gear_checklist
}

private fun formatGearMaintenanceDate(millis: Long): String = displayedGearMaintenanceDate(millis)
    .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale("ru")))
