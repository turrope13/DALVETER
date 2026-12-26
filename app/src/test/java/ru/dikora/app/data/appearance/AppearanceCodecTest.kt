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
        assertEquals(AppearanceGlassMode.OFF, defaults.glassMode)
        assertEquals(50, defaults.glassIntensity)
        assertEquals(AppearanceCardShape.NORMAL, defaults.cardShape)
        assertEquals(AppearanceDensity.COMFORTABLE, defaults.density)
        assertNull(defaults.navigationAccentHex)
        assertEquals(AppearanceMotion.SYSTEM, defaults.motion)
        assertEquals(AppearanceBadgeStyle.FLAT, defaults.badgeStyle)
        for (palette in AppearanceBasePalette.entries) {
            for (style in AppearanceIconStyle.entries) {
                for (hex in listOf(null, "#000000", "#FFFFFF", "#A1B2C3")) {
                    val value = AppearanceSettings(hex, style, palette)
                    val encoded = requireNotNull(AppearanceCodec.encode(value))
                    assertEquals(value, AppearanceCodec.decode(encoded))
                }
            }
        }
        assertEquals("3|neutral|default|outline|off|50|normal|comfortable|inherit|system", AppearanceCodec.encode(defaults))
        assertEquals("3|violet|default|outline|off|50|normal|comfortable|inherit|system", AppearanceCodec.encode(
            AppearanceSettings(basePalette = AppearanceBasePalette.VIOLET)
        ))
        assertEquals("3|neutral|#A1B2C3|rounded|off|50|normal|comfortable|inherit|system", AppearanceCodec.encode(
            AppearanceSettings("#A1B2C3", AppearanceIconStyle.ROUNDED)
        ))
    }

    @Test fun invalidColorsDoNotProduceWritableDocuments() {
        for (hex in listOf("", "AABBCC", "#aabbcc", "#ABCDE", "#AABBCCDD", "#GABBCC",
            " #AABBCC", "#AABBCC ", "#AABBCC\n", "#ＡＡＢＢＣＣ", "#00000١", "#" + "F".repeat(4096))) {
            for (palette in AppearanceBasePalette.entries) {
                for (style in AppearanceIconStyle.entries) {
                    assertNull(hex.take(30), AppearanceCodec.encode(AppearanceSettings(hex, style, palette)))
                    assertNull(hex.take(30), AppearanceCodec.encode(AppearanceSettings(
                        null, style, palette, navigationAccentHex = hex
                    )))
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

    @Test fun allGreenV2DocumentsDecodeWithOnlyNewDefaults() {
        // These are the only historically shipped v2 palette tokens.
        for (palette in listOf(AppearanceBasePalette.NEUTRAL, AppearanceBasePalette.VIOLET)) {
            for (style in AppearanceIconStyle.entries) {
                for (hex in listOf(null, "#000000", "#FFFFFF", "#A1B2C3")) {
                    val rawPalette = if (palette == AppearanceBasePalette.NEUTRAL) "neutral" else "violet"
                    val rawStyle = if (style == AppearanceIconStyle.OUTLINE) "outline" else "rounded"
                    val raw = "2|$rawPalette|${hex ?: "default"}|$rawStyle"
                    val old = AppearanceSettings(hex, style, palette)
                    assertEquals(old, AppearanceCodec.decode(raw))
                    val explicit = requireNotNull(AppearanceCodec.encode(old))
                    assertEquals("3|$rawPalette|${hex ?: "default"}|$rawStyle|off|50|normal|comfortable|inherit|system", explicit)
                    assertEquals(old, AppearanceCodec.decode(explicit))
                }
            }
        }
    }

    @Test fun allExpandedOptionsAndBoundaryColorsRoundTripCanonically() {
        var cases = 0
        // Preserve the exact historical 11,520 combinations and canonical v3 output.
        for (palette in listOf(AppearanceBasePalette.NEUTRAL, AppearanceBasePalette.VIOLET))
            for (style in AppearanceIconStyle.entries)
                for (accent in listOf(null, "#000000", "#FFFFFF", "#A1B2C3"))
                    for (glass in AppearanceGlassMode.entries)
                        for (intensity in listOf(0, 1, 50, 99, 100))
                            for (shape in AppearanceCardShape.entries)
                                for (density in AppearanceDensity.entries)
                                    for (navigationAccent in listOf(null, "#000000", "#FFFFFF", "#526684"))
                                        for (motion in AppearanceMotion.entries) {
                                            val value = AppearanceSettings(
                                                accent, style, palette, glass, intensity,
                                                shape, density, navigationAccent, motion
                                            )
                                            val raw = requireNotNull(AppearanceCodec.encode(value))
                                            assertEquals(value, AppearanceCodec.decode(raw))
                                            assertEquals(raw, AppearanceCodec.encode(AppearanceCodec.decode(raw)))
                                            cases++
                                        }
        assertEquals(11_520, cases)
        val longest = "3|neutral|#FFFFFF|rounded|frost|100|rounded|comfortable|#FFFFFF|reduced"
        val value = AppearanceSettings("#FFFFFF", AppearanceIconStyle.ROUNDED, AppearanceBasePalette.NEUTRAL,
            AppearanceGlassMode.FROST, 100, AppearanceCardShape.ROUNDED, AppearanceDensity.COMFORTABLE,
            "#FFFFFF", AppearanceMotion.REDUCED)
        assertEquals(71, longest.length)
        assertEquals(longest, AppearanceCodec.encode(value))
        assertEquals(value, AppearanceCodec.decode(longest))
    }

    @Test fun outOfRangeIntensityCannotProduceWritableDocumentEvenWithGlassOff() {
        for (mode in AppearanceGlassMode.entries) {
            for (invalid in listOf(Int.MIN_VALUE, -1, 101, Int.MAX_VALUE)) {
                assertNull(AppearanceCodec.encode(AppearanceSettings(glassMode = mode, glassIntensity = invalid)))
            }
        }
    }

    @Test fun invalidExpandedFieldRejectsEntireDocumentWithoutPartialMigration() {
        val valid = "3|violet|#AABBCC|rounded|clear|80|rounded|compact|#246BD6|reduced".split('|')
        val corrupt = listOf(
            0 to "4", 0 to "03", 1 to "VIOLET", 1 to "sunset", 2 to "#aabbcc", 2 to "inherit",
            3 to "solid", 4 to "opaque", 4 to "FROST", 4 to "", 4 to "off ",
            5 to "-1", 5 to "101", 5 to "00", 5 to "050", 5 to "+50", 5 to "5.0", 5 to "1e2",
            5 to "５０", 5 to "٥٠", 5 to "50\n", 5 to " 50", 5 to "", 5 to "9999999999",
            6 to "square", 6 to "Rounded", 6 to "", 7 to "tiny", 7 to "COMPACT", 7 to "",
            8 to "default", 8 to "#aabbcc", 8 to "#12345678", 8 to "#00000١", 8 to "",
            9 to "full", 9 to "SYSTEM", 9 to "off\n", 9 to "", 9 to "reduced "
        )
        for ((index, replacement) in corrupt) {
            val raw = valid.toMutableList().apply { this[index] = replacement }.joinToString("|")
            assertEquals(AppearanceSettings(), AppearanceCodec.decode(raw))
        }
        val canonical = valid.joinToString("|")
        for (raw in listOf(canonical + "|extra", canonical + "|", "|$canonical",
            valid.dropLast(1).joinToString("|"), "3|" + "|".repeat(4096))) {
            assertEquals(AppearanceSettings(), AppearanceCodec.decode(raw))
        }
    }

    @Test fun premiumV4OptionsRoundTripAndDoNotChangeLegacyEncoding() {
        var cases = 0
        for (palette in AppearanceBasePalette.entries.filterNot { it.name.endsWith("_V2") })
            for (badge in AppearanceBadgeStyle.entries)
                for (icon in AppearanceIconStyle.entries)
                    for (accent in listOf(null, "#000000", "#A1B2C3", "#FFFFFF"))
                        for (glass in AppearanceGlassMode.entries)
                            for (intensity in listOf(0, 1, 50, 99, 100))
                                for (shape in AppearanceCardShape.entries)
                                    for (density in AppearanceDensity.entries)
                                        for (nav in listOf(null, "#000000", "#526684", "#FFFFFF"))
                                            for (motion in AppearanceMotion.entries) {
                                                val historicalPalette = palette == AppearanceBasePalette.NEUTRAL || palette == AppearanceBasePalette.VIOLET
                                                val extended = !historicalPalette || badge == AppearanceBadgeStyle.RELIEF
                                                if (!extended) continue // historical 11,520 covered separately above
                                                val value = AppearanceSettings(accent, icon, palette, glass, intensity,
                                                    shape, density, nav, motion, badge)
                                                val raw = requireNotNull(AppearanceCodec.encode(value))
                                                assertEquals(11, raw.split('|').size)
                                                assertEquals("4", raw.substringBefore('|'))
                                                assertEquals(value, AppearanceCodec.decode(raw))
                                                assertEquals(raw, AppearanceCodec.encode(AppearanceCodec.decode(raw)))
                                                cases++
                                            }
        // The original 69,120 combinations are retained; Swiss adds 11,520.
        assertEquals(80_640, cases)
        val longest = "4|neutral|#FFFFFF|rounded|frost|100|rounded|comfortable|#FFFFFF|reduced|relief"
        val value = AppearanceSettings("#FFFFFF", AppearanceIconStyle.ROUNDED, AppearanceBasePalette.NEUTRAL,
            AppearanceGlassMode.FROST, 100, AppearanceCardShape.ROUNDED, AppearanceDensity.COMFORTABLE,
            "#FFFFFF", AppearanceMotion.REDUCED, AppearanceBadgeStyle.RELIEF)
        assertEquals(78, longest.length)
        assertEquals(longest, AppearanceCodec.encode(value))
        assertEquals(value, AppearanceCodec.decode(longest))
        assertEquals("3|neutral|#FFFFFF|rounded|frost|100|rounded|comfortable|#FFFFFF|reduced",
            AppearanceCodec.encode(value.copy(badgeStyle = AppearanceBadgeStyle.FLAT)))
    }

    @Test fun sevenV2StylesHaveDistinctCanonicalDurableIdsWithoutChangingOldDocuments() {
        val variants = listOf(
            "taiga-v2" to "TAIGA_V2",
            "marble-v2" to "MARBLE_V2",
            "aurora-v2" to "AURORA_V2",
            "graphite-v2" to "GRAPHITE_V2",
            "wood-v2" to "WOOD_V2",
            "lake-v2" to "LAKE_V2",
            "stone-v2" to "STONE_V2",
        )
        val defaults = AppearanceSettings()
        for ((token, enumName) in variants) {
            for (badge in listOf("flat", "relief")) {
                val raw = "5|$token|#FFFFFF|rounded|frost|100|rounded|comfortable|#526684|reduced|$badge"
                val actual = AppearanceCodec.decode(raw)
                assertEquals("V2_STYLE_ID_REQUIRED $token", enumName, actual.basePalette.name)
                assertEquals("#FFFFFF", actual.accentHex)
                assertEquals("#526684", actual.navigationAccentHex)
                assertEquals(raw, AppearanceCodec.encode(actual))
                assertEquals(defaults, AppearanceCodec.decode(raw.replaceFirst("5|", "4|")))
                assertEquals(defaults, AppearanceCodec.decode(raw.replaceFirst("5|", "6|")))
                assertEquals(defaults, AppearanceCodec.decode(raw.replace("|$token|", "|taiga|")))
            }
        }
        assertEquals(7, variants.map { AppearanceCodec.decode("5|${it.first}|default|outline|off|50|normal|comfortable|inherit|system|flat").basePalette }.distinct().size)
        val old = "4|taiga|#FFFFFF|rounded|frost|100|rounded|comfortable|#526684|reduced|relief"
        assertEquals(old, AppearanceCodec.encode(AppearanceCodec.decode(old)))
        assertEquals("3|neutral|default|outline|off|50|normal|comfortable|inherit|system", AppearanceCodec.encode(defaults))
    }

    @Test fun premiumFieldsCannotLeakIntoOldOrNonCanonicalFutureDocuments() {
        val defaults = AppearanceSettings()
        for (palette in listOf("pearl", "nature", "taiga", "marble", "wood")) {
            assertEquals(defaults, AppearanceCodec.decode("2|$palette|default|outline"))
            assertEquals(defaults, AppearanceCodec.decode("3|$palette|default|outline|off|50|normal|comfortable|inherit|system"))
        }
        for ((palette, token) in listOf(AppearanceBasePalette.PEARL to "pearl", AppearanceBasePalette.NATURE to "nature",
            AppearanceBasePalette.TAIGA to "taiga", AppearanceBasePalette.MARBLE to "marble", AppearanceBasePalette.WOOD to "wood")) {
            for (badge in AppearanceBadgeStyle.entries) {
                val value = AppearanceSettings(basePalette = palette, badgeStyle = badge)
                val raw = "4|$token|default|outline|off|50|normal|comfortable|inherit|system|${if (badge == AppearanceBadgeStyle.FLAT) "flat" else "relief"}"
                assertEquals(raw, AppearanceCodec.encode(value))
                assertEquals(value, AppearanceCodec.decode(raw))
            }
        }
        val valid = "4|pearl|default|rounded|frost|75|rounded|comfortable|inherit|system|relief"
        val desired = AppearanceSettings(iconStyle = AppearanceIconStyle.ROUNDED, basePalette = AppearanceBasePalette.PEARL,
            glassMode = AppearanceGlassMode.FROST, glassIntensity = 75, cardShape = AppearanceCardShape.ROUNDED,
            badgeStyle = AppearanceBadgeStyle.RELIEF)
        assertEquals(desired, AppearanceCodec.decode(valid))
        assertEquals(valid, AppearanceCodec.encode(desired))
        assertEquals(desired.copy(badgeStyle = AppearanceBadgeStyle.FLAT), AppearanceCodec.decode(valid.replace("|relief", "|flat")))
        for (raw in listOf(
            "1|#ABCDEF|rounded", valid.replaceFirst("4|", "5|"), valid.replaceFirst("4|", "04|"),
            valid.replace("|pearl|", "|PEARL|"), valid.replace("|pearl|", "|forest|"),
            valid.replace("|relief", "|RELIEF"), valid.replace("|relief", "|3d"), valid.replace("|relief", "|"),
            valid.replace("|relief", ""), valid + "|extra", valid.replace("|75|", "|075|"),
            valid.replace("|relief", "|flat").replace("|pearl|", "|neutral|"),
            valid.replace("|relief", "|flat").replace("|pearl|", "|violet|"),
            valid.replace("|default|", "|#aabbcc|"), "4|" + "|".repeat(4096)
        )) assertEquals(defaults, AppearanceCodec.decode(raw))
    }

}
