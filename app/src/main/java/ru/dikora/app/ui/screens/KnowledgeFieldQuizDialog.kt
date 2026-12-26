package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.dikora.app.R
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.buildFieldQuizQuestions
import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.ui.theme.DikoraTokens

@Composable
internal fun KnowledgeFieldQuizDialog(
    entries: List<KnowledgeEntry>,
    onDismiss: () -> Unit,
    onOpenArticle: (KnowledgeEntry) -> Unit
) {
    var seed by remember { mutableIntStateOf((System.currentTimeMillis() % 10000).toInt()) }
    val questions = remember(entries, seed) { buildFieldQuizQuestions(entries, maxQuestions = 5, seed = seed) }
    val byId = remember(entries) { entries.associateBy { it.article.id } }
    var currentIndex by remember(seed) { mutableIntStateOf(0) }
    var selectedOption by remember(seed, currentIndex) { mutableStateOf<Int?>(null) }
    var score by remember(seed) { mutableIntStateOf(0) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(DikoraTokens.touchTarget)) {
                        DalveterAssetIcon(R.drawable.dv_action_back, contentDescription = "Назад", modifier = Modifier.size(24.dp))
                    }
                    Text(
                        "Полевая проверка знаний",
                        modifier = Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (questions.isEmpty()) {
                    Text("Недостаточно офлайн-карточек для запуска проверки.", style = MaterialTheme.typography.bodyMedium)
                    return@Column
                }

                if (currentIndex >= questions.size) {
                    Card(
                        Modifier.fillMaxWidth(),
                        shape = DikoraTokens.cardRadius,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Результат: $score из ${questions.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Тренировка помогает быстрее узнавать виды и признаки на маршруте в офлайне.", style = MaterialTheme.typography.bodyMedium)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { seed += 1 }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                    Text("Новый раунд")
                                }
                                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                    Text("Закрыть")
                                }
                            }
                        }
                    }
                    return@Column
                }

                val question = questions[currentIndex]
                LinearProgressIndicator(
                    progress = { (currentIndex + 1).toFloat() / questions.size.toFloat() },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Вопрос ${currentIndex + 1} из ${questions.size} · Верно: $score",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(
                        Modifier.fillMaxWidth(),
                        shape = DikoraTokens.cardRadius,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(question.prompt, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge)
                    }

                    question.options.forEachIndexed { idx, label ->
                        val answered = selectedOption != null
                        val isCorrect = idx == question.correctIndex
                        val isChosen = idx == selectedOption
                        val container = when {
                            !answered -> MaterialTheme.colorScheme.surface
                            isCorrect -> MaterialTheme.colorScheme.primaryContainer
                            isChosen -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        Card(
                            onClick = {
                                if (!answered) {
                                    selectedOption = idx
                                    if (isCorrect) score += 1
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = DikoraTokens.controlRadius,
                            colors = CardDefaults.cardColors(containerColor = container),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(label, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (selectedOption != null) {
                        val targetEntry = byId[question.article.id]
                        if (targetEntry != null) {
                            TextButton(onClick = { onDismiss(); onOpenArticle(targetEntry) }) {
                                Text("Открыть статью «${question.article.title}»")
                            }
                        }
                    }
                }

                if (selectedOption != null) {
                    Button(
                        onClick = { currentIndex += 1 },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = DikoraTokens.controlRadius
                    ) {
                        Text(if (currentIndex + 1 < questions.size) "Следующий вопрос" else "Показать итог")
                    }
                } else {
                    Spacer(Modifier.heightIn(min = 4.dp))
                }
            }
        }
    }
}
