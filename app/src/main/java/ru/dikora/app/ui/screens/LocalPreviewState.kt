package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** A different file or size must not inherit the previous item's pixels, even for one frame. */
@Composable
internal fun localPreviewState(identity: Any?, edge: Int, resolve: () -> File): LocalPreview {
    if (identity == null) return LocalPreview.Unavailable
    return key(identity, edge) {
        produceState<LocalPreview>(initialValue = LocalPreview.Loading) {
            value = withContext(Dispatchers.IO) { readLocalPreview(edge, resolve) }
        }.value
    }
}
