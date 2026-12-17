package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.knowledge.*

@Composable
internal fun KnowledgeReadingQueueDialog(entries: List<KnowledgeEntry>, region: KnowledgeRegion?,
    personalUnavailable: Boolean, onDismiss: () -> Unit, onOpen: (KnowledgeEntry) -> Unit) {
    var regionalOnly by rememberSaveable(region) { mutableStateOf(region != null) }
    var revisit by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var index by rememberSaveable(region, regionalOnly, revisit, query) { mutableIntStateOf(0) }
    val pageSize = 12
    val queue = remember(entries, region, regionalOnly, query, index, personalUnavailable) {
        knowledgeReadingQueue(if (personalUnavailable) emptyList() else entries,
            if (regionalOnly) region else null, pageSize, index, query)
    }
    val rows = if (revisit) queue.revisit else queue.unopened
    val total = if (revisit) queue.revisitTotal else queue.unopenedTotal
    val last = (total - 1).coerceAtLeast(0) / pageSize
    val page = index.coerceIn(0, last)
    AlertDialog(onDismissRequest = onDismiss, title = { Text("К чтению") }, text = {
        if (personalUnavailable) Text("Личные данные недоступны.", color = MaterialTheme.colorScheme.error)
        else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = query, onValueChange = { query = it.take(128) },
                label = { Text("Название или научное имя") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            if (region != null) FilterChip(regionalOnly, onClick = { regionalOnly = !regionalOnly }, label = { Text(region.label) })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(!revisit, onClick = { revisit = false }, modifier = Modifier.weight(1f),
                    label = { Text("Новые · ${queue.unopenedTotal}") })
                FilterChip(revisit, onClick = { revisit = true }, modifier = Modifier.weight(1f),
                    label = { Text("Открывали · ${queue.revisitTotal}") })
            }
            key(revisit, regionalOnly, query, page) {
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 360.dp)) {
                    if (rows.isEmpty()) item {
                        val notice = queue.emptyNotice(revisit, regionalOnly, query.isNotBlank())
                        Column {
                            Text(notice.message,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.bodyMedium)
                            notice.switchToRevisit?.let { target ->
                                TextButton(onClick = { revisit = target }) {
                                    Text(if (target) "Показать открывавшиеся материалы" else "Показать новые материалы")
                                }
                            }
                        }
                    }
                    items(rows, key = { it.article.id }) { entry ->
                        TextButton(onClick = { onOpen(entry) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(entry.article.title, style = MaterialTheme.typography.titleSmall)
                                Text(entry.article.sourceStatus.label, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        HorizontalDivider()
                    }
                    item {
                        Text("Здесь собраны избранные и сохранённые статьи с локальным текстом. Просмотр не означает изучение.", style = MaterialTheme.typography.bodySmall)
                        if (queue.excludedCount > 0) Text("Недоступны, неоднозначны или устарели: ${queue.excludedCount}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (last > 0) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                TextButton(enabled = page > 0, onClick = { index = page - 1 }) { Text("Назад") }
                Text("${page + 1} / ${last + 1}", style = MaterialTheme.typography.bodySmall)
                TextButton(enabled = page < last, onClick = { index = page + 1 }) { Text("Далее") }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } })
}
