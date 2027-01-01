package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.KNOWLEDGE_READER_IMAGE_EDGE

private val ForestGreenLight = Color(0xFF113C24)
private val ForestGreenDark = Color(0xFF1E5737)
private val CreamCanvasLight = Color(0xFFFAF3EC)
private val CardLight = Color(0xFFFFFCF8)
private val CautionBgLight = Color(0xFFFDEFD5)
private val CautionInkLight = Color(0xFF6B3E00)
private val CautionBgDark = Color(0xFF3E2D14)
private val CautionInkDark = Color(0xFFFFDCA0)

private fun isLightSurface(color: Color): Boolean = color.luminance() > 0.4f

/**
 * DALVETER A002 Encyclopedia — matches the 13 approved reference mockups:
 * - Root 2x3 thematic grid: Охота | Рыбалка, Грибы | Растения и ягоды, Туризм | Безопасность
 * - 6 section screens × 6 live subsection routes = 36 transitions backed by existing catalog
 * - NO "Мир природы" section, NO global search bar
 * - Detail pages hide Latin names & technical statuses while preserving safety warnings & photo credits
 * - Full offline support, profile-derived region selector with explicit unknown-region disclosure,
 *   favorites & notes persisted through KnowledgeRepository
 */
@Composable
fun EncyclopediaA002Screen(
    repository: KnowledgeRepository,
    profileRegionId: String? = null,
    onOpenSettingsCredits: (() -> Unit)? = null,
    onExitToHome: (() -> Unit)? = null,
) {
    val light = isLightSurface(MaterialTheme.colorScheme.background)
    val canvasColor = if (light) CreamCanvasLight else MaterialTheme.colorScheme.background
    val forestColor = if (light) ForestGreenLight else ForestGreenDark
    val cardColor = if (light) CardLight else MaterialTheme.colorScheme.surfaceContainerHigh
    val hairlineColor = if (light) Color(0xFFE2D8CC) else MaterialTheme.colorScheme.outlineVariant

    val scope = rememberCoroutineScope()
    var loadTick by remember { mutableIntStateOf(0) }
    var loadState by remember { mutableStateOf<KnowledgeLoadResult?>(null) }
    LaunchedEffect(repository, loadTick) {
        loadState = withContext(Dispatchers.IO) { repository.load() }
    }

    var selectedHubName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSubName by rememberSaveable { mutableStateOf<String?>(null) }
    var allHubSelected by rememberSaveable { mutableStateOf(false) }
    var selectedArticleId by rememberSaveable { mutableStateOf<String?>(null) }
    var personalModeName by rememberSaveable { mutableStateOf<String?>(null) }
    var noteEditorOpen by rememberSaveable(selectedArticleId) { mutableStateOf(false) }

    // Default region comes from profile settings when cleanly mapped; user can override consciously.
    val defaultRegion = remember(profileRegionId) { mapProfileRegionToKnowledgeRegion(profileRegionId) }
    var regionOverrideMode by rememberSaveable(profileRegionId) { mutableStateOf<String?>(null) }
    var regionPickerOpen by rememberSaveable { mutableStateOf(false) }

    val regionScope: EncyclopediaRegionScope = remember(regionOverrideMode, defaultRegion) {
        when (regionOverrideMode) {
            "ALL" -> EncyclopediaRegionScope.AllRussia
            "UNKNOWN" -> EncyclopediaRegionScope.UnknownOnly
            null -> defaultRegion?.let { EncyclopediaRegionScope.Specific(it) } ?: EncyclopediaRegionScope.AllRussia
            else -> KnowledgeRegion.entries.firstOrNull { it.name == regionOverrideMode }
                ?.let { EncyclopediaRegionScope.Specific(it) }
                ?: EncyclopediaRegionScope.AllRussia
        }
    }

    val activeHub = EncyclopediaHub.entries.firstOrNull { it.name == selectedHubName }
    val activeSub = EncyclopediaSubsection.entries.firstOrNull { it.name == selectedSubName }
    val allEntries = (loadState as? KnowledgeLoadResult.Success)?.entries.orEmpty()
    val personalWarning = (loadState as? KnowledgeLoadResult.Success)?.personalWarning
    val personalMode = EncyclopediaPersonalMode.entries.firstOrNull { it.name == personalModeName }
    val personalMutex = remember(repository) { Mutex() }
    var personalPendingCount by remember(repository) { mutableIntStateOf(0) }
    val personalPending = personalPendingCount > 0
    var personalError by remember(selectedArticleId) { mutableStateOf<String?>(null) }
    val holder = rememberSaveableStateHolder()
    val reselectionEpoch = LocalEncyclopediaReselectionEpoch.current
    var handledReselectionEpoch by rememberSaveable { mutableIntStateOf(reselectionEpoch) }
    var reselectionNotice by remember(selectedArticleId) { mutableStateOf<String?>(null) }

    LaunchedEffect(reselectionEpoch) {
        if (handledReselectionEpoch != reselectionEpoch) {
            // Consume each actual tap once. A blocked tap is not replayed after saving/recreation.
            handledReselectionEpoch = reselectionEpoch
            when {
                noteEditorOpen -> reselectionNotice = "Сначала сохраните или отмените заметку."
                personalPendingCount > 0 -> reselectionNotice = "Дождитесь завершения личной операции."
                else -> {
                    selectedArticleId = null
                    selectedSubName = null
                    allHubSelected = false
                    selectedHubName = null
                    personalModeName = null
                    regionPickerOpen = false
                    reselectionNotice = null
                }
            }
        }
    }

    fun navigateBack() {
        when {
            selectedArticleId != null -> selectedArticleId = null
            personalMode != null -> personalModeName = null
            selectedSubName != null -> selectedSubName = null
            allHubSelected -> allHubSelected = false
            selectedHubName != null -> selectedHubName = null
            else -> onExitToHome?.invoke()
        }
    }

    BackHandler(enabled = selectedArticleId != null || personalMode != null || selectedSubName != null || selectedHubName != null) {
        navigateBack()
    }

    fun mutatePersonal(action: () -> Result<KnowledgePersonalRecord>, complete: (Boolean) -> Unit = {}) {
        if (personalPendingCount > 0) { complete(false); return }
        personalPendingCount++
        personalError = null
        val targetId = selectedArticleId
        scope.launch {
            try {
                personalMutex.withLock {
                    val result = withContext(Dispatchers.IO) { action() }
                    if (result.isSuccess) {
                        loadState = withContext(Dispatchers.IO) { repository.load() }
                        complete(true)
                    } else {
                        if (selectedArticleId == targetId) personalError = "Изменение не сохранено. Повторите попытку."
                        complete(false)
                    }
                }
            } finally { personalPendingCount-- }
        }
    }

    // Only explicit user selection records a view; restoring the saveable route, recomposition,
    // a back action and a catalogue reload never update history.
    fun openArticle(entry: KnowledgeEntry) {
        val id = entry.article.id
        val current = (loadState as? KnowledgeLoadResult.Success) ?: return
        val allowed = current.entries.singleOrNull { it.article.id == id &&
            !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }
            ?: return
        selectedArticleId = allowed.article.id
        if (current.personalWarning != null) return // readable even if personal storage is unavailable
        personalPendingCount++
        scope.launch {
            try {
                personalMutex.withLock {
                    val latest = loadState as? KnowledgeLoadResult.Success ?: return@withLock
                    if (latest.personalWarning != null || latest.entries.none {
                        it.article.id == id && !it.article.isArchived &&
                            it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN
                    }) return@withLock
                    // openArticle deliberately returns readable content even if its history write fails.
                    // Only the confirmed reloaded personal snapshot determines the history list.
                    withContext(Dispatchers.IO) { repository.openArticle(id) }
                    loadState = withContext(Dispatchers.IO) { repository.load() }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Optional history must not prevent reading the article.
            } finally { personalPendingCount-- }
        }
    }

    if (regionPickerOpen) {
        EncyclopediaRegionDialog(
            current = regionScope,
            defaultRegion = defaultRegion,
            onDismiss = { regionPickerOpen = false },
            onSelect = { chosen ->
                regionOverrideMode = when (chosen) {
                    EncyclopediaRegionScope.AllRussia -> "ALL"
                    EncyclopediaRegionScope.UnknownOnly -> "UNKNOWN"
                    is EncyclopediaRegionScope.Specific -> chosen.region.name
                }
                regionPickerOpen = false
            },
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize().testTag("a002-encyclopedia-root"),
        color = canvasColor,
    ) {
        when {
            loadState == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = forestColor)
            }
            loadState is KnowledgeLoadResult.Failure -> Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "Не удалось открыть офлайн-энциклопедию.",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { loadTick++ },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = forestColor, contentColor = Color.White),
                ) { Text("Повторить") }
            }
            selectedArticleId != null -> {
                val entry = allEntries.firstOrNull {
                    it.article.id == selectedArticleId &&
                        !it.article.isArchived &&
                        it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN
                }
                if (entry == null) {
                    LaunchedEffect(selectedArticleId) { selectedArticleId = null }
                } else {
                    EncyclopediaArticleDetailView(
                        entry = entry,
                        allEntries = allEntries,
                        hub = activeHub,
                        subsection = activeSub,
                        regionScope = regionScope,
                        profileRegionId = profileRegionId,
                        forestColor = forestColor,
                        cardColor = cardColor,
                        hairlineColor = hairlineColor,
                        personalWritable = personalWarning == null && !personalPending,
                        personalError = personalError ?: personalWarning ?: reselectionNotice,
                        noteEditorOpen = noteEditorOpen,
                        onNoteEditorOpenChange = { open ->
                            noteEditorOpen = open
                            if (!open) reselectionNotice = null
                        },
                        onBack = ::navigateBack,
                        onOpenSimilar = ::openArticle,
                        onToggleFavorite = { fav ->
                            mutatePersonal(action = { repository.setFavorite(entry.article.id, fav, entry.personal.isFavorite) })
                        },
                        onSaveNote = { text, complete ->
                            mutatePersonal(action = { repository.saveNote(entry.article.id, text, entry.personal.note) }, complete = complete)
                        },
                        onSetSavedOffline = { saved ->
                            mutatePersonal(action = { repository.setSavedOffline(entry.article.id, saved, entry.personal.isSavedOffline) })
                        },
                        onOpenSettingsCredits = onOpenSettingsCredits,
                    )
                }
            }
            personalMode != null -> {
                val loaded = loadState as? KnowledgeLoadResult.Success
                if (loaded != null) holder.SaveableStateProvider("a002-personal-${personalMode.name}") {
                    EncyclopediaPersonalMaterials(
                        loaded = loaded,
                        mode = personalMode,
                        cardColor = cardColor,
                        hairlineColor = hairlineColor,
                        onSelectMode = { personalModeName = it.name },
                        onOpenArticle = ::openArticle,
                        onBack = ::navigateBack,
                    )
                }
            }
            activeSub == EncyclopediaSubsection.HUNT_GROUNDS -> {
                holder.SaveableStateProvider("a002-grounds-directory") {
                    EncyclopediaA002GroundsRoute(onBack = ::navigateBack)
                }
            }
            activeSub != null -> {
                holder.SaveableStateProvider("a002-list-${activeSub.routeKey}") {
                    EncyclopediaSubsectionListView(
                        hub = activeSub.hub,
                        subsection = activeSub,
                        allEntries = allEntries,
                        regionScope = regionScope,
                        forestColor = forestColor,
                        cardColor = cardColor,
                        hairlineColor = hairlineColor,
                        onBack = ::navigateBack,
                        onOpenRegionPicker = { regionPickerOpen = true },
                        onResetToAllRussia = { regionOverrideMode = "ALL" },
                        onOpenArticle = ::openArticle,
                    )
                }
            }
            activeHub != null && allHubSelected -> {
                holder.SaveableStateProvider("a002-all-${activeHub.name}") {
                    EncyclopediaSubsectionListView(
                        hub = activeHub,
                        subsection = null,
                        allEntries = allEntries,
                        regionScope = regionScope,
                        forestColor = forestColor,
                        cardColor = cardColor,
                        hairlineColor = hairlineColor,
                        onBack = ::navigateBack,
                        onOpenRegionPicker = { regionPickerOpen = true },
                        onResetToAllRussia = { regionOverrideMode = "ALL" },
                        onOpenArticle = ::openArticle,
                    )
                }
            }
            activeHub != null -> {
                holder.SaveableStateProvider("a002-hub-${activeHub.name}") {
                    EncyclopediaHubView(
                        hub = activeHub,
                        allEntries = allEntries,
                        regionScope = regionScope,
                        cardColor = cardColor,
                        onBack = ::navigateBack,
                        onOpenRegionPicker = { regionPickerOpen = true },
                        onSelectSubsection = { sub -> allHubSelected = false; selectedSubName = sub.name },
                        onAllMaterials = { allHubSelected = true },
                    )
                }
            }
            else -> {
                holder.SaveableStateProvider("a002-root") {
                    EncyclopediaRootGridView(
                        allEntries = allEntries,
                        onSelectHub = { hub -> allHubSelected = false; selectedHubName = hub.name },
                        onOpenPersonal = { personalModeName = EncyclopediaPersonalMode.FAVORITES.name },
                    )
                }
            }
        }
    }
}

private val PreviewMenuCream = Color(0xFFFAF0E7)
private val PreviewMenuInk = Color(0xFF080809)
private val PreviewMenuArrow = Color(0xFFFBF0E2)
private val PreviewMenuGreen = Color(0xFF102410)

@Composable
private fun previewMenuCanvas(): Color =
    if (isLightSurface(MaterialTheme.colorScheme.background)) PreviewMenuCream else MaterialTheme.colorScheme.background

@Composable
private fun previewMenuInk(): Color =
    if (isLightSurface(MaterialTheme.colorScheme.background)) PreviewMenuInk else MaterialTheme.colorScheme.onBackground

@Composable
private fun EncyclopediaRootGridView(
    allEntries: List<KnowledgeEntry>,
    onSelectHub: (EncyclopediaHub) -> Unit,
    onOpenPersonal: () -> Unit,
) {
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxSize().background(previewMenuCanvas())) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scroll).testTag("a002-root-grid"),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(min = viewportHeight)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Энциклопедия",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = if (LocalDensity.current.fontScale >= 1.65f) 21.sp else 34.sp,
                        lineHeight = if (LocalDensity.current.fontScale >= 1.65f) 25.sp else 39.sp,
                        letterSpacing = (-0.55).sp,
                    ),
                    fontWeight = FontWeight.Black,
                    color = previewMenuInk(),
                    modifier = Modifier.padding(start = 4.dp).semantics { heading() }.testTag("a002-root-title"),
                )
                Spacer(Modifier.height(12.dp))
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val hubs = EncyclopediaHub.entries
                    val cols = encyclopediaGridColumns(maxWidth, hubs.map { it.title })
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        hubs.chunked(cols).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { hub ->
                                    EncyclopediaPhotoTile(
                                        title = hub.title,
                                        assetPath = "visual/ency_preview/root-${hub.name}.webp",
                                        fallbackAsset = hub.coverAsset,
                                        tileTag = "a002-hub-card-${hub.name}",
                                        wide = cols == 1,
                                        rootCard = true,
                                        modifier = Modifier.weight(1f).testTag("a002-hub-card-${hub.name}"),
                                        onClick = { onSelectHub(hub) },
                                    )
                                }
                                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            // Existing local personal access remains below the approved first viewport.
            Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
                EncyclopediaPersonalEntryAction(onClick = onOpenPersonal)
            }
        }
    }
}

@Composable
private fun EncyclopediaHubView(
    hub: EncyclopediaHub,
    allEntries: List<KnowledgeEntry>,
    regionScope: EncyclopediaRegionScope,
    cardColor: Color,
    onBack: () -> Unit,
    onOpenRegionPicker: () -> Unit,
    onSelectSubsection: (EncyclopediaSubsection) -> Unit,
    onAllMaterials: () -> Unit,
) {
    val scroll = rememberScrollState()
    val subs = remember(hub) { subsectionsFor(hub) }
    BoxWithConstraints(Modifier.fillMaxSize().background(previewMenuCanvas())) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scroll).testTag("a002-hub-screen-${hub.name}"),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(min = viewportHeight)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val previewRegionMaxWidth = (maxWidth - 54.dp).coerceAtLeast(48.dp)
                    val separateRegion = maxWidth < 315.dp || LocalDensity.current.fontScale >= 1.3f ||
                        (regionScope is EncyclopediaRegionScope.Specific && regionScope.region.label.length > 10)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            EncyclopediaPreviewMenuBack(
                                onBack, "Назад в Энциклопедию",
                                Modifier.testTag("a002-hub-back"),
                            )
                            if (separateRegion) {
                                Spacer(Modifier.weight(1f))
                                EncyclopediaHubRegionPill(regionScope, cardColor, onOpenRegionPicker,
                                    Modifier.widthIn(max = previewRegionMaxWidth))
                            } else {
                                val size = when (hub) {
                                    EncyclopediaHub.PLANTS -> 22.sp
                                    EncyclopediaHub.SAFETY -> 28.sp
                                    else -> 33.sp
                                }
                                Text(
                                    text = hub.title,
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontSize = size, lineHeight = (size.value + 3f).sp, letterSpacing = (-0.55).sp,
                                    ),
                                    fontWeight = FontWeight.Black,
                                    color = previewMenuInk(),
                                    modifier = Modifier.weight(1f).semantics { heading() },
                                )
                                EncyclopediaHubRegionPill(regionScope, cardColor, onOpenRegionPicker)
                            }
                        }
                        if (separateRegion) Text(
                            text = hub.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = if (LocalDensity.current.fontScale >= 1.65f) 20.sp else 28.sp,
                            ),
                            fontWeight = FontWeight.Black,
                            color = previewMenuInk(),
                            modifier = Modifier.fillMaxWidth().semantics { heading() },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val cols = encyclopediaGridColumns(maxWidth, subs.map { it.title })
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        subs.chunked(cols).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { sub ->
                                    EncyclopediaPhotoTile(
                                        title = sub.title,
                                        assetPath = "visual/ency_preview/sub-${sub.name}.webp",
                                        fallbackAsset = encyclopediaSubsectionArtwork(sub),
                                        tileTag = "a002-sub-card-${sub.name}",
                                        wide = cols == 1,
                                        rootCard = false,
                                        modifier = Modifier.weight(1f).testTag("a002-sub-card-${sub.name}"),
                                        onClick = { onSelectSubsection(sub) },
                                    )
                                }
                                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            // Existing browse-all remains reachable after the six approved cards.
            OutlinedButton(
                onClick = onAllMaterials,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)
                    .heightIn(min = 48.dp).testTag("a002-all-materials-${hub.name}"),
            ) {
                Text("Все материалы")
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
            }
        }
    }
}

@Composable
private fun EncyclopediaPreviewMenuBack(onClick: () -> Unit, label: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(48.dp).clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Surface(modifier = Modifier.padding(start = 3.dp).size(31.dp), shape = CircleShape,
            color = if (isLightSurface(MaterialTheme.colorScheme.background)) Color(0xFFF0E1D2)
            else MaterialTheme.colorScheme.surfaceContainerHigh) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = label, tint = previewMenuInk(),
                    modifier = Modifier.size(21.dp))
            }
        }
    }
}

@Composable
private fun EncyclopediaHubRegionPill(
    regionScope: EncyclopediaRegionScope,
    cardColor: Color,
    onOpenRegionPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onOpenRegionPicker)
            .testTag("a002-region-pill"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(percent = 50),
            color = Color.Transparent,
            border = BorderStroke(1.2.dp, previewMenuInk()),
        ) {
            Row(
                modifier = Modifier.heightIn(min = 28.dp).padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = when (regionScope) {
                        EncyclopediaRegionScope.AllRussia -> "Регион"
                        EncyclopediaRegionScope.UnknownOnly -> "Без региона"
                        is EncyclopediaRegionScope.Specific -> regionScope.region.label
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, lineHeight = 16.sp),
                    fontWeight = FontWeight.Black,
                    color = previewMenuInk(),
                )
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp),
                    tint = previewMenuInk())
            }
        }
    }
}

@Composable
private fun encyclopediaGridColumns(width: Dp, titles: List<String>): Int {
    val density = LocalDensity.current
    // Exact 2x3 at the approved phone aspect; enlarged fonts retain the safe single-column route.
    return if (width < 290.dp || density.fontScale >= 1.65f) 1 else 2
}

/** Section artwork is thematic decoration only; never use it as a species photo. */
private fun encyclopediaSubsectionArtwork(sub: EncyclopediaSubsection): String = when (sub) {
    EncyclopediaSubsection.HUNT_TRACKS -> "visual/bg_spring_birch_forest.webp"
    EncyclopediaSubsection.HUNT_RULES, EncyclopediaSubsection.HUNT_DOCUMENTS,
    EncyclopediaSubsection.FISH_RULES, EncyclopediaSubsection.SAFE_FIELD_MEMOS -> "images/knowledge_hero.jpg"
    EncyclopediaSubsection.FISH_WATERS -> "visual/bg_taiga_lake_sunrise.webp"
    EncyclopediaSubsection.FISH_TACKLE -> "images/fishing_hero.jpg"
    EncyclopediaSubsection.MUSH_LOOKALIKES -> "images/knowledge_hero.jpg"
    EncyclopediaSubsection.MUSH_HABITATS -> "visual/bg_spring_birch_forest.webp"
    EncyclopediaSubsection.MUSH_SEASONALITY -> "visual/bg_autumn_forest_trail.webp"
    EncyclopediaSubsection.PLANT_SHRUBS, EncyclopediaSubsection.PLANT_HERBS_FLOWERS,
    EncyclopediaSubsection.PLANT_PROTECTED -> "visual/bg_spring_birch_forest.webp"
    EncyclopediaSubsection.PLANT_BERRIES -> "visual/bg_autumn_forest_trail.webp"
    EncyclopediaSubsection.SAFE_WATER_ICE -> "visual/bg_overcast_mountain_river.webp"
    else -> sub.coverAsset
}

private sealed interface EncyclopediaBitmapState {
    data object Loading : EncyclopediaBitmapState
    data class Ready(val bitmap: Bitmap) : EncyclopediaBitmapState
    data object Unavailable : EncyclopediaBitmapState
}

/** Reuse the bounded shared offline decoder, but keep loading and failure observable in this UI. */
@Composable
internal fun EncyclopediaLocalImage(
    assetPath: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tag: String,
    fallbackAsset: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    maxEdge: Int = KNOWLEDGE_READER_IMAGE_EDGE,
    decorative: Boolean = false,
    onOpen: (() -> Unit)? = null,
) {
    val context = LocalContext.current.applicationContext
    key(context, assetPath, fallbackAsset, maxEdge) {
        val cached = remember(assetPath, maxEdge) {
            DikoraAssetBitmapCache.get(DikoraAssetBitmapCache.key(assetPath, maxEdge))
        }
        val state by produceState<EncyclopediaBitmapState>(
            initialValue = cached?.let { EncyclopediaBitmapState.Ready(it) } ?: EncyclopediaBitmapState.Loading,
        ) {
            if (cached != null) return@produceState
            val loaded = try {
                withContext(Dispatchers.IO) {
                    DikoraAssetBitmapCache.prefetch(context, assetPath, maxEdge)
                        ?: if (decorative && fallbackAsset != null && fallbackAsset != assetPath)
                            DikoraAssetBitmapCache.prefetch(context, fallbackAsset, maxEdge)
                        else null
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            value = loaded?.let { EncyclopediaBitmapState.Ready(it) } ?: EncyclopediaBitmapState.Unavailable
        }
        val current = state
        val openModifier = if (current is EncyclopediaBitmapState.Ready && onOpen != null)
            Modifier.clickable(role = Role.Button, onClickLabel = "Открыть фото", onClick = onOpen)
        else Modifier
        Box(modifier.then(openModifier).testTag(tag), contentAlignment = Alignment.Center) {
            when (current) {
                is EncyclopediaBitmapState.Ready -> Image(
                    bitmap = remember(current.bitmap) { current.bitmap.asImageBitmap() },
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize().testTag("$tag-ready"),
                    contentScale = contentScale,
                )
                EncyclopediaBitmapState.Loading -> Column(
                    Modifier.padding(12.dp).testTag("$tag-loading"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = if (decorative) Color.White else MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                    )
                    if (!decorative) Text("Загрузка фото…", style = MaterialTheme.typography.bodySmall)
                }
                EncyclopediaBitmapState.Unavailable -> Column(
                    Modifier.padding(12.dp).testTag("$tag-unavailable"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = if (decorative) null else "Фото недоступно",
                        tint = if (decorative) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!decorative) Text("Не удалось открыть фото", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun encyclopediaPreviewLabel(title: String): String = when (title) {
    "Растения и ягоды" -> "Растения\nи ягоды"
    "Животные и птицы" -> "Животные\nи птицы"
    "Следы и повадки" -> "Следы\nи повадки"
    "Сроки и правила" -> "Сроки\nи правила"
    "Охотничьи угодья" -> "Охотничьи\nугодья"
    "Документы и разрешения" -> "Документы\nи разрешения"
    "Безопасность и этика" -> "Безопасность\nи этика"
    "Снасти и оснастки" -> "Снасти и\nоснастки"
    "Способы ловли" -> "Способы\nловли"
    "Безопасность на воде" -> "Безопасность\nна воде"
    "Каталог грибов" -> "Каталог\nгрибов"
    "Опасные двойники" -> "Опасные\nдвойники"
    "Места произрастания" -> "Места\nпроизрастания"
    "Безопасный сбор" -> "Безопасный\nсбор"
    "Первая помощь" -> "Первая\nпомощь"
    "Ядовитые растения" -> "Ядовитые\nрастения"
    "Охраняемые виды" -> "Охраняемые\nвиды"
    "Виды походов" -> "Виды\nпоходов"
    "Парки и заповедники" -> "Парки и\nзаповедники"
    "Полевые ситуации" -> "Полевые\nситуации"
    "Погода и холод" -> "Погода\nи холод"
    "Дикие животные" -> "Дикие\nживотные"
    "Водоёмы и лёд" -> "Водоёмы\nи лёд"
    "Ориентирование и связь" -> "Ориентирование\nи связь"
    "Полевые памятки" -> "Полевые\nпамятки"
    else -> title
}

@Composable
private fun EncyclopediaPhotoTile(
    title: String,
    assetPath: String,
    fallbackAsset: String,
    tileTag: String,
    wide: Boolean,
    rootCard: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(15.dp)
    BoxWithConstraints(
        modifier = modifier.aspectRatio(if (wide) 1.45f else 1.06f)
            .heightIn(min = 120.dp).clip(shape).background(PreviewMenuGreen)
            .clickable(role = Role.Button, onClickLabel = title, onClick = onClick),
    ) {
        EncyclopediaLocalImage(
            assetPath = assetPath,
            fallbackAsset = fallbackAsset,
            contentDescription = null,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.80f).align(Alignment.TopCenter),
            tag = "$tileTag-artwork",
            decorative = true,
            maxEdge = 512,
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.53f to Color.Transparent,
                    0.69f to PreviewMenuGreen.copy(alpha = 0.30f),
                    0.79f to PreviewMenuGreen.copy(alpha = 0.90f),
                    0.84f to PreviewMenuGreen,
                    1.0f to Color(0xFF10210E),
                ),
            ),
        )
        val label = if (wide) title else encyclopediaPreviewLabel(title)
        val base = if (rootCard) 20f else 17f
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val baseStyle = MaterialTheme.typography.titleMedium.copy(
            fontSize = base.sp, lineHeight = (base + 1f).sp, letterSpacing = (-0.15).sp,
            fontWeight = FontWeight.Black,
        )
        val available = with(density) { (maxWidth - 48.dp).roundToPx() }.coerceAtLeast(1)
        val widest = label.split('\n').maxOfOrNull {
            measurer.measure(AnnotatedString(it), style = baseStyle, softWrap = false).size.width
        } ?: 1
        val scale = if (wide) 1f else (available.toFloat() / widest.coerceAtLeast(1)).coerceIn(0.80f, 1f)
        Text(
            text = label,
            color = Color(0xFFFFF8EE),
            style = baseStyle.copy(fontSize = (base * scale).sp, lineHeight = ((base + 1f) * scale).sp),
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .padding(start = 11.dp, end = 37.dp, bottom = 12.dp).testTag("$tileTag-title"),
        )
        Surface(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 11.dp).size(23.dp),
            shape = CircleShape,
            color = PreviewMenuArrow,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null,
                    tint = Color(0xFF0D1A12), modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun EncyclopediaSubsectionListView(
    hub: EncyclopediaHub,
    subsection: EncyclopediaSubsection?,
    allEntries: List<KnowledgeEntry>,
    regionScope: EncyclopediaRegionScope,
    forestColor: Color,
    cardColor: Color,
    hairlineColor: Color,
    onBack: () -> Unit,
    onOpenRegionPicker: () -> Unit,
    onResetToAllRussia: () -> Unit,
    onOpenArticle: (KnowledgeEntry) -> Unit,
) {
    val listState = rememberLazyListState()
    // The per-route saveable provider preserves scroll when opening a detail and returning.
    // A changed scope is a different result set; start at its notices/first result instead
    // of anchoring to a surviving article from the prior region.
    val regionScopeKey = when (regionScope) {
        EncyclopediaRegionScope.AllRussia -> "ALL"
        EncyclopediaRegionScope.UnknownOnly -> "UNKNOWN"
        is EncyclopediaRegionScope.Specific -> "REGION:${regionScope.region.name}"
    }
    var lastListScopeKey by rememberSaveable { mutableStateOf(regionScopeKey) }
    LaunchedEffect(regionScopeKey) {
        if (lastListScopeKey != regionScopeKey) {
            listState.scrollToItem(0)
            lastListScopeKey = regionScopeKey
        }
    }
    val rawMatches = remember(allEntries, subsection, hub) {
        if (subsection == null) articlesForHub(allEntries, hub) else articlesForSubsection(allEntries, subsection)
    }
    val filtered = remember(rawMatches, regionScope) { applyEncyclopediaRegionScope(rawMatches, regionScope) }

    Column(
        modifier = Modifier
            .fillMaxSize().background(previewMenuCanvas())
            .testTag("a002-list-screen-${subsection?.name ?: "ALL_" + hub.name}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EncyclopediaPreviewMenuBack(onBack, "Назад в ${hub.title}", Modifier.testTag("a002-list-back"))
            Column(Modifier.weight(1f)) {
                Text(
                    text = hub.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subsection?.title ?: "Все материалы",
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp, lineHeight = 25.sp),
                    fontWeight = FontWeight.Black,
                    color = previewMenuInk(),
                    modifier = Modifier.semantics { heading() },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(
                onClick = onOpenRegionPicker,
                modifier = Modifier.heightIn(min = 48.dp).testTag("a002-list-region-btn"),
            ) {
                Text(
                    text = regionScope.displayLabel(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = forestColor,
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("a002-list-lazy"),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            subsection?.sectionNotice?.let { notice ->
                item(key = "section-notice") {
                    EncyclopediaCautionStrip(text = notice)
                }
            }
            if (regionScope is EncyclopediaRegionScope.Specific && filtered.unknownRegionCount > 0) {
                item(key = "unknown-region-disclosure") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardColor,
                        border = BorderStroke(1.dp, hairlineColor),
                        modifier = Modifier.fillMaxWidth().testTag("a002-unknown-region-notice"),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Для ${filtered.unknownRegionCount} материалов регион не указан — они не считаются отсутствующими в выбранном регионе.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = onResetToAllRussia,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("a002-show-all-russia"),
                            ) { Text("Показать всю Россию", color = forestColor) }
                        }
                    }
                }
            }
            if (regionScope is EncyclopediaRegionScope.UnknownOnly) {
                item(key = "unknown-only-banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardColor,
                        border = BorderStroke(1.dp, hairlineColor),
                        modifier = Modifier.fillMaxWidth().testTag("a002-unknown-only-banner"),
                    ) {
                        Text(
                            text = "Показаны материалы, для которых точная привязка к региону России пока не подтверждена.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            if (filtered.entries.isEmpty()) {
                item(key = "empty-state") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cardColor,
                        border = BorderStroke(1.dp, hairlineColor),
                        modifier = Modifier.fillMaxWidth().testTag("a002-empty-state"),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (regionScope is EncyclopediaRegionScope.Specific) {
                                    "Для выбранного региона подтверждённых материалов пока нет."
                                } else subsection?.emptyHint ?: "Материалы пока отсутствуют.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (regionScope !is EncyclopediaRegionScope.AllRussia) {
                                TextButton(
                                    onClick = onResetToAllRussia,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text("Показать всю Россию", color = forestColor) }
                            }
                        }
                    }
                }
            } else {
                items(filtered.entries, key = { it.article.id }) { entry ->
                    EncyclopediaArticleRow(
                        entry = entry,
                        cardColor = cardColor,
                        hairlineColor = hairlineColor,
                        forestColor = forestColor,
                        onClick = { onOpenArticle(entry) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EncyclopediaArticleRow(
    entry: KnowledgeEntry,
    cardColor: Color,
    hairlineColor: Color,
    forestColor: Color,
    onClick: () -> Unit,
) {
    val a = entry.article
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 70.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("a002-article-${a.id}"),
        shape = RoundedCornerShape(13.dp),
        color = if (isLightSurface(MaterialTheme.colorScheme.background)) Color(0xFFFFF8F0) else cardColor,
        border = BorderStroke(1.dp, hairlineColor),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val img = a.imageAssetPath?.takeIf { it.isNotBlank() }
            if (img != null) {
                KnowledgeAssetImage(
                    articleId = a.id,
                    path = img,
                    modifier = Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)),
                    shape = RoundedCornerShape(10.dp),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier.size(58.dp).background(
                        MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp),
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = "Нет фотографии",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = a.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, lineHeight = 19.sp),
                    fontWeight = FontWeight.Bold,
                    color = previewMenuInk(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = readableEncyclopediaText(a, a.summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                modifier = Modifier.size(23.dp),
                shape = CircleShape,
                color = PreviewMenuArrow,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Color(0xFF0D1A12),
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun EncyclopediaArticleDetailView(
    entry: KnowledgeEntry,
    allEntries: List<KnowledgeEntry>,
    hub: EncyclopediaHub?,
    subsection: EncyclopediaSubsection?,
    regionScope: EncyclopediaRegionScope,
    profileRegionId: String?,
    forestColor: Color,
    cardColor: Color,
    hairlineColor: Color,
    personalWritable: Boolean,
    personalError: String?,
    noteEditorOpen: Boolean,
    onNoteEditorOpenChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onOpenSimilar: (KnowledgeEntry) -> Unit,
    onToggleFavorite: (Boolean) -> Unit,
    onSaveNote: (String, (Boolean) -> Unit) -> Unit,
    onSetSavedOffline: (Boolean) -> Unit,
    onOpenSettingsCredits: (() -> Unit)?,
) {
    val a = entry.article
    val vm = remember(a, allEntries, regionScope) { buildEncyclopediaDetail(a, allEntries, regionScope) }
    val scroll = rememberScrollState()
    var regionExpanded by rememberSaveable(a.id) { mutableStateOf(false) }
    var fullTextExpanded by rememberSaveable(a.id) {
        mutableStateOf((a.category == KnowledgeCategory.SAFETY && a.id !in setOf("safety-ice-thaw", "safety-ice-current-risk")) || a.category == KnowledgeCategory.REGULATIONS)
    }
    var articleSourceExpanded by rememberSaveable(a.id) { mutableStateOf(false) }
    var creditsExpanded by rememberSaveable(a.id) { mutableStateOf(false) }
    var noteText by rememberSaveable(a.id) { mutableStateOf(entry.personal.note) }
    var selectedTab by rememberSaveable(a.id) { mutableIntStateOf(0) }
    var seasonExpanded by rememberSaveable(a.id) { mutableStateOf(false) }
    var showRealPhoto by rememberSaveable(a.id) { mutableStateOf(false) }
    var gearExpanded by rememberSaveable(a.id) { mutableStateOf(false) }
    val specimen = a.category in setOf(KnowledgeCategory.MAMMALS, KnowledgeCategory.BIRDS,
        KnowledgeCategory.FISH, KnowledgeCategory.PLANTS, KnowledgeCategory.FUNGI,
        KnowledgeCategory.REPTILES, KnowledgeCategory.AMPHIBIANS, KnowledgeCategory.INSECTS, KnowledgeCategory.ARACHNIDS)
    val tourismPreview = a.id == "guide-first-outing"
    val icePreview = a.id in setOf("safety-ice-thaw", "safety-ice-current-risk")
    val previewAsset = when (a.id) {
        "mammal-moose" -> "visual/ency_preview/detail-HUNTING.webp"
        "fish-perch-eu" -> "visual/ency_preview/detail-FISHING.webp"
        "fungi-porcini" -> "visual/ency_preview/detail-MUSHROOMS.webp"
        "plants-lingonberry" -> "visual/ency_preview/detail-PLANTS.webp"
        "guide-first-outing" -> "visual/ency_preview/detail-TOURISM.webp"
        "safety-ice-thaw", "safety-ice-current-risk" -> "visual/ency_preview/detail-SAFETY.webp"
        else -> null
    }
    val previewTitle = when {
        tourismPreview -> "Подготовка к походу"
        icePreview -> "Безопасность на льду"
        else -> vm.title
    }
    fun reviewedRow(vararg labels: String): String? =
        labels.firstNotNullOfOrNull { label -> vm.rows.firstOrNull { it.label == label }?.value }
    val favoriteIcon = when (a.category) {
        KnowledgeCategory.PLANTS -> EncyclopediaPreviewIcon.PLANT
        KnowledgeCategory.FISH -> EncyclopediaPreviewIcon.WATER
        KnowledgeCategory.FUNGI -> EncyclopediaPreviewIcon.RELATED
        else -> EncyclopediaPreviewIcon.SPECIES
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 11.dp, vertical = 5.dp)
            .testTag("a002-detail-${a.id}"),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        // Breadcrumb header (← Рыбалка · Рыбы)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EncyclopediaRoundBackButton(
                onClick = onBack,
                contentDesc = "Назад к списку",
                modifier = Modifier.testTag("a002-detail-back"),
            )
            Text(
                text = listOfNotNull(hub?.title, subsection?.title).joinToString(" · ").ifBlank { a.category.label },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(
                onClick = { onToggleFavorite(!entry.personal.isFavorite) },
                enabled = personalWritable,
                modifier = Modifier.size(48.dp).testTag("a002-favorite-btn"),
            ) {
                Icon(
                    imageVector = if (entry.personal.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = if (entry.personal.isFavorite) "Убрать из избранного" else "В избранное",
                    tint = if (entry.personal.isFavorite) forestColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Bold Russian title ONLY (NO Latin scientific name, NO technical status badge)
        Text(
            text = previewTitle,
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, lineHeight = 34.sp),
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }.testTag("a002-detail-title"),
        )

        // Standalone visual preview: generated exemplar artwork is never a verified species photo.
        // Real gallery is explicitly available for the exact exemplar and keeps its provenance.
        if (previewAsset != null && !showRealPhoto) {
            EncyclopediaPreviewIllustration(
                assetPath = previewAsset, title = previewTitle,
                canShowRealPhoto = !a.imageAssetPath.isNullOrBlank(),
                aspect = when { icePreview || tourismPreview -> 1.86f; a.category == KnowledgeCategory.PLANTS || a.category == KnowledgeCategory.FUNGI -> 2.08f; else -> 2.35f },
                onShowRealPhoto = { showRealPhoto = true },
            )
        } else if (encyclopediaShowPhotoBlock(a.category, a.imageAssetPath)) {
            EncyclopediaDetailPhotoBlock(
                articleId = a.id, title = vm.title, primaryPath = a.imageAssetPath,
                creditsExpanded = creditsExpanded, onToggleCredits = { creditsExpanded = !creditsExpanded },
                onOpenSettingsCredits = onOpenSettingsCredits, cardColor = cardColor, hairlineColor = hairlineColor,
                onShowIllustration = previewAsset?.let { { showRealPhoto = false } },
            )
        }

        if (specimen) {
            EncyclopediaPreviewTabs(selectedTab, if (a.category == KnowledgeCategory.FUNGI) "Двойники" else "Обитание") {
                selectedTab = it
            }
            Column(Modifier.fillMaxWidth().testTag("a002-description-card"), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                when (selectedTab) {
                    0 -> {
                        val brief = if (a.category == KnowledgeCategory.PLANTS)
                            reviewedRow("Жизненная форма", "Тип") ?: vm.subtitle
                        else vm.subtitle.ifBlank { reviewedRow("Тип", "Раздел") ?: a.category.label }
                        val habitat = reviewedRow("Среда", "Водоём")
                        if (a.category == KnowledgeCategory.PLANTS && LocalDensity.current.fontScale < 1.5f) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                EncyclopediaPreviewInfoCard("Кратко о виде", brief, favoriteIcon,
                                    modifier = Modifier.weight(1f), stacked = true, valueTag = "a002-article-summary")
                                EncyclopediaPreviewInfoCard("Среда обитания", habitat ?: "Не подтверждено",
                                    EncyclopediaPreviewIcon.HABITAT, modifier = Modifier.weight(1f), stacked = true)
                            }
                        } else {
                            EncyclopediaPreviewInfoCard("Кратко о виде", brief, favoriteIcon, valueTag = "a002-article-summary")
                            if (a.category != KnowledgeCategory.FUNGI) {
                                EncyclopediaPreviewInfoCard(if (a.category == KnowledgeCategory.FISH) "Водоёмы" else "Среда обитания",
                                    habitat ?: "Не подтверждено", if (a.category == KnowledgeCategory.FISH) EncyclopediaPreviewIcon.WATER else EncyclopediaPreviewIcon.HABITAT,
                                    artwork = a.category != KnowledgeCategory.FISH)
                            }
                        }
                    }
                    1 -> {
                        val fields = vm.rows.filter { it.label in setOf("Внешний вид", "Размер", "Тип", "Группа", "Жизненная форма", "Гименофор", "Срез", "Питание") }
                        if (fields.isEmpty()) EncyclopediaPreviewInfoCard("Признаки", "Отдельные признаки не подтверждены", favoriteIcon)
                        else fields.forEach { row -> EncyclopediaPreviewInfoCard(row.label, row.value, favoriteIcon, artwork = false) }
                        if (vm.subtitle.isNotBlank()) Text(vm.subtitle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("a002-article-summary"))
                    }
                    else -> if (a.category == KnowledgeCategory.FUNGI) {
                        if (vm.similarEntries.isEmpty()) EncyclopediaPreviewInfoCard("Схожие виды", "Проверенные сравнения пока отсутствуют", EncyclopediaPreviewIcon.RELATED, artwork = false)
                        vm.similarEntries.forEach { other ->
                            EncyclopediaPreviewActionRow(other.article.title, EncyclopediaPreviewIcon.RELATED, "a002-preview-related-${other.article.id}") { onOpenSimilar(other) }
                        }
                        if (vm.subtitle.isNotBlank()) Text(vm.subtitle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("a002-article-summary"))
                    } else {
                        val fields = vm.rows.filter { it.label in setOf("Среда", "Водоём", "Экология", "Распространение", "Пример водоёмов") }
                        if (fields.isEmpty()) EncyclopediaPreviewInfoCard("Среда обитания", "Отдельные сведения не подтверждены", EncyclopediaPreviewIcon.HABITAT, artwork = false)
                        else fields.forEach { row -> EncyclopediaPreviewInfoCard(row.label, row.value, EncyclopediaPreviewIcon.HABITAT, artwork = false) }
                        if (vm.subtitle.isNotBlank()) Text(vm.subtitle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("a002-article-summary"))
                    }
                }
            }
            if (a.category == KnowledgeCategory.FUNGI && selectedTab == 0) {
                EncyclopediaPreviewActionRow("Схожие виды · Смотреть сравнение", EncyclopediaPreviewIcon.RELATED,
                    "a002-preview-lookalikes") { selectedTab = 2 }
            }
            if (a.category != KnowledgeCategory.FUNGI) {
                EncyclopediaPreviewActionRow("Сезонность", EncyclopediaPreviewIcon.CALENDAR, "a002-preview-season",
                    expanded = seasonExpanded, dark = a.category == KnowledgeCategory.MAMMALS) { seasonExpanded = !seasonExpanded }
                if (seasonExpanded) Surface(shape = RoundedCornerShape(12.dp), color = cardColor, modifier = Modifier.fillMaxWidth()) {
                    Text(a.seasonalNotes.takeIf { it.isNotBlank() }?.let { readableEncyclopediaText(a, it) }
                        ?: "Отдельные сведения о сезонности не подтверждены.", modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                }
                EncyclopediaPreviewActionRow(if (a.category == KnowledgeCategory.FISH) "Ограничения · по региону" else "Охранный статус · по региону",
                    EncyclopediaPreviewIcon.SHIELD, "a002-region-restrictions-toggle", expanded = regionExpanded,
                    dark = a.category == KnowledgeCategory.MAMMALS) { regionExpanded = !regionExpanded }
                if (encyclopediaA002OfficialRuleKind(a) != EncyclopediaA002OfficialRuleKind.NONE) {
                    EncyclopediaPreviewActionRow(if (a.category == KnowledgeCategory.FISH) "Правила рыболовства" else "Правила региона",
                        EncyclopediaPreviewIcon.SOURCE, "a002-preview-official-rules", dark = a.category == KnowledgeCategory.FISH) { regionExpanded = true }
                }
            }
            vm.cautionBanner?.let { EncyclopediaCautionStrip(text = it) }
        } else if (tourismPreview) {
            EncyclopediaPreviewTripChecklist(a.id)
            EncyclopediaPreviewActionRow("Планирование маршрута", EncyclopediaPreviewIcon.ROUTE, "a002-fulltext-toggle",
                expanded = fullTextExpanded) { fullTextExpanded = !fullTextExpanded }
            EncyclopediaPreviewActionRow("Что взять с собой", EncyclopediaPreviewIcon.GEAR, "a002-preview-gear",
                expanded = gearExpanded) { gearExpanded = !gearExpanded }
            if (gearExpanded) Surface(shape = RoundedCornerShape(12.dp), color = cardColor, modifier = Modifier.fillMaxWidth()) {
                Text("Проверьте список снаряжения в своей подготовке. Отдельный перечень в этой карточке не подтверждён.",
                    modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
            }
        } else if (icePreview) {
            vm.cautionBanner?.let { EncyclopediaCautionStrip(text = it) }
            Column(Modifier.fillMaxWidth().testTag("a002-description-card"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Проверьте перед выходом", fontWeight = FontWeight.Black, fontSize = 20.sp,
                    modifier = Modifier.testTag("a002-article-summary"))
                EncyclopediaPreviewActionRow("Официальные ограничения", EncyclopediaPreviewIcon.SHIELD, "a002-region-restrictions-toggle",
                    expanded = regionExpanded) { regionExpanded = !regionExpanded }
                EncyclopediaPreviewActionRow("Погодные условия", EncyclopediaPreviewIcon.WEATHER, "a002-preview-ice-weather",
                    expanded = seasonExpanded) { seasonExpanded = !seasonExpanded }
                if (seasonExpanded) Text("Оценка погодных условий не подтверждает безопасность льда.",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                EncyclopediaPreviewActionRow("Путь возвращения", EncyclopediaPreviewIcon.ROUTE, "a002-preview-ice-return",
                    expanded = gearExpanded) { gearExpanded = !gearExpanded }
                if (gearExpanded) Text("Сведения о вашем маршруте в карточке не указаны. При неизвестной прочности льда отложите выход.",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
            }
            EncyclopediaPreviewActionRow("Полевые памятки", EncyclopediaPreviewIcon.SOURCE, "a002-fulltext-toggle",
                expanded = fullTextExpanded) { fullTextExpanded = !fullTextExpanded }
        } else {
            vm.cautionBanner?.let { EncyclopediaCautionStrip(text = it) }
            EncyclopediaPreviewInfoCard(if (a.category == KnowledgeCategory.SAFETY) "Что важно знать" else "Кратко",
                vm.subtitle.ifBlank { reviewedRow("Раздел") ?: a.category.label }, EncyclopediaPreviewIcon.INFO,
                modifier = Modifier.testTag("a002-description-card"), valueTag = "a002-article-summary")
        }

        // Expandable full description
        if (vm.bodyText.isNotBlank()) {
            if (!tourismPreview && !icePreview) EncyclopediaPreviewActionRow(
                "Подробные сведения", EncyclopediaPreviewIcon.SOURCE, "a002-fulltext-toggle",
                expanded = fullTextExpanded, onClick = { fullTextExpanded = !fullTextExpanded },
            )
            if (fullTextExpanded) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardColor,
                    border = BorderStroke(1.dp, hairlineColor),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = vm.bodyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }

        // Dark-green expandable bar: Ограничения по региону >
        if ((!specimen || a.category == KnowledgeCategory.FUNGI) && !icePreview) EncyclopediaPreviewActionRow(
            "Ограничения по региону", EncyclopediaPreviewIcon.REGION, "a002-region-restrictions-toggle",
            expanded = regionExpanded, onClick = { regionExpanded = !regionExpanded },
        )
        if (regionExpanded) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardColor,
                border = BorderStroke(1.dp, hairlineColor),
                modifier = Modifier.fillMaxWidth().testTag("a002-region-restrictions-body"),
            ) {
                Text(
                    text = vm.regionDetails,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        if (regionExpanded && encyclopediaA002OfficialRuleKind(a) != EncyclopediaA002OfficialRuleKind.NONE) {
            EncyclopediaA002SpeciesRules(a, profileRegionId)
        }

        if (vm.sourceUrl != null || vm.sourceTitle.isNotBlank() || vm.traitSources.isNotEmpty()) {
            EncyclopediaPreviewActionRow(
                "Источники и проверка", EncyclopediaPreviewIcon.SOURCE, "a002-article-source-toggle",
                expanded = articleSourceExpanded, onClick = { articleSourceExpanded = !articleSourceExpanded },
            )
            if (articleSourceExpanded) {
                val uriHandler = LocalUriHandler.current
                Surface(shape = RoundedCornerShape(16.dp), color = cardColor,
                    border = BorderStroke(1.dp, hairlineColor), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(vm.sourceTitle, style = MaterialTheme.typography.bodySmall)
                        vm.sourceCheckedDate?.let { date ->
                            Text("Отметка предыдущей сверки: $date. Не подтверждает актуальность всех сведений.",
                                style = MaterialTheme.typography.bodySmall)
                        }
                        vm.sourceUrl?.let { url ->
                            TextButton(onClick = { runCatching { uriHandler.openUri(url) } },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("a002-article-source-link")) {
                                Text("Открыть источник")
                            }
                        }
                        vm.traitSources.forEachIndexed { index, source ->
                            Text("Отдельные признаки: ${source.checkedOn}", style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { runCatching { uriHandler.openUri(source.url) } },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("a002-trait-source-$index")) {
                                Text("Источник признаков · ${source.host}")
                            }
                        }
                    }
                }
            }
        }

        // Lookalikes / related tracks
        if (a.category != KnowledgeCategory.FUNGI && vm.similarEntries.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardColor,
                border = BorderStroke(1.dp, hairlineColor),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (a.category == KnowledgeCategory.FUNGI) "Опасные двойники и схожие виды" else "Связанные карточки",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    vm.similarEntries.forEach { other ->
                        OutlinedButton(
                            onClick = { onOpenSimilar(other) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(other.article.title, modifier = Modifier.weight(1f))
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                }
            }
        }

        personalError?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("a002-personal-error"))
        }
        OutlinedButton(
            onClick = { onSetSavedOffline(!entry.personal.isSavedOffline) },
            enabled = personalWritable,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("a002-offline-save"),
        ) {
            Text(if (entry.personal.isSavedOffline) "Убрать из офлайн-списка" else "Сохранить в офлайн-список")
        }
        // Personal note (offline persistent)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = cardColor,
            border = BorderStroke(1.dp, hairlineColor),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Личная заметка",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (noteEditorOpen) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(1000) },
                        modifier = Modifier.fillMaxWidth().testTag("a002-note-field"),
                        minLines = 2,
                        label = { Text("Сохраняется локально без сети") },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveNote(noteText) { saved -> if (saved) onNoteEditorOpenChange(false) } },
                            enabled = personalWritable,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("a002-note-save"),
                            colors = ButtonDefaults.buttonColors(containerColor = forestColor, contentColor = Color.White),
                        ) { Text("Сохранить") }
                        TextButton(
                            onClick = { noteText = entry.personal.note; onNoteEditorOpenChange(false) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Отмена") }
                    }
                } else {
                    Text(
                        text = entry.personal.note.ifBlank { "Заметка не добавлена." },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = { onNoteEditorOpenChange(true) },
                        enabled = personalWritable,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("a002-note-edit"),
                    ) { Text(if (entry.personal.note.isBlank()) "Добавить заметку" else "Изменить заметку", color = forestColor) }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

/** Only deliberately media-free generic references omit the slot; a declared path must still be checked. */
internal fun encyclopediaShowPhotoBlock(category: KnowledgeCategory, primaryPath: String?): Boolean =
    !primaryPath.isNullOrBlank() || category !in setOf(
        KnowledgeCategory.GUIDES, KnowledgeCategory.SAFETY, KnowledgeCategory.REGULATIONS, KnowledgeCategory.GEAR,
    )

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun EncyclopediaDetailPhotoBlock(
    articleId: String,
    title: String,
    primaryPath: String?,
    creditsExpanded: Boolean,
    onToggleCredits: () -> Unit,
    onOpenSettingsCredits: (() -> Unit)?,
    cardColor: Color,
    hairlineColor: Color,
    onShowIllustration: (() -> Unit)? = null,
) {
    if (primaryPath.isNullOrBlank()) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(120.dp).testTag("a002-photo-empty"),
            shape = RoundedCornerShape(18.dp),
            color = cardColor,
            border = BorderStroke(1.dp, hairlineColor),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Фотография пока отсутствует",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }
    val context = LocalContext.current.applicationContext
    var gallery by remember(context, articleId, primaryPath) { mutableStateOf<KnowledgePhotoGallery?>(null) }
    LaunchedEffect(context, articleId, primaryPath) {
        gallery = try {
            withContext(Dispatchers.IO) { BundledKnowledgePhotoCredits.gallery(context, articleId, primaryPath) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            KnowledgePhotoGallery(emptyList())
        }
    }
    val loaded = gallery ?: run {
        Surface(
            modifier = Modifier.fillMaxWidth().aspectRatio(2.15f),
            shape = RoundedCornerShape(18.dp),
            color = cardColor,
        ) { Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        return
    }
    val photos = loaded.photos
    if (photos.isEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(120.dp).testTag("a002-photo-empty"),
            shape = RoundedCornerShape(18.dp),
            color = cardColor,
            border = BorderStroke(1.dp, hairlineColor),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Фото недоступно",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    var selected by rememberSaveable(articleId, primaryPath) { mutableIntStateOf(0) }
    var fullscreen by rememberSaveable(articleId, primaryPath) { mutableStateOf(false) }
    val pager = rememberPagerState(initialPage = selected.coerceIn(0, photos.lastIndex)) { photos.size }
    var syncingFromDialog by remember(articleId, primaryPath) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(pager.currentPage, fullscreen, syncingFromDialog) {
        if (!fullscreen && !syncingFromDialog) {
            val target = pager.currentPage.coerceIn(0, photos.lastIndex)
            if (selected != target) selected = target
        }
    }
    val activeIndex = pager.currentPage.coerceIn(0, photos.lastIndex)
    val activePhoto = photos[activeIndex]

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2.15f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black.copy(alpha = 0.08f)),
        ) {
            HorizontalPager(
                state = pager,
                userScrollEnabled = photos.size > 1,
                key = { photos[it].path },
                modifier = Modifier.fillMaxSize().testTag("a002-photo-pager"),
            ) { idx ->
                val photo = photos[idx]
                EncyclopediaLocalImage(
                    assetPath = photo.path,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                    tag = "a002-photo-$idx",
                    maxEdge = KNOWLEDGE_READER_IMAGE_EDGE,
                    onOpen = {
                        selected = idx
                        fullscreen = true
                    },
                )
            }
            Box(Modifier.align(Alignment.TopStart).padding(4.dp).heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onToggleCredits).testTag("a002-credits-toggle"),
                contentAlignment = Alignment.Center) {
                Surface(shape = RoundedCornerShape(24.dp), color = ForestGreenLight.copy(alpha = 0.88f)) {
                    Text(if (creditsExpanded) "Скрыть источник" else "Фото · источник", color = Color.White,
                        fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
            onShowIllustration?.let { show ->
                Box(Modifier.align(Alignment.TopEnd).padding(4.dp).heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = show).testTag("a002-show-illustration"),
                    contentAlignment = Alignment.Center) {
                    Surface(shape = RoundedCornerShape(24.dp), color = ForestGreenLight.copy(alpha = 0.88f)) {
                        Text("Иллюстрация", color = Color.White, fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }
            // Page dots strictly ONLY when there is more than 1 verified photo
            if (photos.size > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .testTag("a002-photo-dots"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(photos.size) { idx ->
                        Box(
                            modifier = Modifier
                                .size(if (idx == activeIndex) 9.dp else 7.dp)
                                .clip(CircleShape)
                                .background(if (idx == activeIndex) Color.White else Color.White.copy(alpha = 0.5f)),
                        )
                    }
                }
            }
        }
        if (creditsExpanded) {
            val uriHandler = LocalUriHandler.current
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cardColor,
                border = BorderStroke(1.dp, hairlineColor),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Фото: ${activePhoto.author} · ${activePhoto.license}", style = MaterialTheme.typography.bodySmall)
                    Text(activePhoto.description, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = { runCatching { uriHandler.openUri(activePhoto.source) } },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Страница фото") }
                        TextButton(
                            onClick = { runCatching { uriHandler.openUri(activePhoto.licenseUrl) } },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Лицензия") }
                        onOpenSettingsCredits?.let { open ->
                            TextButton(onClick = open, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Все кредиты")
                            }
                        }
                    }
                }
            }
        }
    }

    if (fullscreen) {
        val page = selected.coerceIn(0, photos.lastIndex)
        val current = photos[page]
        val close = {
            fullscreen = false
            if (pager.currentPage != page) {
                syncingFromDialog = true
                scope.launch {
                    try { pager.scrollToPage(page) } finally { syncingFromDialog = false }
                }
            }
        }
        Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = Color.Black) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = close, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = Color.White)
                        }
                    }
                    key(current.path) {
                        var zoom by remember { mutableFloatStateOf(1f) }
                        var pan by remember { mutableStateOf(Offset.Zero) }
                        var viewport by remember { mutableStateOf(IntSize.Zero) }
                        val transform = rememberTransformableState { change, delta, _ ->
                            zoom = boundedKnowledgePhotoZoom(zoom, change)
                            pan = Offset(
                                boundedKnowledgePhotoPan(pan.x + delta.x, viewport.width, zoom),
                                boundedKnowledgePhotoPan(pan.y + delta.y, viewport.height, zoom),
                            )
                        }
                        Box(
                            Modifier.fillMaxWidth().weight(1f).clipToBounds()
                                .onSizeChanged { viewport = it }
                                .transformable(transform),
                        ) {
                            EncyclopediaLocalImage(
                                assetPath = current.path,
                                contentDescription = title,
                                modifier = Modifier.fillMaxSize().graphicsLayer {
                                    scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y
                                },
                                tag = "a002-photo-fullscreen",
                                contentScale = ContentScale.Fit,
                            )
                        }
                    }
                    if (photos.size > 1) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { selected = page - 1 }, enabled = page > 0, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Назад", color = if (page > 0) Color.White else Color.Gray)
                            }
                            Text("${page + 1} / ${photos.size}", color = Color.White)
                            TextButton(onClick = { selected = page + 1 }, enabled = page < photos.lastIndex, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Далее", color = if (page < photos.lastIndex) Color.White else Color.Gray)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EncyclopediaGreenExpandableBar(
    title: String,
    expanded: Boolean,
    forestColor: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = if (expanded) "Развёрнуто" else "Свёрнуто" }
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = forestColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            Surface(modifier = Modifier.size(30.dp), shape = CircleShape, color = Color.White) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = forestColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EncyclopediaCautionStrip(text: String) {
    val light = isLightSurface(MaterialTheme.colorScheme.background)
    val bg = if (light) CautionBgLight else CautionBgDark
    val ink = if (light) CautionInkLight else CautionInkDark
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = Modifier.fillMaxWidth().testTag("a002-caution-strip"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
            Text(text = text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ink)
        }
    }
}

@Composable
private fun EncyclopediaRoundBackButton(
    onClick: () -> Unit,
    contentDesc: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .size(48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = contentDesc,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun EncyclopediaRegionDialog(
    current: EncyclopediaRegionScope,
    defaultRegion: KnowledgeRegion?,
    onDismiss: () -> Unit,
    onSelect: (EncyclopediaRegionScope) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Регион справочника") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (defaultRegion != null) {
                    Text(
                        "Из профиля: ${defaultRegion.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = { onSelect(EncyclopediaRegionScope.AllRussia) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("a002-region-opt-ALL"),
                ) {
                    Text(
                        text = (if (current is EncyclopediaRegionScope.AllRussia) "✓ " else "") + "Вся Россия",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                TextButton(
                    onClick = { onSelect(EncyclopediaRegionScope.UnknownOnly) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("a002-region-opt-UNKNOWN"),
                ) {
                    Text(
                        text = (if (current is EncyclopediaRegionScope.UnknownOnly) "✓ " else "") + "Регион не указан (уточняется)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                HorizontalDivider()
                KnowledgeRegion.entries.forEach { region ->
                    val selected = current is EncyclopediaRegionScope.Specific && current.region == region
                    TextButton(
                        onClick = { onSelect(EncyclopediaRegionScope.Specific(region)) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = (if (selected) "✓ " else "") + region.label,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Закрыть") }
        },
    )
}
