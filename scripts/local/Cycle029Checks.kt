package ru.dikora.app.data.search
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.*
import java.time.Instant
import kotlin.random.Random
fun main() {
 var passed=0;var failed=0
 fun test(name:String,block:()->Unit){try{block();passed++;println("PASS $name")}catch(e:Throwable){failed++;println("FAIL $name: ${e.message}")}}
 val a=RouteStop("a","Лесная стоянка",PlaceCoordinates(55.123456,37.123456));val b=RouteStop("b","Берег озера",PlaceCoordinates(55.2,37.2))
 val r=SavedRoute("route-secret-id","Ёлочный поход",listOf(a,b));val closed=r.copy(id="closed",title="Возвращение",returnToStart=true)
 fun hit(q:String,route:SavedRoute=r)=routeSearchResult(normalizeGlobalSearch(q),route)
 test("route title exact"){check(hit("елочный поход")?.relevance==0)}
 test("route title prefix"){check(hit("елочный")?.relevance==1)}
 test("stop title"){check(hit("стоянка")?.relevance==2)}
 test("terms from two stops"){check(hit("озера лесная")?.relevance==3)}
 test("title and stop"){check(hit("поход берег")?.relevance==3)}
 test("route type"){check(hit("кольцевой",closed)!=null&&hit("кольцевой")==null)}
 test("generic category"){check(hit("маршрут")?.category=="Маршрут")}
 test("no coordinate indexing"){check(hit("55.123456")==null&&hit("37.123456")==null)}
 test("no id indexing"){check(hit("route-secret-id")==null)}
 test("redact secrets in stops"){val x=r.copy(stops=listOf(a.copy(title="Лес password=secret123"),b));check(hit("secret123",x)==null&&hit("лес",x)?.description?.contains("secret123")==false)}
 test("redact secrets in title"){val x=r.copy(title="Поход token=secret456");check(hit("secret456",x)==null&&hit("поход",x)?.title?.contains("secret456")==false)}
 test("unknown metadata"){val x=hit("поход")!!;check(x.timestamp==null&&x.isFavorite==null&&x.fieldModePlanId==null&&x.fieldModePlaceId==null)}
 test("distance explicit straight line"){check(hit("поход")!!.description.contains("км по прямой"))}
 test("incomplete route"){val x=hit("поход",r.copy(stops=listOf(a,b.copy(coordinates=null))))!!;check(x.status=="Длина не подтверждена"&&!x.description.contains("км по прямой"))}
 test("one stop"){check(hit("поход",r.copy(stops=listOf(a)))?.status=="Длина не подтверждена")}
 test("zero stops"){check(hit("поход",r.copy(stops=emptyList()))?.status=="Длина не подтверждена")}
 test("closure length"){check(kotlin.math.abs(closed.geometry().completeMeters!!-2*r.geometry().completeMeters!!)<1e-6)}
 test("stable target"){val x=hit("поход")!!;check(x.target==GlobalSearchTarget.MAP_ROUTE&&x.module==GlobalSearchModule.MAP&&x.recordId==r.id&&x.resultKey=="MAP:MAP_ROUTE:${r.id}")}
 test("bounded summary"){val x=hit("поход",r.copy(title="Поход "+"я".repeat(500),stops=(1..20).map{a.copy(id="$it",title="А".repeat(1000))}))!!;check(x.title.length<=180&&x.description.length<=240)}
 test("blank query"){check(hit("")==null)}
 test("long query"){check(hit("а".repeat(257))==null)}
 test("blank id"){check(hit("поход",r.copy(id=" "))==null)}
 test("stale selection"){check(resolveSavedRoute(listOf(r,closed),"deleted")==null)}
 test("exact selection"){check(resolveSavedRoute(listOf(r,closed),closed.id)==closed)}
 test("ambiguous selection"){check(resolveSavedRoute(listOf(r,r.copy(title="Other")),r.id)==null)}
 test("blank selection"){check(resolveSavedRoute(listOf(r.copy(id="")),"")==null)}
 test("filter entire library"){val lib=(1..101).map{r.copy(id="$it",title="Маршрут $it",stops=if(it==95)listOf(a.copy(title="Уникальная переправа"))else emptyList())};check(filterSavedRoutes(lib,"переправа").single().id=="95")}
 test("filter ambiguous globally"){check(filterSavedRoutes(listOf(r,r.copy(title="Другой"),closed),"поход").isEmpty())}
 test("blank filter unique"){check(filterSavedRoutes(listOf(r,closed,r.copy(id="")),"  ")==listOf(r,closed))}
 test("filter long input"){check(filterSavedRoutes(listOf(r),"а".repeat(257)).isEmpty())}
 test("filter no match"){check(filterSavedRoutes(listOf(r),"пустыня").isEmpty())}
 test("route statistics complete and incomplete"){val x=personalRouteStatistics(listOf(r,closed,r.copy(id="missing",stops=listOf(a))));check(x.routes==3&&x.completeRoutes==2&&x.incompleteRoutes==1&&x.stops==5L)}
 test("route statistics exclude duplicate and blank identities"){val x=personalRouteStatistics(listOf(r,r.copy(title="Conflict"),closed,r.copy(id="")));check(x.routes==1&&x.excludedRouteCount==3&&x.completeRoutes==1)}
 test("route statistics do not count unknown distances"){val x=personalRouteStatistics(listOf(r.copy(stops=listOf(a,b.copy(coordinates=null)))));check(x.completeRoutes==0&&x.incompleteRoutes==1&&x.plannedDirectMeters==0.0)}
 val now=Instant.parse("2026-12-12T12:00:00Z").toEpochMilli();val year=searchYearStart(now);val row=hit("поход")!!
 fun collect(s:GlobalSearchSelection,rows:List<GlobalSearchResult> = listOf(row))=GlobalSearchCollector(s,now,year).apply{rows.forEach(::add)}.finish()
 test("MAP filter"){check(collect(GlobalSearchSelection(module=GlobalSearchModule.MAP)).results==listOf(row))}
 test("JOURNAL filter"){check(collect(GlobalSearchSelection(module=GlobalSearchModule.JOURNAL)).results.isEmpty())}
 test("unknown date excluded"){check(collect(GlobalSearchSelection(period=SearchPeriod.LAST_30_DAYS)).results.isEmpty())}
 test("unknown favorite excluded"){check(collect(GlobalSearchSelection(favoritesOnly=true)).results.isEmpty())}
 test("category facet"){check(collect(GlobalSearchSelection(category="Маршрут")).results==listOf(row))}
 test("same id separate targets"){val place=row.copy(target=GlobalSearchTarget.MAP_PLACE,resultKey="MAP:MAP_PLACE:${r.id}");check(collect(GlobalSearchSelection(),listOf(row,place)).results.size==2)}
 test("MAP shared cap"){val rs=(1..100).map{row.copy(recordId="$it",resultKey="MAP:MAP_ROUTE:$it")};val x=collect(GlobalSearchSelection(),rs);check(x.results.size==40&&x.matchingCounts[GlobalSearchModule.MAP]==100&&GlobalSearchModule.MAP in x.limitedModules)}
 val rand=Random(29);val many=(1..5000).map{i->row.copy(recordId="$i",resultKey="MAP:$i",title=listOf("Ёлка","ель","Альфа","Бета")[rand.nextInt(4)],relevance=rand.nextInt(4),timestamp=if(i%7==0)null else rand.nextLong(-2,200),isFavorite=i%3==0)}
 fun date(x:GlobalSearchResult)=x.timestamp?.takeIf{it>0}
 fun normalized(x:GlobalSearchResult)=normalizeGlobalSearch(x.title)
 val fallback=compareBy<GlobalSearchResult>{it.relevance}.thenBy(::normalized).thenBy{it.resultKey};val known=compareBy<GlobalSearchResult>{date(it)==null}
 for(sort in GlobalSearchSort.entries)test("prepared sorting $sort independent full sort"){
 val order=when(sort){GlobalSearchSort.RELEVANCE->compareBy<GlobalSearchResult>{it.relevance}.thenByDescending(::date).thenBy(::normalized).thenBy{it.resultKey};GlobalSearchSort.NEWEST->known.thenByDescending(::date).then(fallback);GlobalSearchSort.OLDEST->known.thenBy(::date).then(fallback);GlobalSearchSort.TITLE->compareBy<GlobalSearchResult>{normalized(it)}.then(fallback)}
 check(collect(GlobalSearchSelection(sort=sort,favoritesOnly=true),many).results==many.filter{it.isFavorite==true}.sortedWith(order).take(40))}
 println("$passed scenarios passed, $failed failed");check(failed==0)
}
