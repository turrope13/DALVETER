package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import kotlin.math.*

/** Adapted from MAP 007 TilePlanner. Planning only: no tile provider or download permission implied. */
data class RouteTileEstimate(val west: Double, val south: Double, val east: Double, val north: Double,
    val minZoom: Int, val maxZoom: Int, val tilesByZoom: Map<Int, Long>) {
    val crossesAntimeridian: Boolean get() = west > east
    val tileCount: Long get() = tilesByZoom.values.sum()
}

private const val MERCATOR_MAX_LAT = 85.0511287798066

/** Bounding rectangle of stop coordinates, padded in degrees. Does not cover every geodesic leg. */
fun estimateRouteTiles(stops: List<RouteStop>, minZoom: Int, maxZoom: Int,
    marginDegrees: Double = 0.02): RouteTileEstimate? {
    if (stops.isEmpty() || stops.size > 500 || minZoom !in 0..16 || maxZoom !in minZoom..16 ||
        !marginDegrees.isFinite() || marginDegrees !in 0.001..1.0) return null
    val snapshot = stops.toList()
    if (snapshot.any { it.id.isBlank() } || snapshot.map { it.id }.distinct().size != snapshot.size) return null
    val points = snapshot.map { stop -> stop.coordinates?.takeIf {
        CoordinateValidator.isValid(it.latitude, it.longitude) && abs(it.latitude) <= MERCATOR_MAX_LAT
    } ?: return null }
    val south = (points.minOf { it.latitude } - marginDegrees).coerceAtLeast(-MERCATOR_MAX_LAT)
    val north = (points.maxOf { it.latitude } + marginDegrees).coerceAtMost(MERCATOR_MAX_LAT)
    val lons = points.map { (it.longitude + 360.0) % 360.0 }.distinct().sorted()
    // Remove the largest circular gap: remaining arc covers all longitudes.
    val gapIndex = lons.indices.maxByOrNull { i ->
        val next = if (i == lons.lastIndex) lons.first()+360 else lons[i+1]
        next-lons[i]
    } ?: return null
    val start = if (gapIndex == lons.lastIndex) lons.first()+360 else lons[gapIndex+1]
    val end = lons[gapIndex]+360
    val full = end-start+2*marginDegrees >= 360.0
    fun wrap(lon: Double) = ((lon+180.0)%360.0+360.0)%360.0-180.0
    val west = if (full) -180.0 else wrap(start-marginDegrees)
    val east = if (full) 180.0 else wrap(end+marginDegrees)
    val levels = (minZoom..maxZoom).associateWith { z ->
        val dim = 1L shl z
        fun clamp(v: Double) = floor(v).toLong().coerceIn(0,dim-1)
        fun x(lon: Double) = clamp((lon+180.0)/360.0*dim)
        fun y(lat: Double) = clamp((1-asinh(tan(Math.toRadians(lat)))/PI)/2*dim)
        val a = x(west); val b = x(east)
        val cols = if (west <= east) b-a+1 else min(dim,dim-a+b+1)
        cols * (y(south)-y(north)+1)
    }
    return RouteTileEstimate(west,south,east,north,minZoom,maxZoom,levels)
}
