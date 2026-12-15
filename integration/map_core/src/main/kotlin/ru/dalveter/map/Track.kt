package ru.dalveter.map

import java.time.Instant

data class GpsFix(val coordinate: Coordinate, val timeMillis: Long, val accuracyMeters: Double) {
    init { require(timeMillis >= 0 && accuracyMeters.isFinite() && accuracyMeters >= 0) }
}
/** Immutable recorder. Never join separate recording sessions or rejected GPS gaps. */
data class TrackRecorder(val segments: List<List<GpsFix>> = emptyList(), val recording: Boolean = false) {
    fun start(): TrackRecorder = if (recording) this else copy(segments = segments.filter { it.isNotEmpty() } + listOf(emptyList()), recording = true)
    fun pause(): TrackRecorder = copy(recording = false)
    fun accept(fix: GpsFix): TrackRecorder {
        if (!recording || fix.accuracyMeters > 50 || segments.sumOf { it.size } >= 20_000) return this
        val last = segments.lastOrNull()?.lastOrNull()
        if (last != null && fix.timeMillis <= last.timeMillis) return this
        if (last != null && fix.timeMillis - last.timeMillis <= 120_000 && Geodesy.distanceMeters(last.coordinate, fix.coordinate) < maxOf(5.0, fix.accuracyMeters / 2)) return this
        val base = if (last != null && fix.timeMillis - last.timeMillis > 120_000) segments + listOf(emptyList()) else segments
        return copy(segments = base.dropLast(1) + listOf(base.last() + fix))
    }
    val distanceMeters: Double get() = segments.sumOf { Geodesy.pathLengthMeters(it.map(GpsFix::coordinate)) }
    fun gpx(): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?><gpx version=\"1.1\" creator=\"DALVETER\" xmlns=\"http://www.topografix.com/GPX/1/1\"><trk><name>DALVETER</name>")
        for (segment in segments.filter { it.isNotEmpty() }) {
            append("<trkseg>")
            for (p in segment) append("<trkpt lat=\"${p.coordinate.latitude}\" lon=\"${p.coordinate.longitude}\"><time>${Instant.ofEpochMilli(p.timeMillis)}</time></trkpt>")
            append("</trkseg>")
        }
        append("</trk></gpx>")
    }
}
data class DirectNavigation(val distanceMeters: Double, val trueBearingDegrees: Double?)
fun navigateTo(from: GpsFix, target: Waypoint): DirectNavigation = DirectNavigation(Geodesy.distanceMeters(from.coordinate, target.coordinate), Geodesy.initialBearingDegrees(from.coordinate, target.coordinate))
