package ru.dikora.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeFieldIntegrations
import ru.dikora.app.data.knowledge.KnowledgeJournalDraft
import ru.dikora.app.data.knowledge.KnowledgeRegion
import ru.dikora.app.ui.theme.DikoraTokens

/**
 * Stage 3 UI: Contextual Qwen AI prompt chips + one-tap Field Journal observation draft.
 */
@Composable
internal fun KnowledgeFieldActionsSection(
    article: KnowledgeArticle,
    userNote: String,
    region: KnowledgeRegion?,
    onOpenJournal: () -> Unit,
    onAskArticle: (() -> Unit)?,
    onPrefillJournalDraft: ((KnowledgeJournalDraft) -> Unit)? = null
) {
    val clipboard = LocalClipboardManager.current
    val prompts = remember(article.id, article.category) {
        KnowledgeFieldIntegrations.contextualAiPrompts(article)
    }
    var statusBanner by remember(article.id) { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "ПОЛЕВЫЕ ДЕЙСТВИЯ И QWEN AI",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                prompts.forEach { item ->
                    AssistChip(
                        onClick = {
                            clipboard.setText(AnnotatedString(item.promptText))
                            statusBanner = "Вопрос «${item.chipLabel}» скопирован для Qwen AI."
                            onAskArticle?.invoke()
                        },
                        label = { Text(item.chipLabel) },
                        modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)
                    )
                }
            }
            FilledTonalButton(
                onClick = {
                    val draft = KnowledgeFieldIntegrations.buildJournalObservationDraft(
                        article = article,
                        region = region,
                        noteSnippet = userNote
                    )
                    clipboard.setText(AnnotatedString("${draft.title}\n\n${draft.body}"))
                    onPrefillJournalDraft?.invoke(draft)
                    statusBanner = "Черновик наблюдения скопирован — открываем Дневник."
                    onOpenJournal()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = DikoraTokens.controlRadius
            ) {
                Text("Записать встречу в Дневник")
            }
            statusBanner?.let { msg ->
                Text(
                    msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
