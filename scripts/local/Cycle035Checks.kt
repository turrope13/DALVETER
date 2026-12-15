import ru.dikora.app.data.weather.*
import ru.dikora.app.data.*
import ru.dikora.app.data.map.*
import java.time.*

fun main() {
    var passed = 0
    fun test(name: String, body: () -> Unit) { body(); passed++; println("PASS $name") }
    fun rejected(body: () -> Unit) { check(runCatching(body).isFailure) }
    val now = Instant.parse("2026-01-02T00:30:00Z").toEpochMilli()
    val a = WeatherObservation(id="a", observedAt=now, locationName="Лесное озеро", comment="Сильный ветер", isFavorite=true)
    val b = a.copy(id="b", observedAt=now-3600000, locationName="Ёлки", comment="Снег", isFavorite=false, mapPlaceId="m")
    val loc = WeatherLocation(id="l",name="Лесное озеро")
    val linked = WeatherLocation(id="ml",name="Другой адрес",mapPlaceId="m")
    val gps = WeatherLocation(id="g",name="Лесное озеро", latitude=60.0,longitude=30.0)
    val records = listOf(a,b); val places = listOf(loc,linked,gps); val utc = ZoneOffset.UTC
    fun query(q:String="",id:String?=null,from:LocalDate?=null,to:LocalDate?=null,fav:Boolean=false,zone:ZoneId=utc,rows:List<WeatherObservation> = records,locations:List<WeatherLocation> = places) = filterWeatherDiary(rows,locations,q,id,from,to,fav,zone)
    test("matching across fields and word order") { check(query("ветер озеро")==listOf(a)) }
    test("Russian yo normalization") { check(query("елки снег")==listOf(b)) }
    test("favorite filter") { check(query(fav=true)==listOf(a)) }
    test("stable date ordering") { check(query(rows=records.reversed())==records) }
    test("missing place fails closed") { check(query(id="missing").isEmpty()) }
    test("ambiguous place fails closed") { check(query(id="l",locations=places+loc.copy(name="другое")).isEmpty()) }
    test("named place cannot absorb linked observation") { check(query(id="l",rows=records+b.copy(id="c",locationName=loc.name))==listOf(a)) }
    test("linked place matches ID not name") { check(query(id="ml")==listOf(b)) }
    test("GPS does not claim name-only observation") { check(query(id="g").isEmpty()) }
    test("conflicting copies excluded before search") { check(query("ветер",rows=records+a.copy(comment="снег")).isEmpty()) }
    test("identical copies collapse") { check(query(rows=records+a)==records) }
    test("invalid identity and time excluded") { check(query(rows=records+a.copy(id=" ")+a.copy(id="c",observedAt=0))==records) }
    test("invalid interval") { check(query(from=LocalDate.of(2026,1,3),to=LocalDate.of(2026,1,2)).isEmpty()) }
    test("UTC day boundary") { check(query(from=LocalDate.of(2026,1,2))==listOf(a)) }
    test("local day boundary") { check(query(from=LocalDate.of(2026,1,2),zone=ZoneOffset.ofHours(3))==records) }
    test("punctuation-only query rejected") { check(query("---").isEmpty()) }
    test("long query rejected") { check(query("а".repeat(257)).isEmpty()) }
    test("invalid weather query avoids grouping rows") {
        val unreadable=object:AbstractList<WeatherObservation>() {override val size=10000;override fun get(index:Int):WeatherObservation=error("Must not read")}
        check(query("!",rows=unreadable).isEmpty())
    }
    test("blank weather location identity rejected") { check(query(id="",locations=listOf(loc.copy(id=""))).isEmpty()) }
    test("blank linked location rejected") { check(query(id="ml",locations=listOf(linked.copy(mapPlaceId="")),rows=listOf(b.copy(mapPlaceId=""))).isEmpty()) }
    test("invalid copy cannot disambiguate linked location") { check(query(id="ml",locations=listOf(linked,linked.copy(mapPlaceId=""))).isEmpty()) }
    test("stable identity tie") { check(query(rows=listOf(a.copy(id="z"),a)).map{it.id}==listOf("a","z")) }
    test("large collection full search") { val rows=(1..10000).map{a.copy(id=it.toString(),comment=if(it==10000) "редкость" else "ветер")}; check(query("редкость",rows=rows).single().id=="10000") }
    test("exact observation snapshot accepted") { check(requireWeatherRecord(records,"a",a,WeatherObservation::id)==a) }
    test("stale observation rejected") { rejected { requireWeatherRecord(records,"a",a.copy(comment="старое"),WeatherObservation::id) } }
    test("same version changed data rejected") { rejected { requireWeatherRecord(records,"a",a.copy(temperatureC=12.0),WeatherObservation::id) } }
    test("missing record rejected") { rejected { requireWeatherRecord(records,"missing",null,WeatherObservation::id) } }
    test("duplicate even identical mutation rejected") { rejected { requireWeatherRecord(records+a,"a",a,WeatherObservation::id) } }
    test("blank key rejected") { rejected { requireWeatherRecord(listOf(a.copy(id="")),"",null,WeatherObservation::id) } }
    test("changed location rejected") { rejected { requireWeatherRecord(places,"l",loc.copy(isFavorite=true),WeatherLocation::id) } }
    val forecast=WeatherForecast("l",now-1000,now+1000,"test","test",WeatherForecastPoint(now-1000,temperatureC=0.0))
    fun forecasts(fs:List<WeatherForecast>, ls:List<WeatherLocation> = places)=confirmedWeatherForecasts(WeatherLoadResult.Success(ls,records,fs),now)
    test("valid cache confirmed") { check(forecasts(listOf(forecast))==listOf(forecast)) }
    test("stale cache still attributable") { check(forecasts(listOf(forecast.copy(validUntil=now))).size==1) }
    test("orphan cache excluded") { check(forecasts(listOf(forecast.copy(locationId="missing"))).isEmpty()) }
    test("ambiguous location cache excluded") { check(forecasts(listOf(forecast),places+loc).isEmpty()) }
    test("ambiguous forecast cache excluded") { check(forecasts(listOf(forecast,forecast.copy(sourceName="other"))).isEmpty()) }
    test("future cache excluded") { check(forecasts(listOf(forecast.copy(fetchedAt=now+1))).isEmpty()) }
    test("empty cache excluded") { check(forecasts(listOf(forecast.copy(current=null))).isEmpty()) }
    val p=PlaceEntry("p","Озеро","",1L,latitude=60.0,longitude=30.0)
    test("MAP valid selection") { check(weatherMapPlaces(listOf(p))==listOf(p)) }
    test("MAP conflicting identity rejected") { check(weatherMapPlaces(listOf(p,p.copy(name="другое"))).isEmpty()) }
    test("MAP identical copies collapse") { check(weatherMapPlaces(listOf(p,p))==listOf(p)) }
    test("MAP missing coordinate pair rejected") { check(weatherMapPlaces(listOf(p.copy(latitude=null))).isEmpty()) }
    test("MAP bad coordinates rejected") { check(weatherMapPlaces(listOf(p.copy(latitude=Double.NaN),p.copy(id="other",longitude=181.0))).isEmpty()) }
    test("MAP named place without coordinates allowed") { check(weatherMapPlaces(listOf(p.copy(latitude=null,longitude=null))).size==1) }
    test("MAP blank identity rejected") { check(weatherMapPlaces(listOf(p.copy(id=""))).isEmpty()) }
    val site=loc.copy(mapPlaceId=p.id,name=p.name,latitude=p.latitude,longitude=p.longitude)
    val cache=WeatherForecast(site.id,now-10,now+60000,"provider","credit",WeatherForecastPoint(now-1000,temperatureC=12.0))
    val fieldData=WeatherLoadResult.Success(listOf(site),emptyList(),listOf(cache))
    test("062 current field weather") { check(fieldForecast(fieldData,p,now)==cache) }
    test("062 moved map place") { check(fieldForecast(fieldData,p.copy(latitude=61.0),now)==null) }
    test("062 detached coordinates") { check(!matchesWeatherPlace(site,p.copy(latitude=null,longitude=null))) }
    test("062 same name new id") { check(!matchesWeatherPlace(site,p.copy(id="other"))) }
    test("062 two owners same map point") { check(fieldForecast(fieldData.copy(locations=listOf(site,site.copy(id="2"))),p,now)==null) }
    test("062 conflicting payloads") { check(fieldForecast(fieldData.copy(forecasts=listOf(cache,cache)),p,now)==null) }
    test("062 invalid location weather link") { check(!matchesWeatherPlace(site.copy(latitude=91.0),p.copy(latitude=91.0))) }
    test("062 selected forecast wins over first") { check(weatherStartId(listOf(linked,site),site.id,null,null)==site.id) }
    test("062 deleted destination never redirects") { check(weatherStartId(listOf(linked),site.id,null,linked.id)==null) }
    test("062 ambiguous deep link") { check(weatherStartId(listOf(site,site),site.id,null,null)==null) }
    test("062 missing map never redirects") { check(weatherStartId(listOf(site),null,"bad",site.id)==null) }
    test("062 no target uses available default") { check(weatherStartId(listOf(site),null,null,null)==site.id) }
    println("Cycle 035: $passed scenarios")
}
