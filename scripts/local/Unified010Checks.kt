import ru.dikora.app.data.weather.*
import ru.dikora.app.data.backup.*
import ru.dikora.app.data.map.*
import java.io.*
import java.net.URL
import java.nio.file.Files
import java.security.cert.Certificate
import java.util.UUID
import java.util.concurrent.CancellationException
import javax.net.ssl.HttpsURLConnection

private class Connection(url: URL, val status: Int, val redirect: String? = null): HttpsURLConnection(url) {
    var closed = false
    override fun connect() {}
    override fun disconnect() { closed = true }
    override fun usingProxy() = false
    override fun getCipherSuite() = "test"
    override fun getLocalCertificates(): Array<Certificate>? = null
    override fun getServerCertificates(): Array<Certificate>? = null
    override fun getResponseCode() = status
    override fun getHeaderField(name: String): String? = when(name) {"Location" -> redirect; "Content-Type" -> "application/json"; else -> null}
    override fun getContentLengthLong() = 2L
    override fun getInputStream(): InputStream = "{}".byteInputStream()
}
fun main() {
    var passed=0
    fun test(name:String, block:()->Unit) { block(); passed++; println("PASS $name") }
    fun parse(s:String)=MetJsonDocument.parse(s)
    fun reject(s:String)=check(runCatching{parse(s)}.exceptionOrNull() is IOException)
    test("valid nested object and scalars") {val d=parse(""" {"a":[null,true,false,1,-2,1.2e+2],"b":{"x":"ok"}} """);check(d["a"]==listOf(null,true,false,1L,-2L,120.0));check(d["b"]==mapOf("x" to "ok"))}
    test("escaped surrogate pair") {check(parse("""{"x":"\uD83D\uDE00"}""")["x"]=="😀")}
    test("escaped controls") {check(parse("""{"x":"\n\t\/\"\\"}""")["x"]=="\n\t/\"\\")}
    test("reject duplicate including escaped key") {reject("""{"x":null,"\u0078":1}""")}
    test("reject nested duplicate") {reject("""{"a":{"x":1,"x":2}}""")}
    test("reject trailing data") {reject("{}{}")}
    test("reject nonobject root") {reject("[]")}
    test("reject trailing comma object") {reject("""{"x":1,}""")}
    test("reject trailing comma array") {reject("""{"x":[1,]}""")}
    test("reject leading zero") {reject("""{"x":01}""")}
    test("reject invalid exponent") {reject("""{"x":1e+}""")}
    test("reject incomplete fraction") {reject("""{"x":1.}""")}
    test("reject overflow number") {reject("""{"x":1e999}""")}
    test("reject oversized number") {reject("{\"x\":"+"1".repeat(129)+"}")}
    test("reject invalid Unicode escape") {reject("""{"x":"\u+001"}""")}
    test("reject lone surrogate") {reject("""{"x":"\uD800"}""");reject("""{"x":"\uDC00"}""")}
    test("reject raw control") {reject("{\"x\":\"\n\"}")}
    test("reject invalid escape") {reject("""{"x":"\q"}""")}
    test("reject deep nesting") {reject("{\"x\":"+"[".repeat(40)+"0"+"]".repeat(40)+"}")}
    test("reject long string") {reject("{\"x\":\""+"a".repeat(16385)+"\"}")}
    test("reject long array") {reject("{\"x\":["+List(4097){"0"}.joinToString(",")+"]}")}
    test("reject global node excess") { val row="["+List(1000){"0"}.joinToString(",")+"]";reject("{\"x\":["+List(101){row}.joinToString(",")+"]}") }
    test("reject oversized input") {reject(" ".repeat(2*1024*1024)+"{}")}
    test("cancel parsing") { var n=0; check(runCatching{MetJsonDocument.parse("{\"x\":[1,2,3]}"){if(++n==4)throw CancellationException()}}.exceptionOrNull() is CancellationException) }
    val loc=WeatherLocation(name="test",latitude=55.0,longitude=37.0)
    val now=1800000000000L
    val plan=MetForecastAdapter.plan(loc,now,true,true,"dev@example.org") as MetForecastAdapter.RequestPlan.Request
    val original=plan.url; val slash=original.replace("compact?","compact/?")
    fun request(redirect:String, nextStatus:Int=200):Pair<MetHttpsTransport.Response,List<Connection>> {
        val opened=mutableListOf<Connection>(); val result=MetHttpsTransport({u->Connection(u,if(opened.isEmpty())302 else nextStatus,if(opened.isEmpty())redirect else original).also{opened.add(it)}}).execute(loc,plan,{true})
        check(opened.all{it.closed});return result to opened
    }
    test("same endpoint redirect then parse") {val (r,c)=request(slash);check(r.status==200&&r.document()==emptyMap<String,Any?>()&&c.size==2&&c[1].url.toString()==slash)}
    test("reject cross origin") {val (r,c)=request(slash.replace("api.met.no","bad.example"));check(r.status==302&&c.size==1)}
    test("reject HTTP downgrade") {check(request(slash.replace("https:","http:")).second.size==1)}
    test("reject modified coordinates") {check(request(slash.replace("lat=55","lat=56")).second.size==1)}
    test("reject redirect userinfo and port") {check(request(slash.replace("api.met.no","name@api.met.no")).second.size==1);check(request(slash.replace("api.met.no","api.met.no:444")).second.size==1)}
    test("reject arbitrary path and fragment") {check(request(slash.replace("compact/","other")).second.size==1);check(request(slash+"#f").second.size==1)}
    test("redirect loop bounded") {val (r,c)=request(slash,302);check(r.status==302&&c.size==2)}
    test("revoke before redirect connection") { var checks=0; val opened=mutableListOf<Connection>();check(runCatching{MetHttpsTransport({u->Connection(u,302,slash).also{opened.add(it)}}).execute(loc,plan,{++checks<4})}.isFailure);check(opened.size==1&&opened.all{it.closed}) }
    val document="""{"type":"Feature","geometry":{"type":"Point","coordinates":[37,55]},"properties":{"meta":{"units":{"apparent_air_temperature":"celsius"}},"timeseries":[{"time":"2027-01-16T00:00:00Z","data":{"instant":{"details":{"apparent_air_temperature":-12.5}}}}]}}"""
    test("actual apparent temperature maps through JSON parser") {check(MetForecastAdapter.decode(loc,now,now+60000,parse(document)).hourly.single().feelsLikeC==-12.5)}
    test("invalid apparent temperature unit rejected") {check(runCatching{MetForecastAdapter.decode(loc,now,now+60000,parse(document.replace("celsius","fahrenheit")))}.isFailure)}
    test("invalid apparent temperature range rejected") {check(runCatching{MetForecastAdapter.decode(loc,now,now+60000,parse(document.replace("-12.5","-120")))}.isFailure)}
    test("mapsforge rejects oversize stream count") {val bad=object:InputStream(){override fun read()=-1;override fun read(b:ByteArray,off:Int,len:Int)=len+1};check(runCatching{readMapsforgePrefix(bad)}.exceptionOrNull() is IOException)}
    val root=Files.createTempDirectory("dalveter-010").toFile()
    try {
        val store=RestoreSnapshotStore(root,1024); val id=UUID.randomUUID();val ref=store.create(id,RestoreSnapshotKind.BASELINE,listOf(RestoreSnapshotSource("a"){byteArrayOf(1).inputStream()}));val generation=root.resolve("$id/BASELINE")
        test("clean generation accepted") {check(store.verify(ref).verified)}
        test("unexpected generation sibling rejected") {val extra=generation.resolve("extra");extra.writeText("unexpected");check(!store.verify(ref).verified);extra.delete();check(store.verify(ref).verified)}
        test("manifest mutation during data verification rejected") {val f=generation.resolve("manifest.txt");val originalBytes=f.readBytes();var n=0;val result=store.verify(ref){if(++n==12)f.appendText("corrupt")};check(n>=12&&!result.verified);f.writeBytes(originalBytes);check(store.verify(ref).verified)}
    } finally {root.deleteRecursively()}
    println("Unified 010: $passed scenarios")
}
