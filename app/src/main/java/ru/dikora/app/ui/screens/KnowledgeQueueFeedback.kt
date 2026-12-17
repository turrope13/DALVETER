package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.knowledge.KnowledgeQueueSession
import ru.dikora.app.data.knowledge.restoreKnowledgeQueueSession

private val queueSaver = listSaver<KnowledgeQueueSession, String>(
    save = { it.toSavedFields() }, restore = ::restoreKnowledgeQueueSession
)

@Composable
internal fun rememberKnowledgeQueueSession(): MutableState<KnowledgeQueueSession> =
    key("reading-queue-session-1") { rememberSaveable(stateSaver = queueSaver) { mutableStateOf(KnowledgeQueueSession()) } }

/** Actions stay distinct, full width, and usable with 200% font settings. */
@Composable
internal fun KnowledgeQueueFeedback(
    message: String,
    enabled: Boolean,
    onClearQuery: (() -> Unit)? = null,
    onUseAllRegions: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    isError: Boolean = false
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(message, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium)
        onClearQuery?.let {
            TextButton(onClick = it, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Очистить запрос")
            }
        }
        onUseAllRegions?.let {
            TextButton(onClick = it, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Показать все регионы")
            }
        }
        onRetry?.let {
            TextButton(onClick = it, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Повторить чтение")
            }
        }
    }
}
