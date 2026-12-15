package ru.dikora.app.data.connect

import java.time.Instant
import java.time.Duration
import java.util.UUID
import java.util.ArrayDeque

/** In-memory ingress; only a future trusted local adapter may open a live session. */
class ConnectTelemetry(private val staleSeconds: Long = 30, private val maxHistory: Int = 1000) {
    init { require(staleSeconds in 1..86400 && maxHistory in 1..10000) }
    private data class Session(val token: String, val kind: FeedKind, val dogIds: Set<String>)
    private val sessions = mutableMapOf<String, Session>()
    private data class FeedKey(val dogId: String, val kind: FeedKind)
    private val latest = mutableMapOf<FeedKey, Pair<String, DogFix>>()
    private val history = mutableMapOf<FeedKey, ArrayDeque<DogFix>>()
    private val watermarks = mutableMapOf<FeedKey, Instant>()
    @Synchronized fun open(sourceId: String, kind: FeedKind, dogs: Set<String>): String {
        require(sourceId.matches(Regex("[A-Za-z0-9_-]{1,80}")) && kind != FeedKind.IMPORTED)
        require(dogs.size in 1..50 && dogs.all { it.matches(Regex("[A-Za-z0-9-]{1,64}")) })
        require(sourceId !in sessions && sessions.size < 50)
        require(sessions.values.none { s -> s.dogIds.any { it in dogs } }) { "Dog already assigned to an active source" }
        require((history.keys.map { it.dogId } + sessions.values.flatMap { it.dogIds } + dogs).toSet().size <= 50)
        val token=UUID.randomUUID().toString(); sessions[sourceId]=Session(token,kind,dogs.toSet()); return token
    }
    @Synchronized fun close(sourceId: String, token: String): Boolean {
        val session=sessions[sourceId] ?: return false
        if(session.token!=token) return false
        sessions.remove(sourceId); return true
    }
    @Synchronized fun ingest(sourceId: String, token: String, fix: DogFix, now: Instant): Boolean {
        val s=sessions[sourceId] ?: return false
        if(s.token!=token || fix.kind!=s.kind || fix.dogId !in s.dogIds) return false
        val t=fix.point.time ?: return false
        if(t.isAfter(now) || t.isBefore(now.minusSeconds(staleSeconds))) return false
        val key=FeedKey(fix.dogId, fix.kind)
        if(watermarks[key]?.let { !t.isAfter(it) }==true) return false
        watermarks[key]=t
        latest[key]=s.token to fix
        val q=history.getOrPut(key){ArrayDeque()}; q.addLast(fix); while(q.size>maxHistory) q.removeFirst()
        return true
    }
    /** Prefer real observations even after disconnection. Demo is accessible explicitly. */
    @Synchronized fun snapshot(dogId: String, now: Instant, kind: FeedKind? = null): TelemetrySnapshot? {
        val key=FeedKey(dogId, kind ?: preferredKind(dogId))
        val (token,fix)=latest[key] ?: return null
        val connected=sessions.values.any { it.token==token }
        val status=fix.status(now,staleSeconds)
        return TelemetrySnapshot(fix,if(!connected && status==FixStatus.FRESH) FixStatus.STALE else status,connected)
    }
    private fun preferredKind(dogId: String): FeedKind =
        if (FeedKey(dogId,FeedKind.LIVE) in latest) FeedKind.LIVE else FeedKind.DEMO
    @Synchronized fun history(dogId: String, kind: FeedKind? = null): List<DogFix> =
        history[FeedKey(dogId,kind ?: preferredKind(dogId))]?.toList().orEmpty()
    @Synchronized fun forget(dogId: String) {
        require(sessions.values.none { dogId in it.dogIds })
        FeedKind.entries.forEach { kind ->
            val key=FeedKey(dogId,kind); latest.remove(key); history.remove(key); watermarks.remove(key)
        }
    }
}
data class TelemetrySnapshot(val fix: DogFix, val status: FixStatus, val sourceOpen: Boolean)

/** A zone reports a transition only on two distinct fresh live samples. Uncertainty is not an exit. */
data class ConnectZone(val id: String, val center: ConnectPoint, val radiusMeters: Double, val hysteresisMeters: Double = 10.0) {
    init { require(id.isNotBlank() && id.length<=80 && radiusMeters.isFinite() && radiusMeters in 20.0..50000.0 && hysteresisMeters.isFinite() && hysteresisMeters in 0.0..radiusMeters/2) }
}
enum class ZoneSide { INSIDE, OUTSIDE }
data class ZoneTransition(val dogId: String, val zoneId: String, val side: ZoneSide, val time: Instant)
class ZoneMonitor(private val zone: ConnectZone, private val dogId: String, private val maxGapSeconds: Long = 30) {
    init { require(maxGapSeconds in 1..86400) }
    private var confirmed: ZoneSide?=null; private var candidate: ZoneSide?=null; private var last: Instant?=null
    fun reset() { confirmed=null; candidate=null; last=null }
    fun observe(snapshot: TelemetrySnapshot, now: Instant, accuracyMeters: Double?): ZoneTransition? {
        val fix=snapshot.fix; val t=fix.point.time ?: return null
        if(fix.dogId!=dogId || fix.kind!=FeedKind.LIVE) return null
        if(snapshot.status!=FixStatus.FRESH || !snapshot.sourceOpen || fix.status(now,maxGapSeconds)!=FixStatus.FRESH) { reset(); return null }
        val prev=last; if(prev!=null && !t.isAfter(prev)) return null
        if(prev!=null && Duration.between(prev,t)>Duration.ofSeconds(maxGapSeconds)) { confirmed=null; candidate=null }; last=t
        if(accuracyMeters==null || !accuracyMeters.isFinite() || accuracyMeters<0) { candidate=null; return null }
        val d=distanceMeters(zone.center,fix.point); val margin=zone.hysteresisMeters+accuracyMeters
        val side=when { d+margin<zone.radiusMeters -> ZoneSide.INSIDE; d-margin>zone.radiusMeters -> ZoneSide.OUTSIDE; else -> null }
        if(side==null || side==confirmed) {candidate=null; return null}
        if(candidate!=side) {candidate=side; return null}
        val before=confirmed; confirmed=side; candidate=null
        return if(before==null) null else ZoneTransition(dogId,zone.id,side,t)
    }
}
