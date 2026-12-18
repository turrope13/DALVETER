package ru.dikora.app.data.map

import org.mapsforge.core.model.Tile
import org.mapsforge.map.reader.MapFile
import ru.dikora.app.data.PlaceCoordinates
import kotlin.math.max
import kotlin.math.min

/**
 * Reads only magic, remaining-header size, file version and the four microdegree ints.
 * Does not open MapFile, read tiles, or claim renderer coverage.
 */
internal fun readMapsforgeHeaderCoverage(header: ByteArray): OfflineMapCoverage? {
    val magic = MAPSFORGE_MAGIC.toByteArray(Charsets.US_ASCII)
    if (header.size < 60 || !header.copyOfRange(0, magic.size).contentEquals(magic)) return null
    fun beInt(offset: Int): Int =
        (header[offset].toInt() and 0xff shl 24) or
            (header[offset + 1].toInt() and 0xff shl 16) or
            (header[offset + 2].toInt() and 0xff shl 8) or
            (header[offset + 3].toInt() and 0xff)
    val remaining = beInt(20)
    if (remaining !in 70..1_000_000) return null
    val version = beInt(24)
    if (version !in 3..5) return null
    return coverageFromLinearHeaderBounds(
        beInt(44) / 1_000_000.0,
        beInt(48) / 1_000_000.0,
        beInt(52) / 1_000_000.0,
        beInt(56) / 1_000_000.0,
    ).takeIf { it.valid }
}

/** Mapsforge 0.25: longitudeToTileX/latitudeToTileY return int; Tile(int, int, byte, int). */
internal fun mapsforgeTilePresent(
    readable: (zoom: Byte, tileX: Int, tileY: Int) -> Boolean,
    latitude: Double,
    longitude: Double,
    zoom: Int,
): Boolean? {
    if (zoom !in 0..22 || !latitude.isFinite() || !longitude.isFinite()) return null
    val z = zoom.toByte()
    val tileX = org.mapsforge.core.util.MercatorProjection.longitudeToTileX(longitude, z)
    val tileY = org.mapsforge.core.util.MercatorProjection.latitudeToTileY(latitude, z)
    return try {
        readable(z, tileX, tileY)
    } catch (cancelled: java.util.concurrent.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

/** Two diagnostic tile reads. Unknown or mixed occupancy keeps the linear Mapsforge header. */
internal fun MapFile.offlineCoverageFromHeaderAndTiles(): OfflineMapCoverage {
    val info = mapFileInfo
    val box = info.boundingBox
    val header = coverageFromLinearHeaderBounds(
        box.minLatitude, box.minLongitude, box.maxLatitude, box.maxLongitude
    )
    val start = info.startPosition?.let { PlaceCoordinates(it.latitude, it.longitude) }
    val low = max(0, info.zoomLevelMin.toInt())
    val high = min(22, info.zoomLevelMax.toInt())
    val zoom = (info.startZoomLevel?.toInt() ?: (low + high) / 2).let { if (low > high) it else it.coerceIn(low, high) }
    return coverageFromHeaderAndTiles(header, start) { lat, lon ->
        mapsforgeTilePresent({ z, x, y ->
            readMapData(Tile(x, y, z, 256)) != null
        }, lat, lon, zoom)
    }
}
