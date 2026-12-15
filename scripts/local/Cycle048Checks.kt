import ru.dikora.app.data.knowledge.*
import ru.dikora.app.data.weather.*
import java.io.ByteArrayInputStream
import java.security.MessageDigest

fun main(args: Array<String>) {
    var passed=0
    fun test(name:String, block:()->Unit){block();passed++;println("PASS $name")}
    fun sha(b:ByteArray)=MessageDigest.getInstance("SHA-256").digest(b).joinToString(""){"%02x".format(it.toInt() and 255)}
    val bytes=ByteArray(18000){it.toByte()}
    val hash=sha(bytes)
    test("valid HTTPS source") { check(isSafeKnowledgeSource("https://www.fishbase.se/summary/Esox-lucius.html")) }
    test("query and fragment allowed") { check(isSafeKnowledgeSource("https://example.org/a?x=1&y=2#ref")) }
    test("explicit 443 allowed") { check(isSafeKnowledgeSource("https://example.org:443/a")) }
    listOf(null,"","https://","https:///abc","https://a@b.test/","https://a:pw@b.test/","https://example.org:8080/a","http://example.org","javascript:alert(1)","https://example.org/a b","https://example.org/\nabc","https://example.org\\evil","https://foo_bar.test/","https://example.org/"+"a".repeat(4096)).forEachIndexed{i,v->test("unsafe URL $i"){check(!isSafeKnowledgeSource(v))}}
    test("photo SHA matches across multiple read buffers") { check(matchesKnowledgePhoto(ByteArrayInputStream(bytes),hash)) }
    test("photo mismatched bytes rejected") { check(!matchesKnowledgePhoto(ByteArrayInputStream(bytes.copyOf().apply{this[0]=42}),hash)) }
    test("photo wrong length rejected even if digest matches") { val b=ByteArray(15);check(!matchesKnowledgePhoto(ByteArrayInputStream(b),sha(b))) }
    test("photo max bytes allowed") { val b=ByteArray(500_000);check(matchesKnowledgePhoto(ByteArrayInputStream(b),sha(b))) }
    test("photo oversized rejected") { val b=ByteArray(500_001);check(!matchesKnowledgePhoto(ByteArrayInputStream(b),sha(b))) }
    test("photo malformed digest rejected") {check(!matchesKnowledgePhoto(ByteArrayInputStream(bytes),"bad"))}
    test("photo uppercase digest rejected") {check(!matchesKnowledgePhoto(ByteArrayInputStream(bytes),hash.uppercase()))}
    test("photo no-progress input rejected") { val stream=object:java.io.InputStream(){override fun read()=0;override fun read(b:ByteArray,off:Int,len:Int)=0};check(!matchesKnowledgePhoto(stream,hash)) }
    test("photo invalid negative read rejected") { val stream=object:java.io.InputStream(){override fun read()=-2;override fun read(b:ByteArray,off:Int,len:Int)=-2};check(!matchesKnowledgePhoto(stream,hash)) }
    test("photo invalid oversized read rejected") { val stream=object:java.io.InputStream(){override fun read()=1;override fun read(b:ByteArray,off:Int,len:Int)=len+1};check(!matchesKnowledgePhoto(stream,hash)) }
    test("photo never reads more than limit plus one") { var consumed=0; val stream=object:java.io.InputStream(){override fun read()=1;override fun read(b:ByteArray,off:Int,len:Int):Int{consumed+=len;return len}};check(!matchesKnowledgePhoto(stream,hash)&&consumed==500001) }
    val now=20_000_000L
    val loc=WeatherLocation(id="a",name="Лес")
    val obs=WeatherObservation(id="o",observedAt=now-5,temperatureC=4.0)
    val f=WeatherForecast("a",now-1000,now+1000,"source","credit",WeatherForecastPoint(now-1000,temperatureC=3.0))
    fun snapshot(fs:List<WeatherForecast>, ls:List<WeatherLocation> = listOf(loc))=WeatherLoadResult.Success(ls,listOf(obs),fs)
    test("current point within two hours") {check(selectHomeWeatherPreview(snapshot(listOf(f.copy(current=f.current!!.copy(time=now-7_200_000)))),now).forecast!=null)}
    test("expired sample not current just because fetch fresh") {check(selectHomeWeatherPreview(snapshot(listOf(f.copy(current=f.current!!.copy(time=now-7_200_001)))),now).observation==obs)}
    test("old current uses near-future temperature when possible") {val g=f.copy(current=f.current!!.copy(time=now-7_200_001),hourly=listOf(WeatherForecastPoint(now+500,temperatureC=8.0)));check(selectHomeWeatherPreview(snapshot(listOf(g)),now).isUpcoming)}
    test("timestamp-only future MET point not fresh") { val g=f.copy(metCache=MetCacheMetadata("1","2",null),hourly=listOf(WeatherForecastPoint(now+100)));check(g.status(now)==WeatherDataStatus.STALE&&!forecastMayServeWithoutRequest(g,now)) }
    test("zero future MET precipitation is real data") { val g=f.copy(metCache=MetCacheMetadata("1","2",null),hourly=listOf(WeatherForecastPoint(now+100,precipitationMm=0.0)));check(g.status(now)==WeatherDataStatus.CURRENT) }
    test("diagnostics current") {check(reviewWeatherCache(snapshot(listOf(f)),now)==WeatherCacheReview(1,0,0))}
    test("diagnostics stale") {check(reviewWeatherCache(snapshot(listOf(f.copy(validUntil=now))),now)==WeatherCacheReview(0,1,0))}
    test("diagnostics missing owner") {check(reviewWeatherCache(snapshot(listOf(f),emptyList()),now)==WeatherCacheReview(0,0,1))}
    test("diagnostics blank owner name") {check(reviewWeatherCache(snapshot(listOf(f),listOf(loc.copy(name=" "))),now)==WeatherCacheReview(0,0,1))}
    test("diagnostics repeated owner") {check(reviewWeatherCache(snapshot(listOf(f),listOf(loc,loc)),now)==WeatherCacheReview(0,0,1))}
    test("diagnostics repeated forecast") {check(reviewWeatherCache(snapshot(listOf(f,f)),now)==WeatherCacheReview(0,0,2))}
    test("diagnostics future cache excluded") {check(reviewWeatherCache(snapshot(listOf(f.copy(fetchedAt=now+1))),now)==WeatherCacheReview(0,0,1))}
    test("diagnostics malformed point excluded") {check(reviewWeatherCache(snapshot(listOf(f.copy(current=f.current!!.copy(humidityPercent=101)))),now)==WeatherCacheReview(0,0,1))}
    test("diagnostics mixed records conserve count") {val b=loc.copy(id="b");val g=f.copy(locationId="b",validUntil=now);check(reviewWeatherCache(snapshot(listOf(f,g,f.copy(locationId="c")),listOf(loc,b)),now)==WeatherCacheReview(1,1,1))}
    test("diagnostics large catalog") {val locations=(0..9999).map { loc.copy(id="loc-$it") };val forecasts=locations.map { f.copy(locationId=it.id) };check(reviewWeatherCache(snapshot(forecasts,locations),now)==WeatherCacheReview(10000,0,0))}
    test("all bundled catalog and evidence links satisfy runtime policy") {
        val urls=java.io.File(args[0]).readLines();check(urls.isNotEmpty());check(urls.all(::isSafeKnowledgeSource))
    }
    test("all bundled photo bytes satisfy runtime digest policy") {
        val photos=java.io.File(args[1]).listFiles()!!.filter{it.extension=="webp"};check(photos.isNotEmpty())
        check(photos.all{f->f.inputStream().use{matchesKnowledgePhoto(it,f.nameWithoutExtension)}})
    }
    println("$passed scenarios passed")
}
