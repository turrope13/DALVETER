package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCoordinates
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

data class OfflineMapCoverage(
    val minLatitude: Double, val minLongitude: Double,
    val maxLatitude: Double, val maxLongitude: Double
) {
    /** minLongitude > maxLongitude is a short dateline-crossing header (Chukotka / Bering), not an inverted box. */
    val wrapsDateline: Boolean get() = valid && minLongitude > maxLongitude

    val valid: Boolean get() {
        if (!CoordinateValidator.isValid(minLatitude, minLongitude) ||
            !CoordinateValidator.isValid(maxLatitude, maxLongitude) ||
            minLatitude > maxLatitude) return false
        val span = longitudeSpan(minLongitude, maxLongitude)
        return span.isFinite() && span >= 0.0 && (minLongitude <= maxLongitude || span <= 180.0)
    }

    fun contains(latitude: Double, longitude: Double): Boolean = valid &&
        CoordinateValidator.isValid(latitude, longitude) && latitude in minLatitude..maxLatitude &&
        longitudeCovered(longitude)

    private fun longitudeCovered(longitude: Double): Boolean =
        if (minLongitude <= maxLongitude) {
            longitude in minLongitude..maxLongitude ||
                (longitude == -180.0 && maxLongitude == 180.0) ||
                (longitude == 180.0 && minLongitude == -180.0)
        } else {
            longitude >= minLongitude || longitude <= maxLongitude
        }
}

/** Midpoint of the covered longitude arc, including wrapping Pacific headers. */
internal fun OfflineMapCoverage.centralLongitude(): Double {
    if (!wrapsDateline) return (minLongitude + maxLongitude) / 2.0
    val mid = (minLongitude + maxLongitude + 360.0) / 2.0
    return ((mid + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
}

private fun longitudeSpan(minLongitude: Double, maxLongitude: Double): Double =
    if (minLongitude <= maxLongitude) maxLongitude - minLongitude
    else (180.0 - minLongitude) + (maxLongitude + 180.0)

/** Header longitudes only. Does not infer a dateline wrap. */
internal fun coverageFromLinearHeaderBounds(
    minLatitude: Double,
    minLongitude: Double,
    maxLatitude: Double,
    maxLongitude: Double,
): OfflineMapCoverage = OfflineMapCoverage(minLatitude, minLongitude, maxLatitude, maxLongitude)

/**
 * Occupancy samples, not a census of tiles or a proof of full coverage.
 * A read error (null) is unknown and never treated as an empty tile.
 * A complementary short wrap is used only when every gap sample is empty and every seam sample is present.
 */
internal fun coverageFromHeaderAndTiles(
    header: OfflineMapCoverage,
    start: PlaceCoordinates? = null,
    tilePresent: (latitude: Double, longitude: Double) -> Boolean?,
): OfflineMapCoverage {
    if (!header.valid || header.wrapsDateline) return header
    val span = header.maxLongitude - header.minLongitude
    if (span <= 180.0 || span >= 360.0) return header
    if (header.minLongitude >= 0.0 || header.maxLongitude <= 0.0) return header
    val wrap = OfflineMapCoverage(header.minLatitude, header.maxLongitude, header.maxLatitude, header.minLongitude)
    if (!wrap.valid || !wrap.wrapsDateline) return header
    val midLat = (header.minLatitude + header.maxLatitude) / 2.0
    val lats = listOf(header.minLatitude, midLat, header.maxLatitude).distinct()
    val gapLon = header.centralLongitude()
    val seamLon = wrap.centralLongitude()
    val gap = lats.map { tilePresent(it, gapLon) }
    val seam = lats.map { tilePresent(it, seamLon) }
    val startInGap = start != null &&
        header.contains(start.latitude, start.longitude) &&
        !wrap.contains(start.latitude, start.longitude)
    if (startInGap || gap.any { it == true } || seam.any { it == false }) return header
    if (gap.any { it == null } || seam.any { it == null }) return header
    if (gap.isNotEmpty() && gap.all { it == false } && seam.isNotEmpty() && seam.all { it == true }) return wrap
    return header
}

/** Mapsforge projects/clamps a linear longitude; retain the header's representation of ±180°. */
internal fun OfflineMapCoverage.rendererCoordinates(point: PlaceCoordinates): PlaceCoordinates {
    if (point.longitude != -180.0 && point.longitude != 180.0) return point
    if (!contains(point.latitude, point.longitude)) return point
    if (wrapsDateline) return point
    if (point.longitude in minLongitude..maxLongitude) return point
    return point.copy(longitude = -point.longitude)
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

private const val MAX_COVERAGE_STOPS = 500
private const val MAX_PROJECTED_LEG_METERS = 10_000_000.0
private const val TURNING_POINT_MARGIN_METERS = 0.001
private const val TARGET_SAMPLE_GAP_METERS = 5_000.0
private const val MAX_SAMPLE_PARTS = 64
private const val MIN_SAMPLE_PARTS = 2

private data class LegEvaluation(val issue: LegIssue? = null, val gapMeters: Double = 0.0)

private fun inspectLegs(
    stops: List<RouteStop>,
    returnToStart: Boolean,
    bounds: OfflineMapCoverage?,
    checkCancellation: () -> Unit,
    problem: (Int, LegIssue) -> Unit,
): RouteLegCoverage {
    checkCancellation()
    val snapshot = stops.toList()
    val count = if (snapshot.size < 2) 0 else snapshot.size - 1 + if (returnToStart) 1 else 0
    if (count == 0 || snapshot.size > MAX_COVERAGE_STOPS || bounds?.valid != true) {
        return RouteLegCoverage(0, 0, count, 0.0)
    }
    val geometry = calculateRouteGeometry(snapshot, returnToStart)
    val ordered = if (returnToStart) snapshot + snapshot.first() else snapshot
    var inside = 0
    var outside = 0
    var unknown = 0
    var gap = 0.0
    for ((i, segment) in geometry.segments.withIndex()) {
        checkCancellation()
        val evaluation = evaluateLeg(ordered[i], ordered[i + 1], segment, bounds, checkCancellation)
        gap = maxOf(gap, evaluation.gapMeters)
        val issue = evaluation.issue
        when (issue) {
            null -> inside++
            LegIssue.OUTSIDE -> outside++
            LegIssue.MISSING, LegIssue.UNCERTAIN -> unknown++
        }
        if (issue != null) problem(i, issue)
    }
    return RouteLegCoverage(inside, outside, unknown, gap)
}

private fun evaluateLeg(
    from: RouteStop,
    to: RouteStop,
    segment: RouteSegment,
    bounds: OfflineMapCoverage,
    checkCancellation: () -> Unit,
): LegEvaluation {
    val a = from.coordinates
    val b = to.coordinates
    val leg = segment.geometry
    return when {
        a == null || b == null || leg == null -> LegEvaluation(LegIssue.MISSING)
        !bounds.contains(a.latitude, a.longitude) ||
            !bounds.contains(b.latitude, b.longitude) -> LegEvaluation(LegIssue.OUTSIDE)
        leg.meters == 0.0 -> LegEvaluation()
        crossesExcludedDateLine(a.longitude, b.longitude, bounds) -> LegEvaluation(LegIssue.OUTSIDE)
        // An exact pole has no unique initial bearing. With complete longitude
        // coverage, sampling the same non-antipodal arc in reverse is equivalent.
        abs(a.latitude) == 90.0 && abs(b.latitude) < 90.0 &&
            bounds.minLongitude == -180.0 && bounds.maxLongitude == 180.0 ->
            evaluateProjectedLeg(b, requireNotNull(OfflineGeodesy.leg(b, a)), bounds, checkCancellation)
        else -> evaluateProjectedLeg(a, leg, bounds, checkCancellation)
    }
}

private fun crossesExcludedDateLine(
    from: Double,
    to: Double,
    bounds: OfflineMapCoverage,
): Boolean {
    // At +/-180 the representation may differ from the covered side.
    fun longitudeInBounds(lon: Double): Double = when {
        lon == 180.0 && bounds.maxLongitude < 180.0 -> -180.0
        lon == -180.0 && bounds.minLongitude > -180.0 -> 180.0
        else -> lon
    }
    val crosses = abs(longitudeInBounds(from) - longitudeInBounds(to)) > 180.0
    if (!crosses) return false
    // A wrapping Pacific header already includes the date line.
    if (bounds.wrapsDateline) return false
    return bounds.minLongitude > -180.0 || bounds.maxLongitude < 180.0
}

private fun evaluateProjectedLeg(
    start: PlaceCoordinates,
    leg: DirectLeg,
    bounds: OfflineMapCoverage,
    checkCancellation: () -> Unit,
): LegEvaluation {
    val bearing = leg.bearingDegrees
    if (bearing == null || leg.meters > MAX_PROJECTED_LEG_METERS) {
        return LegEvaluation(LegIssue.UNCERTAIN)
    }
    // sin(latitude) = A cos(t) + B sin(t); inspect the interior extremum.
    val lat = Math.toRadians(start.latitude)
    val turningAngle = atan2(cos(lat) * cos(Math.toRadians(bearing)), sin(lat))
    val turningMeters = (if (turningAngle < 0) turningAngle + PI else turningAngle) *
        OfflineGeodesy.EARTH_RADIUS_METERS
    val interior = turningMeters > TURNING_POINT_MARGIN_METERS &&
        turningMeters < leg.meters - TURNING_POINT_MARGIN_METERS
    val peakIssue = if (interior) {
        val peak = OfflineGeodesy.destination(start, bearing, turningMeters)
        when {
            peak == null -> LegIssue.UNCERTAIN
            peak.latitude !in bounds.minLatitude..bounds.maxLatitude -> LegIssue.OUTSIDE
            else -> null
        }
    } else null
    return if (peakIssue != null) LegEvaluation(peakIssue)
        else sampleProjectedLeg(start, bearing, leg.meters, bounds, checkCancellation)
}

private fun sampleProjectedLeg(
    start: PlaceCoordinates,
    bearing: Double,
    meters: Double,
    bounds: OfflineMapCoverage,
    checkCancellation: () -> Unit,
): LegEvaluation {
    val parts = ceil(meters / TARGET_SAMPLE_GAP_METERS).toInt().coerceIn(MIN_SAMPLE_PARTS, MAX_SAMPLE_PARTS)
    val gap = meters / parts
    for (j in 1 until parts) {
        checkCancellation()
        val point = OfflineGeodesy.destination(start, bearing, meters * j / parts)
        val issue = when {
            point == null -> LegIssue.UNCERTAIN
            !bounds.contains(point.latitude, point.longitude) -> LegIssue.OUTSIDE
            else -> null
        }
        if (issue != null) return LegEvaluation(issue, gap)
    }
    return LegEvaluation(gapMeters = gap)
}
