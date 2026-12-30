package ru.dikora.app.ui.screens

import androidx.compose.material3.FilledTonalButton
import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.ui.theme.DalveterV2DecorativeMotif
import ru.dikora.app.ui.theme.dalveterV2PanelChrome
import ru.dikora.app.ui.theme.resolveDalveterV2Presentation
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.ui.theme.DalveterGlassChrome
import ru.dikora.app.ui.theme.DalveterGlassDepth
import ru.dikora.app.ui.theme.DalveterGlassFinish
import ru.dikora.app.ui.theme.isDalveterPremiumAppearance
import ru.dikora.app.ui.theme.DikoraForwardChevron
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterStyledIcon
import ru.dikora.app.ui.theme.DikoraPrimaryButton
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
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
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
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
internal fun KnowledgeCollectionDetail(
    collection: KnowledgeCollection,
    entries: List<KnowledgeEntry>,
    busy: Boolean,
    actionMessage: String?,
    actionUncertain: Boolean,
    onOpenArticle: (KnowledgeEntry) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddArticles: () -> Unit,
    onRemoveArticle: (String) -> Unit,
    onReorder: (List<String>) -> Unit
) {
    var collectionQuery by rememberSaveable(collection.id) { mutableStateOf("") }
    // Keep one extra code unit so an overlong paste cannot masquerade as a valid prefix.
    val queryLimit = 200
    val queryTooLong = collectionQuery.length > queryLimit
    var collectionFilter by rememberSaveable(collection.id) { mutableStateOf("ALL") }
    val filter = ru.dikora.app.data.knowledge.CollectionBrowseFilter.entries.firstOrNull { it.name == collectionFilter }
        ?: ru.dikora.app.data.knowledge.CollectionBrowseFilter.ALL
    val snapshot = remember(collection.articleIds, entries) {
        CollectionBrowseSnapshot(collection.articleIds, entries)
    }
    val overview = remember(snapshot, collectionQuery, filter) {
        if (queryTooLong) snapshot.browse("", ru.dikora.app.data.knowledge.CollectionBrowseFilter.ALL).copy(rows = emptyList())
        else snapshot.browse(collectionQuery, filter)
    }
    val canReorder = !queryTooLong && collectionQuery.isBlank() &&
        filter == ru.dikora.app.data.knowledge.CollectionBrowseFilter.ALL
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        if (!collection.description.isNullOrBlank()) {
            Text(collection.description, modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val missingCount = snapshot.missingCount
        Text(
            "${collection.articleIds.size} материалов${if (missingCount > 0) " · отсутствуют в каталоге: $missingCount" else ""}",
            modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium,
            color = if (missingCount > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onEdit, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Изменить") }
            TextButton(onClick = onAddArticles, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Добавить материалы") }
            TextButton(onClick = onDelete, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Удалить") }
        }
        actionMessage?.let {
            Text(
                it,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = if (actionUncertain) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
            )
        }
        Text("Доступных: ${overview.available} · не открывали: ${overview.unopened} · требуют внимания: ${overview.attention}",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp))
        OutlinedTextField(
            value = collectionQuery,
            onValueChange = { collectionQuery = it.take(queryLimit + 1) },
            label = { Text("Поиск внутри подборки") },
            isError = queryTooLong,
            supportingText = if (queryTooLong) {
                { Text("Сократите запрос до $queryLimit символов.", Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            } else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ru.dikora.app.data.knowledge.CollectionBrowseFilter.entries.forEach { option ->
                FilterChip(selected = filter == option, onClick = { collectionFilter = option.name }, label = { Text(option.label) })
            }
        }
        Text("Показано: ${overview.rows.size} из ${collection.articleIds.size}", style = MaterialTheme.typography.bodySmall)
        if (!canReorder) {
            Text("Для изменения порядка сбросьте поиск и фильтр.", style = MaterialTheme.typography.bodySmall)
        }
        if (collection.articleIds.isEmpty()) {
            KnowledgeEmptyState("В подборке пока нет материалов")
        } else if (overview.rows.isEmpty() && !queryTooLong) {
            KnowledgeEmptyState("Нет материалов по выбранному фильтру")
        } else {
            overview.rows.forEach { row ->
                val index = row.index
                val articleId = row.articleId
                CollectionArticleRow(
                    index = index,
                    articleId = articleId,
                    entry = row.entry,
                    count = collection.articleIds.size,
                    busy = busy,
                    canReorder = canReorder,
                    onOpen = { entry -> onOpenArticle(entry) },
                    onRemove = { onRemoveArticle(articleId) },
                    onMove = { offset ->
                        if (canReorder) {
                            moveCollectionArticle(collection.articleIds, index, offset)?.let(onReorder)
                        }
                    }
                )
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun CollectionArticleRow(
    index: Int,
    articleId: String,
    entry: KnowledgeEntry?,
    count: Int,
    busy: Boolean,
    canReorder: Boolean,
    onOpen: (KnowledgeEntry) -> Unit,
    onRemove: () -> Unit,
    onMove: (Int) -> Unit
) {
    val v2 = resolveDalveterV2Presentation(LocalDalveterAppearanceSettings.current, MaterialTheme.colorScheme)
        ?.takeIf { it.strength > 0f && entry != null && !entry.article.isArchived }
    val background = if (entry == null) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
    Card(
        onClick = { entry?.let(onOpen) },
        enabled = entry != null && !busy,
        modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = background)
    ) {
        Column(Modifier.fillMaxWidth()
            .then(if (v2 != null) Modifier.dalveterV2PanelChrome(v2, DikoraTokens.cardRadius)
                .testTag("knowledge-v2-collection-chrome") else Modifier)
            .padding(horizontal = 12.dp, vertical = 9.dp)) {
            if (entry == null) {
                Text("Материал отсутствует в текущем каталоге", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Ссылка сохранена: $articleId", modifier = Modifier.padding(top = 3.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(entry.article.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    buildString {
                        append(entry.article.category.label)
                        if (entry.article.isArchived) append(" · Архивная статья")
                    },
                    modifier = Modifier.padding(top = 3.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (entry.article.isArchived) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onMove(-1) }, enabled = !busy && canReorder && index > 0) { Text("↑ Вверх") }
                TextButton(onClick = { onMove(1) }, enabled = !busy && canReorder && index < count - 1) { Text("↓ Вниз") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onRemove, enabled = !busy) { Text("Убрать из подборки") }
            }
        }
    }
}

@Composable
internal fun CollectionEditorDialog(
    repository: KnowledgeCollectionRepository,
    collection: KnowledgeCollection?,
    pendingCreate: KnowledgeCollectionCreateRetry?,
    onPendingCreate: (KnowledgeCollectionCreateRetry?) -> Unit,
    onDismiss: () -> Unit,
    onSaved: (KnowledgeCollection) -> Unit
) {
    val originalCollection = remember(collection?.id) { collection }
    var name by remember(collection?.id, pendingCreate?.collectionId) { mutableStateOf(pendingCreate?.name ?: collection?.name.orEmpty()) }
    var description by remember(collection?.id, pendingCreate?.collectionId) { mutableStateOf(pendingCreate?.description ?: collection?.description.orEmpty()) }
    var retryCollectionId by remember(collection?.id, pendingCreate?.collectionId) { mutableStateOf(pendingCreate?.collectionId) }
    var errorMessage by remember(collection?.id) { mutableStateOf<String?>(null) }
    var uncertain by remember(collection?.id) { mutableStateOf(false) }
    var busy by remember(collection?.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (collection == null) "Новая подборка" else "Изменить подборку") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMessage = null },
                    label = { Text("Название") },
                    singleLine = true,
                    enabled = !busy && (collection != null || retryCollectionId == null),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; errorMessage = null },
                    label = { Text("Описание · необязательно") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !busy && (collection != null || retryCollectionId == null),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                Text("Название до 80 символов, описание до 500. Текст не обрезается автоматически.", modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                errorMessage?.let {
                    Text(it, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = if (uncertain) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val normalizedName = name.trim()
                val validationError = when {
                    normalizedName.isEmpty() -> "Укажи название подборки."
                    normalizedName.codePointCount(0, normalizedName.length) > 80 -> "Название не должно превышать 80 символов."
                    description.codePointCount(0, description.length) > 500 -> "Описание не должно превышать 500 символов."
                    else -> null
                }
                if (validationError != null) {
                    errorMessage = validationError
                    uncertain = false
                    return@TextButton
                }
                busy = true
                errorMessage = null
                val submittedName = normalizedName
                val submittedDescription = description.ifEmpty { null }
                scope.launch {
                    try {
                        val result = withContext(Dispatchers.IO) {
                            if (collection != null) repository.updateDetails(collection.id, submittedName, submittedDescription, expected = originalCollection)
                            else retryCollectionId?.let { repository.createCollectionWithId(it, submittedName, submittedDescription) }
                                ?: repository.createCollection(submittedName, submittedDescription)
                        }
                        when (result) {
                            is CollectionOperationResult.Success -> onSaved(result.value)
                            is CollectionOperationResult.Failure -> {
                                errorMessage = result.message
                                uncertain = false
                            }
                            is CollectionOperationResult.Uncertain -> {
                                retryCollectionId = result.operationId ?: retryCollectionId
                                if (collection == null) {
                                    retryCollectionId?.let { id ->
                                        onPendingCreate(KnowledgeCollectionCreateRetry(id, submittedName, submittedDescription))
                                    }
                                }
                                errorMessage = "Не удалось подтвердить сохранение. Повтори попытку с тем же ID. ${result.message}"
                                uncertain = true
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        errorMessage = error.message ?: "Не удалось сохранить подборку."
                        uncertain = true
                    } finally {
                        busy = false
                    }
                }
            }) { Text(if (busy) "Сохраняем…" else if (retryCollectionId != null && collection == null) "Повторить безопасно" else "Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Отмена") } }
    )
}

@Composable
internal fun AddArticleToCollectionsDialog(
    articleId: String,
    collections: List<KnowledgeCollection>?,
    loadError: String?,
    busy: Boolean,
    actionMessage: String?,
    actionUncertain: Boolean,
    onRetry: () -> Unit,
    onCreateCollection: () -> Unit,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedIds by remember(articleId) { mutableStateOf<Set<String>>(emptySet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Добавить в подборку") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                Text("Выбери одну или несколько подборок. Личные заметки здесь не отображаются.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                actionMessage?.let { Text(it, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = if (actionUncertain) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error) }
                when {
                    loadError != null -> {
                        Text(loadError, modifier = Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = onRetry) { Text("Повторить чтение") }
                    }
                    collections == null -> CircularProgressIndicator(modifier = Modifier.padding(16.dp).size(24.dp), strokeWidth = 2.dp)
                    collections.isEmpty() -> Text("Подборок пока нет.", modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium)
                    else -> collections.forEach { collection ->
                        val alreadyAdded = articleId in collection.articleIds
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = collection.id in selectedIds || alreadyAdded,
                                onCheckedChange = { checked -> selectedIds = if (checked) selectedIds + collection.id else selectedIds - collection.id },
                                enabled = !busy && !alreadyAdded
                            )
                            Column(Modifier.weight(1f)) {
                                Text(collection.name, style = MaterialTheme.typography.bodyMedium)
                                Text(if (alreadyAdded) "Уже добавлено" else "Материалов: ${collection.articleIds.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedIds.toList()) }, enabled = !busy && loadError == null && selectedIds.isNotEmpty()) {
                Text(if (busy) "Добавляем…" else "Добавить")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onCreateCollection, enabled = !busy && loadError == null) { Text("Создать новую") }
                TextButton(onClick = onDismiss, enabled = !busy) { Text("Закрыть") }
            }
        }
    )
}

@Composable
internal fun AddArticlesToCollectionDialog(
    collection: KnowledgeCollection,
    entries: List<KnowledgeEntry>,
    busy: Boolean,
    actionMessage: String?,
    actionUncertain: Boolean,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedIds by rememberSaveable(collection.id) { mutableStateOf<List<String>>(emptyList()) }
    val memberIds = remember(collection.articleIds) { collection.articleIds.toHashSet() }
    val available = remember(entries, memberIds) { entries.filterNot { it.article.id in memberIds } }
    val availableIds = remember(available) { available.mapTo(hashSetOf()) { it.article.id } }
    val validSelection = remember(selectedIds, availableIds) { selectedIds.filter { it in availableIds } }
    val checkedIds = remember(validSelection) { validSelection.toHashSet() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Добавить материалы") },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                item {
                    Text("Выбери материалы для «${collection.name}». Они будут добавлены в порядке выбора.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    actionMessage?.let { Text(it, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = if (actionUncertain) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error) }
                }
                if (available.isEmpty()) {
                    item {
                        Text("Все доступные статьи уже входят в эту подборку.", modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                items(available, key = { it.article.id }) { entry ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = entry.article.id in checkedIds,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) selectedIds + entry.article.id else selectedIds.filterNot { it == entry.article.id }
                            },
                            enabled = !busy
                        )
                        Column(Modifier.weight(1f)) {
                            Text(entry.article.title, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (entry.article.isArchived) "${entry.article.category.label} · архивная статья" else entry.article.category.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(validSelection) }, enabled = !busy && validSelection.isNotEmpty()) {
                Text(if (busy) "Добавляем…" else "Добавить выбранное")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Закрыть") } }
    )
}

internal enum class KnowledgeBrowseSection(
    val title: String,
    val description: String,
    val categories: Set<KnowledgeCategory>
) {
    FISHES("Рыбы", "Профили видов и наблюдательные заметки.", setOf(KnowledgeCategory.FISH)),
    BIRDS("Птицы", "Внешние признаки, местообитания и осторожное наблюдение.", setOf(KnowledgeCategory.BIRDS)),
    MAMMALS("Звери и млекопитающие", "Наблюдения, следы и безопасная дистанция.", setOf(KnowledgeCategory.MAMMALS)),
    PLANTS_FUNGI("Растения", "Деревья, мхи и другие растительные материалы.", setOf(KnowledgeCategory.PLANTS)),
    FUNGI("Грибы", "Виды грибов и признаки для наблюдения. Не определяет съедобность.", setOf(KnowledgeCategory.FUNGI)),
    INSECTS("Насекомые", "Бабочки, жуки, стрекозы и другие насекомые.", setOf(KnowledgeCategory.INSECTS)),
    ARACHNIDS("Паукообразные", "Пауки, клещи и сенокосцы.", setOf(KnowledgeCategory.ARACHNIDS)),
    AMPHIBIANS("Земноводные", "Лягушки, жабы и тритоны.", setOf(KnowledgeCategory.AMPHIBIANS)),
    REPTILES("Пресмыкающиеся", "Ящерицы, змеи и черепахи.", setOf(KnowledgeCategory.REPTILES)),
    TRACKS("Следы и признаки животных", "Наблюдательные признаки с оговорками о точности определения.", setOf(KnowledgeCategory.TRACKS)),
    FISHING_PRACTICE("Подготовка к рыбалке", "Общие руководства и снаряжение для выхода на природу.", setOf(KnowledgeCategory.GEAR, KnowledgeCategory.GUIDES)),
    HUNTING_PRACTICE("Подготовка к охоте", "Общая экипировка, наблюдения и следы; не календарь охоты.", setOf(KnowledgeCategory.TRACKS, KnowledgeCategory.GEAR, KnowledgeCategory.GUIDES)),
    GEAR("Снаряжение", "Назначение, выбор и подготовка экипировки.", setOf(KnowledgeCategory.GEAR)),
    METHODS("Методы и техники", "Практические руководства из фактически доступного каталога.", setOf(KnowledgeCategory.GUIDES)),
    SAFETY("Безопасность", "Памятки не заменяют актуальные инструкции служб и профессиональную подготовку.", setOf(KnowledgeCategory.SAFETY)),
    LEGISLATION("Правила и законодательство", "Только проверка официальных источников; карточки не являются юридической консультацией.", setOf(KnowledgeCategory.REGULATIONS)),
    SEASONAL("Сезоны и природный календарь", "Общие сезонные сведения без фиктивных сроков активности или разрешений.", setOf(KnowledgeCategory.SEASONAL))
}

@Composable
internal fun KnowledgeSectionTile(
    section: KnowledgeBrowseSection, count: Int, onClick: () -> Unit,
    modifier: Modifier = Modifier, cover: KnowledgeArticle? = null, stretchToRow: Boolean = false
) {
    val context = LocalContext.current.applicationContext
    val path = cover?.imageAssetPath
    val credit = androidx.compose.runtime.key(cover?.id, path) {
        val checked by produceState<KnowledgePhoto?>(null, cover?.id, path) {
            if (cover != null && !path.isNullOrBlank()) {
                value = loadBundledKnowledgeGallery(context, cover.id, path).photos.firstOrNull()?.takeIf { it.path == path }
            }
        }
        checked
    }
    val decorative = when (section) {
        KnowledgeBrowseSection.METHODS -> "images/map_landscape.jpg"
        KnowledgeBrowseSection.SEASONAL -> "images/dalveter/season_autumn.webp"
        else -> null
    }
    val colors = MaterialTheme.colorScheme
    val appearance = LocalDalveterAppearanceSettings.current
    val premium = isDalveterPremiumAppearance(appearance)
    val photo = credit
    val hasArtwork = photo != null || decorative != null
    val neutralTile = premium && !hasArtwork
    val shape = RoundedCornerShape(if (premium) {
        if (appearance.cardShape == AppearanceCardShape.ROUNDED) 24.dp else 16.dp
    } else 12.dp)
    val v2 = resolveDalveterV2Presentation(appearance, colors)
        ?.takeIf { it.strength > 0f && neutralTile && path.isNullOrBlank() }
    val foreground = if (neutralTile) colors.onSurface else Color.White
    val secondary = if (neutralTile) colors.onSurfaceVariant else Color.White
    Card(onClick = onClick, modifier = modifier.heightIn(min = 104.dp),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = if (neutralTile) colors.surfaceContainerHigh else DikoraPalette.ForestGreen),
        border = if (neutralTile && v2 == null) BorderStroke(1.dp, colors.outlineVariant) else null) {
        Box(Modifier.fillMaxWidth().heightIn(min = 104.dp).then(if (stretchToRow) Modifier.fillMaxHeight() else Modifier).dalveterV2PanelChrome(v2, shape),
            contentAlignment = Alignment.BottomStart) {
            if (photo != null) DikoraAssetImage(photo.path, null, Modifier.matchParentSize(), maxEdge = KNOWLEDGE_THUMBNAIL_EDGE)
            else if (decorative != null) DikoraAssetImage(decorative, null, Modifier.matchParentSize(), maxEdge = 640)
            else if (!premium) Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(DikoraPalette.NatureGreen, DikoraPalette.ForestGreen))))
            if (!neutralTile) Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, DikoraScrimTokens.scrimForestStrong))))
            Column(Modifier.fillMaxWidth().padding(if (premium && appearance.density != AppearanceDensity.COMPACT) 12.dp else 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (v2 != null && LocalDensity.current.fontScale < 1.3f) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        DalveterAssetIcon(categoryResource(section.categories.first()), contentDescription = null,
                            tint = colors.primary, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.weight(1f))
                        DalveterV2DecorativeMotif(Modifier.size(48.dp, 24.dp)
                            .testTag("knowledge-v2-neutral-motif-${section.name}"), appearance, colors)
                    }
                } else {
                    DalveterAssetIcon(categoryResource(section.categories.first()), contentDescription = null,
                        tint = if (neutralTile) colors.primary else Color.White, modifier = Modifier.size(24.dp))
                }
                Text(section.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = foreground)
                Text("$count материалов", style = MaterialTheme.typography.labelSmall, color = secondary)
                if (photo != null) Text("Фото: ${photo.author} · ${photo.license}", style = MaterialTheme.typography.labelSmall, color = Color.White)
                if (LocalDensity.current.fontScale >= 1.3f) Text(section.description, style = MaterialTheme.typography.bodySmall, color = foreground)
            }
        }
    }
}

internal fun List<KnowledgeEntry>.forBrowseSection(section: KnowledgeBrowseSection): List<KnowledgeEntry> =
    filter { it.article.category in section.categories }.distinctBy { it.article.id }

internal fun recommendKnowledgeEntries(
    current: KnowledgeEntry,
    catalogueEntries: List<KnowledgeEntry>,
    limit: Int = 5
): List<KnowledgeEntry> {
    val overlappingCategories = KnowledgeBrowseSection.entries
        .filter { current.article.category in it.categories }
        .flatMap { it.categories }.toSet() - current.article.category
    return relatedKnowledgeEntries(current, catalogueEntries, overlappingCategories, limit)
}

internal fun adjacentKnowledgeEntries(
    current: KnowledgeEntry,
    catalogueEntries: List<KnowledgeEntry>
): Pair<KnowledgeEntry?, KnowledgeEntry?> {
    val siblings = catalogueEntries.asSequence()
        .filter { it.article.category == current.article.category }
        .distinctBy { it.article.id }
        .sortedWith(compareBy<KnowledgeEntry> { it.article.title.lowercase(Locale.ROOT) }.thenBy { it.article.id })
        .toList()
    val index = siblings.indexOfFirst { it.article.id == current.article.id }
    if (index < 0) return null to null
    return siblings.getOrNull(index - 1) to siblings.getOrNull(index + 1)
}

@Composable
internal fun KnowledgeRelatedArticleCard(
    entry: KnowledgeEntry,
    textScalePercent: Int,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp)) {
            Text(entry.article.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (entry.article.summary.isNotBlank()) {
                Text(entry.article.summary, modifier = Modifier.padding(top = 3.dp), style = MaterialTheme.typography.bodySmall.scaledKnowledgeText(textScalePercent), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(entry.article.category.label, modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(
                entry.article.sourceStatus.userFacingLabel(),
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = if (entry.article.sourceStatus == KnowledgeSourceStatus.VERIFIED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold
            )
            if (entry.article.sourceStatus != KnowledgeSourceStatus.VERIFIED) {
                Text("Статус требует учёта перед использованием материала.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            entry.article.verifiedAt?.let { verifiedAt ->
                Text("Дата последней проверки: ${formatKnowledgeDate(verifiedAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (entry.article.isArchived) {
                Text("Архивная версия каталога", modifier = Modifier.padding(top = 3.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private fun knowledgeCardLead(article: KnowledgeArticle): String {
    val raw = article.summary.trim()
    val title = article.title.trim()
    val stripped = if (raw.startsWith(title)) raw.removePrefix(title).trimStart(' ', '.', '—', '-', ':', '·') else raw
    return stripped.ifBlank { raw }
}

@Composable
internal fun KnowledgeArticleCard(
    entry: KnowledgeEntry,
    repository: KnowledgeRepository,
    personalWritable: Boolean,
    onOpen: () -> Unit,
    onFavorite: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = DikoraTokens.cardRadiusLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            entry.article.imageAssetPath?.takeIf { it.isNotBlank() }?.let { path ->
                KnowledgeAssetImage(
                    entry.article.id,
                    path,
                    Modifier.fillMaxWidth().aspectRatio(4f / 3f).clickable(onClickLabel = "Открыть материал", role = Role.Button, onClick = onOpen),
                    shape = RectangleShape
                )
            }
            Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (entry.article.imageAssetPath.isNullOrBlank()) {
                        val art = articleIllustrations[entry.article.id]
                        if (art != null) {
                            DikoraAssetImage(art, null, Modifier.padding(end = 10.dp).size(52.dp), ContentScale.Fit, maxEdge = 256)
                        } else {
                            val colors = MaterialTheme.colorScheme
                            Surface(shape = DikoraTokens.controlRadius, color = colors.secondaryContainer, modifier = Modifier.padding(end = 10.dp)) {
                                DalveterAssetIcon(categoryResource(entry.article.category), contentDescription = null,
                                    tint = colors.onSecondaryContainer, modifier = Modifier.padding(12.dp).size(22.dp))
                            }
                        }
                    }
                    Column(Modifier.weight(1f).clickable(onClickLabel = "Открыть материал", role = Role.Button, onClick = onOpen)) {
                        Text(entry.article.category.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(entry.article.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        entry.article.scientificName?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(
                        enabled = personalWritable,
                        onClick = { onFavorite(!entry.personal.isFavorite) },
                        modifier = Modifier.semantics { contentDescription = if (entry.personal.isFavorite) "Удалить из избранного" else "Добавить в избранное" }
                    ) {
                        Text(if (entry.personal.isFavorite) "★" else "☆", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Text(
                    knowledgeCardLead(entry.article),
                    modifier = Modifier.padding(end = 8.dp).clickable(onClickLabel = "Открыть материал", role = Role.Button, onClick = onOpen),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (entry.article.isArchived) {
                    Text("Архивная версия", modifier = Modifier.padding(end = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun KnowledgeTextSizeControls(
    textScalePercent: Int,
    onTextScalePercentChange: (Int) -> Unit
) {
    val sizes = KnowledgeReaderPreferences.supportedTextScales
    val currentIndex = sizes.indexOf(textScalePercent).coerceAtLeast(0)
    val smaller = sizes.getOrNull(currentIndex - 1)
    val larger = sizes.getOrNull(currentIndex + 1)
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        shape = DikoraTokens.controlRadius,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            val stacked = stackDikoraSection(maxWidth.value, LocalDensity.current.fontScale)
            val label: @Composable () -> Unit = {
                Text("Размер текста", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val stepper: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center) {
                    IconButton(
                        onClick = { smaller?.let(onTextScalePercentChange) },
                        enabled = smaller != null,
                        modifier = Modifier.semantics { contentDescription = "Уменьшить размер основного текста" }
                    ) { Text("A−", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                    Text(
                        "$textScalePercent%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { contentDescription = "Размер основного текста: $textScalePercent процентов" }
                    )
                    IconButton(
                        onClick = { larger?.let(onTextScalePercentChange) },
                        enabled = larger != null,
                        modifier = Modifier.semantics { contentDescription = "Увеличить размер основного текста" }
                    ) { Text("A+", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                }
            }
            val reset: @Composable () -> Unit = {
                TextButton(
                    onClick = { onTextScalePercentChange(KnowledgeReaderPreferences.DEFAULT_TEXT_SCALE_PERCENT) },
                    enabled = textScalePercent != KnowledgeReaderPreferences.DEFAULT_TEXT_SCALE_PERCENT,
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Обычный размер текста: 100 процентов" }
                ) { Text("100%") }
            }
            if (stacked) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    label()
                    stepper()
                    reset()
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(Modifier.weight(1f)) { label() }
                    stepper()
                    reset()
                }
            }
        }
    }
}

private fun TextStyle.scaledKnowledgeText(percent: Int): TextStyle {
    if (percent == 100) return this
    val scale = percent / 100f
    val newFontSize = if (fontSize.isSpecified) fontSize * scale else fontSize
    val newLineHeight = if (lineHeight.isSpecified) lineHeight * scale else lineHeight
    return copy(fontSize = newFontSize, lineHeight = newLineHeight)
}

@Composable
internal fun KnowledgeReader(
    entry: KnowledgeEntry,
    readerScroll: androidx.compose.foundation.ScrollState,
    onAskArticle: (() -> Unit)?,
    comparisonSelected: Boolean,
    comparisonCount: Int,
    onToggleComparison: () -> Unit,
    onCompare: () -> Unit,
    textScalePercent: Int,
    onTextScalePercentChange: (Int) -> Unit,
    recommendations: List<KnowledgeEntry>,
    previousArticle: KnowledgeEntry?,
    nextArticle: KnowledgeEntry?,
    personalWarning: String?,
    busy: Boolean,
    navigationBusy: Boolean,
    onFavorite: (Boolean) -> Unit,
    onOffline: (Boolean) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onAddToCollection: () -> Unit,
    collectionsEnabled: Boolean,
    onOpenRelated: (KnowledgeEntry) -> Unit,
    onOpenAdjacent: (KnowledgeEntry) -> Unit,
    onOpenGear: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenSafety: () -> Unit,
    allEntries: List<KnowledgeEntry> = emptyList(),
    onCompareWith: ((KnowledgeEntry) -> Unit)? = null
) {
    var note by rememberSaveable(entry.article.id) { mutableStateOf(entry.personal.note) }
    var noteBaseline by rememberSaveable(entry.article.id) { mutableStateOf(entry.personal.note) }
    var noteOwner by rememberSaveable(entry.article.id) { mutableStateOf(entry.article.id) }
    LaunchedEffect(entry.article.id, entry.personal.note, personalWarning) {
        if (noteOwner != entry.article.id ||
            (personalWarning == null && (note == noteBaseline || note.trim() == entry.personal.note))) {
            note = entry.personal.note
            noteBaseline = entry.personal.note
            noteOwner = entry.article.id
        }
    }
    val noteConflict = noteOwner != entry.article.id || noteBaseline != entry.personal.note
    var sourceOpenError by remember(entry.article.id) { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val article = entry.article
    Column(Modifier.fillMaxSize().verticalScroll(readerScroll).padding(horizontal = DikoraTokens.pageGutter)) {
        article.imageAssetPath?.let { path ->
            KnowledgeGallery(article.id, article.title, path)
        }
        if (article.imageAssetPath == null) {
            val art = articleIllustrations[article.id]
            if (art != null) {
                DikoraAssetImage(art, null, Modifier.fillMaxWidth().height(144.dp), ContentScale.Fit, maxEdge = 320)
            } else {
                KnowledgeCategoryVisualCover(article)
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(article.title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            article.scientificName?.let {
                Text(it, style = MaterialTheme.typography.titleMedium, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(article.category.materialType().label + " · " + article.category.label,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.SemiBold)
            }
            KnowledgeFieldSummaryRow(article)
            Text(article.summary, style = MaterialTheme.typography.bodyMedium.scaledKnowledgeText(textScalePercent))
            if (article.category in setOf(KnowledgeCategory.FUNGI, KnowledgeCategory.PLANTS, KnowledgeCategory.REPTILES)) {
                Text(
                    "По фотографии нельзя надёжно определить вид, съедобность или безопасность.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                androidx.compose.material3.OutlinedButton(
                    onClick = { onFavorite(!entry.personal.isFavorite) },
                    enabled = !busy && personalWarning == null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(if (entry.personal.isFavorite) "★ В избранном" else "☆ В избранное") }
                androidx.compose.material3.OutlinedButton(
                    onClick = { onOffline(!entry.personal.isSavedOffline) },
                    enabled = !busy && personalWarning == null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(if (entry.personal.isSavedOffline) "В офлайн-коллекции" else "В офлайн-коллекцию") }
            }
        }
        KnowledgeVerificationNotice(article)
        if (article.subjects.isNotEmpty()) {
            Text("Субъекты в записях наблюдений: ${article.subjects.joinToString()}", style = MaterialTheme.typography.bodySmall)
        }
        if (article.isArchived) Text("Это архивная версия каталога. Проверь актуальные сведения по указанному источнику.", modifier = Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton(onClick = onToggleComparison, enabled = comparisonSelected || comparisonCount < 4) {
                Text(if (comparisonSelected) "Убрать из сравнения" else "Добавить к сравнению")
            }
            TextButton(onClick = onCompare, enabled = comparisonCount >= 2) { Text("Сравнить · $comparisonCount/4") }
        }
        val scopes = remember(article) { article.sourceScopes() }
        if (scopes.isNotEmpty()) {
            Card(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Что проверяли по источникам", style = MaterialTheme.typography.titleSmall)
                    Text("Каждая ссылка относится к указанной теме. Для открытия нужен интернет.",
                        style = MaterialTheme.typography.bodySmall)
                    scopes.forEach { row ->
                        val host = remember(row.sourceUrl) { java.net.URI(row.sourceUrl).host.orEmpty() }
                        TextButton(onClick = { sourceOpenError = runCatching { uriHandler.openUri(row.sourceUrl) }.isFailure }) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(row.kind.label)
                                Text("$host · ${row.checkedOn}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (sourceOpenError) Text("Не удалось открыть ссылку.", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (onAskArticle != null) {
            FilledTonalButton(
                onClick = onAskArticle,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
                shape = DikoraTokens.controlRadius
            ) {
                Text("Задать вопрос по статье")
            }
        }
        Text(
            article.verifiedAt?.let { "Дата последней проверки: ${formatKnowledgeDate(it)}" } ?: "Дата проверки не указана",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(
            onClick = onAddToCollection,
            enabled = collectionsEnabled && !busy,
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
        ) { Text("Добавить в подборку") }
        LocalExportButton(
            request = ru.dikora.app.data.export.LocalExportRequest("KNOWLEDGE", "PERSONAL_RECORD", article.id, "KNOWLEDGE-${article.id}")
        )
        KnowledgeTextSizeControls(textScalePercent, onTextScalePercentChange)
        KnowledgeDomainPassportCard(
            article = article,
            allEntries = allEntries,
            onOpenEntry = onOpenRelated,
            onCompareWith = onCompareWith,
            onOpenSafety = onOpenSafety
        )
        KnowledgeFieldActionsSection(
            article = article,
            userNote = note,
            region = article.regions.firstOrNull(),
            onOpenJournal = onOpenJournal,
            onAskArticle = onAskArticle
        )
        KnowledgeArticleBody(article.body, textScalePercent)

        if (article.regionalNotes.isNotBlank()) {
            KnowledgeInfoBlock("Региональные сведения", article.regionalNotes, textScalePercent)
        }
        if (article.seasonalNotes.isNotBlank()) {
            KnowledgeInfoBlock("Сезонные особенности", article.seasonalNotes, textScalePercent)
        }



        if (recommendations.isNotEmpty()) {
            Text("МАТЕРИАЛЫ ПО ЭТОЙ ТЕМЕ", modifier = Modifier.padding(top = 20.dp, bottom = 5.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text("Подборка по темам и категориям; не подтверждение сходства видов или достоверности сведений.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            recommendations.forEach { related ->
                KnowledgeRelatedArticleCard(
                    entry = related,
                    textScalePercent = textScalePercent,
                    enabled = !navigationBusy,
                    onClick = { onOpenRelated(related) }
                )
            }
        }

        val readerV2 = resolveDalveterV2Presentation(LocalDalveterAppearanceSettings.current, MaterialTheme.colorScheme)
            ?.takeIf { it.strength > 0f }
        Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth()
                .then(if (readerV2 != null) Modifier.dalveterV2PanelChrome(readerV2, DikoraTokens.cardRadius)
                    .testTag("knowledge-v2-reader-chrome") else Modifier)
                .padding(13.dp)) {
                Text("ПЕРЕХОДЫ DALVETER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("Это тематические переходы к модулям, а не сохранённые связи пользовательских данных.", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (article.category == KnowledgeCategory.GEAR) {
                    TextButton(onClick = onOpenGear, enabled = !navigationBusy, modifier = Modifier.fillMaxWidth()) { Text("Открыть снаряжение") }
                }
                if (article.category == KnowledgeCategory.SAFETY) {
                    TextButton(onClick = onOpenSafety, enabled = !navigationBusy, modifier = Modifier.fillMaxWidth()) { Text("Открыть безопасность") }
                }
                TextButton(onClick = onOpenPlanner, enabled = !navigationBusy, modifier = Modifier.fillMaxWidth()) { Text("Открыть планировщик") }
                TextButton(onClick = onOpenJournal, enabled = !navigationBusy, modifier = Modifier.fillMaxWidth()) { Text("Открыть дневник") }
                Text("В этой версии статей нет стабильных ID мест MAP или предметов GEAR; персональные связи с ними не приписываются.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(15.dp)) {
                Text("ИСТОЧНИКИ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (article.sourceTitle.isNotBlank()) {
                    Text(article.sourceTitle, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium)
                }
                article.sourceUrl?.let { url ->
                    Text(url, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (url.isOpenableKnowledgeSource()) {
                        TextButton(onClick = {
                            sourceOpenError = runCatching { uriHandler.openUri(url) }.isFailure
                        }) {
                            Text("Открыть источник во внешнем приложении")
                        }
                    }
                }
                Text(
                    "Указание источника само по себе не подтверждает каждый тезис статьи. Ссылка не проверялась приложением.",
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (sourceOpenError) {
                    Text("Не удалось передать ссылку системному приложению.", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        Text("ЛИЧНАЯ ЗАМЕТКА", modifier = Modifier.padding(top = 16.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        DikoraInputField(
            value = note,
            onValueChange = { note = it },
            label = "Твои наблюдения",
            enabled = personalWarning == null && !busy,
            modifier = Modifier.padding(top = 6.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            minLines = 3,
            maxLines = 8
        )
        if (noteConflict && personalWarning == null) {
            Text("Заметка изменилась в хранилище. Черновик сохранён на экране; запись заблокирована, пока не загружена актуальная заметка.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { note = entry.personal.note; noteBaseline = entry.personal.note; noteOwner = entry.article.id }, enabled = !busy) {
                Text("Отбросить черновик и загрузить актуальную заметку")
            }
        }
        Button(onClick = { onSaveNote(note, noteBaseline) }, enabled = !busy && personalWarning == null && !noteConflict && note.trim() != entry.personal.note, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = DikoraTokens.controlRadius) { Text("Сохранить заметку") }
        if (previousArticle != null || nextArticle != null) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                previousArticle?.let { previous ->
                    TextButton(
                        onClick = { onOpenAdjacent(previous) },
                        enabled = !navigationBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text("← Предыдущая статья") }
                }
                nextArticle?.let { next ->
                    TextButton(
                        onClick = { onOpenAdjacent(next) },
                        enabled = !navigationBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Следующая статья →") }
                }
            }
        }
        Spacer(Modifier.height(88.dp))
    }
}

@Composable
private fun KnowledgeArticleBody(body: String, textScalePercent: Int) {
    val orderedStep = remember { Regex("""^\d+[.)]\s+.+$""") }
    val blocks = remember(body) {
        body.replace("\r\n", "\n").split(Regex("""\n\s*\n"""))
            .map(String::trim).filter(String::isNotBlank)
    }
    val bodyStyle = MaterialTheme.typography.bodyLarge.scaledKnowledgeText(textScalePercent)
    blocks.forEach { block ->
        val lines = block.lines().map(String::trim).filter(String::isNotBlank)
        when {
            block.startsWith("## ") -> {
                val heading = block.lineSequence().first().removePrefix("## ").trim()
                val rest = block.lineSequence().drop(1).joinToString("\n").trim()
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    shape = DikoraTokens.cardRadius,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(heading, style = MaterialTheme.typography.titleSmall.scaledKnowledgeText(textScalePercent),
                            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        if (rest.isNotEmpty()) Text(rest, style = bodyStyle)
                    }
                }
            }
            lines.isNotEmpty() && lines.all { it.startsWith("- ") || it.startsWith("• ") } ->
                Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    lines.forEach { line ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("•", style = bodyStyle, color = MaterialTheme.colorScheme.primary)
                            Text(line.drop(2).trim(), modifier = Modifier.weight(1f), style = bodyStyle)
                        }
                    }
                }
            lines.isNotEmpty() && lines.all(orderedStep::matches) ->
                Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    lines.forEach { line -> Text(line, style = bodyStyle) }
                }
            block.startsWith("ВАЖНО:", ignoreCase = true) || block.startsWith("ПРЕДУПРЕЖДЕНИЕ:", ignoreCase = true) ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    shape = DikoraTokens.cardRadius,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Text(block, modifier = Modifier.padding(14.dp), style = bodyStyle,
                        color = MaterialTheme.colorScheme.onErrorContainer)
                }
            else -> Text(block, modifier = Modifier.padding(top = 12.dp), style = bodyStyle)
        }
    }
}

@Composable
private fun KnowledgeVerificationNotice(article: KnowledgeArticle) {
    val isVerified = article.sourceStatus == KnowledgeSourceStatus.VERIFIED
    val quiet = article.sourceStatus == KnowledgeSourceStatus.REFERENCE || article.sourceStatus == KnowledgeSourceStatus.PARTIALLY_VERIFIED
    val background = when {
        isVerified -> MaterialTheme.colorScheme.secondaryContainer
        quiet -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val foreground = when {
        isVerified -> MaterialTheme.colorScheme.onSecondaryContainer
        quiet -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onErrorContainer
    }
    val statusExplanation = when (article.sourceStatus) {
        KnowledgeSourceStatus.NEEDS_VERIFICATION -> "Материал не прошёл редакционную проверку. Не используй его как подтверждение биологических, правовых или медицинских фактов."
        KnowledgeSourceStatus.REFERENCE -> "Это справочная заметка, а не подтверждение каждого тезиса. Источник и региональную применимость нужно сверить самостоятельно."
        KnowledgeSourceStatus.PARTIALLY_VERIFIED -> "Проверена только часть содержания. Область проверки должна быть уточнена в источниках; остальные сведения не считай подтверждёнными."
        KnowledgeSourceStatus.VERIFIED -> "Материал отмечен как проверенный редактором по указанным источникам. Проверяй указанную дату и область применимости."
        KnowledgeSourceStatus.OUTDATED -> "Материал помечен как устаревший. Не используй его для текущих решений без новой проверки."
        KnowledgeSourceStatus.WITHDRAWN -> "Материал снят с публикации. Он оставлен для объяснения статуса, но не должен служить практической рекомендацией."
    }
    val alwaysShowExplanation = article.sourceStatus == KnowledgeSourceStatus.PARTIALLY_VERIFIED ||
        article.sourceStatus == KnowledgeSourceStatus.NEEDS_VERIFICATION
    var expanded by remember(article.id) { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = background)
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    article.sourceStatus.userFacingLabel(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    color = foreground,
                    fontWeight = FontWeight.Bold
                )
                if (!alwaysShowExplanation) {
                    TextButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (expanded) "Свернуть" else "Подробнее", color = foreground)
                    }
                }
            }
            if (alwaysShowExplanation || expanded) {
                Text(statusExplanation, modifier = Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = foreground)
            }
            article.category.riskNotice()?.let { notice ->
                Text(
                    notice,
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = foreground
                )
            }
        }
    }
}

internal fun KnowledgeSourceStatus.userFacingLabel(): String = label

internal fun String.isOpenableKnowledgeSource(): Boolean =
    ru.dikora.app.data.knowledge.isSafeKnowledgeSource(this)

@Composable
private fun KnowledgeInfoBlock(title: String, body: String, textScalePercent: Int) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(body, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium.scaledKnowledgeText(textScalePercent), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun KnowledgeEmptyState(title: String) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            DikoraAssetImage(
                assetPath = "visual/dv_state_empty_search.webp",
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                contentDescription = "База знаний",
                modifier = Modifier.fillMaxWidth().height(110.dp),
                shape = DikoraTokens.subtleRadius,
                fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook
            )
            Spacer(Modifier.height(8.dp))
            Text(title, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

private fun assignProducedBitmap(scope: MutableState<Bitmap?>, bitmap: Bitmap?) {
    scope.value = bitmap
}

@Composable
internal fun KnowledgeAssetImage(
    articleId: String,
    path: String,
    modifier: Modifier = Modifier,
    shape: Shape = DikoraTokens.subtleRadius,
    contentScale: ContentScale = ContentScale.Fit,
) {
    androidx.compose.runtime.key(articleId, path) {
        val context = LocalContext.current.applicationContext
        val ready by produceState<Boolean?>(null, context, articleId, path) {
            value = try {
                coroutineScope {
                    val checked = async(Dispatchers.IO) { loadBundledKnowledgeGallery(context, articleId, path) }
                    val warmed = async(Dispatchers.IO) {
                        ru.dikora.app.ui.theme.DikoraAssetBitmapCache.prefetch(context, path, KNOWLEDGE_THUMBNAIL_EDGE)
                    }
                    val accepted = checked.await().photos.firstOrNull()?.path == path && warmed.await() != null
                    if (!accepted) ru.dikora.app.ui.theme.DikoraAssetBitmapCache.drop(
                        ru.dikora.app.ui.theme.DikoraAssetBitmapCache.key(path, KNOWLEDGE_THUMBNAIL_EDGE)
                    )
                    accepted
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
        }
        if (ready == true) {
            KnowledgeReviewedThumbnail(path, modifier, shape = shape, contentScale = contentScale)
        } else {
            // Never display an unreviewed or mismatched species photo.
            Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant, shape), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = if (ready == null) "Проверяем иллюстрацию" else "Иллюстрация недоступна",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun KnowledgeReviewedThumbnail(
    path: String,
    modifier: Modifier = Modifier,
    imageDescription: String? = "Иллюстрация к материалу",
    shape: Shape = DikoraTokens.subtleRadius,
    contentScale: ContentScale = ContentScale.Fit,
) {
    DikoraAssetImage(
        assetPath = path,
        contentDescription = imageDescription,
        modifier = modifier,
        contentScale = contentScale,
        shape = shape,
        fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook,
        maxEdge = KNOWLEDGE_THUMBNAIL_EDGE
    )
}

internal fun categoryIcon(category: KnowledgeCategory): ImageVector = when (category) {
    KnowledgeCategory.FISH -> Icons.Rounded.Water
    KnowledgeCategory.BIRDS -> Icons.Rounded.Explore
    KnowledgeCategory.MAMMALS -> Icons.Rounded.Terrain
    KnowledgeCategory.PLANTS -> Icons.Rounded.Place
    KnowledgeCategory.FUNGI -> Icons.Rounded.Search
    KnowledgeCategory.INSECTS -> Icons.Rounded.Explore
    KnowledgeCategory.ARACHNIDS -> Icons.Rounded.Search
    KnowledgeCategory.AMPHIBIANS -> Icons.Rounded.Search
    KnowledgeCategory.REPTILES -> Icons.Rounded.Search
    KnowledgeCategory.TRACKS -> Icons.Rounded.Search
    KnowledgeCategory.GEAR -> Icons.Rounded.Build
    KnowledgeCategory.GUIDES -> Icons.AutoMirrored.Rounded.MenuBook
    KnowledgeCategory.SEASONAL -> Icons.Rounded.CalendarMonth
    KnowledgeCategory.SAFETY, KnowledgeCategory.REGULATIONS -> Icons.Rounded.Info
}

private fun formatKnowledgeDate(millis: Long): String = SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Date(millis))

private suspend fun loadBundledKnowledgeGallery(
    context: android.content.Context, articleId: String, primary: String
): KnowledgePhotoGallery = withContext(Dispatchers.IO) {
    try {
        ru.dikora.app.data.knowledge.BundledKnowledgePhotoCredits.gallery(context, articleId, primary)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        KnowledgePhotoGallery(emptyList())
    }
}

@Composable
private fun KnowledgeGallery(articleId: String, title: String, primary: String) {
    // produceState retains its value across key changes; key the entire reader gallery.
    androidx.compose.runtime.key(articleId, primary) {
        KnowledgeGalleryContent(articleId, title, primary)
    }
}

@Composable
private fun KnowledgeGalleryContent(articleId: String, title: String, primary: String) {
    val context = LocalContext.current.applicationContext
    val gallery by produceState<KnowledgePhotoGallery?>(null, context, articleId, primary) {
        value = try {
            coroutineScope {
                val checked = async(Dispatchers.IO) { loadBundledKnowledgeGallery(context, articleId, primary) }
                val warmed = async(Dispatchers.IO) {
                    ru.dikora.app.ui.theme.DikoraAssetBitmapCache.prefetch(context, primary, KNOWLEDGE_READER_IMAGE_EDGE)
                }
                val result = checked.await()
                if (result.photos.none { it.path == primary }) {
                    ru.dikora.app.ui.theme.DikoraAssetBitmapCache.drop(
                        ru.dikora.app.ui.theme.DikoraAssetBitmapCache.key(primary, KNOWLEDGE_READER_IMAGE_EDGE)
                    )
                } else {
                    warmed.await()
                }
                result
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            KnowledgePhotoGallery(emptyList())
        }
    }
    val loaded = gallery
    if (loaded == null) {
        Text("Проверяем сведения об иллюстрации…", style = MaterialTheme.typography.bodySmall)
        return
    }
    KnowledgeGalleryBody(articleId, title, primary, loaded)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun KnowledgeGalleryBody(articleId: String, title: String, primary: String, loaded: KnowledgePhotoGallery, inlineSwipe: Boolean = false) {
    val photos = loaded.photos
    if (photos.isEmpty()) {
        Text("Иллюстрация недоступна: не подтверждены сведения или целостность файла.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    var expanded by rememberSaveable(articleId, primary) { mutableStateOf(false) }
    var selected by rememberSaveable(articleId, primary) { mutableIntStateOf(0) }
    val inlinePager = if (inlineSwipe) rememberPagerState(initialPage = selected.coerceIn(0, photos.lastIndex)) { photos.size } else null
    val scope = rememberCoroutineScope()
    val closeGallery: () -> Unit = {
        expanded = false
        inlinePager?.let { pager -> scope.launch { pager.scrollToPage(selected.coerceIn(0, photos.lastIndex)) } }
    }
    if (inlinePager != null) {
        val page = inlinePager.currentPage.coerceIn(0, photos.lastIndex)
        Column(Modifier.fillMaxWidth().testTag("v107-species-gallery"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            HorizontalPager(
                state = inlinePager,
                modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                    .testTag("v107-photo-panel"),
                userScrollEnabled = photos.size > 1,
                key = { photos[it].path },
            ) { index ->
                val photo = photos[index]
                DikoraAssetImage(
                    assetPath = photo.path,
                    contentDescription = photo.description,
                    modifier = Modifier.fillMaxSize().testTag("v107-photo-$index")
                        .clickable(onClickLabel = "Увеличить фотографию", role = Role.Button) {
                            selected = index; expanded = true
                        },
                    contentScale = ContentScale.Fit,
                    shape = RectangleShape,
                    fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook,
                    maxEdge = KNOWLEDGE_READER_IMAGE_EDGE,
                )
            }
            if (photos.size > 1) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton(onClick = { scope.launch { inlinePager.animateScrollToPage((page - 1).coerceAtLeast(0)) } },
                        enabled = page > 0, modifier = Modifier.size(48.dp).testTag("v107-photo-prev")) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Предыдущее фото")
                    }
                    Text("${page + 1} / ${photos.size}", modifier = Modifier.testTag("v107-photo-indicator")
                        .semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = { scope.launch { inlinePager.animateScrollToPage((page + 1).coerceAtMost(photos.lastIndex)) } },
                        enabled = page < photos.lastIndex, modifier = Modifier.size(48.dp).testTag("v107-photo-next")) {
                        Icon(Icons.Rounded.ArrowForward, contentDescription = "Следующее фото")
                    }
                }
            }
            var showPhotoInfo by rememberSaveable(articleId, primary) { mutableStateOf(false) }
            TextButton(onClick = { showPhotoInfo = !showPhotoInfo },
                modifier = Modifier.heightIn(min = 48.dp).testTag("v107-photo-info")
                    .semantics { contentDescription = if (showPhotoInfo) "Скрыть сведения о фото" else "О фото: авторство, лицензия и источник" }) {
                Text(if (showPhotoInfo) "Скрыть сведения" else "О фото")
            }
            if (showPhotoInfo) {
                Column(Modifier.fillMaxWidth().testTag("v107-photo-credit")) {
                    androidx.compose.runtime.key(photos[page].path) { PhotoAttribution(photos[page]) }
                }
            }
        }
    } else {
    val cover = selected.coerceIn(0, photos.lastIndex)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
    DikoraAssetImage(
        assetPath = photos[cover].path,
        contentDescription = title,
        modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clickable(onClickLabel = "Открыть фотогалерею", role = Role.Button) { expanded = true },
        contentScale = ContentScale.Fit,
        shape = RoundedCornerShape(24.dp),
        fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook,
        maxEdge = KNOWLEDGE_READER_IMAGE_EDGE
    )
    Surface(Modifier.align(Alignment.BottomEnd).padding(8.dp), shape = RoundedCornerShape(8.dp), color = DikoraScrimTokens.scrimForestMedium) {
        Text("${cover + 1} / ${photos.size}", Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
    }
    TextButton(onClick = { expanded = true }) { Text("Фотогалерея · ${photos.size}") }
    if (photos.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        photos.take(4).forEachIndexed { index, photo ->
            KnowledgeReviewedThumbnail(
                path = photo.path,
                modifier = Modifier.size(width = 80.dp, height = 60.dp)
                    .semantics { contentDescription = "Открыть фотографию ${index + 1} из ${photos.size}" }
                    .clickable(role = androidx.compose.ui.semantics.Role.Button) { selected = index; expanded = true },
                imageDescription = null
            )
        }
    }
    PhotoAttribution(photos[cover])
    }
    if (loaded.omittedCount > 0) Text("Часть иллюстраций скрыта: сведения или целостность файлов не подтверждены.", style = MaterialTheme.typography.bodySmall)
    if (expanded) {
        val viewer = rememberPagerState(initialPage = selected.coerceIn(0, photos.lastIndex)) { photos.size }
        val page = viewer.currentPage.coerceIn(0, photos.lastIndex)
        val current = photos[page]
        val close = {
            selected = page
            closeGallery()
        }
        Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) {
                BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    // Reserve room for the photograph even in landscape at 200% font scale.
                    val creditLimit = maxHeight * 0.25f
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).semantics { heading() })
                            IconButton(close, Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Close, "Закрыть")
                            }
                        }
                        var zoom by remember(current.path) { mutableFloatStateOf(1f) }
                        var translation by remember(current.path) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
                        var viewport by remember { mutableStateOf(IntSize.Zero) }
                        fun clamped(offset: androidx.compose.ui.geometry.Offset, scale: Float) =
                            androidx.compose.ui.geometry.Offset(
                                boundedKnowledgePhotoPan(offset.x, viewport.width, scale),
                                boundedKnowledgePhotoPan(offset.y, viewport.height, scale)
                            )
                        val transform = rememberTransformableState { change, pan, _ ->
                            zoom = boundedKnowledgePhotoZoom(zoom, change)
                            translation = clamped(translation + pan, zoom)
                        }
                        HorizontalPager(
                            state = viewer,
                            modifier = Modifier.fillMaxWidth().weight(1f).testTag("reference-viewer")
                                .onSizeChanged { viewport = it },
                            key = { photos[it].path },
                            userScrollEnabled = photos.size > 1 && zoom == 1f,
                        ) { index ->
                            val photo = photos[index]
                            Box(Modifier.fillMaxSize().clipToBounds()
                                .transformable(transform, canPan = { zoom > 1f }, enabled = index == page)) {
                                DikoraAssetImage(
                                    assetPath = photo.path, contentDescription = photo.description,
                                    modifier = Modifier.fillMaxSize().graphicsLayer {
                                        if (index == page) {
                                            scaleX = zoom
                                            scaleY = zoom
                                            translationX = boundedKnowledgePhotoPan(translation.x, viewport.width, zoom)
                                            translationY = boundedKnowledgePhotoPan(translation.y, viewport.height, zoom)
                                        }
                                    }, contentScale = ContentScale.Fit,
                                    fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook, shape = DikoraTokens.subtleRadius
                                )
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly) {
                            if (photos.size > 1) {
                                IconButton({ scope.launch { viewer.scrollToPage(page - 1) } }, Modifier.size(48.dp), enabled = page > 0) {
                                    Icon(Icons.Rounded.ArrowBack, "Назад")
                                }
                                Text("${page + 1} из ${photos.size}", style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                                IconButton({ scope.launch { viewer.scrollToPage(page + 1) } }, Modifier.size(48.dp), enabled = page < photos.lastIndex) {
                                    Icon(Icons.Rounded.ArrowForward, "Далее")
                                }
                            }
                            IconButton({ zoom = boundedKnowledgePhotoZoom(zoom, 2f) },
                                Modifier.size(48.dp).semantics { stateDescription = "${(zoom * 100).toInt()} %" }, enabled = zoom < 4f) {
                                Icon(Icons.Rounded.ZoomIn, "Увеличить")
                            }
                            IconButton({
                                zoom = 1f
                                translation = androidx.compose.ui.geometry.Offset.Zero
                            }, Modifier.size(48.dp), enabled = zoom != 1f) {
                                Icon(Icons.Rounded.ZoomOutMap, "Сбросить увеличение")
                            }
                        }
                        androidx.compose.runtime.key(current.path) {
                            Column(Modifier.heightIn(max = creditLimit).verticalScroll(rememberScrollState())) {
                                PhotoAttribution(current)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoAttribution(photo: KnowledgePhoto) {
    val handler = LocalUriHandler.current
    var linkError by remember(photo.path) { mutableStateOf(false) }
    if (photo.author.isBlank()) return
    Text("Фото: ${photo.author} · ${photo.license}", style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(photo.description, style = MaterialTheme.typography.bodySmall)
    Text("Обработка: ${photo.transformations}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        for ((label, url) in listOf("Источник" to photo.source, "Лицензия" to photo.licenseUrl)) {
            if (url.isOpenableKnowledgeSource()) {
                TextButton(onClick = { linkError = runCatching { handler.openUri(url) }.isFailure }) { Text(label) }
            }
        }
    }
    if (linkError) Text("Не удалось открыть ссылку.", color = MaterialTheme.colorScheme.error)
}

@Composable
internal fun KnowledgeComparisonDialog(entries: List<KnowledgeEntry>, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Сравнение видов", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Закрыть") }
                }
                Text("Сравнение помогает изучать признаки. Оно не подтверждает определение, безопасность или съедобность.",
                    style = MaterialTheme.typography.bodySmall)
                Row(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (entry in entries) {
                        val article = entry.article
                        Column(Modifier.width(220.dp).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            article.imageAssetPath?.let { KnowledgeAssetImage(article.id, it, Modifier.fillMaxWidth().height(130.dp)) }
                            Text(article.title, style = MaterialTheme.typography.titleMedium)
                            article.scientificName?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
                            Text(article.sourceStatus.label, style = MaterialTheme.typography.labelSmall)
                            article.category.riskNotice()?.let { notice ->
                                Text(notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            Text(article.summary, style = MaterialTheme.typography.bodyMedium)
                            Text("Признаки и описание", style = MaterialTheme.typography.titleSmall)
                            Text(article.body, style = MaterialTheme.typography.bodySmall)
                            Text("Распространение", style = MaterialTheme.typography.titleSmall)
                            Text(article.regionalNotes.ifBlank { "Сведения отсутствуют" }, style = MaterialTheme.typography.bodySmall)
                            Text("Сезонность", style = MaterialTheme.typography.titleSmall)
                            Text(article.seasonalNotes.ifBlank { "Сведения отсутствуют" }, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

internal fun categoryResource(category: KnowledgeCategory): Int = when (category) {
    KnowledgeCategory.FISH -> R.drawable.dv_outdoor_fishing_fish
    KnowledgeCategory.BIRDS -> R.drawable.dv_outdoor_knowledge_feather
    KnowledgeCategory.MAMMALS -> R.drawable.dv_outdoor_hunting_animal
    KnowledgeCategory.PLANTS -> R.drawable.dv_outdoor_foraging_leaf
    KnowledgeCategory.FUNGI -> R.drawable.dv_outdoor_foraging_mushroom
    KnowledgeCategory.INSECTS -> R.drawable.dv_outdoor_knowledge_butterfly
    KnowledgeCategory.ARACHNIDS -> R.drawable.dv_outdoor_knowledge_microscope
    KnowledgeCategory.AMPHIBIANS -> R.drawable.dv_outdoor_knowledge_habitat
    KnowledgeCategory.REPTILES -> R.drawable.dv_outdoor_knowledge_reptile
    KnowledgeCategory.TRACKS -> R.drawable.dv_outdoor_knowledge_footprint
    KnowledgeCategory.GEAR -> R.drawable.dv_outdoor_gear_backpack
    KnowledgeCategory.GUIDES -> R.drawable.dv_outdoor_knowledge_book
    KnowledgeCategory.SEASONAL -> R.drawable.dv_outdoor_hunting_season
    KnowledgeCategory.SAFETY -> R.drawable.dv_outdoor_first_aid_kit
    KnowledgeCategory.REGULATIONS -> R.drawable.dv_outdoor_hunting_permit
}

@Composable
internal fun KnowledgeCatalogueOverviewPanel(entries: List<KnowledgeEntry>) {
    val overview = remember(entries) {
        val now = System.currentTimeMillis()
        knowledgeCatalogueOverview(entries.asSequence().map { entry ->
            val article = entry.article
            KnowledgeReviewRow(
                retired = article.isArchived || article.sourceStatus == KnowledgeSourceStatus.WITHDRAWN,
                outdated = article.sourceStatus == KnowledgeSourceStatus.OUTDATED,
                offlineAvailable = article.isOfflineAvailable,
                hasVerificationMetadata = hasKnowledgeVerificationMetadata(
                    article.sourceStatus == KnowledgeSourceStatus.VERIFIED, article.verifiedAt,
                    article.sourceTitle, ru.dikora.app.data.knowledge.isSafeKnowledgeSource(article.sourceUrl),
                    article.body.isNotBlank(), now)
            )
        }.asIterable())
    }
    val appearance = LocalDalveterAppearanceSettings.current
    val colors = MaterialTheme.colorScheme
    val compact = appearance.density == AppearanceDensity.COMPACT
    val premium = isDalveterPremiumAppearance(appearance)
    val shape = RoundedCornerShape(if (premium) {
        if (appearance.cardShape == AppearanceCardShape.ROUNDED) 32.dp else 24.dp
    } else if (appearance.cardShape == AppearanceCardShape.ROUNDED) 28.dp else 20.dp)
    val v2 = resolveDalveterV2Presentation(appearance, colors)?.takeIf { it.strength > 0f }
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = if (premium) colors.surface else colors.surfaceContainerHigh, contentColor = colors.onSurface),
        border = if (premium) null else BorderStroke(1.dp, colors.outlineVariant),
        elevation = if (premium) CardDefaults.cardElevation(defaultElevation = 2.dp) else CardDefaults.cardElevation()) {
        Column(Modifier
            .then(if (v2 != null) Modifier.fillMaxWidth().dalveterV2PanelChrome(v2, shape)
                .testTag("knowledge-v2-overview-chrome") else Modifier)
            .padding(if (compact) 12.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Состояние каталога", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("Опубликовано: ${overview.published} · архив / снято: ${overview.retired}")
            Text("Доступно офлайн среди опубликованных: ${overview.offlinePublished}")
            Text("Полные метаданные редакционной проверки: ${overview.withVerificationMetadata}")
            Text("Нужна дополнительная проверка: ${overview.needsReview} (из них устарели: ${overview.outdated})")
            Text("Подсчёт по однозначным записям. Статус и ссылка не подтверждают правильность всех сведений или безопасность применения.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun KnowledgeFieldSummaryRow(article: KnowledgeArticle) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Text(
                if (article.isOfflineAvailable) "Офлайн" else "Нужна сеть",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (article.category.riskNotice() != null) {
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer) {
                Text(
                    "Требует осторожности",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        if (article.seasonalNotes.isNotBlank()) {
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    "Сезонность",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        val effectiveRegions = remember(article) { ru.dikora.app.data.knowledge.inferRegionsFromText(article) }
        if (effectiveRegions.isNotEmpty()) {
            val regionSummary = if (effectiveRegions.size == 1) effectiveRegions.first().label else "Регионы: ${effectiveRegions.size}"
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(
                    regionSummary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
