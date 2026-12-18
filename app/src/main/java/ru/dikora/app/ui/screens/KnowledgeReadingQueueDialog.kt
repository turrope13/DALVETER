package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.knowledge.*

@Composable
internal fun KnowledgeReadingQueueDialog(entries: List<KnowledgeEntry>, region: KnowledgeRegion?,
    personalUnavailable: Boolean, session: KnowledgeQueueSession, opening: Boolean, reloading: Boolean,
    onChange: (KnowledgeQueueSession) -> Unit, onDismiss: () -> Unit,
    onRetryRead: () -> Unit, onOpen: (KnowledgeEntry) -> Unit) {
    val regionalOnly = session.regionalOnly && region != null
    val revisit = session.revisit
    val query = session.query
    val index = session.page
    val pageSize = 12
    val queue = remember(entries, region, regionalOnly, query, index, personalUnavailable) {
        knowledgeReadingQueue(if (personalUnavailable) emptyList() else entries,
            if (regionalOnly) region else null, pageSize, index, query)
    }
    val rows = if (revisit) queue.revisit else queue.unopened
    val total = if (revisit) queue.revisitTotal else queue.unopenedTotal
    val last = (total - 1).coerceAtLeast(0) / pageSize
    val page = index.coerceIn(0, last)
    AlertDialog(onDismissRequest = { if (!opening) onDismiss() }, title = { Text("К чтению") }, text = {
        if (personalUnavailable) KnowledgeQueueFeedback(
            if (reloading) "Повторяем чтение локальных данных…" else "Личные данные недоступны. Запрос и фильтры сохранены.",
            enabled = !opening && !reloading, onRetry = onRetryRead, isError = !reloading)
        else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (opening) KnowledgeQueueFeedback("Открываем материал…", enabled = false)
            else if (session.articleFailure) KnowledgeQueueFeedback(
                "Не удалось открыть выбранный материал. Запрос и фильтры сохранены.",
                enabled = true, isError = true)
            OutlinedTextField(value = query, onValueChange = { onChange(session.editQuery(it)) }, enabled = !opening,
                label = { Text("Название или научное имя") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            if (region != null) FilterChip(regionalOnly, onClick = { onChange(session.chooseRegionalOnly(!regionalOnly)) }, enabled = !opening, label = { Text(region.label) })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(!revisit, onClick = { onChange(session.chooseRevisit(false)) }, enabled = !opening, modifier = Modifier.weight(1f),
                    label = { Text("Новые · ${queue.unopenedTotal}") })
                FilterChip(revisit, onClick = { onChange(session.chooseRevisit(true)) }, enabled = !opening, modifier = Modifier.weight(1f),
                    label = { Text("Открывали · ${queue.revisitTotal}") })
            }
            key(revisit, regionalOnly, query, page) {
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 360.dp)) {
                    if (rows.isEmpty()) item {
                        val notice = queue.emptyNotice(revisit, regionalOnly, query.isNotBlank())
                        Column {
                            KnowledgeQueueFeedback(notice.message, enabled = !opening,
                                onClearQuery = if (query.isNotBlank()) { { onChange(session.editQuery("")) } } else null,
                                onUseAllRegions = if (regionalOnly) { { onChange(session.chooseRegionalOnly(false)) } } else null)
                            notice.switchToRevisit?.let { target ->
                                TextButton(onClick = { onChange(session.chooseRevisit(target)) }, enabled = !opening) {
                                    Text(if (target) "Показать открывавшиеся материалы" else "Показать новые материалы")
                                }
                            }
                        }
                    }
                    items(rows, key = { it.article.id }) { entry ->
                        TextButton(onClick = { onOpen(entry) }, enabled = !opening, modifier = Modifier.fillMaxWidth()) {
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
                TextButton(enabled = page > 0 && !opening, onClick = { onChange(session.changePage(page - 1)) }) { Text("Назад") }
                Text("${page + 1} / ${last + 1}", style = MaterialTheme.typography.bodySmall)
                TextButton(enabled = page < last && !opening, onClick = { onChange(session.changePage(page + 1)) }) { Text("Далее") }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss, enabled = !opening) { Text("Закрыть") } })
}
