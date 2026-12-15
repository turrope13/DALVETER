package ru.dikora.app.localchecks

import ru.dikora.app.data.*
import ru.dikora.app.data.map.*
import java.io.ByteArrayInputStream
import java.util.concurrent.CancellationException
import kotlin.math.abs

fun main() {
    var passed=0
    var failed=0
    fun test(name:String, block:()->Unit) {
        try { block(); passed++; println("PASS $name") }
        catch(e:Throwable){ failed++; println("FAIL $name: $e") }
    }
    fun p(lat:Double,lon:Double)=PlaceCoordinates(lat,lon)
    fun s(id:String,lat:Double,lon:Double)=RouteStop(id,id,p(lat,lon))
    val route=listOf(s("a",0.0,0.0),s("b",0.0,1.0),s("c",0.0,2.0))
    val q=p(0.0,0.5)
    val proj=routeProjection(q,route,false)!!
    fun ref(stops:List<RouteStop> = route, projection:RouteProjection=proj, loop:Boolean=false, uncertainty:Double=5.0)=routePositionReference(stops,loop,projection,uncertainty)
    test("reference from same route accepted") { check(abs(ref()!!.fraction-0.25)<1e-8) }
    test("same length translated route rejected") { check(ref(route.map { it.copy(coordinates=it.coordinates!!.copy(longitude=it.coordinates.longitude+1)) })==null) }
    test("reversed equal length route rejected") { check(ref(route.reversed())==null) }
    test("changed stop identity rejected") { check(ref(route.map { it.copy(id=it.id+"x") })==null) }
    test("changed title rejected conservatively") { check(ref(route.map { it.copy(title="new") })==null) }
    test("different return flag rejected") { check(ref(loop=true)==null) }
    test("different uncertainty rejected") { check(ref(uncertainty=1.0)==null && ref(uncertainty=30.0)==null) }
    test("manual unbound projection rejected") { check(ref(projection=RouteProjection(proj.deviation,proj.totalMeters,proj.alongMeters,proj.remainingMeters))==null) }
    test("mutated list does not change saved source") { val stops=route.toMutableList();val a=routeProjection(q,stops,false)!!;stops[1]=s("b",1.0,1.0);check(ref(stops,a)==null && ref(route,a)!=null) }
    test("invalid deviation rejected") { check(ref(projection=proj.copy(deviation=proj.deviation.copy(meters=Double.NaN)))==null) }
    test("negative deviation rejected") { check(ref(projection=proj.copy(deviation=proj.deviation.copy(meters=-1.0)))==null) }
    test("invalid closest coordinate rejected") { check(ref(projection=proj.copy(deviation=proj.deviation.copy(closest=p(91.0,0.0))))==null) }
    test("invalid segment index rejected") { check(ref(projection=proj.copy(deviation=proj.deviation.copy(segmentIndex=99)))==null) }
    test("inconsistent valid segment index rejected") { check(ref(projection=proj.copy(deviation=proj.deviation.copy(segmentIndex=1)))==null) }
    test("inconsistent closest point along same segment rejected") { check(ref(projection=proj.copy(deviation=proj.deviation.copy(closest=p(0.0,0.75))))==null) }
    test("off-segment closest coordinate rejected") { check(ref(projection=proj.copy(deviation=proj.deviation.copy(closest=p(0.1,0.5))))==null) }
    test("inconsistent but balanced progress rejected") { val along=proj.alongMeters!!+100.0; check(ref(projection=proj.copy(alongMeters=along,remainingMeters=proj.totalMeters-along))==null) }
    test("fresh fix immediate") { check(GpsFixPolicy.isFreshRouteFix(100,100)) }
    test("fresh fix at boundary minus one") { check(GpsFixPolicy.isFreshRouteFix(100,100+GpsFixPolicy.ROUTE_FIX_MAX_AGE_NANOS-1)) }
    test("expired at exact minute") { check(!GpsFixPolicy.isFreshRouteFix(100,100+GpsFixPolicy.ROUTE_FIX_MAX_AGE_NANOS)) }
    test("future fix rejected") { check(!GpsFixPolicy.isFreshRouteFix(101,100)) }
    test("negative monotonic time rejected") { check(!GpsFixPolicy.isFreshRouteFix(-1,0) && !GpsFixPolicy.isFreshRouteFix(0,-1)) }
    test("long extreme age no overflow") { check(!GpsFixPolicy.isFreshRouteFix(0,Long.MAX_VALUE)&&GpsFixPolicy.isFreshRouteFix(Long.MAX_VALUE-1,Long.MAX_VALUE)) }
    test("wall clock not used") { check(GpsFixPolicy.isFreshRouteFix(10_000_000_000,20_000_000_000)) }
    fun props(text:String)=readMapCatalogProperties(ByteArrayInputStream(text.toByteArray(Charsets.ISO_8859_1)))
    fun rejects(text:String)=check(runCatching{props(text)}.isFailure)
    test("valid catalog properties retained") { val v=props("count=1\nentry.0.id=abc\nentry.0.name=Lake\n");check(v.getProperty("entry.0.name")=="Lake"&&validMapCatalogOrdinals(v,1)) }
    test("duplicate count rejected") { rejects("count=1\ncount=0\n") }
    test("identical duplicate rejected") { rejects("count=1\ncount=1\n") }
    test("duplicate entry rejected") { rejects("entry.0.id=a\nentry.0.id=b\n") }
    test("escaped duplicate rejected") { rejects("count=1\ncoun\\u0074=0\n") }
    test("duplicate active map rejected") { rejects("activeMapId=a\nactiveMapId=b\n") }
    test("comments not duplicate properties") { check(props("# count=2\ncount=1\n").getProperty("count")=="1") }
    test("noncanonical ordinal rejected") { check(!validMapCatalogOrdinals(props("entry.00.id=a\n"),1)) }
    test("plus ordinal rejected") { check(!validMapCatalogOrdinals(props("entry.+0.id=a\n"),1)) }
    test("outside count rejected") { check(!validMapCatalogOrdinals(props("entry.1.id=a\n"),1)) }
    test("missing field rejected") { check(!validMapCatalogOrdinals(props("entry.0=a\n"),1)&&!validMapCatalogOrdinals(props("entry.0.=a\n"),1)) }
    test("negative count and excessive count rejected") { check(!validMapCatalogOrdinals(props("count=0"),-1)&&!validMapCatalogOrdinals(props("count=0"),100001)) }
    test("empty catalog accepted") { check(validMapCatalogOrdinals(props("count=0\n"),0)) }
    test("escaped Cyrillic preserved") { check(props("entry.0.name=\\u041B\\u0435\\u0441\n").getProperty("entry.0.name")=="Лес") }
    test("catalog read exact byte limit accepted") { val b="count=0\n".toByteArray();check(readMapCatalogProperties(ByteArrayInputStream(b),b.size).getProperty("count")=="0") }
    test("catalog read limit cannot hide trailing key") { val b="count=0\ncount=1\n".toByteArray();check(runCatching{readMapCatalogProperties(ByteArrayInputStream(b),8)}.isFailure) }
    test("catalog oversize comment still rejected") { check(runCatching{readMapCatalogProperties(ByteArrayInputStream("#0123456789".toByteArray()),8)}.isFailure) }
    test("catalog zero provider progress rejected") { val s=object:java.io.InputStream(){override fun read()=0;override fun read(b:ByteArray,o:Int,n:Int)=0};check(runCatching{readMapCatalogProperties(s,8)}.isFailure) }
    test("catalog short chunks supported") { val b="count=0\n".toByteArray();val s=object:ByteArrayInputStream(b){override fun read(buf:ByteArray,o:Int,n:Int)=super.read(buf,o,minOf(n,1))};check(readMapCatalogProperties(s,b.size).getProperty("count")=="0") }
    val bounds=OfflineMapCoverage(-2.0,-2.0,2.0,2.0)
    test("stop coverage cancellation before read") { check(runCatching{assessRouteCoverage(route,bounds){throw CancellationException()}}.exceptionOrNull() is CancellationException) }
    test("stop coverage cancellation during iteration") { var n=0;check(runCatching{assessRouteCoverage(route,bounds){if(++n==3)throw CancellationException()}}.isFailure) }
    test("leg coverage cancellation within samples") { var n=0;check(runCatching{assessRouteLegCoverage(route,false,bounds){if(++n==5)throw CancellationException()}}.exceptionOrNull() is CancellationException) }
    test("unknown coverage still cancellation aware") { check(runCatching{assessRouteLegCoverage(route,false,null){throw CancellationException()}}.isFailure) }
    test("coverage with callback unchanged") { var n=0;check(assessRouteLegCoverage(route,false,bounds){n++}==assessRouteLegCoverage(route,false,bounds)&&n>2) }
    test("large route coverage bounded") { val rows=(0 until 500).map{s("$it",0.0,it/1000.0)};var n=0;val result=assessRouteLegCoverage(rows,true,bounds){n++};check(result.total==500&&result.sampledInside==500&&n<=1+500*64) }
    test("stop coverage keeps snapshot when caller list changes during cancellation check") {
        val input=route.toMutableList(); var n=0
        val expected=assessRouteCoverage(route,bounds)
        val result=assessRouteCoverage(input,bounds) { if (++n==2) input.clear() }
        check(result==expected && input.isEmpty())
    }
    test("leg coverage keeps geometry and endpoints from same snapshot") {
        val input=route.toMutableList(); var n=0
        val expected=assessRouteLegCoverage(route,false,bounds)
        val result=assessRouteLegCoverage(input,false,bounds) { if (++n==2) input.clear() }
        check(result==expected && input.isEmpty())
    }
    test("coverage report uses one revision for stops legs and closing examples") {
        val original=listOf(s("a",0.0,0.0),s("b",0.0,1.0),s("c",0.0,3.0))
        val input=original.toMutableList(); var n=0
        val expected=routeCoverageReport(SavedRoute("r","r",original,true),bounds)
        val result=routeCoverageReport(SavedRoute("r","r",input,true),bounds) { if (++n==2) input[2]=s("c",0.0,1.5) }
        check(result==expected && input!=original && result.examples.last().to==0)
    }
    println("$passed scenarios passed, $failed failed");check(failed==0)
}
