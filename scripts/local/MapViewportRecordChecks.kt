package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.ui.map.OnlineMapProjection

fun main() {
    var count = 0
    fun test(name: String, body: () -> Unit) { body(); count++; println("PASS $name") }
    val a = MapViewport(PlaceCoordinates(55.0, 37.0), 12, 45f)
    val b = MapViewport(PlaceCoordinates(-90.0, 180.0), 22, -45f)
    val raw = requireNotNull(MapViewportRecord.encode("a", a))
    test("round trip") { check(MapViewportRecord.decode("a", raw) == a) }
    test("separate maps including online") {
        val key = requireNotNull(mapViewportStorageKey(false, "a"))
        val all = raw + requireNotNull(MapViewportRecord.encode(key, b))
        check(MapViewportRecord.decode("a", all) == a)
        check(MapViewportRecord.decode(key, all) == b)
    }
    test("legacy missing rotation defaults north") {
        check(MapViewportRecord.decode("a", raw - "viewport.a.rotation") == a.copy(rotationDegrees = 0f))
    }
    test("malformed fields rejected") {
        check(MapViewportRecord.decode("a", raw + ("viewport.a.lat" to 55)) == null)
        check(MapViewportRecord.decode("a", raw + ("viewport.a.zoom" to "12")) == null)
        check(MapViewportRecord.decode("a", raw + ("viewport.a.rotation" to 45.0)) == null)
        check(MapViewportRecord.decode("a", raw - "viewport.a.lon") == null)
    }
    test("finite coordinate and zoom bounds") {
        listOf(a.copy(center = PlaceCoordinates(Double.NaN, 0.0)),
            a.copy(center = PlaceCoordinates(90.1, 0.0)),
            a.copy(center = PlaceCoordinates(0.0, -180.1)),
            a.copy(zoom = -1), a.copy(zoom = 23),
            a.copy(rotationDegrees = Float.POSITIVE_INFINITY)).forEach {
            check(MapViewportRecord.encode("a", it) == null)
        }
        check(MapViewportRecord.decode("a", raw + ("viewport.a.lat" to "NaN")) == null)
        check(MapViewportRecord.decode("a", raw + ("viewport.a.zoom" to 23)) == null)
    }
    test("corrupt coordinates do not round into the valid range") {
        check(MapViewportRecord.decode("a", raw + ("viewport.a.lat" to "90.00000000000000001")) == null)
        check(MapViewportRecord.decode("a", raw + ("viewport.a.lon" to "-180.00000000000000001")) == null)
        check(MapViewportRecord.decode("a", raw + ("viewport.a.lat" to "1e-400")) == null)
        check(MapViewportRecord.decode("a", raw + ("viewport.a.lat" to "0x1.0p0")) == null)
    }
    test("scientific notation and signed zero round trip exactly") {
        listOf(Double.MIN_VALUE, -0.0, 1e-200, -90.0, 90.0).forEach { latitude ->
            val viewport = a.copy(center = PlaceCoordinates(latitude, -180.0))
            val restored = requireNotNull(MapViewportRecord.decode("a", requireNotNull(MapViewportRecord.encode("a", viewport))))
            check(restored.center.latitude.toRawBits() == latitude.toRawBits())
        }
    }
    test("sampled finite coordinate pairs remain bit-identical") {
        val random = kotlin.random.Random(1301)
        var verified = 0
        repeat(30_000) {
            val latitude = Double.fromBits(random.nextLong())
            val longitude = Double.fromBits(random.nextLong())
            if (latitude in -90.0..90.0 && longitude in -180.0..180.0) {
                val camera = a.copy(center = PlaceCoordinates(latitude, longitude))
                val restored = requireNotNull(MapViewportRecord.decode("a", requireNotNull(MapViewportRecord.encode("a", camera))))
                check(restored.center.latitude.toRawBits() == latitude.toRawBits())
                check(restored.center.longitude.toRawBits() == longitude.toRawBits())
                verified++
            }
        }
        check(verified >= 7_000)
        println("Round-trip pairs: $verified")
    }
    test("blank keys rejected") {
        check(MapViewportRecord.encode(" ", a) == null)
        check(MapViewportRecord.decode("", raw) == null)
    }
    test("polar antimeridian and online camera limits") {
        check(MapViewportRecord.decode("b", requireNotNull(MapViewportRecord.encode("b", b))) == b)
        check(onlineMapViewport(b) == b.copy(zoom = 19, rotationDegrees = 0f))
    }
    test("online first view frames Russia across the date line without user context") {
        val russiaOverview = MapViewport(PlaceCoordinates(70.0, 105.5), 1)
        val contextCenter = PlaceCoordinates(59.9343, 30.3351)
        check(initialOnlineMapViewport(null, null, null) == russiaOverview)
        val center = OnlineMapProjection.project(russiaOverview.center.latitude, russiaOverview.center.longitude, 1)
        for ((lat, lon) in listOf(41.0 to 19.5, 82.2 to -168.5)) {
            val edge = OnlineMapProjection.relative(OnlineMapProjection.project(lat, lon, 1), center, 1)
            check(kotlin.math.abs(edge.x) < 144 && kotlin.math.abs(edge.y) < 120)
        }
        check(initialOnlineMapViewport(null, null, contextCenter) == MapViewport(contextCenter, 14))
        check(initialOnlineMapViewport(null, a, contextCenter) == onlineMapViewport(a))
        check(initialOnlineMapViewport(b, a, contextCenter) == onlineMapViewport(b))
    }
    println("Map viewport record: $count scenarios passed")
}
