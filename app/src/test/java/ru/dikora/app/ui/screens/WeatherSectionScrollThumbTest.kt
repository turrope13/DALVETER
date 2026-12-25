package ru.dikora.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherSectionScrollThumbTest {
    @Test fun noThumbForUnmeasuredOrNonOverflowingRail() {
        for (maximum in listOf(-1, 0, Int.MAX_VALUE)) {
            assertNull(weatherSectionScrollThumb(390f, maximum, 0, false))
        }
        for (viewport in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertNull(weatherSectionScrollThumb(viewport, 390, 0, false))
        }
    }

    @Test fun thumbRepresentsTrueVisibleFractionAndScrollPosition() {
        val start = requireNotNull(weatherSectionScrollThumb(390f, 390, 0, false))
        val middle = requireNotNull(weatherSectionScrollThumb(390f, 390, 195, false))
        val end = requireNotNull(weatherSectionScrollThumb(390f, 390, 390, false))
        for (item in listOf(start, middle, end)) assertEquals(0.5f, item.widthFraction, 0.00001f)
        assertEquals(0f, start.startFraction, 0.00001f)
        assertEquals(0.25f, middle.startFraction, 0.00001f)
        assertEquals(0.5f, end.startFraction, 0.00001f)
    }

    @Test fun thumbMirrorsDirectionAndClampsScrollToMeasuredRange() {
        val start = requireNotNull(weatherSectionScrollThumb(320f, 640, -1, true))
        val end = requireNotNull(weatherSectionScrollThumb(320f, 640, 641, true))
        assertEquals(1f / 3f, start.widthFraction, 0.00001f)
        assertEquals(2f / 3f, start.startFraction, 0.00001f)
        assertEquals(0f, end.startFraction, 0.00001f)
        assertTrue(start.startFraction + start.widthFraction <= 1.00001f)
        assertTrue(end.startFraction + end.widthFraction <= 1.00001f)
    }
}
