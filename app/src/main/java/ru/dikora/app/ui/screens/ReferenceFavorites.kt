package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.knowledge.KnowledgeRepository

/** Reading the public catalog never opens personal storage. Keep notes out of UI state. */
@Composable
internal fun ReferenceFavoriteAction(repository: KnowledgeRepository, id: String) = key(repository, id) {
    var favorite by remember(repository, id) { mutableStateOf<Boolean?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val expected = favorite
    OutlinedButton(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("u002-favorite-action"),
        enabled = !busy,
        onClick = {
            if (!busy) {
                busy = true
                scope.launch {
                    favorite = withContext(Dispatchers.IO) {
                        val record = if (expected == null) repository.loadPersonalRecord(id)
                            else repository.setFavorite(id, !expected, expectedFavorite = expected)
                        record.getOrNull()?.isFavorite
                    }
                    failed = favorite == null
                    busy = false
                }
            }
        },
    ) {
        Text(when {
            busy -> "Проверка…"
            expected == null -> "Проверить в избранном"
            expected -> "Удалить из избранного"
            else -> "Добавить в избранное"
        })
    }
    if (failed) ReferenceNotice("Не удалось подтвердить состояние избранного. Повторите проверку.")
}
