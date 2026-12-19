package ru.dikora.app.data.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherForecastPageTest {
    @Test fun emptyAndOutOfRangePagesDoNotInventPoints() {
        val empty = forecastPage(emptyList(), 9)
        assertEquals(0, empty.total)
        assertEquals(0, empty.pages)
        assertTrue(empty.points.isEmpty())
        val points = (1..25).map { WeatherForecastPoint(time = it.toLong(), temperatureC = it.toDouble()) }
        val last = forecastPage(points, 99)
        assertEquals(3, last.pages)
        assertEquals(3, last.number)
        assertEquals(1, last.points.size)
        assertEquals(25L, last.points.single().time)
        val first = forecastPage(points, -4)
        assertEquals(1, first.number)
        assertEquals(12, first.points.size)
    }
}
