package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.knowledge.HUNTING_NO_NOTICE
import ru.dikora.app.data.knowledge.HUNTING_REGION_SERVICES_URL
import ru.dikora.app.data.knowledge.HUNTING_REQUIREMENTS_URL
import ru.dikora.app.data.knowledge.HUNTING_RULES_CAUTION
import ru.dikora.app.data.knowledge.HUNTING_RULES_PORTAL
import ru.dikora.app.data.knowledge.HuntingNoticePeriod
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.huntingRuleNotices
import ru.dikora.app.data.profile.HomeRegionCatalog
import java.time.LocalDate

/** Embedded in an animal article; no extra top-level destination or implicit geolocation. */
@Composable
fun ReleaseV1HuntingRules(article: KnowledgeArticle, profileRegionId: String? = null) {
    var selectedRegionId by rememberSaveable(article.id, profileRegionId) { mutableStateOf(HomeRegionCatalog.find(profileRegionId)?.id) }
    var selectingRegion by rememberSaveable(article.id) { mutableStateOf(false) }
    var query by rememberSaveable(article.id) { mutableStateOf("") }
    var linkProblem by remember(article.id) { mutableStateOf(false) }
    val selectedRegion = HomeRegionCatalog.find(selectedRegionId)
    val uriHandler = LocalUriHandler.current
    val knownRegions = remember(article.id) { huntingRuleNotices(article.id).map { it.region }.distinct() }
    val notices = remember(article.id, selectedRegionId) {
        selectedRegionId?.let { huntingRuleNotices(article.id, it) }.orEmpty()
    }
    fun open(url: String) {
        linkProblem = false
        try {
            uriHandler.openUri(url)
        } catch (_: IllegalArgumentException) {
            linkProblem = true
        } catch (_: android.content.ActivityNotFoundException) {
            linkProblem = true
        } catch (_: SecurityException) {
            linkProblem = true
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Сроки и правила охоты", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        OutlinedButton(
            onClick = { query = ""; selectingRegion = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) { Text(selectedRegion?.name ?: "Выбрать регион") }

        if (selectedRegion == null) {
            Text("Сначала выберите территорию. Даты не определяются по ареалу животного.")
            if (knownRegions.isNotEmpty()) {
                Text("Есть публикации: ${knownRegions.joinToString()}", style = MaterialTheme.typography.bodySmall)
            }
        } else if (notices.isEmpty()) {
            Text(HUNTING_NO_NOTICE, style = MaterialTheme.typography.bodyMedium)
        }

        notices.forEach { notice ->
            Text(notice.resourceName, style = MaterialTheme.typography.titleMedium)
            Text("${notice.startOn} — ${notice.endOn}", style = MaterialTheme.typography.bodyLarge)
            Text(
                when (notice.periodStatus(LocalDate.now())) {
                    HuntingNoticePeriod.PUBLISHED_WINDOW -> "Дата входит в опубликованный период; право на охоту не подтверждено."
                    HuntingNoticePeriod.NOT_YET -> "Опубликованный период ещё не начался."
                    HuntingNoticePeriod.HISTORICAL -> "Прошедший период; не используйте как календарь нового сезона."
                    HuntingNoticePeriod.UNVERIFIED_DATE -> if (notice.publishedOn.isBlank()) {
                        "Точный день публикации не указан; действующую редакцию нужно проверить."
                    } else {
                        "Не удалось оценить даты; проверьте официальную публикацию."
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(notice.scope, style = MaterialTheme.typography.bodySmall)
            if (notice.limitation.isNotBlank()) Text(notice.limitation, style = MaterialTheme.typography.bodySmall)
            Text("${notice.authority}\nПубликация: ${notice.publishedOn.ifBlank { "дата не указана" }}. Проверено наличие публикации: ${notice.checkedOn}.",
                style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { open(notice.sourceUrl) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Открыть официальное уведомление") }
        }
        Text(HUNTING_RULES_CAUTION, style = MaterialTheme.typography.bodySmall)

        Text("Что проверить", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text("Охотничий билет; разрешение на добычу именно в выбранных угодьях; дополнительные документы и местные условия; квоты, ограничения и особые охраняемые территории.")
        if (selectedRegionId == "RU-MOS") {
            TextButton(onClick = { open(HUNTING_REQUIREMENTS_URL) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Охотничий билет: разъяснение региона") }
            TextButton(onClick = { open(HUNTING_REGION_SERVICES_URL) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Государственные услуги региона") }
        }
        TextButton(onClick = { open(HUNTING_RULES_PORTAL) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Официальный портал правовой информации") }
        if (linkProblem) Text("Не удалось открыть источник. Проверьте браузер и соединение.", style = MaterialTheme.typography.bodySmall)
    }

    if (selectingRegion) {
        val options = remember(query) { HomeRegionCatalog.search(query) }
        AlertDialog(
            onDismissRequest = { selectingRegion = false },
            title = { Text("Выбрать регион") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it.take(100) },
                        label = { Text("Поиск региона") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(options, key = { it.id }) { region ->
                            TextButton(
                                onClick = {
                                    selectedRegionId = region.id
                                    selectingRegion = false
                                    linkProblem = false
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text(region.name) }
                        }
                    }
                    if (options.isEmpty()) Text("Регион не найден")
                }
            },
            confirmButton = { TextButton(onClick = { selectingRegion = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Закрыть") } }
        )
    }
}
