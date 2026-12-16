import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.*
fun main() {
    var passed = 0
    fun test(name: String, block: () -> Boolean) { check(block()) { name }; println("PASS $name"); passed++ }
    fun stops(vararg points: Pair<Double,Double>) = points.mapIndexed { i,p -> RouteStop("$i","P$i",PlaceCoordinates(p.first,p.second)) }
    val single=stops(55.0 to 37.0)
    val across=stops(60.0 to 179.99,60.0 to -179.99)
    test("single tile at z0") { estimateRouteTiles(single,0,0)!!.tileCount==1L }
    test("single stop rectangle") { val r=estimateRouteTiles(single,8,14)!!; r.west < 37 && r.east > 37 && r.south < 55 && r.north > 55 }
    test("zoom levels inclusive") { estimateRouteTiles(single,8,14)!!.tilesByZoom.keys == (8..14).toSet() }
    test("monotonic count by zoom") { estimateRouteTiles(single,0,16)!!.tilesByZoom.values.zipWithNext().all { it.first<=it.second } }
    test("antimeridian short arc") { val r=estimateRouteTiles(across,8,14)!!; r.crossesAntimeridian && r.west>179 && r.east< -179 && r.tileCount<1000 }
    test("western hemisphere") { val r=estimateRouteTiles(stops(10.0 to -100.0,10.0 to -99.0),3,5)!!; r.west< -100 && r.east> -99 && !r.crossesAntimeridian }
    test("opposite Greenwich") { val r=estimateRouteTiles(stops(10.0 to -0.01,10.0 to 0.01),3,5)!!; r.west<0 && r.east>0 && !r.crossesAntimeridian }
    test("Mercator latitude clamp") { estimateRouteTiles(stops(85.05 to 10.0),8,8)!!.north<=85.0511287798066 }
    test("beyond Mercator rejected") { estimateRouteTiles(stops(89.0 to 10.0),8,8)==null }
    test("empty") { estimateRouteTiles(emptyList(),8,8)==null }
    test("missing coordinate") { estimateRouteTiles(listOf(RouteStop("x","x",null)),8,8)==null }
    test("duplicate ids") { estimateRouteTiles(single+single,8,8)==null }
    test("invalid zoom") { estimateRouteTiles(single,8,17)==null && estimateRouteTiles(single,9,8)==null }
    test("invalid margin") { estimateRouteTiles(single,8,8,Double.NaN)==null && estimateRouteTiles(single,8,8,0.0)==null }
    test("exact world seam same point") { val r=estimateRouteTiles(stops(0.0 to 180.0,0.0 to -180.0),0,1)!!; r.crossesAntimeridian && r.tilesByZoom[0]==1L && r.tilesByZoom[1]==4L }
    test("wide arc count bounded") { val r=estimateRouteTiles(stops(0.0 to 0.0,0.0 to 120.0,0.0 to -120.0),0,16)!!; r.tilesByZoom.all { (z,n)-> n in 1..(1L shl (z*2)) } }
    test("tile estimate invariant under reversed stop order") {
        val route = stops(55.0 to 37.0, 56.0 to 38.0, 54.0 to 36.0)
        estimateRouteTiles(route, 0, 16) == estimateRouteTiles(route.reversed(), 0, 16)
    }
    test("tile estimate covers both Russian date-line sides") {
        val r = estimateRouteTiles(stops(66.0 to 179.8, 66.0 to -179.8), 0, 16)!!
        r.crossesAntimeridian && r.west < 179.8 && r.east > -179.8 &&
            r.tilesByZoom.all { (z, count) -> count in 1..(1L shl (z * 2)) }
    }
    println("Route tile estimate: $passed scenarios passed")
}
