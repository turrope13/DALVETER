package ru.dikora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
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
import ru.dikora.app.ui.theme.DalveterBackAction
import ru.dikora.app.ui.theme.DalveterEditorialCard
import ru.dikora.app.ui.theme.DalveterNoticeCard
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterSearchBar
import ru.dikora.app.ui.theme.DalveterSpacing
import ru.dikora.app.ui.theme.DalveterStatusChip
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.rememberDalveterSurfaces

internal enum class ReleaseV1Tab(val label: String) {
    ANIMALS("Животные"), FISH("Рыбы"), MAP("Карта"), GROUNDS("Угодья"), PREPARATION("Подготовка")
}

internal fun releaseV1Species(
    entries: List<KnowledgeEntry>,
    tab: ReleaseV1Tab,
    query: String = "",
    checkCancellation: () -> Unit = {},
): List<KnowledgeEntry> {
    val categories = when (tab) {
        ReleaseV1Tab.ANIMALS -> setOf(
            KnowledgeCategory.MAMMALS, KnowledgeCategory.BIRDS,
            KnowledgeCategory.INSECTS, KnowledgeCategory.ARACHNIDS, KnowledgeCategory.AMPHIBIANS, KnowledgeCategory.REPTILES,
        )
        ReleaseV1Tab.FISH -> setOf(KnowledgeCategory.FISH)
        else -> return emptyList()
    }
    return searchKnowledge(
        knowledgeBrowseScope(entries, categories = categories, availableOfflineOnly = true),
        query = query,
        checkCancellation = checkCancellation,
    )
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
                    val textSizes = ReleaseV1Tab.entries.associateWith { item ->
                        listOf(FontWeight.Medium, FontWeight.Bold).map { weight ->
                            measurer.measure(
                                AnnotatedString(item.label),
                                style = style.copy(fontWeight = weight, textAlign = TextAlign.Center),
                                maxLines = 1,
                                softWrap = false,
                            )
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
                                        Modifier
                                            .weight(if (equalCells) 1f else requiredWidths.getValue(item).value)
                                            .heightIn(min = 56.dp)
                                            .selectable(selected = tab == item, role = Role.Tab, onClick = {
                                                if (tab != item) { articleId = null; selected = item.name }
                                            })
                                            .padding(horizontal = 4.dp, vertical = 8.dp)
                                            .testTag("release-v1-tab-" + item.name),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val weight = if (tab == item) FontWeight.Bold else FontWeight.Medium
                                        val labelStyle = style.copy(fontWeight = weight, textAlign = TextAlign.Center)
                                        val widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
                                        val measured = measurer.measure(
                                            AnnotatedString(item.label),
                                            style = labelStyle,
                                            constraints = Constraints(maxWidth = widthPx),
                                        )
                                        val lastBottom = if (measured.lineCount > 0) measured.getLineBottom(measured.lineCount - 1) else 0f
                                        val heightPx = ceil(
                                            maxOf(measured.size.height.toFloat(), measured.multiParagraph.height, lastBottom),
                                        ).toInt()
                                        val minimumHeight = with(density) { heightPx.toDp() } + 2.dp
                                        Text(
                                            text = item.label,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = minimumHeight),
                                            color = if (tab == item) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            style = labelStyle,
                                        )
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
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("release-v1-species"),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = tab.label,
                            modifier = Modifier.padding(top = 12.dp).semantics { heading() },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        when (loaded) {
                            null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                            is KnowledgeLoadResult.Failure -> {
                                Text("Не удалось открыть встроенный справочник.", color = MaterialTheme.colorScheme.error)
                                Button(onClick = { retry++ }) { Text("Повторить") }
                            }
                            is KnowledgeLoadResult.Success -> {
                                val allowed = remember(loaded, tab) {
                                    knowledgeBrowseScope(
                                        loaded.entries,
                                        categories = if (tab == ReleaseV1Tab.FISH) setOf(KnowledgeCategory.FISH) else setOf(
                                            KnowledgeCategory.MAMMALS, KnowledgeCategory.BIRDS, KnowledgeCategory.INSECTS,
                                            KnowledgeCategory.ARACHNIDS, KnowledgeCategory.AMPHIBIANS, KnowledgeCategory.REPTILES,
                                        ),
                                        availableOfflineOnly = true,
                                    )
                                }
                                val article = allowed.singleOrNull { it.article.id == openArticle }?.article
                                if (article != null) {
                                    ReleaseV1SpeciesDetail(
                                        article,
                                        onBack = { articleId = null },
                                        rulesContent = if (tab == ReleaseV1Tab.FISH) fishRulesContent else animalRulesContent,
                                    )
                                } else {
                                    OutlinedTextField(
                                        value = query,
                                        onValueChange = { value ->
                                            if (tab == ReleaseV1Tab.FISH) fishQuery = value.take(256) else animalQuery = value.take(256)
                                        },
                                        label = { Text("Поиск") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("release-v1-search"),
                                    )
                                    loaded.catalogWarning?.let {
                                        Text(
                                            "Не удалось подтвердить обновление каталога. Показаны доступные данные.",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                    val results by produceState<Pair<String, List<KnowledgeEntry>>?>(null, loaded, tab, query) {
                                        value = withContext(Dispatchers.Default) {
                                            val job = currentCoroutineContext()
                                            "${tab.name}:$query" to releaseV1Species(loaded.entries, tab, query) { job.ensureActive() }
                                        }
                                    }
                                    val list = results?.takeIf { it.first == "${tab.name}:$query" }?.second
                                    if (list == null) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                                    else if (list.isEmpty()) Text("Ничего не найдено.")
                                    else LazyColumn(
                                        Modifier.weight(1f).fillMaxWidth().testTag("release-v1-species-list"),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        items(list, key = { it.article.id }) { entry ->
                                            val a = entry.article
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 64.dp)
                                                    .clickable(role = Role.Button, onClick = { articleId = a.id })
                                                    .testTag("release-v1-species-" + a.id),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = MaterialTheme.shapes.medium,
                                            ) {
                                                Row(
                                                    Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReleaseV1SpeciesDetail(
    article: KnowledgeArticle,
    onBack: () -> Unit,
    rulesContent: @Composable (KnowledgeArticle) -> Unit,
    photoFirst: Boolean = false,
    introNotice: String? = null,
) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    key(article.id) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = DalveterSpacing.xs)
                .testTag("release-v1-detail"),
            verticalArrangement = Arrangement.spacedBy(DalveterSpacing.md),
        ) {
            DalveterBackAction(
                label = "К списку",
                onClick = onBack,
                modifier = Modifier.testTag("release-v1-detail-back"),
            )

            introNotice?.let { DalveterNoticeCard(text = it) }

            // Hero photograph first (or honest placeholder), preserving exact credit & license pipeline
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
                gallery?.let { KnowledgeGalleryBody(article.id, article.title, path, it, inlineSwipe = photoFirst) }
                    ?: DalveterNoticeCard(text = "Проверяем иллюстрацию…")
            }
            if (!photoFirst && article.category in natureCategories && article.imageAssetPath.isNullOrBlank()) {
                DalveterNoticeCard(text = "Фото отсутствует")
            }
            if (photoFirst && article.imageAssetPath.isNullOrBlank()) {
                DalveterNoticeCard(
                    title = "Фото уточняется",
                    text = "Подтверждённое фото пока отсутствует",
                )
            }

            DalveterEditorialCard(elevated = true) {
                Text(
                    text = article.title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = tokens.ink,
                )
                article.scientificName?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
                }
                if (photoFirst || article.category in natureCategories) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DalveterStatusChip(text = article.category.label)
                        DalveterStatusChip(text = article.sourceStatus.label, accent = true)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DalveterStatusChip(text = article.category.label)
                        DalveterStatusChip(text = article.sourceStatus.label, accent = true)
                    }
                }
                article.category.riskNotice()?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
                if (article.summary.isNotBlank()) {
                    Text(article.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.ink)
                }
                if (!photoFirst && article.body.isNotBlank()) {
                    Text(article.body, style = MaterialTheme.typography.bodyMedium, color = tokens.ink)
                }
            }

            // In the compact edition, practical rules and risks are visible without expanding sections.
            if (photoFirst) {
                DalveterEditorialCard(elevated = true) { rulesContent(article) }
                if (article.body.isNotBlank()) {
                    V107Disclosure("Описание вида", "v107-species-description") {
                        Text(article.body, style = MaterialTheme.typography.bodyMedium, color = tokens.ink)
                    }
                }
                if (article.regionalNotes.isNotBlank() || article.seasonalNotes.isNotBlank()) {
                    V107Disclosure("Ареал и сезонность", "v107-species-region-notes") {
                        V107SpeciesNotes(article)
                    }
                }
                V107Disclosure("Источники", "v107-species-sources") { V107SpeciesSources(article) }
            } else {
                if (article.regionalNotes.isNotBlank() || article.seasonalNotes.isNotBlank()) {
                    DalveterEditorialCard(elevated = true) { V107SpeciesNotes(article) }
                }
                DalveterEditorialCard(elevated = true) { rulesContent(article) }
                DalveterEditorialCard {
                    Text("Источник", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.ink)
                    V107SpeciesSources(article)
                }
            }
            Spacer(Modifier.height(DalveterSpacing.md))
        }
    }
}

@Composable
private fun V107Disclosure(title: String, tag: String, content: @Composable ColumnScope.() -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val tokens = rememberDalveterSurfaces().swiss
    DalveterEditorialCard(elevated = true, contentPadding = PaddingValues(12.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .testTag(tag).clickable(role = Role.Button) { expanded = !expanded }
                .semantics { stateDescription = if (expanded) "Развёрнуто" else "Свёрнуто" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, color = tokens.ink)
            Text(if (expanded) "−" else "+", style = MaterialTheme.typography.titleLarge, color = tokens.ink)
        }
        if (expanded) {
            HorizontalDivider(color = tokens.hairline)
            Column(Modifier.fillMaxWidth().testTag("$tag-content"), verticalArrangement = Arrangement.spacedBy(DalveterSpacing.xs),
                content = content)
        }
    }
}

@Composable
private fun V107SpeciesNotes(article: KnowledgeArticle) {
    val tokens = rememberDalveterSurfaces().swiss
    if (article.regionalNotes.isNotBlank()) {
        Text("Ареал", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.ink)
        Text(article.regionalNotes, style = MaterialTheme.typography.bodyMedium, color = tokens.ink)
    }
    if (article.regionalNotes.isNotBlank() && article.seasonalNotes.isNotBlank()) HorizontalDivider(color = tokens.hairline)
    if (article.seasonalNotes.isNotBlank()) {
        Text("Сезонные сведения о виде (не сроки разрешённой охоты/рыбалки)",
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.ink)
        Text(article.seasonalNotes, style = MaterialTheme.typography.bodyMedium, color = tokens.ink)
    }
}

@Composable
private fun V107SpeciesSources(article: KnowledgeArticle) {
    val tokens = rememberDalveterSurfaces().swiss
    if (article.sourceTitle.isNotBlank()) {
        Text(article.sourceTitle, style = MaterialTheme.typography.bodyMedium, color = tokens.ink)
    }
    if (isSafeKnowledgeSource(article.sourceUrl)) {
        Text(article.sourceUrl.orEmpty(), style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
    }
    article.sourceScopes().forEach { evidence ->
        HorizontalDivider(color = tokens.hairline)
        Text("${evidence.kind.label} · ${evidence.checkedOn}", style = MaterialTheme.typography.labelLarge, color = tokens.ink)
        Text(evidence.sourceUrl, style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
    }
}

private val animalSpeciesCategories = listOf(
    KnowledgeCategory.MAMMALS, KnowledgeCategory.BIRDS, KnowledgeCategory.REPTILES,
    KnowledgeCategory.AMPHIBIANS, KnowledgeCategory.INSECTS, KnowledgeCategory.ARACHNIDS,
)

/** New release uses the verified legacy article renderer and its license/credit handling. */
@Composable
internal fun ReleaseV102SpeciesBrowser(
    repository: KnowledgeRepository,
    tab: ReleaseV1Tab,
    profileRegionId: String?,
    onBack: (() -> Unit)? = null,
    rulesContent: @Composable (KnowledgeArticle) -> Unit,
) {
    require(tab == ReleaseV1Tab.ANIMALS || tab == ReleaseV1Tab.FISH)
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val profileRegion = HomeRegionCatalog.find(profileRegionId)
    var query by rememberSaveable(tab.name) { mutableStateOf("") }
    var selectedCategoryName by rememberSaveable(tab.name) { mutableStateOf<String?>(null) }
    // Save the region identity, not a bare checkbox. A restored filter cannot apply to a different region.
    var regionalFilterId by rememberSaveable(tab.name) { mutableStateOf<String?>(null) }
    val regionKey = profileRegion?.id
    LaunchedEffect(regionKey) {
        if (regionalFilterId != regionKey) regionalFilterId = null
    }
    var articleId by rememberSaveable(tab.name) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val gridState = key(tab, regionKey, query, selectedCategoryName, regionalFilterId) { rememberLazyGridState() }
    val listState = key(tab, regionKey, query, selectedCategoryName, regionalFilterId) { rememberLazyListState() }
    // Horizontal filter position belongs to the browser, not the conditional list or its result key.
    val filterScrollState = key(tab) { rememberScrollState() }
    val catalog by produceState<KnowledgeLoadResult?>(null, repository, retry) {
        value = null
        value = withContext(Dispatchers.IO) { repository.loadPublicCatalog() }
    }
    BackHandler(enabled = articleId != null) { articleId = null }
    Column(
        Modifier.fillMaxSize().padding(horizontal = DalveterSpacing.screenHorizontal).testTag("release-v1-species"),
        verticalArrangement = Arrangement.spacedBy(DalveterSpacing.sm),
    ) {
        if (articleId == null) {
            if (onBack != null) {
                Box(Modifier.padding(top = DalveterSpacing.xs)) {
                    DalveterBackAction(
                        label = "Справочник",
                        onClick = onBack,
                        modifier = Modifier.testTag("release-v106-reference-back"),
                    )
                }
            }
            Text(
                text = tab.label,
                modifier = Modifier.padding(top = if (onBack == null) 8.dp else 0.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = tokens.ink,
            )
        }
        when (val loaded = catalog) {
            null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            is KnowledgeLoadResult.Failure -> {
                DalveterEditorialCard {
                    Text("Не удалось открыть встроенный справочник.", color = MaterialTheme.colorScheme.error)
                    Button(onClick = { retry++ }) { Text("Повторить") }
                }
            }
            is KnowledgeLoadResult.Success -> {
                val allowed = remember(loaded, tab) {
                    knowledgeBrowseScope(
                        loaded.entries,
                        categories = if (tab == ReleaseV1Tab.FISH) setOf(KnowledgeCategory.FISH) else setOf(
                            KnowledgeCategory.MAMMALS, KnowledgeCategory.BIRDS, KnowledgeCategory.INSECTS,
                            KnowledgeCategory.ARACHNIDS, KnowledgeCategory.AMPHIBIANS, KnowledgeCategory.REPTILES,
                        ),
                        availableOfflineOnly = true,
                    )
                }
                val article = allowed.singleOrNull { it.article.id == articleId }?.article
                if (article != null) {
                    ReleaseV1SpeciesDetail(article, onBack = { articleId = null }, rulesContent = rulesContent, photoFirst = true)
                } else {
                    Surface(
                        shape = RoundedCornerShape(DalveterRadius.chip),
                        color = if (profileRegion != null) surfaces.accentSoft else surfaces.cardSubtle,
                        border = BorderStroke(
                            DalveterStroke.hairline,
                            if (profileRegion != null) surfaces.accentBorder else tokens.hairline,
                        ),
                    ) {
                        val regionCaption = if (tab == ReleaseV1Tab.ANIMALS) {
                            profileRegion?.let { "${it.name} · сначала региональные сведения, не разрешение на охоту" }
                                ?: "Выберите регион в профиле"
                        } else {
                            profileRegion?.let { "${it.name} · региональная справка не разрешает вылов" }
                                ?: "Выберите регион в профиле"
                        }
                        Text(
                            text = regionCaption,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (profileRegion != null) tokens.accentText else tokens.mutedInk,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("release-v102-profile-region"),
                        )
                    }
                    DalveterSearchBar(
                        value = query,
                        onValueChange = { query = it.take(256) },
                        label = "Поиск",
                        modifier = Modifier.testTag("release-v1-search"),
                    )
                    loaded.catalogWarning?.let {
                        DalveterNoticeCard(text = "Не удалось подтвердить обновление каталога. Показаны доступные данные.")
                    }
                    val selectedCategory = if (tab == ReleaseV1Tab.ANIMALS) {
                        selectedCategoryName?.let { name -> animalSpeciesCategories.firstOrNull { it.name == name } }
                    } else null
                    val hasAnyRegionalInScope = remember(allowed, tab, regionKey) {
                        if (regionKey == null) false
                        else allowed.any { entry ->
                            if (tab == ReleaseV1Tab.ANIMALS) {
                                regionalHuntingReferenceState(entry.article.id, regionKey) == RegionalHuntingReferenceState.HAS_NOTICE
                            } else {
                                regionalFishingSpeciesReferenceState(entry.article.id, regionKey) == RegionalFishingReferenceState.HAS_SPECIES_NOTICE
                            }
                        }
                    }
                    if (tab == ReleaseV1Tab.ANIMALS || hasAnyRegionalInScope) {
                        // At most eight filters: keep every chip composed in a bounded viewport.
                        // A result refresh must not retire an off-screen lazy item or change the toolbar.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("release-v1-filter-bar")
                                .horizontalScroll(filterScrollState),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (hasAnyRegionalInScope) {
                                FilterChip(
                                    selected = regionalFilterId != null && regionalFilterId == regionKey,
                                    onClick = { regionalFilterId = if (regionalFilterId == regionKey) null else regionKey },
                                    label = { Text("По региону") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .widthIn(min = 48.dp)
                                        .testTag("release-v1-regional-only-filter"),
                                )
                            }
                            if (tab == ReleaseV1Tab.ANIMALS) {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { selectedCategoryName = null },
                                    label = { Text("Все") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .widthIn(min = 48.dp)
                                        .testTag("release-v1-category-filter-ALL"),
                                )
                                animalSpeciesCategories.forEach { category ->
                                    FilterChip(
                                        selected = selectedCategory == category,
                                        onClick = {
                                            selectedCategoryName = if (selectedCategory == category) null else category.name
                                        },
                                        label = { Text(category.label) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .widthIn(min = 48.dp)
                                            .testTag("release-v1-category-filter-${category.name}"),
                                    )
                                }
                            }
                        }
                    }
                    val activeRegionalOnly = regionalFilterId != null && regionalFilterId == regionKey && hasAnyRegionalInScope
                    val requestKey = listOf(tab.name, regionKey, selectedCategory?.name, activeRegionalOnly, query)
                    // Changing region, category or query must not display an old result, even for one frame.
                    val rows = key(loaded, requestKey) {
                        produceState<List<KnowledgeEntry>?>(null) {
                            value = withContext(Dispatchers.Default) {
                                val job = currentCoroutineContext()
                                val filtered = releaseV1Species(loaded.entries, tab, query) { job.ensureActive() }
                                    .let { list ->
                                        if (selectedCategory != null) list.filter { job.ensureActive(); it.article.category == selectedCategory }
                                        else list
                                    }
                                val ordered = if (tab == ReleaseV1Tab.ANIMALS) {
                                    prioritizeRegionalHuntingReferences(filtered, regionKey) { job.ensureActive() }
                                } else {
                                    prioritizeRegionalFishingReferences(filtered, regionKey) { job.ensureActive() }
                                }
                                val finalRows = if (activeRegionalOnly && regionKey != null) {
                                    ordered.filter { entry ->
                                        job.ensureActive()
                                        if (tab == ReleaseV1Tab.ANIMALS) {
                                            regionalHuntingReferenceState(entry.article.id, regionKey) == RegionalHuntingReferenceState.HAS_NOTICE
                                        } else {
                                            regionalFishingSpeciesReferenceState(entry.article.id, regionKey) == RegionalFishingReferenceState.HAS_SPECIES_NOTICE
                                        }
                                    }
                                } else ordered
                                finalRows
                            }
                        }.value
                    }
                    // Reserve the same bounded result area for loading, empty and populated
                    // states; the search and filter controls retain their measured geometry.
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (rows == null) CircularProgressIndicator(Modifier.align(Alignment.TopCenter))
                        else if (rows.isEmpty()) DalveterNoticeCard(text = "Ничего не найдено.")
                        else if (
                            androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 360 &&
                            LocalDensity.current.fontScale <= 1.3f
                        ) {
                            Box(Modifier.fillMaxSize().testTag("v104-species-grid")) {
                                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
                                    state = gridState,
                                    modifier = Modifier.fillMaxSize().testTag("release-v1-species-list"),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                                ) {
                                    items(count = rows.size, key = { index -> rows[index].article.id }) { index ->
                                        val entryArticle = rows[index].article
                                        val hasNotice = if (regionKey != null) {
                                            remember(entryArticle.id, tab, regionKey) {
                                                if (tab == ReleaseV1Tab.ANIMALS) {
                                                    regionalHuntingReferenceState(entryArticle.id, regionKey) == RegionalHuntingReferenceState.HAS_NOTICE
                                                } else {
                                                    regionalFishingSpeciesReferenceState(entryArticle.id, regionKey) == RegionalFishingReferenceState.HAS_SPECIES_NOTICE
                                                }
                                            }
                                        } else false
                                        ReleaseV104SpeciesPhotoCard(entryArticle, hasNotice) { articleId = entryArticle.id }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                Modifier.fillMaxSize().testTag("release-v1-species-list"),
                                state = listState,
                                contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(rows, key = { it.article.id }) { entry ->
                                    val a = entry.article
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 76.dp)
                                            .clickable(role = Role.Button, onClick = { articleId = a.id })
                                            .testTag("release-v1-species-" + a.id),
                                        color = surfaces.cardElevated,
                                        shape = RoundedCornerShape(DalveterRadius.card),
                                        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                                        shadowElevation = surfaces.cardShadow,
                                    ) {
                                        Row(
                                            Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            a.imageAssetPath?.takeIf { it.isNotBlank() }?.let {
                                                KnowledgeAssetImage(a.id, it, Modifier.size(width = 64.dp, height = 48.dp), contentScale = ContentScale.Crop)
                                            }
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(a.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.ink)
                                                Text(a.category.label, style = MaterialTheme.typography.bodySmall, color = tokens.mutedInk)
                                                if (regionKey != null) {
                                                    val hasRegionalNotice = remember(a.id, tab, regionKey) {
                                                        if (tab == ReleaseV1Tab.ANIMALS) {
                                                            regionalHuntingReferenceState(a.id, regionKey) == RegionalHuntingReferenceState.HAS_NOTICE
                                                        } else {
                                                            regionalFishingSpeciesReferenceState(a.id, regionKey) == RegionalFishingReferenceState.HAS_SPECIES_NOTICE
                                                        }
                                                    }
                                                    if (hasRegionalNotice) {
                                                        Text(
                                                            text = "Региональная справка",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = tokens.accentText,
                                                        )
                                                    }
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
    }
}
