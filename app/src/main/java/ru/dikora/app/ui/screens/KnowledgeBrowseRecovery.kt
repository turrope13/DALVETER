package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics

@Composable
internal fun KnowledgeBrowseRecovery(
    personalUnavailable: Boolean,
    busy: Boolean,
    onRetry: () -> Unit,
    onBrowseCatalogue: () -> Unit,
    onClearQuery: (() -> Unit)?,
) {
    Column(Modifier.fillMaxWidth()) {
        if (personalUnavailable) {
            Text(
                if (busy) "Читаем личный список…" else "Личный список не удалось прочитать",
                modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleMedium,
            )
            Text("Поиск и фильтры каталога сохранятся. Можно продолжить без личного списка.")
            TextButton(onClick = onRetry, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Повторить чтение")
            }
            TextButton(onClick = onBrowseCatalogue, modifier = Modifier.fillMaxWidth()) {
                Text("Искать без личного списка")
            }
        } else if (onClearQuery != null) {
            TextButton(onClick = onClearQuery, modifier = Modifier.fillMaxWidth()) { Text("Очистить только запрос") }
        }
    }
}
