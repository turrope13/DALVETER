package ru.dikora.app.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key

private const val READER_OFFSET_MAX_ENTRIES = 16
private const val READER_OFFSET_MAX_ID_LENGTH = 256

// ArrayList<String> keeps the screen's transient trail compatible with saved instance state.
internal fun saveKnowledgeReaderOffset(offsets: List<String>, articleId: String, pixels: Int): ArrayList<String> {
    if (articleId.isBlank() || articleId.length > READER_OFFSET_MAX_ID_LENGTH) return ArrayList(offsets)
    return ArrayList((offsets.filterNot { it.substringAfter(':') == articleId } +
        "${pixels.coerceAtLeast(0)}:$articleId").takeLast(READER_OFFSET_MAX_ENTRIES))
}

internal fun retainKnowledgeReaderOffsets(offsets: List<String>, owners: List<String>): ArrayList<String> {
    val accepted = owners.toHashSet()
    return ArrayList(offsets.filter { it.substringAfter(':') in accepted }.takeLast(READER_OFFSET_MAX_ENTRIES))
}

@Composable
internal fun rememberKnowledgeReaderTrailScroll(articleId: String?, offsets: List<String>): ScrollState =
    key(articleId) {
        val startingOffset = offsets.lastOrNull { it.substringAfter(':') == articleId }
            ?.substringBefore(':')?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        rememberScrollState(startingOffset)
    }
