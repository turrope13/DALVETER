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
        val prefix = mapId.takeIf(String::isNotBlank)?.let { "viewport.$it." } ?: return null
        val center = decodeCenter(prefix, values) ?: return null
        val zoom = values[prefix + "zoom"] as? Int ?: return null
        val rotation = decodeRotation(prefix, values) ?: return null
        return MapViewport(center, zoom, rotation).takeIf(::valid)
    }

    private fun decodeCenter(prefix: String, values: Map<String, *>): PlaceCoordinates? {
        val latitude = (values[prefix + "lat"] as? String)?.toDoubleOrNull()
        val longitude = (values[prefix + "lon"] as? String)?.toDoubleOrNull()
        return if (latitude != null && longitude != null) PlaceCoordinates(latitude, longitude) else null
    }

    private fun decodeRotation(prefix: String, values: Map<String, *>): Float? {
        val key = prefix + "rotation"
        return if (values.containsKey(key)) values[key] as? Float else 0f
    }

    private fun valid(viewport: MapViewport): Boolean =
        CoordinateValidator.isValid(viewport.center.latitude, viewport.center.longitude) &&
            viewport.zoom in 0..MAX_ZOOM && viewport.rotationDegrees.isFinite()
}
