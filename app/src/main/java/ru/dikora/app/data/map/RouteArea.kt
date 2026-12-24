package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCoordinates
import kotlin.math.*

sealed interface RouteAreaResult {
    data class Measured(val squareMeters: Double, val perimeterMeters: Double) : RouteAreaResult
    data class Unavailable(val reason: Reason) : RouteAreaResult
    enum class Reason { OPEN, POINT_COUNT, INVALID_POINT, TOO_LARGE, DUPLICATE, SELF_INTERSECTION, DEGENERATE }
}

/** Spherical area bounded by minor great-circle arcs, for small simple polygons only.
 * Not a cadastral measurement, terrain surface area, or official boundary.
 */
fun measureRouteArea(stops: List<RouteStop>, closed: Boolean, checkCancellation: () -> Unit = {}): RouteAreaResult {
    checkCancellation()
    fun unavailable(reason: RouteAreaResult.Reason) = RouteAreaResult.Unavailable(reason)
    if (!closed) return unavailable(RouteAreaResult.Reason.OPEN)
    if (stops.size !in 3..501) return unavailable(RouteAreaResult.Reason.POINT_COUNT)
    val snapshot = stops.toList()
    if (snapshot.any { it.id.isBlank() } || snapshot.map { it.id }.distinct().size != snapshot.size)
        return unavailable(RouteAreaResult.Reason.INVALID_POINT)
    val all = snapshot.map { stop -> stop.coordinates?.takeIf { CoordinateValidator.isValid(it.latitude, it.longitude) }
        ?: return unavailable(RouteAreaResult.Reason.INVALID_POINT) }
    fun same(a: PlaceCoordinates, b: PlaceCoordinates) = OfflineGeodesy.leg(a, b)!!.meters < 0.01
    val points = if (same(all.first(), all.last())) all.dropLast(1) else all
    if (points.size !in 3..500) return unavailable(RouteAreaResult.Reason.POINT_COUNT)
    val first = points.first()
    for (i in points.indices) for (j in i+1 until points.size) {
        checkCancellation()
        val distance = OfflineGeodesy.leg(points[i], points[j])!!.meters
        if (distance < 0.01) return unavailable(RouteAreaResult.Reason.DUPLICATE)
        if (distance > 100_000.0) return unavailable(RouteAreaResult.Reason.TOO_LARGE)
    }
    val origin = unit(first)
    val longitude = Math.toRadians(first.longitude)
    val east = AreaVector(-sin(longitude), cos(longitude), 0.0)
    val north = origin.cross(east)
    val vectors = points.map(::unit)
    // Gnomonic projection: minor great-circle arcs are straight lines here.
    val projected = vectors.map { v ->
        val d = origin.dot(v)
        XY(AREA_RADIUS * east.dot(v) / d, AREA_RADIUS * north.dot(v) / d)
    }
    val n = projected.size
    for (i in 0 until n) {
        checkCancellation()
        val next = (i+1)%n
        // Reject adjacent edges that turn back along the same line.
        val previous = projected[(i+n-1)%n]; val a = projected[i]; val b = projected[next]
        if (abs(orientation(previous, a, b)) <= 1e-6 &&
            (previous.x-a.x)*(b.x-a.x)+(previous.y-a.y)*(b.y-a.y) > 0.0)
            return unavailable(RouteAreaResult.Reason.SELF_INTERSECTION)
        for (j in i+1 until n) {
            checkCancellation()
            val after = (j+1)%n
            if (next == j || after == i) continue
            if (intersects(a, b, projected[j], projected[after]))
                return unavailable(RouteAreaResult.Reason.SELF_INTERSECTION)
        }
    }
    // Use differences from the triangle origin to avoid cancellation in
    // the scalar triple product for small polygons.
    var excess = 0.0
    for (i in 1 until n-1) {
        checkCancellation()
        val b = vectors[i]; val c = vectors[i+1]
        excess += 2 * atan2(origin.dot((b - origin).cross(c - origin)), 1 + origin.dot(b) + b.dot(c) + c.dot(origin))
    }
    val area = abs(excess) * AREA_RADIUS * AREA_RADIUS
    if (!area.isFinite() || area < 0.01) return unavailable(RouteAreaResult.Reason.DEGENERATE)
    val perimeter = points.indices.sumOf { OfflineGeodesy.leg(points[it], points[(it+1)%n])!!.meters }
    checkCancellation()
    return RouteAreaResult.Measured(area, perimeter)
}

private const val AREA_RADIUS = 6_371_008.8
private data class AreaVector(val x: Double, val y: Double, val z: Double) {
    operator fun minus(b: AreaVector) = AreaVector(x-b.x, y-b.y, z-b.z)
    fun dot(b: AreaVector) = x*b.x+y*b.y+z*b.z
    fun cross(b: AreaVector) = AreaVector(y*b.z-z*b.y, z*b.x-x*b.z, x*b.y-y*b.x)
}
private fun unit(p: PlaceCoordinates): AreaVector {
    val lat = Math.toRadians(p.latitude); val lon = Math.toRadians(p.longitude)
    return AreaVector(cos(lat)*cos(lon), cos(lat)*sin(lon), sin(lat))
}
private data class XY(val x: Double, val y: Double)
private fun orientation(a: XY, b: XY, c: XY) = (b.x-a.x)*(c.y-a.y)-(b.y-a.y)*(c.x-a.x)
private fun intersects(a: XY, b: XY, c: XY, d: XY): Boolean {
    fun sign(v: Double) = if (abs(v) <= 1e-6) 0 else if (v > 0) 1 else -1
    fun on(a: XY, b: XY, c: XY) = c.x in (min(a.x,b.x)-1e-7)..(max(a.x,b.x)+1e-7) &&
        c.y in (min(a.y,b.y)-1e-7)..(max(a.y,b.y)+1e-7)
    val p = sign(orientation(a,b,c)); val q = sign(orientation(a,b,d))
    val r = sign(orientation(c,d,a)); val s = sign(orientation(c,d,b))
    return (p*q < 0 && r*s < 0) || (p == 0 && on(a,b,c)) || (q == 0 && on(a,b,d)) ||
        (r == 0 && on(c,d,a)) || (s == 0 && on(c,d,b))
}

/** Same closing-point tolerance as the area measurement; also covers ±180° longitude. */
fun hasExplicitRouteClosure(stops: List<RouteStop>): Boolean {
    if (stops.size !in 4..501) return false
    val first = stops.first().coordinates ?: return false
    val last = stops.last().coordinates ?: return false
    return OfflineGeodesy.leg(first, last)?.meters?.let { it < 0.01 } == true
}
