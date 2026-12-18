package ru.dikora.app.localchecks

import ru.dikora.app.data.*
import ru.dikora.app.data.map.*
import ru.dikora.app.data.core.*
import ru.dikora.app.ui.map.*
import java.math.BigDecimal
import java.io.*
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs

private var passed = 0
private var failed = 0
private fun test(name: String, run: () -> Unit) {
    try { run(); passed++; println("PASS $name") }
    catch (e: Throwable) { failed++; System.err.println("FAIL $name: $e") }
}
private fun p(lat: Double, lon: Double) = PlaceCoordinates(lat, lon)
private fun s(id: String, lat: Double, lon: Double) = RouteStop(id, id, p(lat,lon))
private fun d(s: String) = BigDecimal(s)
private fun near(a: Double, b: Double, tolerance: Double = 0.00001) = check(abs(a-b) <= tolerance) { "$a != $b" }
fun main() {
    test("periodic tile layout at extreme finite x") {
        val z=12; val world=OnlineMapProjection.worldSize(z);val x=Double.MAX_VALUE
        val a=visibleOnlineTiles(OnlineMapProjection.Pixel(x,world/2),z,512,512)
        val b=visibleOnlineTiles(OnlineMapProjection.Pixel(((x%world)+world)%world,world/2),z,512,512)
        check(a==b && a.isNotEmpty())
    }
    test("wrapped tile layouts equal across many worlds") {
        val z=8;val size=OnlineMapProjection.worldSize(z);val center=OnlineMapProjection.Pixel(123.0,1200.0)
        val a=visibleOnlineTiles(center,z,640,480)
        for (i in listOf(-1000000,-1,0,1,1000000)) check(a==visibleOnlineTiles(center.copy(x=center.x+i*size),z,640,480))
    }
    test("vertical camera clamped before converting to tile index") {
        val z=8;val size=OnlineMapProjection.worldSize(z)
        for (y in listOf(-Double.MAX_VALUE,Double.MAX_VALUE)) {
            check(visibleOnlineTiles(OnlineMapProjection.Pixel(0.0,y),z,256,256)==visibleOnlineTiles(OnlineMapProjection.Pixel(0.0,y.coerceIn(0.0,size)),z,256,256))
        }
    }
    test("relative projection cannot overflow finite pixels") {
        val r=OnlineMapProjection.relative(OnlineMapProjection.Pixel(Double.MAX_VALUE,Double.MAX_VALUE),OnlineMapProjection.Pixel(-Double.MAX_VALUE,-Double.MAX_VALUE),19)
        check(r.x.isFinite()&&r.y.isFinite())
    }
    test("relative projection rejects nonfinite inputs") {
        check(runCatching { OnlineMapProjection.relative(OnlineMapProjection.Pixel(Double.NaN,0.0),OnlineMapProjection.Pixel(0.0,0.0),0) }.isFailure)
    }
    test("GPS deadline rejects callback at and after timeout") {
        val start=123L; val timeout=GpsFixPolicy.REQUEST_TIMEOUT_MILLIS*1000000L
        check(GpsFixPolicy.isUsableFix(55.0,37.0,10f,start,start,start+timeout-1))
        check(!GpsFixPolicy.isUsableFix(55.0,37.0,10f,start,start,start+timeout))
        check(!GpsFixPolicy.isUsableFix(55.0,37.0,10f,start+timeout,start,start+timeout+1))
    }
    test("GPS extreme timestamps safely rejected or accepted") {
        check(!GpsFixPolicy.isUsableFix(55.0,37.0,10f,0,0,Long.MAX_VALUE))
        check(GpsFixPolicy.isUsableFix(55.0,37.0,10f,Long.MAX_VALUE-1,Long.MAX_VALUE-1,Long.MAX_VALUE))
    }
    test("route read rejects illegal negative counts instead of accepting EOF") {
        val stream=object:InputStream(){override fun read()=-2;override fun read(b:ByteArray,off:Int,len:Int)=-2}
        check(runCatching { readRouteDocument(stream) }.exceptionOrNull() is IOException)
    }
    test("route read rejects count larger than buffer") {
        val stream=object:InputStream(){override fun read()=0;override fun read(b:ByteArray,off:Int,len:Int)=len+1}
        check(runCatching { readRouteDocument(stream) }.exceptionOrNull() is IOException)
    }
    test("route read preserves short chunks") {
        val data=byteArrayOf(1,2,3,4); val stream=object:ByteArrayInputStream(data){override fun read(b:ByteArray,off:Int,len:Int)=super.read(b,off,minOf(len,1))}
        check(readRouteDocument(stream).contentEquals(data))
    }
    test("sketch preserves common scale") {
        val v = routeSketch(listOf(s("a",0.0,0.0),s("b",1.0,2.0)),false).fit(300.0,300.0,10.0)
        near(abs(v.points.getValue("b").x-v.points.getValue("a").x)/abs(v.points.getValue("b").y-v.points.getValue("a").y),2*kotlin.math.cos(Math.toRadians(0.5)))
    }
    test("sketch crosses date line locally") {
        val v = routeSketch(listOf(s("a",65.0,179.5),s("b",65.0,-179.5),s("c",66.0,-179.5)),false)
        check(abs(v.points.getValue("a").x-v.points.getValue("b").x)<1.0)
        check(v.lines.size==2)
    }
    test("sketch polar longitude aliases are coincident on a dateline route") {
        val route = listOf(s("east", 88.0, 179.5), s("west", 88.0, -179.5),
            s("pole-a", 90.0, 0.0), s("pole-b", 90.0, 150.0))
        val geometry = calculateRouteGeometry(route, false)
        check(geometry.segments.last().geometry?.meters == 0.0)
        val preview = routeSketch(route, false).fit(280.0, 160.0, 16.0)
        check(preview.points.getValue("pole-a") == preview.points.getValue("pole-b")) {
            "same exact pole drawn at two positions: ${preview.points.getValue("pole-a")} vs ${preview.points.getValue("pole-b")}"
        }
        check(preview.lines == listOf("east" to "west", "west" to "pole-a", "pole-a" to "pole-b"))
    }
    test("sketch is invariant when synthetic pole representation changes") {
        val near = listOf(s("east", 87.0, 179.5), s("west", 87.0, -179.5))
        for (lat in listOf(90.0, -90.0)) {
            val local = near.map { it.copy(coordinates = it.coordinates!!.copy(latitude = if (lat > 0.0) 87.0 else -87.0)) }
            val first = routeSketch(local + s("pole", lat, 0.0), true)
            val second = routeSketch(local + s("pole", lat, -179.9), true)
            check(first == second) { "arbitrary longitude changed polar sketch at latitude $lat" }
        }
    }
    test("sketch keeps real longitude differences near but not exactly at the pole") {
        val sketch = routeSketch(listOf(s("west", 89.999, -179.5), s("east", 89.999, 179.5)), false)
        val separation = abs(sketch.points.getValue("east").x - sketch.points.getValue("west").x)
        near(separation, kotlin.math.cos(Math.toRadians(89.999)), 1e-10)
        check(separation > 0.0 && sketch.lines == listOf("west" to "east"))
    }
    test("sketch excludes ambiguous and missing stops without bridging") {
        val v=routeSketch(listOf(s("a",0.0,0.0),RouteStop("b","b",null),s("c",1.0,1.0),s("c",2.0,2.0),s("d",3.0,3.0)),false)
        check(v.points.keys==setOf("a","d") && v.lines.isEmpty())
    }
    test("sketch narrow viewport stays bounded") {
        val v=routeSketch(listOf(s("a",0.0,0.0),s("b",1.0,1.0)),true).fit(5.0,8.0,16.0)
        check(v.points.values.all{it.x in 0.0..5.0 && it.y in 0.0..8.0}); check(v.lines.size==2)
    }
    test("sketch coincident stops centered") {
        val v=routeSketch(listOf(s("a",55.0,37.0),s("b",55.0,37.0)),false).fit(200.0,100.0,16.0)
        check(v.points.values.all{it.x==100.0 && it.y==50.0})
    }
    test("GPX XML roundtrip escapes names and uses decimal coordinates") {
        val bytes=encodeRouteGpx("Лес & <река> 🌲",listOf(RouteStop("a","A & <B>",p(0.0000001,-179.0)),s("b",1.0,179.0)),false)
        val f=DocumentBuilderFactory.newInstance().apply{isNamespaceAware=true}
        val doc=f.newDocumentBuilder().parse(ByteArrayInputStream(bytes)); val ns="http://www.topografix.com/GPX/1/1"
        check(doc.documentElement.namespaceURI==ns && doc.documentElement.getAttribute("version")=="1.1")
        val names=doc.getElementsByTagNameNS(ns,"name"); check(names.item(0).textContent=="Лес & <река> 🌲" && names.item(1).textContent=="A & <B>")
        val pts=doc.getElementsByTagNameNS(ns,"rtept"); check(pts.length==2 && (pts.item(0) as org.w3c.dom.Element).getAttribute("lat")=="0.0000001")
    }
    test("GPX closed route repeats start") {
        val xml=encodeRouteGpx("Loop",listOf(s("a",55.0,37.0),s("b",56.0,38.0)),true).decodeToString()
        check(Regex("<rtept ").findAll(xml).count()==3 && Regex("lat=\"55\"").findAll(xml).count()==2)
    }
    test("GPX normalizes east date line and preserves CR") {
        val xml=encodeRouteGpx("A\rB",listOf(s("a",0.0,180.0),s("b",0.0,-180.0)),false)
        val f=DocumentBuilderFactory.newInstance().apply{isNamespaceAware=true}
        val doc=f.newDocumentBuilder().parse(ByteArrayInputStream(xml)); val ns="http://www.topografix.com/GPX/1/1"
        check(doc.getElementsByTagNameNS(ns,"name").item(0).textContent=="A\rB")
        val pts=doc.getElementsByTagNameNS(ns,"rtept"); check((0 until pts.length).all{(pts.item(it) as org.w3c.dom.Element).getAttribute("lon")=="-180"})
    }
    test("GPX rejects incomplete duplicate and invalid coordinates") {
        for (stops in listOf(listOf(s("a",0.0,0.0)),listOf(s("a",0.0,0.0),RouteStop("b","b",null)),listOf(s("a",0.0,0.0),s("a",1.0,1.0)),listOf(s("a",0.0,0.0),s("b",91.0,0.0))))
            check(runCatching{encodeRouteGpx("x",stops,false)}.isFailure)
    }
    test("GPX rejects illegal XML control and unpaired surrogate") {
        for (name in listOf("a\u0000b","a\uD800b")) check(runCatching{encodeRouteGpx(name,listOf(s("a",0.0,0.0),s("b",1.0,1.0)),false)}.isFailure)
    }
    test("GPX rejects oversized output") {
        val stops=(1..500).map{RouteStop("$it","&".repeat(2000),p(0.0,0.0))}
        check(runCatching{encodeRouteGpx("x",stops,false)}.isFailure)
    }
    test("supplies uses reserve before rounding") {
        val r=estimateFieldSupplies(d("36"),3,d("2.5"),d("10"),20)!!
        check(r.required==d("13.50") && r.deficit==d("3.50") && r.surplus==d("0.00"))
    }
    test("supplies rounds requirement up and preserves measured stock") {
        val r=estimateFieldSupplies(d("1"),1,d("0.1"),d("0.005"),0)!!
        check(r.required==d("0.01") && r.deficit==d("0.005"))
    }
    test("supplies distinguishes missing and surplus") {
        check(estimateFieldSupplies(d("24"),1,d("2"),null,0)!!.deficit==null)
        check(estimateFieldSupplies(d("24"),1,d("2"),d("5"),0)!!.surplus!!.compareTo(d("3"))==0)
    }
    test("supplies rejects invalid ranges") {
        for (r in listOf(estimateFieldSupplies(d("0"),1,d("2"),null,0),estimateFieldSupplies(d("721"),1,d("2"),null,0),estimateFieldSupplies(d("1"),0,d("2"),null,0),estimateFieldSupplies(d("1"),1,d("0"),null,0),estimateFieldSupplies(d("1"),1,d("2"),d("-1"),0),estimateFieldSupplies(d("1"),1,d("2"),null,101))) check(r==null)
    }
    test("GPS rejects invalid monotonic timestamps") {
        check(!GpsFixPolicy.isUsableFix(55.0,37.0,10f,-1,-2,0)); check(!GpsFixPolicy.isUsableFix(55.0,37.0,10f,0,-1,1))
    }
    test("GPS accepts fresh boundary and rejects stale future inaccurate") {
        check(GpsFixPolicy.isUsableFix(55.0,37.0,100f,1,1,1))
        check(!GpsFixPolicy.isUsableFix(55.0,37.0,10f,1,2,3)); check(!GpsFixPolicy.isUsableFix(55.0,37.0,10f,4,2,3)); check(!GpsFixPolicy.isUsableFix(55.0,37.0,100.01f,2,1,3)); check(!GpsFixPolicy.isUsableFix(55.0,37.0,null,2,1,3)); check(!GpsFixPolicy.isUsableFix(Double.NaN,37.0,10f,2,1,3))
    }
    test("Mercator roundtrip across supported latitudes and zooms") {
        for(z in 0..19) for(lat in listOf(-85.0,0.0,55.75,85.0)) for(lon in listOf(-179.9,0.0,37.6,179.9)) {
            val q=OnlineMapProjection.unproject(OnlineMapProjection.project(lat,lon,z),z); near(lat,q.latitude); near(lon,q.longitude)
        }
    }
    test("tile coordinate agrees with projection") {
        for(z in 0..19) for(lon in listOf(-180.0,-179.9,0.0,179.9,180.0)) {
            val pixel=OnlineMapProjection.project(55.0,lon,z); val t=OnlineTileCoordinates.fromLocation(55.0,lon,z)
            check(t.x==(pixel.x/256).toInt() && t.y==(pixel.y/256).toInt())
        }
    }
    test("visible tile wrap deduplicated and bounded") {
        val tiles=visibleOnlineTiles(OnlineMapProjection.Pixel(0.0,128.0),0,1000,256)
        check(tiles.size>1 && tiles.all{it.tile.x==0 && it.tile.y==0})
        check(selectVisibleOnlineTiles(tiles,1000,256).keys.size==1)
    }
    test("visible selection reports limited count") {
        val tiles=visibleOnlineTiles(OnlineMapProjection.Pixel(100000.0,100000.0),12,4096,4096)
        val result=selectVisibleOnlineTiles(tiles,4096,4096); check(result.limited && result.keys.size==96 && result.keys.distinct().size==96)
    }
    test("route document bounded and cancellation propagates") {
        check(readRouteDocument(ByteArrayInputStream(ByteArray(MAX_ROUTE_DOCUMENT_BYTES))).size==MAX_ROUTE_DOCUMENT_BYTES)
        check(runCatching{readRouteDocument(ByteArrayInputStream(ByteArray(MAX_ROUTE_DOCUMENT_BYTES+1)))}.isFailure)
        val cancel=java.util.concurrent.CancellationException(); check(runCatching{readRouteDocument(ByteArrayInputStream(byteArrayOf(1))){throw cancel}}.exceptionOrNull()===cancel)
    }
    test("route document refuses stalled provider") {
        val stalled=object:InputStream(){override fun read()=0; override fun read(b:ByteArray,off:Int,len:Int)=0}
        check(runCatching{readRouteDocument(stalled)}.exceptionOrNull() is IOException)
    }
    test("offline initial camera does not inherit zoom or rotation from an outside command") {
        val bounds = OfflineMapCoverage(50.0, 30.0, 60.0, 40.0)
        val saved = MapViewport(p(55.0, 37.0), 9, 12f)
        val outside = MapViewport(p(65.0, 37.0), 21, 95f)
        val chosen = offlineInitialCamera(bounds, outside, null, saved, p(52.0, 32.0), 6)
        check(chosen == OfflineInitialCamera(saved.center, 9, 12f)) { "$chosen" }
    }
    test("offline initial camera ignores out-of-coverage launch and saved positions") {
        val bounds = OfflineMapCoverage(50.0, 30.0, 60.0, 40.0)
        val outside = p(65.0, 37.0)
        val chosen = offlineInitialCamera(bounds, null, outside, MapViewport(outside, 20, 87f), outside, 6)
        check(chosen == OfflineInitialCamera(p(55.0, 35.0), 6, 0f)) { "$chosen" }
    }
    test("offline initial camera keeps one accepted command across the dateline alias") {
        val bounds = OfflineMapCoverage(50.0, 170.0, 60.0, 180.0)
        val valid = MapViewport(p(55.0, -180.0), 16, 12f)
        val chosen = offlineInitialCamera(bounds, valid, p(54.0, 173.0), null, null, 6)
        check(chosen == OfflineInitialCamera(p(55.0, 180.0), 16, 12f))
    }
    test("offline initial camera keeps launch fix priority without borrowing saved rotation") {
        val bounds = OfflineMapCoverage(50.0, 30.0, 60.0, 40.0)
        val launch = p(54.0, 35.0)
        val chosen = offlineInitialCamera(bounds, null, launch, MapViewport(p(55.0, 37.0), 9, 45f), null, null)
        check(chosen == OfflineInitialCamera(launch, 14, 0f)) { "$chosen" }
    }
    test("coverage: closed route counts all legs and preserves gap") {
        val route = listOf(s("a",55.0,37.0),s("b",55.1,37.2),s("c",55.2,37.0))
        val r = assessRouteLegCoverage(route,true,OfflineMapCoverage(54.0,36.0,56.0,39.0))
        check(r.total==3 && r.sampledInside==3 && r.maxSampleGapMeters>0)
    }
    test("coverage: missing and duplicate stops never bridged") {
        val route = listOf(s("a",55.0,37.0),RouteStop("b","b",null),s("c",55.1,37.0),s("c",55.2,37.0))
        val r = assessRouteLegCoverage(route,false,OfflineMapCoverage(54.0,36.0,56.0,39.0))
        check(r.unknown==3 && r.sampledInside==0 && r.maxSampleGapMeters==0.0)
    }
    test("coverage: antimeridian gap is outside") {
        val route = listOf(s("a",65.0,179.5),s("b",65.0,-179.5))
        val r = assessRouteLegCoverage(route,false,OfflineMapCoverage(64.0,-179.9,66.0,179.9))
        check(r.sampledOutside==1 && r.unknown==0)
    }
    test("coverage: full longitude allows date line crossing") {
        val route = listOf(s("a",65.0,179.5),s("b",65.0,-179.5))
        val r = assessRouteLegCoverage(route,false,OfflineMapCoverage(64.0,-180.0,66.0,180.0))
        check(r.sampledInside==1 && r.unknown==0)
    }
    test("coverage: interior latitude peak outside") {
        val route = listOf(s("a",70.0,-40.0),s("b",70.0,40.0))
        val r = assessRouteLegCoverage(route,false,OfflineMapCoverage(69.0,-180.0,71.0,180.0))
        check(r.sampledOutside==1)
    }
    test("coverage: polar departures equal arrivals only with full longitude bounds") {
        for (sign in listOf(1.0, -1.0)) {
            val route = listOf(s("pole", sign * 90.0, 170.0), s("mid", sign * 85.0, -179.0))
            val bounds = if (sign > 0) OfflineMapCoverage(80.0,-180.0,90.0,180.0)
                else OfflineMapCoverage(-90.0,-180.0,-80.0,180.0)
            val forward = assessRouteLegCoverage(route,false,bounds)
            val reverse = assessRouteLegCoverage(route.reversed(),false,bounds)
            check(forward == reverse && forward.sampledInside == 1) { "$forward != $reverse" }
            check(assessRouteLegCoverage(route,false,null).unknown == 1)
            val narrowRoute = listOf(s("pole", sign * 90.0, 20.0), s("mid", sign * 85.0, 20.0))
            check(assessRouteLegCoverage(narrowRoute,false,bounds.copy(minLongitude=19.0,maxLongitude=21.0)).unknown == 1)
        }
    }
    test("coverage: cancellation is propagated") {
        val cancelled = java.util.concurrent.CancellationException("test")
        var calls = 0
        val route = listOf(s("a",55.0,37.0),s("b",55.3,37.0))
        val result = runCatching {
            assessRouteLegCoverage(route,false,OfflineMapCoverage(54.0,36.0,56.0,39.0)) {
                if (++calls == 3) throw cancelled
            }
        }
        check(result.exceptionOrNull()===cancelled)
    }
    test("coverage: wrapping Chukotka header covers the date line and not Moscow") {
        val chukotka = OfflineMapCoverage(64.0, 170.0, 68.0, -170.0)
        check(chukotka.valid && chukotka.wrapsDateline)
        check(chukotka.contains(66.0, 175.0) && chukotka.contains(66.0, -175.0))
        check(chukotka.contains(66.0, 180.0) && chukotka.contains(66.0, -180.0))
        check(!chukotka.contains(66.0, 0.0))
        check(abs(chukotka.centralLongitude()) == 180.0)
        val route = listOf(s("a", 66.0, 179.5), s("b", 66.0, -179.5))
        val r = assessRouteLegCoverage(route, false, chukotka)
        check(r.sampledInside == 1 && r.unknown == 0)
        check(!OfflineMapCoverage(50.0, 40.0, 60.0, 30.0).valid)
        val camera = offlineInitialCamera(chukotka, null, null, null, null, 8)!!
        check(abs(camera.center.longitude) == 180.0)
        check(camera.center.latitude == 66.0)
        val probe = mapVerificationProbe(chukotka, PlaceCoordinates(55.0, 37.0), null, 6, 12)!!
        check(abs(probe.point.longitude) == 180.0)
        check(chukotka.contains(probe.point.latitude, probe.point.longitude))
        val fromHeader = coverageFromLinearHeaderBounds(64.0, -170.0, 68.0, 170.0)
        check(!fromHeader.wrapsDateline && fromHeader.contains(66.0, 0.0))
        val wide = coverageFromHeaderAndTiles(fromHeader) { _, lon -> kotlin.math.abs(lon) < 90.0 }
        check(!wide.wrapsDateline && wide.contains(66.0, 0.0))
        val wrap = coverageFromHeaderAndTiles(fromHeader) { _, lon -> kotlin.math.abs(lon) >= 170.0 }
        check(wrap.wrapsDateline && !wrap.contains(66.0, 0.0) && wrap.contains(66.0, 175.0))
    }
    println("Map/field JVM checks: $passed passed, $failed failed"); check(failed==0)
}
