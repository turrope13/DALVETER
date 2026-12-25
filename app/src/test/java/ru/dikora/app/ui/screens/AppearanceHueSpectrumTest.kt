package ru.dikora.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceHueSpectrumTest {
    @Test fun trackUsesExactHueSelectorSeedsAndEndpoints() {
        val expectedHues = listOf(0f, 60f, 120f, 180f, 240f, 300f, 359f)
        val expectedHex = listOf("#D14F4F", "#D1D14F", "#4FD14F", "#4FD1D1",
            "#4F4FD1", "#D14FD1", "#D14F52")
        val actual = appearanceHueSpectrumStops(rtl = false)
        assertEquals(expectedHex, actual.map { it.second })
        for ((hue, stop) in expectedHues.zip(actual)) {
            assertEquals(hue / 359f, stop.first, 0.00001f)
        }
        assertEquals(0f, actual.first().first, 0f)
        assertEquals(1f, actual.last().first, 0f)
        assertTrue(actual.zipWithNext().all { (a, b) -> a.first < b.first })
    }

    @Test fun physicalRtlTrackMirrorsTheSameNativeSliderRange() {
        val ltr = appearanceHueSpectrumStops(rtl = false)
        val rtl = appearanceHueSpectrumStops(rtl = true)
        assertEquals(ltr.map { it.second }.reversed(), rtl.map { it.second })
        for ((original, mirrored) in ltr.zip(rtl.reversed())) {
            assertEquals(1f, original.first + mirrored.first, 0.00001f)
        }
        assertEquals(0f, rtl.first().first, 0f)
        assertEquals(1f, rtl.last().first, 0f)
        assertTrue(rtl.zipWithNext().all { (a, b) -> a.first < b.first })
    }
}
