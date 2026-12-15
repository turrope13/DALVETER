import ru.dikora.app.data.backup.*
import ru.dikora.app.data.weather.*
import java.io.*
import java.net.URL
import java.security.cert.Certificate
import javax.net.ssl.HttpsURLConnection

private class Fake(url: URL, val status: Int = 200, val bytes: ByteArray = "{}".toByteArray(),
                   val fields: Map<String,String> = mapOf("Content-Type" to "application/json"),
                   val length: Long = bytes.size.toLong()) : HttpsURLConnection(url) {
    var disconnected = false; var reads = 0; var responses = 0
    override fun connect() {}
    override fun disconnect() { disconnected = true }
    override fun usingProxy() = false
    override fun getCipherSuite() = "test"
    override fun getLocalCertificates(): Array<Certificate>? = null
    override fun getServerCertificates(): Array<Certificate>? = null
    override fun getResponseCode(): Int { responses++; return status }
    override fun getHeaderField(name: String): String? = fields[name]
    override fun getContentLengthLong() = length
    override fun getInputStream(): InputStream { reads++; return bytes.inputStream() }
}
fun main() {
    var passed=0
    fun test(name:String, block:()->Unit) { block(); passed++; println("PASS $name") }
    val loc=WeatherLocation(name="test",latitude=55.123456,longitude=37.123456)
    val plan=MetForecastAdapter.plan(loc,1800000000000L,true,true,"dev@example.org") as MetForecastAdapter.RequestPlan.Request
    fun fake(status:Int=200, bytes:ByteArray="{}".toByteArray(), fields:Map<String,String> = mapOf("Content-Type" to "application/json"),length:Long=bytes.size.toLong())=Fake(URL(plan.url),status,bytes,fields,length)
    fun get(f:Fake,max:Int=64,permit:()->Boolean={true})=MetHttpsTransport({f},max).execute(loc,plan,permit)
    test("HTTPS configuration and valid response") { val f=fake();check(get(f).json=="{}");check(f.disconnected&&f.reads==1&&!f.instanceFollowRedirects&&f.connectTimeout==10000&&f.readTimeout==10000&&f.getRequestProperty("Accept-Encoding")=="gzip, deflate") }
    test("no connection without consent") { var called=false;check(runCatching{MetHttpsTransport({called=true;fake()}).execute(loc,plan,{false})}.isFailure&&!called) }
    test("revocation before request") { val f=fake();var checks=0;check(runCatching{get(f,permit={++checks<2})}.isFailure&&f.responses==0&&f.disconnected) }
    test("revocation after headers") { val f=fake();var checks=0;check(runCatching{get(f,permit={++checks<3})}.isFailure&&f.reads==0&&f.disconnected) }
    test("redirect never read or followed") { val f=fake(302,fields=mapOf("Location" to "https://elsewhere.example/"));check(get(f).status==302&&f.reads==0&&!f.instanceFollowRedirects&&f.disconnected) }
    test("304 has no payload") { val f=fake(304);check(get(f).json==null&&f.reads==0&&f.disconnected) }
    test("429 passes retry without body") { val f=fake(429,fields=mapOf("Retry-After" to "120"));check(get(f).retryAfter=="120"&&f.reads==0) }
    test("wrong host rejected before connection") { var called=false;check(runCatching{MetHttpsTransport({called=true;fake()}).execute(loc,plan.copy(url="https://elsewhere.example/"),{true})}.isFailure&&!called) }
    test("wrong location rejected") { check(runCatching{MetHttpsTransport({fake()}).execute(loc.copy(latitude=56.0),plan,{true})}.isFailure) }
    test("forged header rejected") { check(runCatching{MetHttpsTransport({fake()}).execute(loc,plan.copy(headers=plan.headers+("Cookie" to "secret")),{true})}.isFailure) }
    test("oversized declared body rejected") { val f=fake(length=1000);check(runCatching{get(f)}.isFailure&&f.reads==0&&f.disconnected) }
    test("oversized unknown body rejected") { val f=fake(bytes=ByteArray(65),length=-1);check(runCatching{get(f)}.isFailure&&f.disconnected) }
    test("exact byte limit accepted") { val f=fake(bytes=ByteArray(64){65},length=-1);check(get(f).json?.length==64) }
    test("truncated response rejected") { val f=fake(length=3);check(runCatching{get(f)}.isFailure&&f.disconnected) }
    test("HTML rejected") { val f=fake(fields=mapOf("Content-Type" to "text/html"));check(runCatching{get(f)}.isFailure&&f.reads==0) }
    fun compressed(bytes:ByteArray,gzip:Boolean):ByteArray { val o=ByteArrayOutputStream(); val z=if(gzip) java.util.zip.GZIPOutputStream(o) else java.util.zip.DeflaterOutputStream(o);z.use{it.write(bytes)};return o.toByteArray() }
    test("gzip decoded with length referring to wire bytes") { val f=fake(bytes=compressed("{}".toByteArray(),true),fields=mapOf("Content-Type" to "application/json","Content-Encoding" to "gzip"));check(get(f).json=="{}"&&f.disconnected) }
    test("deflate decoded") { val f=fake(bytes=compressed("{}".toByteArray(),false),fields=mapOf("Content-Type" to "application/json","Content-Encoding" to "deflate"));check(get(f).json=="{}") }
    test("decompression budget") { val f=fake(bytes=compressed(ByteArray(1000){65},true),fields=mapOf("Content-Type" to "application/json","Content-Encoding" to "gzip"));check(runCatching{get(f)}.isFailure&&f.disconnected) }
    test("unknown compression rejected") { val f=fake(fields=mapOf("Content-Type" to "application/json","Content-Encoding" to "br"));check(runCatching{get(f)}.isFailure&&f.reads==0) }
    test("malformed gzip rejected") { val f=fake(fields=mapOf("Content-Type" to "application/json","Content-Encoding" to "gzip"));check(runCatching{get(f)}.isFailure&&f.disconnected) }
    test("invalid UTF8 rejected") { val f=fake(bytes=byteArrayOf(0xc3.toByte(),0x28));check(runCatching{get(f)}.isFailure&&f.disconnected) }
    test("cancel before opening") { var called=false;check(runCatching{MetHttpsTransport({called=true;fake()}).execute(loc,plan,{true}){throw java.util.concurrent.CancellationException()}}.exceptionOrNull() is java.util.concurrent.CancellationException&&!called) }
    test("short peek preserves trailing bytes") { for(n in 1..3){val bytes=ByteArray(n){(it+1).toByte()};val r=ZipStreamReader(bytes.inputStream(),n.toLong());check(r.peekU32()==null&&r.position==0L);check(r.peekU32()==null&&r.position==0L);for(b in bytes)check(r.read()==b.toInt());check(r.read()==-1)} }
    test("full peek does not double-count budget") { val r=ZipStreamReader(byteArrayOf(1,2,3,4).inputStream(),4);check(r.peekU32()==0x04030201L&&r.position==0L);check(r.readU32()==0x04030201L&&r.position==4L&&r.read()==-1) }
    test("invalid zero-length exact read rejected") { val r=ZipStreamReader(byteArrayOf().inputStream());check(runCatching{r.readExact(ByteArray(1),2,0)}.isFailure);check(runCatching{r.readExact(ByteArray(1),0,-1)}.isFailure);check(r.readExact(ByteArray(1),1,0)) }
    test("physical budget rejects extra byte") { val r=ZipStreamReader(byteArrayOf(1,2,3,4,5).inputStream(),4);check(r.peekU32()!=null);check(r.readU32()!=0L);check(runCatching{r.read()}.isFailure) }
    println("Unified 009: $passed scenarios")
}
