package ru.dikora.app.localchecks
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.*
import java.io.*
import ru.dikora.app.data.core.*
import java.math.BigDecimal
private var passed=0
private var failed=0
private fun test(name:String, block:()->Unit){try{block();passed++;println("PASS $name")}catch(e:Throwable){failed++;println("FAIL $name: $e")}}
private fun p(a:Double,b:Double)=PlaceCoordinates(a,b)
private fun s(id:String,a:Double,b:Double)=RouteStop(id,id,p(a,b))
private fun d(raw:String)=BigDecimal(raw)
fun main(){
 val bounds=OfflineMapCoverage(50.0,30.0,60.0,40.0)
 test("coverage inside and boundary") {val x=assessRouteCoverage(listOf(s("a",50.0,30.0),s("b",60.0,40.0)),bounds);check(x.inside==2 && x.outside==0 && x.unknown==0)}
 test("coverage outside and missing") {val x=assessRouteCoverage(listOf(s("a",55.0,35.0),s("b",65.0,35.0),RouteStop("c","c",null)),bounds);check(x.inside==1 && x.outside==1 && x.unknown==1)}
 test("coverage unknown bounds never implies inside") {val x=assessRouteCoverage(listOf(s("a",55.0,35.0)),null);check(x.unknown==1 && x.inside==0)}
 test("coverage duplicate and invalid IDs unknown") {val x=assessRouteCoverage(listOf(s("a",55.0,35.0),s("a",55.0,35.0),s("",55.0,35.0),s("b",Double.NaN,35.0)),bounds);check(x.unknown==4)}
 test("coverage invalid bounds unknown") {check(assessRouteCoverage(listOf(s("a",55.0,35.0)),OfflineMapCoverage(60.0,30.0,50.0,40.0)).unknown==1)}
 test("coverage exact antimeridian alias") {check(assessRouteCoverage(listOf(s("a",65.0,-180.0)),OfflineMapCoverage(60.0,170.0,70.0,180.0)).inside==1)}
 test("coverage empty route") {check(assessRouteCoverage(emptyList(),bounds).total==0)}
 val magic="mapsforge binary OSM".toByteArray(Charsets.US_ASCII)+byteArrayOf(0,0,0,1)
 test("map prefix preserves bytes and leaves payload") {val stream=ByteArrayInputStream(magic+byteArrayOf(42));check(readMapsforgePrefix(stream).contentEquals(magic) && stream.read()==42)}
 test("map prefix rejects short and wrong header") {for(bytes in listOf(magic.copyOf(23),ByteArray(24),byteArrayOf()))check(runCatching{readMapsforgePrefix(ByteArrayInputStream(bytes))}.isFailure)}
 test("map prefix handles short reads") {val stream=object:ByteArrayInputStream(magic){override fun read(b:ByteArray,off:Int,len:Int)=super.read(b,off,minOf(len,2))};check(readMapsforgePrefix(stream).contentEquals(magic))}
 test("map prefix rejects zero progress") {val stream=object:InputStream(){override fun read()=0;override fun read(b:ByteArray,off:Int,len:Int)=0};check(runCatching{readMapsforgePrefix(stream)}.isFailure)}
 test("map prefix propagates cancellation") {val marker=IllegalStateException("cancel");check(runCatching{readMapsforgePrefix(ByteArrayInputStream(magic)){throw marker}}.exceptionOrNull()===marker)}
 test("plan comparison shorter scenario") {val x=compareTripToPlan(FieldTravelEstimate(100,120),180)!!;check(x.remainingMinutes==60L && x.overrunMinutes==0L)}
 test("plan comparison overrun includes stops") {val x=compareTripToPlan(FieldTravelEstimate(100,140),120)!!;check(x.remainingMinutes==0L && x.overrunMinutes==20L)}
 test("plan comparison exact match") {val x=compareTripToPlan(FieldTravelEstimate(100,120),120)!!;check(x.remainingMinutes==0L && x.overrunMinutes==0L)}
 test("plan comparison rejects missing invalid and inconsistent duration") {check(compareTripToPlan(null,120)==null);check(compareTripToPlan(FieldTravelEstimate(10,20),null)==null);for(n in listOf(0,-1,525601))check(compareTripToPlan(FieldTravelEstimate(10,20),n)==null);check(compareTripToPlan(FieldTravelEstimate(20,10),120)==null);check(compareTripToPlan(FieldTravelEstimate(-1,10),120)==null)}
 test("plan comparison real budget includes multiplier stops and reserve") {val x=estimateFieldRouteBudget(10000.0,d("1.5"),d("5"),30,d("8"),25)!!;check(x.travel.totalMinutes==210L && x.fuel!!.withReserveLiters==d("1.50"));check(compareTripToPlan(x.travel,200)!!.overrunMinutes==10L)}
 test("plan comparison closed route accounts for return") {val g=calculateRouteGeometry(listOf(s("a",0.0,0.0),s("b",0.0,0.01)),true);val x=estimateFieldRouteBudget(g.completeMeters,d("1"),d("5"),0,null,0)!!;check(x.estimatedKm==d("2.224") && compareTripToPlan(x.travel,30)!!.remainingMinutes==3L)}
 println("Trip/map JVM checks: $passed passed, $failed failed");check(failed==0)
}
