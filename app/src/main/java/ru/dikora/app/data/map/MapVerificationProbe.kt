package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates

internal data class MapProbe(val point: PlaceCoordinates, val zoom: Int)

/** A single header-guided tile read. It says nothing about visible rendering or full coverage. */
internal fun mapVerificationProbe(
    bounds: OfflineMapCoverage,
    preferred: PlaceCoordinates?,
    preferredZoom: Int?,
    minZoom: Int,
    maxZoom: Int,
): MapProbe? {
    if (!bounds.valid) return null
    val low = maxOf(0, minZoom)
    val high = minOf(22, maxZoom)
    if (low > high) return null
    val center = preferred?.takeIf { bounds.contains(it.latitude, it.longitude) } ?: PlaceCoordinates(
        (bounds.minLatitude + bounds.maxLatitude) / 2.0,
        (bounds.minLongitude + bounds.maxLongitude) / 2.0,
    )
    return MapProbe(bounds.rendererCoordinates(center), (preferredZoom ?: (low + high) / 2).coerceIn(low, high))
}
