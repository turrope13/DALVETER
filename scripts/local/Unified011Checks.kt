import ru.dikora.app.data.weather.*
import ru.dikora.app.data.map.*
import ru.dikora.app.data.backup.*
import java.io.*
import java.net.URL
import java.nio.file.Files
import java.nio.file.attribute.FileTime
import java.security.cert.Certificate
import java.util.UUID
import java.util.concurrent.*
import javax.net.ssl.HttpsURLConnection

private class SyntheticConnection(url: URL, private val status: Int = 200,
    private val retry: String? = null, private val onResponse: () -> Unit = {}): HttpsURLConnection(url) {
    override fun connect() {}
    override fun disconnect() {}
    override fun usingProxy() = false
    override fun getCipherSuite() = "test"
    override fun getLocalCertificates(): Array<Certificate>? = null
    override fun getServerCertificates(): Array<Certificate>? = null
    override fun getResponseCode(): Int { onResponse(); return status }
    override fun getHeaderField(name: String): String? = when(name) {"Content-Type" -> "application/json"; "Retry-After" -> retry; else -> null}
    override fun getContentLengthLong() = 2L
    override fun getInputStream(): InputStream = "{}".byteInputStream()
}
fun main() {
    var passed=0
    fun test(name:String, block:()->Unit) { block(); passed++; println("PASS $name") }
    val root=Files.createTempDirectory("dalveter-011").toFile()
    try {
        val now=1_800_000_000_000L
        val location=WeatherLocation(name="test",latitude=55.0,longitude=37.0)
        val contact="dev@example.invalid"
        val fixtureAccess = { MetForegroundAccess(inUse = true, online = true, locationPermissionGranted = true) }
        val threeHours = 3 * 60 * 60 * 1000L
        fun fresh(name:String)=MetRetryStore(root.resolve(name))
        test("reservation survives store recreation") { val s=fresh("r1");check(s.reserve(now,60000));check(fresh("r1").retryUntil()==now+60000);check(!fresh("r1").reserve(now+1,60000)) }
        test("reservation allows exact deadline") { val s=fresh("r2");check(s.reserve(now,60000));check(s.reserve(now+60000,60000));check(s.retryUntil()==now+120000) }
        test("rollback remains blocked") { val s=fresh("r3");check(s.reserve(now,60000));check(!s.reserve(now-500000,60000)) }
        test("server deadline never shortened") { val s=fresh("r4");s.record(now,now+900000);check(!s.reserve(now,60000));check(s.retryUntil()==now+900000) }
        test("reject invalid interval and overflow without writing") { val s=fresh("r5");for (i in listOf(0L,59999L,86400001L))check(runCatching{s.reserve(now,i)}.isFailure);check(runCatching{s.reserve(Long.MAX_VALUE,60000)}.isFailure);check(s.retryUntil()==0L) }
        test("corrupt state fails closed") { val f=root.resolve("r6");f.writeText("corrupt");check(runCatching{MetRetryStore(f).reserve(now,60000)}.isFailure);check(f.readText()=="corrupt") }
        test("concurrent reservation exactly one winner") { val pool=Executors.newFixedThreadPool(8);val start=CountDownLatch(1);try { val futures=(1..32).map{pool.submit<Boolean>{start.await();fresh("r7").reserve(now,60000)}};start.countDown();check(futures.count{it.get(5,TimeUnit.SECONDS)}==1) } finally {pool.shutdownNow()} }
        test("coordinator cache does not consume quota") { val s=fresh("r8");val c=MetRequestCoordinator(s);check(c.reserveRequest(location,now,true,true,contact,MetForecastAdapter.CacheHeaders(MetForecastAdapter.coordinateKey(location)!!,now+1000,null))==MetForecastAdapter.RequestPlan.ReuseCache);check(s.retryUntil()==0L) }
        test("coordinator consent and terms do not consume quota") {val s=fresh("r9");val c=MetRequestCoordinator(s);check(c.reserveRequest(location,now,false,true,contact) is MetForecastAdapter.RequestPlan.Blocked);check(c.reserveRequest(location,now,true,false,contact) is MetForecastAdapter.RequestPlan.Blocked);check(c.reserveRequest(location,now,true,true,null) is MetForecastAdapter.RequestPlan.Blocked);check(s.retryUntil()==0L)}
        test("coordinator blocks across coordinates") { val c=MetRequestCoordinator(fresh("r10"));check(c.reserveRequest(location,now,true,true,contact) is MetForecastAdapter.RequestPlan.Request);check(c.reserveRequest(location.copy(latitude=56.0),now,true,true,contact) is MetForecastAdapter.RequestPlan.Blocked) }
        test("session synthetic dispatch and second blocked") {var calls=0;val s=MetRequestSession(MetRequestCoordinator(fresh("r11")),MetHttpsTransport({u->calls++;SyntheticConnection(u)}));check(s.dispatch(location,{now},{true},{true},contact,access=fixtureAccess) is MetRequestSession.Result.Received);check(s.dispatch(location,{now},{true},{true},contact,access=fixtureAccess) is MetRequestSession.Result.Blocked);check(calls==1)}
        test("session 429 preserves longer server retry before return") {val store=fresh("r12");val s=MetRequestSession(MetRequestCoordinator(store),MetHttpsTransport({u->SyntheticConnection(u,429,"21600")}));check(s.dispatch(location,{now},{true},{true},contact,access=fixtureAccess) is MetRequestSession.Result.Received);check(fresh("r12").retryUntil()==now+21600000)}
        test("session 503 keeps conservative three hour floor") {val store=fresh("r13");val s=MetRequestSession(MetRequestCoordinator(store),MetHttpsTransport({u->SyntheticConnection(u,503)}));check(s.dispatch(location,{now},{true},{true},contact,access=fixtureAccess) is MetRequestSession.Result.Received);check(store.retryUntil()==now+threeHours)}
        test("failed I/O consumes window and releases active flag") {val store=fresh("r14");val bad=MetRequestSession(MetRequestCoordinator(store),MetHttpsTransport({throw IOException("test")}));check(runCatching{bad.dispatch(location,{now},{true},{true},contact,access=fixtureAccess)}.exceptionOrNull() is IOException);val good=MetRequestSession(MetRequestCoordinator(store),MetHttpsTransport({u->SyntheticConnection(u)}));check(good.dispatch(location,{now+60000},{true},{true},contact,access=fixtureAccess) is MetRequestSession.Result.Blocked);check(good.dispatch(location,{now+threeHours},{true},{true},contact,access=fixtureAccess) is MetRequestSession.Result.Received)}
        test("consent rechecked before network open") {var n=0;var calls=0;val store=fresh("r15");val s=MetRequestSession(MetRequestCoordinator(store),MetHttpsTransport({u->calls++;SyntheticConnection(u)}));check(runCatching{s.dispatch(location,{now},{true},{++n<=3},contact,access=fixtureAccess)}.exceptionOrNull() is IOException);check(n==4&&calls==0&&store.retryUntil()==now+threeHours)}
        test("concurrent dispatch across sessions denied") {val entered=CountDownLatch(1);val release=CountDownLatch(1);val pool=Executors.newSingleThreadExecutor();try {val a=MetRequestSession(MetRequestCoordinator(fresh("r16")),MetHttpsTransport({u->SyntheticConnection(u,onResponse={entered.countDown();check(release.await(5,TimeUnit.SECONDS))})}));val b=MetRequestSession(MetRequestCoordinator(fresh("r17")),MetHttpsTransport({error("must not open")}));val f=pool.submit<MetRequestSession.Result>{a.dispatch(location,{now},{true},{true},contact,access=fixtureAccess)};check(entered.await(5,TimeUnit.SECONDS));check(b.dispatch(location,{now+60000},{true},{true},contact,access=fixtureAccess) is MetRequestSession.Result.Blocked);release.countDown();check(f.get(5,TimeUnit.SECONDS) is MetRequestSession.Result.Received)}finally{release.countDown();pool.shutdownNow()}}
        test("session cancellation does not consume window before start") {val s=fresh("r18");val session=MetRequestSession(MetRequestCoordinator(s),MetHttpsTransport({error("must not open")}));check(runCatching{session.dispatch(location,{now},{true},{true},contact,checkCancellation={throw CancellationException()},access=fixtureAccess)}.exceptionOrNull() is CancellationException);check(s.retryUntil()==0L)}
        val maps=root.resolve("maps").apply{mkdirs()};val id=UUID.randomUUID().toString();val map=maps.resolve("$id.map");val data="mapsforge binary OSM".toByteArray()+ByteArray(100)
        test("scan ignores file changed while reading prefix") {map.writeBytes(data);var n=0;val scan=MapOrphanRecovery.scan(maps,emptySet()){if(++n==2){map.appendBytes(byteArrayOf(1))}};check(scan.candidates.isEmpty())}
        test("stable map still recovered") {map.writeBytes(data);check(MapOrphanRecovery.scan(maps,emptySet()).candidates.single().let { it.id==id && it.byteCount==data.size.toLong() })}
        test("inspection rejects same-length mutation") {val candidate=MapOrphanRecovery.scan(maps,emptySet()).candidates.single();var n=0;check(runCatching{MapOrphanRecovery.inspect(maps,candidate){if(++n==3){map.writeBytes(data.copyOf().apply{this[lastIndex]=1});Files.setLastModifiedTime(map.toPath(),FileTime.fromMillis(1000))}}}.isFailure)}
        test("checkpoint refuses symlink entry") {val d=root.resolve("snapshot").apply{mkdir()};val store=RestoreSnapshotStore(d,100);val op=UUID.randomUUID();val ref=store.create(op,RestoreSnapshotKind.BASELINE,listOf(RestoreSnapshotSource("a"){byteArrayOf(1).inputStream()}));val a=d.resolve("$op/BASELINE/data/a");val other=d.resolve("outside").apply{writeBytes(byteArrayOf(1))};a.delete();Files.createSymbolicLink(a.toPath(),other.toPath());check(!store.verify(ref).verified);check(other.readBytes().contentEquals(byteArrayOf(1)))}
    } finally {root.deleteRecursively()}
    println("Unified 011: $passed scenarios")
}
