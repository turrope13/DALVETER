package ru.dikora.app.data.connect

import java.time.Instant
import kotlin.math.*

enum class DeviceFamily(val label: String) { GARMIN("Garmin"), OTHER("Другой GPS-ошейник") }
data class DogProfile(val id: String, val name: String, val family: DeviceFamily, val model: String) {
    init { require(id.matches(Regex("[a-zA-Z0-9-]{1,64}"))); require(name.isNotBlank() && name.length <= 80); require(model.length <= 80) }
}
data class ConnectPoint(val latitude: Double, val longitude: Double, val time: Instant? = null) {
    init { require(latitude.isFinite() && latitude in -90.0..90.0 && longitude.isFinite() && longitude in -180.0..180.0) }
}
data class DogTrack(val name: String, val segments: List<List<ConnectPoint>>) {
    init { require(name.length <= 256 && segments.isNotEmpty() && segments.all { it.isNotEmpty() }) }
    val pointCount get() = segments.sumOf { it.size }
    val lastPoint get() = segments.last().last()
    val distanceMeters get() = segments.sumOf { segment -> segment.zipWithNext().sumOf { (a,b) -> distanceMeters(a,b) } }
}
fun distanceMeters(a: ConnectPoint, b: ConnectPoint): Double {
    val dLat = Math.toRadians(b.latitude-a.latitude); val dLon = Math.toRadians(b.longitude-a.longitude)
    val h = sin(dLat/2).pow(2) + cos(Math.toRadians(a.latitude))*cos(Math.toRadians(b.latitude))*sin(dLon/2).pow(2)
    return 6371008.8 * 2 * asin(sqrt(h.coerceIn(0.0,1.0)))
}
fun bearingDegrees(a: ConnectPoint, b: ConnectPoint): Double? {
    if (distanceMeters(a,b) < 0.01) return null
    val p = Math.toRadians(a.latitude); val q = Math.toRadians(b.latitude); val d = Math.toRadians(b.longitude-a.longitude)
    return (Math.toDegrees(atan2(sin(d)*cos(q),cos(p)*sin(q)-sin(p)*cos(q)*cos(d)))+360)%360
}
enum class FeedKind { IMPORTED, LIVE, DEMO }
enum class FixStatus { HISTORICAL, DEMO, FRESH, STALE, UNKNOWN }
data class DogFix(val dogId: String, val point: ConnectPoint, val kind: FeedKind, val batteryPercent: Int? = null) {
    init { require(batteryPercent == null || batteryPercent in 0..100) }
    fun status(now: Instant, staleSeconds: Long = 30): FixStatus {
        require(staleSeconds in 1..86400)
        if (kind == FeedKind.IMPORTED) return FixStatus.HISTORICAL
        if (kind == FeedKind.DEMO) return FixStatus.DEMO
        val t = point.time ?: return FixStatus.UNKNOWN
        if (t.isAfter(now)) return FixStatus.UNKNOWN
        return if (t.isBefore(now.minusSeconds(staleSeconds))) FixStatus.STALE else FixStatus.FRESH
    }
}
/** Boundary for future documented hardware transports. No provider is registered as live yet. */
interface DogFixSource { val sourceId: String; fun start(onFix: (DogFix) -> Unit); fun stop() }
