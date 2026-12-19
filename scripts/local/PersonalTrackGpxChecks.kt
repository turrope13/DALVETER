import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.io.IOException
import java.io.File
import java.nio.file.Files
import java.util.UUID
import javax.xml.parsers.DocumentBuilderFactory

fun main() {
    var passed=0
    fun test(name:String, block:()->Unit) { block(); passed++; println("PASS $name") }
    fun fix(t:Long, lat:Double=55.0, lon:Double=37.0, acc:Float=5f)=PersonalTrackFix(PlaceCoordinates(lat,lon),t,acc)
    fun snapshot(vararg segments:List<PersonalTrackFix>)=PersonalTrackSnapshot(segments.toList(),segments.sumOf{it.size},0.0,false,false)
    fun doc(s:PersonalTrackSnapshot)=DocumentBuilderFactory.newInstance().apply{isNamespaceAware=true}.newDocumentBuilder().parse(ByteArrayInputStream(encodePersonalTrackGpx(s)))
    fun bad(s:PersonalTrackSnapshot)=check(runCatching{encodePersonalTrackGpx(s)}.isFailure)
    val ns="http://www.topografix.com/GPX/1/1"
    test("namespace and segment boundaries") { val d=doc(snapshot(listOf(fix(1),fix(2)),listOf(fix(3))));check(d.documentElement.namespaceURI==ns && d.documentElement.getAttribute("version")=="1.1");check(d.getElementsByTagNameNS(ns,"trkseg").length==2 && d.getElementsByTagNameNS(ns,"trkpt").length==3) }
    test("monotonic values are never exported as UTC") { val d=doc(snapshot(listOf(fix(Long.MAX_VALUE))));check(d.getElementsByTagNameNS(ns,"time").length==0) }
    test("decimal representation and date line alias") { val d=doc(snapshot(listOf(fix(1,1e-10,180.0),fix(2,-90.0,-180.0))));val p=d.getElementsByTagNameNS(ns,"trkpt");val a=p.item(0) as org.w3c.dom.Element;val b=p.item(1) as org.w3c.dom.Element;check(a.getAttribute("lat")=="0.0000000001" && a.getAttribute("lon")=="-180" && b.getAttribute("lon")=="-180") }
    test("empty inconsistent or oversized snapshots rejected") { bad(snapshot());bad(snapshot(emptyList(),listOf(fix(1))));bad(snapshot(listOf(fix(1))).copy(pointCount=2));bad(snapshot(List(10001){fix(it.toLong())})) }
    test("nonincreasing timestamps across segments rejected") { bad(snapshot(listOf(fix(1),fix(1))));bad(snapshot(listOf(fix(2)),listOf(fix(1))));bad(snapshot(listOf(fix(-1)))) }
    test("invalid coordinates and accuracy rejected") { for(f in listOf(fix(1,91.0),fix(1,lon=Double.NaN),fix(1,acc=Float.NaN),fix(1,acc=51f)))bad(snapshot(listOf(f))) }
    test("recording gaps survive export") { val r=PersonalTrackRecorder();r.observe(fix(0),0);r.markGap();r.observe(fix(1),1);val d=doc(r.snapshot());check(d.getElementsByTagNameNS(ns,"trkseg").length==2) }
    test("maximum ordinary track exports within budget") { val s=snapshot(List(10000){fix(it.toLong())});val bytes=encodePersonalTrackGpx(s);check(bytes.size<4*1024*1024 && doc(s).getElementsByTagNameNS(ns,"trkpt").length==10000) }
    test("unusual decimal expansion bounded") { bad(snapshot(List(10000){fix(it.toLong(),Double.MIN_VALUE,Double.MIN_VALUE)})) }
    fun withStore(block: (File, PersonalTrackStore, String) -> Unit) {
        val dir = Files.createTempDirectory("dalveter-gpx-test").toFile()
        try { block(dir, PersonalTrackStore(dir), UUID.randomUUID().toString()) }
        finally { dir.deleteRecursively() }
    }
    test("reviewed revision repeat export matches independent XML parser") {
        withStore { dir, store, id ->
            val saved=store.save(id,snapshot(listOf(fix(1)),listOf(fix(2))),null)
            val source=File(dir,"$id.dvt");val original=source.readBytes()
            val a=ByteArrayOutputStream();val b=ByteArrayOutputStream()
            exportReviewedPersonalTrackGpx(store,id,saved.revision){a}
            exportReviewedPersonalTrackGpx(store,id,saved.revision){b}
            check(a.toByteArray().contentEquals(b.toByteArray()) && source.readBytes().contentEquals(original))
            val parsed=DocumentBuilderFactory.newInstance().apply{isNamespaceAware=true}.newDocumentBuilder().parse(ByteArrayInputStream(a.toByteArray()))
            check(parsed.getElementsByTagNameNS(ns,"trkseg").length==2)
        }
    }
    test("changed revision cannot open destination") {
        withStore { _, store,id ->
            val a=store.save(id,snapshot(listOf(fix(1))),null)
            val b=store.save(id,snapshot(listOf(fix(1),fix(2))),a.revision)
            var opened=false
            check(runCatching{exportReviewedPersonalTrackGpx(store,id,a.revision){opened=true;ByteArrayOutputStream()}}.isFailure)
            check(!opened && store.load(id)==b)
        }
    }
    test("missing damaged and empty source cannot open destination") {
        withStore { dir,store,id ->
            var opens=0
            val opener={opens++;ByteArrayOutputStream()}
            check(runCatching{exportReviewedPersonalTrackGpx(store,id,"missing",opener)}.isFailure)
            val empty=store.save(id,snapshot(),null)
            check(runCatching{exportReviewedPersonalTrackGpx(store,id,empty.revision,opener)}.isFailure)
            val a=store.save(id,snapshot(listOf(fix(1))),empty.revision)
            val file=File(dir,"$id.dvt");val corrupt=file.readBytes().also{it[0]=0};file.writeBytes(corrupt)
            check(runCatching{exportReviewedPersonalTrackGpx(store,id,a.revision,opener)}.isFailure)
            check(opens==0 && file.readBytes().contentEquals(corrupt))
        }
    }
    test("destination open write and close failures preserve source and allow retry") {
        withStore { dir,store,id ->
            val saved=store.save(id,snapshot(listOf(fix(1))),null)
            val source=File(dir,"$id.dvt");val original=source.readBytes()
            check(runCatching{exportReviewedPersonalTrackGpx(store,id,saved.revision){null}}.isFailure)
            var closed=false
            check(runCatching{exportReviewedPersonalTrackGpx(store,id,saved.revision){object:OutputStream(){
                override fun write(b:Int){throw IOException("synthetic write failure")}
                override fun close(){closed=true}
            }}}.isFailure && closed)
            check(runCatching{exportReviewedPersonalTrackGpx(store,id,saved.revision){object:ByteArrayOutputStream(){
                override fun close(){throw IOException("synthetic close failure")}
            }}}.isFailure)
            val retry=ByteArrayOutputStream();exportReviewedPersonalTrackGpx(store,id,saved.revision){retry}
            check(retry.size()>0 && source.readBytes().contentEquals(original))
        }
    }
    test("concurrent append after validation cannot change reviewed export geometry") {
        withStore { _,store,id ->
            val old=store.save(id,snapshot(listOf(fix(1))),null)
            val out=ByteArrayOutputStream()
            exportReviewedPersonalTrackGpx(store,id,old.revision){
                store.save(id,snapshot(listOf(fix(1),fix(2))),old.revision)
                out
            }
            val parsed=DocumentBuilderFactory.newInstance().apply{isNamespaceAware=true}.newDocumentBuilder().parse(ByteArrayInputStream(out.toByteArray()))
            check(parsed.getElementsByTagNameNS(ns,"trkpt").length==1 && store.load(id)!!.snapshot.pointCount==2)
        }
    }
    test("cancelled encoding never opens destination") {
        withStore { _,store,id ->
            val saved = store.save(id,snapshot(List(100){fix(it.toLong())}),null)
            var polls=0
            var opened=false
            val cancelled=java.util.concurrent.CancellationException("GPX")
            val result=runCatching {
                exportReviewedPersonalTrackGpx(store,id,saved.revision,{if(++polls==20) throw cancelled}) {
                    opened=true; ByteArrayOutputStream()
                }
            }
            check(result.exceptionOrNull() === cancelled && !opened && store.load(id)==saved)
        }
    }
    test("cancel after destination opens closes output without writing") {
        withStore { dir, store, id ->
            val saved = store.save(id, snapshot(listOf(fix(1))), null)
            val source = File(dir, "$id.dvt")
            val original = source.readBytes()
            val cancelled = java.util.concurrent.CancellationException("destination opened")
            var opens = 0
            var closes = 0
            val output = object : ByteArrayOutputStream() {
                override fun close() { closes++; super.close() }
            }
            val result = runCatching {
                exportReviewedPersonalTrackGpx(store, id, saved.revision, { if (opens > 0) throw cancelled }) {
                    opens++
                    output
                }
            }
            check(result.exceptionOrNull() === cancelled && opens == 1 && closes == 1 && output.size() == 0)
            check(source.readBytes().contentEquals(original) && store.load(id) == saved)
        }
    }
    test("cancel during close never reports successful GPX handoff") {
        withStore { dir, store, id ->
            val saved = store.save(id, snapshot(listOf(fix(1))), null)
            val source = File(dir, "$id.dvt")
            val original = source.readBytes()
            val cancelled = java.util.concurrent.CancellationException("destination closed")
            var closes = 0
            val output = object : ByteArrayOutputStream() {
                override fun close() { closes++; super.close() }
            }
            val result = runCatching {
                exportReviewedPersonalTrackGpx(store, id, saved.revision, { if (closes > 0) throw cancelled }) { output }
            }
            check(result.exceptionOrNull() === cancelled && closes == 1 && output.size() > 0)
            check(source.readBytes().contentEquals(original) && store.load(id) == saved)
        }
    }
    println("Personal track GPX: $passed scenarios passed")
}
