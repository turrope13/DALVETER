package ru.dikora.app.data.search
import ru.dikora.app.data.core.*
import java.math.BigDecimal
import kotlin.random.Random
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
fun main() {
 var count=0
 fun test(name:String,block:()->Unit){block();println("PASS $name");count++}
 fun cache()=SearchSnapshotCache<String>(30)
 test("cache valid generation") {val c=cache();val s=c.complete(c.begin(),"a",true,10);check(c.cached(11)==s&&c.isCurrent(s))}
 test("cache expiry boundary") {val c=cache();c.complete(c.begin(),"a",true,10);check(c.cached(39)!=null&&c.cached(40)==null)}
 test("clock reversal") {val c=cache();c.complete(c.begin(),"a",true,10);check(c.cached(9)==null)}
 test("invalidate drops cache") {val c=cache();val s=c.complete(c.begin(),"a",true,10);c.invalidate();check(c.cached(11)==null&&!c.isCurrent(s))}
 test("inflight stale result") {val c=cache();val e=c.begin();c.invalidate();val s=c.complete(e,"old",true,10);check(!c.isCurrent(s)&&c.cached(11)==null)}
 test("stale completion cannot clear new cache") {val c=cache();val e=c.begin();c.invalidate();val s=c.complete(c.begin(),"new",true,10);c.complete(e,"old",false,11);check(c.cached(12)==s)}
 test("stale completion cannot replace new cache") {val c=cache();val e=c.begin();c.invalidate();val s=c.complete(c.begin(),"new",true,10);c.complete(e,"old",true,11);check(c.cached(12)==s)}
 test("failure clears same generation") {val c=cache();c.complete(c.begin(),"old",true,10);val s=c.complete(c.begin(),"partial",false,11);check(c.isCurrent(s)&&c.cached(12)==null)}
 test("second invalidation rejects previously current snapshot") {val c=cache();c.invalidate();val s=c.complete(c.begin(),"new",true,0);c.invalidate();check(!c.isCurrent(s))}
 test("concurrent invalidation while source read") {val c=cache();val ready=CountDownLatch(1);val resume=CountDownLatch(1);var out:SearchSnapshot<String>?=null;val worker=thread {val e=c.begin();ready.countDown();resume.await();out=c.complete(e,"old",true,0)};ready.await();c.invalidate();resume.countDown();worker.join();check(!c.isCurrent(out!!)&&c.cached(1)==null)}
 fun hit(q:String,t:String,vararg f:String)=PreparedGlobalSearchQuery(normalizeGlobalSearch(q)).relevance(t,f.toList())
 test("exact Russian title") {check(hit("елка","Ёлка")==0)}
 test("prefix") {check(hit("лес","Лесное озеро")==1)}
 test("title substring") {check(hit("озеро","Лесное озеро")==2)}
 test("phrase in field precedes cross-field") {check(hit("лес озеро","Лес", "озеро", "лес озеро")==2)}
 test("cross-field terms") {check(hit("лес озеро","Лес", "озеро")==3)}
 test("duplicate query terms") {check(hit("лес лес","Лес")==null)}
 test("missing terms") {check(hit("лес озеро","Лес","река")==null)}
 test("blank query") {check(hit("   ","Лес")==null)}
 test("long normalized query") {check(hit("а".repeat(257),"а".repeat(300))==null)}
 test("redacted coordinate pair") {check(hit("55.1234","Точка","55.1234 37.1234")==null)}
 test("redacted email") {check(hit("private@example.org","Запись","private@example.org")==null)}
 test("redacted secret") {check(hit("secret123","password=secret123")==null)}
 test("redaction placeholder not searchable") {check(hit("скрыто","password=secret123")==null)}
 test("cancellation per field") {var n=0;val q=PreparedGlobalSearchQuery("zzz") { if(++n==3) throw InterruptedException() };check(runCatching{q.relevance("a",listOf("b","c","d"))}.exceptionOrNull() is InterruptedException)}
 test("prepared query reusable without term state leakage") {val q=PreparedGlobalSearchQuery("лес озеро");check(q.relevance("Лес",listOf("озеро"))==3&&q.relevance("Лес",emptyList())==null)}
 test("10k rows ranking matches simple oracle") {val rng=Random(43);val terms=listOf("лес","река","озеро","снег","палатка");val q=PreparedGlobalSearchQuery("лес озеро");repeat(10000){val title=List(rng.nextInt(1,4)){terms.random(rng)}.joinToString(" ");val fields=List(rng.nextInt(0,5)){List(rng.nextInt(1,4)){terms.random(rng)}.joinToString(" ")};val all=listOf(title)+fields;val expected=when{title=="лес озеро"->0;title.startsWith("лес озеро")->1;all.any{it.contains("лес озеро")}->2;listOf("лес","озеро").all{term->all.any{it.contains(term)}}->3;else->null};check(q.relevance(title,fields)==expected)}}
 val bad=BigDecimal(java.math.BigInteger.ONE,1000000000);val one=BigDecimal.ONE
 test("travel rejects extreme scale before arithmetic") {check(estimateFieldTravel(bad,one,0)==null&&estimateFieldTravel(one,bad,0)==null)}
 test("map scale rejects extreme precision") {check(mapScaleDistanceMeters(bad,1000)==null)}
 test("fuel rejects extreme scale") {check(estimateFieldFuel(bad,one,10)==null&&estimateFieldFuel(one,bad,10)==null)}
 test("power rejects extreme scale") {check(estimateFieldPower(bad,one,100)==null&&estimateFieldPower(one,bad,100)==null)}
 test("supply rejects extreme scale") {check(estimateFieldSupplies(one,1,one,bad,0)==null)}
 test("route multiplier rejects extreme scale") {check(estimateFieldRouteBudget(1000.0,bad,one,0,null,0)==null)}
 test("six decimal digits accepted") {check(estimateFieldTravel(BigDecimal("0.000001"),one,0)?.movingMinutes==1L)}
 test("parser unchanged decimal comma") {check(parseFieldDecimal(" 12,123456 ")==BigDecimal("12.123456"))}
 test("parser rejects exponent") {check(parseFieldDecimal("1e2")==null)}
 test("travel normal") {check(estimateFieldTravel(BigDecimal("15"),BigDecimal("5"),10)==FieldTravelEstimate(180,190))}
 test("fuel normal") {check(estimateFieldFuel(BigDecimal("100"),BigDecimal("8"),25)?.withReserveLiters==BigDecimal("10.00"))}
 test("power normal") {check(estimateFieldPower(BigDecimal("100"),BigDecimal("10"),80)?.runtimeHours==BigDecimal("8.00"))}
 test("money parser unchanged") {check(parseFieldMoneyKopecks("100,05")==10005L)}
 data class Owner(val id:String,val targets:List<String>)
 fun owners(vararg rows:Owner)=uniqueSearchOwners(rows.toList(),uniqueSearchRecords(rows.toList(),Owner::id),Owner::id,Owner::targets)
 test("one valid owner") {check(owners(Owner("a",listOf("x")))["x"]?.id=="a")}
 test("same owner repeated target") {check(owners(Owner("a",listOf("x","x")))["x"]?.id=="a")}
 test("two valid owners ambiguous") {check("x" !in owners(Owner("a",listOf("x")),Owner("b",listOf("x"))))}
 test("duplicate owner blocks valid other claim") {check("x" !in owners(Owner("a",listOf("x")),Owner("a",listOf("y")),Owner("b",listOf("x"))))}
 test("blank owner blocks valid claim") {check("x" !in owners(Owner("",listOf("x")),Owner("a",listOf("x"))))}
 test("invalid claim cannot become valid later") {check("x" !in owners(Owner("",listOf("x")),Owner("a",listOf("x")),Owner("a2",listOf("x"))))}
 test("other target independent") {check(owners(Owner("a",listOf("x","y")),Owner("b",listOf("x")))["y"]?.id=="a")}
 test("blank target not indexed") {check(owners(Owner("a",listOf(" "))).isEmpty())}
 test("owner index cancellation") {var n=0;val rows=listOf(Owner("a",listOf("x","y")));check(runCatching {uniqueSearchOwners(rows,uniqueSearchRecords(rows,Owner::id),Owner::id,Owner::targets){if(++n==2)throw InterruptedException()}}.exceptionOrNull() is InterruptedException)}
 test("10k owner claims") {val rows=(0 until 10000).map {Owner("$it",listOf("x$it","shared"))};val index=uniqueSearchOwners(rows,uniqueSearchRecords(rows,Owner::id),Owner::id,Owner::targets);check(index.size==10000&&"shared" !in index)}
 println("TOTAL $count passed")
}
