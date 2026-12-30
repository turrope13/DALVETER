package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test

class WeatherPrecipitationChartSeriesTest {
    private val now = 1767009600000L

    @Test
    fun hourlySeriesUsesOnlyKnownOneHourValuesAndKeepsTimeGaps() {
        val points = listOf(
            WeatherForecastPoint(time = now, precipitationMm = 0.0004, precipitationNext6hMm = 9.0),
            WeatherForecastPoint(time = now + 3_600_000L),
            WeatherForecastPoint(time = now + 7_200_000L, precipitationMm = 0.2, precipitationNext6hMm = 8.0),
        )
        val series = requireNotNull(precipitationChartSeries(points))
        assertEquals(PrecipitationSeriesKind.HOUR, series.kind)
        assertEquals(listOf(0, 2), series.points.map { it.index })
        assertEquals(listOf(now, now + 7_200_000L), series.points.map { it.timeMs })
        assertEquals(listOf(0.0004, 0.2), series.points.map { it.amountMm })
        assertEquals(0.2, series.maxMm, 0.0)
    }

    @Test
    fun sixHourFallbackNeverIncludesTheOneHourValueOrFillsNull() {
        val series = requireNotNull(precipitationChartSeries(listOf(
            WeatherForecastPoint(time = now, precipitationMm = 0.4, precipitationNext6hMm = 1.0),
            WeatherForecastPoint(time = now + 21_600_000L, precipitationNext6hMm = 2.0),
            WeatherForecastPoint(time = now + 43_200_000L),
        )))
        assertEquals(PrecipitationSeriesKind.SIX_HOUR, series.kind)
        assertEquals(listOf(0, 1), series.points.map { it.index })
        assertEquals(listOf(1.0, 2.0), series.points.map { it.amountMm })
        assertEquals(2.0, series.maxMm, 0.0)
    }

    @Test
    fun traceAndTrueZeroUseTheirActualMaximumAndInvalidValuesAreNotPoints() {
        assertNull(precipitationChartSeries(emptyList()))
        assertNull(precipitationChartSeries(listOf(WeatherForecastPoint(time = now, precipitationMm = 1.0))))
        assertNull(precipitationChartSeries(listOf(
            WeatherForecastPoint(time = now, precipitationMm = Double.NaN, precipitationNext6hMm = Double.POSITIVE_INFINITY),
            WeatherForecastPoint(time = now + 1L, precipitationMm = -1.0),
        )))
        val zeros = requireNotNull(precipitationChartSeries(listOf(
            WeatherForecastPoint(time = now, precipitationMm = 0.0),
            WeatherForecastPoint(time = now + 1L, precipitationMm = 0.0),
        )))
        assertEquals(listOf(0.0, 0.0), zeros.points.map { it.amountMm })
        assertEquals(0.0, zeros.maxMm, 0.0)
        val trace = requireNotNull(precipitationChartSeries(listOf(
            WeatherForecastPoint(time = now, precipitationMm = 0.0002),
            WeatherForecastPoint(time = now + 1L, precipitationMm = 0.0004),
        )))
        assertEquals(listOf(0.0002, 0.0004), trace.points.map { it.amountMm })
        assertEquals(0.0004, trace.maxMm, 0.0)
    }
}
