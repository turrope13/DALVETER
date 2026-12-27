package ru.dikora.app.ui.screens

import androidx.compose.material3.OutlinedButton
import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.ui.theme.DalveterGlassChrome
import ru.dikora.app.ui.theme.DalveterGlassDepth
import ru.dikora.app.ui.theme.DalveterGlassFinish
import ru.dikora.app.ui.theme.isDalveterPremiumAppearance
import ru.dikora.app.ui.theme.DikoraForwardChevronBadgeSize
import ru.dikora.app.ui.theme.resolveDalveterV2Presentation
import ru.dikora.app.ui.theme.DikoraForwardChevron
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterStyledIcon
import ru.dikora.app.ui.theme.DikoraPrimaryButton
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.DalveterSwissTokens
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import ru.dikora.app.ui.theme.dalveterSwissActionShape
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DikoraScrimTokens
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraPalette
import ru.dikora.app.ui.theme.DikoraNatureMark
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DikoraInputField
import ru.dikora.app.ui.theme.DikoraLoadingState
import ru.dikora.app.ui.theme.DikoraErrorState
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.KNOWLEDGE_THUMBNAIL_EDGE
import ru.dikora.app.ui.theme.KNOWLEDGE_READER_IMAGE_EDGE
import ru.dikora.app.ui.theme.stackDikoraSection

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Water
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.runtime.rememberUpdatedState
import ru.dikora.app.data.knowledge.KnowledgeQueuePhase
import ru.dikora.app.data.knowledge.CollectionBrowseSnapshot
import ru.dikora.app.data.knowledge.CollectionOperationResult
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgePhoto
import ru.dikora.app.data.knowledge.KnowledgePhotoGallery
import ru.dikora.app.data.knowledge.readKnowledgePhotoGallery
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.DomainQuickFilter
import ru.dikora.app.data.knowledge.domainQuickFiltersFor
import ru.dikora.app.data.knowledge.matchesDomainQuickFilter
import ru.dikora.app.data.knowledge.KnowledgeCollection
import ru.dikora.app.data.knowledge.KnowledgeCollectionRepository
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.KnowledgeMaterialType
import ru.dikora.app.data.knowledge.KnowledgeSearchHistoryStore
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.KnowledgeReviewRow
import ru.dikora.app.data.knowledge.knowledgeCatalogueOverview
import ru.dikora.app.data.knowledge.hasKnowledgeVerificationMetadata
import ru.dikora.app.data.knowledge.KnowledgeSourceFilter
import ru.dikora.app.data.knowledge.sourceScopes
import ru.dikora.app.data.knowledge.materialType
import ru.dikora.app.data.knowledge.riskNotice
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeReaderPreferences
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.export.knowledgePersonalExportRecord
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.knowledge.recentKnowledge
import ru.dikora.app.data.knowledge.KnowledgeRegion
import ru.dikora.app.data.knowledge.toggleKnowledgeComparison
import ru.dikora.app.data.knowledge.searchKnowledge
import ru.dikora.app.data.knowledge.suggestKnowledgeQueries
import ru.dikora.app.data.knowledge.relatedKnowledgeEntries
import ru.dikora.app.data.knowledge.knowledgeBrowseScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@Composable
fun KnowledgeScreen(
    repository: KnowledgeRepository,
    collectionsRepository: KnowledgeCollectionRepository,
    pendingCreateRetry: KnowledgeCollectionCreateRetry? = null,
    onPendingCreateRetryChange: (KnowledgeCollectionCreateRetry?) -> Unit = {},
    onBack: () -> Unit,
    onOpenGear: () -> Unit = {},
    onOpenPlanner: () -> Unit = {},
    onOpenJournal: () -> Unit = {},
    onOpenSafety: () -> Unit = {},
    initialArticleId: String? = null,
    onInitialArticleConsumed: () -> Unit = {},
    recordInitialArticleView: Boolean = true,
    onAskArticle: ((ru.dikora.app.data.knowledge.KnowledgeArticle) -> Unit)? = null
) {
    val applicationContext = LocalContext.current.applicationContext
    var textScalePercent by remember(applicationContext) {
        mutableIntStateOf(KnowledgeReaderPreferences.readTextScalePercent(applicationContext))
    }
    var textScaleWriting by remember { mutableStateOf(false) }
    var entries by remember(repository) { mutableStateOf<List<KnowledgeEntry>?>(null) }
    var catalogRevision by remember(repository) { mutableIntStateOf(0) }
    var personalWarning by remember(repository) { mutableStateOf<String?>(null) }
    var rawPersonalRecords by remember(repository) { mutableStateOf<List<KnowledgePersonalRecord>>(emptyList()) }
    var catalogWarning by remember(repository) { mutableStateOf<String?>(null) }
    var loadError by remember(repository) { mutableStateOf<String?>(null) }
    var selectedArticleId by rememberSaveable { mutableStateOf<String?>(null) }
    var initialArticleNotice by remember { mutableStateOf<String?>(null) }
    var articleTrail by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var articleOffsets by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val readerScroll = rememberKnowledgeReaderTrailScroll(selectedArticleId, articleOffsets)
    var articleNavigationInProgress by remember { mutableStateOf(false) }
    var selectedSection by rememberSaveable { mutableStateOf<KnowledgeBrowseSection?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var offlineOnly by rememberSaveable { mutableStateOf(false) }
    var availableOfflineOnly by rememberSaveable { mutableStateOf(false) }
    var recentOnly by rememberSaveable { mutableStateOf(false) }
    var materialTypeFilter by rememberSaveable { mutableStateOf<KnowledgeMaterialType?>(null) }
    var sourceFilter by rememberSaveable { mutableStateOf(KnowledgeSourceFilter.ALL) }
    var sourceMenu by remember { mutableStateOf(false) }
    var sourceStatusFilter by rememberSaveable { mutableStateOf<KnowledgeSourceStatus?>(null) }
    var selectedRegion by rememberSaveable { mutableStateOf<KnowledgeRegion?>(null) }
    var comparisonIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var identifierOpen by rememberSaveable { mutableStateOf(false) }
    var readingQueue by rememberKnowledgeQueueSession()
    var readingQueueReloading by remember { mutableStateOf(false) }
    var comparisonOpen by rememberSaveable { mutableStateOf(false) }
    var fieldQuizOpen by rememberSaveable { mutableStateOf(false) }
    var domainQuickFilter by rememberSaveable { mutableStateOf(DomainQuickFilter.ALL) }
    var compactCards by rememberSaveable { mutableStateOf(false) }
    val catalogueScroll = rememberLazyListState()
    fun toggleComparison(id: String) {
        comparisonIds = toggleKnowledgeComparison(comparisonIds, id)
    }
    var showArchive by rememberSaveable { mutableStateOf(false) }
    var withPhoto by rememberSaveable { mutableStateOf(false) }
    var regionMenu by remember { mutableStateOf(false) }
    var regionQuery by rememberSaveable { mutableStateOf("") }
    var seasonQuery by rememberSaveable { mutableStateOf("") }
    var showAdvancedFilters by rememberSaveable { mutableStateOf(false) }
    var showMaterialTypeMenu by remember { mutableStateOf(false) }
    var showSourceStatusMenu by remember { mutableStateOf(false) }
    val searchHistoryStore = remember(applicationContext) { KnowledgeSearchHistoryStore(applicationContext) }
    var searchHistory by remember(searchHistoryStore) { mutableStateOf<List<String>?>(null) }
    var searchHistoryError by remember(searchHistoryStore) { mutableStateOf<String?>(null) }
    var mutationInProgress by remember { mutableStateOf(false) }
    var collections by remember(collectionsRepository) { mutableStateOf<List<KnowledgeCollection>?>(null) }
    var collectionLoadError by remember(collectionsRepository) { mutableStateOf<String?>(null) }
    var collectionMutationInProgress by remember { mutableStateOf(false) }
    var collectionActionMessage by remember { mutableStateOf<String?>(null) }
    var collectionActionUncertain by remember { mutableStateOf(false) }
    var selectedCollectionId by rememberSaveable { mutableStateOf<String?>(null) }
    var collectionEditorOpen by remember { mutableStateOf(false) }
    var editingCollection by remember { mutableStateOf<KnowledgeCollection?>(null) }
    var reopenAddDialogAfterCreate by remember { mutableStateOf(false) }
    var deleteCollectionTarget by remember { mutableStateOf<KnowledgeCollection?>(null) }
    var showAddToCollectionDialog by remember { mutableStateOf(false) }
    var addToCollectionArticleId by remember { mutableStateOf<String?>(null) }
    var showArticlePicker by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val catalogRefreshMutex = remember(repository) { Mutex() }
    val collectionRefreshMutex = remember(collectionsRepository) { Mutex() }
    val latestInitialArticleId by rememberUpdatedState(initialArticleId)
    val latestInitialArticleConsumed by rememberUpdatedState(onInitialArticleConsumed)
    val snackbar = remember { SnackbarHostState() }

    fun rememberSearch(value: String) {
        if (value.isBlank()) return
        scope.launch {
            val result = withContext(Dispatchers.IO) { searchHistoryStore.remember(value) }
            result.onSuccess { searchHistory = it; searchHistoryError = null }
                .onFailure { searchHistoryError = it.message ?: "Не удалось сохранить историю поиска." }
        }
    }

    fun clearSearchHistory() {
        scope.launch {
            val result = withContext(Dispatchers.IO) { searchHistoryStore.clear() }
            result.onSuccess { searchHistory = it; searchHistoryError = null }
                .onFailure { searchHistoryError = it.message ?: "Не удалось очистить историю поиска." }
        }
    }

    fun updateTextScalePercent(percent: Int) {
        if (textScaleWriting || percent !in KnowledgeReaderPreferences.supportedTextScales) return
        textScaleWriting = true
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    KnowledgeReaderPreferences.saveTextScalePercent(applicationContext, percent)
                }
            } finally {
                textScaleWriting = false
            }
            when (result) {
                PreferenceWriteResult.CONFIRMED -> textScalePercent = percent
                PreferenceWriteResult.BLOCKED ->
                    snackbar.showSnackbar("Изменение размера текста временно заблокировано.")
                PreferenceWriteResult.UNCERTAIN ->
                    snackbar.showSnackbar("Сохранение размера текста не подтверждено.")
            }
        }
    }

    suspend fun refreshCollections() = collectionRefreshMutex.withLock {
        when (val result = withContext(Dispatchers.IO) { collectionsRepository.getAllCollections() }) {
            is CollectionOperationResult.Success -> {
                collections = result.value
                collectionLoadError = null
            }
            is CollectionOperationResult.Failure -> collectionLoadError = result.message
            is CollectionOperationResult.Uncertain -> collectionLoadError = result.message
        }
    }

    suspend fun refresh() = catalogRefreshMutex.withLock {
        try {
            when (val result = withContext(Dispatchers.IO) { repository.load() }) {
                is KnowledgeLoadResult.Success -> {
                    entries = result.entries
                    catalogRevision = result.catalogRevision
                    personalWarning = result.personalWarning
                    rawPersonalRecords = result.personalRecords
                    catalogWarning = result.catalogWarning
                    loadError = null
                }
                is KnowledgeLoadResult.Failure -> {
                    loadError = result.message
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            loadError = error.message ?: "Не удалось прочитать статьи каталога."
        }
        try {
            refreshCollections()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            collectionLoadError = error.message ?: "Не удалось прочитать личные подборки."
        }
    }
    var browseRetrying by remember(repository) { mutableStateOf(false) }
    fun reloadBrowse() {
        if (browseRetrying) return
        browseRetrying = true
        scope.launch { try { refresh() } finally { browseRetrying = false } }
    }
    fun reload() { scope.launch { refresh() } }
    fun mutate(action: () -> Unit, onSuccess: (() -> Unit)? = null) {
        if (mutationInProgress) return
        mutationInProgress = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
                refresh()
                onSuccess?.invoke()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                refresh()
                snackbar.showSnackbar(error.message ?: "Не удалось сохранить личные данные. Состояние перечитано.")
            } finally {
                mutationInProgress = false
            }
        }
    }

    fun performCollectionMutation(
        action: () -> CollectionOperationResult<*>,
        onSuccess: (() -> Unit)? = null,
        onUncertainResolved: (() -> Boolean)? = null
    ) {
        if (collectionMutationInProgress || collectionLoadError != null) return
        collectionMutationInProgress = true
        collectionActionMessage = null
        collectionActionUncertain = false
        scope.launch {
            try {
                when (val result = withContext(Dispatchers.IO) { action() }) {
                    is CollectionOperationResult.Success -> {
                        refreshCollections()
                        collectionActionMessage = null
                        onSuccess?.invoke()
                    }
                    is CollectionOperationResult.Failure -> {
                        val notice = requireNotNull(collectionOperationNotice(result))
                        collectionActionMessage = notice.message
                        collectionActionUncertain = notice.uncertain
                        snackbar.showSnackbar(notice.message)
                    }
                    is CollectionOperationResult.Uncertain -> {
                        refreshCollections()
                        val resolvedByRefresh = onUncertainResolved?.invoke() == true
                        if (resolvedByRefresh) {
                            collectionActionMessage = "Повторное чтение подтвердило текущее состояние подборки."
                            collectionActionUncertain = false
                            onSuccess?.invoke()
                            snackbar.showSnackbar("Состояние проверено повторным чтением.")
                        } else {
                            val notice = requireNotNull(collectionOperationNotice(result))
                            collectionActionMessage = notice.message
                            collectionActionUncertain = notice.uncertain
                            snackbar.showSnackbar("Результат сохранения не подтверждён. Проверь состояние перед повтором.")
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                collectionActionMessage = error.message ?: "Не удалось изменить подборку."
                collectionActionUncertain = true
                snackbar.showSnackbar(collectionActionMessage.orEmpty())
            } finally {
                collectionMutationInProgress = false
            }
        }
    }

    fun addArticleToSelectedCollections(articleId: String, targetIds: List<String>) {
        if (collectionMutationInProgress || collectionLoadError != null || targetIds.isEmpty()) return
        collectionMutationInProgress = true
        collectionActionMessage = null
        collectionActionUncertain = false
        scope.launch {
            try {
                val outcomes = withContext(Dispatchers.IO) {
                    targetIds.map { id -> id to collectionsRepository.addArticle(id, articleId) }
                }
                refreshCollections()
                val failed = outcomes.filter { (_, result) -> result !is CollectionOperationResult.Success }
                if (failed.isEmpty()) {
                    showAddToCollectionDialog = false
                    addToCollectionArticleId = null
                    collectionActionMessage = null
                } else {
                    val uncertain = failed.any { (_, result) -> result is CollectionOperationResult.Uncertain }
                    collectionActionUncertain = uncertain
                    val completedCount = outcomes.count { (_, result) -> result is CollectionOperationResult.Success }
                    collectionActionMessage = if (uncertain) {
                        "Подтверждены $completedCount из ${targetIds.size} добавлений; результат остальных не подтверждён. Повтор безопасен: ссылки не дублируются."
                    } else {
                        "Добавлено в $completedCount из ${targetIds.size} подборок. " +
                            failed.joinToString(" ") { (_, result) -> (result as CollectionOperationResult.Failure).message }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                collectionActionUncertain = true
                collectionActionMessage = error.message ?: "Не удалось проверить результат добавления."
            } finally {
                collectionMutationInProgress = false
            }
        }
    }

    fun openArticle(
        entry: KnowledgeEntry, followArticleTrail: Boolean, recordView: Boolean = true,
        reportFailureWithSnackbar: Boolean = true, onFinished: ((Boolean) -> Unit)? = null
    ) {
        if (articleNavigationInProgress || entry.article.id == selectedArticleId) return
        val sourceArticleId = selectedArticleId
        articleNavigationInProgress = true
        scope.launch {
            try {
                if (recordView) {
                    withContext(Dispatchers.IO) { repository.openArticle(entry.article.id).getOrThrow() }
                    refresh()
                }
                if (selectedArticleId != sourceArticleId) {
                    onFinished?.invoke(false)
                    return@launch
                }
                if (followArticleTrail && sourceArticleId != null) {
                    val existingPosition = articleTrail.indexOf(entry.article.id)
                    if (existingPosition < 0) articleOffsets =
                        saveKnowledgeReaderOffset(articleOffsets, sourceArticleId, readerScroll.value)
                    articleTrail = if (existingPosition >= 0) {
                        articleTrail.take(existingPosition)
                    } else {
                        (articleTrail + sourceArticleId).distinct()
                    }
                    articleOffsets = retainKnowledgeReaderOffsets(articleOffsets, articleTrail + entry.article.id)
                } else {
                    articleTrail = emptyList()
                    articleOffsets = arrayListOf()
                }
                selectedArticleId = entry.article.id
                onFinished?.invoke(true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onFinished?.invoke(false)
                if (reportFailureWithSnackbar) snackbar.showSnackbar(error.message ?: "Не удалось открыть материал.")
            } finally {
                articleNavigationInProgress = false
            }
        }
    }

    LaunchedEffect(searchHistoryStore) {
        val result = withContext(Dispatchers.IO) { searchHistoryStore.load() }
        result.onSuccess { searchHistory = it; searchHistoryError = null }
            .onFailure { searchHistory = emptyList(); searchHistoryError = it.message ?: "Не удалось прочитать историю поиска." }
    }

    LaunchedEffect(repository, collectionsRepository) {
        try {
            refresh()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            loadError = error.message ?: "Не удалось открыть библиотеку."
            collectionLoadError = error.message ?: "Не удалось прочитать личные подборки."
        }
    }

    // Stable article identity is required by lazy list keys and personal records.
    val allEntries = remember(entries) { ru.dikora.app.data.knowledge.unambiguousKnowledgeEntries(entries.orEmpty()) }
    LaunchedEffect(initialArticleId, entries, loadError, articleNavigationInProgress) {
        val target = initialArticleId ?: return@LaunchedEffect
        if (entries == null) return@LaunchedEffect
        val loadedEntries = allEntries
        if (loadError != null || articleNavigationInProgress) return@LaunchedEffect
        if (selectedArticleId == target) {
            initialArticleNotice = null
            latestInitialArticleConsumed()
            return@LaunchedEffect
        }
        val entry = loadedEntries.firstOrNull { it.article.id == target }
        if (entry == null) {
            initialArticleNotice = "Материал энциклопедии больше недоступен. Сохранённый ID не изменён."
            onInitialArticleConsumed()
            return@LaunchedEffect
        }
        openArticle(entry, followArticleTrail = false, recordView = recordInitialArticleView) { opened ->
            if (latestInitialArticleId == target) {
                initialArticleNotice = if (opened) null else "Не удалось открыть запрошенный материал. Попробуй снова."
                latestInitialArticleConsumed()
            }
        }
    }
    val comparisonEntries = remember(comparisonIds, allEntries) {
        val byId = allEntries.associateBy { it.article.id }
        comparisonIds.mapNotNull(byId::get)
    }
    if (readingQueue.phase == KnowledgeQueuePhase.QUEUE) {
        KnowledgeReadingQueueDialog(allEntries, selectedRegion, personalWarning != null || loadError != null, readingQueue,
            opening = articleNavigationInProgress, reloading = readingQueueReloading,
            onChange = { readingQueue = it },
            onDismiss = { readingQueue = readingQueue.close() },
            onRetryRead = {
                if (!readingQueueReloading) {
                    readingQueueReloading = true
                    scope.launch {
                        try { refresh() } finally { readingQueueReloading = false }
                    }
                }
            }) { entry ->
            readingQueue = readingQueue.copy(articleFailure = false)
            openArticle(entry, followArticleTrail = false, reportFailureWithSnackbar = false) { opened ->
                readingQueue = readingQueue.articleOpened(opened)
            }
        }
    }
    if (identifierOpen) {
        KnowledgeIdentifierDialog(allEntries, selectedRegion, onDismiss = { identifierOpen = false }) { entry ->
            identifierOpen = false
            openArticle(entry, followArticleTrail = false)
        }
    }
    if (comparisonOpen && comparisonEntries.size >= 2) {
        KnowledgeComparisonDialog(comparisonEntries, onDismiss = { comparisonOpen = false })
    }
    if (fieldQuizOpen) {
        KnowledgeFieldQuizDialog(
            entries = allEntries,
            onDismiss = { fieldQuizOpen = false },
            onOpenArticle = { entry -> openArticle(entry, followArticleTrail = false) }
        )
    }
    val selectedEntry = allEntries.firstOrNull { it.article.id == selectedArticleId }
    val selectedCollection = collections?.firstOrNull { it.id == selectedCollectionId }
    val recommendations = remember(selectedEntry, allEntries) { selectedEntry?.let { recommendKnowledgeEntries(it, allEntries) }.orEmpty() }
    val adjacentArticles = remember(selectedEntry, allEntries) { selectedEntry?.let { adjacentKnowledgeEntries(it, allEntries) } }
    val unavailablePersonalBrowse = (favoritesOnly || offlineOnly || recentOnly) &&
        (personalWarning != null || loadError != null)
    val hasActiveFilters = query.isNotBlank() || favoritesOnly || offlineOnly || availableOfflineOnly || recentOnly ||
        materialTypeFilter != null || sourceFilter != KnowledgeSourceFilter.ALL || sourceStatusFilter != null || selectedRegion != null || withPhoto || showArchive || regionQuery.isNotBlank() || seasonQuery.isNotBlank()
    val unfilteredSection = remember(allEntries, selectedSection, query.isNotBlank(), showArchive, favoritesOnly, recentOnly, availableOfflineOnly) {
        knowledgeBrowseScope(
            entries = allEntries,
            categories = if (query.isNotBlank()) null else selectedSection?.categories,
            archiveOnly = showArchive,
            includePersonalHistory = favoritesOnly || recentOnly,
            availableOfflineOnly = availableOfflineOnly
        )
    }
    val sectionEntries = remember(unfilteredSection, sourceFilter) {
        if (sourceFilter == KnowledgeSourceFilter.ALL) unfilteredSection
        else unfilteredSection.filter { sourceFilter.accepts(it.article) }
    }
    val fieldOfflineCounts = remember(allEntries) {
        val byCategory = knowledgeBrowseScope(allEntries, availableOfflineOnly = true)
            .groupingBy { it.article.category }.eachCount()
        KnowledgeBrowseSection.entries.associateWith { section ->
            section.categories.sumOf { byCategory[it] ?: 0 }
        }
    }
    var searchRetry by remember { mutableIntStateOf(0) }
    val searchKey = remember(sectionEntries, query, favoritesOnly, offlineOnly, materialTypeFilter, regionQuery, seasonQuery, sourceStatusFilter, selectedRegion, withPhoto, searchRetry) { Any() }
    val searchResult by produceState<Pair<Any, Result<List<KnowledgeEntry>>>?>(null, searchKey) {
        if (query.isNotBlank() || regionQuery.isNotBlank() || seasonQuery.isNotBlank()) kotlinx.coroutines.delay(150)
        val result = try { Result.success(withContext(Dispatchers.Default) {
            val searchContext = currentCoroutineContext()
            searchKnowledge(
                entries = sectionEntries,
                query = query,
                favoritesOnly = favoritesOnly,
                offlineOnly = offlineOnly,
                materialType = materialTypeFilter,
                regionQuery = regionQuery,
                seasonQuery = seasonQuery,
                sourceStatus = sourceStatusFilter,
                region = selectedRegion,
                withPhoto = withPhoto,
                checkCancellation = { searchContext.ensureActive() }
            )
        }) } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
        value = searchKey to result
    }
    val searchPending = searchResult?.first !== searchKey
    val currentSearch = searchResult?.takeIf { it.first === searchKey }?.second
    val searchFailed = currentSearch?.isFailure == true
    val filteredEntries = currentSearch?.getOrNull().orEmpty()
    val visibleEntries = remember(recentOnly, filteredEntries, showArchive) { if (recentOnly) recentKnowledge(filteredEntries, 30, includeArchive = showArchive) else filteredEntries }
    // Keep suggestions scoped to all currently selected filters, and never apply them automatically.
    val suggestionResult by produceState<Pair<Any, List<String>>?>(null, searchKey, recentOnly, searchPending, searchFailed, visibleEntries.isEmpty()) {
        value = null
        if (!searchPending && !searchFailed && !recentOnly && visibleEntries.isEmpty() && query.isNotBlank()) {
            val suggestions = try { withContext(Dispatchers.Default) {
                val searchContext = currentCoroutineContext()
                val eligible = searchKnowledge(sectionEntries, favoritesOnly = favoritesOnly, offlineOnly = offlineOnly,
                    materialType = materialTypeFilter, regionQuery = regionQuery, seasonQuery = seasonQuery,
                    sourceStatus = sourceStatusFilter, region = selectedRegion, withPhoto = withPhoto,
                    checkCancellation = { searchContext.ensureActive() })
                suggestKnowledgeQueries(eligible, query, checkCancellation = { searchContext.ensureActive() })
            } } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { emptyList() }
            value = searchKey to suggestions
        }
    }
    val querySuggestions = suggestionResult?.takeIf { it.first === searchKey }?.second.orEmpty()
    val showArticleResults = selectedSection != null || hasActiveFilters

    var searchPanelOpen by rememberSaveable { mutableStateOf(false) }

    fun resetBrowseState() {
        selectedSection = null
        query = ""
        favoritesOnly = false
        offlineOnly = false
        availableOfflineOnly = false
        recentOnly = false
        materialTypeFilter = null
        sourceStatusFilter = null
        sourceFilter = KnowledgeSourceFilter.ALL
        selectedRegion = null
        showArchive = false
        withPhoto = false
        regionQuery = ""
        seasonQuery = ""
        domainQuickFilter = DomainQuickFilter.ALL
    }
    fun navigateBack() {
        when {
            articleNavigationInProgress -> Unit
            selectedArticleId != null -> {
                val previousArticleId = articleTrail.lastOrNull()
                if (previousArticleId != null && allEntries.any { it.article.id == previousArticleId }) {
                    selectedArticleId = previousArticleId
                    articleTrail = articleTrail.dropLast(1)
                    articleOffsets = retainKnowledgeReaderOffsets(articleOffsets, articleTrail + previousArticleId)
                } else {
                    selectedArticleId = null
                    articleTrail = emptyList()
                    articleOffsets = arrayListOf()
                    readingQueue = readingQueue.returnFromReader()
                }
            }
            selectedCollectionId != null -> selectedCollectionId = null
            selectedSection != null || hasActiveFilters -> resetBrowseState()
            searchPanelOpen -> searchPanelOpen = false
            else -> onBack()
        }
    }
    BackHandler(
        enabled = selectedArticleId != null || selectedCollectionId != null || selectedSection != null ||
            hasActiveFilters || searchPanelOpen,
        onBack = ::navigateBack
    )

    var catalogueOverviewOpen by rememberSaveable { mutableStateOf(false) }
    val rootCatalogue = selectedEntry == null && selectedCollectionId == null && !showArticleResults
    val swissRoot = if (rootCatalogue && LocalDalveterVisualGrammar.current == DalveterVisualGrammar.SWISS)
        resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current) else null
    KnowledgeScreenLayout(
        header = {
        if (swissRoot != null) {
            KnowledgeSwissHeader(swissRoot, ::navigateBack, onFilters = { searchPanelOpen = !searchPanelOpen })
        } else if (rootCatalogue) {
            val colors = MaterialTheme.colorScheme
            val premium = isDalveterPremiumAppearance(LocalDalveterAppearanceSettings.current)
            Surface(color = colors.background) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = ::navigateBack, modifier = Modifier.size(48.dp).testTag("knowledge-catalogue-back")) {
                        KnowledgeCatalogueBadge(DalveterIconKey.BACK, size = 42.dp, backdropColor = colors.background,
                            containerColor = if (premium) colors.surface else colors.surfaceContainerHigh, contentColor = colors.onSurface, description = "Назад")
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        DikoraNatureMark(Modifier.size(width = 94.dp, height = 30.dp), colors.primary)
                        Text("DALVETER", style = MaterialTheme.typography.titleSmall.copy(letterSpacing = if (LocalDensity.current.fontScale >= 1.3f) 0.5.sp else 2.sp), color = colors.onBackground, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { searchPanelOpen = !searchPanelOpen }, modifier = Modifier.size(48.dp).testTag("knowledge-catalogue-search")) {
                        KnowledgeCatalogueBadge(DalveterIconKey.SEARCH, size = 42.dp, backdropColor = colors.background,
                            containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer, description = "Поиск и фильтры")
                    }
                }
            }
        } else DikoraModuleHeader(
            title = when {
                selectedEntry != null -> selectedEntry.article.category.label
                selectedCollection != null -> selectedCollection.name
                selectedSection != null -> selectedSection?.title ?: "Энциклопедия"
                else -> "Знания"
            },
            subtitle = when {
                selectedEntry != null -> "Справочная карточка · офлайн"
                selectedCollection != null -> "Личная подборка · ${selectedCollection.articleIds.size} материалов"
                selectedSection != null -> "Тематическая подборка · одна статья — одна запись"
                else -> "Энциклопедия природы России · офлайн"
            },
            icon = selectedEntry?.let { categoryIcon(it.article.category) }
                ?: selectedSection?.let { it.categories.firstOrNull()?.let(::categoryIcon) }
                ?: categoryIcon(KnowledgeCategory.GUIDES),
            onBack = ::navigateBack
        )
        initialArticleNotice?.let { Text(it, Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (pendingCreateRetry != null && !collectionEditorOpen) {
            PendingCollectionCreateBanner(
                retry = pendingCreateRetry,
                onRetry = { editingCollection = null; collectionEditorOpen = true }
            )
        }
        },
        filters = {
        if (selectedEntry == null && selectedCollectionId == null && (!rootCatalogue || searchPanelOpen || swissRoot != null)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = if (swissRoot != null) 18.dp else DikoraTokens.pageGutter, vertical = 5.dp).testTag("knowledge-search-field"),
                singleLine = true,
                shape = if (swissRoot != null) RectangleShape else DikoraTokens.controlRadius,
                colors = if (swissRoot != null) OutlinedTextFieldDefaults.colors(focusedContainerColor=swissRoot.panel,
                    unfocusedContainerColor=swissRoot.ink.copy(alpha=0.055f).compositeOver(swissRoot.panel), focusedBorderColor=swissRoot.accentText,
                    unfocusedBorderColor=swissRoot.hairline, focusedTextColor=swissRoot.ink,
                    unfocusedTextColor=swissRoot.ink, focusedLabelColor=swissRoot.accentText,
                    unfocusedLabelColor=swissRoot.ink) else OutlinedTextFieldDefaults.colors(),
                label = { Text("Поиск по энциклопедии") },
                placeholder = { Text("Вид, материал, регион или сезон") },
                leadingIcon = { DalveterStyledIcon(DalveterIconKey.SEARCH, modifier = Modifier.size(24.dp)) },
                trailingIcon = {
                    IconButton(onClick = { rememberSearch(query) }, modifier = Modifier.size(48.dp)) {
                        DalveterStyledIcon(DalveterIconKey.SEARCH, contentDescription = "Записать поиск в историю", modifier = Modifier.size(24.dp))
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { rememberSearch(query) })
            )
            if (swissRoot == null || searchPanelOpen) {
            searchHistoryError?.let {
                Text("История поиска недоступна: $it", modifier = Modifier.padding(horizontal = DikoraTokens.pageGutterCompact), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (query.isBlank() && !searchHistory.isNullOrEmpty()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutterCompact)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("НЕДАВНИЕ ПОИСКИ", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                        TextButton(onClick = ::clearSearchHistory) { Text("Очистить") }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        searchHistory.orEmpty().forEach { term ->
                            FilterChip(selected = false, onClick = { query = term; selectedSection = null }, label = { Text(term, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly; recentOnly = false }, enabled = personalWarning == null, label = { Text(if (personalWarning == null) "Избранное" else "Избранное недоступно") })
                FilterChip(selected = availableOfflineOnly, onClick = { availableOfflineOnly = !availableOfflineOnly }, label = { Text("Доступно офлайн") })
                FilterChip(selected = offlineOnly, onClick = { offlineOnly = !offlineOnly; recentOnly = false }, enabled = personalWarning == null, label = { Text(if (personalWarning == null) "Сохранено офлайн" else "Офлайн-список недоступен") })
                FilterChip(
                    selected = recentOnly,
                    onClick = {
                        recentOnly = !recentOnly
                        if (recentOnly) { favoritesOnly = false; offlineOnly = false }
                    },
                    enabled = personalWarning == null,
                    label = { Text(if (personalWarning == null) "Недавно просмотренные" else "История чтения недоступна") }
                )
                FilterChip(selected = false, onClick = { readingQueue = readingQueue.show(selectedRegion != null) }, enabled = !articleNavigationInProgress, label = { Text("К чтению") })
                Box {
                    FilterChip(selected = sourceFilter != KnowledgeSourceFilter.ALL,
                        onClick = { sourceMenu = true }, label = { Text(sourceFilter.label) })
                    DropdownMenu(expanded = sourceMenu, onDismissRequest = { sourceMenu = false }) {
                        KnowledgeSourceFilter.entries.forEach { option ->
                            DropdownMenuItem(text = { Text(option.label) }, onClick = {
                                sourceFilter = option
                                sourceMenu = false
                            })
                        }
                    }
                }
                FilterChip(selected = showAdvancedFilters, onClick = { showAdvancedFilters = !showAdvancedFilters }, label = { Text(if (showAdvancedFilters) "Скрыть фильтры" else "Фильтры") })
            }
            if (showAdvancedFilters) {
                KnowledgeDialogContent {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box {
                        TextButton(onClick = { showMaterialTypeMenu = true }) { Text("Тип: ${materialTypeFilter?.label ?: "любой"}") }
                        DropdownMenu(expanded = showMaterialTypeMenu, onDismissRequest = { showMaterialTypeMenu = false }) {
                            DropdownMenuItem(text = { Text("Любой тип") }, onClick = { materialTypeFilter = null; showMaterialTypeMenu = false })
                            KnowledgeMaterialType.entries.forEach { type ->
                                val count = sectionEntries.count { it.article.category.materialType() == type }
                                DropdownMenuItem(text = { Text("${type.label} · $count") }, onClick = { materialTypeFilter = type; showMaterialTypeMenu = false })
                            }
                        }
                    }
                    Box {
                        TextButton(onClick = { showSourceStatusMenu = true }) { Text("Проверка: ${sourceStatusFilter?.label ?: "любой статус"}") }
                        DropdownMenu(expanded = showSourceStatusMenu, onDismissRequest = { showSourceStatusMenu = false }) {
                            DropdownMenuItem(text = { Text("Любой статус") }, onClick = { sourceStatusFilter = null; showSourceStatusMenu = false })
                            KnowledgeSourceStatus.entries.forEach { status ->
                                val count = sectionEntries.count { it.article.sourceStatus == status }
                                DropdownMenuItem(text = { Text("${status.label} · $count") }, onClick = { sourceStatusFilter = status; showSourceStatusMenu = false })
                            }
                        }
                    }
                }
                Box {
                    TextButton(onClick = { regionMenu = true }) {
                        Text(selectedRegion?.label ?: "Выбрать регион России")
                    }
                    DropdownMenu(expanded = regionMenu, onDismissRequest = { regionMenu = false }) {
                        DropdownMenuItem(text = { Text("Все материалы") }, onClick = {
                            selectedRegion = null
                            regionMenu = false
                        })
                        KnowledgeRegion.entries.forEach { region ->
                            DropdownMenuItem(text = { Text(region.label) }, onClick = {
                                selectedRegion = region
                                showArchive = false
                                regionMenu = false
                            })
                        }
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = withPhoto, onClick = { withPhoto = !withPhoto }, label = { Text("С фотографией") })
                    FilterChip(selected = showArchive, onClick = {
                        showArchive = !showArchive
                        if (showArchive) selectedRegion = null
                    }, label = { Text("Архив") })
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutterCompact), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = regionQuery, onValueChange = { regionQuery = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Регион / территория") }, placeholder = { Text("Региональные поля каталога") })
                    OutlinedTextField(value = seasonQuery, onValueChange = { seasonQuery = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Сезон / период") }, placeholder = { Text("Сезонные заметки") })
                }
                Text("Фильтры региона и сезона ищут только в записанных полях каталога; они не определяют границы или актуальные сроки автоматически.", modifier = Modifier.padding(horizontal = DikoraTokens.pageGutterCompact), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (selectedSection != null || hasActiveFilters) {
                TextButton(
                    onClick = ::resetBrowseState,
                    enabled = !articleNavigationInProgress,
                    modifier = Modifier.padding(start = DikoraTokens.pageGutterCompact)
                ) {
                    Text(if (selectedSection != null) "← Все разделы · Сбросить фильтры" else "Сбросить фильтры")
                }
            }
            }
        }

        },
        body = {
        if (selectedEntry != null) {
            KnowledgeReader(
                entry = selectedEntry,
                readerScroll = readerScroll,
                onAskArticle = if (selectedEntry.article.isArchived || selectedEntry.article.sourceStatus == KnowledgeSourceStatus.WITHDRAWN) null
                    else onAskArticle?.let { ask -> { ask(selectedEntry.article) } },
                comparisonSelected = selectedEntry.article.id in comparisonIds,
                comparisonCount = comparisonEntries.size,
                onToggleComparison = { toggleComparison(selectedEntry.article.id) },
                onCompare = { comparisonOpen = true },
                textScalePercent = textScalePercent,
                onTextScalePercentChange = ::updateTextScalePercent,
                recommendations = recommendations,
                previousArticle = adjacentArticles?.first,
                nextArticle = adjacentArticles?.second,
                personalWarning = personalWarning,
                busy = mutationInProgress || articleNavigationInProgress,
                navigationBusy = articleNavigationInProgress,
                onFavorite = { favorite -> mutate({ repository.setFavorite(selectedEntry.article.id, favorite, selectedEntry.personal.isFavorite).getOrThrow() }) },
                onOffline = { saved -> mutate({ repository.setSavedOffline(selectedEntry.article.id, saved, selectedEntry.personal.isSavedOffline).getOrThrow() }) },
                onSaveNote = { note, baseline -> mutate({ repository.saveNote(selectedEntry.article.id, note, baseline).getOrThrow() }) },
                onAddToCollection = {
                    collectionActionMessage = null
                    collectionActionUncertain = false
                    addToCollectionArticleId = selectedEntry.article.id
                    showAddToCollectionDialog = true
                },
                collectionsEnabled = collections != null && collectionLoadError == null && !collectionMutationInProgress,
                onOpenRelated = { related -> openArticle(related, followArticleTrail = true) },
                onOpenAdjacent = { adjacent -> openArticle(adjacent, followArticleTrail = true) },
                onOpenGear = onOpenGear,
                onOpenPlanner = onOpenPlanner,
                onOpenJournal = onOpenJournal,
                onOpenSafety = onOpenSafety,
                allEntries = allEntries,
                onCompareWith = { other ->
                    comparisonIds = listOf(selectedEntry.article.id, other.article.id).distinct()
                    comparisonOpen = true
                }
            )
        } else if (selectedCollectionId != null) {
            when {
                collectionLoadError != null -> CollectionLoadFailure(
                    message = collectionLoadError.orEmpty(),
                    onRetry = { scope.launch { refreshCollections() } }
                )
                selectedCollection != null -> KnowledgeCollectionDetail(
                    collection = selectedCollection,
                    entries = allEntries,
                    busy = collectionMutationInProgress || collectionLoadError != null,
                    actionMessage = collectionActionMessage,
                    actionUncertain = collectionActionUncertain,
                    onOpenArticle = { entry -> openArticle(entry, followArticleTrail = false) },
                    onEdit = {
                        collectionActionMessage = null
                        collectionActionUncertain = false
                        editingCollection = selectedCollection
                        collectionEditorOpen = true
                    },
                    onDelete = {
                        collectionActionMessage = null
                        collectionActionUncertain = false
                        deleteCollectionTarget = selectedCollection
                    },
                    onAddArticles = {
                        collectionActionMessage = null
                        collectionActionUncertain = false
                        showArticlePicker = true
                    },
                    onRemoveArticle = { articleId -> performCollectionMutation({ collectionsRepository.removeArticle(selectedCollection.id, articleId) }) },
                    onReorder = { ordered -> performCollectionMutation({ collectionsRepository.reorderArticles(selectedCollection.id, ordered, expected = selectedCollection) }) }
                )
                collections == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    DikoraLoadingState(label = "Открываем подборку")
                }
                else -> CollectionLoadFailure(
                    message = "Подборка больше не найдена.",
                    onRetry = { selectedCollectionId = null }
                )
            }
        } else when {
            entries == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (loadError == null) DikoraLoadingState(label = "Открываем библиотеку")
                else DikoraErrorState(loadError.orEmpty(), onRetry = ::reload, modifier = Modifier.padding(DikoraTokens.pageGutter))
            }
            else -> LazyColumn(
                state = catalogueScroll,
                modifier = Modifier.weight(1f).padding(horizontal = if (swissRoot != null) 18.dp else DikoraTokens.pageGutter).testTag("knowledge-catalogue-list")
            ) {
                item(key = "catalog-header") {
                    Column {
                if (showArticleResults || searchPanelOpen) Text("Каталог v$catalogRevision", modifier = Modifier.padding(vertical = 5.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (rootCatalogue && swissRoot == null) {
                    TextButton(onClick = { catalogueOverviewOpen = !catalogueOverviewOpen }) {
                        Text(if (catalogueOverviewOpen) "Скрыть сведения о каталоге" else "Состояние каталога")
                    }
                    if (catalogueOverviewOpen) KnowledgeCatalogueOverviewPanel(allEntries)
                }
                loadError?.let { Text("$it Показаны последние доступные материалы.", modifier = Modifier.padding(bottom = 8.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                catalogWarning?.let { Text("Предупреждение каталога: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp)) }
                personalWarning?.let { Text("Личные заметки и избранное не прочитаны: $it. Статьи доступны только для чтения; исходные данные не изменены.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp)) }

                if (showArticleResults) {
                    Text(
                        when {
                            query.isNotBlank() -> "Результаты поиска по всей энциклопедии"
                            selectedSection != null -> selectedSection?.title.orEmpty()
                            favoritesOnly -> "Избранное"
                            offlineOnly -> "Сохранено офлайн"
                            availableOfflineOnly -> "Доступно офлайн"
                            recentOnly -> "Недавно просмотренные"
                            else -> "Материалы"
                        },
                        modifier = Modifier.padding(vertical = 6.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (unavailablePersonalBrowse) {
                        KnowledgeBrowseRecovery(
                            personalUnavailable = true,
                            busy = browseRetrying,
                            onRetry = ::reloadBrowse,
                            onBrowseCatalogue = { favoritesOnly = false; offlineOnly = false; recentOnly = false },
                            onClearQuery = null,
                        )
                    } else if (searchPending) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                            Text("Поиск материалов…", style = MaterialTheme.typography.bodyMedium)
                        }
                    } else if (searchFailed) {
                        DikoraErrorState(if (listOf(query, regionQuery, seasonQuery).any { it.length > 512 }) "Сократи запрос или фильтр до 512 символов." else "Не удалось выполнить поиск по каталогу.", onRetry = { searchRetry++ })
                    } else {
                        val activeDomainCategory = selectedSection?.categories?.singleOrNull()
                        val domainFilters = remember(activeDomainCategory) { domainQuickFiltersFor(activeDomainCategory) }
                        val activeFilter = if (domainQuickFilter in domainFilters) domainQuickFilter else DomainQuickFilter.ALL
                        val domainCount = remember(visibleEntries, activeFilter) {
                            if (activeFilter == DomainQuickFilter.ALL) visibleEntries.size
                            else visibleEntries.count { matchesDomainQuickFilter(it, activeFilter) }
                        }
                        Text(knowledgeResultCountLabel(domainCount), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (domainFilters.isNotEmpty()) {
                            val swissDomain = if (LocalDalveterVisualGrammar.current == DalveterVisualGrammar.SWISS)
                                resolveDalveterSwissPresentation(MaterialTheme.colorScheme, LocalDalveterAppearanceSettings.current)
                            else null
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                domainFilters.forEach { filter ->
                                    FilterChip(
                                        selected = activeFilter == filter,
                                        onClick = { domainQuickFilter = filter },
                                        label = { Text(filter.label) },
                                        modifier = Modifier.heightIn(min = DikoraTokens.touchTarget),
                                        colors = if (swissDomain != null) FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = swissDomain.actionFill,
                                            selectedLabelColor = swissDomain.actionInk
                                        ) else FilterChipDefaults.filterChipColors()
                                    )
                                }
                            }
                        }
                    }
                    if (!unavailablePersonalBrowse && !searchPending && !searchFailed && visibleEntries.isEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            KnowledgeEmptyState(if (favoritesOnly && query.isBlank()) "Избранное пока пусто" else "Материалы не найдены")
                            Text("Проверь формулировку запроса, региональные и сезонные поля или выбранные фильтры. Поиск выполняется только по данным, реально сохранённым в каталоге.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (querySuggestions.isNotEmpty()) {
                                Text("Возможно, другой поисковый запрос (не определение вида):", style = MaterialTheme.typography.bodySmall)
                                querySuggestions.forEach { suggestion ->
                                    TextButton(onClick = { query = suggestion }) { Text(suggestion) }
                                }
                            }
                            if (query.isNotBlank()) KnowledgeBrowseRecovery(
                                personalUnavailable = false, busy = false, onRetry = {}, onBrowseCatalogue = {},
                                onClearQuery = { query = "" },
                            )
                            TextButton(onClick = ::resetBrowseState) { Text("Сбросить поиск и фильтры") }
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { identifierOpen = true }) { Text("Определитель") }
                        FilterChip(selected = compactCards, onClick = { compactCards = !compactCards }, label = { Text("Компактно") })
                        TextButton(onClick = { comparisonOpen = true }, enabled = comparisonEntries.size >= 2) {
                            Text("Сравнить · ${comparisonEntries.size}/4")
                        }
                    }
                }
                    }
                }
                if (showArticleResults) {
                    val activeDomainCategory = selectedSection?.categories?.singleOrNull()
                    val effectiveDomainFilter = if (domainQuickFilter in domainQuickFiltersFor(activeDomainCategory)) domainQuickFilter else DomainQuickFilter.ALL
                    val displayedEntries = if (unavailablePersonalBrowse) emptyList()
                        else if (effectiveDomainFilter == DomainQuickFilter.ALL) visibleEntries
                        else visibleEntries.filter { matchesDomainQuickFilter(it, effectiveDomainFilter) }
                    items(displayedEntries, key = { "article:${it.article.id}" }) { entry ->
                        Column {
                        if (compactCards) {
                            TextButton(onClick = { openArticle(entry, followArticleTrail = false) }) {
                                Text(entry.article.title, style = MaterialTheme.typography.titleSmall)
                            }
                        } else KnowledgeArticleCard(
                            entry = entry,
                            repository = repository,
                            personalWritable = personalWarning == null,
                            onOpen = { openArticle(entry, followArticleTrail = false) },
                            onFavorite = { favorite -> mutate({ repository.setFavorite(entry.article.id, favorite, entry.personal.isFavorite).getOrThrow() }) }
                        )
                        val selected = entry.article.id in comparisonIds
                        TextButton(
                            onClick = { toggleComparison(entry.article.id) },
                            enabled = selected || comparisonIds.size < 4
                        ) { Text(if (selected) "Убрать из сравнения" else "Добавить к сравнению") }
                        Spacer(Modifier.height(9.dp))
                        }
                    }
                } else {
                item(key = "catalog-home") {
                  Column {
                    val appearance = LocalDalveterAppearanceSettings.current
                    val colors = MaterialTheme.colorScheme
                    val compact = appearance.density == AppearanceDensity.COMPACT
                    val premium = isDalveterPremiumAppearance(appearance)
                    val normalHomeStyle = resolveDalveterV2Presentation(appearance, colors)
                        ?.let { it.strength > 0f } == true && LocalDensity.current.fontScale < 1.3f &&
                        LocalConfiguration.current.screenWidthDp >= 360
                    if (swissRoot != null) {
                        Text("КАТАЛОГ", modifier = Modifier.padding(vertical = 5.dp).semantics { heading() },
                            style = MaterialTheme.typography.labelLarge.copy(fontSize=13.sp,lineHeight=18.sp,
                                letterSpacing=0.8.sp,fontWeight=FontWeight(780)), color=swissRoot.accentText)
                        Text("${allEntries.count { !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }} материалов · ${allEntries.count { !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN && it.article.isOfflineAvailable }} офлайн",
                            modifier=Modifier.testTag("knowledge-catalogue-count"), style=MaterialTheme.typography.bodySmall, color=swissRoot.mutedInk)
                    } else if (normalHomeStyle) {
                        val catalogueCount = "${allEntries.count { !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }} материалов · ${allEntries.count { !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN && it.article.isOfflineAvailable }} офлайн"
                        KnowledgeHomeStyleHero(catalogueCount, onIdentifier = { identifierOpen = true })
                    } else {
                        val heroBackdrop = if (premium) colors.surface else colors.surfaceContainerHigh
                        val cardShape = RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 32.dp else 24.dp)
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("knowledge-catalogue-hero"),
                            shape = cardShape,
                            colors = CardDefaults.cardColors(containerColor = heroBackdrop, contentColor = colors.onSurface),
                            border = if (premium) null else BorderStroke(1.dp, colors.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().heightIn(min = 152.dp).padding(if (compact) 12.dp else 16.dp),
                                verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)) {
                                KnowledgeCatalogueBadge(DalveterIconKey.BOOK, size = 48.dp, backdropColor = heroBackdrop,
                                    containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
                                    tag = "knowledge-catalogue-book")
                                Text("База знаний", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = colors.onSurface)
                                Text("Природа России: виды, особенности, сезоны и практические советы", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                                val countColor = if (premium) colors.onSurface else colors.onPrimaryContainer
                                Surface(shape = RoundedCornerShape(if (premium) {
                                    if (appearance.cardShape == AppearanceCardShape.ROUNDED) 18.dp else 14.dp
                                } else 12.dp), color = if (premium) colors.surfaceContainerHigh else colors.primaryContainer,
                                    contentColor = countColor) {
                                    Text("${allEntries.count { !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }} материалов · ${allEntries.count { !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN && it.article.isOfflineAvailable }} офлайн",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp).testTag("knowledge-catalogue-count"), style = MaterialTheme.typography.bodyMedium, color = countColor)
                                }
                                Text("Статус проверки указан в каждой статье.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                        }
                        DikoraPrimaryButton(
                            onClick = { identifierOpen = true },
                            modifier = Modifier.fillMaxWidth().testTag("knowledge-catalogue-identifier")
                        ) {
                            DalveterStyledIcon(DalveterIconKey.SEARCH, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Определитель по признакам", modifier = Modifier.weight(1f, fill = false))
                        }
                    }
                    Text("Совпадения в каталоге не подтверждают вид или съедобность.", modifier = Modifier.padding(vertical = 6.dp),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (swissRoot == null) {
                        Text("Разделы природы", modifier = Modifier.padding(top = 12.dp, bottom = 8.dp).semantics { heading() },
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Подборки могут пересекаться. Каждая статья остаётся одной записью.",
                            modifier = Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                  }
                }
                item(key = "catalog-category-grid") {
                    val counts = remember(allEntries) {
                        KnowledgeBrowseSection.entries.associateWith { section ->
                            knowledgeBrowseScope(allEntries, section.categories).size
                        }
                    }
                    val preferred = if (swissRoot != null) listOf(KnowledgeBrowseSection.PLANTS_FUNGI, KnowledgeBrowseSection.FUNGI,
                        KnowledgeBrowseSection.FISHES, KnowledgeBrowseSection.MAMMALS, KnowledgeBrowseSection.BIRDS, KnowledgeBrowseSection.METHODS)
                    else listOf(KnowledgeBrowseSection.FISHES, KnowledgeBrowseSection.MAMMALS,
                        KnowledgeBrowseSection.BIRDS, KnowledgeBrowseSection.FUNGI,
                        KnowledgeBrowseSection.PLANTS_FUNGI, KnowledgeBrowseSection.METHODS)
                    val remaining = KnowledgeBrowseSection.entries.filterNot { it in preferred || it == KnowledgeBrowseSection.SEASONAL }
                    var expanded by rememberSaveable { mutableStateOf(false) }
                    if (swissRoot != null) {
                        Column(Modifier.fillMaxWidth().testTag("knowledge-swiss-categories")) {
                            (preferred + (if (expanded) remaining else emptyList()) + listOf(KnowledgeBrowseSection.SEASONAL)).forEach { section ->
                                KnowledgeSwissCategoryRow(section, counts.getValue(section), swissRoot, onOpen={ selectedSection = section })
                            }
                            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RectangleShape) {
                                Text(if (expanded) "Свернуть дополнительные разделы" else "Все разделы · ${KnowledgeBrowseSection.entries.size}", color=swissRoot.accentText)
                            }
                        }
                    } else BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val covers = remember(allEntries) {
                        KnowledgeBrowseSection.entries.associateWith { section ->
                            knowledgeBrowseScope(allEntries, section.categories).firstOrNull { !it.article.imageAssetPath.isNullOrBlank() }?.article
                        }
                    }
                        val columns = ru.dikora.app.ui.theme.dikoraGridColumns(maxWidth.value, LocalDensity.current.fontScale, 2)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            (preferred + if (expanded) remaining else emptyList()).chunked(columns).forEach { group ->
                                val paired = group.size > 1
                                Row(Modifier.fillMaxWidth().then(if (paired) Modifier.height(IntrinsicSize.Min) else Modifier),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    group.forEach { section ->
                                        KnowledgeSectionTile(section, counts.getValue(section), { selectedSection = section },
                                            Modifier.weight(1f).then(if (paired) Modifier.fillMaxHeight() else Modifier),
                                            covers[section], stretchToRow = paired)
                                    }
                                    repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                            KnowledgeSectionTile(KnowledgeBrowseSection.SEASONAL, counts.getValue(KnowledgeBrowseSection.SEASONAL),
                                { selectedSection = KnowledgeBrowseSection.SEASONAL }, Modifier.fillMaxWidth(), null)
                            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (expanded) "Свернуть дополнительные разделы" else "Все разделы · ${KnowledgeBrowseSection.entries.size}")
                            }
                        }
                    }
                }
                if (swissRoot != null) item(key="catalog-swiss-support") {
                    Column(Modifier.fillMaxWidth(), verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text("Подборки могут пересекаться. Каждая статья остаётся одной записью.", style=MaterialTheme.typography.bodySmall,color=swissRoot.mutedInk)
                        TextButton(onClick={catalogueOverviewOpen=!catalogueOverviewOpen},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RectangleShape) {
                            Text(if(catalogueOverviewOpen) "Скрыть сведения о каталоге" else "Состояние каталога",color=swissRoot.accentText)
                        }
                        if(catalogueOverviewOpen) KnowledgeCatalogueOverviewPanel(allEntries)
                        Text("Статус проверки указан в каждой статье.",style=MaterialTheme.typography.bodySmall,color=swissRoot.mutedInk)
                        Text("Совпадения в каталоге не подтверждают вид или съедобность.",style=MaterialTheme.typography.bodySmall,color=swissRoot.mutedInk)
                        Button(onClick={identifierOpen=true},modifier=Modifier.fillMaxWidth().heightIn(min=53.dp).testTag("knowledge-catalogue-identifier"),
                            shape=dalveterSwissActionShape((LocalConfiguration.current.screenWidthDp-36).toFloat(),LocalDensity.current.fontScale),
                            colors=ButtonDefaults.buttonColors(containerColor=swissRoot.actionFill,contentColor=swissRoot.actionInk),
                            contentPadding=PaddingValues(start=15.dp,end=27.dp,top=10.dp,bottom=10.dp)) {
                            Text("Определитель по признакам",modifier=Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward,contentDescription=null,modifier=Modifier.size(24.dp))
                        }
                    }
                }
                item(key = "catalog-seasonal-spotlight") {
                    KnowledgeSeasonalSpotlightSection(
                        entries = allEntries,
                        onOpenArticle = { entry -> openArticle(entry, followArticleTrail = false) }
                    )
                }
                item(key = "catalog-field-quiz-entry") {
                    OutlinedButton(
                        onClick = { fieldQuizOpen = true },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
                        shape = DikoraTokens.controlRadius
                    ) {
                        Text("Полевая проверка знаний (офлайн)")
                    }
                }
                item(key = "catalog-field-preparation") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Подготовка к выезду", modifier = Modifier.padding(top = 16.dp).semantics { heading() },
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        val fieldSections = listOf(KnowledgeBrowseSection.FISHING_PRACTICE, KnowledgeBrowseSection.HUNTING_PRACTICE,
                            KnowledgeBrowseSection.SAFETY, KnowledgeBrowseSection.GEAR, KnowledgeBrowseSection.SEASONAL)
                        val appearance = LocalDalveterAppearanceSettings.current
                        val colors = MaterialTheme.colorScheme
                        val premium = isDalveterPremiumAppearance(appearance)
                        val largeText = LocalDensity.current.fontScale >= 1.3f
                        fieldSections.forEach { section ->
                            Card(onClick = {
                                resetBrowseState()
                                selectedSection = section
                                availableOfflineOnly = true
                            }, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget),
                                shape = if (premium) RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 28.dp else 22.dp) else DikoraTokens.cardRadius,
                                colors = CardDefaults.cardColors(containerColor = colors.surface),
                                border = BorderStroke(1.dp, colors.outlineVariant)) {
                                Row(Modifier.padding(if (premium && appearance.density == AppearanceDensity.COMPACT) 12.dp else 14.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (premium) 10.dp else 12.dp)) {
                                    if (premium) Surface(shape = RoundedCornerShape(12.dp), color = colors.primaryContainer) {
                                        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                                            DalveterAssetIcon(categoryResource(section.categories.first()), contentDescription = null,
                                                tint = colors.onPrimaryContainer, modifier = Modifier.size(24.dp))
                                        }
                                    } else DalveterAssetIcon(categoryResource(section.categories.first()), contentDescription = null,
                                        tint = colors.primary, modifier = Modifier.size(26.dp))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(section.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("Офлайн: ${fieldOfflineCounts.getValue(section)}", style = MaterialTheme.typography.labelMedium)
                                        Text(section.description, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (!premium) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                                    else if (!largeText) DikoraForwardChevron(backdropColor = colors.surface)
                                }
                            }
                        }
                    }
                }
                item(key = "catalog-home-personal") {
                  Column {
                    val favoriteEntries = allEntries.filter { it.personal.isFavorite }
                    if (favoriteEntries.isNotEmpty()) {
                        Text("ИЗБРАННЫЕ МАТЕРИАЛЫ · ${favoriteEntries.size}", modifier = Modifier.padding(top = 15.dp, bottom = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        favoriteEntries.take(4).forEach { entry ->
                            KnowledgeRelatedArticleCard(entry, textScalePercent, enabled = !articleNavigationInProgress) { openArticle(entry, followArticleTrail = false) }
                        }
                    }
                    val recentlyViewed = recentKnowledge(allEntries, 4)
                    if (recentlyViewed.isNotEmpty()) {
                        Text("НЕДАВНО ПРОСМОТРЕННЫЕ · ${allEntries.count { it.personal.lastViewedAt != null }}", modifier = Modifier.padding(top = 15.dp, bottom = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        recentlyViewed.forEach { entry ->
                            KnowledgeRelatedArticleCard(entry, textScalePercent, enabled = !articleNavigationInProgress) { openArticle(entry, followArticleTrail = false) }
                        }
                    }
                    MyCollectionsPanel(
                        collections = collections,
                        collectionLoadError = collectionLoadError,
                        entries = allEntries,
                        busy = collectionMutationInProgress,
                        onRetry = { scope.launch { refreshCollections() } },
                        onCreate = { editingCollection = null; collectionEditorOpen = true },
                        onCreateSuggested = { name ->
                            performCollectionMutation(action = { collectionsRepository.createCollection(name) })
                        },
                        onOpen = { selectedCollectionId = it.id; collectionActionMessage = null }
                    )
                }

                  }
                }
                item(key = "catalog-personal") {
                  Column {
                val currentArticleIds = allEntries.mapTo(mutableSetOf()) { it.article.id }
                val retiredRecords = rawPersonalRecords.filterNot { it.articleId in currentArticleIds }
                if (retiredRecords.isNotEmpty()) {
                    Text("ЛИЧНЫЕ ЗАПИСИ БЕЗ СТАТЬИ В ТЕКУЩЕМ КАТАЛОГЕ", modifier = Modifier.padding(top = 16.dp, bottom = 7.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    retiredRecords.forEach { record ->
                        Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(13.dp)) {
                                Text("ID статьи: ${record.articleId}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${if (record.isFavorite) "В избранном" else "Не в избранном"} · ${if (record.isSavedOffline) "сохранено офлайн" else "не сохранено офлайн"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (record.note.isNotBlank()) Text(record.note, modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                LocalExportButton(
                                    request = ru.dikora.app.data.export.LocalExportRequest("KNOWLEDGE", "PERSONAL_RECORD", record.articleId, "KNOWLEDGE-${record.articleId}", requiresStoredPersonalRow = true)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Spacer(Modifier.height(88.dp))
                  }
                }
            }
        }
        },
        snackbar = snackbar
    )

    KnowledgeDialogContent {
    if (collectionEditorOpen) {
        CollectionEditorDialog(
            repository = collectionsRepository,
            collection = editingCollection,
            pendingCreate = pendingCreateRetry,
            onPendingCreate = onPendingCreateRetryChange,
            onDismiss = {
                if (!collectionMutationInProgress) {
                    collectionEditorOpen = false
                    if (reopenAddDialogAfterCreate && pendingCreateRetry == null) {
                        reopenAddDialogAfterCreate = false
                        showAddToCollectionDialog = true
                    }
                }
            },
            onSaved = {
                collectionEditorOpen = false
                editingCollection = null
                onPendingCreateRetryChange(null)
                scope.launch {
                    refreshCollections()
                    if (reopenAddDialogAfterCreate) {
                        reopenAddDialogAfterCreate = false
                        showAddToCollectionDialog = true
                    }
                }
            }
        )
    }
    val addArticleId = addToCollectionArticleId
    if (showAddToCollectionDialog && addArticleId != null) {
        AddArticleToCollectionsDialog(
            articleId = addArticleId,
            collections = collections,
            loadError = collectionLoadError,
            busy = collectionMutationInProgress,
            actionMessage = collectionActionMessage,
            actionUncertain = collectionActionUncertain,
            onRetry = { scope.launch { refreshCollections() } },
            onCreateCollection = {
                showAddToCollectionDialog = false
                reopenAddDialogAfterCreate = true
                editingCollection = null
                collectionEditorOpen = true
            },
            onConfirm = { ids -> addArticleToSelectedCollections(addArticleId, ids) },
            onDismiss = { if (!collectionMutationInProgress) showAddToCollectionDialog = false }
        )
    }
    if (showArticlePicker && selectedCollection != null) {
        AddArticlesToCollectionDialog(
            collection = selectedCollection,
            entries = allEntries,
            busy = collectionMutationInProgress,
            actionMessage = collectionActionMessage,
            actionUncertain = collectionActionUncertain,
            onConfirm = { ids ->
                performCollectionMutation(
                    action = { collectionsRepository.addArticles(selectedCollection.id, ids) },
                    onSuccess = { showArticlePicker = false }
                )
            },
            onDismiss = { if (!collectionMutationInProgress) showArticlePicker = false }
        )
    }
    deleteCollectionTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!collectionMutationInProgress) deleteCollectionTarget = null },
            title = { Text("Удалить подборку?") },
            text = {
                Column {
                    Text("Будет удалена только подборка «${target.name}». Статьи и личные заметки останутся без изменений.")
                    collectionActionMessage?.let { Text(it, modifier = Modifier.padding(top = 8.dp), color = if (collectionActionUncertain) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !collectionMutationInProgress && collectionLoadError == null,
                    onClick = {
                        performCollectionMutation(
                            action = { collectionsRepository.deleteCollection(target.id, expected = target) },
                            onSuccess = {
                                deleteCollectionTarget = null
                                selectedCollectionId = null
                                collectionActionMessage = null
                            },
                            onUncertainResolved = {
                                collectionLoadError == null && collections?.none { it.id == target.id } == true
                            }
                        )
                    }
                ) { Text(if (collectionMutationInProgress) "Удаляем…" else "Удалить") }
            },
            dismissButton = { TextButton(onClick = { deleteCollectionTarget = null }, enabled = !collectionMutationInProgress) { Text("Отмена") } }
        )
    }
    }
}

/** Russian result-count label; the numeric count and search state remain unchanged. */
internal fun knowledgeResultCountLabel(count: Int): String {
    require(count >= 0)
    val noun = when {
        count % 100 in 11..14 -> "материалов"
        count % 10 == 1 -> "материал"
        count % 10 in 2..4 -> "материала"
        else -> "материалов"
    }
    return "$count $noun"
}

/** Explicit Swiss root title and functional original back/filter targets. */
@Composable
private fun KnowledgeSwissHeader(swiss: DalveterSwissTokens,onBack:()->Unit,onFilters:()->Unit) {
    val font=LocalDensity.current.fontScale
    Column(Modifier.fillMaxWidth().background(swiss.canvas).padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(swiss.hairline))
        Text("Энциклопедия",modifier=Modifier.fillMaxWidth().semantics{heading()},style=MaterialTheme.typography.titleLarge.copy(
            fontSize=if(font>=1.3f)22.sp else 31.sp,lineHeight=if(font>=1.3f)28.sp else 36.sp,
            letterSpacing=if(font>=1.3f)0.sp else (-1.2).sp,fontWeight=FontWeight(780)),color=swiss.ink)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text("Наблюдай и узнавай природу",modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium.copy(fontSize=12.sp,lineHeight=16.sp),color=swiss.mutedInk)
            IconButton(onClick=onFilters,modifier=Modifier.size(48.dp).testTag("knowledge-catalogue-search")) {
                Icon(Icons.Rounded.Search,contentDescription="Поиск и фильтры",tint=swiss.iconInk)
            }
            IconButton(onClick=onBack,modifier=Modifier.size(48.dp).testTag("knowledge-catalogue-back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack,contentDescription="Назад",tint=swiss.iconInk)
            }
        }
    }
}

/** These are landscape illustrations of a category, not an article, species ID, or location claim.
 * Actual species photographs and attribution are left to the existing article results/reader. */
@Composable
private fun KnowledgeSwissCategoryRow(section:KnowledgeBrowseSection,count:Int,swiss:DalveterSwissTokens,onOpen:()->Unit) {
    val config=LocalConfiguration.current;val font=LocalDensity.current.fontScale
    val appearance=LocalDalveterAppearanceSettings.current
    val canonical=appearance.basePalette==AppearanceBasePalette.SWISS
    val showArt=(canonical || (appearance.glassMode!=AppearanceGlassMode.OFF&&appearance.glassIntensity>0)) &&
        config.screenWidthDp>=360 && config.screenHeightDp>=640 && font.isFinite() && font>0f && font<=1.15f
    val path=if(!showArt)null else when(section){
        KnowledgeBrowseSection.PLANTS_FUNGI -> "images/dalveter/themes-v2/taiga.webp"
        KnowledgeBrowseSection.FUNGI -> "images/dalveter/themes-v2/wood.webp"
        KnowledgeBrowseSection.FISHES -> "images/dalveter/themes-v2/lake.webp"
        KnowledgeBrowseSection.MAMMALS -> "images/dalveter/swiss/community/forest.webp"
        else -> null
    }
    val caption=if(section==KnowledgeBrowseSection.MAMMALS) "Иллюстрация · CC0" else "Иллюстрация DALVETER"
    val tag="knowledge-swiss-section-${section.name}"
    Column(Modifier.fillMaxWidth().heightIn(min=48.dp).background(swiss.panel).testTag(tag)
        .clickable(role=Role.Button,onClick=onOpen)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(swiss.hairline))
        Row(Modifier.fillMaxWidth().heightIn(min=if(path!=null)124.dp else 66.dp).padding(vertical=10.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
            if(path!=null) DikoraAssetImage(path,null,Modifier.size(118.dp,104.dp).testTag("$tag-illustration"),
                shape=RectangleShape,maxEdge=384)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                DalveterAssetIcon(categoryResource(section.categories.first()),contentDescription=null,modifier=Modifier.size(24.dp),tint=swiss.iconInk)
                Text(section.title,modifier=Modifier.fillMaxWidth(),style=MaterialTheme.typography.titleMedium.copy(fontSize=21.sp,lineHeight=26.sp,fontWeight=FontWeight(750)),color=swiss.ink)
                Text(section.description,style=MaterialTheme.typography.bodySmall.copy(fontSize=12.sp,lineHeight=16.sp),color=swiss.mutedInk)
                Text("$count материалов",style=MaterialTheme.typography.labelSmall,color=swiss.mutedInk)
                if(path!=null)Text(caption,style=MaterialTheme.typography.labelSmall,color=swiss.mutedInk)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward,contentDescription=null,tint=swiss.accentText,modifier=Modifier.size(23.dp))
        }
    }
}

/** Non-map Knowledge-only adaptation of actual Home card grammar.
 * Keeps a single real identifier action, public counts and editorial caution outside. */
@Composable
private fun KnowledgeHomeStyleHero(catalogueCount: String, onIdentifier: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val compact = appearance.density == AppearanceDensity.COMPACT
    val chrome = remember(colors, appearance.glassMode, appearance.glassIntensity) {
        homeDashboardChromeTokens(colors, appearance.glassMode, appearance.glassIntensity)
    }
    // Same Home tint/rim recipe. Conservative sRGB bounding-box check for the
    // entire gradient segment against actual title/subtitle/status ink; the
    // already-validated V2 safe tokens are fallback when extra depth would drop contrast.
    val safeV2 = resolveDalveterV2Presentation(appearance, colors)
    val inks = listOf(colors.onSurface, colors.onSurfaceVariant)
    fun segmentSafe(a: Color, b: Color): Boolean {
        val low = Color(minOf(a.red,b.red), minOf(a.green,b.green), minOf(a.blue,b.blue)).luminance()
        val high = Color(maxOf(a.red,b.red), maxOf(a.green,b.green), maxOf(a.blue,b.blue)).luminance()
        return inks.all { ink ->
            val l = ink.luminance()
            when {
                l < low -> (low + 0.05f) / (l + 0.05f) >= 4.5f
                l > high -> (l + 0.05f) / (high + 0.05f) >= 4.5f
                else -> false
            }
        }
    }
    val top = if (segmentSafe(chrome.top, chrome.center)) chrome.top else safeV2?.top ?: chrome.center
    val bottom = if (segmentSafe(chrome.center, chrome.bottom)) chrome.bottom else safeV2?.bottom ?: chrome.center
    val shape = RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 32.dp else 26.dp)
    val actionShape = RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 20.dp else 16.dp)
    val actionContainer = colors.primary
    val actionInk = colors.onPrimary
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("knowledge-catalogue-hero"),
        shape = shape, colors = CardDefaults.cardColors(containerColor = colors.surface, contentColor = colors.onSurface),
        border = BorderStroke(1.dp, Brush.verticalGradient(listOf(chrome.rimTop, chrome.rimCenter, chrome.rimBottom))),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
        Column(Modifier.fillMaxWidth().heightIn(min = 198.dp)
            .background(Brush.verticalGradient(0f to top, 0.34f to chrome.center, 1f to bottom))
            .padding(horizontal = 16.dp, vertical = if (compact) 10.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(Modifier.size(52.dp).testTag("knowledge-catalogue-book"), shape = RoundedCornerShape(18.dp),
                    color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
                    border = BorderStroke(1.dp, colors.onPrimaryContainer.copy(alpha = 0.14f)), shadowElevation = 1.dp) {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
                        colors.surface.copy(alpha = 0.12f), Color.Transparent,
                    ))), contentAlignment = Alignment.Center) {
                        DalveterStyledIcon(DalveterIconKey.BOOK, contentDescription = null,
                            modifier = Modifier.size(28.dp), tint = colors.onPrimaryContainer)
                    }
                }
                Column(Modifier.weight(1f)) { KnowledgeHomeMeasuredTitle() }
            }
            KnowledgeHomeHeroDescription(catalogueCount)
            Button(onClick = onIdentifier, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .testTag("knowledge-catalogue-identifier"), shape = actionShape,
                colors = ButtonDefaults.buttonColors(containerColor = actionContainer, contentColor = actionInk),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(DikoraForwardChevronBadgeSize), contentAlignment = Alignment.Center) {
                        DalveterStyledIcon(DalveterIconKey.SEARCH, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    Text("Определитель по признакам", modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    DikoraForwardChevron(Modifier.testTag("knowledge-v2-identifier-arrow"), backdropColor = actionContainer)
                }
            }
        }
    }
}

@Composable
private fun KnowledgeHomeHeroDescription(catalogueCount: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Природа России: виды, особенности, сезоны и практические советы",
            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        HomeDashboardInfoPanel {
            Text(catalogueCount, modifier = Modifier.testTag("knowledge-catalogue-count"),
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
        }
        Text("Статус проверки указан в каждой статье.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

/** Home-like measured header, no explicit maximum height or font scaling override. */
@Composable
private fun KnowledgeHomeMeasuredTitle() {
    val style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp,
        letterSpacing = 0.sp, fontWeight = FontWeight.Bold)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
        val measured = measurer.measure(androidx.compose.ui.text.AnnotatedString("База знаний"), style = style,
            constraints = androidx.compose.ui.unit.Constraints(minWidth = widthPx, maxWidth = widthPx))
        val lastBottom = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
        val heightPx = kotlin.math.ceil(maxOf(measured.size.height.toFloat(), measured.multiParagraph.height, lastBottom)).toInt()
        Text("База знаний", modifier = Modifier.fillMaxWidth()
            .heightIn(min = with(density) { heightPx.toDp() + 2.dp }).semantics { heading() },
            style = style, color = MaterialTheme.colorScheme.onSurface)
    }
}

// These deliberately non-inline composition boundaries keep the screen's generated
// DEX method smaller. Keep state and callbacks in KnowledgeScreen; no extra layout
// or state owner is introduced. Validate on ART, not only on JVM/Robolectric.
/** Premium catalogue chrome only, on a known opaque backing. The surrounding IconButton owns its action. */
@Composable
private fun KnowledgeCatalogueBadge(key: DalveterIconKey, size: androidx.compose.ui.unit.Dp,
    backdropColor: Color, containerColor: Color, contentColor: Color, description: String? = null, tag: String? = null) {
    val appearance = LocalDalveterAppearanceSettings.current
    val premium = isDalveterPremiumAppearance(appearance)
    val badgeModifier = Modifier.size(size).then(if (tag == null) Modifier else Modifier.testTag(tag))
    val glyph: @Composable (Modifier, Color) -> Unit = { modifier, tint ->
        DalveterStyledIcon(key, contentDescription = description, modifier = modifier, tint = tint)
    }
    if (premium) {
        val finish = when (appearance.glassMode) {
            AppearanceGlassMode.OFF -> DalveterGlassFinish.OFF
            AppearanceGlassMode.FROST -> DalveterGlassFinish.FROST
            AppearanceGlassMode.CLEAR -> DalveterGlassFinish.CLEAR
        }
        DalveterGlassChrome(modifier = badgeModifier,
            shape = RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 16.dp else 13.dp),
            containerColor = containerColor, contentColor = contentColor,
            outlineColor = contentColor.copy(alpha = 0.18f), effectsEnabled = true,
            depth = DalveterGlassDepth.BADGE, backdropColor = backdropColor, glassMode = finish,
            intensity = appearance.glassIntensity) {
            glyph(Modifier.align(Alignment.Center).size(if (size >= 48.dp) 28.dp else 24.dp), androidx.compose.material3.LocalContentColor.current)
        }
    } else Box(badgeModifier.background(containerColor, CircleShape), contentAlignment = Alignment.Center) {
        glyph(Modifier.size(if (size >= 48.dp) 28.dp else 24.dp), contentColor)
    }
}

@Composable
private fun KnowledgeScreenLayout(
    header: @Composable () -> Unit,
    filters: @Composable () -> Unit,
    body: @Composable ColumnScope.() -> Unit,
    snackbar: SnackbarHostState
) {
    Column(Modifier.fillMaxSize()) {
        header()
        filters()
        body()
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun KnowledgeDialogContent(content: @Composable () -> Unit) {
    content()
}

@Composable
private fun PendingCollectionCreateBanner(retry: KnowledgeCollectionCreateRetry, onRetry: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 6.dp),
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Не подтверждено создание «${retry.name}». Повтор использует тот же ID.",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            TextButton(onClick = onRetry) { Text("Проверить") }
        }
    }
}

@Composable
private fun MyCollectionsPanel(
    collections: List<KnowledgeCollection>?,
    collectionLoadError: String?,
    entries: List<KnowledgeEntry>,
    busy: Boolean,
    onRetry: () -> Unit,
    onCreate: () -> Unit,
    onCreateSuggested: (String) -> Unit,
    onOpen: (KnowledgeCollection) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("МОИ ПОДБОРКИ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("Личные списки материалов", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!collections.isNullOrEmpty()) {
                TextButton(onClick = onCreate, enabled = !busy && collectionLoadError == null) { Text("Создать") }
            }
        }
        val suggestedNames = listOf(
            "Подготовка к рыбалке", "Зимняя рыбалка", "Охотничий сезон",
            "Следы животных", "Безопасность в лесу", "Мои справочники"
        )
        val existingNames = collections.orEmpty().mapTo(mutableSetOf()) { it.name.lowercase(Locale.ROOT) }
        val unusedSuggestions = suggestedNames.filterNot { it.lowercase(Locale.ROOT) in existingNames }
        if (collections != null && collectionLoadError == null && unusedSuggestions.isNotEmpty()) {
            Text("ПУСТЫЕ ЗАГОТОВКИ · добавь материалы самостоятельно", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                unusedSuggestions.forEach { name ->
                    FilterChip(selected = false, onClick = { onCreateSuggested(name) }, enabled = !busy, label = { Text(name) })
                }
            }
        }
        val overview = knowledgeCollectionOverviewState(collections, collectionLoadError)
        when (overview) {
            is KnowledgeCollectionOverviewState.Error -> CollectionLoadFailure(overview.message, onRetry)
            KnowledgeCollectionOverviewState.Loading -> Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
            KnowledgeCollectionOverviewState.Empty -> Card(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                shape = DikoraTokens.cardRadius,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Создай подборку для своих маршрутов и тем.", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onCreate, enabled = !busy) { Text("Создать подборку") }
                }
            }
            is KnowledgeCollectionOverviewState.Items -> overview.collections.forEach { collection ->
                val entriesById = entries.associateBy { it.article.id }
                val unresolvedCount = unresolvedCollectionArticleCount(collection, entriesById)
                Card(
                    onClick = { onOpen(collection) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    shape = DikoraTokens.cardRadius,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(collection.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                buildString {
                                    append("Материалов: ${collection.articleIds.size}")
                                    if (unresolvedCount > 0) append(" · нет в каталоге: $unresolvedCount")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (unresolvedCount > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onOpen(collection) }, enabled = !busy) { Text("Открыть") }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionLoadFailure(message: String, onRetry: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(DikoraTokens.pageGutterCompact),
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text("Не удалось прочитать подборки", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
            Text(message, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
            TextButton(onClick = onRetry) { Text("Повторить чтение") }
        }
    }
}
