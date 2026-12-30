package ru.dikora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.theme.DalveterBackAction

internal val natureCategories = setOf(
    KnowledgeCategory.PLANTS, KnowledgeCategory.FUNGI, KnowledgeCategory.SEASONAL,
)

@Composable
internal fun ReleaseV109NatureLibrary(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val provider = remember(context) { AssetKnowledgeCatalogProvider(context) }
    var categoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var articleId by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    val category = natureCategories.singleOrNull { it.name == categoryName }
    val categoriesScroll = rememberScrollState()
    fun back() {
        when {
            articleId != null -> articleId = null
            category != null -> {
                categoryName = null
                query = ""
            }
            else -> onBack()
        }
    }
    BackHandler { back() }
    val catalog by produceState<Result<List<KnowledgeEntry>>?>(null, provider, retry) {
        value = null
        value = withContext(Dispatchers.IO) { provider.load().mapCatching(::reviewedNatureEntries) }
    }
    val page = Modifier.fillMaxSize().padding(horizontal = 12.dp)
    val control = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    val loaded = catalog?.getOrNull()
    if (loaded == null || category == null) {
        Column(page.verticalScroll(categoriesScroll), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DalveterBackAction("Справочник", { back() }, Modifier.testTag("nature-hub-back"))
            Text(ReleaseV102Reference.NATURE.label, style = MaterialTheme.typography.titleLarge)
            Text("Подборка с редакционной проверкой · 25 материалов. Остальная часть каталога уточняется.", style = MaterialTheme.typography.bodyMedium)
            when {
                catalog == null -> Text("Загрузка каталога…")
                loaded == null -> {
                    Text("Не удалось открыть офлайн-каталог.")
                    Button({ retry++ }, control) { Text("Повторить") }
                }

                else -> natureCategories.forEach { item ->
                    OutlinedButton({ categoryName = item.name }, control.testTag("nature-${item.name}")) {
                        Text(if (item == KnowledgeCategory.SEASONAL) "Сезонные наблюдения" else item.label)
                    }
                }
            }
        }
        return
    }

    val allowed = remember(loaded, category) {
        knowledgeBrowseScope(loaded, setOf(category), availableOfflineOnly = true)
    }
    val list = rememberLazyListState()
    val article = allowed.singleOrNull { it.article.id == articleId }?.article
    if (articleId != null && article == null) LaunchedEffect(articleId) { articleId = null }
    // A changed query gets its own state even before the old coroutine is cancelled.
    val term = query
    val matches = key(category, term, loaded) {
        produceState<List<KnowledgeEntry>?>(null) {
            value = withContext(Dispatchers.Default) {
                val job = currentCoroutineContext()
                searchKnowledge(allowed, term, category) { job.ensureActive() }
            }
        }.value
    }
    if (article != null) {
        Box(page) {
            ReleaseV1SpeciesDetail(article, { back() }, rulesContent = {
                Text(if (article.category == KnowledgeCategory.SEASONAL) "Наблюдения зависят от местности и погоды. Это не календарь разрешений." else "Описания предназначены для наблюдения за природой.")
            }, photoFirst = article.category != KnowledgeCategory.SEASONAL, introNotice = if (article.category == KnowledgeCategory.SEASONAL) null else NATURE_OBSERVATION_NOTICE)
        }
        return
    }
    Column(page, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DalveterBackAction("К разделам", { back() }, Modifier.testTag("nature-back"))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(512) },
            label = { Text("Поиск") },
            singleLine = true,
            modifier = control.testTag("nature-search"),
        )
        if (matches == null) {
            Text("Поиск…")
            return@Column
        }
        LazyColumn(Modifier.weight(1f).testTag("nature-list"), state = list,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text(if (category == KnowledgeCategory.SEASONAL) "Сезонные наблюдения" else category.label, style = MaterialTheme.typography.titleMedium) }
            if (category != KnowledgeCategory.SEASONAL) item { Text("Только для наблюдений. Не определяйте съедобность по карточкам.", style = MaterialTheme.typography.bodySmall) }
            when {
                matches.isEmpty() -> item { Text("Ничего не найдено") }
                else -> items(matches, key = { it.article.id }) { entry ->
                    val id = entry.article.id
                    if (category == KnowledgeCategory.SEASONAL) {
                        OutlinedButton({ articleId = id }, control.testTag("nature-item-$id")) {
                            Text(entry.article.title)
                        }
                    } else {
                        ReferenceSpeciesRow(entry.article, "nature-item-$id") { articleId = id }
                    }
                }
            }
        }
    }
}
