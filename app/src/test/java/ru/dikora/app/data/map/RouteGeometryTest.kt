package ru.dikora.app.data.map

import javax.xml.parsers.DocumentBuilderFactory
import ru.dikora.app.data.PlaceCoordinates
import org.junit.Assert.*
import org.junit.Test

class RouteGeometryTest {
    private val a = RouteStop("a", "Start", PlaceCoordinates(0.0,0.0))
    private val b = RouteStop("b", "Stop", PlaceCoordinates(0.0,1.0))
    @Test fun returnLegIsIncluded() {
        val route = calculateRouteGeometry(listOf(a,b), true)
        assertEquals(2, route.segments.size)
        assertEquals(222390.0, route.completeMeters!!, 2.0)
    }
    @Test fun missingStopDoesNotCreateShortcut() {
        val route = calculateRouteGeometry(listOf(a,RouteStop("x","Unknown",null),b))
        assertNull(route.completeMeters)
        assertEquals(0.0, route.knownMeters, 0.0)
        assertEquals(listOf("x"), route.invalidStopIds)
    }
    @Test fun duplicateIdentityIsAmbiguous() {
        assertNull(calculateRouteGeometry(listOf(a,b,a)).completeMeters)
    }
    @Test fun invalidCoordinatesAndRepeatedIdsDoNotBridgeSegments() {
        val invalid = RouteStop("bad", "Invalid", PlaceCoordinates(Double.NaN, 0.0))
        val route = calculateRouteGeometry(listOf(a, invalid, b, a))
        assertEquals(listOf("a", "bad"), route.invalidStopIds)
        assertTrue(route.segments.all { it.geometry == null })
        assertNull(route.completeMeters)
    }
    @Test fun singleStopIsNotRoute() {
        assertNull(calculateRouteGeometry(listOf(a)).completeMeters)
    }
    @Test fun emptyAndSingleClosedRoutesStayIncomplete() {
        assertTrue(calculateRouteGeometry(emptyList(), true).segments.isEmpty())
        assertTrue(calculateRouteGeometry(listOf(a), true).segments.isEmpty())
    }
    @Test fun maximumClosedRoutePreservesEveryLegAndOrder() {
        val stops = (0 until 500).map { RouteStop(it.toString(), "", PlaceCoordinates(60.0, it * 0.001)) }
        val route = calculateRouteGeometry(java.util.LinkedList(stops), true)
        assertEquals(500, route.segments.size)
        assertEquals(stops.map { it.id }, route.segments.map { it.fromId })
        assertEquals(stops.drop(1).map { it.id } + stops.first().id, route.segments.map { it.toId })
        assertNotNull(route.completeMeters)
    }
    @Test fun gpxExportKeepsDistinctDatelineStopsWithoutMutatingSource() {
        val latitude = 65.125
        val stops = mutableListOf(
            RouteStop("stop-z-positive", "Яр & берег", PlaceCoordinates(latitude, 180.0)),
            RouteStop("stop-a-negative", "Бухта <мыс>", PlaceCoordinates(latitude, -180.0)),
        )
        val bytes = encodeRouteGpx("Две точки на антимеридиане", stops, returnToStart = false)
        val serializedLongitudes = Regex("<rtept\\b[^>]*\\blon=\"([^\"]+)\"")
            .findAll(bytes.decodeToString()).map { it.groupValues[1] }.toList()
        assertEquals(listOf("-180", "-180"), serializedLongitudes)

        val decoded = decodeRouteGpx(bytes)
        assertFalse(decoded.fromTrack)
        assertFalse(decoded.returnToStart)
        assertEquals(listOf(
            GpxRoutePoint("Яр & берег", PlaceCoordinates(latitude, -180.0)),
            GpxRoutePoint("Бухта <мыс>", PlaceCoordinates(latitude, -180.0)),
        ), decoded.points)

        assertEquals(listOf("stop-z-positive", "stop-a-negative"), stops.map { it.id })
        assertEquals(listOf(180.0, -180.0), stops.map { it.coordinates?.longitude })
    }

    @Test fun gpxDatelineClosureMarkerUsesExpandedNamespaceNotPrefix() {
        val namespace = "urn:dalveter:gpx:1"
        val title = "Замкнутый маршрут у антимеридиана"
        val source = listOf(
            RouteStop("a", "Старт", PlaceCoordinates(65.125, 180.0)),
            RouteStop("b", "Поворот", PlaceCoordinates(65.125, -180.0)),
        )
        val exported = encodeRouteGpx(title, source, returnToStart = true)
        val xml = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }.newDocumentBuilder().parse(exported.inputStream())
        val markers = xml.getElementsByTagNameNS(namespace, "returnToStart")
        assertEquals(1, markers.length)
        assertEquals("extensions", markers.item(0).parentNode.localName)

        val aliased = """<gpx xmlns="http://www.topografix.com/GPX/1/1" xmlns:seam="$namespace" version="1.1">
            <rte><name>$title</name><extensions><seam:returnToStart/></extensions>
            <rtept lat="65.125" lon="-180"><name>Старт</name></rtept>
            <rtept lat="65.125" lon="-180"><name>Поворот</name></rtept>
            <rtept lat="65.125" lon="-180"><name>Старт</name></rtept></rte></gpx>"""
        val expected = GpxRouteDraft(title, listOf(
            GpxRoutePoint("Старт", PlaceCoordinates(65.125, -180.0)),
            GpxRoutePoint("Поворот", PlaceCoordinates(65.125, -180.0)),
        ), fromTrack = false, returnToStart = true)
        assertEquals(expected, decodeRouteGpx(exported))
        assertEquals(expected, decodeRouteGpx(aliased.encodeToByteArray()))

        val foreignMarker = decodeRouteGpx(aliased.replace(namespace, "urn:fixture:other").encodeToByteArray())
        assertFalse(foreignMarker.returnToStart)
        assertEquals(expected.points + expected.points.first(), foreignMarker.points)
    }
}
