package ru.dikora.app.data.weather

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Extrema of available samples only. Sparse model steps are never interpolated. */
internal data class WeatherDay(
    val date: LocalDate,
    val samples: List<WeatherForecastPoint>,
    val daylight: SolarDayEstimate?,
    val providerDay: WeatherForecastPoint?,
) {
    val lowC = samples.mapNotNull { it.temperatureC }.minOrNull()
    val highC = samples.mapNotNull { it.temperatureC }.maxOrNull()
    val peakWindMps = samples.mapNotNull { it.windSpeedMps }.maxOrNull()
    val peakGustMps = samples.mapNotNull { it.windGustMps }.maxOrNull()
    val minVisibilityKm = samples.mapNotNull { it.visibilityKm }.minOrNull()
    val peakSamplePrecipitationMm = samples.mapNotNull { it.precipitationMm }.maxOrNull()
    val peakSixHourMm = samples.mapNotNull { it.precipitationNext6hMm }.maxOrNull()
    val pressureRangeHpa = samples.mapNotNull { it.pressureHpa }.takeIf { it.isNotEmpty() }
        ?.let { it.min()..it.max() }
}

internal data class WeatherOutlook(
    val ageMillis: Long,
    val status: WeatherDataStatus,
    val nearTerm: ForecastSample?,
    val days: List<WeatherDay>,
)

/** Recompute on read, including after a zone change. Never persist estimates as observations. */
internal fun WeatherForecast.outlook(place: WeatherLocation, now: Long, zone: ZoneId): WeatherOutlook? {
    if (!belongsTo(place) || !forecastCacheUsable(this, now)) return null
    fun date(time: Long) = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
    val today = date(now)
    val steps = hourly.filter(::forecastPointHasData).groupBy { date(it.time) }
    val summaries = daily.filter(::forecastPointHasData).groupBy { date(it.time) }
    val days = List(7) { index ->
        val day = today.plusDays(index.toLong())
        val lat = place.latitude
        val lon = place.longitude
        val solar = if (lat == null || lon == null) null else solarDateForCivilDay(day, lon, zone)
            ?.let { estimateSolarDay(it, lat, lon) }?.let { estimate ->
                estimate.copy(date = day,
                    sunrise = estimate.sunrise?.takeIf { it.atZone(zone).toLocalDate() == day },
                    sunset = estimate.sunset?.takeIf { it.atZone(zone).toLocalDate() == day })
            }
        WeatherDay(day, steps[day].orEmpty(), solar, summaries[day]?.singleOrNull())
    }
    return WeatherOutlook(now - fetchedAt, status(now), nearbySample(now), days)
}
