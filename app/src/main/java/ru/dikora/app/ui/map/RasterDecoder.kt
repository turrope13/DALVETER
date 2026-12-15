package ru.dikora.app.ui.map

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/** Opening probe and displayed tiles must have identical acceptance rules. */
internal fun decodeRasterTile(bytes: ByteArray): Bitmap {
    require(bytes.size in 1..1_048_576)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    require(bounds.outMimeType in setOf("image/png", "image/jpeg", "image/webp") &&
        bounds.outWidth == 256 && bounds.outHeight == 256) { "Неизвестный формат или размер плитки" }
    val image = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
        BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888; inScaled = false }))
    if (image.width != 256 || image.height != 256 || image.allocationByteCount !in 1..(256*256*4)) {
        image.recycle()
        throw IllegalArgumentException("Недопустимый размер памяти плитки")
    }
    return image
}
