package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCoordinates
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.SAXParseException
import org.xml.sax.ext.DefaultHandler2

internal data class KmlRouteDraft(val title: String, val points: List<PlaceCoordinates>)

private const val KML_NS = "http://www.opengis.net/kml/2.2"
private const val MAX_KML_POINTS = 500
private const val MAX_KML_COMPONENT = 350
private const val MAX_KML_COORDINATE_TEXT = 1024 * 1024
private val kmlDecimal = Regex("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)")
private val kmlUnsupported = "Поддерживается KML 2.2 с одной меткой Placemark и одной линией LineString, без внешних ресурсов и других объектов."

/** Offline subset: one line, ordered longitude/latitude tuples, no altitude or metadata import. */
internal fun decodeRouteKml(bytes: ByteArray, checkCancellation: () -> Unit = {}): KmlRouteDraft {
    require(bytes.size in 1..MAX_ROUTE_DOCUMENT_BYTES) { "KML пуст или превышает 4 МиБ" }
    checkCancellation()
    val xml = try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
    } catch (e: CharacterCodingException) {
        throw IllegalArgumentException("Нужен текстовый KML в UTF-8; архив KMZ не поддерживается", e)
    }
    checkCancellation()
    // Character stream keeps the encoding declaration from changing the validated bytes.
    require(!xml.contains("<!DOCTYPE") && !xml.contains("<!ENTITY")) { "DTD и объявления сущностей в KML запрещены" }
    val path = mutableListOf<String>()
    var hasPlacemark = false
    var hasLine = false
    var title: String? = null
    var points: List<PlaceCoordinates>? = null
    var capture: StringBuilder? = null
    var textOnly = false
    var elements = 0
    val handler = object : DefaultHandler2() {
        override fun error(e: SAXParseException) { throw e }
        override fun fatalError(e: SAXParseException) { throw e }
        override fun startDTD(name: String?, publicId: String?, systemId: String?) {
            throw SAXException("DTD в KML запрещён")
        }
        override fun resolveEntity(publicId: String?, systemId: String?): InputSource =
            throw SAXException("Внешние ресурсы в KML запрещены")
        override fun resolveEntity(name: String?, publicId: String?, baseURI: String?, systemId: String?): InputSource =
            throw SAXException("Внешние ресурсы в KML запрещены")
        override fun processingInstruction(target: String?, data: String?) {
            throw SAXException("Инструкции обработки в KML не поддерживаются")
        }
        override fun startElement(uri: String, localName: String, qName: String, attributes: Attributes) {
            checkCancellation()
            require(path.size < 64 && ++elements <= 2048) { "Слишком сложный KML" }
            require(uri == KML_NS && !textOnly) { kmlUnsupported }
            require((0 until attributes.length).all {
                attributes.getURI(it).isEmpty() && attributes.getLocalName(it) == "id"
            }) { kmlUnsupported }
            val parent = path.lastOrNull()
            val inContainer = parent == "kml" || parent == "Document" || parent == "Folder"
            textOnly = when (localName) {
                "kml" -> { require(parent == null) { kmlUnsupported }; false }
                "Document", "Folder" -> { require(inContainer) { kmlUnsupported }; false }
                "Placemark" -> {
                    require(inContainer && !hasPlacemark) { kmlUnsupported }
                    hasPlacemark = true; false
                }
                "LineString" -> {
                    require(parent == "Placemark" && !hasLine) { kmlUnsupported }
                    hasLine = true; false
                }
                "coordinates" -> {
                    require(parent == "LineString" && points == null) { kmlUnsupported }
                    capture = StringBuilder(); true
                }
                "name" -> {
                    require(parent in setOf("Document", "Folder", "Placemark")) { kmlUnsupported }
                    if (parent == "Placemark") {
                        require(title == null) { "Дублирование названия KML" }
                        capture = StringBuilder()
                    }
                    true
                }
                "description", "visibility", "open" -> {
                    require(parent in setOf("Document", "Folder", "Placemark")) { kmlUnsupported }; true
                }
                "altitudeMode", "extrude", "tessellate" -> {
                    require(parent == "LineString") { kmlUnsupported }; true
                }
                else -> throw IllegalArgumentException(kmlUnsupported)
            }
            path.add(localName)
        }
        override fun characters(ch: CharArray, start: Int, length: Int) {
            checkCancellation()
            val builder = capture
            if (builder != null) {
                val limit = if (path.last() == "coordinates") MAX_KML_COORDINATE_TEXT else 4096
                require(length <= limit - builder.length) { "Слишком длинное поле KML" }
                builder.append(ch, start, length)
            } else if (!textOnly) {
                require((start until start + length).all { ch[it].isKmlWhitespace() }) { kmlUnsupported }
            }
        }
        override fun endElement(uri: String, localName: String, qName: String) {
            checkCancellation()
            path.removeAt(path.lastIndex)
            capture?.let { captured ->
                if (localName == "coordinates") points = readKmlCoordinates(captured, checkCancellation)
                else {
                    val value = captured.toString()
                    require(value.codePoints().allMatch { isGpxXmlCharacter(it) }) { "Недопустимый символ в названии KML" }
                    title = value
                }
            }
            capture = null; textOnly = false
        }
    }
    try {
        val reader = SAXParserFactory.newInstance().apply {
            isNamespaceAware = true
            isValidating = false
        }.newSAXParser().xmlReader
        // Required on both platform readers; never continue if protective configuration fails.
        reader.setFeature("http://xml.org/sax/features/external-general-entities", false)
        reader.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        reader.setProperty("http://xml.org/sax/properties/lexical-handler", handler)
        reader.contentHandler = handler
        reader.entityResolver = handler
        reader.errorHandler = handler
        reader.parse(InputSource(StringReader(xml)))
    } catch (e: SAXException) {
        throw IllegalArgumentException("Не удалось безопасно прочитать KML 2.2. Архивы KMZ не поддерживаются.", e)
    }
    checkCancellation()
    val ordered = requireNotNull(points) { "В KML не найдена линия с координатами" }
    return KmlRouteDraft(title?.takeUnless { it.isBlank() } ?: "Маршрут KML", ordered)
}

private fun Char.isKmlWhitespace() = this == ' ' || this == '\t' || this == '\n' || this == '\r'

private fun readKmlCoordinates(text: CharSequence, checkCancellation: () -> Unit): List<PlaceCoordinates> {
    var i = 0
    val points = mutableListOf<PlaceCoordinates>()
    while (i < text.length) {
        checkCancellation()
        if (text[i].isKmlWhitespace()) { ++i; continue }
        require(points.size < MAX_KML_POINTS) { "Не более 500 точек KML; линия не сокращается автоматически" }
        val start = i
        while (i < text.length && !text[i].isKmlWhitespace()) {
            require(i - start < 3 * MAX_KML_COMPONENT + 2) { "Слишком длинная координата KML" }
            ++i
        }
        val tuple = text.subSequence(start, i).split(',')
        require(tuple.size in 2..3 && tuple.all { it.length <= MAX_KML_COMPONENT && kmlDecimal.matches(it) }) {
            "В KML ожидаются долгота,широта[,высота] в десятичной записи"
        }
        require(CoordinateValidator.isDecimalInRange(tuple[0], false) &&
            CoordinateValidator.isDecimalInRange(tuple[1], true) &&
            (tuple.size != 3 || tuple[2].toDouble().isFinite())) { "Координаты KML вне диапазона" }
        points.add(PlaceCoordinates(tuple[1].toDouble(), tuple[0].toDouble()))
    }
    require(points.size >= 2) { "Линия KML должна содержать минимум две точки" }
    return points.toList()
}
