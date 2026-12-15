package ru.dikora.app.data.ai
import ru.dikora.app.data.search.*
import java.time.Instant
import java.time.ZoneId
import kotlin.random.Random
fun main() {
 var passed=0; var failed=0
 fun test(name:String, block:()->Unit){try{block();passed++;println("PASS $name")}catch(e:Throwable){failed++;println("FAIL $name: ${e.message}")}}
 val now=Instant.parse("2026-12-12T12:00:00Z").toEpochMilli(); val day=86_400_000L; val year=searchYearStart(now,ZoneId.of("Europe/Moscow"))
 fun row(id:Int,module:GlobalSearchModule=GlobalSearchModule.JOURNAL,date:Long?=now-id*day,favorite:Boolean?=false,title:String="Запись $id",rank:Int=0,category:String?="Поездка",status:String?="Готово",photos:Boolean?=null,links:Boolean?=null)=GlobalSearchResult(module,GlobalSearchTarget.JOURNAL_OUTING,id.toString(),"${module.name}:$id",title,"",category,status,date,favorite,rank,hasPhotos=photos,hasLinks=links)
 fun collect(rows:List<GlobalSearchResult>,s:GlobalSearchSelection=GlobalSearchSelection())=GlobalSearchCollector(s,now,year).apply{rows.forEach(::add)}.finish()
 val rows=(1..100).map{row(it,favorite=it==95)}
 test("favorite beyond former cap"){val r=collect(rows,GlobalSearchSelection(favoritesOnly=true));check(r.results.single().recordId=="95"&&r.limitedModules.isEmpty())}
 test("oldest before cap"){val r=collect(rows,GlobalSearchSelection(sort=GlobalSearchSort.OLDEST));check(r.results.first().recordId=="100"&&r.results.last().recordId=="61")}
 test("newest before cap"){val r=collect((1..100).map{row(it,rank=100-it)},GlobalSearchSelection(sort=GlobalSearchSort.NEWEST));check(r.results.first().recordId=="1"&&r.results.last().recordId=="40")}
 test("title before cap"){check(collect(rows+row(101,title="Альфа",rank=3),GlobalSearchSelection(sort=GlobalSearchSort.TITLE)).results.first().recordId=="101")}
 test("relevance primary"){check(collect(rows+row(101,date=now,rank=3)).results.none{it.recordId=="101"})}
 test("exact count and limit"){val r=collect(rows);check(r.results.size==40&&r.matchingCounts[GlobalSearchModule.JOURNAL]==100&&r.limitedModules==setOf(GlobalSearchModule.JOURNAL))}
 test("exact 40 not truncated"){check(collect(rows.take(40)).limitedModules.isEmpty())}
 test("independent caps"){val r=collect(rows+rows.map{it.copy(module=GlobalSearchModule.MAP,resultKey="MAP:${it.recordId}")});check(r.results.size==80&&r.matchingCounts.size==2&&r.limitedModules.size==2)}
 test("module scope"){check(collect(rows,GlobalSearchSelection(module=GlobalSearchModule.MAP)).results.isEmpty())}
 test("rare category beyond cap"){check(collect(rows+row(101,category="Редкий"),GlobalSearchSelection(category="Редкий")).results.single().recordId=="101")}
 test("category status intersection"){check(collect(listOf(row(1,category="А",status="Б"),row(2,category="А",status="В")),GlobalSearchSelection(category="А",status="В")).results.single().recordId=="2")}
 test("facets survive zero matches"){val r=collect(listOf(row(1,category="А",status="Б"),row(2,category="В",status="Г")),GlobalSearchSelection(category="Нет"));check(r.results.isEmpty()&&r.categories==listOf("А","В")&&r.statuses==listOf("Б","Г"))}
 test("facets bounded and scoped"){val r=collect((1..100).map{row(it,category="C$it")}+row(101,module=GlobalSearchModule.MAP,category="MAP"),GlobalSearchSelection(module=GlobalSearchModule.JOURNAL));check(r.categories.size==8&&"MAP" !in r.categories)}
 test("community both flags"){val rs=listOf(row(1,GlobalSearchModule.COMMUNITY,photos=true,links=false),row(2,GlobalSearchModule.COMMUNITY,photos=true,links=true),row(3,GlobalSearchModule.COMMUNITY,photos=null,links=true));check(collect(rs,GlobalSearchSelection(module=GlobalSearchModule.COMMUNITY,photosOnly=true,linkedOnly=true)).results.single().recordId=="2")}
 test("community flags not global"){check(collect(rows,GlobalSearchSelection(photosOnly=true,linkedOnly=true)).results.size==40)}
 test("recent inclusive future and unknown excluded"){val rs=listOf(row(1,date=now-7*day),row(2,date=now-7*day-1),row(3,date=now+1),row(4,date=null));check(collect(rs,GlobalSearchSelection(recentOnly=true)).results.single().recordId=="1")}
 test("30 day boundary"){check(collect(listOf(row(1,date=now-30*day),row(2,date=now-30*day-1)),GlobalSearchSelection(period=SearchPeriod.LAST_30_DAYS)).results.single().recordId=="1")}
 test("year boundary"){check(collect(listOf(row(1,date=year),row(2,date=year-1)),GlobalSearchSelection(period=SearchPeriod.CURRENT_YEAR)).results.single().recordId=="1")}
 test("year timezone"){check(searchYearStart(Instant.parse("2026-12-31T22:00:00Z").toEpochMilli(),ZoneId.of("Europe/Moscow"))==Instant.parse("2026-12-31T21:00:00Z").toEpochMilli())}
 test("unknown invalid dates last"){val rs=listOf(row(1,date=null),row(2,date=0),row(3,date=Long.MAX_VALUE),row(4,date=1));check(collect(rs,GlobalSearchSelection(sort=GlobalSearchSort.OLDEST)).results.map{it.recordId}.take(2)==listOf("4","3"))}
 test("diagnostics preserved"){val err=mapOf(GlobalSearchModule.MAP to "Ошибка");val r=GlobalSearchCollector(GlobalSearchSelection(),now,year).finish(err,err);check(r.errors==err&&r.warnings==err)}
 test("deterministic ties"){val rs=(1..100).map{row(it,title="Одинаково",date=now)};check(collect(rs).results==collect(rs.reversed()).results)}
 test("randomized 5000 rows agrees with exhaustive sort"){val rand=Random(73);val rs=(1..5000).map{row(it,date=if(it%19==0)null else now-rand.nextLong(100*day),rank=rand.nextInt(4),favorite=it%3==0,title="Запись ${rand.nextInt(100)}")};for(sort in GlobalSearchSort.entries){val s=GlobalSearchSelection(favoritesOnly=true,sort=sort);check(collect(rs,s).results==rs.filter{s.matches(it,now,year)}.sortedWith(globalSearchOrder(sort)).take(40))}}
 test("secret marker not indexed"){check(globalSearchRelevance("скрыто","password=secret123",emptyList())==null)}
 test("coordinate marker not indexed"){check(globalSearchRelevance("координаты","Точка",listOf("55.12 37.12"))==null)}
 test("real word still matches"){check(globalSearchRelevance("координаты","Координаты маршрута",emptyList())==1)}
 test("multiple terms around redaction"){check(globalSearchRelevance("поход лес","Поход password=secret123 лес",emptyList())!=null)}
 test("display redaction retained"){check(sanitizeText("password=secret123").contains("[скрыто]"))}
 val manager=DialogueContextManager();fun history(text:String)=listOf(AiMessage(role=AiMessageRole.USER,text=text))
 test("duration not summer"){check(AiEntityExtractor.extract("Палатке пять лет").season==null)}
 test("flight not summer"){check(AiEntityExtractor.extract("Летим в отпуск").season==null)}
 test("summer inflection"){check(AiEntityExtractor.extract("летняя рыбалка").season=="лето")}
 test("explicit summer"){check(AiEntityExtractor.extract("Как ловить летом?").season=="лето")}
 test("competing seasons"){check(AiEntityExtractor.extract("рыбалка зимой и летом").season==null)}
 test("aliases not ambiguity"){check(AiEntityExtractor.distinctSpecies(AiEntityExtractor.extract("щука").species).size==1)}
 test("multiple species not guessed"){check(manager.enrichQueryWithContext("Подробнее",history("Щука и судак"))=="Подробнее")}
 test("single species retained"){check(manager.enrichQueryWithContext("Подробнее",history("Щука")).contains("щук",true))}
 test("multiple gear not guessed"){check(manager.enrichQueryWithContext("Подробнее",history("Палатка и горелка"))=="Подробнее")}
 test("ambiguous fishing reference not routed from prior"){check(!AiTopicRouting.resolve("какие блесны для нее подходят?",AiMode.LOCAL,AiLaunchContext(),listOf("Щука и судак")).inherited)}
 test("single fishing reference routed from prior"){check(AiTopicRouting.resolve("какие блесны для нее подходят?",AiMode.LOCAL,AiLaunchContext(),listOf("Щука")).inherited)}
 val books=(1..100).map{row(it,GlobalSearchModule.KNOWLEDGE,photos=it%2==0,links=it>97)}
 val sourceOnly=GlobalSearchSelection(module=GlobalSearchModule.KNOWLEDGE,linkedOnly=true)
 test("060 source filter before cap"){check(collect(books,sourceOnly).results.map{it.recordId}.toSet()==setOf("98","99","100"))}
 test("060 both flags before cap"){check(collect(books,sourceOnly.copy(photosOnly=true)).results.map{it.recordId}.toSet()==setOf("98","100"))}
 test("060 covers count before truncation"){check(collect(books,sourceOnly.copy(linkedOnly=false,photosOnly=true)).matchingCounts[GlobalSearchModule.KNOWLEDGE]==50)}
 test("060 unknown is not a link"){check(collect(listOf(row(1,GlobalSearchModule.KNOWLEDGE)),sourceOnly).results.isEmpty())}
 test("060 other modules unaffected"){check(collect(rows,sourceOnly.copy(module=GlobalSearchModule.JOURNAL)).results.size==40)}
 println("$passed scenarios passed, $failed failed");check(failed==0)
}
