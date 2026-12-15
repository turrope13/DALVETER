package ru.dikora.app.localchecks
import ru.dikora.app.data.*
import ru.dikora.app.data.map.*
import ru.dikora.app.data.core.*
import kotlin.math.abs
private var passed = 0
private fun test(name: String, body: () -> Unit) { body(); passed++; println("PASS $name") }
private fun p(a: Double, b: Double) = PlaceCoordinates(a,b)
private fun s(id: String,a: Double,b: Double)=RouteStop(id,id,p(a,b))
private fun close(a:Double,b:Double,eps:Double=0.1)=check(abs(a-b)<eps){"$a != $b"}
private data class Trip(val id:String,val at:Long,val open:Boolean=false)
private fun choose(rows:List<Trip>,history:Boolean=true)=chooseFieldOuting(rows,Trip::open,Trip::at,history)
fun main(){
 val bounds=OfflineMapCoverage(50.0,30.0,60.0,40.0)
 val inside=listOf(s("a",55.0,35.0),s("b",55.0,36.0))
 test("leg inside sampled"){val r=assessRouteLegCoverage(inside,false,bounds);check(r.sampledInside==1 && r.maxSampleGapMeters in 0.1..5000.0)}
 test("leg outside endpoint"){check(assessRouteLegCoverage(inside+s("c",61.0,35.0),false,bounds).let{it.sampledInside==1 && it.sampledOutside==1})}
 test("great circle exits header despite both stops inside"){val x=listOf(s("a",59.99,30.0),s("b",59.99,40.0));check(assessRouteCoverage(x,bounds).inside==2);check(assessRouteLegCoverage(x,false,bounds).sampledOutside==1)}
 test("closing leg counted"){check(assessRouteLegCoverage(inside,true,bounds).let{it.total==2 && it.sampledInside==2})}
 test("unknown header"){check(assessRouteLegCoverage(inside,true,null).unknown==2)}
 test("invalid header"){check(assessRouteLegCoverage(inside,false,OfflineMapCoverage(60.0,30.0,50.0,40.0)).unknown==1)}
 test("missing stop never bridged"){check(assessRouteLegCoverage(listOf(inside[0],RouteStop("c","",null),inside[1]),false,bounds).unknown==2)}
 test("duplicate ID unknown"){check(assessRouteLegCoverage(listOf(inside[0],inside[1].copy(id="a")),false,bounds).unknown==1)}
 test("zero length leg inside"){check(assessRouteLegCoverage(listOf(inside[0],inside[0].copy(id="b")),false,bounds).sampledInside==1)}
 test("antipodal leg unknown"){check(assessRouteLegCoverage(listOf(s("a",0.0,0.0),s("b",0.0,180.0)),false,OfflineMapCoverage(-90.0,-180.0,90.0,180.0)).unknown==1)}
 test("dateline outside nonwrapping bounds"){check(assessRouteLegCoverage(listOf(s("a",0.0,175.0),s("b",0.0,-175.0)),false,OfflineMapCoverage(-10.0,-175.0,10.0,175.0)).sampledOutside==1)}
 test("submillimeter date line gap is outside") { val x=listOf(s("a",0.0,179.999999999),s("b",0.0,-179.999999999)); val box=OfflineMapCoverage(-1.0,-179.999999999,1.0,179.999999999); check(assessRouteCoverage(x,box).inside==2); check(assessRouteLegCoverage(x,false,box).sampledOutside==1) }
 test("near coincident nonzero leg without bearing is uncertain") { val x=listOf(s("a",55.0,35.0),s("b",55.000000001,35.0)); check(assessRouteLegCoverage(x,false,bounds).unknown==1) }
 test("same seam coordinates remain zero distance") { val x=listOf(s("a",0.0,180.0),s("b",0.0,-180.0)); check(assessRouteLegCoverage(x,false,OfflineMapCoverage(-1.0,179.0,1.0,180.0)).sampledInside==1) }
 test("dateline global bounds"){check(assessRouteLegCoverage(listOf(s("a",0.0,175.0),s("b",0.0,-175.0)),false,OfflineMapCoverage(-10.0,-180.0,10.0,180.0)).sampledInside==1)}
 test("sampling capped reports longer gap"){val r=assessRouteLegCoverage(listOf(s("a",0.0,0.0),s("b",0.0,70.0)),false,OfflineMapCoverage(-10.0,-180.0,10.0,180.0));check(r.sampledInside==1 && r.maxSampleGapMeters>5000)}
 test("too many stops unknown"){check(assessRouteLegCoverage((0..500).map{s("$it",55.0,35.0)},true,bounds).unknown==501)}
 test("empty and one stop"){check(assessRouteLegCoverage(emptyList(),true,bounds).total==0 && assessRouteLegCoverage(inside.take(1),true,bounds).total==0)}
 val straight=listOf(s("a",0.0,0.0),s("b",0.0,1.0),s("c",0.0,2.0))
 fun ref(q:PlaceCoordinates,stops:List<RouteStop> = straight,loop:Boolean=false,u:Double=5.0)=routeProjection(q,stops,loop,u)?.let{routePositionReference(stops,loop,it,u)}
 test("projection progress and marker"){val r=ref(p(0.0,0.5))!!;close(r.fraction,.25);check(r.nextStop?.id=="b");close(r.nextStopMeters!!,55597.54)}
 test("shared vertex next marker"){val r=ref(p(0.0,1.0))!!;close(r.fraction,.5);check(r.nextStop?.id=="c")}
 test("finish projection not arrival"){val r=ref(p(0.0,3.0))!!;close(r.fraction,1.0);check(r.nextStop==null && r.nextStopMeters==null)}
 test("loop ambiguous"){check(ref(p(0.0,0.5),straight,true)==null)}
 test("closing segment marker is start"){val x=listOf(s("a",0.0,0.0),s("b",0.0,1.0),s("c",1.0,1.0));check(ref(p(.5,.5),x,true)!!.nextStop?.id=="a")}
 test("dateline marker"){val x=listOf(s("a",0.0,179.0),s("b",0.0,-179.0));val r=ref(p(0.0,180.0),x)!!;close(r.fraction,.5);check(r.nextStop?.id=="b")}
 test("invalid projection rejected"){val q=routeProjection(p(0.0,0.5),straight,false)!!;check(routePositionReference(straight,false,q.copy(remainingMeters=Double.NaN))==null);check(routePositionReference(straight,false,q.copy(totalMeters=0.0))==null);check(routePositionReference(straight,false,q,Double.NaN)==null)}
 test("mismatched route length rejected"){val q=routeProjection(p(0.0,0.5),straight,false)!!;check(routePositionReference(straight.take(2),false,q)==null)}
 test("short remaining uncertainty hides marker"){check(ref(p(0.0,1.99999))!!.nextStop==null)}
 val a=Trip("a",1);val b=Trip("b",2);val c=Trip("c",3,true)
 test("unique live trip before history"){check(choose(listOf(a,b,c)).record==c)}
 test("multiple active trips no fallback"){check(choose(listOf(a,b.copy(open=true),c)).let{it.record==null && it.ambiguous})}
 test("history newest"){check(choose(listOf(a,b)).record==b)}
 test("history ties fail closed"){check(choose(listOf(a,b.copy(at=1))).let{it.record==null && it.ambiguous})}
 test("global context ignores history"){check(choose(listOf(a,b),false).record==null)}
 test("empty context"){check(choose(emptyList()).let{it.record==null && !it.ambiguous})}
 test("review conflicting identities"){val r=reviewOfflineRecords(listOf(a,a.copy(open=true),a,b),Trip::id);check(r.records==listOf(b) && r.hasIssues)}
 test("review identical copies collapse"){check(reviewOfflineRecords(listOf(c,c),Trip::id).records==listOf(c))}
 test("review blank identity excluded"){check(reviewOfflineRecords(listOf(a.copy(id=" ")),Trip::id).let{it.records.isEmpty() && it.blankCount==1})}
 val origin=p(55.0,37.0)
 val places=listOf(PlaceEntry("a","Берёзовая","Тихая река",1,PlaceCategory.CAMP,55.0,37.01,isFavorite=true),PlaceEntry("b","Сосновый бор","Река",1,PlaceCategory.FISHING,55.0,37.02))
 fun find(q:String,fav:Boolean=false)=nearbySavedPlaces(origin,places,favoritesOnly=fav,query=q)!!.matches.map{it.place.id}
 test("nearby terms across fields"){check(find("река берез")==listOf("a"))}
 test("nearby category and reversed terms"){check(find("лагерь тихая")==listOf("a"))}
 test("nearby punctuation normalized"){check(find("РЕКА, тихая!")==listOf("a"))}
 test("nearby favorites still filtered"){check(find("река",true)==listOf("a"))}
 test("nearby punctuation only does not show all"){check(find("!!!").isEmpty())}
 test("nearby excessive query rejected"){check(nearbySavedPlaces(origin,places,query="а".repeat(81))==null)}
 test("nearby conflicting id excluded"){val r=nearbySavedPlaces(origin,places+places[0].copy(note="другая"),query="берез")!!;check(r.matches.isEmpty() && r.excluded==1)}
 println("Cycle 027: $passed checks passed")
}
