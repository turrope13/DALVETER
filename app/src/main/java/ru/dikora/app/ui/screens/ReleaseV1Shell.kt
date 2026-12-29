package ru.dikora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.data.profile.HomeRegionCatalog

internal enum class ReleaseV1Tab(val label: String) {
    ANIMALS("Животные"), FISH("Рыбы"), MAP("Карта"), GROUNDS("Угодья"), PREPARATION("Подготовка")
}

internal fun releaseV1Species(entries: List<KnowledgeEntry>, tab: ReleaseV1Tab, query: String = "",
                              checkCancellation: () -> Unit = {}): List<KnowledgeEntry> {
    val categories = when (tab) {
        ReleaseV1Tab.ANIMALS -> setOf(KnowledgeCategory.MAMMALS, KnowledgeCategory.BIRDS,
            KnowledgeCategory.INSECTS, KnowledgeCategory.ARACHNIDS, KnowledgeCategory.AMPHIBIANS, KnowledgeCategory.REPTILES)
        ReleaseV1Tab.FISH -> setOf(KnowledgeCategory.FISH)
        else -> return emptyList()
    }
    return searchKnowledge(knowledgeBrowseScope(entries, categories = categories, availableOfflineOnly = true),
        query = query, checkCancellation = checkCancellation)
}

/** The first edition has exactly five top-level destinations. Existing full-app navigation is untouched. */
@Composable
internal fun ReleaseV1Shell(
    repository: KnowledgeRepository,
    mapContent: @Composable (onOpenGrounds: () -> Unit) -> Unit,
    groundsContent: @Composable (onOpenMap: () -> Unit) -> Unit,
    preparationContent: @Composable () -> Unit,
    animalRulesContent: @Composable (KnowledgeArticle) -> Unit = {},
    fishRulesContent: @Composable (KnowledgeArticle) -> Unit = {},
) {
    var selected by rememberSaveable { mutableStateOf(ReleaseV1Tab.ANIMALS.name) }
    val tab = ReleaseV1Tab.entries.firstOrNull { it.name == selected } ?: ReleaseV1Tab.ANIMALS
    var animalQuery by rememberSaveable { mutableStateOf("") }
    var fishQuery by rememberSaveable { mutableStateOf("") }
    var articleId by rememberSaveable { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val catalog by produceState<KnowledgeLoadResult?>(null, repository, retry) {
        value = null
        value = withContext(Dispatchers.IO) { repository.loadPublicCatalog() }
    }
    val openArticle = articleId
    BackHandler(enabled = openArticle != null) { articleId = null }
    Scaffold(
        modifier = Modifier.testTag("release-v1-shell"),
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup()) {
                    val availableWidth = maxWidth
                    val density = LocalDensity.current
                    val style = MaterialTheme.typography.labelLarge
                    val measurer = rememberTextMeasurer()
                    // Measure both selection font weights using the actual system scale.
                    // Equal 160dp cells clipped the long Russian labels at 320dp / 200%.
                    val textSizes = ReleaseV1Tab.entries.associateWith { item ->
                        listOf(FontWeight.Medium, FontWeight.Bold).map { weight ->
                            measurer.measure(AnnotatedString(item.label),
                                style = style.copy(fontWeight = weight, textAlign = TextAlign.Center),
                                maxLines = 1, softWrap = false)
                        }
                    }
                    val requiredWidths = textSizes.mapValues { (_, layouts) ->
                        val widthPx = layouts.maxOf { ceil(maxOf(it.size.width.toFloat(), it.multiParagraph.width)).toInt() }
                        maxOf(48.dp, with(density) { widthPx.toDp() } + 10.dp)
                    }
                    fun packGroups(items: List<ReleaseV1Tab>): List<List<ReleaseV1Tab>> {
                        val groups = mutableListOf<MutableList<ReleaseV1Tab>>()
                        var usedWidth = 0.dp
                        for (item in items) {
                            val required = requiredWidths.getValue(item)
                            if (groups.isEmpty() || usedWidth + required > availableWidth) {
                                groups.add(mutableListOf(item))
                                usedWidth = required
                            } else {
                                groups.last().add(item)
                                usedWidth += required
                            }
                        }
                        return groups
                    }
                    // At enlarged text reserve an entire row for the two longest labels.
                    // The three shorter choices remain direct and share a row only when measured widths fit.
                    val roomy = density.fontScale >= 1.5f || availableWidth < 360.dp
                    val groups = if (roomy) {
                        listOf(listOf(ReleaseV1Tab.ANIMALS)) +
                            packGroups(listOf(ReleaseV1Tab.FISH, ReleaseV1Tab.MAP, ReleaseV1Tab.GROUNDS)) +
                            listOf(listOf(ReleaseV1Tab.PREPARATION))
                    } else packGroups(ReleaseV1Tab.entries)
                    Column(Modifier.fillMaxWidth()) {
                        groups.forEach { group ->
                            val equalWidth = availableWidth / group.size
                            val equalCells = group.all { requiredWidths.getValue(it) <= equalWidth }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                group.forEach { item ->
                                    BoxWithConstraints(
                                        Modifier.weight(if (equalCells) 1f else requiredWidths.getValue(item).value)
                                            .heightIn(min = 56.dp)
                                            .selectable(selected = tab == item, role = Role.Tab, onClick = {
                                                if (tab != item) { articleId = null; selected = item.name }
                                            }).padding(horizontal = 4.dp, vertical = 8.dp)
                                            .testTag("release-v1-tab-" + item.name),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val weight = if (tab == item) FontWeight.Bold else FontWeight.Medium
                                        val labelStyle = style.copy(fontWeight = weight, textAlign = TextAlign.Center)
                                        // The actual post-padding cell width is authoritative for line extents.
                                        // Match the existing complete-text helper without exposing its file-private API.
                                        val widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
                                        val measured = measurer.measure(AnnotatedString(item.label), style = labelStyle,
                                            constraints = Constraints(maxWidth = widthPx))
                                        val lastBottom = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
                                        val heightPx = ceil(maxOf(measured.size.height.toFloat(),
                                            measured.multiParagraph.height, lastBottom)).toInt()
                                        val minimumHeight = with(density) { heightPx.toDp() } + 2.dp
                                        Text(item.label, modifier = Modifier.fillMaxWidth().heightIn(min = minimumHeight),
                                            color = if (tab == item) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            style = labelStyle)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                ReleaseV1Tab.MAP -> mapContent { selected = ReleaseV1Tab.GROUNDS.name; articleId = null }
                ReleaseV1Tab.GROUNDS -> groundsContent { selected = ReleaseV1Tab.MAP.name; articleId = null }
                ReleaseV1Tab.PREPARATION -> preparationContent()
                else -> {
                    val query = if (tab == ReleaseV1Tab.ANIMALS) animalQuery else fishQuery
                    val loaded = catalog
                    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("release-v1-species"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tab.label, Modifier.padding(top = 12.dp).semantics { heading() },
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        when (loaded) {
                            null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                            is KnowledgeLoadResult.Failure -> {
                                Text("Не удалось открыть встроенный справочник.", color = MaterialTheme.colorScheme.error)
                                Button(onClick = { retry++ }) { Text("Повторить") }
                            }
                            is KnowledgeLoadResult.Success -> {
                                val allowed = remember(loaded, tab) {
                                    knowledgeBrowseScope(loaded.entries, categories = if (tab == ReleaseV1Tab.FISH)
                                        setOf(KnowledgeCategory.FISH) else setOf(KnowledgeCategory.MAMMALS,
                                        KnowledgeCategory.BIRDS, KnowledgeCategory.INSECTS, KnowledgeCategory.ARACHNIDS,
                                        KnowledgeCategory.AMPHIBIANS, KnowledgeCategory.REPTILES), availableOfflineOnly = true)
                                }
                                val article = allowed.singleOrNull { it.article.id == openArticle }?.article
                                if (article != null) {
                                    ReleaseV1SpeciesDetail(article, onBack = { articleId = null },
                                        rulesContent = if (tab == ReleaseV1Tab.FISH) fishRulesContent else animalRulesContent)
                                } else {
                                    OutlinedTextField(value = query, onValueChange = { value ->
                                        if (tab == ReleaseV1Tab.FISH) fishQuery = value.take(256) else animalQuery = value.take(256)
                                    }, label = { Text("Поиск") }, singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("release-v1-search"))
                                    loaded.catalogWarning?.let { Text("Не удалось подтвердить обновление каталога. Показаны доступные данные.",
                                        style = MaterialTheme.typography.bodySmall) }
                                    val results by produceState<Pair<String, List<KnowledgeEntry>>?>(null, loaded, tab, query) {
                                        value = withContext(Dispatchers.Default) {
                                            val job = currentCoroutineContext()
                                            "${tab.name}:$query" to releaseV1Species(loaded.entries, tab, query) { job.ensureActive() }
                                        }
                                    }
                                    val list = results?.takeIf { it.first == "${tab.name}:$query" }?.second
                                    if (list == null) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                                    else if (list.isEmpty()) Text("Ничего не найдено.")
                                    else LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("release-v1-species-list"),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        items(list, key = { it.article.id }) { entry ->
                                            val a = entry.article
                                            Surface(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                                                .clickable(role = Role.Button, onClick = { articleId = a.id })
                                                .testTag("release-v1-species-" + a.id),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = MaterialTheme.shapes.medium) {
                                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                    a.imageAssetPath?.takeIf { it.isNotBlank() }?.let {
                                                        KnowledgeAssetImage(a.id, it, Modifier.size(56.dp))
                                                    }
                                                    Column(Modifier.weight(1f)) {
                                                        Text(a.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                                        Text(a.category.label, style = MaterialTheme.typography.bodySmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseV1SpeciesDetail(article: KnowledgeArticle, onBack: () -> Unit,
                                   rulesContent: @Composable (KnowledgeArticle) -> Unit, photoFirst: Boolean = false) {
    key(article.id) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("release-v1-detail"),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp).testTag("release-v1-detail-back")) {
                Text("К списку")
            }
            Text(article.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold)
            if (!photoFirst) article.scientificName?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            article.imageAssetPath?.takeIf { it.isNotBlank() }?.let { path ->
                val context = LocalContext.current.applicationContext
                val gallery by produceState<KnowledgePhotoGallery?>(null, article.id, path) {
                    value = try {
                        withContext(Dispatchers.IO) { BundledKnowledgePhotoCredits.gallery(context, article.id, path) }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        KnowledgePhotoGallery(emptyList())
                    }
                }
                gallery?.let { KnowledgeGalleryBody(article.id, article.title, path, it) }
                    ?: Text("Проверяем иллюстрацию…", style = MaterialTheme.typography.bodySmall)
            }
            if (photoFirst) {
                if (article.imageAssetPath.isNullOrBlank()) Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant) {
                    Text("Подтверждённое фото пока отсутствует", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
                }
                article.scientificName?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            Text(article.sourceStatus.label, style = MaterialTheme.typography.labelLarge)
            article.category.riskNotice()?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (article.summary.isNotBlank()) Text(article.summary, fontWeight = FontWeight.SemiBold)
            if (article.body.isNotBlank()) Text(article.body)
            if (article.regionalNotes.isNotBlank()) {
                Text("Ареал", style = MaterialTheme.typography.titleMedium)
                Text(article.regionalNotes)
            }
            if (article.seasonalNotes.isNotBlank()) {
                Text("Сезонные сведения о виде (не сроки разрешённой охоты/рыбалки)", style = MaterialTheme.typography.titleMedium)
                Text(article.seasonalNotes)
            }
            rulesContent(article)
            Text("Источник", style = MaterialTheme.typography.titleMedium)
            if (article.sourceTitle.isNotBlank()) Text(article.sourceTitle)
            if (isSafeKnowledgeSource(article.sourceUrl)) Text(article.sourceUrl.orEmpty(), style = MaterialTheme.typography.bodySmall)
            article.sourceScopes().forEach { evidence ->
                Text("${evidence.kind.label} · ${evidence.checkedOn}", style = MaterialTheme.typography.labelLarge)
                Text(evidence.sourceUrl, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** New release uses the verified legacy article renderer and its license/credit handling. */
@Composable
internal fun ReleaseV102SpeciesBrowser(
    repository: KnowledgeRepository,
    tab: ReleaseV1Tab,
    profileRegionId: String?,
    rulesContent: @Composable (KnowledgeArticle) -> Unit,
) {
    require(tab == ReleaseV1Tab.ANIMALS || tab == ReleaseV1Tab.FISH)
    val profileRegion = HomeRegionCatalog.find(profileRegionId)
    var query by rememberSaveable(tab.name) { mutableStateOf("") }
    var articleId by rememberSaveable(tab.name) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val catalog by produceState<KnowledgeLoadResult?>(null, repository, retry) {
        value = null
        value = withContext(Dispatchers.IO) { repository.loadPublicCatalog() }
    }
    BackHandler(enabled = articleId != null) { articleId = null }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("release-v1-species"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (articleId == null) Text(tab.label, Modifier.padding(top = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        when (val loaded = catalog) {
            null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            is KnowledgeLoadResult.Failure -> {
                Text("Не удалось открыть встроенный справочник.", color = MaterialTheme.colorScheme.error)
                Button(onClick = { retry++ }) { Text("Повторить") }
            }
            is KnowledgeLoadResult.Success -> {
                val allowed = remember(loaded, tab) {
                    knowledgeBrowseScope(loaded.entries, categories = if (tab == ReleaseV1Tab.FISH)
                        setOf(KnowledgeCategory.FISH) else setOf(KnowledgeCategory.MAMMALS,
                        KnowledgeCategory.BIRDS, KnowledgeCategory.INSECTS, KnowledgeCategory.ARACHNIDS,
                        KnowledgeCategory.AMPHIBIANS, KnowledgeCategory.REPTILES), availableOfflineOnly = true)
                }
                val article = allowed.singleOrNull { it.article.id == articleId }?.article
                if (article != null) {
                    ReleaseV1SpeciesDetail(article, onBack = { articleId = null }, rulesContent = rulesContent, photoFirst = true)
                } else {
                    if (tab == ReleaseV1Tab.ANIMALS) {
                        Text(profileRegion?.let { "${it.name} · сначала региональные сведения, не разрешение на охоту" }
                            ?: "Выберите регион в профиле", style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("release-v102-profile-region"))
                    }
                    OutlinedTextField(query, { query = it.take(256) }, label = { Text("Поиск") },
                        singleLine = true, modifier = Modifier.fillMaxWidth().testTag("release-v1-search"))
                    loaded.catalogWarning?.let { Text("Не удалось подтвердить обновление каталога. Показаны доступные данные.",
                        style = MaterialTheme.typography.bodySmall) }
                    val regionKey = if (tab == ReleaseV1Tab.ANIMALS) profileRegion?.id else null
                    val key = "${tab.name}:$regionKey:$query"
                    val results by produceState<Pair<String, List<KnowledgeEntry>>?>(null, loaded, tab, query, regionKey) {
                        value = withContext(Dispatchers.Default) {
                            val job = currentCoroutineContext()
                            val filtered = releaseV1Species(loaded.entries, tab, query) { job.ensureActive() }
                            val ordered = if (tab == ReleaseV1Tab.ANIMALS)
                                prioritizeRegionalHuntingReferences(filtered, regionKey) { job.ensureActive() } else filtered
                            key to ordered
                        }
                    }
                    val rows = results?.takeIf { it.first == key }?.second
                    if (rows == null) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                    else if (rows.isEmpty()) Text("Ничего не найдено.")
                    else if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 360 &&
                        LocalDensity.current.fontScale <= 1.3f) {
                        Box(Modifier.weight(1f).fillMaxWidth().testTag("v104-species-grid")) {
                            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
                                modifier = Modifier.fillMaxSize().testTag("release-v1-species-list"),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 12.dp),
                            ) {
                                items(count = rows.size, key = { index -> rows[index].article.id }) { index ->
                                    val article = rows[index].article
                                    val hasNotice = if (tab == ReleaseV1Tab.ANIMALS && regionKey != null) {
                                        remember(article.id, regionKey) {
                                            regionalHuntingReferenceState(article.id, regionKey) == RegionalHuntingReferenceState.HAS_NOTICE
                                        }
                                    } else false
                                    ReleaseV104SpeciesPhotoCard(article, hasNotice) { articleId = article.id }
                                }
                            }
                        }
                    } else LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("release-v1-species-list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(rows, key = { it.article.id }) { entry ->
                            val a = entry.article
                            Surface(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp)
                                    .clickable(role = Role.Button, onClick = { articleId = a.id })
                                    .testTag("release-v1-species-" + a.id),
                                color = MaterialTheme.colorScheme.surface,
                                shape = MaterialTheme.shapes.large,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shadowElevation = 2.dp,
                            ) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    a.imageAssetPath?.takeIf { it.isNotBlank() }?.let {
                                        KnowledgeAssetImage(a.id, it, Modifier.size(66.dp))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(a.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(a.category.label, style = MaterialTheme.typography.bodySmall)
                                        if (tab == ReleaseV1Tab.ANIMALS && regionKey != null) {
                                            val state = remember(a.id, regionKey) { regionalHuntingReferenceState(a.id, regionKey) }
                                            if (state == RegionalHuntingReferenceState.HAS_NOTICE)
                                                Text("Региональная справка", style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    if (LocalDensity.current.fontScale <= 1.3f) ReleaseV103Chevron()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
