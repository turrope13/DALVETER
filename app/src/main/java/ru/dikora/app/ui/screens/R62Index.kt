package ru.dikora.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.data.knowledge.KnowledgeCategory.*
import ru.dikora.app.ui.theme.*

private val groups = run {
    listOf(PLANTS, FUNGI, INSECTS, ARACHNIDS, SEASONAL, GEAR, GUIDES, TRACKS,
        MAMMALS, BIRDS, FISH, REPTILES, AMPHIBIANS)
}

// Suggest only a single adjacent transposition in a whole name, never a legal inference.
internal fun r62Near(query: String, title: String): Boolean {
    val a = normalizeKnowledgeSearchText(query)
    val b = normalizeKnowledgeSearchText(title)
    if (a.length < 5 || a.length != b.length) return false
    val i = a.indices.firstOrNull { a[it] != b[it] } ?: return false
    return i < a.lastIndex && a[i] == b[i + 1] && a[i + 1] == b[i] &&
        a.regionMatches(i + 2, b, i + 2, a.length - i - 2)
}

@Composable
internal fun R62Index(repository: KnowledgeRepository, close: () -> Unit) {
    val context = LocalContext.current.applicationContext
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var revision by remember { mutableIntStateOf(0) }
    fun back() {
        when {
            selected != null -> { selected = null; revision++ }
            category != null -> { category = null; query = "" }
            else -> close()
        }
    }
    BackHandler { back() }
    val control = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    val page = Modifier.fillMaxSize().padding(horizontal = 12.dp)
    val data by produceState<Result<List<KnowledgeEntry>>?>(null, revision) {
        value = withContext(Dispatchers.IO) {
            AssetKnowledgeCatalogProvider(context).load().mapCatching { catalog ->
                val reviewed = reviewedNatureEntries(catalog).associateBy { it.article.id }
                catalog.articles.filter { !it.isArchived && it.isOfflineAvailable && it.category in groups }.map {
                    reviewed[it.id] ?: KnowledgeEntry(it, KnowledgePersonalRecord(it.id))
                }
            }
        }
    }
    val all = data?.getOrNull()
    if (all == null || category == null) {
        LazyColumn(page.testTag("r62-groups"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { DalveterBackAction("К подборке", { back() }) }
            item { DalveterSectionHeader("Указатель") }
            item { Text("Названия и источники из встроенного каталога. Полнота и актуальность не подтверждены.") }
            if (data == null) item { Text("Загрузка…") }
            else if (all == null) item { Button({ revision++ }, control) { Text("Каталог недоступен. Повторить") } }
            else {
                item { Button({ category = "saved" }, control.testTag("r62-saved")) { Text("Избранное и заметки") } }
                items(groups) { group ->
                    OutlinedButton({ category = group.name }, control.testTag("r62-${group.name}")) {
                        Text("${group.label} · ${all.count { it.article.category == group }}")
                    }
                }
            }
        }
        return
    }
    val group = groups.find { it.name == category }
    val saved = group == null
    val records by produceState<Result<Set<String>>?>(null, saved, revision) {
        if (saved) value = withContext(Dispatchers.IO) {
            repository.loadPersonalRecords().map { rows ->
                rows.filter { it.isFavorite || it.note.isNotBlank() }.map { it.articleId }.toSet()
            }
        }
    }
    val scope = remember(all, group, records) {
        all.filter { if (saved) it.article.id in records?.getOrNull().orEmpty() else it.article.category == group }
    }
    val article = scope.find { it.article.id == selected }?.article
    if (article != null) {
        val reviewed = article.id in reviewedNatureIds
        val safe = if (reviewed) article else article.copy(summary = "", body = "", regionalNotes = "", seasonalNotes = "")
        Box(page) {
            ReleaseV1SpeciesDetail(safe, { back() }, {
                R62Personal(repository, article.id)
            }, photoFirst = safe.imageAssetPath != null,
                introNotice = if (article.category in listOf(KnowledgeCategory.FUNGI, KnowledgeCategory.PLANTS))
                    NATURE_OBSERVATION_NOTICE else "Справочные сведения. Не подтверждают разрешение или безопасность.")
        }
        return
    }
    Column(page, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DalveterBackAction("К разделам", { back() })
        DalveterSearchBar(query, { query = it.take(128) }, "Поиск", Modifier.testTag("r62-search"))
        val term = query
        val result = key(term, scope) {
            produceState<Pair<Boolean, List<KnowledgeEntry>>?>(null) {
                value = withContext(Dispatchers.Default) {
                    val job = currentCoroutineContext()
                    val exact = searchKnowledge(scope, term) { job.ensureActive() }
                    if (exact.isNotEmpty() || term.isBlank()) false to exact
                    else true to scope.filter { r62Near(term, it.article.title) }
                }
            }.value
        }
        LazyColumn(Modifier.weight(1f).testTag("r62-results"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item { DalveterSectionHeader(group?.label ?: "Избранное и заметки") }
            when {
                saved && records?.isFailure == true -> item { Text("Личные данные недоступны. Записи не изменены.") }
                result == null || saved && records == null -> item { Text("Поиск…") }
                result.second.isEmpty() -> item { Text("Ничего не найдено") }
                else -> {
                    if (result.first) item { Text("Возможно, вы имели в виду") }
                    items(result.second, key = { it.article.id }) { row ->
                        OutlinedButton({ selected = row.article.id }, control.testTag("r62-item-${row.article.id}")) {
                            Text(row.article.title)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun R62Personal(repository: KnowledgeRepository, id: String) {
    var record by remember(id) { mutableStateOf<KnowledgePersonalRecord?>(null) }
    var note by rememberSaveable(id) { mutableStateOf<String?>(null) }
    var message by remember(id) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(id) {
        withContext(Dispatchers.IO) { repository.loadPersonalRecord(id) }
            .onSuccess { record = it }.onFailure { message = "Не удалось прочитать личные данные" }
    }
    record?.let { old ->
        fun write(favorite: Boolean) {
            if (busy) return
            busy = true
            val draft = note.orEmpty()
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    if (favorite) repository.setFavorite(id, !old.isFavorite, old.isFavorite)
                    else repository.saveNote(id, draft, old.note)
                }
                result.onSuccess { record = it; if (!favorite) note = null; message = "Сохранено" }
                    .onFailure { message = "Сохранение не подтверждено. Откройте запись заново." }
                busy = false
            }
        }
        val control = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        OutlinedButton({ write(true) }, control.testTag("r62-star"), enabled = !busy) {
            Text(if (old.isFavorite) "Убрать из избранного" else "В избранное")
        }
        OutlinedTextField(note ?: old.note, { note = it; message = "" }, control.testTag("r62-note"),
            enabled = !busy, label = { Text("Личная заметка") }, maxLines = 5)
        Button({ write(false) }, control.testTag("r62-save"), enabled = !busy && note != null) { Text("Сохранить заметку") }
    }
    if (message.isNotBlank()) Text(message)
}
