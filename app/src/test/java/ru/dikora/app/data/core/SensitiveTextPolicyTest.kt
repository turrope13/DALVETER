package ru.dikora.app.data.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dikora.app.data.CoordinateDisplayFormat
import ru.dikora.app.data.PlaceCoordinateFormatter

class SensitiveTextPolicyTest {
    @Test fun allOwnCoordinateFormatsAreDetectedAndRedacted() {
        val marker = "[координаты скрыты]"
        val points = listOf(12.345678 to 34.567891, -12.345678 to -34.567891,
            0.0 to 0.0, 89.999999 to 179.999999, -89.999999 to -179.999999,
            12.0 to -34.0, -12.0 to 34.0)
        for ((lat, lon) in points) for (format in CoordinateDisplayFormat.entries) {
            val text = PlaceCoordinateFormatter.format(lat, lon, format)
            assertTrue(sensitiveCoordinatePattern.containsMatchIn(text))
            assertEquals(marker, redactSensitiveText(text))
            assertEquals("Место: $marker; заметка", redactSensitiveText("Место: $text; заметка"))
            assertEquals(marker, redactSensitiveText(redactSensitiveText(text)))
        }
    }

    @Test fun recognizesDecimalMinuteVariantsWithoutHidingOrdinaryText() {
        val marker = "[координаты скрыты]"
        for (text in listOf("12° 20,1234' N; 34° 30,1234' E",
            "12° 20.1234′ S / 34° 30.1234′ W", "12° 20.1234′ n\n34° 30.1234′ e")) {
            assertEquals(marker, redactSensitiveText(text))
        }
        for (text in listOf("Температура 12°", "Обычная заметка", "Маршрут 12 км", "2026-12-15")) {
            assertEquals(text, redactSensitiveText(text))
        }
    }
}
