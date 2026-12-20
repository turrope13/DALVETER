package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates

/** Offline IDs retain their existing preference keys; online camera has a separate namespace. */
internal fun mapViewportStorageKey(offlineCapable: Boolean, activeOfflineId: String?): String? =
    if (offlineCapable) activeOfflineId?.takeIf { it.isNotBlank() } else "online-osm-v1"

internal fun onlineMapViewport(viewport: MapViewport): MapViewport =
    viewport.copy(zoom = viewport.zoom.coerceIn(0, 19), rotationDegrees = 0f)

/** A public starting view, not an inferred user position. Existing camera inputs take priority. */
internal fun initialOnlineMapViewport(
    commanded: MapViewport?,
    saved: MapViewport?,
    contextualCenter: PlaceCoordinates?,
): MapViewport = onlineMapViewport(
    commanded ?: saved ?: contextualCenter?.let { MapViewport(it, zoom = 14) }
        ?: MapViewport(PlaceCoordinates(70.0, 105.5), zoom = 1),
)
