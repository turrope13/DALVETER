package ru.dalveter.map

import java.io.ByteArrayInputStream
import java.time.Instant
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

/** Imported routes are not GPS fixes: absent timestamps/elevation stay absent. */
data class RoutePoint(val coordinate: Coordinate, val elevation: Double? = null, val timeMillis: Long? = null) {
    init { require(elevation == null || elevation.isFinite()) }
}
data class RoutePath(val segments: List<List<RoutePoint>>) {
    init { require(segments.isNotEmpty() && segments.all { it.isNotEmpty() } && segments.sumOf { it.size } <= 20_000) }
    val distanceMeters get() = segments.sumOf { Geodesy.pathLengthMeters(it.map(RoutePoint::coordinate)) }
    val elevationGainMeters get() = segments.sumOf { s -> s.zipWithNext().sumOf { (a,b) -> if (a.elevation != null && b.elevation != null) maxOf(0.0,b.elevation-a.elevation) else 0.0 } }
    fun reversed() = RoutePath(segments.asReversed().map { it.asReversed() })
}
object GpxReader {
    fun parse(bytes: ByteArray): RoutePath {
        require(bytes.size in 1..5_000_000) { "GPX size limit" }
        val factory = SAXParserFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        }
        val segments = mutableListOf<List<RoutePoint>>()
        val stack = mutableListOf<String>()
        var rootUri = ""
        var current: MutableList<RoutePoint>? = null
        var coordinate: Coordinate? = null
        var elevation: Double? = null; var time: Long? = null
        var count = 0; val content = StringBuilder()
        val handler = object : DefaultHandler() {
            override fun startElement(uri: String, local: String, q: String, a: Attributes) {
                val parent = stack.lastOrNull(); if (stack.isEmpty()) rootUri = uri
                stack.add(if (uri == rootUri) local else "#foreign")
                require(stack.size <= 64)
                if (stack.size == 1) require(local == "gpx" && uri in setOf("", "http://www.topografix.com/GPX/1/1", "http://www.topografix.com/GPX/1/0"))
                if (stack == listOf("gpx","trk","trkseg") || stack == listOf("gpx","rte")) current = mutableListOf()
                if ((stack == listOf("gpx","trk","trkseg","trkpt") || stack == listOf("gpx","rte","rtept"))) {
                    require(++count <= 20_000)
                    coordinate = Coordinate(a.getValue("lat").toDouble(), a.getValue("lon").toDouble()); elevation = null; time = null
                }
                if (coordinate != null && parent in setOf("trkpt","rtept") && stack.last() in setOf("ele","time")) content.setLength(0)
            }
            override fun characters(ch: CharArray, start: Int, length: Int) {
                if (coordinate != null && stack.lastOrNull() in setOf("ele","time")) { require(content.length + length <= 128); content.append(ch,start,length) }
            }
            override fun endElement(uri: String, local: String, q: String) {
                if (coordinate != null && stack.dropLast(1).lastOrNull() in setOf("trkpt","rtept")) {
                    if (stack.last() == "ele") elevation = content.toString().trim().toDouble().also { require(it.isFinite()) }
                    if (stack.last() == "time") time = Instant.parse(content.toString().trim()).toEpochMilli()
                }
                if (coordinate != null && (stack == listOf("gpx","trk","trkseg","trkpt") || stack == listOf("gpx","rte","rtept"))) { current!!.add(RoutePoint(coordinate!!,elevation,time)); coordinate = null }
                if (stack == listOf("gpx","trk","trkseg") || stack == listOf("gpx","rte")) { current?.takeIf { it.isNotEmpty() }?.let { segments.add(it.toList()) }; current = null }
                stack.removeAt(stack.lastIndex)
            }
        }
        factory.newSAXParser().parse(ByteArrayInputStream(bytes), handler)
        return RoutePath(segments)
    }
}
