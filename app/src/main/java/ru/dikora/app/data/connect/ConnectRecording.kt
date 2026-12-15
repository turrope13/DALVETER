package ru.dikora.app.data.connect

import java.time.Duration
import java.time.Instant

const val CONNECT_RECORDING_MAX_POINTS = 1000
private const val DISPLAY_MAX_POINTS = 120

/** Complete, bounded GPX after each committed sample; never record imported/demo fixes. */
class ConnectLiveRecorder(private val store: ConnectStore, private val sessionId: String, dogs: Set<String>) {
    init { require(sessionId.matches(Regex("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}"))); require(dogs.size in 1..50 && dogs.all { it.matches(Regex("[A-Za-z0-9-]{1,64}")) }) }
    private val allowed=dogs.toSet()
    private val tracks=mutableMapOf<String, DogTrack>()
    private val gaps=mutableSetOf<String>()
    private val failures=mutableSetOf<String>()
    data class Result(val trails: Map<String,List<List<ConnectPoint>>>, val failedDogs: Set<String>, val fullDogs: Set<String>)
    /** Single IO owner; preserve loss detected by the independent freshness ticker. */
    fun markGaps(dogIds: Set<String>) { gaps.addAll(dogIds.intersect(allowed)) }
    /** Single IO owner; once persistence fails, stop recording that dog for this session. */
    fun observe(samples: Map<String,TelemetrySnapshot?>, now: Instant, checkActive: () -> Unit = {}): Result {
        for (dog in allowed) {
            checkActive()
            if(dog in failures) continue
            val sample=samples[dog]
            val fix=sample?.fix
            if(sample==null || fix==null || fix.dogId!=dog || fix.kind!=FeedKind.LIVE || !sample.sourceOpen || sample.status!=FixStatus.FRESH || fix.status(now)!=FixStatus.FRESH) { gaps.add(dog); continue }
            val point=fix.point
            val t=point.time ?: continue
            val old=tracks[dog]
            val before=old?.lastPoint?.time
            if(before!=null && !t.isAfter(before)) continue
            if(old!=null && old.pointCount>=CONNECT_RECORDING_MAX_POINTS) continue
            val split=old==null || dog in gaps || before==null || Duration.between(before,t)>Duration.ofSeconds(30) || kotlin.math.abs(old.lastPoint.longitude-point.longitude)>180.0
            val segments=when {
                old==null -> listOf(listOf(point))
                split -> old.segments+listOf(listOf(point))
                else -> old.segments.dropLast(1)+listOf(old.segments.last()+point)
            }
            val next=DogTrack("DALVETER CONNECT · GPS",segments)
            try {
                store.writeLiveRecording(dog,sessionId,next,old?.pointCount ?: 0,checkActive)
                tracks[dog]=next; gaps.remove(dog)
            } catch(e: java.util.concurrent.CancellationException) { throw e } catch(_: Exception) { failures.add(dog) }
        }
        val trails=tracks.mapValues { (_, track) ->
            var remaining=DISPLAY_MAX_POINTS
            track.segments.asReversed().mapNotNull { segment ->
                if(remaining==0) null else segment.takeLast(remaining).also { remaining-=it.size }
            }.asReversed()
        }
        return Result(trails,failures.toSet(),tracks.filterValues { it.pointCount>=CONNECT_RECORDING_MAX_POINTS }.keys.toSet())
    }
}

internal fun encodeLiveGpx(track: DogTrack): ByteArray = buildString {
    append("<?xml version=\"1.0\" encoding=\"UTF-8\"?><gpx xmlns=\"http://www.topografix.com/GPX/1/1\" version=\"1.1\" creator=\"DALVETER\"><trk><name>DALVETER CONNECT · GPS</name>")
    for (segment in track.segments) {
        append("<trkseg>")
        for(p in segment) {
            append("<trkpt lat=\"").append(p.latitude).append("\" lon=\"").append(p.longitude).append("\"><time>").append(requireNotNull(p.time)).append("</time></trkpt>")
        }
        append("</trkseg>")
    }
    append("</trk></gpx>")
}.toByteArray(Charsets.UTF_8)
