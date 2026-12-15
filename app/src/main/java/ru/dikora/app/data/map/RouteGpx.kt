package ru.dikora.app.data.map

import java.math.BigDecimal

internal const val DALVETER_GPX_NAMESPACE = "urn:dalveter:gpx:1"

/** XML 1.0 character repertoire shared by GPX read and write. */
internal fun isGpxXmlCharacter(cp: Int): Boolean = cp == 9 || cp == 10 || cp == 13 ||
    cp in 0x20..0xD7FF || cp in 0xE000..0xFFFD || cp in 0x10000..0x10FFFF

/** GPX 1.1 planned route, not a recorded track. Never silently omit invalid stops. */
fun encodeRouteGpx(title: String, stops: List<RouteStop>, returnToStart: Boolean): ByteArray {
    require(title.isNotBlank() && title.length <= 4096) { "Некорректное название маршрута для GPX" }
    require(stops.size in 2..500 && calculateRouteGeometry(stops, returnToStart).completeMeters != null) {
        "Для GPX нужны минимум две точки с корректными координатами и уникальными идентификаторами"
    }
    require(stops.all { it.title.isNotBlank() && it.title.length <= 4096 }) { "Некорректное название точки для GPX" }
    fun xml(value: String): String = buildString {
        var index = 0
        while (index < value.length) {
            val cp = value.codePointAt(index)
            require(isGpxXmlCharacter(cp)) { "Недопустимый символ XML в названии" }
            when(cp) {
                38 -> append("&amp;"); 60 -> append("&lt;"); 62 -> append("&gt;"); 13 -> append("&#13;")
                else -> appendCodePoint(cp)
            }
            index += Character.charCount(cp)
        }
    }
    fun decimal(value: Double) = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    val ordered = if (returnToStart) stops + stops.first() else stops
    val output = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<gpx version=\"1.1\" creator=\"DALVETER\" xmlns=\"http://www.topografix.com/GPX/1/1\" xmlns:dv=\"$DALVETER_GPX_NAMESPACE\">\n<rte><name>")
        append(xml(title)); append("</name>\n")
        if (returnToStart) append("<extensions><dv:returnToStart/></extensions>\n")
        for (stop in ordered) {
            val point = requireNotNull(stop.coordinates)
            append("<rtept lat=\""); append(decimal(point.latitude)); append("\" lon=\""); append(decimal(if (point.longitude == 180.0) -180.0 else point.longitude)); append("\"><name>")
            append(xml(stop.title)); append("</name></rtept>\n")
            require(length <= MAX_ROUTE_DOCUMENT_BYTES) { "GPX превышает 4 МБ" }
        }
        append("</rte></gpx>\n")
    }.toByteArray(Charsets.UTF_8)
    require(output.size <= MAX_ROUTE_DOCUMENT_BYTES) { "GPX превышает 4 МБ" }
    return output
}
