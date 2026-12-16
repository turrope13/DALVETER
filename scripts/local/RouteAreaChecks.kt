import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.*
import kotlin.math.abs
fun main() {
    var passed = 0
    fun test(name: String, block: () -> Boolean) { check(block()) { name }; println("PASS $name"); passed++ }
    fun stops(vararg points: Pair<Double,Double>) = points.mapIndexed { i, p -> RouteStop("$i", "P$i", PlaceCoordinates(p.first,p.second)) }
    fun measure(s: List<RouteStop>, closed: Boolean = true) = measureRouteArea(s, closed)
    fun area(s: List<RouteStop>) = (measure(s) as RouteAreaResult.Measured).squareMeters
    fun reason(s: List<RouteStop>, r: RouteAreaResult.Reason, closed: Boolean = true) = measure(s,closed) == RouteAreaResult.Unavailable(r)
    val square = stops(0.0 to 0.0,0.0 to 0.01,0.01 to 0.01,0.01 to 0.0)
    test("equator square approximately 1.236 km²") { abs(area(square)-1_236_435.0)<100.0 }
    test("reversed orientation") { abs(area(square)-area(square.reversed()))<0.01 }
    test("explicit closing point") { abs(area(square)-area(square+square.first().copy(id="end")))<0.01 }
    test("perimeter") { abs((measure(square) as RouteAreaResult.Measured).perimeterMeters-4447.8)<1 }
    test("antimeridian") { val s=stops(0.0 to 179.995,0.0 to -179.995,0.01 to -179.995,0.01 to 179.995); abs(area(s)-area(square))<1 }
    test("high latitude") { val s=stops(80.0 to 0.0,80.0 to 0.01,80.01 to 0.01,80.01 to 0.0); area(s) in 210_000.0..220_000.0 }
    test("concave polygon") { val s=stops(0.0 to 0.0,0.0 to 0.02,0.02 to 0.02,0.01 to 0.01,0.02 to 0.0); abs(area(s)-3*area(square))<100.0 }
    test("open polygon") { reason(square,RouteAreaResult.Reason.OPEN,false) }
    test("too few points") { reason(square.take(2),RouteAreaResult.Reason.POINT_COUNT) }
    test("too many points") { reason(List(502){square[0].copy(id="$it")},RouteAreaResult.Reason.POINT_COUNT) }
    test("unknown coordinates") { reason(square.mapIndexed { i,p -> if(i==1)p.copy(coordinates=null) else p },RouteAreaResult.Reason.INVALID_POINT) }
    test("invalid coordinates") { reason(square.mapIndexed { i,p -> if(i==1)p.copy(coordinates=PlaceCoordinates(Double.NaN,0.0)) else p },RouteAreaResult.Reason.INVALID_POINT) }
    test("duplicate ids") { reason(square.map { it.copy(id="same") },RouteAreaResult.Reason.INVALID_POINT) }
    test("duplicate vertex") { reason(square.take(2)+square.first().copy(id="again")+square.last(),RouteAreaResult.Reason.DUPLICATE) }
    test("bow tie rejected") { reason(listOf(square[0],square[2],square[1],square[3]),RouteAreaResult.Reason.SELF_INTERSECTION) }
    test("adjacent backtracking") { reason(stops(0.0 to 0.0,0.0 to 0.02,0.0 to 0.01,0.01 to 0.01),RouteAreaResult.Reason.SELF_INTERSECTION) }
    test("remote vertex") { reason(stops(0.0 to 0.0,0.0 to 2.0,1.0 to 0.0),RouteAreaResult.Reason.TOO_LARGE) }
    test("collinear rejected") { measure(stops(0.0 to 0.0,0.0 to 0.01,0.0 to 0.02)) is RouteAreaResult.Unavailable }
    test("near duplicate at antimeridian") { reason(stops(0.0 to 180.0,0.0 to -180.0,0.01 to -179.99,0.01 to 179.99),RouteAreaResult.Reason.DUPLICATE) }
    test("zero area tiny polygon") { measure(stops(0.0 to 0.0,0.0 to 0.0000002,0.0000002 to 0.0)) is RouteAreaResult.Unavailable }
    test("500 vertices supported") { val ring = List(500) { i -> val a=2*kotlin.math.PI*i/500; RouteStop("$i","P$i",PlaceCoordinates(55.0+0.01*kotlin.math.sin(a),37.0+0.01*kotlin.math.cos(a))) }; area(ring)>0 }
    test("extent limit independent of order") { val s=stops(0.0 to 0.0,0.0 to 0.6,0.0 to -0.6,0.1 to 0.0); reason(s,RouteAreaResult.Reason.TOO_LARGE) && reason(s.reversed(),RouteAreaResult.Reason.TOO_LARGE) }
    test("explicit closure at antimeridian") { hasExplicitRouteClosure(stops(0.0 to 180.0,0.01 to 179.99,0.01 to -179.99,0.0 to -180.0)) }
    test("near closing vertex recognized") { hasExplicitRouteClosure(square + square.first().copy(id="end",coordinates=PlaceCoordinates(0.0,0.00000001))) }
    test("unclosed and invalid vertices not recognized") { !hasExplicitRouteClosure(square) && !hasExplicitRouteClosure(square + square.first().copy(id="end",coordinates=PlaceCoordinates(Double.NaN,0.0))) }
    test("area cancels during pairwise validation") { var calls=0; runCatching { measureRouteArea(square,true) { if(++calls==4) throw java.util.concurrent.CancellationException() } }.exceptionOrNull() is java.util.concurrent.CancellationException }
    test("area cancellation during intersection validation") {
        val ring = List(20) { i ->
            val a = 2 * kotlin.math.PI * i / 20
            RouteStop("$i", "P$i", PlaceCoordinates(55.0 + 0.01 * kotlin.math.sin(a), 37.0 + 0.01 * kotlin.math.cos(a)))
        }
        var polls = 0
        val cancelled = java.util.concurrent.CancellationException("intersection")
        runCatching { measureRouteArea(ring, true) { if (++polls == 195) throw cancelled } }.exceptionOrNull() === cancelled
    }
    println("Route area: $passed scenarios passed")
}
