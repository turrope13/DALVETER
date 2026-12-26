package ru.dikora.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.dikora.app.R
import ru.dikora.app.data.knowledge.DichotomousDomain
import ru.dikora.app.data.knowledge.KnowledgeDichotomousKey
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.KnowledgeRegion
import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.ui.theme.DikoraTokens

/**
 * Stage 4 UI: Interactive step-by-step field Dichotomous Key Wizard.
 */
@Composable
internal fun KnowledgeDichotomousWizardDialog(
    entries: List<KnowledgeEntry>,
    region: KnowledgeRegion?,
    initialDomain: DichotomousDomain = DichotomousDomain.FUNGI,
    onDismiss: () -> Unit,
    onOpenArticle: (KnowledgeEntry) -> Unit
) {
    var domainName by rememberSaveable { mutableStateOf(initialDomain.name) }
    val domain = remember(domainName) {
        DichotomousDomain.entries.firstOrNull { it.name == domainName } ?: DichotomousDomain.FUNGI
    }
    val steps = remember(domain) { KnowledgeDichotomousKey.stepsFor(domain) }
    var stepIndex by rememberSaveable(domainName) { mutableIntStateOf(0) }
    var selectedIds by rememberSaveable(domainName) { mutableStateOf(emptyList<String>()) }

    val candidates = remember(entries, domain, selectedIds, region) {
        KnowledgeDichotomousKey.evaluate(entries, domain, selectedIds, region)
    }
    val currentStep = steps.getOrNull(stepIndex)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(DikoraTokens.touchTarget)) {
                        DalveterAssetIcon(R.drawable.dv_action_back, contentDescription = "Назад", modifier = Modifier.size(24.dp))
                    }
                    Text(
                        "Пошаговый ключ",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = { stepIndex = 0; selectedIds = emptyList() }) {
                        Text("Сначала")
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DichotomousDomain.entries.forEach { d ->
                                FilterChip(
                                    selected = d == domain,
                                    onClick = {
                                        domainName = d.name
                                        stepIndex = 0
                                        selectedIds = emptyList()
                                    },
                                    label = { Text(d.label) },
                                    modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)
                                )
                            }
                        }
                    }

                    domain.safetyWarning?.let { warning ->
                        item {
                            Surface(
                                shape = DikoraTokens.cardRadius,
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    warning,
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    item {
                        val progress = ((selectedIds.size.toFloat()) / steps.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Выбрано признаков: ${selectedIds.size} из ${steps.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (currentStep != null) {
                        item {
                            Text(
                                "Шаг ${stepIndex + 1} из ${steps.size}: ${currentStep.question}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(currentStep.options, key = { it.id }) { option ->
                            val isSelected = option.id in selectedIds
                            Card(
                                onClick = {
                                    val stepOptionIds = currentStep.options.map { it.id }.toSet()
                                    val updated = selectedIds.filterNot { it in stepOptionIds } + option.id
                                    selectedIds = updated
                                    if (stepIndex < steps.lastIndex) stepIndex++
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = DikoraTokens.cardRadius,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(option.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(option.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (stepIndex > 0) {
                            item {
                                OutlinedButton(
                                    onClick = { stepIndex = (stepIndex - 1).coerceAtLeast(0) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Предыдущий шаг") }
                            }
                        }
                    }

                    if (candidates.isNotEmpty()) {
                        item {
                            Text(
                                "Подходящие виды (${candidates.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(candidates, key = { it.entry.article.id }) { candidate ->
                            Card(
                                onClick = {
                                    onDismiss()
                                    onOpenArticle(candidate.entry)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = DikoraTokens.cardRadius
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(
                                            candidate.entry.article.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            "${candidate.confidencePercent}% · ${candidate.matchedSteps}/${candidate.totalSteps}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    candidate.entry.article.scientificName?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        candidate.entry.article.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
