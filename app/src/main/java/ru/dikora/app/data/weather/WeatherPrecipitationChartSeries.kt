package ru.dikora.app.data.weather

internal enum class PrecipitationSeriesKind { HOUR, SIX_HOUR }

internal data class PrecipitationChartPoint(val index: Int, val timeMs: Long, val amountMm: Double)

/** One period only. Missing steps stay absent. The scale is the real maximum, never a stand-in. */
internal data class PrecipitationChartSeries(
    val kind: PrecipitationSeriesKind,
    val points: List<PrecipitationChartPoint>,
) {
    val maxMm: Double get() = points.maxOf { it.amountMm }
}

/**
 * Prefer the one-hour series when it has two or more known values; otherwise
 * use a separate six-hour series. Do not mix or sum overlapping periods.
 */
internal fun precipitationChartSeries(points: List<WeatherForecastPoint>): PrecipitationChartSeries? {
    fun rows(select: (WeatherForecastPoint) -> Double?) = points.mapIndexedNotNull { index, point ->
        val amount = select(point)
        if (amount == null || !amount.isFinite() || amount < 0.0) null
        else PrecipitationChartPoint(index, point.time, amount)
    }
    val hourly = rows { it.precipitationMm }
    val sixHour = rows { it.precipitationNext6hMm }
    return when {
        hourly.size >= 2 -> PrecipitationChartSeries(PrecipitationSeriesKind.HOUR, hourly)
        sixHour.size >= 2 -> PrecipitationChartSeries(PrecipitationSeriesKind.SIX_HOUR, sixHour)
        else -> null
    }
}
