package ru.dalveter.map
import kotlin.math.abs
import javax.xml.parsers.DocumentBuilderFactory
import java.io.ByteArrayInputStream
fun main() {
    var count = 0
    fun test(name: String, f: () -> Unit) { f(); count++; println("PASS $name") }
    val a = Coordinate(0.0, 0.0); val b = Coordinate(0.0, 1.0)
    test("zero distance") { check(Geodesy.distanceMeters(a,a)==0.0) }
    test("one equatorial degree") { check(abs(Geodesy.distanceMeters(a,b)-111195.08)<0.1) }
    test("antimeridian") { check(abs(Geodesy.distanceMeters(Coordinate(0.0,179.5),Coordinate(0.0,-179.5))-111195.08)<0.1) }
    test("antipodal finite") { check(Geodesy.distanceMeters(a,Coordinate(0.0,180.0)).isFinite()) }
    test("invalid coordinates") { check(runCatching { Coordinate(91.0,0.0) }.isFailure); check(runCatching { Coordinate(0.0,Double.NaN) }.isFailure) }
    test("east bearing") { check(abs(Geodesy.initialBearingDegrees(a,b)!!-90)<1e-8) }
    test("undefined bearing") { check(Geodesy.initialBearingDegrees(a,a)==null); check(Geodesy.initialBearingDegrees(a,Coordinate(0.0,180.0))==null) }
    test("path length and empty path") { check(Geodesy.pathLengthMeters(emptyList())==0.0); check(abs(Geodesy.pathLengthMeters(listOf(a,b,a))-222390.16)<.2) }
    val p=Waypoint("a","Лес & <река>",a)
    test("waypoint add/remove and duplicate") { val state=MapState().add(p); check(state.waypoints.size==1); check(runCatching { state.add(p) }.isFailure); check(state.remove("a").waypoints.isEmpty()) }
    test("layer toggle") { val s=MapState(); check(MapLayer.FOREST !in s.toggle(MapLayer.FOREST).layers); check(s==s.toggle(MapLayer.FOREST).toggle(MapLayer.FOREST)) }
    test("measurement state") { val s=MapState().measureAt(a).measureAt(b); check(s.measurementMeters>111000); check(s.clearMeasurement().measurementMeters==0.0) }
    test("GPX XML escaping and coordinate order") { val doc=DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(GpxWriter.waypoints(listOf(p)).toByteArray())); check(doc.getElementsByTagName("name").item(0).textContent==p.name); check(doc.getElementsByTagName("wpt").item(0).attributes.getNamedItem("lat").nodeValue=="0.0") }
    test("offline budget bounds") { val budget=OfflineBudget(); check(budget.accepts(3000,50_000_000,4)); check(!budget.accepts(3001,1,1)); check(!budget.accepts(1,50_000_001,1)); check(!budget.accepts(1,1,5)); check(!budget.accepts(-1,1,1)); check(runCatching { OfflineBudget(maxTiles=3001) }.isFailure) }
    test("tile planner global coverage") { check(TilePlanner.estimate(TileBounds(-180.0,-85.0,180.0,85.0),0,2).tiles==21L) }
    test("tile planner antimeridian") { check(TilePlanner.estimate(TileBounds(170.0,-10.0,-170.0,10.0),2,2).tiles==4L) }
    test("tile planner invalid inputs") { check(runCatching { TileBounds(1.0,0.0,2.0,90.0) }.isFailure); check(runCatching { TilePlanner.estimate(TileBounds(1.0,0.0,2.0,1.0),9,8) }.isFailure) }
    test("tile planner budget") { val p=TilePlanner.estimate(TileBounds(34.0,61.7,34.3,61.95),8,14); check(p.tiles>0); check(p.estimatedBytes==p.tiles*20_000); check(!TilePlanner.estimate(TileBounds(-180.0,-85.0,180.0,85.0),0,16).withinEstimate()) }
    val f1=GpsFix(a,1000,5.0); val f2=GpsFix(b,2000,5.0)
    test("track requires start") { check(TrackRecorder().accept(f1).segments.isEmpty()) }
    test("track rejects poor accuracy") { check(TrackRecorder().start().accept(f1.copy(accuracyMeters=51.0)).segments.single().isEmpty()) }
    test("track rejects older and stationary fixes") { val t=TrackRecorder().start().accept(f1); check(t.accept(f1)==t); check(t.accept(f1.copy(timeMillis=2000))==t) }
    test("track distance") { check(TrackRecorder().start().accept(f1).accept(f2).distanceMeters>111000) }
    test("pause separates segments") { val t=TrackRecorder().start().accept(f1).pause().start().accept(f2); check(t.segments.size==2); check(t.distanceMeters==0.0) }
    test("GPS gaps separate segments") { val t=TrackRecorder().start().accept(f1).accept(f2.copy(timeMillis=150000)); check(t.segments.size==2); check(t.distanceMeters==0.0) }
    test("track GPX timestamps") { val t=TrackRecorder().start().accept(f1).pause().start().accept(f2); val d=DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(t.gpx().toByteArray())); check(d.getElementsByTagName("trkseg").length==2); check(d.getElementsByTagName("time").item(0).textContent=="1970-01-01T00:00:01Z") }
    test("direct navigation") { val n=navigateTo(f1,Waypoint("b","Стоянка",b,WaypointKind.PARKING)); check(n.distanceMeters>111000); check(n.trueBearingDegrees==90.0) }
    fun parse(xml: String) = GpxReader.parse(xml.toByteArray())
    val route = parse("""<gpx xmlns="http://www.topografix.com/GPX/1/1"><trk><trkseg><trkpt lat="61" lon="34"><ele>10</ele></trkpt><trkpt lat="61" lon="34.01"><ele>20</ele></trkpt></trkseg><trkseg><trkpt lat="62" lon="35"/></trkseg></trk></gpx>""")
    test("GPX import segments and missing time") { check(route.segments.size==2); check(route.segments[0][0].timeMillis==null); check(route.distanceMeters in 500.0..600.0) }
    test("GPX elevation gain") { check(route.elevationGainMeters==10.0) }
    test("reverse preserves gaps") { check(route.reversed().segments[0][0].coordinate.latitude==62.0); check(route.reversed().reversed()==route) }
    test("GPX route and timestamps") { val r=parse("""<gpx><rte><rtept lat="1" lon="2"><time>2020-01-01T00:00:00Z</time></rtept></rte></gpx>"""); check(r.segments[0][0].timeMillis==1577836800000L) }
    test("GPX rejects DTD") { check(runCatching { parse("""<!DOCTYPE gpx [<!ENTITY x SYSTEM "file:///etc/passwd">]><gpx>&x;</gpx>""") }.isFailure) }
    test("GPX rejects invalid and empty") { check(runCatching { parse("""<gpx><rte><rtept lat="91" lon="0"/></rte></gpx>""") }.isFailure); check(runCatching { parse("<gpx/>") }.isFailure) }
    test("GPX round trip recorded segments") { val r=GpxReader.parse(TrackRecorder().start().accept(f1).pause().start().accept(f2).gpx().toByteArray()); check(r.segments.size==2); check(r.distanceMeters==0.0) }
    test("profile preserves route and missing elevation gaps") { val profile = route.elevationProfile(); check(profile.sections.size==1); check(profile.sections[0].size==2); check(profile.distanceMeters==route.distanceMeters) }
    test("profile descent and missing samples") { val r=RoutePath(listOf(listOf(RoutePoint(a,20.0),RoutePoint(b,10.0),RoutePoint(a),RoutePoint(b,100.0)))); val p=r.elevationProfile(); check(p.sections.size==2); check(p.lossMeters==10.0) }
    test("route codec round trip") { check(RouteCodec.decode(RouteCodec.encode(route))==route) }
    test("route codec preserves optional time") { val r=RoutePath(listOf(listOf(RoutePoint(a,0.0,0L),RoutePoint(b,null,null)))); check(RouteCodec.decode(RouteCodec.encode(r))==r) }
    test("route codec rejects truncation and trailing bytes") { val bytes=RouteCodec.encode(route); check(runCatching { RouteCodec.decode(bytes.copyOf(bytes.size-1)) }.isFailure); check(runCatching { RouteCodec.decode(bytes+byteArrayOf(0)) }.isFailure) }
    test("route codec rejects invalid header and point count") { val bytes=RouteCodec.encode(route); check(runCatching { RouteCodec.decode(bytes.copyOf().apply { this[0]=0 }) }.isFailure); check(runCatching { RouteCodec.decode(bytes.copyOf().apply { this[4]=127 }) }.isFailure) }
    println("$count tests passed")
}
