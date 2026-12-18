package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates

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
    test("blank keys rejected") {
        check(MapViewportRecord.encode(" ", a) == null)
        check(MapViewportRecord.decode("", raw) == null)
    }
    test("polar antimeridian and online camera limits") {
        check(MapViewportRecord.decode("b", requireNotNull(MapViewportRecord.encode("b", b))) == b)
        check(onlineMapViewport(b) == b.copy(zoom = 19, rotationDegrees = 0f))
    }
    println("Map viewport record: $count scenarios passed")
}
