import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.*
import java.io.ByteArrayInputStream
import java.io.File
import javax.xml.XMLConstants
import javax.xml.transform.stream.StreamSource
import javax.xml.validation.SchemaFactory
import kotlin.math.abs
import kotlin.random.Random

fun main(args: Array<String>) {
    var passed = 0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    fun xml(body: String) = "<gpx xmlns=\"http://www.topografix.com/GPX/1/1\" version=\"1.1\" creator=\"test\">$body</gpx>"
    fun read(body: String) = previewTrackGpx(xml(body).toByteArray())
    fun pt(lat: String = "55", lon: String = "37") = "<trkpt lat=\"$lat\" lon=\"$lon\"/>"
    fun seg(vararg points: String) = "<trkseg>${points.joinToString("")}</trkseg>"
    fun track(vararg parts: String) = "<trk>${parts.joinToString("")}</trk>"
    fun bad(body: String) = check(runCatching { read(body) }.isFailure)
    fun fix(t: Long, lat: Double = 55.0, lon: Double = 37.0) = PersonalTrackFix(PlaceCoordinates(lat,lon),t,5f)
    fun snapshot(vararg segments: List<PersonalTrackFix>) = PersonalTrackSnapshot(segments.toList(),segments.sumOf { it.size },0.0,false,false)
    test("CDATA title and comment preserve literal declaration markers") {
        val d = read("<!-- literal <!ENTITY is comment text -->" +
            track("<name><![CDATA[Трек <!DOCTYPE не декларация]]></name>",seg(pt())))
        check(d.tracks.single().name == "Трек <!DOCTYPE не декларация")
    }
    test("multiple tracks and segments never bridged") {
        val d = read(track("<name>Первый</name>",seg(pt(),pt("55","38")),seg(pt("70","100")))+track(seg(pt("80","-180"))))
        check(d.tracks.size==2 && d.pointCount==4 && d.tracks[0].name=="Первый" && d.tracks[1].name=="Трек 2")
        check(abs(d.estimatedMeters-OfflineGeodesy.leg(PlaceCoordinates(55.0,37.0),PlaceCoordinates(55.0,38.0))!!.meters)<1e-8)
    }
    test("empty segments retained and counted") { val d=read(track(seg(),seg(pt()),seg()));check(d.tracks.single().emptySegments==2 && d.tracks.single().segments.size==3) }
    test("mixed routes and waypoints explicitly counted") { val d=read("<wpt lat=\"55\" lon=\"37\"/><rte><rtept lat=\"55\" lon=\"37\"/></rte>"+track(seg(pt())));check(d.ignoredRoutes==1 && d.ignoredWaypoints==1 && d.pointCount==1) }
    test("metadata and foreign extensions ignored") { val d=read(track("<name>Тест &amp; лес</name>",seg("<trkpt lat=\"55\" lon=\"37\"><time>2026-01-01T12:00:00Z</time><ele>100</ele><extensions><x:trkpt xmlns:x=\"urn:foreign\" lat=\"0\" lon=\"0\"/></extensions></trkpt>")));check(d.pointCount==1 && d.tracks.single().name=="Тест & лес") }
    test("only direct GPX track ancestry contributes geometry") {
        val foreignSegment = """<ext:trkseg xmlns:ext="urn:example">${pt("0", "0")}</ext:trkseg>"""
        val nestedTrack = "<extensions>" + track(seg(pt("1", "1"))) + "</extensions>"
        val document = read(nestedTrack + track(foreignSegment, seg(pt())))
        check(document.tracks.single().segments == listOf(listOf(PlaceCoordinates(55.0, 37.0))))
        bad(track("<wrong>" + seg(pt()) + "</wrong>"))
    }
    test("bad coordinates and precision boundaries") { for(p in listOf(pt("90.00000000000000001"),pt("55","180.00000000000000001"),pt("NaN"),pt("5e1"),pt("55,0"),pt("0".repeat(351)),"<trkpt lat=\"55\"/>"))bad(track(seg(p)));check(read(track(seg(pt("90","180")))).pointCount==1) }
    test("coordinate errors identify track segment and point without raw coordinate") {
        val invalid = track(seg(pt())) + track(seg(), seg(pt(), "<trkpt lat=\"55\"/>"))
        val error = runCatching { read(invalid) }.exceptionOrNull()
        check(error is IllegalArgumentException)
        check(error.message?.contains("трек 2, сегмент 2, точка 2") == true)
        check(error.message?.contains("долгота (lon)") == true)
        val secret = "987654321"
        val invalidLatitude = runCatching { read(track(seg(pt(secret)))) }.exceptionOrNull()
        check(invalidLatitude is IllegalArgumentException)
        check(invalidLatitude.message?.contains("широта (lat)") == true)
        check(invalidLatitude.message?.contains(secret) == false)
    }
    test("invalid structures and empty documents") { bad("");bad(track(seg()));bad(track(pt()));bad(track(seg("<trkseg/>")));bad(track(seg(pt()),"<name>A</name><name>B</name>"));bad(track("<name><x/></name>",seg(pt()))) }
    test("DTD entity and malformed UTF8 denied") { for(s in listOf("<!DOCTYPE gpx [<!ENTITY x SYSTEM 'file:///etc/passwd'>]>"+xml(track(seg(pt()))),"<!DOCTYPE gpx SYSTEM 'https://example.invalid/x'>"+xml(track(seg(pt()))),xml(track(seg(pt()))).replace("1.1","1.0")))check(runCatching{previewTrackGpx(s.toByteArray())}.isFailure);check(runCatching{previewTrackGpx(byteArrayOf(0xc3.toByte(),0x28))}.isFailure) }
    test("bounded data and cancellation") { check(runCatching{previewTrackGpx(ByteArray(MAX_ROUTE_DOCUMENT_BYTES+1))}.isFailure);check(runCatching{previewTrackGpx(xml(track(seg(pt()))).toByteArray()){error("cancel")}}.exceptionOrNull()?.message=="cancel");bad(track(seg(*Array(10001){pt()})));bad(List(101){track(seg(pt()))}.joinToString(""));bad(track(*Array(10001){seg()}));bad(track("<name>${"a".repeat(4097)}</name>",seg(pt()))) }
    test("namespace and BOM") { val d=previewTrackGpx(("\uFEFF"+xml(track(seg(pt())))).toByteArray());check(d.pointCount==1);check(runCatching{previewTrackGpx("<gpx version=\"1.1\">${track(seg(pt()))}</gpx>".toByteArray())}.isFailure) }
    test("personal export roundtrip preserves geometry") { val s=snapshot(listOf(fix(1),fix(2,55.0,38.0)),listOf(fix(3,70.0,100.0),fix(4,70.0,101.0)));val d=previewTrackGpx(encodePersonalTrackGpx(s));check(d.tracks.single().segments==s.segments.map{it.map{p->p.coordinates}}) }
    test("maximum ordinary track") { val s=snapshot(List(10000){fix(it.toLong(),55.0,37.0+it*0.00001)});check(previewTrackGpx(encodePersonalTrackGpx(s)).pointCount==10000) }
    test("seeded segmented distance consistency") { val rng=Random(83);repeat(100){val s=snapshot(*Array(4){i->List(10){j->fix((i*10+j).toLong(),rng.nextDouble(40.0,80.0),rng.nextDouble(-180.0,180.0))}});val d=previewTrackGpx(encodePersonalTrackGpx(s));val m=s.segments.sumOf{seg->seg.zipWithNext().sumOf{(a,b)->OfflineGeodesy.leg(a.coordinates,b.coordinates)!!.meters}};check(abs(d.estimatedMeters-m)<1e-6)} }
    if(args.isNotEmpty()) {
        val sf=SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI)
        sf.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");sf.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
        val schema=sf.newSchema(File(args[0]))
        fun validate(bytes: ByteArray) { val v=schema.newValidator();v.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");v.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");v.validate(StreamSource(ByteArrayInputStream(bytes))) }
        test("official XSD accepts segmented personal export and date line alias") { validate(encodePersonalTrackGpx(snapshot(listOf(fix(1,90.0,180.0),fix(2,-90.0,-180.0)),listOf(fix(3))))) }
        test("official XSD accepts max points") { validate(encodePersonalTrackGpx(snapshot(List(10000){fix(it.toLong())}))) }
        test("official XSD rejects malformed coordinate and invalid longitude +180") { check(runCatching{validate(xml(track(seg(pt("91")))).toByteArray())}.isFailure);check(runCatching{validate(xml(track(seg(pt("55","180")))).toByteArray())}.isFailure) }
    }
    println("GPX preview: $passed scenarios passed")
}
