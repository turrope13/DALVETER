package ru.dikora.app.data.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppearanceCodecTest {
    @Test fun defaultsAndEveryPaletteStyleColorCombinationRoundTrips() {
        val defaults = AppearanceSettings()
        assertEquals(AppearanceBasePalette.NEUTRAL, defaults.basePalette)
        assertEquals(AppearanceIconStyle.OUTLINE, defaults.iconStyle)
        assertNull(defaults.accentHex)
        for (palette in AppearanceBasePalette.entries) {
            for (style in AppearanceIconStyle.entries) {
                for (hex in listOf(null, "#000000", "#FFFFFF", "#A1B2C3")) {
                    val value = AppearanceSettings(hex, style, palette)
                    val encoded = requireNotNull(AppearanceCodec.encode(value))
                    assertEquals(value, AppearanceCodec.decode(encoded))
                }
            }
        }
        assertEquals("2|neutral|default|outline", AppearanceCodec.encode(defaults))
        assertEquals("2|violet|default|outline", AppearanceCodec.encode(
            AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET)
        ))
        assertEquals("2|neutral|#A1B2C3|rounded", AppearanceCodec.encode(
            AppearanceSettings("#A1B2C3", AppearanceIconStyle.ROUNDED)
        ))
    }

    @Test fun invalidColorsDoNotProduceWritableDocuments() {
        for (hex in listOf("", "AABBCC", "#aabbcc", "#ABCDE", "#AABBCCDD", "#GABBCC",
            " #AABBCC", "#AABBCC ", "#AABBCC\n", "#ＡＡＢＢＣＣ", "#00000١", "#" + "F".repeat(4096))) {
            for (palette in AppearanceBasePalette.entries) {
                for (style in AppearanceIconStyle.entries) {
                    assertNull(hex.take(30), AppearanceCodec.encode(AppearanceSettings(hex, style, palette)))
                }
            }
        }
    }

    @Test fun absentMalformedAndFutureDocumentsFallBackAsOneCompleteValue() {
        for (raw in listOf(null, "", "0|neutral|#FFFFFF|rounded", "3|neutral|#ABCDEF|outline",
            "1|#ABCDEF|rounded", "2|sunset|#AABBCC|rounded", "2|Violet|#AABBCC|rounded",
            "2||#AABBCC|outline", "2|violet|#AABBCC|solid", "2|neutral|#AABBCC|ROUNDed",
            "2|violet|#aabbcc|rounded", "2|neutral|#ABCDEF|rounded|extra", "2|violet|#FF00FFFF|rounded",
            "2|violet|#ABCDEF|outline\n", "2|neutral||outline", "2|violet|#BAD|rounded",
            "2|neutral|default|", "#".repeat(4096))) {
            assertEquals(AppearanceSettings(), AppearanceCodec.decode(raw))
        }
    }
}
