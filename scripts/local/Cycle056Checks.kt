package ru.dikora.app.localchecks

import ru.dikora.app.data.*
import ru.dikora.app.data.map.*
import ru.dikora.app.data.weather.*
import ru.dikora.app.data.knowledge.*

fun main() {
    var count = 0
    fun test(label: String, run: () -> Unit) { run(); println("PASS $label"); count++ }
    val now = 40_000_000L
    val owner = WeatherLocation("a","Берег",latitude=65.000049,longitude=179.125678)
    val point = WeatherForecastPoint(now-1000, temperatureC=0.0)
    val f = WeatherForecast("a",now-1000,now+60000,"provider","credit",point)
    fun snapshot(rows: List<WeatherForecast>, locs: List<WeatherLocation> = listOf(owner)) =
        WeatherLoadResult.Success(locs,emptyList(),rows)
    test("049 same ID even with identical payload excluded at home") {
        check(selectHomeWeatherPreview(snapshot(listOf(f,f)),now).forecast==null)
    }
    test("049 duplicate owners excluded at home") {
        check(selectHomeWeatherPreview(snapshot(listOf(f),listOf(owner,owner)),now).forecast==null)
    }
    test("049 stale cache cannot surface on Now") { check(f.copy(validUntil=now).nearbySample(now)==null) }
    test("049 no timestamp-only current point") {
        val hourly=point.copy(time=now+1000)
        check(f.copy(current=WeatherForecastPoint(now),hourly=listOf(hourly)).nearbySample(now)==ForecastSample(hourly,true))
    }
    test("049 wind-only remains visible outside home") {
        val g=f.copy(current=WeatherForecastPoint(now,windDirectionDegrees=0))
        check(g.nearbySample(now)!=null && g.nearbySample(now,true)==null)
    }
    test("049 exact future cutoff allowed") { check(f.copy(current=null,hourly=listOf(point.copy(time=now+7200000))).nearbySample(now)!!.upcoming) }
    test("049 far future not current") { check(f.copy(current=null,hourly=listOf(point.copy(time=now+7200001))).nearbySample(now)==null) }
    test("049 nonfinite temperature rejected") { check(f.copy(current=point.copy(temperatureC=Double.NaN)).nearbySample(now)==null) }
    val many = (1..500).map { point.copy(time=now+it) }
    test("050 all 500 points exactly once") {
        val pages=(0 until 42).map { forecastPage(many,it) }
        check(pages.all { it.points.size<=12 && it.pages==42 } && pages.flatMap { it.points }==many)
    }
    test("050 no trailing empty page") { check(forecastPage(many.take(24),Int.MAX_VALUE).let { it.number==2 && it.points.size==12 }) }
    test("050 page lower bound") { check(forecastPage(many,Int.MIN_VALUE).points.first()==many.first()) }
    test("050 empty timestamps filtered") { check(forecastPage(listOf(WeatherForecastPoint(now)),0).pages==0) }
    test("050 zero values are kept") { check(forecastPage(listOf(point),0).points.single()==point) }
    val bounds=OfflineMapCoverage(50.0,30.0,65.0,42.0)
    fun stop(id:String, lat:Double,lon:Double)=RouteStop(id,id,PlaceCoordinates(lat,lon))
    val stops=listOf(stop("a",60.0,32.0),stop("b",60.0,35.0),stop("c",60.0,44.0))
    fun report(s:List<RouteStop>, close:Boolean=false, box:OfflineMapCoverage?=bounds) =
        routeCoverageReport(SavedRoute("r","Маршрут",s,close),box)
    test("052 closing leg points to start") { check(report(stops,true).examples==listOf(LegProblem(1,2,LegIssue.OUTSIDE),LegProblem(2,0,LegIssue.OUTSIDE))) }
    test("052 duplicate stop invalidates both legs") { check(report(stops+stops.first()).examples.count { it.issue==LegIssue.MISSING }==2) }
    test("052 no interpolation over absent stop") { check(report(stops+RouteStop("x","",null)).examples.last().issue==LegIssue.MISSING) }
    test("052 no bounds no invented details") { check(report(stops,true,null).let { it.examples.isEmpty() && it.legs.unknown==3 }) }
    test("052 bounded example list preserves totals") {
        val r=report((1..100).map { stop("s$it",60.0,43.0) })
        check(r.examples.size==5 && r.legs.sampledOutside==99)
    }
    test("052 narrow gap across antimeridian between samples") {
        val s=listOf(stop("x",65.0,179.91),stop("y",65.0,-179.95))
        check(report(s,false,OfflineMapCoverage(64.0,-179.99999,66.0,179.99999)).legs.sampledOutside==1)
    }
    test("052 antimeridian endpoint with opposite notation") {
        val s=listOf(stop("x",65.0,179.9),stop("y",65.0,-180.0))
        check(report(s,false,OfflineMapCoverage(64.0,179.0,66.0,180.0)).legs.sampledInside==1)
    }
    test("052 peak between samples on a northern arc") {
        val a=stop("a",60.0,35.0)
        val b=stop("b",60.0,35.2)
        val leg=OfflineGeodesy.leg(a.coordinates!!,b.coordinates!!)!!
        val mid=OfflineGeodesy.destination(a.coordinates,leg.bearingDegrees!!,leg.meters/2)!!
        val r=report(listOf(a,b),false,OfflineMapCoverage(59.0,34.0,mid.latitude-0.0000001,36.0))
        check(r.legs.sampledOutside==1)
    }
    val article=KnowledgeArticle("a","Карточка",KnowledgeCategory.FISH,"Кратко","Текст",null,"","","Источник",null,
        KnowledgeSourceStatus.NEEDS_VERIFICATION,null,true,1)
    val tax=KnowledgeEvidence(KnowledgeEvidenceKind.TAXONOMY,"2026-03-01","https://example.org/tax")
    val rus=tax.copy(kind=KnowledgeEvidenceKind.RUSSIAN_OCCURRENCES)
    val linked=article.copy(evidence=listOf(rus,tax,tax))
    test("053 no sources filter") { check(KnowledgeSourceFilter.NONE.accepts(article)) }
    test("053 external reference alone is not taxonomy evidence") {
        val row=article.copy(sourceUrl=tax.sourceUrl)
        check(KnowledgeSourceFilter.LINK.accepts(row) && !KnowledgeSourceFilter.TAXONOMY.accepts(row))
    }
    test("053 evidence only counts as a link") { check(KnowledgeSourceFilter.LINK.accepts(linked)) }
    test("053 scope deduplicated and sorted") { check(linked.sourceScopes()==listOf(tax,rus)) }
    test("053 foreign scope excluded") { check(!KnowledgeSourceFilter.SAFETY.accepts(linked)) }
    test("053 Russian records not lost") { check(KnowledgeSourceFilter.RUSSIA.accepts(linked)) }
    test("053 malformed link provides no evidence") {
        val bad=article.copy(evidence=listOf(tax.copy(sourceUrl="https:///empty")))
        check(bad.scopeSummary().isEmpty() && KnowledgeSourceFilter.NONE.accepts(bad))
    }
    test("053 filter never upgrades status") { check(linked.scopeSummary().contains("2026-03-01") && linked.sourceStatus==KnowledgeSourceStatus.NEEDS_VERIFICATION) }
    val place=PlaceEntry("a","Лес","",1,latitude=56.0,longitude=40.0)
    val outside=place.copy(id="b",longitude=45.0,isFavorite=true)
    test("055 place boundaries favorites and missing coordinates") {
        check(savedPlaceCoverage(listOf(place,outside,place.copy(id="c",latitude=null)),bounds)==SavedPlaceCoverage(1,1,1,1))
    }
    test("055 invalid coordinates unknown") { check(savedPlaceCoverage(listOf(place.copy(longitude=Double.NaN)),bounds).unknown==1) }
    test("055 duplicate places unknown") { check(savedPlaceCoverage(listOf(place,place),bounds).unknown==2) }
    test("055 without map everything unknown") { check(savedPlaceCoverage(listOf(place,outside),null).unknown==2) }
    test("055 mixed reasons conserve raw forecast count") {
        val c=inspectWeatherCache(snapshot(listOf(f,f,f.copy(locationId="b"),f.copy(locationId="c",fetchedAt=0L)),listOf(owner,owner.copy(id="c"))),now)
        check(c.ambiguous==2 && c.missingOwner==1 && c.invalidPayload==1 && c.excluded==4)
    }
    val met=f.copy(sourceName=MET_SOURCE_NAME,metCache=MetCacheMetadata("65","179.1256",null),hourly=listOf(point.copy(time=now+1)))
    test("056 coordinate precision shared") { check(met.belongsTo(owner)) }
    test("056 negative longitude truncated toward zero") { check(owner.copy(longitude=-179.125678).metCoordinates()!!.second=="-179.1256") }
    test("056 different location blocks home") { check(selectHomeWeatherPreview(snapshot(listOf(met),listOf(owner.copy(latitude=62.0))),now).forecast==null) }
    test("056 provider mismatch") { check(!met.copy(sourceName="other").belongsTo(owner)) }
    test("056 coordinates absent") { check(!met.belongsTo(owner.copy(latitude=null))) }
    test("056 invalid latitude") { check(owner.copy(latitude=Double.NaN).metCoordinates()==null) }
    println("$count scenarios passed")
}
