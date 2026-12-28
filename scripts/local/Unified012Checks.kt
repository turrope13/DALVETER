import ru.dikora.app.data.weather.*
import ru.dikora.app.data.map.*
import java.io.InputStream
import java.net.URL
import java.nio.file.Files
import java.security.cert.Certificate
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CancellationException
import javax.net.ssl.HttpsURLConnection

private class Reply(url: URL, val status: Int, val json: String, val expiry: String?,
    val retry: String?, val onStatus: () -> Unit) : HttpsURLConnection(url) {
    override fun connect() {}
    override fun disconnect() {}
    override fun usingProxy() = false
    override fun getCipherSuite() = "test"
    override fun getLocalCertificates(): Array<Certificate>? = null
    override fun getServerCertificates(): Array<Certificate>? = null
    override fun getResponseCode(): Int { onStatus(); return status }
    override fun getHeaderField(name: String): String? = when(name) {
        "Content-Type" -> "application/json"; "Expires" -> expiry
        "Last-Modified" -> "Fri, 11 Dec 2026 10:00:00 GMT"; "Retry-After" -> retry; else -> null
    }
    override fun getContentLengthLong() = json.toByteArray().size.toLong()
    override fun getInputStream(): InputStream { check(status==200); return json.byteInputStream() }
}
private class MemoryStore(var snapshot: WeatherSnapshot) {
    var updates = 0
    var fail = false
    var beforeUpdate: () -> Unit = {}
    fun load() = WeatherLoadResult.Success(snapshot.locations,snapshot.observations,snapshot.forecasts)
    fun update(beforeCommit: () -> Boolean, transform: (WeatherSnapshot)->WeatherSnapshot): WeatherWriteResult {
        updates++; beforeUpdate()
        if(fail) return WeatherWriteResult.Failure("uncertain",true)
        return try {
            val candidate = transform(snapshot)
            if (!beforeCommit()) return WeatherWriteResult.Failure("consent revoked")
            snapshot = candidate
            WeatherWriteResult.Updated(snapshot)
        }
        catch(e: Exception) { WeatherWriteResult.Failure("rejected") }
    }
}
fun main() {
    val root=Files.createTempDirectory("dalveter-012").toFile()
    var count=0
    fun test(name:String,block:()->Unit){block();count++;println("PASS $name")}
    val now=Instant.parse("2026-12-11T12:00:00Z").toEpochMilli()
    val loc=WeatherLocation(id="test",name="Synthetic",latitude=55.0,longitude=37.0)
    val other=WeatherLocation(id="other",name="Other",latitude=60.0,longitude=30.0)
    val obs=WeatherObservation(id="obs")
    val otherForecast=WeatherForecast(other.id,now-5000,now+5000,"other","credit",current=WeatherForecastPoint(now,temperatureC=2.0))
    val base=WeatherSnapshot(listOf(loc,other),listOf(obs),listOf(otherForecast))
    val body="""{"type":"Feature","geometry":{"type":"Point","coordinates":[37.0,55.0]},"properties":{"meta":{"units":{"air_temperature":"celsius"}},"timeseries":[{"time":"2026-12-11T13:00:00Z","data":{"instant":{"details":{"air_temperature":-2}}}}]}}"""
    val expiry="Fri, 11 Dec 2026 14:00:00 GMT"
    val contact="developer@example.invalid"
    val old=MetForecastAdapter.decode(loc,now-10000,now,MetJsonDocument.parse(body)).copy(metCache=MetCacheMetadata("55","37","Fri, 11 Dec 2026 10:00:00 GMT"))
    var serial=0
    fun storeFile()=root.resolve("retry-${++serial}")
    fun pipeline(s:MemoryStore, status:Int=200, json:String=body, exp:String?=expiry, retry:String?=null, file:java.io.File=storeFile(), onStatus:()->Unit={}, onOpen:()->Unit={}): MetRefreshPipeline {
        val transport=MetHttpsTransport({u->onOpen();Reply(u,status,json,exp,retry,onStatus)})
        return MetRefreshPipeline(MetRequestSession(MetRequestCoordinator(MetRetryStore(file)),transport),s::load,s::update)
    }
    val fixtureAccess = { MetForegroundAccess(inUse = true, online = true, locationPermissionGranted = true) }
    val threeHours = 3 * 60 * 60 * 1000L
    fun refresh(p:MetRefreshPipeline, clock:()->Long={now}, consent:()->Boolean={true}, terms:()->Boolean={true}, requested:WeatherLocation=loc, cancel:()->Unit={})=p.refresh(requested,clock,terms,consent,contact,cancel,fixtureAccess)
    try {
        test("MET interval persists independently of freshness") {
            val file = storeFile()
            val result = refresh(pipeline(MemoryStore(base), file=file)) as WeatherForecastResult.Available
            check(result.forecast.validUntil == now + 7200000)
            check(MetRetryStore(file).retryUntil() == now + 10800000)
            check(!MetRetryStore(file).reserve(now + 10799999, 60000))
            check(MetRetryStore(file).reserve(now + 10800000, 60000))
        }
        test("MET 304 respects later Expires after restart") {
            val file = storeFile()
            val s = MemoryStore(base.copy(forecasts=listOf(old, otherForecast)))
            check(refresh(pipeline(s, 304, exp="Fri, 11 Dec 2026 18:00:00 GMT", file=file)) is WeatherForecastResult.Available)
            check(MetRetryStore(file).retryUntil() == now + 21600000)
        }
        test("200 persisted together with validator and preserves unrelated data") { val s=MemoryStore(base); val r=refresh(pipeline(s)) as WeatherForecastResult.Available;check(!r.fromCache && r.forecast.hourly.single().temperatureC==-2.0 && r.forecast.metCache?.lastModified!=null && s.snapshot.forecasts.containsAll(listOf(r.forecast,otherForecast)) && s.snapshot.observations==listOf(obs) && s.snapshot.locations==base.locations) }
        test("304 updates expiry only") {val s=MemoryStore(base.copy(forecasts=listOf(old,otherForecast)));val r=refresh(pipeline(s,304)) as WeatherForecastResult.Available;check(r.fromCache && r.forecast.copy(validUntil=old.validUntil)==old && r.forecast.validUntil==now+7200000)}
        test("fresh local cache never opens network even without consent") {val f=old.copy(validUntil=now+1000);val s=MemoryStore(base.copy(forecasts=listOf(f)));val r=refresh(pipeline(s,onOpen={error("network")}),consent={false}) as WeatherForecastResult.Available;check(r.fromCache&&s.updates==0&&r.forecast==f)}
        test("malformed JSON never writes") {val s=MemoryStore(base);check(refresh(pipeline(s,json="{")) is WeatherForecastResult.Failure && s.updates==0 && s.snapshot==base)}
        test("wrong response coordinate does not replace cache") {val s=MemoryStore(base);check(refresh(pipeline(s,json=body.replace("37.0","38.0"))) is WeatherForecastResult.Failure && s.snapshot==base)}
        test("missing place never opens network") {val s=MemoryStore(base);check(refresh(pipeline(s,onOpen={error("network")}),requested=loc.copy(id="missing")) is WeatherForecastResult.Unavailable&&s.updates==0)}
        test("changed coordinates during network rejected") {val s=MemoryStore(base);val p=pipeline(s,onStatus={s.snapshot=base.copy(locations=listOf(loc.copy(latitude=56.0),other))});check(refresh(p) is WeatherForecastResult.Failure && s.snapshot.forecasts==base.forecasts)}
        test("concurrent cache edit rejected") {val s=MemoryStore(base.copy(forecasts=listOf(old)));val changed=old.copy(validUntil=now+1000);s.beforeUpdate={s.snapshot=s.snapshot.copy(forecasts=listOf(changed))};check(refresh(pipeline(s)) is WeatherForecastResult.Failure&&s.snapshot.forecasts==listOf(changed))}
        test("duplicate cached records block request") {val s=MemoryStore(base.copy(forecasts=listOf(old,old)));check(refresh(pipeline(s,onOpen={error("network")})) is WeatherForecastResult.Failure&&s.updates==0)}
        test("unconfirmed persistence not reported available") {val s=MemoryStore(base);s.fail=true;check(refresh(pipeline(s)) is WeatherForecastResult.Failure&&s.snapshot==base)}
        test("consent revoked before transaction blocks commit") {var allowed=true;val s=MemoryStore(base);s.beforeUpdate={allowed=false};check(refresh(pipeline(s),consent={allowed}) !is WeatherForecastResult.Available&&s.snapshot==base)}
        test("terms revoked during response blocks write") {var allowed=true;val s=MemoryStore(base);check(refresh(pipeline(s,onStatus={allowed=false}),terms={allowed}) !is WeatherForecastResult.Available&&s.updates==0)}
        test("clock rollback prevents cache commit") {var t=now;val s=MemoryStore(base);s.beforeUpdate={t=now-1};check(refresh(pipeline(s),clock={t}) is WeatherForecastResult.Failure&&s.snapshot==base)}
        test("expiry during commit rejected") {var t=now;val s=MemoryStore(base);s.beforeUpdate={t=now+7200000};check(refresh(pipeline(s),clock={t}) is WeatherForecastResult.Failure&&s.snapshot==base)}
        test("past-only cache with future expiry allows unconditional recovery") {val f=old.copy(validUntil=now+1000,hourly=listOf(WeatherForecastPoint(now-1,temperatureC=1.0)));val s=MemoryStore(base.copy(forecasts=listOf(f)));check(refresh(pipeline(s)) is WeatherForecastResult.Available)}
        test("429 after consent revocation cannot shorten reservation") {var allowed=true;val s=MemoryStore(base);val file=storeFile();check(refresh(pipeline(s,429,retry="3600",file=file,onStatus={allowed=false}),consent={allowed}) is WeatherForecastResult.Unavailable);check(MetRetryStore(file).retryUntil()==now+threeHours&&s.updates==0)}
        test("503 cancellation cannot shorten reservation") {var cancelled=false;val s=MemoryStore(base);val file=storeFile();val p=pipeline(s,503,retry="120",file=file,onStatus={cancelled=true});check(runCatching{refresh(p,cancel={if(cancelled)throw CancellationException()})}.exceptionOrNull() is CancellationException);check(MetRetryStore(file).retryUntil()==now+threeHours&&s.updates==0)}
        test("cancel before load does not reserve or write") {val s=MemoryStore(base);val file=storeFile();check(runCatching{refresh(pipeline(s,file=file),cancel={throw CancellationException()})}.exceptionOrNull() is CancellationException);check(!file.exists()&&s.updates==0)}
        test("MET warning expiry boundary and Moscow receipt timestamp") {
            val receipt = Instant.parse("2026-12-11T12:00:00Z").toEpochMilli()
            check(MetCacheWarning.describe(receipt, receipt + 1000, receipt + 999) == null)
            val warning = MetCacheWarning.describe(receipt, receipt + 1000, receipt + 1000)
            check(warning?.contains("11.12.2026 15:00 МСК") == true)
            check(warning?.contains("устарел") == true)
            check(MetCacheWarning.describe(receipt, receipt + 1000, receipt + 2000) == warning)
        }
        test("MET warning invalid and future timestamps") {
            check(MetCacheWarning.describe(now + 1000, now + 2000, now)?.contains("будущем") == true)
            check(MetCacheWarning.describe(0, now, now) == null)
            check(MetCacheWarning.describe(now, null, now) == null)
            check(MetCacheWarning.describe(now, now, now) == null)
            check(MetCacheWarning.describe(now, now + 1000, 0) == null)
        }
        test("MET failed response warns about matching expired cache without changing storage") {
            val snapshot = base.copy(forecasts = listOf(old, otherForecast))
            val store = MemoryStore(snapshot)
            val result = refresh(pipeline(store, 503)) as WeatherForecastResult.Unavailable
            check(result.toString().contains("HTTP 503"))
            check(result.toString().contains("устарел"))
            check(store.snapshot == snapshot && store.updates == 0)
        }
        test("MET unrelated or invalid cache does not produce stale warning") {
            for (forecast in listOf(otherForecast, old.copy(metCache = MetCacheMetadata("56","37",null)), old.copy(sourceName = "other"))) {
                val snapshot = base.copy(forecasts = listOf(forecast))
                val store = MemoryStore(snapshot)
                val result = refresh(pipeline(store, 503)) as WeatherForecastResult.Unavailable
                check(!result.toString().contains("устарел"))
                check(store.snapshot == snapshot && store.updates == 0)
            }
        }
        test("map scan rejects root replacement") {val dir=root.resolve("maps").apply{mkdir()};val id=UUID.randomUUID().toString();dir.resolve("$id.map").writeBytes("mapsforge binary OSM".toByteArray()+ByteArray(100));var n=0;check(runCatching{MapOrphanRecovery.scan(dir,emptySet()){if(++n==2){check(dir.renameTo(root.resolve("maps-old")));check(dir.mkdir())}}}.isFailure)}
        test("failed server cooldown write disables later sessions in process") {val s=MemoryStore(base);val file=storeFile();val p=pipeline(s,429,retry="3600",file=file,onStatus={check(file.delete());check(file.mkdir())});check(refresh(p) is WeatherForecastResult.Unavailable);var opened=false;val q=pipeline(s,onOpen={opened=true});check(refresh(q,clock={now+2*threeHours}) is WeatherForecastResult.Unavailable&&!opened&&s.updates==0)}
    } finally {root.deleteRecursively()}
    println("Unified 012: $count scenarios")
}
