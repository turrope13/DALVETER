package ru.dikora.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.OutlinedButton
import ru.dikora.app.ui.theme.DikoraFilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import ru.dikora.app.data.search.GlobalSearchSort
import ru.dikora.app.data.search.GlobalSearchSelection
import ru.dikora.app.data.search.GlobalSearchCoordinator
import ru.dikora.app.data.search.GlobalSearchLoad
import ru.dikora.app.data.search.GlobalSearchModule
import ru.dikora.app.data.search.GlobalSearchResult
import ru.dikora.app.data.search.searchFacetChoices
import ru.dikora.app.data.search.searchVisibleDiagnostics
import ru.dikora.app.data.search.searchResultsLimited
import ru.dikora.app.ui.theme.DikoraClickableCard
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DikoraTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GlobalSearchScreen(
    coordinator: GlobalSearchCoordinator,
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onOpenResult: (GlobalSearchResult) -> Unit,
    onOpenFieldMode: (GlobalSearchResult) -> Unit,
    externalRefreshKey: Int = 0
) {
    var loadedRequest by remember(coordinator) { mutableStateOf<Triple<String, GlobalSearchSelection, Pair<Int, Int>>?>(null) }
    var load by remember(coordinator) { mutableStateOf<GlobalSearchLoad?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var lastAttemptedRetry by remember(coordinator) { mutableStateOf(0 to 0) }
    val filters = rememberGlobalSearchFilters()
    var moduleFilter by filters.module
    var favoritesOnly by filters.favorites
    var recentOnly by filters.recent
    var period by filters.period
    var categoryFilter by filters.category
    var statusFilter by filters.status
    var photosOnly by filters.photos
    var linkedOnly by filters.linked
    var sort by rememberSaveable { mutableStateOf(GlobalSearchSort.RELEVANCE) }
    val resultsListState = rememberLazyListState()
    var advancedOpen by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val selection = GlobalSearchSelection(moduleFilter, favoritesOnly, recentOnly, period,
        categoryFilter, statusFilter, photosOnly, linkedOnly, sort)
    val request = Triple(query.trim(), selection, retry to externalRefreshKey)
    val currentLoad = load.takeIf { loadedRequest == request }
    val loading = currentLoad == null && query.isNotBlank()
    LaunchedEffect(coordinator, request) {
        val normalized = request.first
        if (normalized.isBlank()) {
            load = GlobalSearchLoad(emptyList(), emptyMap(), emptyMap(), emptySet())
            loadedRequest = request
            return@LaunchedEffect
        }
        val forceRefresh = request.third != lastAttemptedRetry
        delay(250)
        try {
            val result = coordinator.search(normalized, forceRefresh, selection)
            currentCoroutineContext().ensureActive()
            load = result
            loadedRequest = request
            lastAttemptedRetry = request.third
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            currentCoroutineContext().ensureActive()
            load = GlobalSearchLoad(emptyList(), mapOf(GlobalSearchModule.ALL to "Поиск временно недоступен."), emptyMap(), emptySet())
            loadedRequest = request
            lastAttemptedRetry = request.third
        }
    }

    val filteredResults = currentLoad?.results.orEmpty()
    // Do not reset scroll on every filter response: filters and results share the list.
    // Keep facet options visible while changing a filter for the same query/module.
    val facetLoad = currentLoad ?: load.takeIf {
        loadedRequest?.first == request.first && loadedRequest?.second?.module == selection.module
    }
    val dynamicCategories = searchFacetChoices(facetLoad?.categories.orEmpty(), categoryFilter, MAX_TYPE_CHIPS)
    val dynamicStatuses = searchFacetChoices(facetLoad?.statuses.orEmpty(), statusFilter, MAX_TYPE_CHIPS)
    val activeCount = listOf(moduleFilter != GlobalSearchModule.ALL, favoritesOnly, recentOnly,
        period != SearchPeriod.ANY, categoryFilter != null, statusFilter != null,
        photosOnly, linkedOnly, sort != GlobalSearchSort.RELEVANCE).count { it }
    val resultsLimited = searchResultsLimited(currentLoad?.limitedModules.orEmpty(), moduleFilter)
    val orderedGroups = remember(filteredResults) {
        filteredResults.groupBy(GlobalSearchResult::module).entries.toList()
    }
    val visibleErrors = searchVisibleDiagnostics(currentLoad?.errors.orEmpty(), moduleFilter)
    val visibleWarnings = searchVisibleDiagnostics(currentLoad?.warnings.orEmpty(), moduleFilter)
    val failedModuleCount = currentLoad?.errors?.keys?.count { it != GlobalSearchModule.ALL } ?: 0
    val anySearchSourceWorked = GlobalSearchModule.ALL !in currentLoad?.errors.orEmpty() && failedModuleCount < SEARCHABLE_MODULE_COUNT

    Column(Modifier.fillMaxSize()) {
        DikoraModuleHeader("Глобальный поиск", "Локальный поиск по данным DALVETER", Icons.Rounded.Search, onBack)
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 6.dp),
            label = { Text("Что найти?") },
            placeholder = { Text("Выезды, места, маршруты, планы…") },
            singleLine = true,
            shape = DikoraTokens.controlRadius,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (query.isNotEmpty()) IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Очистить запрос")
                    }
                    IconButton(onClick = { retry++ }, enabled = query.isNotBlank() && !loading) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Повторить поиск")
                    }
                }
            }
        )
        LazyColumn(
            state = resultsListState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)
        ) {
            item(key = "search-filters") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlobalSearchModule.entries.forEach { module ->
                            DikoraFilterChip(selected = moduleFilter == module, onClick = {
                                if (moduleFilter != module) {
                                    moduleFilter = module
                                    categoryFilter = null
                                    statusFilter = null
                                    photosOnly = false
                                    linkedOnly = false
                                }
                            }, label = { Text(module.label) })
                        }
                    }

                    OutlinedButton(onClick = { advancedOpen = !advancedOpen },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter)
                            .heightIn(min = 56.dp).semantics {
                                stateDescription = if (advancedOpen) "Развёрнуто" else "Свёрнуто"
                            }, shape = DikoraTokens.controlRadius) {
                        Text(if (activeCount == 0) "Фильтры и сортировка" else "Фильтры и сортировка · $activeCount")
                    }
                    if (advancedOpen) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DikoraFilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, label = { Text("Избранное") }, leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp)) })
                            DikoraFilterChip(selected = recentOnly, onClick = { recentOnly = !recentOnly }, label = { Text("Недавние · 7 дней") }, leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp)) })
                            SearchPeriod.entries.forEach { option ->
                                DikoraFilterChip(selected = period == option, onClick = { period = option }, label = { Text(option.label) })
                            }
                        }
                        if (dynamicCategories.size > 1 || categoryFilter != null || moduleFilter == GlobalSearchModule.COMMUNITY) {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Тип:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                DikoraFilterChip(selected = categoryFilter == null, onClick = { categoryFilter = null }, label = { Text("Любой") })
                                dynamicCategories.forEach { category ->
                                    DikoraFilterChip(selected = categoryFilter == category, onClick = { categoryFilter = if (categoryFilter == category) null else category }, label = { Text(category, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                                }
                            }
                        }
                        if (dynamicStatuses.size > 1 || statusFilter != null || moduleFilter == GlobalSearchModule.COMMUNITY) {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Статус:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                DikoraFilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("Любой") })
                                dynamicStatuses.forEach { status ->
                                    DikoraFilterChip(selected = statusFilter == status, onClick = { statusFilter = if (statusFilter == status) null else status }, label = { Text(status, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                                }
                            }
                        }
                        if (moduleFilter == GlobalSearchModule.COMMUNITY || moduleFilter == GlobalSearchModule.KNOWLEDGE) {
                            val library = moduleFilter == GlobalSearchModule.KNOWLEDGE
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DikoraFilterChip(selected = photosOnly, onClick = { photosOnly = !photosOnly }, label = { Text(if (library) "Указана обложка" else "Есть фото") })
                                DikoraFilterChip(selected = linkedOnly, onClick = { linkedOnly = !linkedOnly }, label = { Text(if (library) "Ссылка на источник" else "Есть сохранённые связи") })
                            }
                        }

                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GlobalSearchSort.entries.forEach { option ->
                                DikoraFilterChip(selected = sort == option, onClick = { sort = option }, label = { Text(option.label) })
                            }
                        }
                        if (sort != GlobalSearchSort.RELEVANCE && moduleFilter == GlobalSearchModule.ALL) {
                            Text("Сортировка применяется ко всем совпадениям до ограничения; разделы упорядочены по первому результату.", modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter), style = MaterialTheme.typography.bodySmall)
                        }

                    }
                    if (activeCount > 0) {
                        TextButton(onClick = {
                            sort = GlobalSearchSort.RELEVANCE
                            moduleFilter = GlobalSearchModule.ALL
                            favoritesOnly = false
                            recentOnly = false
                            period = SearchPeriod.ANY
                            categoryFilter = null
                            statusFilter = null
                            photosOnly = false
                            linkedOnly = false
                        }, modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter)) { Text("Сбросить фильтры") }
                    }

                }
            }

            when {
                query.isBlank() -> item(key = "search-empty-query") { SearchMessage("Введите запрос", "Поиск выполняется только по сохранённым данным на этом устройстве.") }
                currentLoad == null -> item(key = "search-loading") { SearchMessage("Ищем…", "Проверяем подключённые локальные модули.") }
                else -> {
                    if (filteredResults.isNotEmpty()) {
                        val matched = currentLoad.matchingCounts.values.sumOf { it.toLong() }
                        item(key = "result-count") { Text("Показано ${filteredResults.size} из $matched совпадений в прочитанных источниках", modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    if (visibleErrors.isNotEmpty() || visibleWarnings.isNotEmpty()) {
                        item(key = "result-diagnostics") {
                        Column(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            visibleErrors.forEach { (module, message) ->
                                Text("${module.label}: $message", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            visibleWarnings.forEach { (module, message) ->
                                Text("${module.label}: $message", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { retry++ }, enabled = !loading) { Text("Повторить поиск") }
                        }
                        }
                    }
                    when {
                        filteredResults.isNotEmpty() -> {
                            if (resultsLimited) {
                                item(key = "result-limit-note") {
                                    Text("Показано до 40 совпадений на раздел после применения фильтров и сортировки. Уточните запрос для остальных записей.", modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            orderedGroups.forEach { (module, records) ->
                                item(key = "heading-${module.name}") {
                                    Text("${module.label} · ${records.size}${if (module in currentLoad.limitedModules) " из ${currentLoad.matchingCounts[module]}" else ""}", modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter).padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                items(records, key = GlobalSearchResult::resultKey) { result ->
                                    Column(Modifier.padding(horizontal = DikoraTokens.pageGutter)) { GlobalSearchResultCard(result, onOpen = { onOpenResult(result) }, onFieldMode = { onOpenFieldMode(result) }) }
                                }
                            }
                        }
                        currentLoad.errors.isNotEmpty() && !anySearchSourceWorked -> item(key = "search-result-message") { SearchMessage("Источники недоступны", "Не удалось прочитать локальные данные. Проверьте сообщения выше и повторите поиск.") }
                        visibleErrors.isNotEmpty() && filteredResults.isEmpty() -> item(key = "search-result-message") { SearchMessage("Модуль недоступен", "Не удалось прочитать выбранный модуль. Повторите поиск.") }
                        visibleWarnings.isNotEmpty() -> item(key = "search-result-message") { SearchMessage("В прочитанных данных совпадений нет", "Некоторые источники или связи недоступны. Повторите поиск после проверки предупреждений.") }
                        resultsLimited -> item(key = "search-result-message") { SearchMessage("Выдача ограничена", "Уточните запрос или сбросьте фильтры.") }
                        else -> item(key = "search-result-message") { SearchMessage("Совпадений нет", "Попробуйте изменить запрос или фильтры. Совпадения ищутся буквально, без приблизительных догадок.") }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlobalSearchResultCard(result: GlobalSearchResult, onOpen: () -> Unit, onFieldMode: () -> Unit) {
    DikoraClickableCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(iconFor(result.module), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(result.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(result.module.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                result.isFavorite?.takeIf { it }?.let { Icon(Icons.Rounded.Star, contentDescription = "Избранное", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp)) }
            }
            if (result.description.isNotBlank()) Text(result.description, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                result.category?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                result.status?.let { status ->
                    Text(if (result.category == null) status else " · $status", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.weight(1f))
                result.timestamp?.let { Text(formatSearchDate(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (result.fieldModePlanId != null || result.fieldModeOutingId != null || result.fieldModePlaceId != null) {
                TextButton(onClick = onFieldMode, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Explore, contentDescription = null)
                    Text("Открыть в полевом режиме", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun SearchMessage(title: String, detail: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 26.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun iconFor(module: GlobalSearchModule): ImageVector = when (module) {
    GlobalSearchModule.JOURNAL -> Icons.AutoMirrored.Rounded.MenuBook
    GlobalSearchModule.MAP -> Icons.Rounded.Place
    GlobalSearchModule.GEAR -> Icons.Rounded.Build
    GlobalSearchModule.PLANNER -> Icons.Rounded.CalendarMonth
    GlobalSearchModule.KNOWLEDGE -> Icons.AutoMirrored.Rounded.MenuBook
    GlobalSearchModule.WEATHER -> Icons.Rounded.Cloud
    GlobalSearchModule.SAFETY -> Icons.Rounded.Security
    GlobalSearchModule.COMMUNITY -> Icons.Rounded.Person
    GlobalSearchModule.ALL -> Icons.Rounded.Search
}

private fun formatSearchDate(value: Long): String = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(value))

private const val SEARCHABLE_MODULE_COUNT = 8
private const val MAX_TYPE_CHIPS = 8
