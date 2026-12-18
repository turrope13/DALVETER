import ru.dikora.app.data.map.*
import ru.dikora.app.data.weather.*
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.UUID

fun main() {
    var passed=0
    fun test(name:String, block:()->Unit) { block(); passed++; println("PASS $name") }
    val root=Files.createTempDirectory("dalveter-008").toFile()
    try {
        val maps=File(root,"maps").apply{mkdirs()}
        val id=UUID.randomUUID().toString()
        val valid=File(maps,"$id.map").apply{writeBytes("mapsforge binary OSM".toByteArray()+ByteArray(100){it.toByte()})}
        val candidate=MapOrphanRecovery.scan(maps,emptySet()).candidates.single()
        check(candidate.id==id && candidate.byteCount==valid.length())
        test("missing directory") { check(MapOrphanRecovery.scan(File(root,"missing"), emptySet()).candidates.isEmpty()) }
        test("find orphan") { check(MapOrphanRecovery.scan(maps,emptySet()).candidates==listOf(candidate)) }
        test("exclude indexed") { check(MapOrphanRecovery.scan(maps,setOf(id)).candidates.isEmpty()) }
        test("ignore temporary and noncanonical names") { File(maps,".import-x.tmp").writeBytes(valid.readBytes());File(maps,"junk.map").writeBytes(valid.readBytes());check(MapOrphanRecovery.scan(maps,emptySet()).candidates==listOf(candidate)) }
        test("ignore invalid signature") { File(maps,"${UUID.randomUUID()}.map").writeBytes(ByteArray(40)); check(MapOrphanRecovery.scan(maps,emptySet()).candidates==listOf(candidate)) }
        test("ignore symlink") { Files.createSymbolicLink(File(maps,"${UUID.randomUUID()}.map").toPath(),valid.toPath());check(MapOrphanRecovery.scan(maps,emptySet()).candidates==listOf(candidate)) }
        test("reject symlink root") { val link=File(root,"link");Files.createSymbolicLink(link.toPath(),maps.toPath());check(runCatching{MapOrphanRecovery.scan(link,emptySet())}.isFailure) }
        test("hash and keep original") { val bytes=valid.readBytes();val result=MapOrphanRecovery.inspect(maps,candidate);check(result.byteCount==bytes.size.toLong()&&result.sha256==MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 255)}&&valid.readBytes().contentEquals(bytes)) }
        test("reject traversal") { check(runCatching{MapOrphanRecovery.inspect(maps,candidate.copy(id="../x",byteCount=24))}.isFailure) }
        test("reject changed length") { check(runCatching{MapOrphanRecovery.inspect(maps,candidate.copy(byteCount=24))}.isFailure) }
        test("reject missing candidate") { check(runCatching{MapOrphanRecovery.inspect(maps,candidate.copy(id=UUID.randomUUID().toString()))}.isFailure) }
        test("cancellation propagates") { check(runCatching{MapOrphanRecovery.inspect(maps,candidate){error("cancel")}}.exceptionOrNull()?.message=="cancel");check(valid.isFile) }
        test("scan limit explicit") { repeat(52){File(maps,"${UUID.randomUUID()}.map").writeBytes(valid.readBytes())};val scan=MapOrphanRecovery.scan(maps,emptySet());check(scan.limited&&scan.candidates.size==50) }
        val retryFile=File(root,"weather/retry")
        val store=MetRetryStore(retryFile)
        val coordinator=MetRequestCoordinator(store)
        val now=1_800_000_000_000L
        val loc=WeatherLocation(name="Test",latitude=55.0,longitude=37.0)
        fun plan(at:Long=now, consent:Boolean=true, terms:Boolean=true, location:WeatherLocation=loc, cache:MetForecastAdapter.CacheHeaders?=null)=coordinator.plan(location,at,terms,consent,"dev@example.org",cache)
        test("no cooldown on first start") { check(store.retryUntil()==0L && plan() is MetForecastAdapter.RequestPlan.Request) }
        test("persist server cooldown") { coordinator.recordUnavailable(now,MetResponsePolicy.Outcome.Unavailable("busy",now+60000));check(MetRetryStore(retryFile).retryUntil()==now+60000) }
        test("block different coordinates") { check(plan(location=loc.copy(latitude=56.0)) is MetForecastAdapter.RequestPlan.Blocked) }
        test("block after restart") { check(MetRequestCoordinator(MetRetryStore(retryFile)).plan(loc,now,true,true,"dev@example.org") is MetForecastAdapter.RequestPlan.Blocked) }
        test("short response never shortens deadline") { store.record(now,now+30000);check(store.retryUntil()==now+60000) }
        test("allow once deadline reached") { check(plan(now+60000) is MetForecastAdapter.RequestPlan.Request) }
        test("fresh cache does not need network") { check(plan(cache=MetForecastAdapter.CacheHeaders(MetForecastAdapter.coordinateKey(loc)!!,now+50000,null))==MetForecastAdapter.RequestPlan.ReuseCache) }
        test("revoked consent blocks even after cooldown") { check(plan(now+60001,consent=false) is MetForecastAdapter.RequestPlan.Blocked) }
        test("missing terms blocks") { check(plan(now+60001,terms=false) is MetForecastAdapter.RequestPlan.Blocked) }
        test("reject past deadline") { check(runCatching{store.record(now,now)}.isFailure);check(store.retryUntil()==now+60000) }
        test("preserve 48-hour server deadline") { store.record(now,now+172800000);check(plan(now+86400000) is MetForecastAdapter.RequestPlan.Blocked) }
        test("clock rollback does not bypass cooldown") { check(plan(now-100000) is MetForecastAdapter.RequestPlan.Blocked) }
        test("invalid state fails closed") { retryFile.writeText("garbage");check(plan() is MetForecastAdapter.RequestPlan.Blocked);check(runCatching{store.record(now,now+1000)}.isFailure);check(retryFile.readText()=="garbage") }
        test("oversized state fails closed") { retryFile.writeText("1".repeat(100));check(plan() is MetForecastAdapter.RequestPlan.Blocked) }
        test("symlink state fails closed") { retryFile.delete();val target=File(root,"target").apply{writeText("v1:1800000060000\n")};Files.createSymbolicLink(retryFile.toPath(),target.toPath());check(plan() is MetForecastAdapter.RequestPlan.Blocked);check(target.isFile) }
    } finally {root.deleteRecursively()}
    println("Unified 008: $passed scenarios")
}
