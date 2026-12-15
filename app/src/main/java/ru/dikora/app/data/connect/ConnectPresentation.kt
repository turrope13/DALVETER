package ru.dikora.app.data.connect

import kotlin.math.cos

/** UI-only geometry. Original GPX and statistics remain untouched. */
const val CONNECT_PREVIEW_MAX_POINTS = 2000
data class PreviewPoint(val x: Double, val y: Double)
data class ConnectPreview(val origin: ConnectPoint, val factor: Double,
    val segments: List<List<PreviewPoint>>, val minX: Double, val maxX: Double,
    val minY: Double, val maxY: Double, val originalPoints: Int, val drawnPoints: Int) {
    fun project(point: ConnectPoint) = PreviewPoint(wrappedLongitude(point.longitude-origin.longitude)*factor, point.latitude-origin.latitude)
}
private fun wrappedLongitude(delta: Double): Double = ((delta+540)%360)-180

/** Evenly sample indices, without joining distinct segments or longitude projection jumps. */
fun buildConnectPreview(track: DogTrack, budget: Int = CONNECT_PREVIEW_MAX_POINTS, checkActive: () -> Unit = {}): ConnectPreview {
    require(budget in 2..CONNECT_PREVIEW_MAX_POINTS)
    val origin = track.segments.first().first()
    val factor = cos(Math.toRadians(origin.latitude)).coerceAtLeast(.0001)
    val total = track.pointCount
    val count = minOf(total,budget)
    fun sampleIndex(i: Int) = if(count==1) 0 else (i.toLong()*(total-1)/(count-1)).toInt()
    var selected=0; var global=0
    var minX=0.0; var maxX=0.0; var minY=0.0; var maxY=0.0
    val segments=mutableListOf<List<PreviewPoint>>()
    for(segment in track.segments) {
        var drawn=mutableListOf<PreviewPoint>()
        var prev: PreviewPoint?=null
        for(point in segment) {
            if(global%256==0) checkActive()
            val p=PreviewPoint(wrappedLongitude(point.longitude-origin.longitude)*factor,point.latitude-origin.latitude)
            minX=minOf(minX,p.x);maxX=maxOf(maxX,p.x);minY=minOf(minY,p.y);maxY=maxOf(maxY,p.y)
            val prior=prev
            if(prior!=null && kotlin.math.abs(p.x-prior.x)>180*factor) {
                if(drawn.isNotEmpty()) segments.add(drawn)
                drawn=mutableListOf()
            }
            if(selected<count && global==sampleIndex(selected)) {
                // Also break a sampled edge if its endpoints cross the projection seam.
                if(drawn.lastOrNull()?.let { kotlin.math.abs(p.x-it.x)>180*factor }==true) {segments.add(drawn);drawn=mutableListOf()}
                drawn.add(p);selected++
            }
            prev=p;global++
        }
        if(drawn.isNotEmpty()) segments.add(drawn)
    }
    checkActive()
    return ConnectPreview(origin,factor,segments,minX,maxX,minY,maxY,total,selected)
}

/** Preserve source ordering and selected ID; filtering changes only the visible page. */
fun filterConnectProfiles(profiles: List<DogProfile>, query: String): List<DogProfile> {
    val terms=query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return profiles.filter { dog -> terms.all { term -> listOf(dog.name,dog.model,dog.family.label).any { it.contains(term,ignoreCase=true) } } }
}
