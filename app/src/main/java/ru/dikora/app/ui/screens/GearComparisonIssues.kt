package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearKitIssue
import ru.dikora.app.data.gear.GearKitIssueCause

private const val GEAR_ISSUES_PER_PAGE = 8

/** The slot identifies a single entry even when two labels match or inventory cannot be read. */
@Composable
internal fun GearComparisonIssues(label: String, kit: GearKit, issues: List<GearKitIssue>, onOpenKit: (GearKit) -> Unit) {
    if (issues.isEmpty()) return
    var requestedPage by rememberSaveable(kit.id, issues.size) { mutableIntStateOf(0) }
    val pageCount = (issues.lastIndex / GEAR_ISSUES_PER_PAGE) + 1
    val page = requestedPage.coerceIn(0, pageCount - 1)
    val first = page * GEAR_ISSUES_PER_PAGE
    val until = first + minOf(GEAR_ISSUES_PER_PAGE, issues.size - first)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$label: что проверить", modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        Text("Позиций с замечаниями: ${issues.size}", style = MaterialTheme.typography.bodySmall)
        for (index in first until until) {
            val issue = issues[index]
            val name = issue.name ?: if (GearKitIssueCause.UNCONFIRMED in issue.causes) "Недоступная запись" else "Без названия"
            Text("№${issue.position} · $name: ${issue.causes.joinToString("; ") { it.label }}",
                style = MaterialTheme.typography.bodyMedium)
        }
        if (pageCount > 1) {
            Text("Страница ${page + 1} из $pageCount", modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { requestedPage = page - 1 }, enabled = page > 0,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = "$label: предыдущая страница замечаний" }) {
                Text("Предыдущая страница")
            }
            TextButton(onClick = { requestedPage = page + 1 }, enabled = page + 1 < pageCount,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = "$label: следующая страница замечаний" }) {
                Text("Следующая страница")
            }
        }
        Text("Состав можно изменить в редакторе. Остатки и состояние проверьте в инвентаре.",
            style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { onOpenKit(kit) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .semantics { contentDescription = "$label: открыть комплект «${kit.name}» в редакторе" }) {
            Text("Открыть редактор комплекта")
        }
    }
}
