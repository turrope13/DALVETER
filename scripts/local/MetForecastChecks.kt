import ru.dikora.app.data.weather.*
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.weather.MetForecastAdapter as A
import java.time.Instant

fun main() {
    var passed=0
    fun test(n:String,b:()->Unit){b();passed++;println("PASS $n")}
    val now=Instant.parse("2026-12-11T12:00:00Z").toEpochMilli()
    val loc=WeatherLocation(id="test",name="Synthetic",latitude=55.123456,longitude=-37.987659)
    val key=A.coordinateKey(loc)!!
    val contact="developer@example.invalid" // synthetic, never transmitted
    val modified="Fri, 11 Dec 2026 10:00:00 GMT"
    fun plan(terms:Boolean=true,consent:Boolean=true,mail:String?=contact,l:WeatherLocation=loc,c:A.CacheHeaders?=null)=A.plan(l,now,terms,consent,mail,c)
    fun row(t:String="2026-12-11T13:00:00Z", details:Map<String,Any?> = mapOf("air_temperature" to -2.0,"wind_speed" to 0.0,"wind_from_direction" to 359.8,"relative_humidity" to 55.4,"air_pressure_at_sea_level" to 1010.0), next:Map<String,Any?> = mapOf("next_1_hours" to mapOf("details" to mapOf("precipitation_amount" to 0.0)))) = mapOf("time" to t,"data" to (mapOf("instant" to mapOf("details" to details))+next))
    val units=mapOf("air_temperature" to "celsius","wind_speed" to "m/s","wind_from_direction" to "degrees","relative_humidity" to "%","air_pressure_at_sea_level" to "hPa","precipitation_amount" to "mm")
    fun doc(rows:List<Any> = listOf(row()),u:Map<String,String> = units,coordinates:List<Double> = listOf(-37.9876,55.1234,100.0))=mapOf("type" to "Feature","geometry" to mapOf("type" to "Point","coordinates" to coordinates),"properties" to mapOf("meta" to mapOf("units" to u),"timeseries" to rows))
    fun decode(d:Map<String,Any?> = doc())=A.decode(loc,now,now+3600000,d)
    fun bad(d:Map<String,Any?>){check(runCatching{decode(d)}.isFailure)}
    test("truncate both signs to four decimals") {check(key.latitude=="55.1234" && key.longitude=="-37.9876")}
    test("reject nonfinite coordinates") {check(A.coordinateKey(loc.copy(latitude=Double.NaN))==null)}
    test("reject missing coordinates") {check(plan(l=loc.copy(latitude=null)) is A.RequestPlan.Blocked)}
    test("require developer terms") {check(plan(terms=false) is A.RequestPlan.Blocked)}
    test("require location consent") {check(plan(consent=false) is A.RequestPlan.Blocked)}
    test("require developer contact") {check(plan(mail=null) is A.RequestPlan.Blocked)}
    test("reject header injection") {check(plan(mail="x@y.net\r\nX: y") is A.RequestPlan.Blocked)}
    test("HTTPS plan with no name or ID") {val p=plan() as A.RequestPlan.Request;check(p.url=="https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=55.1234&lon=-37.9876" && p.headers["User-Agent"]=="DALVETER ($contact)")}
    test("reuse unexpired matched cache") {check(plan(c=A.CacheHeaders(key,now+1,modified))==A.RequestPlan.ReuseCache)}
    test("expired cache uses exact Last-Modified") {check((plan(c=A.CacheHeaders(key,now,modified)) as A.RequestPlan.Request).headers["If-Modified-Since"]==modified)}
    test("do not reuse different location cache") {check((plan(c=A.CacheHeaders(key.copy(latitude="1"),now+1,modified)) as A.RequestPlan.Request).headers["If-Modified-Since"]==null)}
    test("reject future validator") {check((plan(c=A.CacheHeaders(key,now,"Sat, 12 Dec 2026 10:00:00 GMT")) as A.RequestPlan.Request).headers["If-Modified-Since"]==null)}
    test("parse HTTP date") {check(A.parseHttpDate(modified)==Instant.parse("2026-12-11T10:00:00Z").toEpochMilli() && A.parseHttpDate("bad")==null)}
    test("map temperature, wind, zero precipitation") {val p=decode().hourly.single();check(p.temperatureC==-2.0 && p.windSpeedMps==0.0 && p.windDirectionDegrees==0 && p.precipitationMm==0.0 && p.humidityPercent==55)}
    test("no simulated observations or daily totals") {val f=decode();check(f.current==null && f.daily.isEmpty() && f.hourly.single().feelsLikeC==null && f.attribution.contains("CC BY 4.0"))}
    test("omit six hour precipitation") {val p=decode(doc(listOf(row(next=mapOf("next_6_hours" to mapOf("details" to mapOf("precipitation_amount" to 5.0))))))).hourly.single();check(p.precipitationMm==null)}
    test("wrong units rejected") {bad(doc(u=units+mapOf("air_temperature" to "K")))}
    test("wrong place rejected") {bad(doc(coordinates=listOf(1.0,2.0)))}
    test("missing units rejected") {bad(doc(u=emptyMap()))}
    test("duplicate timestamps rejected") {bad(doc(listOf(row(),row())))}
    test("descending timestamps rejected") {bad(doc(listOf(row("2026-12-11T14:00:00Z"),row())))}
    test("empty series rejected") {bad(doc(emptyList()))}
    test("empty metrics rejected") {bad(doc(listOf(row(details=emptyMap(),next=emptyMap()))))}
    test("invalid metric type rejected") {bad(doc(listOf(row(details=mapOf("air_temperature" to "-5")))))}
    test("invalid humidity rejected") {bad(doc(listOf(row(details=mapOf("relative_humidity" to 101)))))}
    test("invalid date rejected") {bad(doc(listOf(row("not-a-date"))))}
    test("series bound") {bad(doc(List(501){row()}))}
    test("missing metric remains null") {val p=decode(doc(listOf(row(details=mapOf("air_temperature" to 0.0),next=emptyMap())))).hourly.single();check(p.temperatureC==0.0 && p.windSpeedMps==null && p.precipitationMm==null)}
    val expires="Fri, 11 Dec 2026 14:00:00 GMT"
    val initial=plan() as A.RequestPlan.Request
    fun handle(status:Int=200, request:A.RequestPlan.Request=initial, exp:String?=expires, lm:String?=modified,
        retry:String?=null, payload:Map<String,Any?>?=doc(), old:MetResponsePolicy.Cached?=null,
        consent:Boolean=true, terms:Boolean=true, location:WeatherLocation=loc, at:Long=now)=
        MetResponsePolicy.handle(location,request,at,status,exp,lm,retry,payload,old,terms,consent)
    val first=(handle() as MetResponsePolicy.Outcome.Updated).cache
    val previous=first.copy(forecast=first.forecast.copy(fetchedAt=now-1000,validUntil=now),headers=first.headers.copy(expiresAt=now))
    val conditional=plan(c=previous.headers) as A.RequestPlan.Request
    fun revalidate(old:MetResponsePolicy.Cached?=previous,req:A.RequestPlan.Request=conditional,lm:String?=null,payload:Map<String,Any?>?=null)=handle(304,req,lm=lm,payload=payload,old=old)
    test("HTTP 200 keeps decoded forecast and validators together") {check(first.forecast.sourceName==A.SOURCE && first.headers.lastModified==modified && first.forecast.validUntil==first.headers.expiresAt)}
    test("HTTP 200 without expiry rejected") {check(handle(exp=null) is MetResponsePolicy.Outcome.Unavailable)}
    test("HTTP 200 expired header rejected") {check(handle(exp=modified) is MetResponsePolicy.Outcome.Unavailable)}
    test("HTTP 200 malformed document rejected") {check(handle(payload=emptyMap()) is MetResponsePolicy.Outcome.Unavailable)}
    test("HTTP 200 no future points rejected") {check(handle(payload=doc(listOf(row("2026-12-11T11:00:00Z")))) is MetResponsePolicy.Outcome.Unavailable)}
    test("HTTP 200 future Last-Modified discarded") {check((handle(lm="Sat, 12 Dec 2026 10:00:00 GMT") as MetResponsePolicy.Outcome.Updated).cache.headers.lastModified==null)}
    test("HTTP expiry retains server deadline") {check((handle(exp="Sun, 13 Dec 2026 14:00:00 GMT") as MetResponsePolicy.Outcome.Updated).cache.headers.expiresAt==A.parseHttpDate("Sun, 13 Dec 2026 14:00:00 GMT"))}
    test("revoked consent rejects response") {check(handle(consent=false) is MetResponsePolicy.Outcome.Unavailable)}
    test("developer terms revoked rejects response") {check(handle(terms=false) is MetResponsePolicy.Outcome.Unavailable)}
    test("changed coordinates reject response") {check(handle(location=loc.copy(latitude=3.0)) is MetResponsePolicy.Outcome.Unavailable)}
    test("HTTP 304 retains original receipt timestamp") {val c=(revalidate() as MetResponsePolicy.Outcome.Updated).cache;check(c.forecast.fetchedAt==previous.forecast.fetchedAt && c.forecast.hourly==previous.forecast.hourly && c.forecast.validUntil==first.forecast.validUntil)}
    test("HTTP 304 requires cache") {check(revalidate(old=null) is MetResponsePolicy.Outcome.Unavailable)}
    test("HTTP 304 requires conditional request") {check(revalidate(req=initial) is MetResponsePolicy.Outcome.Unavailable)}
    test("HTTP 304 rejects mismatched validator") {check(revalidate(old=previous.copy(headers=previous.headers.copy(lastModified="other"))) is MetResponsePolicy.Outcome.Unavailable)}
    test("HTTP 304 rejects changed validator") {check(revalidate(lm="Fri, 11 Dec 2026 11:00:00 GMT") is MetResponsePolicy.Outcome.Unavailable)}
    test("HTTP 304 rejects unexpected payload") {check(revalidate(payload=doc()) is MetResponsePolicy.Outcome.Unavailable)}
    test("HTTP 304 rejects unrelated place ID") {check(revalidate(old=previous.copy(forecast=previous.forecast.copy(locationId="other"))) is MetResponsePolicy.Outcome.Unavailable)}
    test("HTTP 304 rejects past-only cache") {check(revalidate(old=previous.copy(forecast=previous.forecast.copy(hourly=listOf(WeatherForecastPoint(now-1,temperatureC=1.0))))) is MetResponsePolicy.Outcome.Unavailable)}
    test("HTTP 429 parses seconds") {check((handle(429,retry="120") as MetResponsePolicy.Outcome.Unavailable).retryAt==now+120000)}
    test("HTTP 503 parses date") {check((handle(503,retry=expires) as MetResponsePolicy.Outcome.Unavailable).retryAt==now+7200000)}
    test("HTTP 429 enforces minimum backoff") {check((handle(429,retry="0") as MetResponsePolicy.Outcome.Unavailable).retryAt==now+60000)}
    test("HTTP 429 saturates enormous delay without shortening") {check((handle(429,retry=Long.MAX_VALUE.toString()) as MetResponsePolicy.Outcome.Unavailable).retryAt==Long.MAX_VALUE)}
    test("HTTP 429 preserves 48-hour retry") {check((handle(429,retry="172800") as MetResponsePolicy.Outcome.Unavailable).retryAt==now+172800000)}
    test("HTTP 503 missing retry uses fallback") {check((handle(503) as MetResponsePolicy.Outcome.Unavailable).retryAt==now+300000)}
    test("redirect not accepted") {check(handle(302) is MetResponsePolicy.Outcome.Unavailable)}
    test("HTTP 403 not retried by policy") {check((handle(403) as MetResponsePolicy.Outcome.Unavailable).retryAt==null)}
    val other = WeatherLocation(id="other", name="Other", latitude=60.0, longitude=30.0)
    val otherForecast = WeatherForecast(other.id,now-1000,now+1000,"other","credit",current=WeatherForecastPoint(now-1000,temperatureC=1.0))
    val base = WeatherSnapshot(listOf(loc,other), listOf(WeatherObservation(id="observation")), listOf(otherForecast))
    fun apply(s:WeatherSnapshot=base, expected:WeatherForecast?=null, req:A.RequestPlan.Request=initial,
        at:Long=now,status:Int=200, payload:Map<String,Any?>?=doc(),expiry:String?=expires,
        consent:Boolean=true,terms:Boolean=true, requested:WeatherLocation=loc, lm:String?=modified) =
        MetCacheTransaction.apply(s,requested,expected,req,at,status,expiry,lm,null,payload,terms,consent)
    val saved=apply()
    val savedForecast=saved.forecasts.single{it.locationId==loc.id}
    test("transaction stores validator with forecast") {check(savedForecast.metCache==MetCacheMetadata(key.latitude,key.longitude,modified))}
    test("transaction leaves observations, locations and unrelated forecast intact") {check(saved.locations==base.locations && saved.observations==base.observations && otherForecast in saved.forecasts)}
    test("validator reconstructed after snapshot read") {check(MetCacheTransaction.cached(loc,savedForecast)?.headers==first.headers)}
    test("legacy forecast has no conditional validator") {check(MetCacheTransaction.cached(loc,savedForecast.copy(metCache=null))==null)}
    test("mismatched coordinate metadata rejected") {check(MetCacheTransaction.cached(loc,savedForecast.copy(metCache=savedForecast.metCache!!.copy(latitudeKey="0")))==null)}
    test("mismatched source rejected") {check(MetCacheTransaction.cached(loc,savedForecast.copy(sourceName="other"))==null)}
    test("invalid header rejected") {check(MetCacheTransaction.cached(loc,savedForecast.copy(metCache=savedForecast.metCache!!.copy(lastModified="bad")))==null)}
    test("future validator rejected") {check(MetCacheTransaction.cached(loc,savedForecast.copy(metCache=savedForecast.metCache!!.copy(lastModified=expires)))==null)}
    test("invalid expiry rejected") {check(MetCacheTransaction.cached(loc,savedForecast.copy(validUntil=now))==null)}
    test("missing place rejected") {check(runCatching{apply(s=base.copy(locations=listOf(other)))}.isFailure)}
    test("ambiguous place rejected") {check(runCatching{apply(s=base.copy(locations=base.locations+loc))}.isFailure)}
    test("changed exact coordinates rejected even with same rounded key") {check(runCatching{apply(s=base.copy(locations=listOf(loc.copy(latitude=55.123457),other)))}.isFailure)}
    test("changed cache rejects stale response") {check(runCatching{apply(s=saved)}.isFailure)}
    test("fresh cache cannot be overwritten by response") {check(runCatching{apply(s=saved,expected=savedForecast)}.isFailure)}
    test("consent rejection leaves snapshot untouched") {check(runCatching{apply(consent=false)}.isFailure && base.forecasts==listOf(otherForecast))}
    test("terms rejection leaves snapshot untouched") {check(runCatching{apply(terms=false)}.isFailure)}
    test("429 never updates forecast") {check(runCatching{apply(status=429)}.isFailure)}
    val expired=savedForecast.copy(fetchedAt=now-1000,validUntil=now)
    val expiredSnapshot=saved.copy(forecasts=listOf(expired,otherForecast))
    val expiredRequest=A.plan(loc,now,true,true,contact,MetCacheTransaction.cached(loc,expired)!!.headers) as A.RequestPlan.Request
    val extended=apply(s=expiredSnapshot,expected=expired,req=expiredRequest,status=304,payload=null,lm=null)
    val extendedForecast=extended.forecasts.single{it.locationId==loc.id}
    test("304 updates expiry only") {check(extendedForecast==expired.copy(validUntil=first.forecast.validUntil))}
    test("304 keeps validator and receipt time") {check(extendedForecast.metCache==expired.metCache && extendedForecast.fetchedAt==expired.fetchedAt)}
    test("304 cannot be repeated against changed cache") {check(runCatching{apply(s=extended,expected=expired,req=expiredRequest,status=304,payload=null,lm=null)}.isFailure)}
    test("304 without validator cannot revalidate legacy") {val old=expired.copy(metCache=null);check(runCatching{apply(s=expiredSnapshot.copy(forecasts=listOf(old)),expected=old,req=expiredRequest,status=304,payload=null,lm=null)}.isFailure)}
    test("304 cannot extend after consent revoked") {check(runCatching{apply(s=expiredSnapshot,expected=expired,req=expiredRequest,status=304,payload=null,lm=null,consent=false)}.isFailure)}
    test("304 without conditional request fails") {check(runCatching{apply(s=expiredSnapshot,expected=expired,req=initial,status=304,payload=null,lm=null)}.isFailure)}
    test("200 replaces expired cache atomically") {check(apply(s=expiredSnapshot,expected=expired,req=expiredRequest).forecasts.single{it.locationId==loc.id}==savedForecast)}
    test("duplicate cached records rejected") {check(runCatching{apply(s=expiredSnapshot.copy(forecasts=expiredSnapshot.forecasts+expired),expected=expired,req=expiredRequest)}.isFailure)}
    test("MET restore barrier denies new reservation without creating cooldown file") {
        val dir=java.nio.file.Files.createTempDirectory("met-barrier").toFile()
        try {
            val file=java.io.File(dir,"missing/retry")
            val store=MetRetryStore(file)
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                check(!store.reserve(now,60_000))
                check(runCatching { store.record(now,now+120_000) }.isFailure)
                check(!file.parentFile.exists())
                val decision=MetRequestCoordinator(store).reserveRequest(loc,now,true,true,contact)
                check(decision is A.RequestPlan.Blocked)
            }
            check(store.reserve(now,60_000) && store.retryUntil()==now+60_000)
        } finally { dir.deleteRecursively() }
    }
    test("MET restore barrier preserves existing deadline and releases on failure") {
        val dir=java.nio.file.Files.createTempDirectory("met-barrier-existing").toFile()
        try {
            val file=java.io.File(dir,"retry")
            val store=MetRetryStore(file)
            check(store.record(now,now+120_000)==now+120_000)
            val before=file.readBytes()
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
                check(!store.reserve(now+180_000,60_000))
                check(runCatching { store.record(now,now+240_000) }.isFailure)
                check(file.readBytes().contentEquals(before) && store.retryUntil()==now+120_000)
            }
            check(runCatching { store.record(now,now) }.isFailure)
            requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).close()
            check(store.record(now,now+60_000)==now+120_000)
        } finally { dir.deleteRecursively() }
    }
    test("strict JSON parser regression suite") { runMetJsonDocumentChecks() }
    println("MET adapter: $passed scenarios")
}
