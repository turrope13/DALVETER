package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates

internal data class OfflineInitialCamera(
    val center: PlaceCoordinates,
    val zoom: Int?,
    val rotationDegrees: Float,
)

/** Choose one complete camera source; rejected coordinates contribute no zoom or rotation. */
internal fun offlineInitialCamera(
    bounds: OfflineMapCoverage,
    command: MapViewport?,
    initial: PlaceCoordinates?,
    saved: MapViewport?,
    metadataStart: PlaceCoordinates?,
    metadataZoom: Int?,
): OfflineInitialCamera? {
    if (!bounds.valid) return null
    fun covered(point: PlaceCoordinates) = bounds.contains(point.latitude, point.longitude)
    fun camera(point: PlaceCoordinates, zoom: Int?, rotation: Float = 0f) =
        OfflineInitialCamera(bounds.rendererCoordinates(point), zoom, rotation)
    command?.takeIf { covered(it.center) && it.rotationDegrees.isFinite() }
        ?.let { return camera(it.center, it.zoom, it.rotationDegrees) }
    initial?.takeIf(::covered)?.let { return camera(it, 14) }
    saved?.takeIf { covered(it.center) && it.rotationDegrees.isFinite() }
        ?.let { return camera(it.center, it.zoom, it.rotationDegrees) }
    val center = metadataStart?.takeIf(::covered) ?: PlaceCoordinates(
        (bounds.minLatitude + bounds.maxLatitude) / 2.0,
        (bounds.minLongitude + bounds.maxLongitude) / 2.0,
    )
    return camera(center, metadataZoom)
}
