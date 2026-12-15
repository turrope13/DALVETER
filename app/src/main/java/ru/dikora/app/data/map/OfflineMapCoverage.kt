package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import kotlin.math.*

data class OfflineMapCoverage(
    val minLatitude: Double, val minLongitude: Double,
    val maxLatitude: Double, val maxLongitude: Double
) {
    val valid: Boolean get() = CoordinateValidator.isValid(minLatitude, minLongitude) &&
        CoordinateValidator.isValid(maxLatitude, maxLongitude) && minLatitude <= maxLatitude && minLongitude <= maxLongitude

    fun contains(latitude: Double, longitude: Double): Boolean = valid &&
        CoordinateValidator.isValid(latitude, longitude) && latitude in minLatitude..maxLatitude &&
        (longitude in minLongitude..maxLongitude ||
            (longitude == -180.0 && maxLongitude == 180.0) ||
            (longitude == 180.0 && minLongitude == -180.0))
}

data class RouteCoverageAssessment(val inside: Int, val outside: Int, val unknown: Int) {
    val total: Int get() = inside + outside + unknown
}

/** Header bounding rectangle only. No claim about tiles, geometry between stops or traversability. */
fun assessRouteCoverage(stops: List<RouteStop>, bounds: OfflineMapCoverage?,
    checkCancellation: () -> Unit = {}): RouteCoverageAssessment {
    checkCancellation()
    val snapshot = stops.toList()
    if (bounds?.valid != true) return RouteCoverageAssessment(0, 0, snapshot.size)
    val duplicates = snapshot.groupingBy { it.id }.eachCount().filterValues { it > 1 }.keys
    var inside = 0; var outside = 0; var unknown = 0
    for (stop in snapshot) {
        checkCancellation()
        val point = stop.coordinates
        when {
            stop.id.isBlank() || stop.id in duplicates || point == null || !CoordinateValidator.isValid(point.latitude, point.longitude) -> unknown++
            bounds.contains(point.latitude, point.longitude) -> inside++
            else -> outside++
        }
    }
    return RouteCoverageAssessment(inside, outside, unknown)
}

/** Sampled great-circle legs, not tile or trail coverage. Unknown legs are never bridged. */
data class RouteLegCoverage(val sampledInside: Int, val sampledOutside: Int, val unknown: Int, val maxSampleGapMeters: Double) {
    val total: Int get() = sampledInside + sampledOutside + unknown
}

internal enum class LegIssue { OUTSIDE, MISSING, UNCERTAIN }
internal data class LegProblem(val from: Int, val to: Int, val issue: LegIssue)
internal data class RouteCoverageReport(val stops: RouteCoverageAssessment, val legs: RouteLegCoverage,
    val examples: List<LegProblem>)

internal fun routeCoverageReport(route: SavedRoute, bounds: OfflineMapCoverage?,
    checkCancellation: () -> Unit = {}): RouteCoverageReport {
    checkCancellation()
    // Keep both assessments and example indices bound to the same route revision.
    val snapshot = route.stops.toList()
    val stops = assessRouteCoverage(snapshot, bounds, checkCancellation)
    val examples = mutableListOf<LegProblem>()
    val legs = inspectLegs(snapshot, route.returnToStart, bounds, checkCancellation) { i, issue ->
        if (examples.size < 5) examples += LegProblem(i, (i + 1) % snapshot.size, issue)
    }
    return RouteCoverageReport(stops, legs, examples)
}

fun assessRouteLegCoverage(stops: List<RouteStop>, returnToStart: Boolean,
    bounds: OfflineMapCoverage?, checkCancellation: () -> Unit = {}): RouteLegCoverage =
    inspectLegs(stops, returnToStart, bounds, checkCancellation) { _, _ -> }

private fun inspectLegs(stops: List<RouteStop>, returnToStart: Boolean,
    bounds: OfflineMapCoverage?, checkCancellation: () -> Unit, problem: (Int, LegIssue) -> Unit): RouteLegCoverage {
    checkCancellation()
    val snapshot = stops.toList()
    val count = if (snapshot.size < 2) 0 else snapshot.size - 1 + if (returnToStart) 1 else 0
    if (count == 0 || snapshot.size > 500 || bounds?.valid != true) return RouteLegCoverage(0, 0, count, 0.0)
    val geometry = calculateRouteGeometry(snapshot, returnToStart)
    val ordered = if (returnToStart) snapshot + snapshot.first() else snapshot
    var inside = 0; var outside = 0; var unknown = 0; var gap = 0.0
    for ((i, segment) in geometry.segments.withIndex()) {
        checkCancellation()
        val a = ordered[i].coordinates
        val b = ordered[i + 1].coordinates
        val leg = segment.geometry
        if (a == null || b == null || leg == null) { problem(i, LegIssue.MISSING); unknown++; continue }
        if (!bounds.contains(a.latitude, a.longitude) || !bounds.contains(b.latitude, b.longitude)) {
            problem(i, LegIssue.OUTSIDE); outside++; continue
        }
        if (leg.meters == 0.0) { inside++; continue }
        // Even a very narrow gap at the date line can fall between two samples.
        // At +/-180 the stored representation may differ from the side of
        // the date line actually covered by this non-wrapping rectangle.
        fun longitudeInBounds(lon: Double): Double = when {
            lon == 180.0 && bounds.maxLongitude < 180.0 -> -180.0
            lon == -180.0 && bounds.minLongitude > -180.0 -> 180.0
            else -> lon
        }
        val crosses = abs(longitudeInBounds(a.longitude) - longitudeInBounds(b.longitude)) > 180.0
        if (crosses && (bounds.minLongitude > -180.0 || bounds.maxLongitude < 180.0)) {
            problem(i, LegIssue.OUTSIDE); outside++; continue
        }
        // A nonzero tiny leg may still cross a narrow excluded date-line gap.
        // Only truly coincident endpoints can bypass the longitude check above.
        val bearing = leg.bearingDegrees
        // The destination engine has a 10,000 km bound; near-coincident or
        // polar starts can have no defined bearing. Do not certify them.
        if (bearing == null || leg.meters > 10_000_000.0) {
            problem(i, LegIssue.UNCERTAIN); unknown++; continue
        }
        // sin(latitude) = A cos(t) + B sin(t). Check the interior extremum as well as the grid.
        val lat = Math.toRadians(a.latitude)
        val turningAngle = atan2(cos(lat) * cos(Math.toRadians(bearing)), sin(lat))
        val turningMeters = (if (turningAngle < 0) turningAngle + PI else turningAngle) * OfflineGeodesy.EARTH_RADIUS_METERS
        if (turningMeters > 0.001 && turningMeters < leg.meters - 0.001) {
            val peak = OfflineGeodesy.destination(a, bearing, turningMeters)
            if (peak == null) { problem(i, LegIssue.UNCERTAIN); unknown++; continue }
            if (peak.latitude !in bounds.minLatitude..bounds.maxLatitude) {
                problem(i, LegIssue.OUTSIDE); outside++; continue
            }
        }
        val parts = kotlin.math.ceil(leg.meters / 5_000.0).toInt().coerceIn(2, 64)
        gap = maxOf(gap, leg.meters / parts)
        var failed = false; var left = false
        for (j in 1 until parts) {
            checkCancellation()
            val p = OfflineGeodesy.destination(a, bearing, leg.meters * j / parts)
            if (p == null) { failed = true; break }
            if (!bounds.contains(p.latitude, p.longitude)) { left = true; break }
        }
        when {
            left -> { problem(i, LegIssue.OUTSIDE); outside++ }
            failed -> { problem(i, LegIssue.UNCERTAIN); unknown++ }
            else -> inside++
        }
    }
    return RouteLegCoverage(inside, outside, unknown, gap)
}
