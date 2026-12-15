package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import ru.dikora.app.data.core.previewSample
import java.io.File
import java.util.concurrent.CancellationException

/** Call only on IO workers with a file resolved by an app-owned store. */
internal fun decodeLocalPreview(file: File, edge: Int): Bitmap? {
    if (!file.isFile || file.length() <= 0L) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    val sample = previewSample(bounds.outWidth, bounds.outHeight, edge) ?: return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inScaled = false
        if (edge <= 384) inPreferredConfig = Bitmap.Config.RGB_565
    }
    val image = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
    if (image.width > edge || image.height > edge) {
        image.recycle()
        return null
    }
    return image
}

internal sealed interface LocalPreview {
    data object Loading : LocalPreview
    data object Unavailable : LocalPreview
    data class Ready(val bitmap: Bitmap) : LocalPreview
}

internal fun readLocalPreview(edge: Int, resolve: () -> File): LocalPreview = try {
    decodeLocalPreview(resolve(), edge)?.let { LocalPreview.Ready(it) } ?: LocalPreview.Unavailable
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    LocalPreview.Unavailable
}
