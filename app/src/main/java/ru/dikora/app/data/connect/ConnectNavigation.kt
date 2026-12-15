package ru.dikora.app.data.connect

import java.time.Duration
import java.time.Instant

/** Most recent timestamp, not file import order. If no time exists, use the last point in file order. */
data class HistoricalDogPosition(val dog: DogProfile, val point: ConnectPoint, val sessionKey: String)
fun latestHistoricalPosition(dog: DogProfile, entries: List<ConnectHistoryEntry>, notAfter: Instant? = null): HistoricalDogPosition? {
    var latest: HistoricalDogPosition? = null
    var fallback: HistoricalDogPosition? = null
    for (entry in entries) for (track in entry.tracks) for (segment in track.segments) for (point in segment) {
        if (notAfter != null && point.time?.isAfter(notAfter) == true) continue
        val p = HistoricalDogPosition(dog, point, entry.key)
        fallback = p
        val time = point.time ?: continue
        val previous = latest?.point?.time
        if (previous == null || !time.isBefore(previous)) latest = p
    }
    return latest ?: fallback
}

data class ConnectHistoryStatistics(val points: Int, val segments: Int, val distanceMeters: Double,
    val timedDistanceMeters: Double, val timedSeconds: Double, val timedEdges: Int, val totalEdges: Int) {
    val meanTimedSpeedKmh: Double? get() = if (timedSeconds > 0) timedDistanceMeters / timedSeconds * 3.6 else null
}
/** Sum only within segments; only strictly increasing timestamp pairs contribute to speed. */
fun historyStatistics(tracks: List<DogTrack>): ConnectHistoryStatistics {
    var points = 0; var segments = 0; var distance = 0.0; var timedDistance = 0.0
    var seconds = 0.0; var timedEdges = 0; var edges = 0
    tracks.forEach { track -> track.segments.forEach { segment ->
        segments++; points += segment.size
        for (i in 1 until segment.size) {
            val a = segment[i-1]; val b = segment[i]; val meters = distanceMeters(a,b)
            distance += meters; edges++
            val start = a.time; val end = b.time
            if (start != null && end != null && end.isAfter(start)) {
                val duration = Duration.between(start,end)
                seconds += duration.seconds.toDouble() + duration.nano / 1e9
                timedDistance += meters; timedEdges++
            }
        }
    } }
    return ConnectHistoryStatistics(points,segments,distance,timedDistance,seconds,timedEdges,edges)
}

/** Indexed playback follows file order, never interpolates across missing points or segments. */
class ConnectPlayback(track: DogTrack) {
    data class Frame(val point: ConnectPoint, val segmentIndex: Int, val pointIndex: Int)
    private val ends = IntArray(track.segments.size).also { ends ->
        var total = 0
        track.segments.forEachIndexed { index, segment -> total = Math.addExact(total, segment.size); ends[index] = total }
    }
    private val segments = track.segments
    val size get() = ends.last()
    fun frame(index: Int): Frame {
        val target = index.coerceIn(0, size - 1)
        val found = ends.binarySearch(target + 1)
        val segment = if (found >= 0) found else -found - 1
        val local = target - (if (segment == 0) 0 else ends[segment - 1])
        return Frame(segments[segment][local], segment, local)
    }
    fun next(index: Int, step: Int = 1): Int { require(step > 0); return (index.coerceIn(0,size-1).toLong()+step).coerceAtMost((size-1).toLong()).toInt() }
}

data class HistoricalSearchVector(val meters: Double, val trueBearing: Double?, val originTime: Instant?, val targetTime: Instant?)
fun historicalSearchVector(origin: ConnectPoint, target: ConnectPoint) =
    HistoricalSearchVector(distanceMeters(origin,target), bearingDegrees(origin,target), origin.time,target.time)
