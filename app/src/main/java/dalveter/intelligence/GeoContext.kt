package dalveter.intelligence

import kotlin.math.*

/** WGS84 coordinates; calculations use a mean-radius sphere, not an ellipsoidal survey. */
data class GeoPoint(val latitude: Double, val longitude: Double) {
    init { require(latitude.isFinite() && latitude in -90.0..90.0 && longitude.isFinite() && longitude in -180.0..180.0) }
}
private data class Vec(val x: Double, val y: Double, val z: Double) {
    operator fun minus(b: Vec) = Vec(x-b.x,y-b.y,z-b.z)
    operator fun times(s: Double) = Vec(x*s,y*s,z*s)
    fun dot(b: Vec) = x*b.x+y*b.y+z*b.z
    fun cross(b: Vec) = Vec(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x)
    fun norm() = sqrt(dot(this))
    fun unit() = this*(1.0/norm())
    fun angle(b: Vec) = atan2(cross(b).norm(),dot(b))
}
private fun GeoPoint.vector(): Vec {
    val a=Math.toRadians(latitude); val b=Math.toRadians(longitude)
    return Vec(cos(a)*cos(b),cos(a)*sin(b),sin(a))
}
private const val EARTH_M = 6371008.8
object GeoMath {
    fun distanceMeters(a: GeoPoint,b: GeoPoint): Double = a.vector().angle(b.vector())*EARTH_M
}
private data class Segment(val a: Vec,val b: Vec,val normal: Vec,val angle: Double,val startMeters: Double)
data class RouteProjection(val segmentIndex: Int,val distanceMeters: Double,val alongMeters: Double,val routeMeters: Double,val ambiguous: Boolean)
/** Immutable, revisioned route geometry. No inferred trails, terrain or route safety. */
class GeoRoute(val id: String,val revision: Long,points: List<GeoPoint>) {
    val points: List<GeoPoint> = java.util.Collections.unmodifiableList(points.toList())
    private val segments: List<Segment>
    val lengthMeters: Double
    init {
        require(id.matches(Regex("[A-Za-z0-9._-]{1,128}")) && revision>=0 && this.points.size in 2..10001)
        var start=0.0
        segments=this.points.zipWithNext().map { (p,q) ->
            val a=p.vector(); val b=q.vector(); val angle=a.angle(b)
            // Sub-centimetre duplicates and near-antipodal arcs are not well-defined here.
            require(angle*EARTH_M>=0.01 && PI-angle>1e-8)
            Segment(a,b,a.cross(b).unit(),angle,start).also { start+=angle*EARTH_M }
        }
        lengthMeters=start
    }
    fun project(point: GeoPoint, ambiguityMeters: Double=0.0, progressSeparationMeters: Double=25.0): RouteProjection {
        require(ambiguityMeters.isFinite() && ambiguityMeters in 0.0..100000.0 && progressSeparationMeters.isFinite() && progressSeparationMeters in 0.01..100000.0)
        val p=point.vector()
        val candidates=segments.mapIndexed { i,s ->
            val da=p.angle(s.a); val db=p.angle(s.b)
            var distance=minOf(da,db); var along=if(da<=db) 0.0 else s.angle
            val flat=p-s.normal*p.dot(s.normal)
            if(flat.norm()>1e-12) {
                val foot=flat.unit()
                val offset=atan2(s.normal.dot(s.a.cross(foot)),s.a.dot(foot))
                if(offset>=-1e-12 && offset<=s.angle+1e-12) {
                    val d=p.angle(foot)
                    if(d<distance) { distance=d; along=offset.coerceIn(0.0,s.angle) }
                }
            }
            RouteProjection(i,distance*EARTH_M,s.startMeters+along*EARTH_M,lengthMeters,false)
        }
        val best=candidates.minWith(compareBy<RouteProjection>{it.distanceMeters}.thenBy{it.segmentIndex})
        val ambiguous=candidates.any { abs(it.alongMeters-best.alongMeters)>progressSeparationMeters && it.distanceMeters<=best.distanceMeters+ambiguityMeters+1e-6 }
        return best.copy(ambiguous=ambiguous)
    }
}
data class GeoFix(val point: GeoPoint,val accuracyMeters: Double?) {
    init { require(accuracyMeters==null || accuracyMeters.isFinite() && accuracyMeters in 0.0..100000.0) }
}
fun interface PositionSource { fun latest(): Observation<GeoFix>? }
data class GeoPolicy(val maxAgeSeconds: Long=60,val maxAccuracyMeters: Double=50.0,val corridorMeters: Double=100.0,val ambiguitySeparationMeters: Double=25.0) {
    init { require(maxAgeSeconds in 0..604800 && maxAccuracyMeters.isFinite() && maxAccuracyMeters in 0.0..100000.0 && corridorMeters.isFinite() && corridorMeters in 0.01..100000.0 && ambiguitySeparationMeters.isFinite() && ambiguitySeparationMeters in 0.01..100000.0) }
}
enum class GeoState { NO_ROUTE, NO_FIX, UNKNOWN_TIME, STALE, FUTURE, UNKNOWN_ACCURACY, LOW_ACCURACY, AMBIGUOUS, NEAR_PLANNED_LINE, POSSIBLE_DEVIATION, UNCERTAIN }
data class GeoAssessment(val routeId: String?,val routeRevision: Long?,val state: GeoState,val projection: RouteProjection?,val source: String?)
object GeoAdvisor {
    fun assess(route: GeoRoute?, observation: Observation<GeoFix>?, now: Long, policy: GeoPolicy=GeoPolicy()): GeoAssessment {
        require(now>=0)
        fun result(state: GeoState,p: RouteProjection?=null)=GeoAssessment(route?.id,route?.revision,state,p,observation?.source)
        if(route==null) return result(GeoState.NO_ROUTE)
        if(observation==null) return result(GeoState.NO_FIX)
        when(observation.freshness(now,policy.maxAgeSeconds)) {
            Freshness.UNKNOWN -> return result(GeoState.UNKNOWN_TIME)
            Freshness.STALE -> return result(GeoState.STALE)
            Freshness.FUTURE -> return result(GeoState.FUTURE)
            Freshness.FRESH -> Unit
        }
        val accuracy=observation.value.accuracyMeters ?: return result(GeoState.UNKNOWN_ACCURACY)
        if(accuracy>policy.maxAccuracyMeters) return result(GeoState.LOW_ACCURACY)
        val p=route.project(observation.value.point,minOf(100000.0,2*accuracy),policy.ambiguitySeparationMeters)
        val state=when {
            // Accuracy is a reported estimate, never a guaranteed error bound.
            p.distanceMeters-accuracy>policy.corridorMeters -> GeoState.POSSIBLE_DEVIATION
            p.ambiguous -> GeoState.AMBIGUOUS
            p.distanceMeters+accuracy<=policy.corridorMeters -> GeoState.NEAR_PLANNED_LINE
            else -> GeoState.UNCERTAIN
        }
        return result(state,p)
    }
    fun inspect(route: GeoRoute?,source: PositionSource,now: Long,policy: GeoPolicy=GeoPolicy()): GeoAssessment = assess(route,if(route==null) null else source.latest(),now,policy)
    fun notice(assessment: GeoAssessment): ReviewNotice {
        val (priority,message)=when(assessment.state) {
            GeoState.POSSIBLE_DEVIATION -> ReviewPriority.CHECK_NOW to "Возможно отклонение от линии плана. Сверьте положение и ориентиры; автоматического перенаправления нет."
            GeoState.NEAR_PLANNED_LINE -> ReviewPriority.INFORMATION to "Положение близко к линии плана по переданному измерению; это не подтверждает безопасность пути."
            GeoState.AMBIGUOUS -> ReviewPriority.VERIFY to "Несколько возможных участков маршрута. Пройденное расстояние не подтверждено."
            GeoState.NO_ROUTE -> ReviewPriority.VERIFY to "Геометрия маршрута не передана."
            else -> ReviewPriority.VERIFY to "Положение относительно плана не подтверждено: ${assessment.state}."
        }
        return ReviewNotice("geo:route",priority,message)
    }
}
/** Proximity is straight-line distance, not ETA or reachable distance. */
data class GeoWaypoint(val id: String,val point: GeoPoint) { init { require(id.matches(Regex("[A-Za-z0-9._-]{1,128}"))) } }
data class WaypointDistance(val id: String,val meters: Double)
object WaypointAdvisor {
    fun distances(fix: Observation<GeoFix>?,points: List<GeoWaypoint>,now: Long,policy: GeoPolicy=GeoPolicy()): List<WaypointDistance>? {
        require(now>=0 && points.size<=1000 && points.map{it.id}.distinct().size==points.size)
        if(fix==null || fix.freshness(now,policy.maxAgeSeconds)!=Freshness.FRESH || (fix.value.accuracyMeters?:Double.POSITIVE_INFINITY)>policy.maxAccuracyMeters) return null
        return points.map { WaypointDistance(it.id,GeoMath.distanceMeters(fix.value.point,it.point)) }.sortedWith(compareBy<WaypointDistance>{it.meters}.thenBy{it.id})
    }
}
