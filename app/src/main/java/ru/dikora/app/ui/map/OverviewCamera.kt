package ru.dikora.app.ui.map

import java.util.Locale
import kotlin.math.abs

internal const val OVERVIEW_MIN_SCALE = 1f
internal const val OVERVIEW_MAX_SCALE = 4f

/**
 * Local framing of the bundled overview image.
 * Scale 1 shows the whole picture. The image always covers the frame, so a pan cannot open a blank edge.
 * This is not a geographic zoom and not a navigation camera.
 */
internal data class OverviewCamera(
    val scale: Float,
    val focusX: Float,
    val focusY: Float,
) {
    fun isHome(): Boolean =
        scale <= OVERVIEW_MIN_SCALE + 0.01f &&
            abs(focusX - 0.5f) < 0.01f &&
            abs(focusY - 0.5f) < 0.01f

    companion object {
        val Home = OverviewCamera(OVERVIEW_MIN_SCALE, 0.5f, 0.5f)
    }
}

internal fun overviewCamera(scale: Float, focusX: Float, focusY: Float): OverviewCamera {
    val clamped = if (scale.isFinite()) scale.coerceIn(OVERVIEW_MIN_SCALE, OVERVIEW_MAX_SCALE) else OVERVIEW_MIN_SCALE
    val margin = 0.5f / clamped
    fun axis(value: Float): Float {
        if (!value.isFinite()) return 0.5f
        return value.coerceIn(margin, 1f - margin)
    }
    return OverviewCamera(clamped, axis(focusX), axis(focusY))
}

/** Image fraction under a point given as a fraction of the viewport. */
internal fun overviewImageFraction(camera: OverviewCamera, viewportX: Float, viewportY: Float): Pair<Float, Float> =
    (camera.focusX + (viewportX - 0.5f) / camera.scale) to
        (camera.focusY + (viewportY - 0.5f) / camera.scale)

/** Viewport fraction of an image point. Values outside 0..1 are outside the current frame. */
internal fun overviewViewportFraction(camera: OverviewCamera, imageX: Float, imageY: Float): Pair<Float, Float> =
    (0.5f + (imageX - camera.focusX) * camera.scale) to
        (0.5f + (imageY - camera.focusY) * camera.scale)

internal fun overviewZoomed(
    camera: OverviewCamera,
    factor: Float,
    anchorX: Float = 0.5f,
    anchorY: Float = 0.5f,
): OverviewCamera {
    if (!factor.isFinite() || factor <= 0f || !anchorX.isFinite() || !anchorY.isFinite()) return camera
    val nextScale = (camera.scale * factor).coerceIn(OVERVIEW_MIN_SCALE, OVERVIEW_MAX_SCALE)
    if (nextScale == camera.scale) return camera
    val anchor = anchorX.coerceIn(0f, 1f) to anchorY.coerceIn(0f, 1f)
    val (imageX, imageY) = overviewImageFraction(camera, anchor.first, anchor.second)
    return overviewCamera(
        nextScale,
        imageX - (anchor.first - 0.5f) / nextScale,
        imageY - (anchor.second - 0.5f) / nextScale,
    )
}

/** Pan by a fraction of the viewport. Positive X moves the picture to the right (the frame looks west). */
internal fun overviewPanned(camera: OverviewCamera, deltaViewportX: Float, deltaViewportY: Float): OverviewCamera {
    if (!deltaViewportX.isFinite() || !deltaViewportY.isFinite()) return camera
    return overviewCamera(
        camera.scale,
        camera.focusX - deltaViewportX / camera.scale,
        camera.focusY - deltaViewportY / camera.scale,
    )
}

internal fun overviewFrameLabel(scale: Float): String {
    val shown = if (!scale.isFinite()) OVERVIEW_MIN_SCALE else scale.coerceIn(OVERVIEW_MIN_SCALE, OVERVIEW_MAX_SCALE)
    val nearest = shown.toInt().toFloat()
    return if (abs(shown - nearest) < 0.05f) nearest.toInt().toString() else String.format(Locale.ROOT, "%.1f", shown)
}

/** Anchor is the previous centroid. Translate only after zoom so pan stays in display pixels. */
internal fun overviewGesture(
    camera: OverviewCamera, width: Int, height: Int, x: Float, y: Float, dx: Float, dy: Float, zoom: Float,
): OverviewCamera {
    if (width <= 0 || height <= 0 || !zoom.isFinite() || zoom <= 0f ||
        !x.isFinite() || !y.isFinite() || !dx.isFinite() || !dy.isFinite()) return camera
    val scale = (camera.scale * zoom).coerceIn(OVERVIEW_MIN_SCALE, OVERVIEW_MAX_SCALE)
    val (ax, ay) = overviewImageFraction(camera, x / width, y / height)
    return overviewCamera(scale, ax - ((x + dx) / width - 0.5f) / scale,
        ay - ((y + dy) / height - 0.5f) / scale)
}
