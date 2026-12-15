package ru.dalveter.map

import kotlin.math.*

/** WGS84 coordinate, never used for synthetic preview geometry. */
data class Coordinate(val latitude: Double, val longitude: Double) {
    init { require(latitude.isFinite() && latitude in -90.0..90.0); require(longitude.isFinite() && longitude in -180.0..180.0) }
}
object Geodesy {
    private const val R = 6371008.8
    fun distanceMeters(a: Coordinate, b: Coordinate): Double {
        val p1 = Math.toRadians(a.latitude); val p2 = Math.toRadians(b.latitude)
        val dLat = p2 - p1; val dLon = Math.toRadians(b.longitude - a.longitude)
        val h = sin(dLat / 2).pow(2) + cos(p1) * cos(p2) * sin(dLon / 2).pow(2)
        return 2 * R * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }
    fun pathLengthMeters(points: List<Coordinate>): Double = points.zipWithNext(::distanceMeters).sum()
    fun initialBearingDegrees(a: Coordinate, b: Coordinate): Double? {
        if (distanceMeters(a, b) < 0.001) return null
        val p1 = Math.toRadians(a.latitude); val p2 = Math.toRadians(b.latitude); val l = Math.toRadians(b.longitude - a.longitude)
        val y = sin(l) * cos(p2); val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(l)
        if (hypot(x, y) < 1e-12) return null
        return (Math.toDegrees(atan2(y, x)) + 360) % 360
    }
}
enum class MapStyle { OUTDOOR, NIGHT, TOPOGRAPHIC, LIGHTWEIGHT }
enum class MapLayer { FOREST, WATER, ROADS, CONTOURS, LABELS, WAYPOINTS, TRACKS }
enum class WaypointKind { GENERAL, PARKING, CAMP, WATER, FISHING, MUSHROOM, HUNTING, HAZARD }
data class Waypoint(val id: String, val name: String, val coordinate: Coordinate, val kind: WaypointKind = WaypointKind.GENERAL) {
    init { require(id.isNotBlank()); require(name.isNotBlank() && name.length <= 80); require(name.all { !it.isISOControl() || it == '\n' || it == '\t' || it == '\r' }) }
}
data class MapState(val style: MapStyle = MapStyle.OUTDOOR, val layers: Set<MapLayer> = MapLayer.entries.toSet(), val waypoints: List<Waypoint> = emptyList(), val measurement: List<Coordinate> = emptyList()) {
    init { require(waypoints.map { it.id }.distinct().size == waypoints.size) }
    val measurementMeters: Double get() = Geodesy.pathLengthMeters(measurement)
    fun toggle(layer: MapLayer) = copy(layers = if (layer in layers) layers - layer else layers + layer)
    fun add(point: Waypoint): MapState { require(waypoints.none { it.id == point.id }); return copy(waypoints = waypoints + point) }
    fun remove(id: String) = copy(waypoints = waypoints.filterNot { it.id == id })
    fun measureAt(coordinate: Coordinate) = copy(measurement = measurement + coordinate)
    fun clearMeasurement() = copy(measurement = emptyList())
}
object GpxWriter {
    private fun xml(value: String): String = buildString { for (c in value) append(when(c) { '&' -> "&amp;"; '<' -> "&lt;"; '>' -> "&gt;"; '\"' -> "&quot;"; '\'' -> "&apos;"; else -> c.toString() }) }
    fun waypoints(points: List<Waypoint>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?><gpx version=\"1.1\" creator=\"DALVETER\" xmlns=\"http://www.topografix.com/GPX/1/1\">")
        for (p in points) { append("<wpt lat=\"${p.coordinate.latitude}\" lon=\"${p.coordinate.longitude}\"><name>${xml(p.name)}</name><type>${p.kind.name}</type></wpt>") }
        append("</gpx>")
    }
}
/** Limits for a single OpenFreeMap public-instance download, not a downloader. */
data class OfflineBudget(val maxTiles: Long = 3000, val maxBytes: Long = 50_000_000, val maxParallelRequests: Int = 4) {
    init { require(maxTiles in 1..3000 && maxBytes in 1..50_000_000 && maxParallelRequests in 1..4) }
    fun accepts(tiles: Long, bytes: Long, parallel: Int): Boolean = tiles in 0..maxTiles && bytes in 0..maxBytes && parallel in 1..maxParallelRequests
}

/** A conservative inclusive tile estimate; east < west means crossing the antimeridian. */
data class TileBounds(val west: Double, val south: Double, val east: Double, val north: Double) {
    init {
        require(west.isFinite() && east.isFinite() && west in -180.0..180.0 && east in -180.0..180.0 && west != east)
        require(south.isFinite() && north.isFinite() && south >= -MAX_LAT && north <= MAX_LAT && south < north)
    }
    companion object { const val MAX_LAT = 85.0511287798066 }
}
data class ZoomCoverage(val zoom: Int, val tiles: Long)
data class TilePlan(val levels: List<ZoomCoverage>, val estimatedBytesPerTile: Long) {
    val tiles: Long get() = levels.sumOf { it.tiles }
    val estimatedBytes: Long get() = Math.multiplyExact(tiles, estimatedBytesPerTile)
    fun withinEstimate(budget: OfflineBudget = OfflineBudget()) = budget.accepts(tiles, estimatedBytes, 1)
}
object TilePlanner {
    fun estimate(bounds: TileBounds, minZoom: Int, maxZoom: Int, bytesPerTile: Long = 20_000): TilePlan {
        require(minZoom in 0..16 && maxZoom in minZoom..16 && bytesPerTile in 1..1_000_000)
        return TilePlan((minZoom..maxZoom).map { z ->
            val dim = 1L shl z
            fun clamp(v: Double) = floor(v).toLong().coerceIn(0, dim - 1)
            fun x(lon: Double) = clamp((lon + 180) / 360 * dim)
            fun y(lat: Double) = clamp((1 - asinh(tan(Math.toRadians(lat))) / PI) / 2 * dim)
            val a = x(bounds.west); val b = x(bounds.east)
            val cols = if (bounds.west < bounds.east) b - a + 1 else min(dim, dim - a + b + 1)
            ZoomCoverage(z, cols * (y(bounds.south) - y(bounds.north) + 1))
        }, bytesPerTile)
    }
}
