package ru.dikora.app.data.map

import kotlin.math.*

data class SketchPoint(val x: Double, val y: Double)
data class RouteSketch(val points: Map<String, SketchPoint>, val lines: List<Pair<String, String>>) {
    /** Uniform scale, centered even if all points coincide. Invalid layout yields no drawing. */
    fun fit(width: Double, height: Double, padding: Double): RouteSketch {
        if (points.isEmpty() || !width.isFinite() || !height.isFinite() || !padding.isFinite() ||
            width <= 0 || height <= 0 || padding < 0 ||
            points.values.any { !it.x.isFinite() || !it.y.isFinite() }) return RouteSketch(emptyMap(), emptyList())
        val pad = padding.coerceAtMost(min(width, height) / 4)
        val minX = points.values.minOf { it.x }; val maxX = points.values.maxOf { it.x }
        val minY = points.values.minOf { it.y }; val maxY = points.values.maxOf { it.y }
        val dx = maxX - minX; val dy = maxY - minY
        val scale = min(if (dx > 0) (width - 2*pad)/dx else Double.POSITIVE_INFINITY,
            if (dy > 0) (height - 2*pad)/dy else Double.POSITIVE_INFINITY).takeIf { it.isFinite() } ?: 0.0
        return copy(points = points.mapValues { (_, p) ->
            SketchPoint(width/2 + (p.x - (minX + maxX)/2)*scale, height/2 - (p.y - (minY + maxY)/2)*scale)
        })
    }
}

/** Equirectangular local schematic, not a basemap. Cut longitude at the largest empty arc. */
fun routeSketch(stops: List<RouteStop>, returnToStart: Boolean): RouteSketch {
    val geometry = calculateRouteGeometry(stops, returnToStart)
    val invalid = geometry.invalidStopIds.toHashSet()
    val valid = stops.filter { it.id !in invalid }.mapNotNull { stop -> stop.coordinates?.let { stop.id to it } }
    if (valid.isEmpty()) return RouteSketch(emptyMap(), emptyList())
    fun positive(lon: Double) = (lon + 360.0) % 360.0
    // At an exact pole every longitude represents the same point. It must not pick the
    // wrap seam or widen the schematic. Draw it on the center of the nonpolar span.
    val sorted = valid.asSequence().map { it.second }.filter { abs(it.latitude) < 90.0 }
        .map { positive(it.longitude) }.sorted().toList()
    val cut = sorted.indices.maxByOrNull { i ->
        (if (i == sorted.lastIndex) sorted.first()+360.0 else sorted[i+1]) - sorted[i]
    }
    val origin = cut?.let { sorted[(it + 1) % sorted.size] } ?: 0.0
    fun wrapped(lon: Double) = (lon - origin + 360.0) % 360.0
    val poleX = cut?.let { wrapped(sorted[it]) / 2.0 } ?: 0.0
    val middleLat = (valid.minOf { it.second.latitude } + valid.maxOf { it.second.latitude }) / 2
    val factor = if (abs(middleLat) == 90.0) 0.0 else cos(Math.toRadians(middleLat))
    val points = valid.associate { (id, p) ->
        val x = if (abs(p.latitude) == 90.0) poleX else wrapped(positive(p.longitude))
        id to SketchPoint(x * factor, p.latitude)
    }
    val lines = geometry.segments.filter { it.geometry != null }.map { it.fromId to it.toId }
        // If a world-spanning route crosses the chosen seam, do not draw a misleading long chord.
        .filter { (a,b) -> factor == 0.0 || abs(points.getValue(a).x-points.getValue(b).x) <= 180.0*factor + 1e-9 }
    return RouteSketch(points, lines)
}
