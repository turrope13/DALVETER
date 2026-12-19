package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates

fun main() {
    val box = OfflineMapCoverage(50.0, 170.0, 60.0, 180.0)
    val center = PlaceCoordinates(55.0, 175.0)
    val edge = PlaceCoordinates(55.0, -180.0)
    val tests = listOf<Pair<String, () -> Boolean>>(
        "foreign start and excessive zoom" to { mapVerificationProbe(box, PlaceCoordinates(0.0, 0.0), 22, 6, 12) == MapProbe(center, 12) },
        "dateline representation and minimum zoom" to { mapVerificationProbe(box, edge, 2, 6, 12) == MapProbe(edge.copy(longitude = 180.0), 6) },
        "missing startup hints" to { mapVerificationProbe(box, null, null, 6, 12) == MapProbe(center, 9) },
        "renderer limits intersect header range" to { mapVerificationProbe(box, null, null, 20, 26) == MapProbe(center, 21) },
        "impossible zoom interval is not probed" to { mapVerificationProbe(box, null, 20, 23, 26) == null },
        "invalid geographic bounds are not probed" to { mapVerificationProbe(box.copy(minLatitude = 91.0), null, 10, 6, 12) == null },
        "wrapping Pacific probe stays on the covered arc" to {
            val wrap = OfflineMapCoverage(64.0, 170.0, 68.0, -170.0)
            val probe = mapVerificationProbe(wrap, PlaceCoordinates(0.0, 0.0), null, 6, 12)
            probe != null && kotlin.math.abs(probe.point.longitude) == 180.0 && wrap.contains(probe.point.latitude, probe.point.longitude)
        }
    )
    var passed = 0
    tests.forEach { (name, check) ->
        if (check()) { passed++; println("PASS $name") } else println("FAIL $name")
    }
    println("Mapsforge verification probe: ${passed}/${tests.size}")
    check(passed == tests.size)
}
