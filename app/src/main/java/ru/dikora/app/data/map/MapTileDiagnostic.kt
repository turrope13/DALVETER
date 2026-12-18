package ru.dikora.app.data.map

import org.mapsforge.map.datastore.MapReadResult

/** A non-null empty result is normal. Require data, never treating this probe as a pixel check. */
internal fun mapTileDiagnosticState(tile: MapReadResult?): OfflineMapState =
    if (tile != null && (tile.ways.isNotEmpty() || tile.pois.isNotEmpty() || tile.isWater)) {
        OfflineMapState.RENDER_VERIFIED
    } else {
        OfflineMapState.RENDERER_OPENED
    }
