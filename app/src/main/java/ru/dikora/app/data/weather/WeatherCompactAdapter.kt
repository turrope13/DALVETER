package ru.dikora.app.data.weather

import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Why a user-initiated read did not produce a new forecast. Never implies a hidden retry. */
internal enum class WeatherReadFault {
    NONE,
    TIMEOUT,
    ERROR,
    OFFLINE,
    EMPTY,
}

internal data class CompactSlot(
    val timeMs: Long,
    val timeLabel: String,
    val temperatureC: Double?,
    val precipitationMm: Double?,
    val precipitationNext6hMm: Double?,
    val windSpeedMps: Double?,
    val windFromDegrees: Int?,
    val windText: String?,
    val humidityPercent: Int?,
    val pressureHpa: Double?,
)

internal data class CompactDayView(
    val date: LocalDate,
    val dateLabel: String,
    val lowC: Double?,
    val highC: Double?,
    val sampleCount: Int,
    val peakWindMps: Double?,
    val humidityMin: Int?,
    val humidityMax: Int?,
    val pressureMinHpa: Double?,
    val pressureMaxHpa: Double?,
    val peakPrecipitationMm: Double?,
    val peakPrecipitationNext6hMm: Double?,
    val incomplete: Boolean,
)

/**
 * Local projection of an already validated forecast.
 * Missing metrics stay null. No interpolation, no precipitation type, no other region's numbers.
 */
internal data class CompactWeatherView(
    val fault: WeatherReadFault,
    val stale: Boolean,
    val sourceName: String?,
    val attribution: String?,
    val fetchedAt: Long?,
    val current: CompactSlot?,
    /** True when [current] is a model step, not a sensor reading. */
    val currentIsForecastStep: Boolean,
    val hourly: List<CompactSlot>,
    val days: List<CompactDayView>,
    val warnings: List<String>,
)

internal fun cardinalFromDegrees(degrees: Int): String {
    val names = arrayOf("С", "СВ", "В", "ЮВ", "Ю", "ЮЗ", "З", "СЗ")
    val normalized = ((degrees % 360) + 360) % 360
    return names[(((normalized + 22) / 45) % 8)]
}

/** Speed, direction and gusts are independent. A missing one is omitted, never zeroed. */
internal fun formatWindFrom(speedMps: Double?, fromDegrees: Int?, gustMps: Double?): String? {
    if (speedMps == null && fromDegrees == null && gustMps == null) return null
    val parts = ArrayList<String>(3)
    if (speedMps != null) parts += "${compactNumber(speedMps)} м/с"
    if (fromDegrees != null) {
        val degrees = ((fromDegrees % 360) + 360) % 360
        parts += "откуда $degrees° (${cardinalFromDegrees(degrees)})"
    }
    if (gustMps != null) parts += "порывы ${compactNumber(gustMps)} м/с"
    return parts.joinToString(" · ")
}

internal fun compactNumber(value: Double): String =
    String.format(Locale.ROOT, "%.1f", value).trimEnd('0').trimEnd('.')

internal enum class PrecipitationSeriesKind { HOUR, SIX_HOUR }

internal data class PrecipitationChartPoint(val index: Int, val timeMs: Long, val amountMm: Double)

/** One period only. Null steps stay absent. The scale is the real maximum, never a stand-in. */
internal data class PrecipitationChartSeries(
    val kind: PrecipitationSeriesKind,
    val points: List<PrecipitationChartPoint>,
) {
    val maxMm: Double get() = points.maxOf { it.amountMm }
}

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

/** 320 dp and 200% font both use the table. Charts stay only when the row has room. */
internal fun weatherHourlyPrefersTable(widthDp: Float, fontScale: Float): Boolean =
    !widthDp.isFinite() || widthDp < 340f || !fontScale.isFinite() || fontScale <= 0f || fontScale >= 1.5f

/** A chart must not bridge a missing step or a multi-step time hole. */
internal fun forecastLineShouldBreak(
    previousIndex: Int,
    index: Int,
    previousTime: Long,
    time: Long,
    baseStep: Long,
): Boolean {
    if (previousIndex < 0) return true
    return index - previousIndex > 1 ||
        (previousTime != Long.MIN_VALUE && time - previousTime > baseStep * 3)
}

internal fun weatherTransportFailureDetail(error: Throwable): String =
    if (error is IOException && error.message?.contains("время ожидания") == true) {
        "Превышено время ожидания ответа."
    } else {
        "Не удалось подключиться к погодному сервису."
    }

internal fun adaptCompactWeather(
    forecast: WeatherForecast?,
    place: WeatherLocation,
    now: Long,
    zone: WeatherRegionTimezones.ResolvedZone,
    fault: WeatherReadFault = WeatherReadFault.NONE,
): CompactWeatherView {
    val warnings = ArrayList<String>(4)
    fun empty(activeFault: WeatherReadFault, warning: String) = CompactWeatherView(
        fault = activeFault,
        stale = false,
        sourceName = null,
        attribution = null,
        fetchedAt = null,
        current = null,
        currentIsForecastStep = false,
        hourly = emptyList(),
        days = emptyList(),
        warnings = listOf(warning),
    )
    if (forecast == null || !forecast.belongsTo(place)) {
        if (forecast != null) warnings += "Прогноз не относится к выбранному месту и не показан."
        val active = when {
            forecast != null -> WeatherReadFault.ERROR
            fault == WeatherReadFault.NONE -> WeatherReadFault.EMPTY
            else -> fault
        }
        val warning = when (active) {
            WeatherReadFault.TIMEOUT -> "Превышено время ожидания. Числа не подставлены."
            WeatherReadFault.ERROR -> if (forecast != null) warnings.last() else "Ошибка получения. Числа не подставлены."
            WeatherReadFault.OFFLINE -> "Сеть отключена. Запрос не выполнялся, числа не подставлены."
            else -> "Сохранённого прогноза нет."
        }
        return empty(active, warning)
    }
    if (!forecastCacheUsable(forecast, now)) {
        return empty(WeatherReadFault.ERROR, "Время или содержимое сохранённого прогноза не подтверждено. Числа не показаны.")
    }
    val stale = forecast.status(now) != WeatherDataStatus.CURRENT
    val points = forecast.hourly.filter(::forecastPointHasData)
    val hourly = points.map { it.toCompactSlot(zone) }
    val freshSample = if (!stale) forecast.nearbySample(now) else null
    val currentPoint = freshSample?.point ?: points.lastOrNull { stale && it.time <= now }
    if (stale) warnings += "Данные устарели. Это не текущая погода."
    if (!stale && currentPoint == null) warnings += "Ближайшая точка прогноза отсутствует."
    if (fault == WeatherReadFault.TIMEOUT) warnings += "Обновление прервано по времени ожидания. Новые числа не добавлены."
    if (fault == WeatherReadFault.ERROR) warnings += "Обновление завершилось ошибкой. Новые числа не добавлены."
    if (fault == WeatherReadFault.OFFLINE) warnings += "Сеть отключена. Повторный запрос не выполнялся."
    val outlook = forecast.outlook(place, now, zone.zoneId)
    val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMM", Locale("ru"))
    val days = outlook?.days?.map { day ->
        val humidities = day.samples.mapNotNull { it.humidityPercent }
        CompactDayView(
            date = day.date,
            dateLabel = day.date.format(dayFormat).replaceFirstChar { it.titlecase(Locale("ru")) },
            lowC = day.lowC,
            highC = day.highC,
            sampleCount = day.samples.size,
            peakWindMps = day.peakWindMps,
            humidityMin = humidities.minOrNull(),
            humidityMax = humidities.maxOrNull(),
            pressureMinHpa = day.pressureRangeHpa?.start,
            pressureMaxHpa = day.pressureRangeHpa?.endInclusive,
            peakPrecipitationMm = day.peakSamplePrecipitationMm,
            peakPrecipitationNext6hMm = day.peakSixHourMm,
            incomplete = day.samples.size < 4,
        )
    }.orEmpty()
    return CompactWeatherView(
        fault = fault,
        stale = stale,
        sourceName = forecast.sourceName,
        attribution = forecast.attribution,
        fetchedAt = forecast.fetchedAt,
        current = currentPoint?.toCompactSlot(zone),
        currentIsForecastStep = freshSample?.upcoming ?: (currentPoint != null),
        hourly = hourly,
        days = days,
        warnings = warnings,
    )
}

private fun WeatherForecastPoint.toCompactSlot(zone: WeatherRegionTimezones.ResolvedZone) = CompactSlot(
    timeMs = time,
    timeLabel = WeatherRegionTimezones.formatFull(time, zone),
    temperatureC = temperatureC,
    precipitationMm = precipitationMm,
    precipitationNext6hMm = precipitationNext6hMm,
    windSpeedMps = windSpeedMps,
    windFromDegrees = windDirectionDegrees,
    windText = formatWindFrom(windSpeedMps, windDirectionDegrees, windGustMps),
    humidityPercent = humidityPercent,
    pressureHpa = pressureHpa,
)

/** Display instant for tests and screens. Not a network clock. */
internal fun compactInstant(text: String): Long = Instant.parse(text).toEpochMilli()
