package ru.dikora.app.data.ai
import ru.dikora.app.data.map.*
import ru.dikora.app.data.search.*
import ru.dikora.app.data.PlaceCoordinates
import kotlin.random.Random

fun main() {
    var passed = 0; var failed = 0
    fun test(name: String, block: () -> Unit) { try { block(); passed++; println("PASS $name") } catch(e: Throwable) { failed++; println("FAIL $name: ${e.message}") } }
    val links = mapOf("p1" to "r1", "p2" to "r1", "p3" to "r2")
    fun review(plans: Collection<String>? = listOf("p1", "p2", "p3"), routes: Collection<String> = listOf("r1", "r2"), edges: Map<String,String> = links) = reviewRouteLinks(edges, routes, plans)
    test("valid shared route is informational") { val x=review(); check(x.links==3 && x.sharedRoutes==1 && !x.needsAttention) }
    test("unreadable plans are unknown") { val x=review(null);check(x.missingPlans==null && x.ambiguousPlans==null && !x.needsAttention) }
    test("known empty plans") { val x=review(emptyList());check(x.missingPlans==3 && x.ambiguousPlans==0 && x.needsAttention) }
    test("duplicate owner not treated as missing") { val x=review(listOf("p1","p1","p2","p3"));check(x.ambiguousPlans==1 && x.missingPlans==0 && x.needsAttention) }
    test("missing owner separate from duplicate") { val x=review(listOf("p1","p1","p3"));check(x.ambiguousPlans==1 && x.missingPlans==1) }
    test("missing route counts each link") { val x=review(routes=listOf("r2"));check(x.missingRoutes==2 && x.sharedRoutes==0 && x.needsAttention) }
    test("ambiguous route counts each link") { val x=review(routes=listOf("r1","r1","r2"));check(x.ambiguousRoutes==2 && x.missingRoutes==0 && x.sharedRoutes==0 && x.needsAttention) }
    test("invalid references excluded from classifications") { val x=review(edges=links+mapOf("" to "r1","p4" to " "));check(x.links==5 && x.invalidLinks==2 && x.missingPlans==0 && x.missingRoutes==0) }
    test("blank identities not valid") {val x=review(listOf(""),listOf(""),mapOf("" to ""));check(x.invalidLinks==1 && x.missingRoutes==0 && x.missingPlans==0)}
    test("empty known sources") { val x=review(emptyList(),emptyList(),emptyMap());check(x.links==0 && !x.needsAttention && x.missingPlans==0) }
    test("case-sensitive identities") { check(review(listOf("P1","p2","p3")).missingPlans==1) }
    test("unknown plans still detects broken routes") { check(review(null,emptyList()).missingRoutes==3) }
    test("sharing counts distinct valid target IDs") { check(review(listOf("1","2","3","4"),listOf("a","b"),mapOf("1" to "a","2" to "a","3" to "b","4" to "b")).sharedRoutes==2) }
    test("randomized diagnostic matches independent direct counts") {
        val rng=Random(30)
        repeat(100) {
            val p=(0..rng.nextInt(20)).map { "p${rng.nextInt(15)}" }; val r=(0..rng.nextInt(20)).map { "r${rng.nextInt(15)}" }
            val e=(0..14).associate { "p$it" to "r${rng.nextInt(15)}" };val x=review(p,r,e)
            check(x.missingPlans==e.keys.count { it !in p } && x.ambiguousPlans==e.keys.count { key -> p.count{it==key}>1 })
            check(x.missingRoutes==e.values.count { it !in r } && x.ambiguousRoutes==e.values.count { key -> r.count{it==key}>1 })
        }
    }
    val library=(1..101).map { SavedRoute("r$it","Маршрут $it", listOf(RouteStop("s$it", if(it==99) "Особенная стоянка" else "Лес", PlaceCoordinates(55.0,37.0)))) }
    test("first page bounded") { val x=routePickerPage(library,0);check(x.routes.size==30 && x.pages==4 && x.total==101 && x.index==0) }
    test("last page bounded") { val x=routePickerPage(library,3);check(x.routes.size==11 && x.routes.last()==library.last()) }
    test("negative page clamped") { check(routePickerPage(library,-3).index==0) }
    test("large page clamped") { check(routePickerPage(library,Int.MAX_VALUE).index==3) }
    test("empty page") { val x=routePickerPage(emptyList(),5);check(x.pages==0 && x.index==0 && x.routes.isEmpty()) }
    test("exact multiple pages") { check(routePickerPage(library.take(60),1).pages==2) }
    test("no omission or overlap") { check((0..3).flatMap { routePickerPage(library,it).routes }==library) }
    test("search before paging") { val x=routePickerPage(filterSavedRoutes(library,"особенная"),3);check(x.routes.single().id=="r99" && x.index==0) }
    test("page clamp after deletion") { check(routePickerPage(library.take(30),3).index==0) }
    test("duplicate route excluded before paging") { check(filterSavedRoutes(library+library.last(),"").size==100) }
    test("coordinate fields not searchable") { check(filterSavedRoutes(library,"55.0").isEmpty()) }
    test("blank ID not shown") { check(filterSavedRoutes(library+library.first().copy(id=""),"").size==101) }
    test("search can cancel during identity indexing") {
        var calls=0; val result=runCatching { filterSavedRoutes(library,"Лес") { if(++calls==5) error("cancel") } }
        check(result.isFailure && calls==5)
    }
    test("search can cancel during filtering") {
        var calls=0; val result=runCatching { filterSavedRoutes(library,"Лес") { if(++calls==library.size+5) error("cancel") } }
        check(result.isFailure && calls==library.size+5)
    }
    test("route links index explicit relationships") { val x=linkedRoutesForSearch(library,mapOf("p1" to "r99"),setOf("p1"));check(x["p1"]?.id=="r99") }
    test("unknown link source remains empty") { check(linkedRoutesForSearch(library,null,setOf("p1")).isEmpty()) }
    test("no inference from titles") { check(linkedRoutesForSearch(library,mapOf("p1" to "Маршрут 99"),setOf("p1")).isEmpty()) }
    test("missing plan excluded") { check(linkedRoutesForSearch(library,mapOf("p1" to "r99"),emptySet()).isEmpty()) }
    test("duplicate route excluded") { check(linkedRoutesForSearch(library+library[98],mapOf("p1" to "r99"),setOf("p1")).isEmpty()) }
    test("blank owner excluded") { check(linkedRoutesForSearch(library,mapOf("" to "r99"),setOf("")).isEmpty()) }
    test("two valid plans may share route") { check(linkedRoutesForSearch(library,mapOf("p1" to "r99","p2" to "r99"),setOf("p1","p2")).size==2) }
    test("planner search linked stop title") { check(globalSearchRelevance("особенная стоянка","Экспедиция",routeSearchFields(library[98]))==2) }
    test("planner search does not index route coordinate fields") { check(globalSearchRelevance("55.0","Экспедиция",routeSearchFields(library[98]))==null) }
    test("planner search does not index route ID") { check(globalSearchRelevance("r99","Экспедиция",routeSearchFields(library[98]))==null) }
    test("planner route fields redact secret") { val r=library[98].copy(title="Поход token=secret99");check(globalSearchRelevance("secret99","Экспедиция",routeSearchFields(r))==null) }
    test("map file explicit overrides incidental plan") { check(AiTopicRouting.topicModule("План подготовки GPX") == AiModule.MAP) }
    test("MBTiles explicit overrides gear") { check(AiTopicRouting.topicModule("Комплект снаряжения и MBTiles") == AiModule.MAP) }
    test("mapsforge explicit") { check(AiTopicRouting.topicModule("Формат Mapsforge") == AiModule.MAP) }
    test("not substring file token") { check(AiTopicRouting.topicModule("Снаряжение gpxabc") == AiModule.GEAR) }
    test("route adjective detection") { check(AiTopicRouting.requiresRouteOrMapFile("Маршрутный лист")) }
    test("route adjective inflection") { check(AiTopicRouting.requiresRouteOrMapFile("маршрутными точками")) }
    test("unrelated word does not match") { check(!AiTopicRouting.requiresRouteOrMapFile("Маршрутка")) }
    test("ordinary weather still routes") { check(AiTopicRouting.topicModule("Прогноз погоды") == AiModule.WEATHER) }
    test("explicit file is new topic") { val x=AiTopicRouting.resolve("а как импортировать GPX?",AiMode.LOCAL,AiLaunchContext(),listOf("Щука"));check(x.module==AiModule.MAP && !x.inherited) }
    println("$passed scenarios passed, $failed failed"); check(failed==0)
}
