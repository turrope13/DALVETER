package ru.dikora.app.data.connect

import java.io.InputStream
import java.io.StringReader
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.time.Instant
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

const val CONNECT_MAX_BYTES = 4 * 1024 * 1024
private const val MAX_POINTS = 50000
fun readConnectBytes(input: InputStream, check: () -> Unit = {}): ByteArray {
    val out = ByteArrayOutputStream(); val buffer = ByteArray(8192)
    while (true) {
        check(); val n = input.read(buffer); check()
        if (n < 0) break
        if (n == 0) throw java.io.IOException("Источник GPX не возвращает данные")
        require(n <= CONNECT_MAX_BYTES-out.size()) { "Файл больше 4 МиБ" }
        out.write(buffer,0,n)
    }
    return out.toByteArray()
}
/** GPX 1.0/1.1 tracks only; preserve segment breaks and optional timestamps. Never infer live status. */
fun parseDogGpx(bytes: ByteArray, check: () -> Unit = {}): List<DogTrack> =
    parseDogGpx(bytes, check, rejectDuplicateFields = true)

// Older versions accepted these documents. Keep existing sessions readable without rewriting them.
internal fun parseSavedDogGpx(bytes: ByteArray, check: () -> Unit = {}): List<DogTrack> =
    parseDogGpx(bytes, check, rejectDuplicateFields = false)

private fun parseDogGpx(bytes: ByteArray, check: () -> Unit, rejectDuplicateFields: Boolean): List<DogTrack> {
    require(bytes.size in 1..CONNECT_MAX_BYTES) { "Пустой или слишком большой GPX" }
    val xml = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
    require(!xml.contains("<!DOCTYPE") && !xml.contains("<!ENTITY")) { "DTD и сущности запрещены" }
    val tracks = mutableListOf<DogTrack>(); val path = mutableListOf<String>(); var ns = ""
    var segments = mutableListOf<List<ConnectPoint>>(); var segment = mutableListOf<ConnectPoint>()
    var hasTrackName = false
    var name = ""; var point: ConnectPoint? = null; var capture: StringBuilder? = null; var count=0; var elements=0; var totalSegments=0; var totalTracks=0
    val handler = object: DefaultHandler() {
        override fun resolveEntity(publicId: String?, systemId: String?): InputSource = throw SAXException("Внешние сущности запрещены")
        override fun error(e: org.xml.sax.SAXParseException) { throw e }
        override fun fatalError(e: org.xml.sax.SAXParseException) { throw e }
        override fun startElement(uri: String, localName: String, qName: String, a: Attributes) {
            check(); require(path.size < 48 && ++elements <= 400000 && capture == null) { "Слишком сложный GPX" }
            if (path.isEmpty()) { ns = uri; require(localName == "gpx" && ((ns == "http://www.topografix.com/GPX/1/1" && a.getValue("version")=="1.1") || (ns == "http://www.topografix.com/GPX/1/0" && a.getValue("version")=="1.0"))) { "Поддерживается GPX 1.0/1.1" } }
            val n = if(uri==ns) localName else "#foreign"
            val parent = path.joinToString("/")
            when {
                n=="trk" && parent=="gpx" -> { require(++totalTracks<=100) { "Слишком много треков GPX" }; name=""; hasTrackName=false; segments=mutableListOf() }
                n=="trkseg" && parent=="gpx/trk" -> { require(++totalSegments<=2000); segment=mutableListOf() }
                n=="trkpt" && parent=="gpx/trk/trkseg" -> { require(++count<=MAX_POINTS); point=ConnectPoint(a.getValue("lat").toDouble(), a.getValue("lon").toDouble()) }
                n=="name" && parent=="gpx/trk" -> {
                    require(!rejectDuplicateFields || !hasTrackName) { "Повтор названия трека GPX" }
                    hasTrackName = true
                    capture = StringBuilder()
                }
                n=="time" && parent=="gpx/trk/trkseg/trkpt" -> {
                    require(!rejectDuplicateFields || requireNotNull(point).time == null) { "Повтор времени точки GPX" }
                    capture = StringBuilder()
                }
            }
            path.add(n)
        }
        override fun characters(ch: CharArray, start: Int, length: Int) { capture?.let { require(it.length+length<=256); it.append(ch,start,length) } }
        override fun endElement(uri: String, localName: String, qName: String) {
            check(); val full=path.joinToString("/"); path.removeAt(path.lastIndex)
            when(full) {
                "gpx/trk/name" -> { name=requireNotNull(capture).toString().trim(); capture=null }
                "gpx/trk/trkseg/trkpt/time" -> { point=requireNotNull(point).copy(time=Instant.parse(requireNotNull(capture).toString().trim())); capture=null }
                "gpx/trk/trkseg/trkpt" -> { segment.add(requireNotNull(point)); point=null }
                "gpx/trk/trkseg" -> { if(segment.isNotEmpty()) segments.add(segment.toList()) }
                "gpx/trk" -> { if(segments.isNotEmpty()) tracks.add(DogTrack(name.ifBlank { "Трек ${tracks.size+1}" },segments.toList())) }
            }
        }
    }
    val reader = SAXParserFactory.newInstance().apply { isNamespaceAware=true; isValidating=false }.newSAXParser().xmlReader
    reader.contentHandler=handler; reader.entityResolver=handler; reader.errorHandler=handler
    reader.parse(InputSource(StringReader(xml)))
    require(tracks.isNotEmpty()) { "В GPX нет треков; маршруты и точки импортируются в разделе «Маршруты»" }
    return tracks.toList()
}
