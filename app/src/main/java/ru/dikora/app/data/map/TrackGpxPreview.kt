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
data class GpxTrackPreview(val name: String, val segments: List<List<PlaceCoordinates>>, val estimatedMeters: Double) {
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
    val tracks = ArrayList<GpxTrackPreview>()
    var segments: MutableList<List<PlaceCoordinates>>? = null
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
            val parent = path.joinToString("/")
            when {
                path.isEmpty() -> require(tag == "gpx" && attributes.getValue("version") == "1.1") { "Поддерживается GPX 1.1" }
                tag == "trk" && parent == "gpx" -> {
                    require(tracks.size < 100) { "Слишком много треков" }
                    segments = ArrayList(); name = null; meters = 0.0
                }
                tag == "trkseg" && parent == "gpx/trk" -> {
                    require(++segmentCount <= 10_000) { "Слишком много сегментов" }
                    segment = ArrayList()
                }
                tag == "trkpt" && parent == "gpx/trk/trkseg" -> {
                    require(++points <= 10_000) { "Слишком много точек: максимум 10000" }
                    val current = requireNotNull(segment)
                    fun location() = "GPX: трек ${tracks.size + 1}, сегмент ${requireNotNull(segments).size + 1}, точка ${current.size + 1}"
                    val lat = parseGpxCoordinate(attributes.getValue("lat"), true, decimal, ::location)
                    val lon = parseGpxCoordinate(attributes.getValue("lon"), false, decimal, ::location)
                    require(CoordinateValidator.isValid(lat, lon)) { "${location()}: координаты вне диапазона" }
                    val p = PlaceCoordinates(lat, lon)
                    current.lastOrNull()?.let { meters += requireNotNull(OfflineGeodesy.leg(it, p)).meters }
                    current.add(p)
                }
                tag == "name" && parent == "gpx/trk" -> { require(name == null) { "Повтор названия трека" }; capture = StringBuilder() }
                tag == "rte" && parent == "gpx" -> routes++
                tag == "wpt" && parent == "gpx" -> waypoints++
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
            val parent = path.joinToString("/")
            when {
                tag == "name" && parent == "gpx/trk" -> { name = requireNotNull(capture).toString(); capture = null }
                tag == "trkseg" && parent == "gpx/trk" -> { requireNotNull(segments).add(requireNotNull(segment).toList()); segment = null }
                tag == "trk" && parent == "gpx" -> {
                    tracks.add(GpxTrackPreview(name?.takeIf { it.isNotBlank() } ?: "Трек ${tracks.size + 1}", requireNotNull(segments).toList(), meters))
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
