package ru.dikora.app.data.appearance

import org.junit.Assert.*
import org.junit.Test

class SwissAppearanceCodecTest {
    @Test fun swissCanonicalV4IsSelectableWithoutChangingDefaults() {
        val raw = "4|swiss|default|outline|off|50|normal|compact|inherit|system|flat"
        val actual = AppearanceCodec.decode(raw)
        assertEquals("SWISS_CODEC_ID_REQUIRED", "SWISS", actual.basePalette.name)
        assertEquals(raw, AppearanceCodec.encode(actual))
        assertEquals("NEUTRAL", AppearanceSettings().basePalette.name)
    }
    @Test fun swissV4PreservesAllCustomOptions() {
        val raw = "4|swiss|#246BD6|rounded|frost|65|rounded|compact|#168C85|reduced|relief"
        val actual = AppearanceCodec.decode(raw)
        assertEquals("SWISS_CODEC_CUSTOM_REQUIRED", "SWISS", actual.basePalette.name)
        assertEquals("#246BD6", actual.accentHex)
        assertEquals("#168C85", actual.navigationAccentHex)
        assertEquals(AppearanceIconStyle.ROUNDED, actual.iconStyle)
        assertEquals(AppearanceGlassMode.FROST, actual.glassMode)
        assertEquals(65, actual.glassIntensity)
        assertEquals(AppearanceCardShape.ROUNDED, actual.cardShape)
        assertEquals(AppearanceDensity.COMPACT, actual.density)
        assertEquals(AppearanceMotion.REDUCED, actual.motion)
        assertEquals(AppearanceBadgeStyle.RELIEF, actual.badgeStyle)
        assertEquals(raw, AppearanceCodec.encode(actual))
    }
    @Test fun malformedSwissVariantsRemainRejectedAndLegacyDocumentsStayByteExact() {
        val defaults = AppearanceSettings()
        val raw = "4|swiss|default|outline|off|50|normal|compact|inherit|system|flat"
        for (invalid in listOf(raw.replaceFirst("4|","5|"), raw.replaceFirst("4|","6|"),
                raw.replaceFirst("4|","3|").removeSuffix("|flat"),"2|swiss|default|outline",
                raw.replace("|swiss|","|Swiss|"), raw+"|extra", raw.replace("|50|","|101|"))) {
            assertEquals(defaults, AppearanceCodec.decode(invalid))
        }
        val historical=listOf(
            "3|neutral|default|outline|off|50|normal|comfortable|inherit|system",
            "4|pearl|#246BD6|rounded|frost|65|rounded|compact|#168C85|reduced|relief",
            "5|taiga-v2|default|outline|off|50|normal|comfortable|inherit|system|flat"
        )
        historical.forEach { assertEquals(it, AppearanceCodec.encode(AppearanceCodec.decode(it))) }
    }
}
