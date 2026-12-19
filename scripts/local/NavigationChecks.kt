package ru.dikora.app.localchecks
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.*
import kotlin.math.abs
private var passed=0
private var failed=0
private fun test(name:String, block:()->Unit){try{block();passed++;println("PASS $name")}catch(e:Throwable){failed++;println("FAIL $name: $e")}}
private fun p(a:Double,b:Double)=PlaceCoordinates(a,b)
private fun s(id:String,a:Double,b:Double)=RouteStop(id,id,p(a,b))
private fun g(body:String)="""<gpx xmlns="http://www.topografix.com/GPX/1/1" version="1.1" creator="test">$body</gpx>""".toByteArray()
private fun parse(body:String)=decodeRouteGpx(g(body))
private fun bad(bytes:ByteArray){check(runCatching{decodeRouteGpx(bytes)}.isFailure)}
private fun near(a:Double,b:Double,tol:Double){check(abs(a-b)<=tol){"$a != $b"}}
fun main(){
 test("Route import reads exactly the configured limit") {
     val input = java.io.ByteArrayInputStream(ByteArray(MAX_ROUTE_DOCUMENT_BYTES))
     check(readRouteDocument(input).size == MAX_ROUTE_DOCUMENT_BYTES)
 }
 test("Oversized provider is consumed by at most limit plus one byte") {
     val input = java.io.ByteArrayInputStream(ByteArray(MAX_ROUTE_DOCUMENT_BYTES + 8192))
     check(runCatching { readRouteDocument(input) }.exceptionOrNull() is java.io.IOException)
     check(input.available() == 8191)
 }
 test("Provider returning too many bytes for requested length fails") {
     val input = object : java.io.InputStream() {
         var supplied = 0
         override fun read(): Int = error("not used")
         override fun read(b: ByteArray, off: Int, len: Int): Int {
             if (supplied == MAX_ROUTE_DOCUMENT_BYTES) return 2
             supplied += len; return len
         }
     }
     check(runCatching { readRouteDocument(input) }.exceptionOrNull() is java.io.IOException)
 }
 test("Provider returning zero bytes fails without spinning") {
     val input = object : java.io.InputStream() {
         override fun read(): Int = error("not used")
         override fun read(b: ByteArray, off: Int, len: Int): Int = 0
     }
     check(runCatching { readRouteDocument(input) }.exceptionOrNull() is java.io.IOException)
 }
 test("Cancellation after provider read is propagated") {
     var reads = 0; var calls = 0
     val input = object : java.io.InputStream() {
         override fun read(): Int = error("not used")
         override fun read(b: ByteArray, off: Int, len: Int): Int { reads++; return 1 }
     }
     val e = runCatching { readRouteDocument(input) { if (++calls == 2) throw java.util.concurrent.CancellationException() } }.exceptionOrNull()
     check(e is java.util.concurrent.CancellationException && reads == 1)
 }
 test("GPX checks cancellation before decoding malformed input") {
     val e = runCatching { decodeRouteGpx(byteArrayOf(0xc3.toByte(), 0x28)) { throw java.util.concurrent.CancellationException() } }.exceptionOrNull()
     check(e is java.util.concurrent.CancellationException)
 }

 test("GPX round trip Cyrillic and closed route") {val x=decodeRouteGpx(encodeRouteGpx("Лес & река",listOf(s("a",55.0,37.0),s("b",56.0,38.0)),true));check(x.title=="Лес & река" && x.points.size==2 && x.returnToStart && !x.fromTrack)}
 test("GPX unnamed points use defaults") {val x=parse("<rte><rtept lat='0' lon='1'/><rtept lat='2' lon='3'/></rte>");check(x.title.isNotBlank() && x.points.map{it.title}.distinct().size==2)}
 test("GPX single track segment converted explicitly") {val x=parse("<trk><name>Трек</name><trkseg><trkpt lat='1' lon='2'/><trkpt lat='3' lon='4'/></trkseg></trk>");check(x.fromTrack && x.points.size==2 && x.title=="Трек")}
 test("GPX rejects multiple routes or segments") {for(b in listOf("<rte/><rte/>","<trk><trkseg/><trkseg/></trk>","<rte/><trk/>","<wpt lat='1' lon='2'/><rte/>"))bad(g(b))}
 test("GPX rejects missing or invalid coordinates") {for(a in listOf("NaN","91","1e1","0x1.0p0",""))bad(g("<rte><rtept lat='$a' lon='1'/><rtept lat='2' lon='3'/></rte>"))}
 test("decimal coordinates reject values rounded to legal boundaries") {
     val validator = ru.dikora.app.data.CoordinateValidator
     val invalid = listOf("90.00000000000000001" to "0", "-90,00000000000000001" to "0",
         "0" to "180.00000000000000001", "0" to "-180,00000000000000001")
     for ((lat,lon) in invalid) check(validator.parse(lat,lon) is ru.dikora.app.data.CoordinateInputResult.Invalid)
     for ((lat,lon) in listOf("90" to "-180", "-90,000" to "+180.0", "89.99999999999999999" to "179.99999999999999999"))
         check(validator.parse(lat,lon) is ru.dikora.app.data.CoordinateInputResult.Valid)
 }
 test("GPX rejects rounded out-of-range decimals and oversized raw attributes") {
     for ((lat,lon) in listOf("90.00000000000000001" to "0", "-90.00000000000000001" to "0",
         "0" to "180.00000000000000001", "0" to "-180.00000000000000001", (" ".repeat(351)+"1") to "0"))
         bad(g("<rte><rtept lat='$lat' lon='$lon'/><rtept lat='2' lon='3'/></rte>"))
     val x=parse("<rte><rtept lat='90.000' lon='-180'/><rtept lat='-90' lon='+180.0'/></rte>")
     check(x.points.size==2 && x.points.first().coordinates.latitude==90.0)
 }
 test("GPX rejects malformed UTF8 and wrong namespace") {bad(byteArrayOf(0xc3.toByte(),0x28));bad("<gpx version='1.1'><rte/></gpx>".toByteArray())}
 test("GPX rejects DTD and external entity") {bad("<!DOCTYPE gpx [<!ENTITY x SYSTEM 'file:///etc/passwd'>]>".toByteArray()+g("<rte><name>&x;</name></rte>"))}
 test("GPX rejects XML 1.1-only character references in names") { for (name in listOf("<name>A&#x1;B</name>","<name>A&#xB;B</name>")) { val xml="<?xml version='1.1'?>"+g("<rte>$name<rtept lat='1' lon='2'/><rtept lat='3' lon='4'/></rte>").toString(Charsets.UTF_8); bad(xml.toByteArray()) } }
 test("GPX Unicode name roundtrip") { val title="Маршрут 🌲 & <река>"; val a=RouteStop("a",title,p(1.0,2.0)); val x=decodeRouteGpx(encodeRouteGpx(title,listOf(a,s("b",3.0,4.0)),false)); check(x.title==title && x.points.first().title==title) }
 test("GPX rejects nested fake point and duplicate name") {bad(g("<rte><extensions><rtept lat='1' lon='2'/></extensions><rtept lat='2' lon='3'/></rte>"));bad(g("<rte><name>A</name><name>B</name><rtept lat='1' lon='2'/><rtept lat='2' lon='3'/></rte>"))}
 test("GPX limits bytes depth and points") {bad(ByteArray(MAX_ROUTE_DOCUMENT_BYTES+1));bad(g("<extensions>"+"<a>".repeat(65)+"</a>".repeat(65)+"</extensions>"));bad(g("<rte>"+"<rtept lat='1' lon='2'/>".repeat(502)+"</rte>"))}
 test("GPX reimports very small decimal coordinates") {val x=decodeRouteGpx(encodeRouteGpx("tiny",listOf(s("a",1e-100,0.0),s("b",1.0,1.0)),false));check(x.points.first().coordinates.latitude==1e-100)}
 test("GPX full closed export reimports without truncation") {val x=decodeRouteGpx(encodeRouteGpx("full",(1..500).map{s("$it",it/100.0,1.0)},true));check(x.points.size==500 && x.returnToStart)}
 test("GPX rejects foreign unmarked 501 explicit points") {
     val first="<rtept lat='1' lon='2'><name>A</name></rtept>"
     val body="<rte>"+first+"<rtept lat='3' lon='4'/>".repeat(499)+first+"</rte>"
     bad(g(body))
     val legacy=decodeRouteGpx(g(body).toString(Charsets.UTF_8).replace("creator=\"test\"","creator=\"DALVETER\"").toByteArray())
     check(legacy.points.size==500 && legacy.returnToStart)
 }
 test("GPX preserves deliberate repeated stop in open route") {val x=decodeRouteGpx(encodeRouteGpx("open",listOf(s("a",1.0,2.0),s("b",3.0,4.0),RouteStop("c","a",p(1.0,2.0))),false));check(x.points.size==3 && !x.returnToStart)}
 test("GPX legacy small route preserves explicit end point") {val x=parse("<rte><rtept lat='1' lon='2'><name>A</name></rtept><rtept lat='3' lon='4'/><rtept lat='1' lon='2'><name>A</name></rtept></rte>");check(x.points.size==3 && !x.returnToStart)}
 test("GPX marker requires repeated endpoint") {bad(g("<rte><extensions><d:returnToStart xmlns:d='urn:dalveter:gpx:1'/></extensions><rtept lat='1' lon='2'/><rtept lat='3' lon='4'/></rte>"))}
 test("GPX foreign lookalike is ignored") {val x=parse("<rte><extensions><d:returnToStart xmlns:d='urn:other'/></extensions><rtept lat='1' lon='2'/><rtept lat='3' lon='4'/></rte>");check(!x.returnToStart)}
 test("GPX rejects misplaced duplicate and nonempty marker") {val m="<d:returnToStart xmlns:d='urn:dalveter:gpx:1'/>";for(e in listOf(m,"<extensions>$m$m</extensions>","<extensions><d:returnToStart xmlns:d='urn:dalveter:gpx:1'>x</d:returnToStart></extensions>"))bad(g("<rte>$e<rtept lat='1' lon='2'/><rtept lat='3' lon='4'/></rte>"))}
 test("deviation on equatorial segment") {val x=routeDeviation(p(1.0,1.0),listOf(s("a",0.0,0.0),s("b",0.0,2.0)),false)!!;near(x.meters,111195.0,1.0);near(x.closest.longitude,1.0,1e-8);check(x.segmentIndex==0)}
 test("deviation clamps outside segment") {val x=routeDeviation(p(0.0,3.0),listOf(s("a",0.0,0.0),s("b",0.0,2.0)),false)!!;near(x.closest.longitude,2.0,1e-8);near(x.meters,111195.0,1.0)}
 test("deviation date line") {val x=routeDeviation(p(1.0,180.0),listOf(s("a",0.0,179.0),s("b",0.0,-179.0)),false)!!;near(abs(x.closest.longitude),180.0,1e-7);near(x.meters,111195.0,1.0)}
 test("deviation includes return segment") {val x=routeDeviation(p(0.5,0.5),listOf(s("a",0.0,0.0),s("b",0.0,1.0),s("c",1.0,1.0)),true)!!;check(x.segmentIndex==2 && x.meters<10)}
 test("deviation rejects gaps antipodes and invalid fix") {check(routeDeviation(p(0.0,0.0),listOf(s("a",0.0,0.0),s("b",0.0,180.0)),false)==null);check(routeDeviation(p(0.0,0.0),listOf(s("a",0.0,0.0),RouteStop("b","b",null)),false)==null);check(routeDeviation(p(Double.NaN,0.0),listOf(s("a",0.0,0.0),s("b",0.0,1.0)),false)==null)}
 test("deviation handles duplicate coordinates") {val x=routeDeviation(p(0.0,1.0),listOf(s("a",0.0,0.0),s("b",0.0,0.0)),false)!!;near(x.meters,111195.0,1.0)}
 test("area local rectangle and reversal") {val points=listOf(p(0.0,0.0),p(0.0,0.01),p(0.01,0.01),p(0.01,0.0));val a=localPolygonArea(points)!!;near(a,1236434.6,10.0);near(a,localPolygonArea(points.reversed())!!,0.01)}
 test("area date line and repeated end") {val pts=listOf(p(0.0,179.995),p(0.0,-179.995),p(0.01,-179.995),p(0.01,179.995));near(localPolygonArea(pts+pts.first())!!,1236434.6,10.0)}
 test("area rejects bow tie collinear invalid and large extent") {for(pts in listOf(listOf(p(0.0,0.0),p(0.01,0.01),p(0.0,0.01),p(0.01,0.0)),listOf(p(0.0,0.0),p(0.0,0.01),p(0.0,0.02)),listOf(p(91.0,0.0),p(0.0,0.01),p(0.01,0.0)),listOf(p(0.0,0.0),p(0.0,2.0),p(2.0,0.0))))check(localPolygonArea(pts)==null)}
 test("projection midpoint and remainder") {val x=routeProjection(p(0.0,0.5),listOf(s("a",0.0,0.0),s("b",0.0,2.0)),false)!!;near(x.alongMeters!!,55597.54,1.0);near(x.remainingMeters!!,166792.62,1.0);near(x.deviation.meters,0.0,0.01)}
 test("projection shared vertex is not ambiguous") {val x=routeProjection(p(0.0,1.0),listOf(s("a",0.0,0.0),s("b",0.0,1.0),s("c",1.0,1.0)),false)!!;near(x.alongMeters!!,111195.08,1.0)}
 test("single leg progress is not ambiguous due to a nearby endpoint candidate") {
     val stops=listOf(s("start",55.0,37.0),s("finish",55.01,37.0))
     val x=routeProjection(p(55.00973,37.01),stops,false)!!
     check(x.deviation.meters in 630.0..650.0)
     val remaining=checkNotNull(x.remainingMeters) { "one leg and one nearest route position must report remaining distance" }
     near(remaining,30.0,0.25)
     check(routePositionReference(stops,false,x)?.nextStop?.id=="finish")
 }
 test("single date-line leg progress is not ambiguous due to a nearby endpoint candidate") {
     val stops=listOf(s("start",0.0,179.99),s("finish",0.0,-179.99))
     val x=routeProjection(p(0.005,-179.99027),stops,false)!!
     near(checkNotNull(x.remainingMeters),30.0,0.1)
 }
 test("off-route endpoint does not compete with a nonminimum on the same short arc") {
    val stops=listOf(s("a",0.0,0.0),s("b",0.0,0.0004))
    val before=routeProjection(p(0.001,-0.00001),stops,false,10.0)!!
    near(before.alongMeters!!,0.0,0.01)
    val after=routeProjection(p(0.001,0.00041),stops,false,10.0)!!
    near(after.remainingMeters!!,0.0,0.01)
 }
 test("both endpoints remain local minima on an arc opposite the GPS fix") {
    val stops=listOf(s("a",0.0,0.0),s("b",0.0,0.0004))
    val result=routeProjection(p(0.0,-179.9998),stops,false,10.0)!!
    check(result.alongMeters==null && result.remainingMeters==null)
 }
 test("equatorial leg is genuinely ambiguous from the exact pole") {
     val stops=listOf(s("start",0.0,179.99),s("finish",0.0,-179.99))
     val x=routeProjection(p(90.0,0.0),stops,false)!!
     check(x.alongMeters==null && x.remainingMeters==null)
 }
 test("projection overlapping return legs are ambiguous") {val x=routeProjection(p(0.0,0.5),listOf(s("a",0.0,0.0),s("b",0.0,1.0)),true)!!;check(x.alongMeters==null && x.remainingMeters==null && x.deviation.meters<0.01)}
 test("projection crossing ambiguity") {val x=routeProjection(p(0.0,0.0),listOf(s("a",0.0,-1.0),s("b",0.0,1.0),s("c",-1.0,0.0),s("d",1.0,0.0)),false)!!;check(x.alongMeters==null && x.deviation.meters<0.01)}
 test("projection closed route start ambiguous") {val x=routeProjection(p(0.0,0.0),listOf(s("a",0.0,0.0),s("b",0.0,1.0),s("c",1.0,1.0)),true)!!;check(x.alongMeters==null)}
 test("projection date line") {val x=routeProjection(p(0.0,180.0),listOf(s("a",0.0,179.0),s("b",0.0,-179.0)),false)!!;near(x.alongMeters!!,111195.08,1.0);near(x.remainingMeters!!,x.alongMeters!!,1.0)}
 test("projection outside clamps to endpoint") {val x=routeProjection(p(0.0,3.0),listOf(s("a",0.0,0.0),s("b",0.0,1.0)),false)!!;near(x.remainingMeters!!,0.0,0.01)}
 test("projection zero length and invalid uncertainty") {val stops=listOf(s("a",0.0,0.0),s("b",0.0,0.0));check(routeProjection(p(0.0,0.0),stops,false)!!.alongMeters==null);check(routeProjection(p(0.0,0.0),stops,false,Double.NaN)==null);check(routeProjection(p(0.0,0.0),stops,false,-1.0)==null)}
 test("projection uncertainty exposes nearby parallel legs") {val stops=listOf(s("a",0.0,0.0),s("b",0.0,1.0),s("c",0.0002,1.0),s("d",0.0002,0.0));val pt=p(0.0,0.5);check(routeProjection(pt,stops,false,5.0)!!.alongMeters!=null);check(routeProjection(pt,stops,false,30.0)!!.alongMeters==null)}
 test("projection rejects duplicate and blank identities") { val a=s("a",0.0,0.0);check(routeProjection(p(0.0,0.0),listOf(a,a.copy(coordinates=p(0.0,1.0))),false)==null);check(routeProjection(p(0.0,0.0),listOf(a,s(" ",0.0,1.0)),false)==null) }
 test("projection maximum 500-stop route retains correct length") { val stops=(0 until 500).map{s("$it",55.0,37.0+it*0.001)};val x=routeProjection(stops[250].coordinates!!,stops,false)!!;near(x.totalMeters,calculateRouteGeometry(stops).completeMeters!!,0.1);check(x.alongMeters!=null && routePositionReference(stops,false,x)!=null);check(routeProjection(p(55.0,37.0),stops+s("extra",56.0,37.0),false)==null) }
 test("projection reference remains valid across antimeridian") { val stops=listOf(s("a",60.0,179.0),s("b",60.0,-179.0)); val x=routeProjection(p(60.0,180.0),stops,false)!!;val r=routePositionReference(stops,false,x)!!;near(r.fraction,0.5,1e-8);check(r.nextStop?.id=="b") }
 test("projection reference on closing segment") { val stops=listOf(s("a",0.0,0.0),s("b",0.0,1.0),s("c",1.0,1.0));val x=routeProjection(p(0.5,0.5),stops,true)!!;check(routePositionReference(stops,true,x)?.nextStop?.id=="a") }
 test("route projection stops while scanning segments") {
    val stops=(0 until 500).map{s("$it",55.0,37.0+it*0.001)}
    val cancel=java.util.concurrent.CancellationException("obsolete route fix")
    var checks=0
    val failure=runCatching { routeProjection(p(55.0,37.1),stops,false,checkActive={
        if (++checks == 700) throw cancel
    }) }.exceptionOrNull()
    check(failure === cancel && checks == 700)
 }
 test("route reference propagates cancellation before returning a marker") {
    val stops=listOf(s("a",60.0,179.0),s("b",60.0,-179.0))
    val projection=routeProjection(p(60.0,180.0),stops,false)!!
    val cancel=java.util.concurrent.CancellationException("obsolete reference")
    var checks=0
    check(runCatching { routePositionReference(stops,false,projection,checkActive={
        if (++checks == 3) throw cancel
    }) }.exceptionOrNull() === cancel)
 }
 test("route reference builds at most one exact geometry across twelve position fixes") {
    val stops = (0 until 500).map { s("step-$it", 55.0, 37.0 + it * 0.001) }
    var builds = 0
    var segmentsBuilt = 0
    val session = RouteReferenceSession(stops, false) { preceding, loop ->
        builds++
        calculateRouteGeometry(preceding, loop).also { segmentsBuilt += it.segments.size }
    }
    repeat(12) { i ->
        val p = stops[20 + 30 * i].coordinates!!
        val projection = routeProjection(p, stops, false)!!
        val legacy = routePositionReference(stops, false, projection)
        check(legacy != null && session.reference(projection) == legacy)
    }
    println("ROUTE_REFERENCE fixes=12 stops=${stops.size} geometry_builds=$builds segments_built=$segmentsBuilt")
    check(builds == 1 && segmentsBuilt == 499) { "same unchanged route geometry rebuilt for position fixes" }
 }
 test("route reference session uses defensive snapshot and rejects changed provenance") {
    val stops = mutableListOf(s("a", 60.0, 179.0), s("b", 60.0, -179.0), s("c", 61.0, -178.0))
    val session = RouteReferenceSession(stops, false)
    val point = p(60.0, 180.0)
    val valid = routeProjection(point, stops, false)!!
    check(session.reference(valid)?.nextStop?.id == "b")
    check(session.reference(valid.copy(remainingMeters = 0.0)) == null)
    check(session.reference(valid, 30.0) == null)
    stops[1] = stops[1].copy(coordinates = p(61.0, -179.0))
    check(session.reference(valid)?.nextStop?.id == "b")
    val changed = routeProjection(point, stops, false)!!
    check(session.reference(changed) == null)
 }
 test("route reference session retains pole and closing-arc behavior") {
    val stops = listOf(s("a", 90.0, 70.0), s("b", 79.0, 30.0), s("c", 79.0, 100.0))
    val position = p(85.0, 30.0)
    val projected = routeProjection(position, stops, true)!!
    val expected = routePositionReference(stops, true, projected)!!
    check(RouteReferenceSession(stops, true).reference(projected) == expected)
    check(expected.nextStop?.id == "b")
 }
 println("Navigation JVM checks: $passed passed, $failed failed");check(failed==0)
}
