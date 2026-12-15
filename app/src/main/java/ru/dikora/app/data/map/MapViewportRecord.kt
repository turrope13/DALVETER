package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCoordinates

/** Pure codec for the existing per-map preference keys. No schema migration. */
internal object MapViewportRecord {
    private const val MAX_ZOOM = 22

    fun encode(mapId: String, viewport: MapViewport): Map<String, Any>? {
        if (mapId.isBlank() || !valid(viewport)) return null
        val prefix = "viewport.$mapId."
        return mapOf(
            prefix + "lat" to viewport.center.latitude.toString(),
            prefix + "lon" to viewport.center.longitude.toString(),
            prefix + "zoom" to viewport.zoom,
            prefix + "rotation" to viewport.rotationDegrees
        )
    }

    fun decode(mapId: String, values: Map<String, *>): MapViewport? {
        if (mapId.isBlank()) return null
        val prefix = "viewport.$mapId."
        val latitude = (values[prefix + "lat"] as? String)?.toDoubleOrNull() ?: return null
        val longitude = (values[prefix + "lon"] as? String)?.toDoubleOrNull() ?: return null
        val zoom = values[prefix + "zoom"] as? Int ?: return null
        val rotationKey = prefix + "rotation"
        val rotation = if (values.containsKey(rotationKey)) values[rotationKey] as? Float ?: return null else 0f
        return MapViewport(PlaceCoordinates(latitude, longitude), zoom, rotation).takeIf(::valid)
    }

    private fun valid(viewport: MapViewport): Boolean =
        CoordinateValidator.isValid(viewport.center.latitude, viewport.center.longitude) &&
            viewport.zoom in 0..MAX_ZOOM && viewport.rotationDegrees.isFinite()
}
