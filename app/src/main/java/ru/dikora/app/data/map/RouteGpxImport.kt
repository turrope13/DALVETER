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

data class GpxRoutePoint(val title: String, val coordinates: PlaceCoordinates)
data class GpxRouteDraft(val title: String, val points: List<GpxRoutePoint>, val fromTrack: Boolean, val returnToStart: Boolean)

/** Strict, bounded GPX 1.1 subset. Metadata, elevation and times are not imported. */
fun decodeRouteGpx(bytes: ByteArray, checkCancellation: () -> Unit = {}): GpxRouteDraft {
    require(bytes.size in 1..MAX_ROUTE_DOCUMENT_BYTES) { "GPX пуст или превышает 4 МиБ" }
    checkCancellation()
    val xml = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
    checkCancellation()
    // XML markup is case-sensitive; a DTD cannot be assembled from entity references.
    // Use a character stream to prevent an encoding declaration from bypassing this check.
    require(!xml.contains("<!DOCTYPE") && !xml.contains("<!ENTITY")) { "DTD и объявления сущностей запрещены" }
    val ns = "http://www.topografix.com/GPX/1/1"
    val decimal = Regex("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)")
    val points = mutableListOf<GpxRoutePoint>()
    val path = mutableListOf<String>()
    var kind: String? = null
    var legacyDalveterCreator = false
    var segments = 0
    var markedReturn = false
    var title: String? = null
    var point: PlaceCoordinates? = null
    var pointTitle: String? = null
    var capture: StringBuilder? = null
    var elements = 0
    val handler = object : DefaultHandler2() {
        override fun error(e: SAXParseException) { throw e }
        override fun fatalError(e: SAXParseException) { throw e }
        override fun startDTD(name: String?, publicId: String?, systemId: String?) {
            throw SAXException("DTD и объявления сущностей запрещены")
        }
        override fun resolveEntity(publicId: String?, systemId: String?): InputSource = throw SAXException("Внешние сущности запрещены")
        override fun startElement(uri: String, localName: String, qName: String, attributes: Attributes) {
            checkCancellation()
            require(path.size < 64 && ++elements <= 100_000) { "Слишком сложный GPX" }
            require(capture == null && path.lastOrNull() != "#dv-return") { "Недопустимая вложенность GPX" }
            val name = when {
                uri == ns -> localName
                uri == DALVETER_GPX_NAMESPACE && localName == "returnToStart" -> "#dv-return"
                else -> "#foreign"
            }
            val parent = path.joinToString("/")
            when {
                path.isEmpty() -> {
                    require(name == "gpx" && attributes.getValue("version") == "1.1") { "Поддерживается GPX 1.1" }
                    legacyDalveterCreator = attributes.getValue("creator") == "DALVETER"
                }
                name == "rte" || name == "trk" -> {
                    require(parent == "gpx" && kind == null) { "Выберите файл с одним маршрутом или треком" }
                    kind = name
                }
                name == "#dv-return" -> {
                    require(parent == "gpx/rte/extensions" && !markedReturn && attributes.length == 0) { "Некорректный признак возврата GPX" }
                    markedReturn = true
                }
                name == "wpt" -> throw IllegalArgumentException("Отдельные точки GPX не поддерживаются")
                name == "trkseg" -> {
                    require(parent == "gpx/trk" && ++segments == 1) { "Трек должен иметь один непрерывный сегмент" }
                }
                name == "rtept" || name == "trkpt" -> {
                    require((name == "rtept" && parent == "gpx/rte") || (name == "trkpt" && parent == "gpx/trk/trkseg")) { "Некорректная структура точек GPX" }
                    require(points.size < 501) { "Слишком много точек GPX" }
                    fun coord(key: String): Double {
                        val attribute = attributes.getValue(key).orEmpty()
                        require(attribute.length <= 350) { "Некорректная координата GPX" }
                        val raw = attribute.trim()
                        require(decimal.matches(raw)) { "Некорректная координата GPX" }
                        require(CoordinateValidator.isDecimalInRange(raw, key == "lat")) { "Координаты GPX вне диапазона" }
                        return raw.toDouble()
                    }
                    val lat = coord("lat"); val lon = coord("lon")
                    require(CoordinateValidator.isValid(lat, lon)) { "Координаты GPX вне диапазона" }
                    point = PlaceCoordinates(lat, lon); pointTitle = null
                }
                name == "name" && parent in setOf("gpx/rte", "gpx/trk", "gpx/rte/rtept", "gpx/trk/trkseg/trkpt") -> {
                    require(if (point != null) pointTitle == null else title == null) { "Дублирование названия GPX" }
                    capture = StringBuilder()
                }
            }
            path.add(name)
        }
        override fun characters(ch: CharArray, start: Int, length: Int) {
            checkCancellation()
            if (path.lastOrNull() == "#dv-return") require((start until start + length).all { ch[it].isWhitespace() }) { "Некорректный признак возврата GPX" }
            capture?.let { require(it.length + length <= 4096) { "Название GPX слишком длинное" }; it.append(ch, start, length) }
        }
        override fun endElement(uri: String, localName: String, qName: String) {
            checkCancellation()
            val name = path.removeAt(path.lastIndex)
            if (name == "name" && capture != null) {
                val value = capture.toString(); capture = null
                // XML 1.1 parsers can accept character references forbidden by
                // our XML 1.0 writer. Reject them before creating a route draft.
                var index = 0
                while (index < value.length) {
                    val cp = value.codePointAt(index)
                    require(isGpxXmlCharacter(cp)) { "Недопустимый символ XML в названии GPX" }
                    index += Character.charCount(cp)
                }
                if (point != null) pointTitle = value else title = value
            }
            if (name == "rtept" || name == "trkpt") {
                points.add(GpxRoutePoint(pointTitle?.takeIf { it.isNotBlank() } ?: "Точка ${points.size + 1}", requireNotNull(point)))
                point = null; pointTitle = null
            }
        }
    }
    try {
        val reader = SAXParserFactory.newInstance().apply {
            isNamespaceAware = true
            isValidating = false
        }.newSAXParser().xmlReader
        reader.setFeature("http://xml.org/sax/features/external-general-entities", false)
        reader.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        reader.setProperty("http://xml.org/sax/properties/lexical-handler", handler)
        reader.contentHandler = handler
        reader.entityResolver = handler
        reader.errorHandler = handler
        reader.parse(InputSource(StringReader(xml)))
    } catch (e: SAXException) {
        throw IllegalArgumentException("Не удалось безопасно прочитать GPX 1.1.", e)
    }
    require(kind != null && points.size >= 2 && (kind != "trk" || segments == 1)) { "В GPX нет маршрута с двумя точками" }
    // A maximum-sized closed DALVETER export has 501 points, including a repeat of the first.
    val repeatedStart = kind == "rte" && points.size >= 3 && points.first() == points.last()
    require(!markedReturn || repeatedStart) { "Признак возврата без повторения стартовой точки GPX" }
    // Only legacy DALVETER exports may infer a closing marker at the old 501-point
    // boundary. A foreign file with 501 explicit points must not be silently reduced.
    val close = repeatedStart && (markedReturn || (legacyDalveterCreator && points.size == 501))
    require(points.size <= 500 || close) { "Не более 500 точек; автоматическое сокращение не выполняется" }
    val draft = GpxRouteDraft(title?.takeIf { it.isNotBlank() } ?: "Маршрут GPX", if (close) points.dropLast(1) else points.toList(), kind == "trk", close)
    // SAX callbacks check while parsing. Recheck after validating/materializing
    // the complete draft, before handing it to the caller for review.
    checkCancellation()
    return draft
}
