package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCoordinates
import kotlin.math.*

private const val R = 6_371_008.8
private fun valid(p: PlaceCoordinates) = CoordinateValidator.isValid(p.latitude,p.longitude)
private data class Vec(val x:Double,val y:Double,val z:Double) {
    operator fun minus(b:Vec)=Vec(x-b.x,y-b.y,z-b.z)
    operator fun times(t:Double)=Vec(x*t,y*t,z*t)
    fun dot(b:Vec)=x*b.x+y*b.y+z*b.z
    fun cross(b:Vec)=Vec(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x)
    fun norm()=sqrt(dot(this))
    fun angle(b:Vec)=atan2(cross(b).norm(),dot(b))
    fun coords()=PlaceCoordinates(Math.toDegrees(atan2(z,hypot(x,y))),Math.toDegrees(atan2(y,x)))
}
private fun PlaceCoordinates.vec():Vec { val a=Math.toRadians(latitude);val b=Math.toRadians(longitude);return Vec(cos(a)*cos(b),cos(a)*sin(b),sin(a)) }
data class RouteDeviation(val meters:Double,val segmentIndex:Int,val closest:PlaceCoordinates)

/** Projection onto the planned line, not actual distance travelled. */
data class RouteProjection(val deviation: RouteDeviation, val totalMeters: Double,
    val alongMeters: Double?, val remainingMeters: Double?,
    internal val sourceStops: List<RouteStop>? = null,
    internal val sourceReturnToStart: Boolean? = null,
    internal val sourceUncertaintyMeters: Double? = null)
private data class ProjectionCandidate(val meters: Double, val segmentIndex: Int, val closest: Vec, val along: Double)

fun routeProjection(position: PlaceCoordinates, stops: List<RouteStop>, returnToStart: Boolean,
    uncertaintyMeters: Double = 5.0, checkActive: () -> Unit = {}): RouteProjection? {
    checkActive()
    if (!valid(position) || stops.size !in 2..500 || !uncertaintyMeters.isFinite() ||
        uncertaintyMeters !in 0.0..1000.0) return null
    // Snapshot once and validate without building a second, unused route geometry.
    val source = stops.toList()
    if (source.size !in 2..500) return null
    val ids = HashSet<String>(source.size)
    val vectors = source.map { stop ->
        checkActive()
        if (stop.id.isBlank() || !ids.add(stop.id)) return null
        val point = stop.coordinates ?: return null
        if (!valid(point)) return null
        point.vec()
    }
    val segmentCount = if (returnToStart) vectors.size else vectors.size - 1
    val pos = position.vec()
    val candidates = ArrayList<ProjectionCandidate>(segmentCount * 3)
    var offset = 0.0
    for (index in 0 until segmentCount) {
        checkActive()
        val next = projectSegment(candidates, vectors, pos, index, offset) ?: return null
        offset = next
    }
    val best = candidates.minByOrNull { it.meters } ?: return null
    // Adjacent legs at a shared vertex are the same route position. Distinct near-equal
    // candidates separated along the route may be different passes through the same place.
    val ambiguous = candidates.any { it.meters <= best.meters + uncertaintyMeters &&
        abs(it.along - best.along) > maxOf(20.0, 2 * uncertaintyMeters) }
    val along = best.along.coerceIn(0.0, offset).takeUnless { ambiguous || offset < 0.01 }
    val deviation = RouteDeviation(best.meters, best.segmentIndex, best.closest.coords())
    checkActive()
    return RouteProjection(deviation, offset, along, along?.let { (offset - it).coerceAtLeast(0.0) },
        source, returnToStart, uncertaintyMeters)
}

/** Spherical distance to a finite planned segment, not a road, track or safety assessment. */
fun routeDeviation(position:PlaceCoordinates, stops:List<RouteStop>, returnToStart:Boolean):RouteDeviation? =
    routeProjection(position,stops,returnToStart)?.deviation
/** Compatibility entry point; all area calculations now use the same spherical engine. */
fun localPolygonArea(input: List<PlaceCoordinates>): Double? =
    (measureRouteArea(input.mapIndexed { i, point -> RouteStop(i.toString(), "", point) }, true)
        as? RouteAreaResult.Measured)?.squareMeters

/** A reference on the geometric line, not a record of visits or travelled distance. */
data class RoutePositionReference(val fraction: Double, val nextStop: RouteStop?, val nextStopMeters: Double?)

fun routePositionReference(stops: List<RouteStop>, returnToStart: Boolean,
    projection: RouteProjection, uncertaintyMeters: Double = 5.0,
    checkActive: () -> Unit = {}): RoutePositionReference? {
    checkActive()
    return RouteReferenceSession(stops, returnToStart).reference(projection, uncertaintyMeters, checkActive)
}

/** The route reference consumes one defensive snapshot and never trusts a projection for another route. */
internal class RouteReferenceSession(
    stops: List<RouteStop>,
    private val returnToStart: Boolean,
    private val buildGeometry: (List<RouteStop>, Boolean) -> RouteGeometry = ::calculateRouteGeometry
) {
    private val snapshot = stops.toList()
    // Worker-thread callers share one exact geometry for this unchanged route.
    // Lazy initialization keeps invalid or ambiguous projections from building it.
    private val preparedGeometry by lazy {
        val geometry = buildGeometry(snapshot, returnToStart)
        geometry to geometry.completeMeters
    }

    fun reference(projection: RouteProjection, uncertaintyMeters: Double = 5.0,
        checkActive: () -> Unit = {}): RoutePositionReference? {
        checkActive()
        // A matching length alone does not establish that the stops or loop are unchanged.
        if (projection.sourceStops != snapshot || projection.sourceReturnToStart != returnToStart ||
            projection.sourceUncertaintyMeters != uncertaintyMeters) return null
        val along = projection.alongMeters ?: return null
        val remaining = projection.remainingMeters ?: return null
        if (!uncertaintyMeters.isFinite() || uncertaintyMeters !in 0.0..1000.0 || snapshot.size !in 2..500 ||
            !along.isFinite() || !remaining.isFinite() || !projection.totalMeters.isFinite() || projection.totalMeters < 0.01 ||
            along !in 0.0..projection.totalMeters || remaining < 0.0 ||
            abs(along + remaining - projection.totalMeters) > 0.1 ||
            !projection.deviation.meters.isFinite() || projection.deviation.meters < 0.0 ||
            !valid(projection.deviation.closest)) return null
        val (geometry, completeMeters) = preparedGeometry
        checkActive()
        val total = completeMeters ?: return null
        if (abs(total - projection.totalMeters) > 0.1) return null
        val ordered = if (returnToStart) snapshot + snapshot.first() else snapshot
        val segmentIndex = projection.deviation.segmentIndex
        if (segmentIndex !in geometry.segments.indices) return null
        // A copied or inconsistent projection must not report progress on a different leg.
        val startOffset = geometry.segments.take(segmentIndex).sumOf { it.geometry!!.meters }
        val segmentMeters = geometry.segments[segmentIndex].geometry!!.meters
        val closest = projection.deviation.closest
        val fromClosest = OfflineGeodesy.leg(ordered[segmentIndex].coordinates!!, closest)?.meters ?: return null
        val toClosest = OfflineGeodesy.leg(closest, ordered[segmentIndex + 1].coordinates!!)?.meters ?: return null
        if (along < startOffset - 0.1 || along > startOffset + segmentMeters + 0.1 ||
            abs(fromClosest + toClosest - segmentMeters) > 0.1 ||
            abs(startOffset + fromClosest - along) > 0.1) return null
        var offset = 0.0
        var next: RouteStop? = null
        var distance: Double? = null
        // Only describe the next marker strictly beyond the projection uncertainty band.
        for ((i, leg) in geometry.segments.withIndex()) {
            checkActive()
            offset += leg.geometry!!.meters
            if (offset > along + maxOf(0.1, uncertaintyMeters)) {
                next = ordered[i + 1]; distance = offset - along; break
            }
        }
        return RoutePositionReference((along / projection.totalMeters).coerceIn(0.0, 1.0), next, distance)
    }
}

private fun projectSegment(candidates: MutableList<ProjectionCandidate>, vectors: List<Vec>, pos: Vec, index: Int, offset: Double): Double? {
    val a = vectors[index]
    val b = vectors[(index + 1) % vectors.size]
    val angle = a.angle(b)
    if (PI - angle < 1e-7) return null
    fun offer(v: Vec, along: Double) { candidates.add(ProjectionCandidate(pos.angle(v) * R, index, v, along)) }
    if (angle > 1e-10) {
        val n0 = a.cross(b)
        val n = n0 * (1 / n0.norm())
        val q0 = pos - n * pos.dot(n)
        val qNorm = q0.norm()
        if (qNorm > 1e-12) {
            val q = q0 * (1 / qNorm)
            val fromAngle = a.angle(q)
            if (abs(fromAngle + q.angle(b) - angle) < 1e-10) {
                // This arc already has a unique nearest point. Its endpoints do not
                // represent alternative passes merely because GPS uncertainty is large.
                offer(q, offset + fromAngle.coerceIn(0.0, angle) * R)
                return offset + angle * R
            }
            // If the opposite direction (the distance maximum) is outside the arc too,
            // distance is monotone across the arc: only the nearer endpoint is a minimum.
            // Keeping the farther endpoint here could falsely suppress progress on a short leg.
            val farthest = q * -1.0
            if (abs(a.angle(farthest) + farthest.angle(b) - angle) >= 1e-10) {
                if (pos.angle(a) <= pos.angle(b)) offer(a, offset)
                else offer(b, offset + angle * R)
                return offset + angle * R
            }
        }
    }
    // Keep both minima when the arc contains the distance maximum, or the whole arc is equidistant.
    offer(a, offset)
    offer(b, offset + angle * R)
    return offset + angle * R
}
