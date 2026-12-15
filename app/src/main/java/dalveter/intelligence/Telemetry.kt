package dalveter.intelligence

/** Only opaque local IDs; provider labels do not imply verified hardware compatibility. */
enum class DeviceKind { NAVIGATOR, COLLAR, PHONE, OTHER }
data class TrackedDevice(val id: String, val kind: DeviceKind) {
    init { require(id.matches(Regex("[A-Za-z0-9._-]{1,128}"))) }
}
class DeviceRoster(devices: List<TrackedDevice>) {
    val devices: List<TrackedDevice> = java.util.Collections.unmodifiableList(devices.toList())
    init { require(this.devices.size<=256 && this.devices.map { it.id }.distinct().size==this.devices.size) }
}
data class DeviceTelemetry(val deviceId: String, val position: Observation<GeoFix>?=null, val battery: Observation<Int>?=null) {
    init { require(deviceId.matches(Regex("[A-Za-z0-9._-]{1,128}")) && (position!=null || battery!=null)); require(battery==null || battery.value in 0..100) }
}
/** Caller-owned transport. Implementations must not block indefinitely. */
fun interface TelemetrySource { fun snapshot(): List<DeviceTelemetry> }
class TelemetryFeed(val id: String, val source: TelemetrySource) {
    init { require(id.matches(Regex("[A-Za-z0-9._-]{1,64}"))) }
}
enum class FeedState { RECEIVED, EMPTY, FAILED, LIMIT_EXCEEDED }
data class FeedReport(val id: String,val state: FeedState)
data class TelemetryBatch(val readings: List<DeviceTelemetry>,val feeds: List<FeedReport>)
object TelemetryCollector {
    /** Sequential, synchronous, bounded output. No exception messages or coordinates in reports. */
    fun collect(feeds: List<TelemetryFeed>): TelemetryBatch {
        require(feeds.size<=32 && feeds.map { it.id }.distinct().size==feeds.size)
        val readings=mutableListOf<DeviceTelemetry>(); val reports=mutableListOf<FeedReport>()
        for(feed in feeds.sortedBy { it.id }) {
            val result=try { feed.source.snapshot() } catch(e: InterruptedException) { Thread.currentThread().interrupt(); throw e }
            catch(e: java.util.concurrent.CancellationException) { throw e }
            catch(e: Exception) { reports+=FeedReport(feed.id,FeedState.FAILED); continue }
            val state=when {
                result.isEmpty() -> FeedState.EMPTY
                result.size>2000-readings.size -> FeedState.LIMIT_EXCEEDED
                else -> { readings+=result; FeedState.RECEIVED }
            }
            reports+=FeedReport(feed.id,state)
        }
        return TelemetryBatch(readings.toList(),reports.toList())
    }
}
data class TrackingPolicy(val positionMaxAge: Long=120,val batteryMaxAge: Long=300,val maxAccuracyMeters: Double=100.0,val lowBatteryPercent: Int=20) {
    init { require(positionMaxAge in 0..604800 && batteryMaxAge in 0..604800 && maxAccuracyMeters.isFinite() && maxAccuracyMeters in 0.0..100000.0 && lowBatteryPercent in 0..100) }
}
enum class MetricState { MISSING, UNKNOWN_TIME, STALE, FUTURE, CONFLICT, UNKNOWN_ACCURACY, LOW_ACCURACY, FRESH }
data class Metric<T>(val state: MetricState,val observation: Observation<T>?)
private fun <T> resolveMetric(observations: List<Observation<T>>,now: Long,maxAge: Long): Metric<T> {
    if(observations.isEmpty()) return Metric(MetricState.MISSING,null)
    val fresh=observations.filter { it.freshness(now,maxAge)==Freshness.FRESH }
    if(fresh.isEmpty()) {
        val states=observations.map { it.freshness(now,maxAge) }
        return Metric(when { Freshness.FUTURE in states -> MetricState.FUTURE; Freshness.STALE in states -> MetricState.STALE; else -> MetricState.UNKNOWN_TIME },null)
    }
    val latest=fresh.maxOf { requireNotNull(it.observedEpochSeconds) }
    val candidates=fresh.filter { it.observedEpochSeconds==latest }
    if(candidates.map { it.value }.distinct().size!=1) return Metric(MetricState.CONFLICT,null)
    return Metric(MetricState.FRESH,candidates.minBy { it.source })
}
data class DeviceTrackingStatus(val device: TrackedDevice,val position: Metric<GeoFix>,val battery: Metric<Int>)
data class TrackingReview(val devices: List<DeviceTrackingStatus>,val ignoredUnknownCount: Int,val notices: List<ReviewNotice>)
object TrackingAdvisor {
    fun review(roster: DeviceRoster, readings: List<DeviceTelemetry>, now: Long, policy: TrackingPolicy=TrackingPolicy()): TrackingReview {
        require(now>=0 && readings.size<=2000)
        val byId=readings.groupBy { it.deviceId }; val ids=roster.devices.map { it.id }.toSet()
        val statuses=roster.devices.sortedBy { it.id }.map { device ->
            val group=byId[device.id].orEmpty()
            var position=resolveMetric(group.mapNotNull { it.position },now,policy.positionMaxAge)
            if(position.state==MetricState.FRESH) {
                val accuracy=position.observation?.value?.accuracyMeters
                if(accuracy==null) position=Metric(MetricState.UNKNOWN_ACCURACY,null)
                else if(accuracy>policy.maxAccuracyMeters) position=Metric(MetricState.LOW_ACCURACY,null)
            }
            DeviceTrackingStatus(device,position,resolveMetric(group.mapNotNull { it.battery },now,policy.batteryMaxAge))
        }
        val notices=statuses.flatMap { s ->
            val id=s.device.id
            val low=s.battery.observation?.value?.let { it<=policy.lowBatteryPercent } ?: false
            listOf(
                ReviewNotice("tracking:$id:position",if(s.position.state==MetricState.FRESH) ReviewPriority.INFORMATION else ReviewPriority.VERIFY,
                    if(s.position.state==MetricState.FRESH) "Получено актуальное измерение положения; оно не подтверждает связь или безопасность." else "Актуальное положение не подтверждено: ${s.position.state}."),
                ReviewNotice("tracking:$id:battery",if(s.battery.state!=MetricState.FRESH || low) ReviewPriority.VERIFY else ReviewPriority.INFORMATION,
                    when { s.battery.state!=MetricState.FRESH -> "Заряд не подтверждён: ${s.battery.state}."; low -> "Достигнут заданный порог заряда; проверьте питание."; else -> "Заряд по данным источника; автономность не подтверждена." })
            )
        }
        return TrackingReview(statuses,readings.count { it.deviceId !in ids },notices.sortedWith(compareBy<ReviewNotice> { it.priority.ordinal }.thenBy { it.key }))
    }
}

enum class MotionState { INSUFFICIENT, DIFFERENT_DEVICE, DIFFERENT_SOURCE, INVALID_TIME, STALE, LOW_ACCURACY, UNCERTAIN, DISPLACEMENT }
data class MotionEstimate(val state: MotionState,val straightLineMeters: Double?=null,val averageDisplacementMps: Double?=null)
object MotionAdvisor {
    /** Displacement between two fixes, not path length, direction of travel or live speed. */
    fun compare(earlier: DeviceTelemetry,later: DeviceTelemetry,now: Long,maxIntervalSeconds: Long=3600,policy: TrackingPolicy=TrackingPolicy()): MotionEstimate {
        require(now>=0 && maxIntervalSeconds in 1..604800)
        fun result(s: MotionState)=MotionEstimate(s)
        if(earlier.deviceId!=later.deviceId) return result(MotionState.DIFFERENT_DEVICE)
        val a=earlier.position ?: return result(MotionState.INSUFFICIENT)
        val b=later.position ?: return result(MotionState.INSUFFICIENT)
        if(a.source!=b.source) return result(MotionState.DIFFERENT_SOURCE)
        val t1=a.observedEpochSeconds ?: return result(MotionState.INVALID_TIME)
        val t2=b.observedEpochSeconds ?: return result(MotionState.INVALID_TIME)
        if(t1>=t2 || t2>now || t2-t1>maxIntervalSeconds) return result(MotionState.INVALID_TIME)
        if(b.freshness(now,policy.positionMaxAge)!=Freshness.FRESH) return result(MotionState.STALE)
        val e1=a.value.accuracyMeters ?: return result(MotionState.LOW_ACCURACY)
        val e2=b.value.accuracyMeters ?: return result(MotionState.LOW_ACCURACY)
        if(e1>policy.maxAccuracyMeters || e2>policy.maxAccuracyMeters) return result(MotionState.LOW_ACCURACY)
        val d=GeoMath.distanceMeters(a.value.point,b.value.point)
        if(d<=e1+e2) return result(MotionState.UNCERTAIN)
        return MotionEstimate(MotionState.DISPLACEMENT,d,d/(t2-t1))
    }
}
/** Relative straight-line range; caller must select both accepted contemporaneous fixes. */
object RelativeRange {
    fun meters(a: Metric<GeoFix>,b: Metric<GeoFix>,now: Long,maxAge: Long=120,maxSkew: Long=30,maxAccuracy: Double=100.0): Double? {
        require(now>=0 && maxAge in 0..604800 && maxSkew in 0..604800 && maxAccuracy.isFinite() && maxAccuracy in 0.0..100000.0)
        if(a.state!=MetricState.FRESH || b.state!=MetricState.FRESH) return null
        val x=a.observation ?: return null; val y=b.observation ?: return null
        if(x.freshness(now,maxAge)!=Freshness.FRESH || y.freshness(now,maxAge)!=Freshness.FRESH) return null
        if(kotlin.math.abs(requireNotNull(x.observedEpochSeconds)-requireNotNull(y.observedEpochSeconds))>maxSkew) return null
        val ax=x.value.accuracyMeters ?: return null; val ay=y.value.accuracyMeters ?: return null
        if(ax>maxAccuracy || ay>maxAccuracy) return null
        return GeoMath.distanceMeters(x.value.point,y.value.point)
    }
}
data class ConnectedReview(val context: UnifiedReview,val tracking: TrackingReview,val feeds: List<FeedReport>,val notices: List<ReviewNotice>)
object ConnectedContextAdvisor {
    fun review(snapshot: ContextSnapshot,roster: DeviceRoster,batch: TelemetryBatch,now: Long,profile: PlanningProfile=PlanningProfile(),geoPolicy: GeoPolicy=GeoPolicy(),trackingPolicy: TrackingPolicy=TrackingPolicy()): ConnectedReview {
        require(batch.feeds.size<=32 && batch.feeds.map { it.id }.distinct().size==batch.feeds.size && batch.feeds.all { it.id.matches(Regex("[A-Za-z0-9._-]{1,64}")) })
        val context=UnifiedContextAdvisor.review(snapshot,now,profile,geoPolicy)
        val tracking=TrackingAdvisor.review(roster,batch.readings,now,trackingPolicy)
        val feedNotices=batch.feeds.map { ReviewNotice("feed:${it.id}",if(it.state==FeedState.RECEIVED) ReviewPriority.INFORMATION else ReviewPriority.VERIFY,"Снимок источника: ${it.state}. Не состояние радиосвязи.") }
        return ConnectedReview(context,tracking,batch.feeds.toList(),(context.notices+tracking.notices+feedNotices).sortedWith(compareBy<ReviewNotice>{it.priority.ordinal}.thenBy{it.key}))
    }
}
