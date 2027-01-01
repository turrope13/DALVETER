package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCoordinates
import java.io.StringReader
import java.nio.ByteBuffer
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.SAXParseException
import org.xml.sax.ext.DefaultHandler2

/** Read-only geometry, not a recorded session. Never invents times or GPS accuracy. */
data class GpxTrackPreview(val name: String, val segments: List<List<PlaceCoordinates>>, val estimatedMeters: Double,
    val pointTimes: Map<Int, String> = emptyMap(),
) {
    val pointCount: Int get() = segments.sumOf { it.size }
    val emptySegments: Int get() = segments.count { it.isEmpty() }
}

data class GpxTrackDocument(val tracks: List<GpxTrackPreview>, val ignoredRoutes: Int, val ignoredWaypoints: Int) {
    val pointCount: Int get() = tracks.sumOf { it.pointCount }
    val estimatedMeters: Double get() = tracks.sumOf { it.estimatedMeters }
}

private fun parseGpxCoordinate(attribute: String?, latitude: Boolean, decimal: Regex, location: () -> String): Double {
    val label = if (latitude) "широта (lat)" else "долгота (lon)"
    requireNotNull(attribute) { "${location()}: отсутствует $label" }
    require(attribute.length <= 350) { "${location()}: $label — слишком длинное значение" }
    val raw = attribute.trim()
    require(raw.isNotEmpty()) { "${location()}: $label — пустое значение" }
    require(decimal.matches(raw)) { "${location()}: $label — ожидается число с десятичной точкой" }
    require(CoordinateValidator.isDecimalInRange(raw, latitude)) { "${location()}: $label вне диапазона" }
    return raw.toDouble()
}

/** Bounded GPX 1.1 geometry reader. Metadata, times, elevations and extensions are not interpreted. */
fun previewTrackGpx(bytes: ByteArray, checkCancellation: () -> Unit = {}): GpxTrackDocument {
    require(bytes.size in 1..MAX_ROUTE_DOCUMENT_BYTES) { "GPX пуст или превышает 4 МиБ" }
    checkCancellation()
    val xml = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
    val ns = "http://www.topografix.com/GPX/1/1"
    val decimal = Regex("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)")
    val path = ArrayList<String>()
    // The accepted root is always GPX. Match its direct descendants by depth
    // and name, without building path strings for every SAX start/end event.
    fun atRoot() = path.size == 1
    fun atTrack() = path.size == 2 && path[1] == "trk"
    fun atSegment() = path.size == 3 && path[1] == "trk" && path[2] == "trkseg"
    val tracks = ArrayList<GpxTrackPreview>()
    var segments: MutableList<List<PlaceCoordinates>>? = null
    var pointIndex = -1
    val times = mutableMapOf<Int, String>()
    fun atPoint() = path.size == 4 && path[1] == "trk" && path[2] == "trkseg" && path[3] == "trkpt"
    var segment: MutableList<PlaceCoordinates>? = null
    var name: String? = null
    var capture: StringBuilder? = null
    var points = 0; var segmentCount = 0; var elements = 0; var routes = 0; var waypoints = 0
    var meters = 0.0
    val handler = object : DefaultHandler2() {
        override fun startDTD(name: String?, publicId: String?, systemId: String?) {
            throw SAXException("DTD и сущности запрещены")
        }
        override fun resolveEntity(name: String?, publicId: String?, baseURI: String?, systemId: String?): InputSource =
            throw SAXException("Внешние сущности запрещены")
        override fun error(e: SAXParseException) { throw e }
        override fun fatalError(e: SAXParseException) { throw e }
        override fun resolveEntity(publicId: String?, systemId: String?): InputSource = throw SAXException("Внешние сущности запрещены")
        override fun startElement(uri: String, localName: String, qName: String, attributes: Attributes) {
            checkCancellation()
            require(path.size < 64 && ++elements <= 100_000 && capture == null) { "Слишком сложный GPX" }
            val tag = if (uri == ns) localName else "#foreign"
            when {
                path.isEmpty() -> require(tag == "gpx" && attributes.getValue("version") == "1.1") { "Поддерживается GPX 1.1" }
                tag == "trk" && atRoot() -> {
                    require(tracks.size < 100) { "Слишком много треков" }
                    segments = ArrayList(); name = null; meters = 0.0
                    times.clear(); pointIndex = -1
                }
                tag == "trkseg" && atTrack() -> {
                    require(++segmentCount <= 10_000) { "Слишком много сегментов" }
                    segment = ArrayList()
                }
                tag == "trkpt" && atSegment() -> {
                    require(++points <= 10_000) { "Слишком много точек: максимум 10000" }
                    val current = requireNotNull(segment)
                    fun location() = "GPX: трек ${tracks.size + 1}, сегмент ${requireNotNull(segments).size + 1}, точка ${current.size + 1}"
                    val lat = parseGpxCoordinate(attributes.getValue("lat"), true, decimal, ::location)
                    val lon = parseGpxCoordinate(attributes.getValue("lon"), false, decimal, ::location)
                    require(CoordinateValidator.isValid(lat, lon)) { "${location()}: координаты вне диапазона" }
                    val p = PlaceCoordinates(lat, lon)
                    current.lastOrNull()?.let { meters += requireNotNull(OfflineGeodesy.leg(it, p)).meters }
                    current.add(p)
                    pointIndex++
                }
                tag == "time" && atPoint() -> {
                    require(pointIndex !in times) { "Повтор времени точки" }
                    capture = StringBuilder()
                }
                tag == "name" && atTrack() -> { require(name == null) { "Повтор названия трека" }; capture = StringBuilder() }
                tag == "rte" && atRoot() -> routes++
                tag == "wpt" && atRoot() -> waypoints++
                tag in setOf("gpx", "trk", "trkseg", "trkpt") && "extensions" !in path && "#foreign" !in path ->
                    throw IllegalArgumentException("Некорректная вложенность трека GPX")
            }
            path.add(tag)
        }
        override fun characters(ch: CharArray, start: Int, length: Int) {
            checkCancellation()
            capture?.let { require(it.length + length <= 4096) { "Название GPX слишком длинное" }; it.append(ch, start, length) }
        }
        override fun endElement(uri: String, localName: String, qName: String) {
            checkCancellation()
            val tag = path.removeAt(path.lastIndex)
            when {
                tag == "time" && atPoint() -> {
                    val raw = requireNotNull(capture).toString().trim()
                    require(raw.length in 19..48)
                    java.time.OffsetDateTime.parse(raw)
                    times[pointIndex] = raw
                    capture = null
                }
                tag == "name" && atTrack() -> { name = requireNotNull(capture).toString(); capture = null }
                tag == "trkseg" && atTrack() -> { requireNotNull(segments).add(requireNotNull(segment).toList()); segment = null }
                tag == "trk" && atRoot() -> {
                    tracks.add(GpxTrackPreview(name?.takeIf { it.isNotBlank() } ?: "Трек ${tracks.size + 1}", requireNotNull(segments).toList(), meters, times.toMap()))
                    segments = null; name = null
                }
            }
        }
    }
    val reader = SAXParserFactory.newInstance().apply { isNamespaceAware = true; isValidating = false }.newSAXParser().xmlReader
    reader.setFeature("http://xml.org/sax/features/external-general-entities", false)
    reader.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
    reader.setProperty("http://xml.org/sax/properties/lexical-handler", handler)
    reader.contentHandler = handler; reader.entityResolver = handler; reader.errorHandler = handler
    reader.parse(InputSource(StringReader(xml)))
    checkCancellation()
    require(points > 0) { "В GPX нет точек трека; отдельные метки и маршруты здесь не читаются" }
    return GpxTrackDocument(tracks.toList(), routes, waypoints)
}

/** Only write the reviewed fields. Unknown XML, links and extensions never enter the output. */
internal fun encodeReviewedTracks(doc: GpxTrackDocument, checkCancellation: () -> Unit = {}): ByteArray {
    require(doc.tracks.size in 1..100 && doc.pointCount in 1..10_000)
    val xml = StringBuilder()
    fun put(value: String) {
        require(xml.length + value.length <= MAX_ROUTE_DOCUMENT_BYTES)
        xml.append(value)
    }
    fun decimal(value: Double) = java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    put("""<?xml version="1.0" encoding="UTF-8"?><gpx xmlns="http://www.topografix.com/GPX/1/1" version="1.1" creator="DALVETER">""")
    for (track in doc.tracks) {
        val safeName = track.name.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\r", "&#13;")
        put("<trk><name>$safeName</name>")
        var index = 0
        for (segment in track.segments) {
            put("<trkseg>")
            for (p in segment) {
                checkCancellation()
                require(CoordinateValidator.isValid(p.latitude, p.longitude))
                val lon = if (p.longitude == 180.0) -180.0 else p.longitude
                put("""<trkpt lat="${decimal(p.latitude)}" lon="${decimal(lon)}">""")
                track.pointTimes[index++]?.let {
                    java.time.OffsetDateTime.parse(it)
                    put("<time>$it</time>")
                }
                put("</trkpt>")
            }
            put("</trkseg>")
        }
        put("</trk>")
    }
    put("</gpx>")
    return xml.toString().toByteArray().also { require(it.size <= MAX_ROUTE_DOCUMENT_BYTES) }
}
